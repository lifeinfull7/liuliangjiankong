package com.internal.nettally

import java.util.Locale

enum class AppLanguage(val code: String, val nativeName: String) {
    AUTO("auto", "跟随系统 / Auto"),
    ZH_CN("zh-CN", "简体中文"),
    ZH_TW("zh-TW", "繁體中文"),
    KO("ko", "한국어"),
    EN("en", "English"),
    MS("ms", "Bahasa Melayu"),
    JA("ja", "日本語"),
    VI("vi", "Tiếng Việt");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            values().firstOrNull { it.code == code } ?: AUTO
    }
}

class AppStrings(val lang: AppLanguage) {

    val effectiveLang: AppLanguage = if (lang != AppLanguage.AUTO) {
        lang
    } else {
        val sys = Locale.getDefault()
        val l = sys.language.lowercase(Locale.US)
        val c = sys.country.uppercase(Locale.US)
        val sc = sys.script
        when {
            l == "zh" && (c in setOf("TW", "HK", "MO") || sc.equals("Hant", true)) -> AppLanguage.ZH_TW
            l == "zh" -> AppLanguage.ZH_CN
            l == "ko" -> AppLanguage.KO
            l == "en" -> AppLanguage.EN
            l == "ms" || l == "in" || l == "id" -> AppLanguage.MS
            l == "ja" -> AppLanguage.JA
            l == "vi" -> AppLanguage.VI
            else -> AppLanguage.ZH_CN
        }
    }

    private fun pick(
        zhCn: String,
        zhTw: String,
        ko: String,
        en: String,
        ms: String,
        ja: String,
        vi: String
    ): String = when (effectiveLang) {
        AppLanguage.ZH_CN -> zhCn
        AppLanguage.ZH_TW -> zhTw
        AppLanguage.KO -> ko
        AppLanguage.EN -> en
        AppLanguage.MS -> ms
        AppLanguage.JA -> ja
        AppLanguage.VI -> vi
        AppLanguage.AUTO -> zhCn
    }

    val appName get() = pick("流量核对", "流量核對", "데이터 확인", "NetTally", "Semak Data", "データ確認", "Kiểm Tra Dữ Liệu")

    // Bottom Nav (Order: 总览, 月度, 应用, 测算, 设置)
    val navHome get() = pick("总览", "總覽", "개요", "Home", "Ringkas", "概要", "Tổng quan")
    val navMonthly get() = pick("月度", "月度", "월별", "Monthly", "Bulanan", "月別", "Hàng tháng")
    val navApps get() = pick("应用", "應用", "앱", "Apps", "Aplikasi", "アプリ", "Ứng dụng")
    val navMeasure get() = pick("测算", "測算", "측정", "Measure", "Ukur", "計測", "Đo lường")
    val navSettings get() = pick("设置", "設定", "설정", "Settings", "Tetapan", "設定", "Cài đặt")

    // Network states
    val netNone get() = pick("无网络连接", "無網路連線", "연결 없음", "Offline", "Tiada sambungan", "未接続", "Không có mạng")
    val netUnknown get() = pick("未知网络", "未知網路", "알 수 없는 네트워크", "Unknown", "Rangkaian tidak diketahui", "不明なネットワーク", "Mạng không xác định")
    val netWifi get() = "Wi-Fi"
    val netMobile get() = pick("移动数据", "行動數據", "모바일 데이터", "Mobile Data", "Data Mudah Alih", "モバイルデータ", "Dữ liệu di động")
    val netEthernet get() = pick("以太网", "乙太網路", "이더넷", "Ethernet", "Ethernet", "イーサネット", "Ethernet")
    val netOther get() = pick("其他网络", "其他網路", "기타 네트워크", "Other", "Lain-lain", "その他", "Mạng khác")

    // Special UIDs
    val uidRemoved get() = pick("已卸载应用", "已解除安裝的應用", "삭제된 앱", "Removed Apps", "Aplikasi Dipadam", "削除済みアプリ", "Ứng dụng đã gỡ")
    val uidTethering get() = pick("热点共享", "熱點分享", "테더링 / 핫스팟", "Hotspot", "Hotspot", "テザリング", "Điểm phát sóng")
    val uidAndroidOs get() = pick("Android 操作系统/内核", "Android 作業系統/核心", "Android OS / 커널", "Android OS / Kernel", "Android OS / Kernel", "Android OS / カーネル", "Hệ điều hành Android")
    fun uidSystemProc(uid: Int) = pick(
        "系统进程 (UID:$uid)",
        "系統處理程序 (UID:$uid)",
        "시스템 프로세스 (UID:$uid)",
        "System Process (UID:$uid)",
        "Proses Sistem (UID:$uid)",
        "システムプロセス (UID:$uid)",
        "Tiến trình hệ thống (UID:$uid)"
    )

