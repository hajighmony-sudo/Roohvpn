package dev.cluvex.zedsecure.core.aether

import android.content.Context
import android.net.VpnService
import dev.cluvex.zedsecure.core.AppLog as Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * High-level controller for an Aether session, matching the style of
 * PsiphonController / TorController so it can later be registered as an engine
 * without touching existing code.
 */
class AetherController(
    private val context: Context,
    private val profile: AetherProfile,
    private val onSocksPort: (Int) -> Unit = {},
    private val onEstablished: () -> Unit = {},
    private val onStopped: (String?) -> Unit = {},
) {
    private val active = AtomicBoolean(false)

    val isRunning: Boolean get() = active.get()

    @Synchronized
    fun start(): Boolean {
        if (active.get()) stop()

        val started = AetherCoreManager.start(
            context = context,
            profile = profile,
            onOutput = { line -> Log.i(TAG, line) },
            onReady = {
                active.set(true)
                onSocksPort(profile.listenPort)
                onEstablished()
            },
            onExit = { code ->
                if (active.compareAndSet(true, false)) {
                    onStopped(if (code != null && code != 0) "aether exited with $code" else null)
                }
            },
        )

        if (!started) {
            active.set(false)
            onStopped("failed to start aether core")
        }
        return started
    }

    @Synchronized
    fun stop() {
        if (!active.getAndSet(false)) return
        AetherCoreManager.stop()
        onStopped(null)
    }

    private companion object {
        const val TAG = "Aether"
    }
}
