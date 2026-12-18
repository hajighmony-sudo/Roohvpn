package dev.cluvex.zedsecure.core.aether

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class AetherIdentity(
    val deviceId: String,
    val ipv4: String,
    val ipv6: String,
)

data class AetherIdentityStatus(
    val protocol: AetherProtocol,
    val primary: AetherIdentity?,
    val secondary: AetherIdentity? = null,
)

data class AetherIdentityFile(
    val fileName: String,
    val identity: AetherIdentity?,
)

data class AetherIdentityRegistration(
    val files: List<AetherIdentityFile>,
    val complete: Boolean,
)

/**
 * Storage and lifecycle for identities owned by the Aether Rust core.
 * This manager never reads or writes the standalone Psiphon or Tor stores.
 */
object AetherIdentityManager {
    const val BASE_FILE = "aether.toml"
    const val MASQUE_FILE = "aether-masque.toml"
    const val MASQUE_INNER_FILE = "aether-masque-secondary.toml"
    const val WIREGUARD_FILE = "aether-wg.toml"
    const val WIREGUARD_INNER_FILE = "aether-wg-secondary.toml"
    const val MASQUE_GOOL_FILE = "aether-masque-gool.toml"

    private const val WORK_DIR = "aether"
    private const val RENEWAL_DIR = "aether-renewal"
    private const val READY_MARK = "ready"
    private val lock = Mutex()

    private val keyFiles = listOf(
        WIREGUARD_FILE,
        WIREGUARD_INNER_FILE,
        MASQUE_FILE,
        MASQUE_INNER_FILE,
        MASQUE_GOOL_FILE,
    )
    private val identityField = Regex("""^(device_id|ipv4|ipv6)\s*=\s*"([^"]*)"$""")
    private val multilineDelimiter = Regex("\"\"\"|'''")
    private val registeredLine = Regex("""identities ready:\s*\S""")

    fun workDir(context: Context): File = File(context.filesDir, WORK_DIR)
    private fun renewalDir(context: Context): File = File(context.filesDir, RENEWAL_DIR)

    /** Finish a previously completed interrupted key rotation before any core reads the files. */
    fun settle(context: Context): Boolean = settle(workDir(context), renewalDir(context))

    suspend fun status(context: Context, profile: AetherProfile): AetherIdentityStatus =
        withContext(Dispatchers.IO) {
            settle(context)
            status(workDir(context), profile.protocol)
        }

    suspend fun files(context: Context): List<AetherIdentityFile> =
        withContext(Dispatchers.IO) {
            settle(context)
            keyFiles.map { name -> AetherIdentityFile(name, read(File(workDir(context), name))) }
        }

    suspend fun missingFor(context: Context, profile: AetherProfile): List<String> =
        withContext(Dispatchers.IO) {
            settle(context)
            filesFor(profile.protocol).filter { read(File(workDir(context), it)) == null }
        }

    suspend fun hasIdentity(context: Context, profile: AetherProfile): Boolean =
        missingFor(context, profile).isEmpty()

    /**
     * Ask Aether itself to register a fresh set of WARP identities. Existing identities remain
     * untouched until every required TOML file has been produced and validated.
     */
    suspend fun renewAll(
        context: Context,
        onOutput: (String) -> Unit = {},
    ): AetherIdentityRegistration? = lock.withLock {
        val work = workDir(context)
        val renewal = renewalDir(context)
        withContext(Dispatchers.IO) {
            settle(work, renewal)
            renewal.deleteRecursively()
            renewal.mkdirs()
        }

        val registered = AetherCoreManager.runUntil(
            context = context,
            arguments = listOf("--register", "all", "--log-level", "info"),
            timeoutMs = 4 * 60_000L,
            keysDir = renewal,
            onOutput = onOutput,
            match = { line -> if (registeredLine.containsMatchIn(line)) true else null },
        ) == true

        if (!registered) {
            withContext(Dispatchers.IO) { renewal.deleteRecursively() }
            return@withLock null
        }

        val complete = withContext(Dispatchers.IO) {
            keyFiles.all { name -> read(File(renewal, name)) != null }
        }
        if (!complete) {
            withContext(Dispatchers.IO) { renewal.deleteRecursively() }
            return@withLock null
        }

        val moved = withContext(Dispatchers.IO) {
            File(renewal, READY_MARK).writeText("ready")
            settle(work, renewal)
        }
        if (!moved) return@withLock null

        val result = withContext(Dispatchers.IO) {
            keyFiles.map { name -> AetherIdentityFile(name, read(File(work, name))) }
        }
        AetherIdentityRegistration(result, result.all { it.identity != null })
    }

    /** Read the identity fields from a native Aether TOML file without exposing private keys. */
    internal fun parseIdentity(text: String): AetherIdentity? {
        val values = mutableMapOf<String, String>()
        var insideMultiline = false
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (!insideMultiline) {
                identityField.matchEntire(line)?.destructured?.let { (key, value) ->
                    values.putIfAbsent(key, value)
                }
            }
            if (multilineDelimiter.findAll(line).count() % 2 == 1) {
                insideMultiline = !insideMultiline
            }
        }
        val deviceId = values["device_id"]?.takeIf { it.isNotBlank() } ?: return null
        return AetherIdentity(deviceId, values["ipv4"].orEmpty(), values["ipv6"].orEmpty())
    }

    internal fun status(dir: File, protocol: AetherProtocol): AetherIdentityStatus {
        val files = filesFor(protocol)
        return AetherIdentityStatus(
            protocol = protocol,
            primary = files.getOrNull(0)?.let { read(File(dir, it)) },
            secondary = files.getOrNull(1)?.let { read(File(dir, it)) },
        )
    }

    fun filesFor(protocol: AetherProtocol): List<String> = when (protocol) {
        AetherProtocol.WG -> listOf(WIREGUARD_FILE)
        AetherProtocol.MASQUE -> listOf(MASQUE_FILE)
        AetherProtocol.GOOL -> listOf(WIREGUARD_FILE, WIREGUARD_INNER_FILE)
        AetherProtocol.MIM -> listOf(MASQUE_FILE, MASQUE_INNER_FILE)
    }

    private fun read(file: File): AetherIdentity? = try {
        if (file.isFile) parseIdentity(file.readText()) else null
    } catch (_: IOException) {
        null
    }

    private fun settle(work: File, renewal: File): Boolean {
        if (!File(renewal, READY_MARK).isFile) return true
        if (!work.exists() && !work.mkdirs()) return false
        for (name in keyFiles) {
            val source = File(renewal, name)
            if (!source.isFile) continue
            val target = File(work, name)
            try {
                Files.move(
                    source.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                // Older Android filesystems may not support ATOMIC_MOVE; rename is still same-volume.
                if (!source.renameTo(target)) {
                    val copied = runCatching { source.copyTo(target, overwrite = true); source.delete() }.getOrDefault(false)
                    if (!copied) return false
                }
            }
        }
        return renewal.deleteRecursively()
    }
}
