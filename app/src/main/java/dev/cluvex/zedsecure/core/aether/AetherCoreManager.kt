package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.os.Build
import dev.cluvex.zedsecure.core.AppLog as Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Owns only the Rust Aether process. The app's standalone PsiphonController and TorController
 * are intentionally not used here: Aether starts its own Psiphon client and its own Arti Tor.
 */
object AetherCoreManager {
    private const val TAG = "AetherCore"
    private const val BINARY_NAME = "libaether.so"
    private const val PSIPHON_BINARY = "libpsiphon-tunnel-core.so"
    private const val LYREBIRD_BINARY = "liblyrebird.so"
    private const val DEFAULT_READY_TIMEOUT_MS = 120_000L
    private const val STOP_TIMEOUT_MS = 2_000L

    private val running = AtomicBoolean(false)
    private val processRef = AtomicReference<Process?>(null)
    private val readyDelivered = AtomicBoolean(false)
    @Volatile private var outputThread: Thread? = null
    @Volatile private var readyThread: Thread? = null

    val isRunning: Boolean get() = running.get()

    fun isSupported(context: Context): Boolean = findBinary(context)?.canExecute() == true
    fun isPsiphonSupported(context: Context): Boolean = helper(context, PSIPHON_BINARY).canExecute()
    fun isTorTransportSupported(context: Context): Boolean = helper(context, LYREBIRD_BINARY).canExecute()

    /**
     * Build arguments accepted by the pinned Aether CLI. Keys are read from Aether's TOML
     * identity files; they are never passed as command-line arguments or written to logs.
     */
    fun buildArguments(
        profile: AetherProfile,
        scan: Boolean = false,
        listenPort: Int = profile.listenPort,
    ): List<String> = buildList {
        addAll(listOf("--protocol", profile.protocol.value))
        if (profile.protocol.overMasque) {
            add(if (profile.transport == AetherTransport.HTTP2) "--h2" else "--h3")
        }

        when (profile.tor) {
            AetherTor.OFF -> Unit
            AetherTor.INSIDE -> add("--tor")
            AetherTor.REVERSE -> add("--tor-reverse")
            AetherTor.ONLY -> add("--tor-only")
        }
        when (profile.psiphon) {
            AetherPsiphon.OFF -> Unit
            AetherPsiphon.INSIDE -> add("--psiphon")
            AetherPsiphon.REVERSE -> add("--psiphon-reverse")
            AetherPsiphon.ONLY -> add("--psiphon-only")
        }

        val ipMode = when (profile.ipVersion) {
            AetherIpVersion.AUTO -> "both"
            AetherIpVersion.V4 -> "v4"
            AetherIpVersion.V6 -> "v6"
        }
        addAll(listOf("--ip", ipMode))
        profile.endpoint?.trim()?.takeIf { it.isNotEmpty() }?.let { endpoint ->
            when (profile.protocol) {
                AetherProtocol.GOOL -> {
                    addAll(listOf("--peer", endpoint))
                }
                AetherProtocol.MIM -> {
                    val inner = profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() }
                    if (inner == null) addAll(listOf("--mim-outer", endpoint))
                    else addAll(listOf("--mim-peers", "$endpoint,$inner"))
                }
                else -> addAll(listOf("--peer", endpoint))
            }
        }
        profile.masqueSni?.trim()?.takeIf { it.isNotEmpty() }?.let {
            addAll(listOf("--masque-sni", it))
        }
        profile.exitCountry?.trim()?.takeIf { it.isNotEmpty() }?.let {
            addAll(listOf("--exit-loc", it))
        }
        profile.handshakeVia?.trim()?.takeIf { it.isNotEmpty() }?.let {
            addAll(listOf("--handshake-via", it))
        }
        profile.obfuscation?.trim()?.takeIf { it.isNotEmpty() }?.let {
            addAll(listOf("--noize", it))
        }
        if (profile.fragment) add("--fragment")
        if (profile.ech) addAll(listOf("--ech", "auto"))

