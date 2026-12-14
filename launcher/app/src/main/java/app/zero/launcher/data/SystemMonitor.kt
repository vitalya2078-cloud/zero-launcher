package app.zero.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import app.zero.launcher.model.NetworkKind
import app.zero.launcher.model.SystemStats

/** Reads device stats on demand. No receivers, no background work: polled only while the home screen is visible. */
class SystemMonitor(private val context: Context) {
    private val am = context.getSystemService(ActivityManager::class.java)
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    fun read(): SystemStats {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val total = stat?.totalBytes ?: 0L
        val free = stat?.availableBytes ?: 0L

        val (kind, signal) = network()
        return SystemStats(
            batteryPct = if (level >= 0 && scale > 0) level * 100 / scale else 0,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            batteryTempC = temp / 10f,
            ramUsedBytes = mem.totalMem - mem.availMem,
            ramTotalBytes = mem.totalMem,
            storageUsedBytes = total - free,
            storageTotalBytes = total,
            network = kind,
            signalLevel = signal,
        )
    }

    private fun network(): Pair<NetworkKind, Int> {
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return NetworkKind.NONE to -1
        val kind = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkKind.VPN
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR
            else -> NetworkKind.OTHER
        }
        val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val dbm = caps.signalStrength
            when {
                dbm == Int.MIN_VALUE || dbm == 0 -> -1
                dbm >= -55 -> 4
                dbm >= -67 -> 3
                dbm >= -80 -> 2
                dbm >= -95 -> 1
                else -> 0
            }
        } else -1
        return kind to level
    }
}
