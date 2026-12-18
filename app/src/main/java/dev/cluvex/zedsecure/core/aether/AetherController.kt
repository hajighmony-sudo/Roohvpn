package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.LogBus
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Controller for the independent Aether process. It does not delegate to the app's separate
 * PsiphonController or TorController.
 */
class AetherController(
    private val context: Context,
    private val profile: AetherProfile,
    private val onSocksPort: (Int) -> Unit = {},
    private val onEstablished: () -> Unit = {},
    private val onStopped: (String?) -> Unit = {},
) {
    private val active = AtomicBoolean(false)
    private val started = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)

    val isRunning: Boolean get() = started.get()
    val isReady: Boolean get() = active.get()

    @Synchronized
    fun start(): Boolean {
        if (started.get()) stop()
        stopping.set(false)
        started.set(true)
        val launched = AetherCoreManager.start(
            context = context,
            profile = profile,
            onOutput = { line ->
                Log.i(TAG, line)
                LogBus.append("I/AetherCore: $line")
            },
            onReady = {
                if (!stopping.get()) {
                    active.set(true)
                    onSocksPort(profile.listenPort)
                    onEstablished()
                }
            },
            onExit = { code ->
                val wasStarted = started.getAndSet(false)
                active.set(false)
                if (wasStarted && !stopping.get()) {
                    onStopped(
                        when {
                            code == null -> "Aether process ended unexpectedly"
                            code != 0 -> "Aether exited with $code"
                            else -> "Aether stopped before the session completed"
                        },
                    )
                }
            },
        )
        if (!launched) {
            started.set(false)
            active.set(false)
            onStopped("failed to start Aether core")
        }
        return launched
    }

    @Synchronized
    fun stop() {
        stopping.set(true)
        val wasStarted = started.getAndSet(false)
        val wasActive = active.getAndSet(false)
        AetherCoreManager.stop()
        if (wasStarted || wasActive) onStopped(null)
        stopping.set(false)
    }

    private companion object {
        const val TAG = "Aether"
    }
}
