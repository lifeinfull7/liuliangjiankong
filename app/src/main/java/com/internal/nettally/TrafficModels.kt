package com.internal.nettally

data class AppTrafficItem(
    val appName: String,
    val packageName: String,
    val uid: Int,
    val isSystemApp: Boolean,
    val mobileRx: Long,
    val mobileTx: Long,
    val wifiRx: Long,
    val wifiTx: Long
) {
    val mobileTotal: Long get() = mobileRx + mobileTx
    val wifiTotal: Long get() = wifiRx + wifiTx
    val allRx: Long get() = mobileRx + wifiRx
    val allTx: Long get() = mobileTx + wifiTx
    val allTotal: Long get() = mobileTotal + wifiTotal
}

data class DailyBarData(
    val label: String,
    val mobileBytes: Long,
    val wifiBytes: Long
)

data class DeviceSummary(
    val mobileRx: Long,
    val mobileTx: Long,
    val wifiRx: Long,
    val wifiTx: Long
) {
    val mobileTotal: Long get() = mobileRx + mobileTx
    val wifiTotal: Long get() = wifiRx + wifiTx
}

enum class SessionRange(val label: String) {
    TODAY("今日"),
    YESTERDAY("昨日"),
    THIS_MONTH("本月"),
    LAST_MONTH("上月"),
    THIS_YEAR("今年"),
    ALL("全部")
}

enum class NetworkFilter(val label: String) {
    ALL("移动+Wi-Fi"),
    MOBILE("仅移动数据"),
    WIFI("仅Wi-Fi")
}

enum class AppTypeFilter(val label: String) {
    ALL("全部应用"),
    USER_ONLY("仅用户APP"),
    SYSTEM_ONLY("仅系统APP")
}

data class MonthlyBarData(
    val year: Int,
    val month: Int,
    val label: String,
    val userMobile: Long,
    val userWifi: Long,
    val sysMobile: Long,
    val sysWifi: Long,
    val deviceMobile: Long,
    val deviceWifi: Long
) {
    val userTotal: Long get() = userMobile + userWifi
    val sysTotal: Long get() = sysMobile + sysWifi
    val allAppTotal: Long get() = userTotal + sysTotal
    val deviceTotal: Long get() = deviceMobile + deviceWifi
}