    val badgeSys get() = pick("系统", "系統", "시스템", "OS", "OS", "OS", "OS")
    val badgeHotspot get() = pick("热点", "熱點", "핫스팟", "AP", "AP", "共有", "AP")
    val badgeRemoved get() = pick("已删", "已刪", "삭제", "DEL", "DEL", "削除", "Gỡ")

    // Session ranges
    fun rangeLabel(r: SessionRange): String = when (r) {
        SessionRange.TODAY -> pick("今日", "今日", "오늘", "Today", "Hari ini", "今日", "Hôm nay")
        SessionRange.YESTERDAY -> pick("昨日", "昨日", "어제", "Yesterday", "Semalam", "昨日", "Hôm qua")
        SessionRange.THIS_MONTH -> pick("本月", "本月", "이번 달", "This Month", "Bulan ini", "今月", "Tháng này")
        SessionRange.LAST_MONTH -> pick("上月", "上月", "지난달", "Last Month", "Bulan lalu", "先月", "Tháng trước")
        SessionRange.THIS_YEAR -> pick("今年", "今年", "올해", "This Year", "Tahun ini", "今年", "Năm nay")
        SessionRange.ALL -> pick("全部", "全部", "전체", "All", "Semua", "すべて", "Tất cả")
    }

    // Network filter labels
    fun netFilterLong(f: NetworkFilter): String = when (f) {
        NetworkFilter.ALL -> pick("移动+Wi-Fi", "行動+Wi-Fi", "모바일+Wi-Fi", "Mobile + Wi-Fi", "Mudah Alih + Wi-Fi", "モバイル+Wi-Fi", "Di động + Wi-Fi")
        NetworkFilter.MOBILE -> pick("仅移动数据", "僅行動數據", "모바일만", "Mobile Only", "Data Sahaja", "モバイルのみ", "Chỉ di động")
        NetworkFilter.WIFI -> pick("仅Wi-Fi", "僅Wi-Fi", "Wi-Fi만", "Wi-Fi Only", "Wi-Fi Sahaja", "Wi-Fiのみ", "Chỉ Wi-Fi")
    }

    fun netFilterShort(f: NetworkFilter): String = when (f) {
        NetworkFilter.ALL -> pick("全部", "全部", "전체", "All", "Semua", "すべて", "Tất cả")
        NetworkFilter.MOBILE -> pick("移动", "行動", "모바일", "Mobile", "Data", "モバイル", "Di động")
        NetworkFilter.WIFI -> "Wi-Fi"
    }

    fun netFilterTab(f: NetworkFilter): String = when (f) {
        NetworkFilter.ALL -> pick("全部网络", "全部網路", "전체 네트워크", "All", "Semua", "すべて", "Tất cả")
        NetworkFilter.MOBILE -> pick("移动数据", "行動數據", "모바일", "Mobile", "Data", "モバイル", "Di động")
        NetworkFilter.WIFI -> "Wi-Fi"
    }

    // Weekday & Month short labels
    val weekdays: List<String> get() = when (effectiveLang) {
        AppLanguage.ZH_CN, AppLanguage.ZH_TW -> listOf("一", "二", "三", "四", "五", "六", "日")
        AppLanguage.KO -> listOf("월", "화", "수", "목", "금", "토", "일")
        AppLanguage.EN -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        AppLanguage.MS -> listOf("Isn", "Sel", "Rab", "Kha", "Jum", "Sab", "Ahd")
        AppLanguage.JA -> listOf("月", "火", "水", "木", "金", "土", "日")
        AppLanguage.VI -> listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        AppLanguage.AUTO -> listOf("一", "二", "三", "四", "五", "六", "日")
    }

    fun shortMonth(month1To12: Int): String = when (effectiveLang) {
        AppLanguage.ZH_CN, AppLanguage.ZH_TW, AppLanguage.JA -> "${month1To12}月"
        AppLanguage.KO -> "${month1To12}월"
        AppLanguage.EN -> listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[month1To12 - 1]
        AppLanguage.MS -> listOf("Jan", "Feb", "Mac", "Apr", "Mei", "Jun", "Jul", "Ogo", "Sep", "Okt", "Nov", "Dis")[month1To12 - 1]
        AppLanguage.VI -> "T$month1To12"
        AppLanguage.AUTO -> "${month1To12}月"
    }

