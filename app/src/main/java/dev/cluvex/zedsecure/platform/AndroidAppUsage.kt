package dev.cluvex.zedsecure.platform

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import dev.cluvex.zedsecure.domain.usage.AppUsageEntry
import dev.cluvex.zedsecure.domain.usage.AppUsageReport
import dev.cluvex.zedsecure.domain.usage.AppUsageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION")
class AndroidAppUsage(private val context: Context) : AppUsageSource {

    override fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override fun openAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    override suspend fun report(from: Long, to: Long): AppUsageReport = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(NetworkStatsManager::class.java)
            ?: return@withContext AppUsageReport()
        val byUid = HashMap<Int, AppUsageEntry>()
        for (type in listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            runCatching {
                manager.querySummary(type, null, from, to).use { stats ->
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        val old = byUid[bucket.uid] ?: AppUsageEntry(bucket.uid, null, "")
                        val rx = bucket.rxBytes
                        val tx = bucket.txBytes
                        val front = if (bucket.state == NetworkStats.Bucket.STATE_FOREGROUND) rx + tx else 0L
                        byUid[bucket.uid] = if (type == ConnectivityManager.TYPE_WIFI) {
                            old.copy(wifiDown = old.wifiDown + rx, wifiUp = old.wifiUp + tx, foreground = old.foreground + front)
                        } else {
                            old.copy(mobileDown = old.mobileDown + rx, mobileUp = old.mobileUp + tx, foreground = old.foreground + front)
                        }
                    }
                }
            }
        }
        val named = byUid.values.filter { it.total > 0 }.map(::name).sortedByDescending { it.total }
        AppUsageReport(
            apps = named.filter { it.uid != Process.myUid() },
            tunnel = named.firstOrNull { it.uid == Process.myUid() },
        )
    }

    override suspend fun slots(uid: Int, from: Long, to: Long, count: Int): List<Long> = withContext(Dispatchers.IO) {
        val out = LongArray(count)
        val manager = context.getSystemService(NetworkStatsManager::class.java)
        val width = (86_400_000L / count).coerceAtLeast(1)
        if (manager != null) {
            for (type in listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
                runCatching {
                    manager.queryDetailsForUid(type, null, from, to, uid).use { stats ->
                        val bucket = NetworkStats.Bucket()
                        while (stats.hasNextBucket()) {
                            stats.getNextBucket(bucket)
                            val slot = ((bucket.startTimeStamp - from) / width).toInt().coerceIn(0, count - 1)
                            out[slot] += bucket.rxBytes + bucket.txBytes
                        }
                    }
                }
            }
        }
        out.toList()
    }

    private fun name(entry: AppUsageEntry): AppUsageEntry {
        val pm = context.packageManager
        val packageName = pm.getPackagesForUid(entry.uid)?.firstOrNull()
        val label = when {
            entry.uid == NetworkStats.Bucket.UID_REMOVED -> "Removed apps"
            entry.uid == NetworkStats.Bucket.UID_TETHERING -> "Hotspot and tethering"
            entry.uid == Process.SYSTEM_UID -> "Android system"
            packageName != null -> runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
            }.getOrDefault(packageName)
            else -> "System (${entry.uid})"
        }
        return entry.copy(packageName = packageName, label = label)
    }
}
