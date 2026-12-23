package com.internal.nettally

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import java.util.Calendar

class TrafficRepository(private val context: Context) {

    private val statsManager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
    private val pm: PackageManager = context.packageManager

    fun hasUsagePermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getCurrentNetworkLabel(strings: AppStrings): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return strings.netNone
        val caps = cm.getNetworkCapabilities(net) ?: return strings.netUnknown
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> strings.netWifi
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> strings.netMobile
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> strings.netEthernet
            else -> strings.netOther
        }
    }

    fun getTimeRange(range: SessionRange, resetHour: Int = 0): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        return when (range) {
            SessionRange.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, resetHour)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (cal.timeInMillis > now) cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.timeInMillis to now
            }
            SessionRange.YESTERDAY -> {
                cal.set(Calendar.HOUR_OF_DAY, resetHour)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (cal.timeInMillis > now) cal.add(Calendar.DAY_OF_YEAR, -1)
                val end = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.timeInMillis to end
            }
            SessionRange.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to now
            }
            SessionRange.LAST_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val end = cal.timeInMillis
                cal.add(Calendar.MONTH, -1)
                cal.timeInMillis to end
            }
            SessionRange.THIS_YEAR -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to now
            }
            SessionRange.ALL -> 0L to now
        }
    }

    @Suppress("DEPRECATION")
    fun getDeviceSummary(startMs: Long, endMs: Long): DeviceSummary {
        var mRx = 0L
        var mTx = 0L
        var wRx = 0L
        var wTx = 0L
        try {
            val mb = statsManager.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, startMs, endMs)
            mRx = mb.rxBytes
            mTx = mb.txBytes
        } catch (_: Exception) {}
        try {
            val wb = statsManager.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, null, startMs, endMs)
            wRx = wb.rxBytes
            wTx = wb.txBytes
        } catch (_: Exception) {}
        return DeviceSummary(mRx, mTx, wRx, wTx)
    }

    fun getWeeklySummary(strings: AppStrings): List<DailyBarData> {
        val labels = strings.weekdays
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val now = System.currentTimeMillis()
        if (cal.timeInMillis > now) {
            cal.add(Calendar.WEEK_OF_YEAR, -1)
        }

        val list = mutableListOf<DailyBarData>()
        for (i in 0 until 7) {
            val dayStart = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val dayEnd = minOf(cal.timeInMillis, now)
            if (dayStart >= now) {
                list.add(DailyBarData(labels[i], 0L, 0L))
            } else {
                val sum = getDeviceSummary(dayStart, dayEnd)
                list.add(DailyBarData(labels[i], sum.mobileTotal, sum.wifiTotal))
            }
        }
        return list
    }

    @Suppress("DEPRECATION")
    fun getCombinedAppTraffic(
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String> = emptySet(),
        strings: AppStrings
    ): List<AppTrafficItem> {
        val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getInstalledApplications(0)
        }

        val uidAppsMap = mutableMapOf<Int, MutableList<ApplicationInfo>>()
        for (app in installedApps) {
            uidAppsMap.getOrPut(app.uid) { mutableListOf() }.add(app)
        }

        val mRxMap = mutableMapOf<Int, Long>()
        val mTxMap = mutableMapOf<Int, Long>()
        val wRxMap = mutableMapOf<Int, Long>()
        val wTxMap = mutableMapOf<Int, Long>()

        fun collect(netType: Int, rxOut: MutableMap<Int, Long>, txOut: MutableMap<Int, Long>) {
            try {
                val stats = statsManager.querySummary(netType, null, startMs, endMs)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val uid = bucket.uid
                    rxOut[uid] = (rxOut[uid] ?: 0L) + bucket.rxBytes
                    txOut[uid] = (txOut[uid] ?: 0L) + bucket.txBytes
                }
                stats.close()
            } catch (_: Exception) {}
        }

        collect(ConnectivityManager.TYPE_MOBILE, mRxMap, mTxMap)
        collect(ConnectivityManager.TYPE_WIFI, wRxMap, wTxMap)

        val allUids = (mRxMap.keys + mTxMap.keys + wRxMap.keys + wTxMap.keys).toSet()
        val items = mutableListOf<AppTrafficItem>()

        for (uid in allUids) {
            val mRx = mRxMap[uid] ?: 0L
            val mTx = mTxMap[uid] ?: 0L
            val wRx = wRxMap[uid] ?: 0L
            val wTx = wTxMap[uid] ?: 0L
            if (mRx + mTx + wRx + wTx == 0L) continue

            val appsForUid = uidAppsMap[uid]
            val primaryApp = appsForUid?.firstOrNull()

            val (name, pkg, isSys) = when {
                primaryApp != null -> {
                    val label = pm.getApplicationLabel(primaryApp).toString()
                    val extra = if (appsForUid.size > 1) " (+${appsForUid.size - 1})" else ""
                    val systemFlag = (primaryApp.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                            (primaryApp.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    Triple("$label$extra", primaryApp.packageName, systemFlag)
                }
                uid == NetworkStats.Bucket.UID_REMOVED ->
                    Triple(strings.uidRemoved, "uid.removed", true)
                uid == NetworkStats.Bucket.UID_TETHERING ->
                    Triple(strings.uidTethering, "uid.tethering", true)
                uid == 0 ->
                    Triple(strings.uidAndroidOs, "uid.0", true)
                else ->
                    Triple(strings.uidSystemProc(uid), "uid.$uid", true)
            }

            if (excludedPackages.contains(pkg)) continue

            items.add(
                AppTrafficItem(
                    appName = name,
                    packageName = pkg,
                    uid = uid,
                    isSystemApp = isSys,
                    mobileRx = mRx,
                    mobileTx = mTx,
                    wifiRx = wRx,
                    wifiTx = wTx
                )
            )
        }
        return items.sortedByDescending { it.allTotal }
    }

    @Suppress("DEPRECATION")
    fun getYearlyMonthlySummary(
        year: Int,
        excludedPackages: Set<String> = emptySet(),
        strings: AppStrings
    ): List<MonthlyBarData> {
        val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getInstalledApplications(0)
        }

        val uidAppsMap = mutableMapOf<Int, MutableList<ApplicationInfo>>()
        for (app in installedApps) {
            uidAppsMap.getOrPut(app.uid) { mutableListOf() }.add(app)
        }

        val uidMetaCache = mutableMapOf<Int, Pair<String, Boolean>>()
        fun resolveUid(uid: Int): Pair<String, Boolean> {
            uidMetaCache[uid]?.let { return it }
            val primaryApp = uidAppsMap[uid]?.firstOrNull()
            val meta = when {
                primaryApp != null -> {
                    val systemFlag = (primaryApp.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                            (primaryApp.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    primaryApp.packageName to systemFlag
                }
                uid == NetworkStats.Bucket.UID_REMOVED -> "uid.removed" to true
                uid == NetworkStats.Bucket.UID_TETHERING -> "uid.tethering" to true
                uid == 0 -> "uid.0" to true
                else -> "uid.$uid" to true
            }
            uidMetaCache[uid] = meta
            return meta
        }

        val now = System.currentTimeMillis()
        val result = mutableListOf<MonthlyBarData>()
        val cal = Calendar.getInstance()

        for (m in 0 until 12) {
            cal.clear()
            cal.set(year, m, 1, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val monthStart = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            val monthEnd = minOf(cal.timeInMillis, now)

            val mLabel = strings.shortMonth(m + 1)
            if (monthStart >= now) {
                result.add(MonthlyBarData(year, m + 1, mLabel, 0L, 0L, 0L, 0L, 0L, 0L))
                continue
            }

            val devSum = getDeviceSummary(monthStart, monthEnd)
            var uMobile = 0L
            var sMobile = 0L
            var uWifi = 0L
            var sWifi = 0L

            fun collectMonth(netType: Int, isWifi: Boolean) {
                try {
                    val stats = statsManager.querySummary(netType, null, monthStart, monthEnd)
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        val bytes = bucket.rxBytes + bucket.txBytes
                        if (bytes <= 0L) continue
                        val (pkg, isSys) = resolveUid(bucket.uid)
                        if (excludedPackages.contains(pkg)) continue
                        if (isWifi) {
                            if (isSys) sWifi += bytes else uWifi += bytes
                        } else {
                            if (isSys) sMobile += bytes else uMobile += bytes
                        }
                    }
                    stats.close()
                } catch (_: Exception) {}
            }

            collectMonth(ConnectivityManager.TYPE_MOBILE, false)
            collectMonth(ConnectivityManager.TYPE_WIFI, true)

            result.add(
                MonthlyBarData(
                    year = year,
                    month = m + 1,
                    label = mLabel,
                    userMobile = uMobile,
                    userWifi = uWifi,
                    sysMobile = sMobile,
                    sysWifi = sWifi,
                    deviceMobile = devSum.mobileTotal,
                    deviceWifi = devSum.wifiTotal
                )
            )
        }
        return result
    }
}