    // Home
    val homeTitle get() = pick("今日流量", "今日流量", "오늘 데이터", "Today's Data", "Data Hari Ini", "今日のデータ", "Dữ liệu hôm nay")
    fun currentNetwork(n: String) = pick("当前网络：$n", "目前網路：$n", "현재 연결: $n", "Network: $n", "Rangkaian: $n", "現在の接続: $n", "Mạng hiện tại: $n")
    val refresh get() = pick("刷新", "重新整理", "새로고침", "Refresh", "Muat semula", "更新", "Làm mới")
    val refreshedToast get() = pick("已刷新最新数据", "已更新最新資料", "최신 데이터로 새로고침됨", "Data refreshed", "Data dimuat semula", "最新データに更新しました", "Đã làm mới dữ liệu")
    fun upload(v: String) = pick("上传 $v", "上傳 $v", "업로드 $v", "Up $v", "Muat naik $v", "送信 $v", "Tải lên $v")
    fun download(v: String) = pick("下载 $v", "下載 $v", "다운로드 $v", "Down $v", "Muat turun $v", "受信 $v", "Tải xuống $v")
    val homeAuditTitle get() = pick("流量去向（今日）", "流量去向（今日）", "데이터 사용처 (오늘)", "Usage Breakdown (Today)", "Pecahan Data (Hari Ini)", "使用内訳（今日）", "Phân bổ dữ liệu (Hôm nay)")
    val viewDetails get() = pick("看明细 ›", "看明細 ›", "상세 보기 ›", "Details ›", "Butiran ›", "詳細を見る ›", "Chi tiết ›")
    val userApps get() = pick("用户应用", "使用者應用", "사용자 앱", "User Apps", "Aplikasi Pengguna", "ユーザーアプリ", "Ứng dụng người dùng")
    val sysApps get() = pick("系统应用", "系統應用", "시스템 앱", "System Apps", "Aplikasi Sistem", "システムアプリ", "Ứng dụng hệ thống")
    fun mobileShortVal(v: String) = pick("移动 $v", "行動 $v", "모바일 $v", "Mobile $v", "Data $v", "モバイル $v", "Di động $v")
    fun wifiShortVal(v: String) = "Wi-Fi $v"
    fun homeDiffHint(diff: String) = pick(
        "提示：点击上方卡片可直接看对应列表。总计与分项差额 $diff（系统按小时结算会略有偏差，属正常现象）。",
        "提示：點擊上方卡片可直接查看對應列表。總計與分項差額 $diff（系統按小時結算略有偏差，屬正常現象）。",
        "팁: 위 카드를 누르면 해당 목록으로 이동합니다. 전체와 합계 차이: $diff (시스템 집계 지연으로 약간의 오차가 있을 수 있습니다).",
        "Tip: Tap a card above to open its list. System vs. app diff: $diff (minor hourly aggregation variance is normal).",
        "Tip: Ketik kad di atas untuk senarai penuh. Beza jumlah: $diff (perbezaan kecil kiraan jam sistem adalah normal).",
        "ヒント：上のカードをタップすると詳細一覧へ移動します。総計との差分 $diff（システム集計の仕様上、多少の誤差が出ます）。",
        "Mẹo: Nhấn vào thẻ trên để xem danh sách. Chênh lệch hệ thống: $diff (sai số nhỏ do tổng hợp theo giờ là bình thường)."
    )
    val weeklyChartTitle get() = pick("本周每天用量", "本週每日用量", "이번 주 일별 사용량", "Daily Usage This Week", "Penggunaan Minggu Ini", "今週の日別使用量", "Lượng dùng tuần này")
    val legendMobile get() = pick("● 移动", "● 行動", "● 모바일", "● Mobile", "● Data", "● モバイル", "● Di động")
    val legendWifi get() = "● Wi-Fi"

