package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Owns a single Aether core process (libaether.so).
 * Isolated from other engines. Stage 2 only provides process lifecycle;
 * full engine registration and UI come later.
 */
object AetherCoreManager {

    private const val TAG = "AetherCore"
    private const val BINARY_NAME = "libaether.so"
    private const val PSIPHON_BINARY = "libpsiphon-tunnel-core.so"
    private const val LYREBIRD_BINARY = "liblyrebird.so"

    private val running = AtomicBoolean(false)
    private val processRef = AtomicReference<Process?>(null)
    private var outputThread: Thread? = null

    val isRunning: Boolean get() = running.get()

    /**
     * Build the argument list for the Aether core from a profile.
     * This mirrors the essential flags used by PattNG / Aether upstream.
     */
    fun buildArguments(profile: AetherProfile, scan: Boolean = false): List<String> {
        val args = mutableListOf<String>()

        when (profile.protocol) {
            AetherProtocol.WG -> args += listOf("--protocol", "wg")
            AetherProtocol.MASQUE -> args += listOf("--protocol", "masque")
            AetherProtocol.GOOL -> args += listOf("--protocol", "gool")
            AetherProtocol.MIM -> args += listOf("--protocol", "mim")
        }

        if (profile.protocol.overMasque) {
            when (profile.transport) {
                AetherTransport.HTTP2 -> args += "--h2"
                AetherTransport.HTTP3 -> args += "--h3"
            }
        }

        when (profile.tor) {
            AetherTor.INSIDE -> args += "--tor"
            AetherTor.REVERSE -> args += listOf("--tor", "--tor-reverse")
            AetherTor.ONLY -> args += listOf("--tor-only")
            AetherTor.OFF -> {}
        }

        when (profile.psiphon) {
            AetherPsiphon.INSIDE -> args += "--psiphon"
            AetherPsiphon.REVERSE -> args += listOf("--psiphon", "--psiphon-reverse")
            AetherPsiphon.ONLY -> args += listOf("--psiphon-only")
            AetherPsiphon.OFF -> {}
        }

        if (scan) {
            args += "--scan"
            if (profile.scanMode == AetherScanMode.FULL) args += "--scan-full"
        }

        profile.endpoint?.takeIf { it.isNotBlank() }?.let {
            args += listOf("--endpoint", it)
        }

        profile.privateKey?.takeIf { it.isNotBlank() }?.let {
            args += listOf("--private-key", it)
        }

        if (profile.listenPort > 0) {
            args += listOf("--bind", "127.0.0.1:${profile.listenPort}")
        }

        profile.exitCountry?.takeIf { it.isNotBlank() }?.let {
            args += listOf("--exit", it)
        }

        if (profile.fragment) args += "--fragment"
        if (profile.ech) args += "--ech"

        args += listOf("--log-level", "info")
        return args
    }

    /**
     * Locate libaether.so inside the app native library directory.
     */
    fun findBinary(context: Context): File? {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        val file = File(dir, BINARY_NAME)
        return file.takeIf { it.exists() && it.canExecute() }
    }

    /**
     * Start the Aether core with the given profile.
     * Returns true if the process was started successfully.
     */
    @Synchronized
    fun start(
        context: Context,
        profile: AetherProfile,
        onOutput: (String) -> Unit = {},
        onReady: () -> Unit = {},
        onExit: (Int?) -> Unit = {},
    ): Boolean {
        if (running.get()) {
            Log.w(TAG, "already running, stop first")
            stop()
        }

        val binary = findBinary(context)
        if (binary == null) {
            Log.e(TAG, "$BINARY_NAME not found in nativeLibraryDir")
            onExit(null)
            return false
        }

        val args = buildArguments(profile)
        val command = listOf(binary.absolutePath) + args

        return try {
            val pb = ProcessBuilder(command)
            pb.redirectErrorStream(true)
            pb.environment()["AETHER_PSIPHON_BIN"] = File(context.applicationInfo.nativeLibraryDir, PSIPHON_BINARY).absolutePath
            pb.environment()["AETHER_TOR_PT"] = File(context.applicationInfo.nativeLibraryDir, LYREBIRD_BINARY).absolutePath
            // Android certificate directories for Go-based helpers
            pb.environment()["SSL_CERT_DIR"] = "/apex/com.android.conscrypt/cacerts:/system/etc/security/cacerts"

            val process = pb.start()
            processRef.set(process)
            running.set(true)

            outputThread = thread(name = "aether-output", isDaemon = true) {
                try {
                    BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val text = line ?: continue
                            onOutput(text)
                            if (text.contains("ready", ignoreCase = true) ||
                                text.contains("listening", ignoreCase = true) ||
                                text.contains("psiphon is ready", ignoreCase = true)
                            ) {
                                onReady()
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    val code = try { process.waitFor() } catch (_: Exception) { null }
                    running.set(false)
                    processRef.set(null)
                    onExit(code)
                }
            }

            Log.i(TAG, "started with args: ${args.joinToString(" ")}")
            true
        } catch (e: Exception) {
            running.set(false)
            processRef.set(null)
            Log.e(TAG, "start failed", e)
            onExit(null)
            false
        }
    }

    /**
     * Stop the running Aether core process.
     */
    @Synchronized
    fun stop() {
        val process = processRef.getAndSet(null) ?: return
        running.set(false)
        try {
            process.destroy()
            // Give it a moment, then force
            if (!process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        } catch (e: Exception) {
            Log.w(TAG, "stop error", e)
            runCatching { process.destroyForcibly() }
        }
        outputThread = null
        Log.i(TAG, "stopped")
    }
}
