package dev.cluvex.zedsecure.domain.usage

data class AppUsageEntry(
    val uid: Int,
    val packageName: String?,
    val label: String,
    val wifiDown: Long = 0,
    val wifiUp: Long = 0,
    val mobileDown: Long = 0,
    val mobileUp: Long = 0,
    val foreground: Long = 0,
) {
    val wifi: Long get() = wifiDown + wifiUp
    val mobile: Long get() = mobileDown + mobileUp
    val down: Long get() = wifiDown + mobileDown
    val up: Long get() = wifiUp + mobileUp
    val total: Long get() = wifi + mobile
    val background: Long get() = (total - foreground).coerceAtLeast(0)
}

/** [tunnel] is this app itself; its bytes repeat other apps' traffic, so it stays out of [apps]. */
data class AppUsageReport(val apps: List<AppUsageEntry> = emptyList(), val tunnel: AppUsageEntry? = null)

interface AppUsageSource {
    fun hasAccess(): Boolean
    fun openAccessSettings()
    suspend fun report(from: Long, to: Long): AppUsageReport

    /** Today's bytes of one app in equal slots starting at [from]. */
    suspend fun slots(uid: Int, from: Long, to: Long, count: Int): List<Long>
}

object AppUsage {
    var source: AppUsageSource? = null
}