    // Monthly
    val monthlyTitle get() = pick("月度流量", "月度流量", "월별 데이터", "Monthly Data", "Data Bulanan", "月別データ", "Dữ liệu hàng tháng")
    fun yearLabel(y: Int) = pick("${y}年", "${y}年", "${y}년", "$y", "$y", "${y}年", "Năm $y")
    fun yearUserTotal(y: Int) = pick("${y}年 用户APP总计", "${y}年 使用者APP總計", "${y}년 사용자 앱 합계", "$y User Apps Total", "Jumlah Pengguna $y", "${y}年 ユーザー計", "Người dùng $y")
    fun yearSysTotal(y: Int) = pick("${y}年 系统APP总计", "${y}年 系統APP總計", "${y}년 시스템 앱 합계", "$y System Apps Total", "Jumlah Sistem $y", "${y}年 システム計", "Hệ thống $y")
    val monthlyChartTitle get() = pick("每月用量图（点击月份可查看）", "每月用量圖（點擊月份可查看）", "월별 그래프 (월을 눌러 상세 보기)", "Monthly Chart (Tap a month)", "Carta Bulanan (Ketik bulan)", "月別グラフ（月をタップで詳細）", "Biểu đồ tháng (Chạm để xem)")
    val legendUser get() = pick("● 用户", "● 使用者", "● 사용자", "● User", "● Pengguna", "● ユーザー", "● Người dùng")
    val legendSys get() = pick("● 系统", "● 系統", "● 시스템", "● System", "● Sistem", "● システム", "● Hệ thống")
    fun monthBreakdownTitle(y: Int, m: Int, net: String) = pick(
        "${y}年${m}月 流量拆解（$net）",
        "${y}年${m}月 流量拆解（$net）",
        "${y}년 ${m}월 상세 ($net)",
        "${shortMonth(m)} $y Breakdown ($net)",
        "Pecahan ${shortMonth(m)} $y ($net)",
        "${y}年${m}月の内訳（$net）",
        "Chi tiết T$m/$y ($net)"
    )
    fun monthAppTotal(v: String) = pick("当月应用合计：$v", "當月應用合計：$v", "해당 월 앱 합계: $v", "Monthly Apps Total: $v", "Jumlah Aplikasi: $v", "当月アプリ合計：$v", "Tổng ứng dụng: $v")
    val userAppShort get() = pick("用户APP", "使用者APP", "사용자 앱", "User Apps", "Aplikasi Pengguna", "ユーザーアプリ", "Ứng dụng người dùng")
    val sysAppShort get() = pick("系统APP", "系統APP", "시스템 앱", "System Apps", "Aplikasi Sistem", "システムアプリ", "Ứng dụng hệ thống")
    fun deviceTotalNote(v: String) = pick(
        "设备级总统计：$v（含系统底层/未归属流量）",
        "裝置級總統計：$v（含系統底層/未歸屬流量）",
        "기기 전체 통계: $v (커널/미분류 포함)",
        "Device total: $v (incl. OS/unattributed)",
        "Jumlah peranti: $v (termasuk sistem)",
        "端末全体の総計：$v（OS・未分類を含む）",
        "Tổng thiết bị: $v (gồm lõi hệ thống)"
    )
    fun yearlyBreakdownTitle(y: Int) = pick("${y}年各月汇总", "${y}年各月彙總", "${y}년 월별 요약", "$y Monthly Summary", "Ringkasan Bulanan $y", "${y}年 月別まとめ", "Tổng hợp năm $y")
    fun monthRowSub(u: String, s: String) = pick(
        "用户 $u  ·  系统 $s",
        "使用者 $u  ·  系統 $s",
        "사용자 $u  ·  시스템 $s",
        "User $u  ·  System $s",
        "Pengguna $u  ·  Sistem $s",
        "ユーザー $u  ·  システム $s",
        "Người dùng $u  ·  Hệ thống $s"
    )
    val monthlyHistoryNote get() = pick(
        "说明：能查到几个月的历史记录取决于手机系统本身保留流量数据的时长（通常为最近 3~12 个月）。",
        "說明：能查到幾個月的歷史紀錄取決於手機系統本身保留流量資料的時長（通常為最近 3~12 個月）。",
        "안내: 조회 가능한 과거 개월 수는 기기 시스템의 데이터 보관 기간(보통 3~12개월)에 따라 달라집니다.",
        "Note: Available history depends on how long your Android system retains stats (typically 3–12 months).",
        "Nota: Tempoh sejarah bergantung pada tempoh simpanan sistem Android peranti (biasanya 3–12 bulan).",
        "注：遡って確認できる月数は、端末のOSが統計を保持している期間（通常3〜12か月）に依存します。",
        "Lưu ý: Số tháng lịch sử phụ thuộc vào thời gian hệ thống lưu trữ dữ liệu (thường từ 3–12 tháng)."
    )

