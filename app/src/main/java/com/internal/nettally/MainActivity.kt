package com.internal.nettally

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var repo: TrafficRepository
    private lateinit var contentContainer: FrameLayout
    private lateinit var tabButtons: List<TextView>

    private var currentTab = 0
    private var selectedRange = SessionRange.TODAY
    private var selectedNet = NetworkFilter.ALL
    private var selectedType = AppTypeFilter.ALL
    private var currentAppList: List<AppTrafficItem> = emptyList()

    private val prefs by lazy { getSharedPreferences("nettally_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = TrafficRepository(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        contentContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(contentContainer)
        root.addView(buildBottomNav())

        setContentView(root)
        switchTab(0)
    }

    override fun onResume() {
        super.onResume()
        switchTab(currentTab)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun cardBg(fillHex: String, radiusDp: Int = 16, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun buildBottomNav(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            elevation = dp(8).toFloat()
            setPadding(dp(8), dp(8), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val names = listOf("首页", "应用明细", "设置", "诊断")
        tabButtons = names.mapIndexed { idx, title ->
            TextView(this).apply {
                text = title
                gravity = Gravity.CENTER
                textSize = 13f
                setPadding(dp(8), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { switchTab(idx) }
            }
        }
        tabButtons.forEach { bar.addView(it) }
        return bar
    }

    private fun switchTab(index: Int) {
        currentTab = index
        tabButtons.forEachIndexed { idx, tv ->
            if (idx == index) {
                tv.setTextColor(Color.parseColor("#1D4ED8"))
                tv.setTypeface(null, Typeface.BOLD)
                tv.background = cardBg("#EFF6FF", 20)
            } else {
                tv.setTextColor(Color.parseColor("#64748B"))
                tv.setTypeface(null, Typeface.NORMAL)
                tv.background = null
            }
        }
        contentContainer.removeAllViews()
        val view = when (index) {
            0 -> buildHomeView()
            1 -> buildAppsView()
            2 -> buildSettingsView()
            else -> buildDiagnosticsView()
        }
        contentContainer.addView(view)
    }

    private fun getExcludedPackages(): Set<String> =
        prefs.getStringSet("excluded_pkgs", emptySet()) ?: emptySet()

    private fun getResetHour(): Int = prefs.getInt("reset_hour", 0)

    private fun buildHomeView(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(20))
        }
        scroll.addView(col)

        col.addView(TextView(this).apply {
            text = "流量核对 · 今日总览"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        })

        if (!repo.hasUsagePermission()) {
            col.addView(buildPermissionBanner())
        }

        val (startMs, endMs) = repo.getTimeRange(SessionRange.TODAY, getResetHour())
        val deviceSum = repo.getDeviceSummary(startMs, endMs)
        val apps = if (repo.hasUsagePermission()) {
            repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages())
        } else emptyList()

        val cardRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(16), 0, dp(12))
        }

        fun metricCard(title: String, total: Long, tx: Long, rx: Long, bgHex: String, accentHex: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg(bgHex, 18)
                setPadding(dp(14), dp(16), dp(14), dp(16))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                addView(TextView(context).apply {
                    text = title
                    textSize = 13f
                    setTextColor(Color.parseColor(accentHex))
                    setTypeface(null, Typeface.BOLD)
                })
                addView(TextView(context).apply {
                    text = fmtBytes(total)
                    textSize = 22f
                    setTextColor(Color.parseColor("#0F172A"))
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(6), 0, dp(10))
                })
                addView(TextView(context).apply {
                    text = "发送: ${fmtBytes(tx)}\n接收: ${fmtBytes(rx)}"
                    textSize = 12f
                    setTextColor(Color.parseColor("#334155"))
                    setLineSpacing(dp(4).toFloat(), 1f)
                })
            }
        }

        cardRow.addView(metricCard("移动数据", deviceSum.mobileTotal, deviceSum.mobileTx, deviceSum.mobileRx, "#FEE2E2", "#DC2626"))
        cardRow.addView(metricCard("Wi-Fi", deviceSum.wifiTotal, deviceSum.wifiTx, deviceSum.wifiRx, "#DCFCE7", "#15803D"))
        col.addView(cardRow)

        val userMobile = apps.filter { !it.isSystemApp }.sumOf { it.mobileTotal }
        val sysMobile = apps.filter { it.isSystemApp }.sumOf { it.mobileTotal }
        val userWifi = apps.filter { !it.isSystemApp }.sumOf { it.wifiTotal }
        val sysWifi = apps.filter { it.isSystemApp }.sumOf { it.wifiTotal }

        val diffMobile = deviceSum.mobileTotal - (userMobile + sysMobile)
        val diffWifi = deviceSum.wifiTotal - (userWifi + sysWifi)

        val auditCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FFFFFF", 16, "#E2E8F0")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), dp(4), dp(4), dp(14)) }
        }
        auditCard.addView(TextView(this).apply {
            text = "用户APP / 系统APP 流量去向核对（今日）"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, dp(8))
        })
        auditCard.addView(TextView(this).apply {
            text = buildString {
                appendLine("【移动数据】")
                appendLine("  用户APP合计：${fmtBytes(userMobile)}")
                appendLine("  系统APP合计：${fmtBytes(sysMobile)}")
                appendLine("  系统差额（底层/未归属）：${fmtSignedBytes(diffMobile)}")
                appendLine()
                appendLine("【Wi-Fi】")
                appendLine("  用户APP合计：${fmtBytes(userWifi)}")
                appendLine("  系统APP合计：${fmtBytes(sysWifi)}")
                append("  系统差额（底层/未归属）：${fmtSignedBytes(diffWifi)}")
            }
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        col.addView(auditCard)

        val chartCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FFFFFF", 16, "#E2E8F0")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(12)) }
        }
        chartCard.addView(TextView(this).apply {
            text = "本周概要（蓝: 移动数据  绿: Wi-Fi）"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, dp(8))
        })
        val chartView = WeeklyBarChartView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220))
            setData(repo.getWeeklySummary())
        }
        chartCard.addView(chartView)
        col.addView(chartCard)

        return scroll
    }

    private fun buildAppsView(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(16), dp(14), dp(8))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(this).apply {
            text = "应用使用明细"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(Button(this).apply {
            text = "筛选"
            setOnClickListener { showFilterDialog() }
        })
        headerRow.addView(Button(this).apply {
            text = "导出CSV"
            setOnClickListener { exportCurrentCsv() }
        })
        col.addView(headerRow)

        if (!repo.hasUsagePermission()) {
            col.addView(buildPermissionBanner())
            return col
        }

        val (startMs, endMs) = repo.getTimeRange(selectedRange, getResetHour())
        val raw = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages())

        val filtered = raw.filter { item ->
            val typeOk = when (selectedType) {
                AppTypeFilter.ALL -> true
                AppTypeFilter.USER_ONLY -> !item.isSystemApp
                AppTypeFilter.SYSTEM_ONLY -> item.isSystemApp
            }
            val bytes = bytesForFilter(item, selectedNet)
            typeOk && bytes > 0L
        }.sortedByDescending { bytesForFilter(it, selectedNet) }

        currentAppList = filtered

        val totalSum = filtered.sumOf { bytesForFilter(it, selectedNet) }
        val userCount = filtered.count { !it.isSystemApp }
        val sysCount = filtered.count { it.isSystemApp }

        col.addView(TextView(this).apply {
            text = "条件：${selectedRange.label} | ${selectedNet.label} | ${selectedType.label}\n" +
                    "汇总：${fmtBytes(totalSum)}（共 ${filtered.size} 项：用户 $userCount / 系统 $sysCount）"
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            background = cardBg("#EFF6FF", 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(8), 0, dp(10)) }
        })

        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            adapter = AppTrafficAdapter(filtered, totalSum, selectedNet)
        }
        col.addView(rv)
        return col
    }

    private fun showFilterDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }

        var tmpRange = selectedRange
        var tmpNet = selectedNet
        var tmpType = selectedType

        fun <T> addSelector(title: String, items: List<T>, current: T, labelOf: (T) -> String, onPick: (T) -> Unit) {
            layout.addView(TextView(this).apply {
                text = title
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(8), 0, dp(6))
            })
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val btns = mutableListOf<TextView>()
            fun refreshStyles(sel: T) {
                items.forEachIndexed { i, it ->
                    val b = btns[i]
                    if (it == sel) {
                        b.background = cardBg("#DBEAFE", 10, "#2563EB")
                        b.setTextColor(Color.parseColor("#1D4ED8"))
                        b.setTypeface(null, Typeface.BOLD)
                    } else {
                        b.background = cardBg("#F1F5F9", 10)
                        b.setTextColor(Color.parseColor("#334155"))
                        b.setTypeface(null, Typeface.NORMAL)
                    }
                }
            }
            items.forEach { item ->
                val tv = TextView(this).apply {
                    text = labelOf(item)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, dp(3), 0, dp(3)) }
                    setOnClickListener {
                        onPick(item)
                        refreshStyles(item)
                    }
                }
                btns.add(tv)
                row.addView(tv)
            }
            refreshStyles(current)
            layout.addView(row)
        }

        addSelector("选择时间范围", SessionRange.values().toList(), tmpRange, { it.label }) { tmpRange = it }
        addSelector("选择网络类型", NetworkFilter.values().toList(), tmpNet, { it.label }) { tmpNet = it }
        addSelector("选择应用分类", AppTypeFilter.values().toList(), tmpType, { it.label }) { tmpType = it }

        val scroll = ScrollView(this).apply { addView(layout) }
        AlertDialog.Builder(this)
            .setTitle("筛选应用流量")
            .setView(scroll)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ ->
                selectedRange = tmpRange
                selectedNet = tmpNet
                selectedType = tmpType
                switchTab(1)
            }
            .show()
    }

    private fun exportCurrentCsv() {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(getExternalFilesDir(null), "NetTally_${selectedRange.name}_$ts.csv")
        file.bufferedWriter().use { out ->
            out.appendLine("type,app_name,package_name,uid,mobile_rx,mobile_tx,mobile_total,wifi_rx,wifi_tx,wifi_total,all_total")
            currentAppList.forEach {
                val t = if (it.isSystemApp) "system" else "user"
                val safeName = it.appName.replace("\"", "\"\"")
                out.appendLine("$t,\"$safeName\",${it.packageName},${it.uid},${it.mobileRx},${it.mobileTx},${it.mobileTotal},${it.wifiRx},${it.wifiTx},${it.wifiTotal},${it.allTotal}")
            }
        }
        AlertDialog.Builder(this)
            .setTitle("CSV 导出成功")
            .setMessage("文件路径：\n${file.absolutePath}\n\n共导出 ${currentAppList.size} 条应用记录。")
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun buildSettingsView(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(20))
        }
        scroll.addView(col)

        col.addView(TextView(this).apply {
            text = "设置与监控配置"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, dp(14))
        })

        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FFFFFF", 14, "#E2E8F0")
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        val granted = repo.hasUsagePermission()
        permCard.addView(TextView(this).apply {
            text = if (granted) "使用情况访问权限：已授权 ✓" else "使用情况访问权限：未授权 ✗"
            setTextColor(Color.parseColor(if (granted) "#15803D" else "#DC2626"))
            setTypeface(null, Typeface.BOLD)
        })
        permCard.addView(Button(this).apply {
            text = "打开系统授权页面"
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        })
        col.addView(permCard)

        val optCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FFFFFF", 14, "#E2E8F0")
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, dp(12)) }
        }

        val swWarn = Switch(this).apply {
            text = "启用流量预警提示（默认阈值 85%）"
            isChecked = prefs.getBoolean("warn_enabled", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("warn_enabled", checked).apply()
            }
        }
        optCard.addView(swWarn)

        val btnResetHour = Button(this).apply {
            text = "每日重置时间：${String.format("%02d:00", getResetHour())}（点击修改）"
            setOnClickListener {
                val hours = (0..23).map { String.format("%02d:00", it) }.toTypedArray()
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("选择每日重置小时")
                    .setItems(hours) { _, which ->
                        prefs.edit().putInt("reset_hour", which).apply()
                        switchTab(2)
                    }
                    .show()
            }
        }
        optCard.addView(btnResetHour)
        col.addView(optCard)

        val exclCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FFFFFF", 14, "#E2E8F0")
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        val excluded = getExcludedPackages()
        exclCard.addView(TextView(this).apply {
            text = "排除应用（不计入统计列表）：当前 ${excluded.size} 个"
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        })
        if (excluded.isNotEmpty()) {
            exclCard.addView(TextView(this).apply {
                text = excluded.joinToString("\n")
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
                setPadding(0, dp(6), 0, dp(6))
            })
        }
        exclCard.addView(Button(this).apply {
            text = "添加/管理排除包名"
            setOnClickListener { showExcludeDialog() }
        })
        col.addView(exclCard)

        col.addView(TextView(this).apply {
            text = "包名：${packageName}（固定签名可免卸载覆盖升级）"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(16), 0, 0)
        })

        return scroll
    }

    private fun showExcludeDialog() {
        val input = EditText(this).apply {
            hint = "输入要排除的应用包名，如 com.example.test"
        }
        AlertDialog.Builder(this)
            .setTitle("管理排除应用")
            .setView(input)
            .setPositiveButton("添加") { _, _ ->
                val pkg = input.text.toString().trim()
                if (pkg.isNotEmpty()) {
                    val next = getExcludedPackages().toMutableSet()
                    next.add(pkg)
                    prefs.edit().putStringSet("excluded_pkgs", next).apply()
                    switchTab(2)
                }
            }
            .setNeutralButton("清空全部") { _, _ ->
                prefs.edit().remove("excluded_pkgs").apply()
                switchTab(2)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun buildDiagnosticsView(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(20))
        }
        scroll.addView(col)

        col.addView(TextView(this).apply {
            text = "网络诊断与增量核对"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        })

        col.addView(TextView(this).apply {
            text = "说明：点击「记录基线快照」锁定当前时间点各 APP 流量；运行测试一段时间后点击「对比净增量」，可精确看到每个用户/系统 APP 实际新增消耗了多少流量。"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            background = cardBg("#FFFFFF", 12, "#E2E8F0")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, dp(14)) }
        })

        col.addView(TextView(this).apply {
            text = "当前连接：${repo.getCurrentNetworkLabel()}"
            textSize = 15f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1D4ED8"))
            setPadding(0, dp(6), 0, dp(14))
        })

        val resultTv = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            background = cardBg("#FFFFFF", 12, "#E2E8F0")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            val savedTime = prefs.getLong("snapshot_time", 0L)
            text = if (savedTime > 0L) {
                val fmtTime = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(savedTime))
                "已有基线快照：$fmtTime\n点击下方「对比净增量」查看区间消耗。"
            } else {
                "尚未记录基线快照。"
            }
        }

        col.addView(Button(this).apply {
            text = "1. 记录基线快照（开始测算）"
            setOnClickListener {
                if (!repo.hasUsagePermission()) {
                    Toast.makeText(context, "请先开启使用情况访问权限", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                saveBaselineSnapshot()
                val fmtTime = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                resultTv.text = "已记录基线快照：$fmtTime\n请正常使用/测试一段时间后再点击「对比净增量」。"
            }
        })

        col.addView(Button(this).apply {
            text = "2. 对比净增量（结束测算）"
            setOnClickListener {
                if (!repo.hasUsagePermission()) {
                    Toast.makeText(context, "请先开启使用情况访问权限", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                resultTv.text = computeSnapshotDelta()
            }
        })

        col.addView(resultTv.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, 0) }
        })

        return scroll
    }

    private fun saveBaselineSnapshot() {
        val now = System.currentTimeMillis()
        val (startMs, endMs) = repo.getTimeRange(SessionRange.THIS_MONTH, getResetHour())
        val apps = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages())
        val arr = JSONArray()
        apps.forEach {
            val obj = JSONObject()
            obj.put("uid", it.uid)
            obj.put("name", it.appName)
            obj.put("sys", it.isSystemApp)
            obj.put("m", it.mobileTotal)
            obj.put("w", it.wifiTotal)
            arr.put(obj)
        }
        prefs.edit()
            .putLong("snapshot_time", now)
            .putString("snapshot_json", arr.toString())
            .apply()
    }

    private fun computeSnapshotDelta(): String {
        val savedTime = prefs.getLong("snapshot_time", 0L)
        val rawJson = prefs.getString("snapshot_json", null)
        if (savedTime == 0L || rawJson == null) return "请先点击「记录基线快照」。"

        val baseMap = mutableMapOf<Int, Pair<Long, Long>>()
        val arr = JSONArray(rawJson)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            baseMap[o.getInt("uid")] = o.getLong("m") to o.getLong("w")
        }

        val (startMs, endMs) = repo.getTimeRange(SessionRange.THIS_MONTH, getResetHour())
        val current = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages())

        data class DeltaRow(val name: String, val isSys: Boolean, val dm: Long, val dw: Long) {
            val total: Long get() = dm + dw
        }

        val deltas = current.mapNotNull { item ->
            val (bm, bw) = baseMap[item.uid] ?: (0L to 0L)
            val dm = (item.mobileTotal - bm).coerceAtLeast(0L)
            val dw = (item.wifiTotal - bw).coerceAtLeast(0L)
            if (dm + dw > 0L) DeltaRow(item.appName, item.isSystemApp, dm, dw) else null
        }.sortedByDescending { it.total }

        val userSum = deltas.filter { !it.isSys }.sumOf { it.total }
        val sysSum = deltas.filter { it.isSys }.sumOf { it.total }
        val fmtStart = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(savedTime))
        val fmtEnd = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        return buildString {
            appendLine("测算区间：$fmtStart → $fmtEnd")
            appendLine("新增总计：${fmtBytes(userSum + sysSum)}")
            appendLine("  用户APP新增：${fmtBytes(userSum)}")
            appendLine("  系统APP新增：${fmtBytes(sysSum)}")
            appendLine("------------------------------------")
            if (deltas.isEmpty()) {
                append("该时间段内暂无检测到新增流量（Android 系统统计通常有 1~3 分钟聚合延迟）。")
            } else {
                deltas.take(25).forEach {
                    val tag = if (it.isSys) "[系统]" else "[用户]"
                    appendLine("$tag ${it.name}: +${fmtBytes(it.total)} (移动 ${fmtBytes(it.dm)} / WiFi ${fmtBytes(it.dw)})")
                }
            }
        }
    }

    private fun buildPermissionBanner(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#FEF3C7", 14, "#F59E0B")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(10), 0, dp(10)) }

            addView(TextView(context).apply {
                text = "需要先授予「使用情况访问权限」，才能统计所有用户 APP 与系统 APP 的流量明细。"
                textSize = 13f
                setTextColor(Color.parseColor("#92400E"))
            })
            addView(Button(context).apply {
                text = "去开启权限"
                setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            })
        }
    }

    private fun bytesForFilter(item: AppTrafficItem, filter: NetworkFilter): Long = when (filter) {
        NetworkFilter.ALL -> item.allTotal
        NetworkFilter.MOBILE -> item.mobileTotal
        NetworkFilter.WIFI -> item.wifiTotal
    }

    private fun fmtBytes(bytes: Long): String {
        val abs = if (bytes < 0) -bytes else bytes
        return when {
            abs >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            abs >= 1024L * 1024L -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
            abs >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun fmtSignedBytes(bytes: Long): String {
        val prefix = if (bytes > 0) "+" else ""
        return "$prefix${fmtBytes(bytes)}"
    }

    inner class AppTrafficAdapter(
        private val items: List<AppTrafficItem>,
        private val totalSum: Long,
        private val netFilter: NetworkFilter
    ) : RecyclerView.Adapter<AppTrafficAdapter.VH>() {

        inner class VH(val root: LinearLayout, val title: TextView, val sub: TextView, val bar: ProgressBar) :
            RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val box = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                background = cardBg("#FFFFFF", 12, "#E2E8F0")
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4), 0, dp(4)) }
            }
            val tvTitle = TextView(parent.context).apply {
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            }
            val tvSub = TextView(parent.context).apply {
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
                setPadding(0, dp(3), 0, dp(6))
            }
            val pb = ProgressBar(parent.context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6))
            }
            box.addView(tvTitle)
            box.addView(tvSub)
            box.addView(pb)
            return VH(box, tvTitle, tvSub, pb)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val bytes = bytesForFilter(item, netFilter)
            val tag = if (item.isSystemApp) "[系统]" else "[用户]"
            holder.title.text = "$tag ${item.appName}  ·  ${fmtBytes(bytes)}"
            holder.sub.text = when (netFilter) {
                NetworkFilter.MOBILE -> "${item.packageName} (UID:${item.uid}) | 移动 ↑${fmtBytes(item.mobileTx)} ↓${fmtBytes(item.mobileRx)}"
                NetworkFilter.WIFI -> "${item.packageName} (UID:${item.uid}) | Wi-Fi ↑${fmtBytes(item.wifiTx)} ↓${fmtBytes(item.wifiRx)}"
                NetworkFilter.ALL -> "${item.packageName} (UID:${item.uid}) | 移动 ${fmtBytes(item.mobileTotal)} · Wi-Fi ${fmtBytes(item.wifiTotal)}"
            }
            val pct = if (totalSum > 0) ((bytes * 1000L) / totalSum).toInt().coerceIn(5, 1000) else 0
            holder.bar.progress = pct
        }
    }
}
