package dev.cluvex.zedsecure.core.aether

import android.content.Context
import dev.cluvex.zedsecure.core.AppLog as Log
import dev.cluvex.zedsecure.core.XrayController

/**
 * Reference-counted protected direct path for Aether's child process.
 *
 * The Aether Rust executable is a separate process. With Android's VPN active, its raw sockets
 * would otherwise be routed back into the same TUN. Xray's openExit API exposes a loopback SOCKS
 * listener whose outbound sockets use the app's VpnSocketGuard. Aether still owns WARP, Arti and
 * its Psiphon child; Xray is only the protected network underlay.
 */
object AetherUnderlayManager {
    private const val TAG = "AetherUnderlay"
    private val lock = Any()

    @Volatile private var sharedPort: Int? = null
    private var leases: Int = 0

    fun acquire(context: Context): Int = synchronized(lock) {
        sharedPort?.let { port ->
            leases++
            Log.i(TAG, "reusing protected underlay on $port (leases=$leases)")
            return@synchronized port
        }

        val port = XrayController.openAetherUnderlay(context.applicationContext)
        sharedPort = port
        leases = 1
        Log.i(TAG, "opened protected underlay on $port")
        port
    }

    fun release() = synchronized(lock) {
        if (leases <= 0) return@synchronized
        leases--
        if (leases == 0) {
            sharedPort = null
            XrayController.closeAetherUnderlay()
            Log.i(TAG, "closed protected underlay")
        } else {
            Log.i(TAG, "retained protected underlay (leases=$leases)")
        }
    }

    fun activePort(): Int? = sharedPort
    fun activeLeases(): Int = synchronized(lock) { leases }
}