    // Apps
    val appsTitle get() = pick("应用流量", "應用流量", "앱별 데이터", "App Usage", "Data Aplikasi", "アプリ別使用量", "Dữ liệu ứng dụng")
    val exportCsv get() = pick("导出表格", "匯出表格", "CSV 내보내기", "Export CSV", "Eksport CSV", "CSV出力", "Xuất CSV")
    val totalTraffic get() = pick("总流量", "總流量", "전체 데이터", "Total Data", "Jumlah Data", "合計データ", "Tổng lưu lượng")
    fun totalAppsCount(n: Int) = pick("总流量 ($n)", "總流量 ($n)", "전체 ($n)", "Total ($n)", "Jumlah ($n)", "合計 ($n)", "Tổng ($n)")
    fun userAppsCount(n: Int) = pick("用户 ($n)", "使用者 ($n)", "사용자 ($n)", "User ($n)", "Pengguna ($n)", "ユーザー ($n)", "Người dùng ($n)")
    fun sysAppsCount(n: Int) = pick("系统 ($n)", "系統 ($n)", "시스템 ($n)", "System ($n)", "Sistem ($n)", "システム ($n)", "Hệ thống ($n)")
    fun rangeTotalTitle(range: String, net: String) = pick(
        "${range}总流量（$net）",
        "${range}總流量（$net）",
        "$range 전체 데이터 ($net)",
        "$range Total ($net)",
        "Jumlah $range ($net)",
        "${range}の合計（$net）",
        "Tổng $range ($net)"
    )
    fun appsSummaryHint(range: String, side: String, total: String) = pick(
        "${range}${side}共消耗 $total · 点击看详情，长按复制包名",
        "${range}${side}共消耗 $total · 點擊看詳情，長按複製套件名稱",
        "$range $side 합계 $total · 탭: 상세 / 길게 누르기: 패키지 복사",
        "$range $side: $total · Tap for details, long-press to copy package",
        "$range $side: $total · Ketik untuk butiran, tekan lama salin pakej",
        "${range}の${side}合計 $total・タップで詳細／長押しでパッケージ名コピー",
        "$range ($side): $total · Chạm xem chi tiết, nhấn giữ sao chép gói"
    )
    val noTrafficRecords get() = pick("当前条件下暂无流量记录", "目前條件下尚無流量紀錄", "해당 조건의 데이터 기록이 없습니다", "No usage records for this filter", "Tiada rekod data untuk penapis ini", "該当する使用履歴はありません", "Chưa có dữ liệu cho bộ lọc này")
    val pickRangeTitle get() = pick("选择统计时间", "選擇統計時間", "기간 선택", "Select Time Range", "Pilih Tempoh", "期間を選択", "Chọn khoảng thời gian")
    fun copiedPkgToast(pkg: String) = pick("已复制包名：$pkg", "已複製套件名稱：$pkg", "패키지명 복사됨: $pkg", "Copied package: $pkg", "Pakej disalin: $pkg", "パッケージ名をコピーしました：$pkg", "Đã sao chép tên gói: $pkg")
    val copyBtn get() = pick("复制", "複製", "복사", "Copy", "Salin", "コピー", "Sao chép")
    val copyPkgBtn get() = pick("复制包名", "複製套件名", "패키지 복사", "Copy Package", "Salin Pakej", "パッケージ名コピー", "Sao chép gói")
    val closeBtn get() = pick("关闭", "關閉", "닫기", "Close", "Tutup", "閉じる", "Đóng")
    val excludeAppBtn get() = pick("排除此应用", "排除此應用", "이 앱 제외", "Exclude App", "Kecualikan", "このアプリを除外", "Loại trừ")
    fun excludedAppToast(name: String) = pick(
        "已排除 $name，可在设置中恢复",
        "已排除 $name，可在設定中恢復",
        "$name 제외됨 (설정에서 복구 가능)",
        "Excluded $name (restore in Settings)",
        "$name dikecualikan (pulih dalam Tetapan)",
        "$name を除外しました（設定から解除可能）",
        "Đã loại trừ $name (khôi phục trong Cài đặt)"
    )
    fun pkgLabel(pkg: String) = pick("包名：$pkg", "套件名：$pkg", "패키지: $pkg", "Package: $pkg", "Pakej: $pkg", "パッケージ：$pkg", "Tên gói: $pkg")
    val csvExportedTitle get() = pick("已导出表格", "已匯出表格", "CSV 내보내기 완료", "CSV Exported", "CSV Dieksport", "CSVを出力しました", "Đã xuất tệp CSV")
    fun csvExportedMsg(count: Int, path: String) = pick(
        "共导出 $count 个应用记录。\n\n保存位置：\n$path",
        "共匯出 $count 個應用紀錄。\n\n儲存位置：\n$path",
        "총 $count 개 앱 기록을 저장했습니다.\n\n저장 경로:\n$path",
        "Exported $count app records.\n\nSaved to:\n$path",
        "Berjaya eksport $count rekod aplikasi.\n\nLokasi:\n$path",
        "$count 件のアプリ履歴を書き出しました。\n\n保存先：\n$path",
        "Đã xuất $count mục ứng dụng.\n\nĐường dẫn:\n$path"
    )
    val okBtn get() = pick("好的", "好的", "확인", "OK", "OK", "OK", "OK")

