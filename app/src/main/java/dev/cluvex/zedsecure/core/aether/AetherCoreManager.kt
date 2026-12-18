package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.os.Build
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.VpnManager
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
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
    // The pinned Aether Psiphon worker may take 180s to finish its own bootstrap.
    private const val PSIPHON_READY_TIMEOUT_MS = 210_000L
    // Tor can spend up to 75s probing directly and up to 360s on bridge bootstrap.
    private const val TOR_READY_TIMEOUT_MS = 480_000L
    private const val DUAL_CARRIER_READY_TIMEOUT_MS = 480_000L
    private const val STOP_TIMEOUT_MS = 2_000L

    val SUPPORTED_ANDROID_ABIS: Set<String> = setOf("arm64-v8a", "armeabi-v7a", "x86_64")
    fun isAbiSupported(abi: String): Boolean = abi in SUPPORTED_ANDROID_ABIS
    fun deviceAbi(context: Context): String = activeAbi(context)

    private val running = AtomicBoolean(false)
    private val processRef = AtomicReference<Process?>(null)
    private val readyDelivered = AtomicBoolean(false)
    private val psiphonReady = AtomicBoolean(false)
    private val torReady = AtomicBoolean(false)
    /** Aether probes share a Psiphon datastore and must not run beside one another. */
    private val probeLock = Mutex()
    private val underlayLeases = ConcurrentHashMap<Process, Boolean>()
    private val bridgeFiles = ConcurrentHashMap<Process, File>()
    @Volatile private var outputThread: Thread? = null
    @Volatile private var readyThread: Thread? = null

    val isRunning: Boolean get() = running.get()

    fun isSupported(context: Context): Boolean = findBinary(context)?.canExecute() == true
    fun isPsiphonSupported(context: Context): Boolean = helper(context, PSIPHON_BINARY).canExecute()
    /** Aether includes its own Arti Tor runtime; Lyrebird only adds optional pluggable transports. */
    fun isTorSupported(context: Context): Boolean = isSupported(context)
    fun isTorTransportSupported(context: Context): Boolean = helper(context, LYREBIRD_BINARY).canExecute()

    /**
     * Build arguments accepted by the pinned Aether CLI. Keys are read from Aether's TOML
     * identity files; they are never passed as command-line arguments or written to logs.
     */
    fun buildArguments(
        profile: AetherProfile,
        scan: Boolean = false,
        listenPort: Int = profile.listenPort,
    ): List<String> {
        // A scan preserves only a carrier outside WARP. Carriers inside the tunnel do not help find
        // the WARP endpoint; reverse carriers do, and therefore remain enabled.
        val tor = profile.tor.takeUnless { scan && it != AetherTor.REVERSE } ?: AetherTor.OFF
        val psiphon = profile.psiphon.takeUnless { scan && it != AetherPsiphon.REVERSE } ?: AetherPsiphon.OFF
        require(listenPort in 1024..65532) { "Aether listen port must be in 1024..65532" }
        val dialsPsiphon = psiphon == AetherPsiphon.INSIDE
        val dialsTor = tor == AetherTor.INSIDE && !dialsPsiphon

        // The app always dials the selected carrier listener at listenPort. The core's own listener
        // moves up when Tor or Psiphon is the in-tunnel outbound, exactly as Aether's listener model expects.
        var nextPort = listenPort + 1
        val ownPort = if (dialsPsiphon || dialsTor) nextPort++ else listenPort
        val torPort = when (tor) {
            AetherTor.INSIDE -> if (dialsTor) listenPort else nextPort++
            AetherTor.REVERSE -> nextPort++
            AetherTor.OFF, AetherTor.ONLY -> null
        }
        val psiphonPort = when (psiphon) {
            AetherPsiphon.INSIDE -> if (dialsPsiphon) listenPort else nextPort++
            AetherPsiphon.REVERSE -> 0
            AetherPsiphon.OFF, AetherPsiphon.ONLY -> null
        }
        require(
            !(tor == AetherTor.ONLY && psiphon != AetherPsiphon.OFF) &&
                !(psiphon == AetherPsiphon.ONLY && tor != AetherTor.OFF),
        ) {
            "Aether Tor-only and Psiphon-only modes cannot be combined with another carrier mode."
        }
        val protocol = profile.protocol
        require(
            !(tor == AetherTor.REVERSE && (protocol == AetherProtocol.WG || protocol == AetherProtocol.GOOL)) &&
                !(psiphon == AetherPsiphon.REVERSE && (protocol == AetherProtocol.WG || protocol == AetherProtocol.GOOL)),
        ) {
            "Aether reverse Tor/Psiphon requires MASQUE, MIM or WireGuard-over-MASQUE; it does not support plain WireGuard or classic GOOL."
        }
        val usesHttp2 = protocol.overMasque && (
            profile.transport == AetherTransport.HTTP2 ||
                tor == AetherTor.REVERSE ||
                psiphon == AetherPsiphon.REVERSE
            )

        return buildList {
            addAll(listOf("--bind", "127.0.0.1:$ownPort"))

            // Tor-only and Psiphon-only profiles do not start a WARP tunnel at all.
            if (tor != AetherTor.ONLY && psiphon != AetherPsiphon.ONLY) {
                addAll(listOf("--protocol", protocol.coreValue))
                if (protocol == AetherProtocol.GOOL) add("--gool-classic")

                addAll(listOf("--scan", profile.scanMode.value))
                addAll(listOf("--ip", when (profile.ipVersion) {
                    AetherIpVersion.AUTO -> "both"
                    AetherIpVersion.V4 -> "v4"
                    AetherIpVersion.V6 -> "v6"
                }))

                profile.exitCountry?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    addAll(listOf("--exit-loc", it))
                }
                profile.dns?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    addAll(listOf("--dns", it))
                }
                profile.routeBlock.trim().takeIf { it.isNotEmpty() }?.let {
                    addAll(listOf("--route-block", it))
                }
                profile.routeDirect.trim().takeIf { it.isNotEmpty() }?.let {
                    addAll(listOf("--route-direct", it))
                }
                profile.masqueSni?.trim()?.takeIf { it.isNotEmpty() && protocol.overMasque }?.let {
                    addAll(listOf("--masque-sni", it))
                }
                profile.handshakeVia?.trim()?.takeIf { it.isNotEmpty() && protocol.overMasque && !usesHttp2 }?.let {
                    addAll(listOf("--handshake-via", it))
                }
                profile.obfuscation?.trim()?.takeIf {
                    it.isNotEmpty() && it != "auto" && !usesHttp2
                }?.let {
                    addAll(listOf("--noize", it))
                }
                if (protocol.overMasque) {
                    add(if (usesHttp2) "--h2" else "--h3")
                    addAll(AetherTlsFingerprint.arguments(profile.tlsFingerprint))
                    if (!usesHttp2 && profile.opener != "auto") addAll(listOf("--opener", profile.opener))
                }
                if (protocol.overMasque && usesHttp2 && profile.fragment) {
                    add("--fragment")
                    profile.fragmentSize?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--fragment-size", it))
                    }
                    profile.fragmentDelay?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--fragment-delay", it))
                    }
                }
                if (protocol.overMasque && profile.ech) {
                    addAll(listOf("--ech", "auto"))
                    profile.echDns?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--ech-dns", it))
                    }
                    profile.echDomain?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--ech-domain", it))
                    }
                }

                when (protocol) {
                    AetherProtocol.WG, AetherProtocol.MASQUE -> {
                        profile.endpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }?.let {
                            addAll(listOf("--peer", it))
                        }
                    }
                    AetherProtocol.GOOL -> {
                        val outer = profile.endpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }
                        val inner = profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }
                        outer?.let { addAll(listOf("--wiw-outer", it)) }
                        inner?.let { addAll(listOf("--wiw-inner", it)) }
                        if (scan || (outer == null && inner == null)) add("--wiw-scan")
                    }
                    AetherProtocol.MIM -> {
                        val outer = profile.endpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }
                        val inner = profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }
                        outer?.let { addAll(listOf("--mim-outer", it)) }
                        inner?.let { addAll(listOf("--mim-inner", it)) }
                        if (scan || (outer == null && inner == null)) add("--mim-scan")
                    }
                    AetherProtocol.WG_OVER_MASQUE -> {
                        profile.endpoint?.trim()?.takeIf { it.isNotEmpty() && !scan }?.let {
                            addAll(listOf("--peer", it))
                        }
                        // Unlike the outer MASQUE gateway, this WireGuard endpoint is inside WARP
                        // and remains the profile's choice during a scan.
                        profile.innerEndpoint?.trim()?.takeIf { it.isNotEmpty() }?.let {
                            addAll(listOf("--gool-peer", it))
                        }
                        profile.nat64?.trim()?.takeIf { it.isNotEmpty() && it != "auto" }?.let {
                            addAll(listOf("--nat64", it))
                        }
                    }
                }
                add(if (scan) "--no-quick-reconnect" else "--quick-reconnect")
            }

            when (tor) {
                AetherTor.OFF -> Unit
                AetherTor.INSIDE -> add("--tor")
                AetherTor.REVERSE -> add("--tor-reverse")
                AetherTor.ONLY -> add("--tor-only")
            }
            torPort?.let { addAll(listOf("--tor-bind", "127.0.0.1:$it")) }
            if (tor != AetherTor.OFF) {
                when (profile.torBridges) {
                    "first" -> add("--tor-bridges")
                    "never" -> add("--no-tor-bridges")
                    "own" -> {
                        val bridges = profile.torBridgeLines.orEmpty().lineSequence()
                            .map(String::trim)
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                            .toList()
                        require(bridges.isNotEmpty()) {
                            "Tor custom bridge mode requires at least one bridge line."
                        }
                        // Custom bridges are passed through AETHER_TOR_BRIDGE_FILE by spawn().
                    }
                    else -> Unit
                }
                if (profile.torBridges == "auto" || profile.torBridges == "first") {
                    profile.torRelays.takeIf { it != "auto" }?.let {
                        addAll(listOf("--tor-relays", it))
                    }
                }
            }

            when (psiphon) {
                AetherPsiphon.OFF -> Unit
                AetherPsiphon.INSIDE -> add("--psiphon")
                AetherPsiphon.REVERSE -> add("--psiphon-reverse")
                AetherPsiphon.ONLY -> add("--psiphon-only")
            }
            psiphonPort?.let { addAll(listOf("--psiphon-bind", "127.0.0.1:$it")) }
            if (psiphon != AetherPsiphon.OFF || profile.handshakeVia != null) {
                if (profile.psiphonMode != "auto") {
                    addAll(listOf("--psiphon-mode", profile.psiphonMode))
                }
                if (profile.psiphonMode != "direct") {
                    profile.psiphonCdnIps?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--psiphon-cdn-ips", it))
                        profile.psiphonCdnSni?.trim()?.takeIf { sni -> sni.isNotEmpty() }?.let { sni ->
                            addAll(listOf("--psiphon-cdn-sni", sni))
                        }
                    }
                    profile.psiphonCdnSets?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--psiphon-cdn-sets", it))
                    }
                }
                if (psiphon != AetherPsiphon.OFF) {
                    profile.psiphonRegion?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        addAll(listOf("--psiphon-region", it))
                    }
                }
                when (profile.psiphonTactics) {
                    "off" -> addAll(listOf("--psiphon-tactics", "0"))
                    "on" -> addAll(listOf("--psiphon-tactics", "1"))
                }
            }

            addAll(listOf("--log-level", "info"))
        }
    }

    fun findBinary(context: Context): File? {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        return File(dir, BINARY_NAME).takeIf { it.isFile && it.canExecute() }
    }

    /**
     * Find a free base listener port and verify the two adjacent ports Aether may need for
     * its own and its internal Tor/Psiphon listeners. The temporary reservations are released
     * before returning; spawn() still reports a bind race as a normal startup failure.
     */
    fun allocateListenPort(): Int {
        repeat(32) {
            val port = runCatching { ServerSocket(0).use { it.localPort } }.getOrNull()
                ?: return@repeat
            if (port !in 1024..65532) return@repeat

            val reservations = mutableListOf<ServerSocket>()
            var available = false
            try {
                for (candidate in port..(port + 2)) {
                    reservations += ServerSocket(candidate)
                }
                available = true
            } catch (_: Exception) {
                // A port was claimed between the ephemeral allocation and the range check.
            } finally {
                reservations.forEach { socket -> runCatching { socket.close() } }
            }
            if (available) return port
        }
        error("Could not allocate three consecutive loopback ports for the Aether listeners")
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

    /** The native core allocates separate loopback SOCKS listeners for its internal exits. */
    internal fun torListenerPort(profile: AetherProfile): Int? = when (profile.tor) {
        AetherTor.OFF, AetherTor.ONLY -> null
        AetherTor.INSIDE -> profile.listenPort + if (profile.psiphon == AetherPsiphon.INSIDE) 2 else 0
        AetherTor.REVERSE -> profile.listenPort + if (profile.psiphon == AetherPsiphon.INSIDE) 2 else 1
    }

    private fun carriersReady(
        profile: AetherProfile,
        psiphonIsReady: Boolean,
        torIsReady: Boolean,
    ): Boolean {
        val psiphonOk = profile.psiphon == AetherPsiphon.OFF || psiphonIsReady
        val torPort = torListenerPort(profile)
        val torOk = profile.tor == AetherTor.OFF || (
            torIsReady && (torPort == null || socksPortIsReady(torPort))
        )
        return psiphonOk && torOk
    }

    internal fun readinessTimeoutMs(profile: AetherProfile): Long = when {
        profile.psiphon != AetherPsiphon.OFF && profile.tor != AetherTor.OFF -> DUAL_CARRIER_READY_TIMEOUT_MS
        profile.tor != AetherTor.OFF -> TOR_READY_TIMEOUT_MS
        profile.psiphon != AetherPsiphon.OFF -> PSIPHON_READY_TIMEOUT_MS
        else -> DEFAULT_READY_TIMEOUT_MS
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
        val abi = activeAbi(context)
        VpnManager.updateAetherRuntime("starting", abi, profile.listenPort, "Preparing Aether runtime")
        val process = try {
            spawn(
                context,
                buildArguments(profile),
                session = true,
                torBridgeLines = profile.torBridgeLines.takeIf { profile.torBridges == "own" },
            )
        } catch (e: Exception) {
            Log.e(TAG, "could not start Aether", e)
            VpnManager.updateAetherRuntime("failed", abi, profile.listenPort, e.message ?: "Aether process could not start")
            return false
        }

        processRef.set(process)
        running.set(true)
        readyDelivered.set(false)
        psiphonReady.set(false)
        torReady.set(false)

        outputThread = thread(name = "aether-output", isDaemon = true) {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.contains("psiphon is ready", ignoreCase = true)) psiphonReady.set(true)
                        if (line.contains("tor is ready", ignoreCase = true)) torReady.set(true)
                        onOutput(line)
                    }
                }
            } catch (e: Exception) {
                if (running.get()) Log.w(TAG, "Aether output stream ended: ${e.message}")
            } finally {
                val exitCode = runCatching { process.waitFor() }.getOrNull()
                releaseUnderlay(process)
                if (processRef.compareAndSet(process, null)) {
                    running.set(false)
                    VpnManager.updateAetherRuntime(
                        state = if (exitCode == 0) "stopped" else "failed",
                        abi = abi,
                        listenPort = profile.listenPort,
                        detail = if (exitCode == 0) "Aether process exited" else "Aether process exited with code ${exitCode ?: "unknown"}",
                    )
                    onExit(exitCode)
                }
            }
        }

        readyThread = thread(name = "aether-ready", isDaemon = true) {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(readinessTimeoutMs(profile))
            while (running.get() && processIsAlive(process) && System.nanoTime() < deadline) {
                val internalCarriersReady = carriersReady(profile, psiphonReady.get(), torReady.get())
                if (internalCarriersReady && socksPortIsReady(profile.listenPort) && readyDelivered.compareAndSet(false, true)) {
                    VpnManager.updateAetherRuntime(
                        "running",
                        abi,
                        profile.listenPort,
                        "Aether and selected internal carrier SOCKS listeners are ready",
                    )
                    onReady()
                    return@thread
                }
                try { Thread.sleep(200) } catch (_: InterruptedException) { return@thread }
            }
            if (running.get() && processIsAlive(process) && !readyDelivered.get()) {
                Log.e(TAG, "Aether did not open its SOCKS5 listener before the startup deadline")
                VpnManager.updateAetherRuntime("failed", abi, profile.listenPort, "SOCKS5 listener startup timed out")
                stopProcess(process)
            }
        }
        Log.i(TAG, "Aether process started for $abi; SOCKS readiness is being checked")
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
            releaseUnderlay(process)
            psiphonReady.set(false)
            torReady.set(false)
            outputThread = null
            readyThread = null
        }
        VpnManager.updateAetherRuntime("stopped", detail = "Aether stopped")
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
        torBridgeLines: String? = null,
        match: (String) -> T?,
    ): T? = probeLock.withLock {
        coroutineScope {
        val process = spawnCancellable(
            context, arguments, keysDir, session = false, torBridgeLines = torBridgeLines,
        )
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
                releaseUnderlay(process)
            }
            reader.cancelAndJoin()
            lines.cancel()
        }
        }
    }

    /**
     * Run a temporary core on an unused loopback port and measure/use its SOCKS proxy. It is
     * separate from the long-lived session process and always tears down its process afterwards.
     */
    suspend fun <T : Any> withTemporaryCore(
        context: Context,
        profile: AetherProfile,
        timeoutMs: Long = readinessTimeoutMs(profile),
        onOutput: (String) -> Unit = {},
        block: suspend (Int) -> T?,
    ): T? = probeLock.withLock {
        coroutineScope {
        val port = withContext(Dispatchers.IO) { allocateListenPort() }
        // The temporary process has its own port range; carrier listeners must be checked
        // relative to that range, not the profile's saved/manual listen port.
        val temporaryProfile = profile.copy(listenPort = port)
        val process = spawnCancellable(
            context,
            buildArguments(temporaryProfile),
            session = false,
            torBridgeLines = temporaryProfile.torBridgeLines.takeIf { temporaryProfile.torBridges == "own" },
        )
        val psiphonReadyForTest = AtomicBoolean(false)
        val torReadyForTest = AtomicBoolean(false)
        val reader = launch(Dispatchers.IO) {
            try {
                BufferedReader(InputStreamReader(process.inputStream)).use { input ->
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.contains("psiphon is ready", ignoreCase = true)) psiphonReadyForTest.set(true)
                        if (line.contains("tor is ready", ignoreCase = true)) torReadyForTest.set(true)
                        onOutput(line)
                    }
                }
            } catch (_: Exception) {
                // Process exit closes the stream.
            }
        }
        try {
            withTimeoutOrNull(timeoutMs) {
                while (
                    processIsAlive(process) &&
                    (!socksPortIsReady(port) ||
                        !carriersReady(temporaryProfile, psiphonReadyForTest.get(), torReadyForTest.get()))
                ) delay(200)
                if (
                    processIsAlive(process) &&
                    socksPortIsReady(port) &&
                    carriersReady(temporaryProfile, psiphonReadyForTest.get(), torReadyForTest.get())
                ) block(port) else null
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                stopProcess(process)
                releaseUnderlay(process)
            }
            reader.cancelAndJoin()
        }
        }
    }

    /**
     * A coroutine can be cancelled after ProcessBuilder has started but before withContext
     * returns its Process. Keep the handle outside the dispatcher block so that path also
     * terminates the child and releases its protected-underlay lease.
     */
    private suspend fun spawnCancellable(
        context: Context,
        arguments: List<String>,
        keysDir: File? = null,
        session: Boolean,
        torBridgeLines: String? = null,
    ): Process {
        val spawned = AtomicReference<Process?>()
        return try {
            withContext(Dispatchers.IO) {
                spawn(context, arguments, keysDir, session, torBridgeLines).also(spawned::set)
            }
        } catch (e: CancellationException) {
            spawned.get()?.let { process ->
                withContext(NonCancellable + Dispatchers.IO) {
                    stopProcess(process)
                    releaseUnderlay(process)
                }
            }
            throw e
        }
    }

    private fun spawn(
        context: Context,
        arguments: List<String>,
        keysDir: File? = null,
        session: Boolean,
        torBridgeLines: String? = null,
    ): Process {
        val binary = findBinary(context) ?: error("$BINARY_NAME is not installed for this Android ABI")
        val nativeDir = File(context.applicationInfo.nativeLibraryDir ?: error("nativeLibraryDir unavailable"))
        val workDir = AetherIdentityManager.workDir(context).apply { mkdirs() }
        check(AetherIdentityManager.settle(context)) { "Aether identity rotation could not be completed" }
        val effectiveKeys = (keysDir ?: workDir).apply { mkdirs() }
        val wantsPsiphon = arguments.any { it == "--psiphon" || it == "--psiphon-reverse" || it == "--psiphon-only" }
        val wantsTor = arguments.any { it == "--tor" || it == "--tor-reverse" || it == "--tor-only" }
        if (wantsPsiphon) {
            check(helper(context, PSIPHON_BINARY).let { it.isFile && it.canExecute() }) {
                "$PSIPHON_BINARY is required for Aether's internal Psiphon mode"
            }
        }
        val torRequiresPluggableTransport = arguments.contains("--tor-bridges") || !torBridgeLines.isNullOrBlank()
        if (wantsTor && torRequiresPluggableTransport) {
            check(helper(context, LYREBIRD_BINARY).let { it.isFile && it.canExecute() }) {
                "$LYREBIRD_BINARY is required for the selected Aether Tor bridge transport"
            }
        }
        // The child Aether process does not inherit VpnService.protect() automatically.
        // Route its network sockets through the app's protected Xray direct-underlay listener.
        val upstreamPort = AetherUnderlayManager.acquire(context)
        var bridgeFile: File? = null
        try {
        val bridgeLines = torBridgeLines.orEmpty().lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (bridgeLines.isNotEmpty()) {
            bridgeFile = File.createTempFile("aether-tor-bridges-", ".txt", workDir).apply {
                writeText(bridgeLines.joinToString("\n", postfix = "\n"))
            }
        }
        val effectiveArguments = arguments +
            listOf("--upstream", "socks5://127.0.0.1:$upstreamPort")
        val builder = ProcessBuilder(listOf(binary.absolutePath) + effectiveArguments)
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

            bridgeFile?.let { put("AETHER_TOR_BRIDGE_FILE", it.absolutePath) }
                ?: remove("AETHER_TOR_BRIDGE_FILE")

            helper(context, PSIPHON_BINARY).takeIf { it.isFile && it.canExecute() }?.let {
                put("AETHER_PSIPHON_BIN", it.absolutePath)
            }
            helper(context, LYREBIRD_BINARY).takeIf { it.isFile && it.canExecute() }?.let { transport ->
                val supported = listOf("obfs4", "snowflake", "webtunnel", "meek_lite", "obfs3", "scramblesuit")
                put("AETHER_TOR_PT", supported.joinToString(";") { name -> "$name=${transport.absolutePath}" })
            }

            val certDirs = listOf(
                "/apex/com.android.conscrypt/cacerts",
                "/system/etc/security/cacerts",
            ).filter { File(it).isDirectory }
            if (certDirs.isNotEmpty()) put("SSL_CERT_DIR", certDirs.joinToString(":"))

            val psiphonDirName = if (session) "aether-psiphon" else "aether-psiphon-probe"
            val psiphonDir = File(context.filesDir, psiphonDirName).apply { mkdirs() }
            put("AETHER_PSIPHON_DIR", psiphonDir.absolutePath)
            val torDirName = if (session) "aether-tor" else "aether-tor-probe"
            put("AETHER_TOR_DIR", File(workDir, torDirName).apply { mkdirs() }.absolutePath)

            // The Linux-built Psiphon child has no Android resolver file. Give it explicit recursive
            // resolvers for its own bootstrap traffic; traffic inside Aether is resolved by the core.
            val psiphonOverlay = File(workDir, "psiphon-overlay.json")
            if (!psiphonOverlay.isFile) {
                psiphonOverlay.writeText(
                    """{"DNSResolverAlternateServers":["1.1.1.1","1.0.0.1","8.8.8.8","8.8.4.4"]}""",
                )
            }
            put("AETHER_PSIPHON_CONFIG", psiphonOverlay.absolutePath)
        }
        val process = builder.start()
        bridgeFile?.let { bridgeFiles[process] = it }
        underlayLeases[process] = true
        return process
        } catch (e: Exception) {
            bridgeFile?.delete()
            AetherUnderlayManager.release()
            throw e
        }
    }

    private fun releaseUnderlay(process: Process) {
        bridgeFiles.remove(process)?.let { runCatching { it.delete() } }
        if (underlayLeases.remove(process) != null) {
            AetherUnderlayManager.release()
        }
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

    private fun activeAbi(context: Context): String {
        val nativeDir = context.applicationInfo.nativeLibraryDir.orEmpty()
        val abi = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        return when {
            nativeDir.contains("arm64", ignoreCase = true) -> "arm64-v8a"
            nativeDir.contains("arm", ignoreCase = true) -> "armeabi-v7a"
            nativeDir.contains("x86_64", ignoreCase = true) -> "x86_64"
            nativeDir.contains("x86", ignoreCase = true) -> "x86"
            else -> abi
        }
    }

    private fun helper(context: Context, name: String): File =
        File(context.applicationInfo.nativeLibraryDir ?: "", name)
}
