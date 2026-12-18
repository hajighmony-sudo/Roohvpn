package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.LogBus
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Owns only the independent Aether process. Reconfiguration restarts that same core on the same
 * loopback port; it never hands internal Psiphon/Tor work to the app's standalone controllers.
 */
class AetherController(
    private val context: Context,
    profile: AetherProfile,
    private val onSocksPort: (Int) -> Unit = {},
    private val onEstablished: () -> Unit = {},
    private val onStopped: (String?) -> Unit = {},
) {
    @Volatile
    private var currentProfile: AetherProfile = profile

    private val active = AtomicBoolean(false)
    private val started = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private val generation = AtomicInteger(0)

    val isRunning: Boolean get() = started.get()
    val isReady: Boolean get() = active.get()
    val profile: AetherProfile get() = currentProfile

    @Synchronized
    fun start(): Boolean {
        if (started.get()) stopInternal()
        stopping.set(false)
        started.set(true)
        return launchCurrentProfile()
    }

    /**
     * Apply a new Smart decision without replacing Android's TUN or its loopback endpoint.
     * The same listener port is retained so the already-attached TUN bridge can reconnect.
     */
    @Synchronized
    fun reconfigure(next: AetherProfile): Boolean {
        if (started.get() && active.get() && currentProfile == next) return true

        generation.incrementAndGet()
        stopping.set(true)
        active.set(false)
        AetherCoreManager.stop()
        currentProfile = next
        stopping.set(false)
        started.set(true)
        LogBus.append("I/Aether: applying profile " + next.remark + " on loopback port " + next.listenPort)
        return launchCurrentProfile()
    }

    private fun launchCurrentProfile(): Boolean {
        val token = generation.incrementAndGet()
        val selected = currentProfile
        val launched = AetherCoreManager.start(
            context = context,
            profile = selected,
            onOutput = { line ->
                Log.i(TAG, line)
                LogBus.append("I/AetherCore: " + line)
            },
            onReady = {
                if (generation.get() == token && started.get() && !stopping.get()) {
                    active.set(true)
                    onSocksPort(selected.listenPort)
                    onEstablished()
                }
            },
            onExit = { code ->
                if (generation.get() == token) {
                    val wasStarted = started.getAndSet(false)
                    active.set(false)
                    if (wasStarted && !stopping.get()) {
                        onStopped(
                            when {
                                code == null -> "Aether process ended unexpectedly"
                                code != 0 -> "Aether exited with " + code
                                else -> "Aether stopped before the session completed"
                            },
                        )
                    }
                }
            },
        )
        if (!launched && generation.get() == token) {
            started.set(false)
            active.set(false)
        }
        return launched
    }

    @Synchronized
    fun stop() {
        stopInternal()
        onStopped(null)
    }

    private fun stopInternal() {
        generation.incrementAndGet()
        stopping.set(true)
        val wasStarted = started.getAndSet(false)
        val wasActive = active.getAndSet(false)
        AetherCoreManager.stop()
        if (wasStarted || wasActive) LogBus.append("I/Aether: controller stopped")
        stopping.set(false)
    }

    private companion object {
        const val TAG = "Aether"
    }
}