    // Measure (Diagnostics)
    val measureTitle get() = pick("时段测算", "時段測算", "구간 측정", "Session Measure", "Ukur Sesi", "区間計測", "Đo theo phiên")
    val measureGuide get() = pick(
        "想知道刚才这段时间谁偷跑了流量？\n1. 先点「开始记录」\n2. 正常用一会儿手机\n3. 再点「查看用了多少」即可看到每个软件的新增流量",
        "想知道剛才這段時間誰偷跑了流量？\n1. 先點「開始紀錄」\n2. 正常用一會兒手機\n3. 再點「查看用了多少」即可看到每個軟體的新增流量",
        "특정 시간 동안 어떤 앱이 데이터를 썼는지 확인해 보세요.\n1. 「기록 시작」을 누르세요\n2. 평소처럼 휴대폰을 사용하세요\n3. 「사용량 확인」을 누르면 앱별 증가량이 표시됩니다",
        "Want to see which apps used data during a test?\n1. Tap \"Start Recording\"\n2. Use your phone as usual\n3. Tap \"Check Usage\" to see exact data added per app",
        "Ingin tahu aplikasi mana yang guna data?\n1. Ketik \"Mula Rekod\"\n2. Guna telefon seperti biasa\n3. Ketik \"Semak Penggunaan\" untuk lihat data tambahan setiap aplikasi",
        "一定時間にどのアプリが通信したか確認できます。\n1.「記録を開始」をタップ\n2. しばらく通常どおり使用\n3.「使用量を確認」でアプリ別の増加量を表示",
        "Muốn biết ứng dụng nào vừa dùng dữ liệu?\n1. Nhấn \"Bắt đầu ghi\"\n2. Dùng điện thoại bình thường\n3. Nhấn \"Xem lượng đã dùng\" để xem dữ liệu tăng thêm của từng ứng dụng"
    )
    val btnStartRecord get() = pick("1. 开始记录", "1. 開始紀錄", "1. 기록 시작", "1. Start", "1. Mula Rekod", "1. 記録を開始", "1. Bắt đầu")
    val btnCheckDelta get() = pick("2. 查看用了多少", "2. 查看用了多少", "2. 사용량 확인", "2. Check Usage", "2. Semak Data", "2. 使用量を確認", "2. Xem kết quả")
    val permRequiredToast get() = pick("请先开启流量读取权限", "請先開啟流量讀取權限", "먼저 사용정보 접근 권한을 허용해 주세요", "Please grant Usage Access permission first", "Sila benarkan kebenaran Akses Penggunaan dahulu", "先に使用状況へのアクセス権限を許可してください", "Vui lòng cấp quyền truy cập dữ liệu sử dụng trước")
    fun startedHint(t: String) = pick(
        "已开始记录：$t\n随时可以点上方「查看用了多少」来核对新增流量。",
        "已開始紀錄：$t\n隨時可以點上方「查看用了多少」來核對新增流量。",
        "기록 시작 시각: $t\n언제든 위 「사용량 확인」을 눌러 증가량을 확인하세요.",
        "Recording started: $t\nTap \"Check Usage\" above anytime to inspect delta traffic.",
        "Rekod dimulakan: $t\nKetik \"Semak Data\" di atas bila-bila masa untuk melihat pertambahan.",
        "記録開始時刻：$t\nいつでも上の「使用量を確認」から増加分を確認できます。",
        "Đã bắt đầu ghi: $t\nNhấn \"Xem kết quả\" phía trên bất cứ lúc nào để đối chiếu."
    )
    val notStartedHint get() = pick(
        "还没开始记录，请先点上方蓝色按钮「开始记录」。",
        "還沒開始紀錄，請先點上方藍色按鈕「開始紀錄」。",
        "아직 기록이 시작되지 않았습니다. 위 파란색 「기록 시작」 버튼을 눌러주세요.",
        "No baseline recorded yet. Tap the blue \"Start\" button above first.",
        "Belum mula merekod. Ketik butang biru \"Mula Rekod\" di atas dahulu.",
        "まだ記録が開始されていません。上の青い「記録を開始」を押してください。",
        "Chưa bắt đầu ghi. Hãy nhấn nút màu xanh \"Bắt đầu\" ở trên trước."
    )
    fun recordedHint(t: String) = pick(
        "已记录起点：$t\n\n现在可以正常使用手机，过几分钟再点右侧绿色按钮查看结果。",
        "已紀錄起點：$t\n\n現在可以正常使用手機，過幾分鐘再點右側綠色按鈕查看結果。",
        "기준점 기록 완료: $t\n\n평소처럼 사용하신 뒤 잠시 후 오른쪽 초록색 버튼을 눌러 결과를 확인하세요.",
        "Baseline saved: $t\n\nUse your phone normally, then tap the green button to see results.",
        "Titik mula disimpan: $t\n\nGuna telefon seperti biasa, kemudian ketik butang hijau untuk lihat hasil.",
        "基準点を記録しました：$t\n\nしばらく端末を使用した後、右の緑ボタンで結果を確認してください。",
        "Đã lưu mốc bắt đầu: $t\n\nHãy sử dụng điện thoại bình thường, sau đó nhấn nút màu xanh lá để xem kết quả."
    )
    val clickStartFirst get() = pick("请先点击「1. 开始记录」。", "請先點擊「1. 開始紀錄」。", "먼저 「1. 기록 시작」을 눌러주세요.", "Please tap \"1. Start\" first.", "Sila ketik \"1. Mula Rekod\" dahulu.", "先に「1. 記録を開始」をタップしてください。", "Vui lòng nhấn \"1. Bắt đầu\" trước.")
    fun measurePeriod(s: String, e: String) = pick("测算时段：$s → $e", "測算時段：$s → $e", "측정 구간: $s → $e", "Window: $s → $e", "Tempoh: $s → $e", "計測区間：$s → $e", "Khoảng đo: $s → $e")
    fun deltaTotalAdded(v: String) = pick("共新增 $v", "共新增 $v", "총 증가량 $v", "Added $v", "Tambahan $v", "合計 +$v", "Tổng tăng $v")
    fun deltaSplit(u: String, s: String) = pick(
        "用户应用 +$u   ·   系统应用 +$s",
        "使用者應用 +$u   ·   系統應用 +$s",
        "사용자 앱 +$u   ·   시스템 앱 +$s",
        "User +$u   ·   System +$s",
        "Pengguna +$u   ·   Sistem +$s",
        "ユーザー +$u   ·   システム +$s",
        "Người dùng +$u   ·   Hệ thống +$s"
    )
    val deltaEmptyNote get() = pick(
        "这段时间暂未检测到新增流量。\n（注：安卓系统汇总流量有时会有 1~2 分钟延迟，稍后再点一次即可）",
        "這段時間暫未偵測到新增流量。\n（註：Android 系統彙總流量有時會有 1~2 分鐘延遲，稍後再點一次即可）",
        "이 구간에서 새 데이터 사용량이 감지되지 않았습니다.\n(참고: Android 통계는 1~2분 지연될 수 있으니 잠시 후 다시 확인해 보세요)",
        "No new traffic detected yet.\n(Note: Android stats can lag 1–2 minutes; tap again shortly.)",
        "Tiada data baharu dikesan setakat ini.\n(Nota: Statistik Android mungkin lewat 1–2 minit; cuba lagi sebentar nanti.)",
        "この区間での新規通信はまだ検出されていません。\n（注：Androidの統計反映には1〜2分ほど遅延する場合があります）",
        "Chưa ghi nhận lưu lượng mới.\n(Lưu ý: Thống kê Android có thể trễ 1–2 phút, hãy thử lại sau ít phút.)"
    )
    val tagSys get() = pick("系统", "系統", "시스템", "System", "Sistem", "システム", "Hệ thống")
    val tagUser get() = pick("用户", "使用者", "사용자", "User", "Pengguna", "ユーザー", "Người dùng")