        // The native CLI asks interactively for a scan mode unless one is always supplied.
        addAll(listOf("--scan", if (profile.scanMode == AetherScanMode.FULL) "thorough" else "turbo"))
        if (profile.protocol == AetherProtocol.GOOL) {
            profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() }?.let {
                addAll(listOf("--gool-peer", it))
            }
        }
        if (profile.protocol == AetherProtocol.MIM && profile.endpoint.isNullOrBlank()) {
            profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() }?.let {
                addAll(listOf("--mim-inner", it))
            }
        }
        addAll(listOf("--bind", "127.0.0.1:$listenPort"))
    }

    fun findBinary(context: Context): File? {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        return File(dir, BINARY_NAME).takeIf { it.isFile && it.canExecute() }
    }

    fun socksPortIsReady(port: Int, timeoutMs: Int = 500): Boolean = try {
        Socket().use { socket ->
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
            socket.getOutputStream().write(byteArrayOf(0x05, 0x01, 0x00))
            socket.getOutputStream().flush()
            socket.getInputStream().read() == 0x05 && socket.getInputStream().read() == 0x00
        }
    } catch (_: Exception) {
        false
    }

    @Synchronized
    fun start(
        context: Context,
        profile: AetherProfile,
        onOutput: (String) -> Unit = {},
        onReady: () -> Unit = {},
        onExit: (Int?) -> Unit = {},
    ): Boolean {
        if (running.get()) stop()
        val process = try {
            spawn(context, buildArguments(profile))
        } catch (e: Exception) {
            Log.e(TAG, "could not start Aether", e)
            return false
        }

        processRef.set(process)
        running.set(true)
        readyDelivered.set(false)

        outputThread = thread(name = "aether-output", isDaemon = true) {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        onOutput(line)
                    }
                }
            } catch (e: Exception) {
                if (running.get()) Log.w(TAG, "Aether output stream ended: ${e.message}")
            } finally {
                val exitCode = runCatching { process.waitFor() }.getOrNull()
                if (processRef.compareAndSet(process, null)) {
                    running.set(false)
                    onExit(exitCode)
                }
            }
        }

        readyThread = thread(name = "aether-ready", isDaemon = true) {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DEFAULT_READY_TIMEOUT_MS)
            while (running.get() && processIsAlive(process) && System.nanoTime() < deadline) {
                if (socksPortIsReady(profile.listenPort) && readyDelivered.compareAndSet(false, true)) {
                    onReady()
                    return@thread
                }
                try { Thread.sleep(200) } catch (_: InterruptedException) { return@thread }
            }
            if (running.get() && processIsAlive(process) && !readyDelivered.get()) {
                Log.e(TAG, "Aether did not open its SOCKS5 listener before the startup deadline")
                stopProcess(process)
            }
        }
        Log.i(TAG, "Aether process started; SOCKS readiness is being checked")
        return true
    }

    @Synchronized
    fun stop() {
        val process = processRef.getAndSet(null) ?: return
        running.set(false)
        readyThread?.interrupt()
        try {
            stopProcess(process)
        } catch (e: Exception) {
            Log.w(TAG, "Aether stop encountered an error", e)
        } finally {
            outputThread = null
            readyThread = null
        }
        Log.i(TAG, "Aether process stopped")
    }

    /**
     * Run a short-lived Aether command such as --register or --scan. The process is always
     * terminated on timeout, match, or coroutine cancellation.
     */
    suspend fun <T : Any> runUntil(
        context: Context,
        arguments: List<String>,
        timeoutMs: Long,
        keysDir: File? = null,
        onOutput: (String) -> Unit = {},
        match: (String) -> T?,
    ): T? = coroutineScope {
        val process = withContext(Dispatchers.IO) { spawn(context, arguments, keysDir) }
        val lines = Channel<String>(Channel.BUFFERED)
        val reader = launch(Dispatchers.IO) {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { input ->
                    while (true) {
                        val line = input.readLine() ?: break
                        lines.send(line)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Process termination closes the stream; the owner handles its exit code.
            } finally {
                lines.close()
            }
        }

        try {
            withTimeoutOrNull(timeoutMs.coerceAtLeast(1L)) {
                for (line in lines) {
                    onOutput(line)
                    val value = match(line)
                    if (value != null) return@withTimeoutOrNull value
                }
                null
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                stopProcess(process)
            }
            reader.cancelAndJoin()
            lines.cancel()
        }
    }

    /**
     * Run a temporary core on an unused loopback port and measure/use its SOCKS proxy. It is
     * separate from the long-lived session process and always tears down its process afterwards.
     */
    suspend fun <T : Any> withTemporaryCore(
        context: Context,
        profile: AetherProfile,
        timeoutMs: Long = DEFAULT_READY_TIMEOUT_MS,
        onOutput: (String) -> Unit = {},
        block: suspend (Int) -> T?,
    ): T? = coroutineScope {
        val port = withContext(Dispatchers.IO) { ServerSocket(0).use { it.localPort } }
        val process = withContext(Dispatchers.IO) {
            spawn(context, buildArguments(profile, listenPort = port))
        }
        val reader = launch(Dispatchers.IO) {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { input ->
                    while (true) onOutput(input.readLine() ?: break)
                }
            } catch (_: Exception) {
                // Process exit closes the stream.
            }
        }
        try {
            withTimeoutOrNull(timeoutMs) {
                while (processIsAlive(process) && !socksPortIsReady(port)) delay(200)
                if (processIsAlive(process) && socksPortIsReady(port)) block(port) else null
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                stopProcess(process)
            }
            reader.cancelAndJoin()
        }
    }

    private fun spawn(context: Context, arguments: List<String>, keysDir: File? = null): Process {
        val binary = findBinary(context) ?: error("$BINARY_NAME is not installed for this Android ABI")
        val nativeDir = File(context.applicationInfo.nativeLibraryDir ?: error("nativeLibraryDir unavailable"))
        val workDir = AetherIdentityManager.workDir(context).apply { mkdirs() }
        check(AetherIdentityManager.settle(context)) { "Aether identity rotation could not be completed" }
        val effectiveKeys = (keysDir ?: workDir).apply { mkdirs() }
        val builder = ProcessBuilder(listOf(binary.absolutePath) + arguments)
            .directory(workDir)
            .redirectErrorStream(true)

        builder.environment().apply {
            put("HOME", workDir.absolutePath)
            put("TMPDIR", context.cacheDir.absolutePath)
            put("AETHER_LOG_LEVEL", "info")
            put("AETHER_CONFIG", File(effectiveKeys, AetherIdentityManager.BASE_FILE).absolutePath)
            put("AETHER_WG_CONFIG", File(effectiveKeys, AetherIdentityManager.WIREGUARD_FILE).absolutePath)
            put("AETHER_MASQUE_CONFIG", File(effectiveKeys, AetherIdentityManager.MASQUE_FILE).absolutePath)
            put("AETHER_NATIVE_LIB_DIR", nativeDir.absolutePath)

            helper(context, PSIPHON_BINARY).takeIf { it.isFile && it.canExecute() }?.let {
                put("AETHER_PSIPHON_BIN", it.absolutePath)
            }
            helper(context, LYREBIRD_BINARY).takeIf { it.isFile && it.canExecute() }?.let { transport ->
                val supported = listOf("obfs4", "snowflake", "webtunnel", "meek_lite")
                put("AETHER_TOR_PT", supported.joinToString(";") { name -> "$name=${transport.absolutePath}" })
            }

            val certDirs = listOf(
                "/apex/com.android.conscrypt/cacerts",
                "/system/etc/security/cacerts",
            ).filter { File(it).isDirectory }
            if (certDirs.isNotEmpty()) put("SSL_CERT_DIR", certDirs.joinToString(":"))

            put("AETHER_PSIPHON_DIR", File(context.filesDir, "aether-psiphon").apply { mkdirs() }.absolutePath)
            put("AETHER_TOR_DIR", File(workDir, "aether-tor").apply { mkdirs() }.absolutePath)
        }
        return builder.start()
    }


    /** Process.isAlive/destroyForcibly were added after this app's minSdk (24). */
    private fun processIsAlive(process: Process): Boolean = try {
        process.exitValue()
        false
    } catch (_: IllegalThreadStateException) {
        true
    }

    private fun stopProcess(process: Process) {
        runCatching { process.destroy() }
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(STOP_TIMEOUT_MS)
        while (processIsAlive(process) && System.nanoTime() < deadline) {
            try { Thread.sleep(50) } catch (_: InterruptedException) { break }
        }
        if (processIsAlive(process) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { process.destroyForcibly() }
        }
        if (!processIsAlive(process)) runCatching { process.waitFor() }
    }

    private fun helper(context: Context, name: String): File =
        File(context.applicationInfo.nativeLibraryDir ?: "", name)
}