    // Settings
    val settingsTitle get() = pick("设置", "設定", "설정", "Settings", "Tetapan", "設定", "Cài đặt")
    val permTitle get() = pick("流量读取权限", "流量讀取權限", "사용정보 접근 권한", "Usage Access Permission", "Kebenaran Akses Data", "使用状況へのアクセス権限", "Quyền đọc dữ liệu")
    val permGranted get() = pick("已开启，可读取所有应用流量", "已開啟，可讀取所有應用流量", "허용됨 · 모든 앱 데이터 조회 가능", "Granted · All apps readable", "Dibenarkan · Semua aplikasi dibaca", "許可済み・全アプリを取得可能", "Đã cấp · Đọc được mọi ứng dụng")
    val permDenied get() = pick("未开启，请先授权", "未開啟，請先授權", "미허용 · 먼저 권한을 켜주세요", "Not granted · Tap to enable", "Belum dibenarkan · Ketik untuk aktifkan", "未許可・先に設定してください", "Chưa bật · Nhấn để cấp quyền")
    val goSettings get() = pick("去设置", "去設定", "설정 열기", "Open", "Buka", "設定へ", "Mở")
    val langTitle get() = pick("应用语言", "應用語言", "앱 언어", "Language", "Bahasa", "言語", "Ngôn ngữ")
    val langSub get() = pick("切换界面显示语言（支持7种语言）", "切換介面顯示語言（支援7種語言）", "표시 언어 변경 (7개 언어 지원)", "Switch interface language (7 languages)", "Tukar bahasa paparan (7 bahasa)", "表示言語を変更（7言語対応）", "Đổi ngôn ngữ hiển thị (7 ngôn ngữ)")
    val langDialogTitle get() = pick("选择语言", "選擇語言", "언어 선택", "Select Language", "Pilih Bahasa", "言語を選択", "Chọn ngôn ngữ")
    val langFollowSystem get() = pick("跟随系统", "跟隨系統", "시스템 설정", "Follow System", "Ikut Sistem", "システムに従う", "Theo hệ thống")
    fun currentLangDisplay(selected: AppLanguage): String =
        if (selected == AppLanguage.AUTO) langFollowSystem else selected.nativeName

    val resetHourTitle get() = pick("每日起点时间", "每日起點時間", "일일 초기화 시각", "Daily Reset Time", "Masa Mula Harian", "日次リセット時刻", "Giờ bắt đầu trong ngày")
    val resetHourSub get() = pick("每天从几点开始重新计算今日流量", "每天從幾點開始重新計算今日流量", "매일 오늘 사용량을 새로 집계할 시각", "Hour of day when Today's count starts", "Jam permulaan kiraan data harian", "「今日」の集計を開始する時刻", "Giờ bắt đầu tính dữ liệu hôm nay")
    val resetHourDialogTitle get() = pick("选择每日起点时间", "選擇每日起點時間", "초기화 시각 선택", "Select Reset Hour", "Pilih Jam Mula", "リセット時刻を選択", "Chọn giờ bắt đầu")
    val warnTitle get() = pick("流量提醒", "流量提醒", "데이터 알림", "Usage Alert", "Amaran Data", "データ警告", "Cảnh báo dữ liệu")
    val warnSub get() = pick("达到预设流量比例时给出提示", "達到預設流量比例時給出提示", "설정한 비율 도달 시 알림 표시", "Notify when reaching threshold", "Maklumkan apabila capai had", "しきい値に達したら通知", "Thông báo khi đạt ngưỡng")
    fun excludedTitle(n: Int) = pick("已排除的应用（$n）", "已排除的應用（$n）", "제외된 앱 ($n)", "Excluded Apps ($n)", "Aplikasi Dikecualikan ($n)", "除外アプリ（$n）", "Ứng dụng loại trừ ($n)")
    val excludedSub get() = pick("在「应用」页点任意软件即可快速排除", "在「應用」頁點任意軟體即可快速排除", "「앱」 탭에서 앱을 눌러 빠르게 제외할 수 있습니다", "Tap any app in Apps tab to exclude quickly", "Ketik mana-mana aplikasi di tab Aplikasi untuk kecualikan", "「アプリ」画面から簡単に除外追加できます", "Chạm ứng dụng bất kỳ ở tab Ứng dụng để loại trừ nhanh")
    val manageBtn get() = pick("管理", "管理", "관리", "Manage", "Urus", "管理", "Quản lý")
    val excludeDialogTitle get() = pick("管理排除名单", "管理排除名單", "제외 목록 관리", "Manage Excluded Apps", "Urus Senarai Pengecualian", "除外リストを管理", "Quản lý danh sách loại trừ")
    val excludeHint get() = pick("输入包名，如 org.mozilla.firefox", "輸入套件名，如 org.mozilla.firefox", "패키지명 입력 (예: org.mozilla.firefox)", "Enter package, e.g. org.mozilla.firefox", "Masukkan pakej, cth. org.mozilla.firefox", "パッケージ名を入力（例: org.mozilla.firefox）", "Nhập tên gói, vd: org.mozilla.firefox")
    val addBtn get() = pick("添加", "新增", "추가", "Add", "Tambah", "追加", "Thêm")
    val clearAllBtn get() = pick("清空全部", "清空全部", "전체 삭제", "Clear All", "Padam Semua", "すべて削除", "Xóa tất cả")
    val cancelBtn get() = pick("取消", "取消", "취소", "Cancel", "Batal", "キャンセル", "Hủy")

    fun versionFooter(ver: String) = pick(
        "$appName v$ver · 固定签名支持直接覆盖升级",
        "$appName v$ver · 固定簽名支援直接覆蓋升級",
        "$appName v$ver · 덮어쓰기 업데이트 지원",
        "$appName v$ver · In-place upgrade enabled",
        "$appName v$ver · Naik taraf terus disokong",
        "$appName v$ver・上書きアップデート対応",
        "$appName v$ver · Hỗ trợ cập nhật ghi đè"
    )

    // Permission banner
    val permBannerText get() = pick(
        "需要先开启「使用情况访问权限」，才能看到每个软件用了多少流量。",
        "需要先開啟「使用情況存取權限」，才能看到每個軟體用了多少流量。",
        "앱별 데이터 사용량을 보려면 「사용정보 접근 권한」을 허용해야 합니다.",
        "Grant \"Usage Access\" permission first to view per-app data traffic.",
        "Benarkan \"Akses Penggunaan\" dahulu untuk melihat data setiap aplikasi.",
        "アプリ別の通信量を表示するには「使用状況へのアクセス」権限が必要です。",
        "Cần bật quyền \"Truy cập dữ liệu sử dụng\" để xem lưu lượng từng ứng dụng."
    )
    val permBannerBtn get() = pick("去开启权限", "去開啟權限", "권한 허용하기", "Grant Permission", "Beri Kebenaran", "権限を許可する", "Cấp quyền ngay")
}
