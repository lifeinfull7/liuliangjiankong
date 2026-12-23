package com.internal.nettally

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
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
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var repo: TrafficRepository
    private lateinit var contentContainer: FrameLayout
    private lateinit var navItems: List<Pair<LinearLayout, Pair<NavIconView, TextView>>>

    private var currentTab = 0 // 0=总览, 1=月度, 2=应用, 3=测算, 4=设置
    private var selectedRange = SessionRange.TODAY
    private var selectedNet = NetworkFilter.ALL
    private var selectedAppCategory = AppTypeFilter.ALL
    private var currentAppList: List<AppTrafficItem> = emptyList()
    private var selectedMonthYear = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedMonthIndex = Calendar.getInstance().get(Calendar.MONTH)
    private var monthlyNetFilter = NetworkFilter.ALL
    private val monthlyCache = HashMap<Int, List<MonthlyBarData>>()

    private data class DeltaRow(
        val name: String,
        val pkg: String,
        val isSys: Boolean,
        val dm: Long,
        val dw: Long
    ) {
        val total: Long get() = dm + dw
    }

    private val iconCache = HashMap<String, Drawable>()
    private val prefs by lazy { getSharedPreferences("nettally_prefs", Context.MODE_PRIVATE) }

    private var selectedLang: AppLanguage = AppLanguage.AUTO
    private lateinit var str: AppStrings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = TrafficRepository(this)
        reloadStrings()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F4F6FA"))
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
        reloadStrings()
        monthlyCache.clear()
        updateNavLabels()
        switchTab(currentTab)
    }

    private fun reloadStrings() {
        selectedLang = AppLanguage.fromCode(prefs.getString("app_lang", AppLanguage.AUTO.code))
        str = AppStrings(selectedLang)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Float): Float = v * resources.displayMetrics.density

    private fun roundedBg(fillHex: String, radiusDp: Int = 16, strokeHex: String? = null, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dpf(radiusDp.toFloat())
            if (strokeHex != null) setStroke(dp(strokeDp), Color.parseColor(strokeHex))
        }
    }

    private fun pillButton(
        label: String,
        bgHex: String = "#2563EB",
        textHex: String = "#FFFFFF",
        strokeHex: String? = null,
        radiusDp: Int = 12,
        textSp: Float = 13.5f,
        padH: Int = 14,
        padV: Int = 10,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = textSp
            setTextColor(Color.parseColor(textHex))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = roundedBg(bgHex, radiusDp, strokeHex)
            setPadding(dp(padH), dp(padV), dp(padH), dp(padV))
            setOnClickListener { onClick() }
        }
    }

    private fun navLabelList(): List<String> = listOf(
        str.navHome,
        str.navMonthly,
        str.navApps,
        str.navMeasure,
        str.navSettings
    )

    private fun updateNavLabels() {
        if (!::navItems.isInitialized) return
        val labels = navLabelList()
        navItems.forEachIndexed { idx, pair ->
            pair.second.second.text = labels[idx]
        }
    }

    private fun buildBottomNav(): LinearLayout {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            elevation = dpf(10f)
        }
        wrapper.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#E8EDF5"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(6), dp(4), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val labels = navLabelList()
        navItems = labels.mapIndexed { idx, title ->
            val icon = NavIconView(this, idx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(21), dp(21))
            }
            val tv = TextView(this).apply {
                text = title
                textSize = 10.5f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(6), dp(2), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(icon)
                addView(tv)
                setOnClickListener { switchTab(idx) }
            }
            bar.addView(item)
            item to (icon to tv)
        }
        wrapper.addView(bar)
        return wrapper
    }

    private fun switchTab(index: Int) {
        currentTab = index
        navItems.forEachIndexed { idx, pair ->
            val box = pair.first
            val icon = pair.second.first
            val tv = pair.second.second
            val active = idx == index
            icon.setSelectedState(active)
            if (active) {
                tv.setTextColor(Color.parseColor("#2563EB"))
                tv.setTypeface(null, Typeface.BOLD)
                box.background = roundedBg("#EFF6FF", 14)
            } else {
                tv.setTextColor(Color.parseColor("#64748B"))
                tv.setTypeface(null, Typeface.NORMAL)
                box.background = null
            }
        }
        contentContainer.removeAllViews()
        val view = when (index) {
            0 -> buildHomeView()
            1 -> buildMonthlyView()
            2 -> buildAppsView()
            3 -> buildDiagnosticsView()
            else -> buildSettingsView()
        }
        contentContainer.addView(view)
    }

    private fun getExcludedPackages(): Set<String> =
        prefs.getStringSet("excluded_pkgs", emptySet()) ?: emptySet()

    private fun getResetHour(): Int = prefs.getInt("reset_hour", 0)

    private fun getAppIcon(packageName: String, isSystemApp: Boolean): Drawable {
        val cacheKey = "${str.effectiveLang.code}|$packageName"
        iconCache[cacheKey]?.let { return it }
        val loaded: Drawable = try {
            packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            val (badgeText, colorHex) = when (packageName) {
                "uid.0" -> str.badgeSys to "#64748B"
                "uid.tethering" -> str.badgeHotspot to "#0EA5E9"
                "uid.removed" -> str.badgeRemoved to "#94A3B8"
                else -> (if (isSystemApp) "SYS" else "APP") to (if (isSystemApp) "#F59E0B" else "#3B82F6")
            }
            createFallbackIcon(badgeText, colorHex)
        }
        iconCache[cacheKey] = loaded
        return loaded
    }

    private fun createFallbackIcon(label: String, bgHex: String): Drawable {
        val size = dp(42)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(bgHex) }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), dpf(11f), dpf(11f), paint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dpf(if (label.length <= 2) 13f else 10.5f)
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, size / 2f, baseline, textPaint)
        return BitmapDrawable(resources, bmp)
    }

    // ==================== TAB 0: 总览 ====================
    private fun buildHomeView(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(20))
        }
        scroll.addView(col)

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(12))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.homeTitle
                textSize = 24f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = str.currentNetwork(repo.getCurrentNetworkLabel(str))
                textSize = 12.5f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
        }
        topRow.addView(titleCol)
        topRow.addView(pillButton(str.refresh, "#FFFFFF", "#334155", "#E2E8F0", 18, 12.5f, 14, 7) {
            monthlyCache.clear()
            switchTab(0)
            Toast.makeText(this, str.refreshedToast, Toast.LENGTH_SHORT).show()
        })
        col.addView(topRow)

        if (!repo.hasUsagePermission()) {
            col.addView(buildPermissionBanner())
        }

        val (startMs, endMs) = repo.getTimeRange(SessionRange.TODAY, getResetHour())
        val deviceSum = repo.getDeviceSummary(startMs, endMs)
        val apps = if (repo.hasUsagePermission()) {
            repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages(), str)
        } else emptyList()

        val cardRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(12))
        }

        fun heroCard(
            title: String,
            total: Long,
            tx: Long,
            rx: Long,
            bgHex: String,
            strokeHex: String,
            accentHex: String
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundedBg(bgHex, 20, strokeHex)
                setPadding(dp(15), dp(16), dp(15), dp(15))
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
                    textSize = 23f
                    setTextColor(Color.parseColor("#0F172A"))
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(6), 0, dp(10))
                })
                addView(TextView(context).apply {
                    text = str.upload(fmtBytes(tx))
                    textSize = 12f
                    setTextColor(Color.parseColor("#475569"))
                })
                addView(TextView(context).apply {
                    text = str.download(fmtBytes(rx))
                    textSize = 12f
                    setTextColor(Color.parseColor("#475569"))
                    setPadding(0, dp(2), 0, 0)
                })
            }
        }

        cardRow.addView(heroCard(str.netMobile, deviceSum.mobileTotal, deviceSum.mobileTx, deviceSum.mobileRx, "#FFF1F2", "#FECDD3", "#E11D48"))
        cardRow.addView(heroCard(str.netWifi, deviceSum.wifiTotal, deviceSum.wifiTx, deviceSum.wifiRx, "#ECFDF5", "#A7F3D0", "#059669"))
        col.addView(cardRow)

        val userMobile = apps.filter { !it.isSystemApp }.sumOf { it.mobileTotal }
        val sysMobile = apps.filter { it.isSystemApp }.sumOf { it.mobileTotal }
        val userWifi = apps.filter { !it.isSystemApp }.sumOf { it.wifiTotal }
        val sysWifi = apps.filter { it.isSystemApp }.sumOf { it.wifiTotal }
        val userTotal = userMobile + userWifi
        val sysTotal = sysMobile + sysWifi
        val combinedSum = userTotal + sysTotal

        val auditCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 20, "#E8EDF5")
            setPadding(dp(16), dp(16), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(14)) }
        }

        val auditHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        auditHead.addView(TextView(this).apply {
            text = str.homeAuditTitle
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        auditHead.addView(TextView(this).apply {
            text = str.viewDetails
            textSize = 13f
            setTextColor(Color.parseColor("#2563EB"))
            setTypeface(null, Typeface.BOLD)
            setOnClickListener {
                selectedAppCategory = AppTypeFilter.ALL
                switchTab(2)
            }
        })
        auditCard.addView(auditHead)

        val userRatio = if (combinedSum > 0L) userTotal.toFloat() / combinedSum.toFloat() else 0.5f
        auditCard.addView(DualRatioBarView(this, userRatio).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)).apply {
                setMargins(0, 0, 0, dp(12))
            }
        })

        fun splitBox(
            label: String,
            dotHex: String,
            totalBytes: Long,
            mBytes: Long,
            wBytes: Long,
            onTap: () -> Unit
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundedBg("#F8FAFC", 14, "#E8EDF5")
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                setOnClickListener { onTap() }
                addView(TextView(context).apply {
                    text = "● $label"
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(dotHex))
                })
                addView(TextView(context).apply {
                    text = fmtBytes(totalBytes)
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    setPadding(0, dp(4), 0, dp(4))
                })
                addView(TextView(context).apply {
                    text = "${str.mobileShortVal(fmtBytes(mBytes))}\n${str.wifiShortVal(fmtBytes(wBytes))}"
                    textSize = 11.5f
                    setTextColor(Color.parseColor("#64748B"))
                    setLineSpacing(dpf(2f), 1f)
                })
            }
        }

        val splitRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        splitRow.addView(splitBox(str.userApps, "#2563EB", userTotal, userMobile, userWifi) {
            selectedAppCategory = AppTypeFilter.USER_ONLY
            switchTab(2)
        })
        splitRow.addView(splitBox(str.sysApps, "#D97706", sysTotal, sysMobile, sysWifi) {
            selectedAppCategory = AppTypeFilter.SYSTEM_ONLY
            switchTab(2)
        })
        auditCard.addView(splitRow)

        val diffAll = (deviceSum.mobileTotal + deviceSum.wifiTotal) - combinedSum
        auditCard.addView(TextView(this).apply {
            text = str.homeDiffHint(fmtSignedBytes(diffAll))
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(4), dp(10), dp(4), 0)
            setLineSpacing(dpf(2f), 1f)
        })
        col.addView(auditCard)

        val chartCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 20, "#E8EDF5")
            setPadding(dp(16), dp(16), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(12)) }
        }
        val chartHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        chartHead.addView(TextView(this).apply {
            text = str.weeklyChartTitle
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        chartHead.addView(TextView(this).apply {
            text = str.legendMobile
            textSize = 12f
            setTextColor(Color.parseColor("#3B82F6"))
            setPadding(0, 0, dp(10), 0)
        })
        chartHead.addView(TextView(this).apply {
            text = str.legendWifi
            textSize = 12f
            setTextColor(Color.parseColor("#10B981"))
        })
        chartCard.addView(chartHead)

        chartCard.addView(WeeklyBarChartView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210))
            setData(repo.getWeeklySummary(str))
        })
        col.addView(chartCard)

        return scroll
    }

    // ==================== TAB 1: 月度统计 ====================
    private fun buildMonthlyView(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(20))
        }
        scroll.addView(col)

        val currentYear = Calendar.getInstance().get(Calendar.YEAR)

        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(12))
        }
        headRow.addView(TextView(this).apply {
            text = str.monthlyTitle
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val yearSwitcher = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E2E8F0")
            setPadding(dp(4), dp(3), dp(4), dp(3))
        }
        yearSwitcher.addView(TextView(this).apply {
            text = "‹"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#334155"))
            setPadding(dp(10), dp(2), dp(10), dp(2))
            setOnClickListener {
                selectedMonthYear -= 1
                selectedMonthIndex = 11
                switchTab(1)
            }
        })
        yearSwitcher.addView(TextView(this).apply {
            text = str.yearLabel(selectedMonthYear)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(4), 0, dp(4), 0)
        })
        val canGoNext = selectedMonthYear < currentYear
        yearSwitcher.addView(TextView(this).apply {
            text = "›"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (canGoNext) "#334155" else "#CBD5E1"))
            setPadding(dp(10), dp(2), dp(10), dp(2))
            setOnClickListener {
                if (canGoNext) {
                    selectedMonthYear += 1
                    val nowCal = Calendar.getInstance()
                    selectedMonthIndex = if (selectedMonthYear == nowCal.get(Calendar.YEAR)) nowCal.get(Calendar.MONTH) else 0
                    switchTab(1)
                }
            }
        })
        headRow.addView(yearSwitcher)
        col.addView(headRow)

        if (!repo.hasUsagePermission()) {
            col.addView(buildPermissionBanner())
            return scroll
        }

        val netRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBg("#E6ECF5", 14)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(12)) }
        }
        val netTabs = listOf(NetworkFilter.ALL, NetworkFilter.MOBILE, NetworkFilter.WIFI)
        netTabs.forEach { nf ->
            val sel = monthlyNetFilter == nf
            netRow.addView(TextView(this).apply {
                text = str.netFilterTab(nf)
                gravity = Gravity.CENTER
                textSize = 13f
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                if (sel) {
                    background = roundedBg("#FFFFFF", 10)
                    elevation = dpf(2f)
                    setTextColor(Color.parseColor("#2563EB"))
                    setTypeface(null, Typeface.BOLD)
                } else {
                    setTextColor(Color.parseColor("#64748B"))
                }
                setOnClickListener {
                    if (monthlyNetFilter != nf) {
                        monthlyNetFilter = nf
                        switchTab(1)
                    }
                }
            })
        }
        col.addView(netRow)

        val monthlyList = monthlyCache.getOrPut(selectedMonthYear) {
            repo.getYearlyMonthlySummary(selectedMonthYear, getExcludedPackages(), str)
        }

        fun uBytes(item: MonthlyBarData): Long = when (monthlyNetFilter) {
            NetworkFilter.ALL -> item.userTotal
            NetworkFilter.MOBILE -> item.userMobile
            NetworkFilter.WIFI -> item.userWifi
        }

        fun sBytes(item: MonthlyBarData): Long = when (monthlyNetFilter) {
            NetworkFilter.ALL -> item.sysTotal
            NetworkFilter.MOBILE -> item.sysMobile
            NetworkFilter.WIFI -> item.sysWifi
        }

        fun dBytes(item: MonthlyBarData): Long = when (monthlyNetFilter) {
            NetworkFilter.ALL -> item.deviceTotal
            NetworkFilter.MOBILE -> item.deviceMobile
            NetworkFilter.WIFI -> item.deviceWifi
        }

        val yearUserSum = monthlyList.sumOf { uBytes(it) }
        val yearSysSum = monthlyList.sumOf { sBytes(it) }

        val yearRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(12))
        }
        fun yearCard(title: String, bytes: Long, bgHex: String, strokeHex: String, accentHex: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundedBg(bgHex, 18, strokeHex)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                addView(TextView(context).apply {
                    text = title
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(accentHex))
                })
                addView(TextView(context).apply {
                    text = fmtBytes(bytes)
                    textSize = 20f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    setPadding(0, dp(5), 0, 0)
                })
            }
        }
        yearRow.addView(yearCard(str.yearUserTotal(selectedMonthYear), yearUserSum, "#EFF6FF", "#BFDBFE", "#2563EB"))
        yearRow.addView(yearCard(str.yearSysTotal(selectedMonthYear), yearSysSum, "#FFFBEB", "#FDE68A", "#D97706"))
        col.addView(yearRow)

        val chartCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 20, "#E8EDF5")
            setPadding(dp(14), dp(16), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(14)) }
        }
        val chartHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(8))
        }
        chartHead.addView(TextView(this).apply {
            text = str.monthlyChartTitle
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        chartHead.addView(TextView(this).apply {
            text = str.legendUser
            textSize = 11.5f
            setTextColor(Color.parseColor("#3B82F6"))
            setPadding(dp(6), 0, dp(8), 0)
        })
        chartHead.addView(TextView(this).apply {
            text = str.legendSys
            textSize = 11.5f
            setTextColor(Color.parseColor("#F59E0B"))
        })
        chartCard.addView(chartHead)

        val detailCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 18, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(14)) }
        }

        fun renderSelectedMonthDetail(idx: Int) {
            detailCard.removeAllViews()
            val item = monthlyList[idx]
            val uVal = uBytes(item)
            val sVal = sBytes(item)
            val sumVal = uVal + sVal
            val devVal = dBytes(item)

            detailCard.addView(TextView(this).apply {
                text = str.monthBreakdownTitle(item.year, item.month, str.netFilterLong(monthlyNetFilter))
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            detailCard.addView(TextView(this).apply {
                text = str.monthAppTotal(fmtBytes(sumVal))
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#1D4ED8"))
                setPadding(0, dp(6), 0, dp(10))
            })

            val ratio = if (sumVal > 0L) uVal.toFloat() / sumVal.toFloat() else 0.5f
            detailCard.addView(DualRatioBarView(this, ratio).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)).apply {
                    setMargins(0, 0, 0, dp(12))
                }
            })

            val subRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun subCell(title: String, colorHex: String, mainBytes: Long, detailText: String): LinearLayout {
                return LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = roundedBg("#F8FAFC", 12, "#E8EDF5")
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dp(4), 0, dp(4), 0)
                    }
                    addView(TextView(context).apply {
                        text = "● $title"
                        textSize = 12f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor(colorHex))
                    })
                    addView(TextView(context).apply {
                        text = fmtBytes(mainBytes)
                        textSize = 16.5f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#0F172A"))
                        setPadding(0, dp(3), 0, dp(3))
                    })
                    addView(TextView(context).apply {
                        text = detailText
                        textSize = 11.5f
                        setTextColor(Color.parseColor("#64748B"))
                    })
                }
            }

            subRow.addView(subCell(str.userAppShort, "#2563EB", uVal, "${str.mobileShortVal(fmtBytes(item.userMobile))}\n${str.wifiShortVal(fmtBytes(item.userWifi))}"))
            subRow.addView(subCell(str.sysAppShort, "#D97706", sVal, "${str.mobileShortVal(fmtBytes(item.sysMobile))}\n${str.wifiShortVal(fmtBytes(item.sysWifi))}"))
            detailCard.addView(subRow)

            detailCard.addView(TextView(this).apply {
                text = str.deviceTotalNote(fmtBytes(devVal))
                textSize = 11.5f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(dp(4), dp(8), dp(4), 0)
            })
        }

        val chartView = MonthlyBarChartView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220))
            setData(monthlyList, monthlyNetFilter, selectedMonthIndex)
            onMonthSelected = { idx ->
                selectedMonthIndex = idx
                renderSelectedMonthDetail(idx)
            }
        }
        chartCard.addView(chartView)
        col.addView(chartCard)

        renderSelectedMonthDetail(selectedMonthIndex)
        col.addView(detailCard)

        col.addView(TextView(this).apply {
            text = str.yearlyBreakdownTitle(selectedMonthYear)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(6), dp(2), dp(6), dp(8))
        })

        val nowCal = Calendar.getInstance()
        val maxMonthToShow = if (selectedMonthYear == nowCal.get(Calendar.YEAR)) nowCal.get(Calendar.MONTH) else 11
        for (idx in maxMonthToShow downTo 0) {
            val item = monthlyList[idx]
            val uVal = uBytes(item)
            val sVal = sBytes(item)
            val sumVal = uVal + sVal
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg("#FFFFFF", 14, "#E8EDF5")
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(dp(4), dp(3), dp(4), dp(3)) }
                setOnClickListener {
                    selectedMonthIndex = idx
                    chartView.setSelectedMonth(idx)
                    renderSelectedMonthDetail(idx)
                    scroll.smoothScrollTo(0, 0)
                }
            }
            rowCard.addView(TextView(this).apply {
                text = item.label
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            rowCard.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(context).apply {
                    text = str.monthRowSub(fmtBytes(uVal), fmtBytes(sVal))
                    textSize = 12f
                    setTextColor(Color.parseColor("#475569"))
                })
            })
            rowCard.addView(TextView(this).apply {
                text = fmtBytes(sumVal)
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(if (sumVal > 0L) "#2563EB" else "#94A3B8"))
            })
            col.addView(rowCard)
        }

        col.addView(TextView(this).apply {
            text = str.monthlyHistoryNote
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(6), dp(12), dp(6), dp(6))
            setLineSpacing(dpf(2f), 1f)
        })

        return scroll
    }

    // ==================== TAB 2: 应用列表 ====================
    private fun buildAppsView(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(20), dp(14), dp(6))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(10))
        }
        headerRow.addView(TextView(this).apply {
            text = str.appsTitle
            textSize = 23f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(pillButton(str.exportCsv, "#FFFFFF", "#334155", "#E2E8F0", 16, 12.5f, 12, 7) {
            exportCurrentCsv()
        })
        col.addView(headerRow)

        if (!repo.hasUsagePermission()) {
            col.addView(buildPermissionBanner())
            return col
        }

        val (startMs, endMs) = repo.getTimeRange(selectedRange, getResetHour())
        val raw = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages(), str)
        val nonZero = raw.filter { bytesForFilter(it, selectedNet) > 0L }
            .sortedByDescending { bytesForFilter(it, selectedNet) }
        val userApps = nonZero.filter { !it.isSystemApp }
        val sysApps = nonZero.filter { it.isSystemApp }

        val activeList = when (selectedAppCategory) {
            AppTypeFilter.ALL -> nonZero
            AppTypeFilter.USER_ONLY -> userApps
            AppTypeFilter.SYSTEM_ONLY -> sysApps
        }
        currentAppList = activeList

        val allAppsTotal = nonZero.sumOf { bytesForFilter(it, selectedNet) }
        val userAppsTotal = userApps.sumOf { bytesForFilter(it, selectedNet) }
        val sysAppsTotal = sysApps.sumOf { bytesForFilter(it, selectedNet) }
        val allMobileSum = nonZero.sumOf { it.mobileTotal }
        val allWifiSum = nonZero.sumOf { it.wifiTotal }

        // 总流量汇总卡片
        val totalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        }
        val totalTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        totalTopRow.addView(TextView(this).apply {
            text = str.rangeTotalTitle(str.rangeLabel(selectedRange), str.netFilterShort(selectedNet))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        totalTopRow.addView(TextView(this).apply {
            text = fmtBytes(allAppsTotal)
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F766E"))
        })
        totalCard.addView(totalTopRow)
        totalCard.addView(TextView(this).apply {
            text = if (selectedNet == NetworkFilter.ALL) {
                "${str.monthRowSub(fmtBytes(userAppsTotal), fmtBytes(sysAppsTotal))}\n" +
                        "${str.mobileShortVal(fmtBytes(allMobileSum))}  ·  ${str.wifiShortVal(fmtBytes(allWifiSum))}"
            } else {
                str.monthRowSub(fmtBytes(userAppsTotal), fmtBytes(sysAppsTotal))
            }
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, dp(5), 0, 0)
            setLineSpacing(dpf(2f), 1f)
        })
        col.addView(totalCard)

        // 三段切换条：总流量 | 用户 | 系统
        val segmentBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBg("#E6ECF5", 14)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        }

        fun segBtn(title: String, selected: Boolean, activeColorHex: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = title
                gravity = Gravity.CENTER
                textSize = 12.5f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(4), dp(9), dp(4), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                if (selected) {
                    background = roundedBg("#FFFFFF", 11)
                    elevation = dpf(2f)
                    setTextColor(Color.parseColor(activeColorHex))
                    setTypeface(null, Typeface.BOLD)
                } else {
                    background = null
                    setTextColor(Color.parseColor("#64748B"))
                    setTypeface(null, Typeface.NORMAL)
                }
                setOnClickListener { onClick() }
            }
        }

        segmentBox.addView(segBtn(str.totalAppsCount(nonZero.size), selectedAppCategory == AppTypeFilter.ALL, "#0F766E") {
            if (selectedAppCategory != AppTypeFilter.ALL) {
                selectedAppCategory = AppTypeFilter.ALL
                switchTab(2)
            }
        })
        segmentBox.addView(segBtn(str.userAppsCount(userApps.size), selectedAppCategory == AppTypeFilter.USER_ONLY, "#2563EB") {
            if (selectedAppCategory != AppTypeFilter.USER_ONLY) {
                selectedAppCategory = AppTypeFilter.USER_ONLY
                switchTab(2)
            }
        })
        segmentBox.addView(segBtn(str.sysAppsCount(sysApps.size), selectedAppCategory == AppTypeFilter.SYSTEM_ONLY, "#D97706") {
            if (selectedAppCategory != AppTypeFilter.SYSTEM_ONLY) {
                selectedAppCategory = AppTypeFilter.SYSTEM_ONLY
                switchTab(2)
            }
        })
        col.addView(segmentBox)

        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }

        filterRow.addView(pillButton("${str.rangeLabel(selectedRange)} ▾", "#FFFFFF", "#0F172A", "#DCE3EE", 14, 12.5f, 12, 7) {
            showRangePicker()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(8), 0) }
        })

        val netGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.END
        }
        val netOptions = listOf(NetworkFilter.ALL, NetworkFilter.MOBILE, NetworkFilter.WIFI)
        netOptions.forEach { nf ->
            val isSel = selectedNet == nf
            netGroup.addView(
                pillButton(
                    str.netFilterShort(nf),
                    if (isSel) "#2563EB" else "#FFFFFF",
                    if (isSel) "#FFFFFF" else "#475569",
                    if (isSel) null else "#DCE3EE",
                    14,
                    12f,
                    11,
                    7
                ) {
                    if (selectedNet != nf) {
                        selectedNet = nf
                        switchTab(2)
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(dp(4), 0, 0, 0) }
                }
            )
        }
        filterRow.addView(netGroup)
        col.addView(filterRow)

        val sideTotal = activeList.sumOf { bytesForFilter(it, selectedNet) }
        val sideLabel = when (selectedAppCategory) {
            AppTypeFilter.ALL -> str.totalTraffic
            AppTypeFilter.USER_ONLY -> str.userApps
            AppTypeFilter.SYSTEM_ONLY -> str.sysApps
        }
        col.addView(TextView(this).apply {
            text = str.appsSummaryHint(str.rangeLabel(selectedRange), sideLabel, fmtBytes(sideTotal))
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(dp(4), dp(2), dp(4), dp(8))
        })

        if (activeList.isEmpty()) {
            col.addView(TextView(this).apply {
                text = str.noTrafficRecords
                gravity = Gravity.CENTER
                textSize = 14f
                setTextColor(Color.parseColor("#94A3B8"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            })
        } else {
            val rv = RecyclerView(this).apply {
                layoutManager = LinearLayoutManager(this@MainActivity)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                adapter = AppTrafficAdapter(
                    activeList,
                    sideTotal,
                    selectedNet,
                    selectedAppCategory == AppTypeFilter.ALL
                )
            }
            col.addView(rv)
        }
        return col
    }

    private fun showRangePicker() {
        val items = SessionRange.values()
        val labels = items.map { str.rangeLabel(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(str.pickRangeTitle)
            .setItems(labels) { _, which ->
                selectedRange = items[which]
                switchTab(2)
            }
            .show()
    }

    private fun copyPackageName(pkg: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("package_name", pkg))
        Toast.makeText(this, str.copiedPkgToast(pkg), Toast.LENGTH_SHORT).show()
    }

    private fun showAppDetailDialog(item: AppTrafficItem) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(8))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }
        top.addView(ImageView(this).apply {
            setImageDrawable(getAppIcon(item.packageName, item.isSystemApp))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, 0, dp(12), 0) }
        })
        top.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = item.appName
                textSize = 17f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = if (item.isSystemApp) str.sysApps else str.userApps
                textSize = 12f
                setTextColor(Color.parseColor(if (item.isSystemApp) "#D97706" else "#2563EB"))
            })
        })
        box.addView(top)

        box.addView(TextView(this).apply {
            text = buildString {
                appendLine("${str.netMobile}：${fmtBytes(item.mobileTotal)}")
                appendLine("  ${str.upload(fmtBytes(item.mobileTx))}  ·  ${str.download(fmtBytes(item.mobileRx))}")
                appendLine()
                appendLine("${str.netWifi}：${fmtBytes(item.wifiTotal)}")
                appendLine("  ${str.upload(fmtBytes(item.wifiTx))}  ·  ${str.download(fmtBytes(item.wifiRx))}")
                appendLine()
                append("UID：${item.uid}")
            }
            textSize = 13.5f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dpf(3f), 1f)
        })

        val pkgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg("#F8FAFC", 12, "#E2E8F0")
            setPadding(dp(12), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(10), 0, 0) }
            setOnClickListener { copyPackageName(item.packageName) }
        }
        pkgRow.addView(TextView(this).apply {
            text = str.pkgLabel(item.packageName)
            textSize = 12.5f
            setTextColor(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        pkgRow.addView(pillButton(str.copyBtn, "#EFF6FF", "#2563EB", null, 10, 12f, 10, 5) {
            copyPackageName(item.packageName)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(8), 0, 0, 0) }
        })
        box.addView(pkgRow)

        AlertDialog.Builder(this)
            .setView(box)
            .setPositiveButton(str.copyPkgBtn) { _, _ ->
                copyPackageName(item.packageName)
            }
            .setNegativeButton(str.closeBtn, null)
            .setNeutralButton(str.excludeAppBtn) { _, _ ->
                val next = getExcludedPackages().toMutableSet()
                next.add(item.packageName)
                prefs.edit().putStringSet("excluded_pkgs", next).apply()
                monthlyCache.clear()
                Toast.makeText(this, str.excludedAppToast(item.appName), Toast.LENGTH_SHORT).show()
                switchTab(2)
            }
            .show()
    }

    private fun exportCurrentCsv() {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val cat = when (selectedAppCategory) {
            AppTypeFilter.ALL -> "Total"
            AppTypeFilter.USER_ONLY -> "User"
            AppTypeFilter.SYSTEM_ONLY -> "System"
        }
        val file = File(getExternalFilesDir(null), "NetTally_${cat}_${selectedRange.name}_$ts.csv")
        file.bufferedWriter().use { out ->
            out.appendLine("type,app_name,package_name,uid,mobile_rx,mobile_tx,mobile_total,wifi_rx,wifi_tx,wifi_total,all_total")
            currentAppList.forEach {
                val t = if (it.isSystemApp) "system" else "user"
                val safeName = it.appName.replace("\"", "\"\"")
                out.appendLine("$t,\"$safeName\",${it.packageName},${it.uid},${it.mobileRx},${it.mobileTx},${it.mobileTotal},${it.wifiRx},${it.wifiTx},${it.wifiTotal},${it.allTotal}")
            }
        }
        AlertDialog.Builder(this)
            .setTitle(str.csvExportedTitle)
            .setMessage(str.csvExportedMsg(currentAppList.size, file.absolutePath))
            .setPositiveButton(str.okBtn, null)
            .show()
    }

    // ==================== TAB 3: 时段测算 ====================
    private fun buildDiagnosticsView(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(20))
        }
        scroll.addView(col)

        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(12))
        }
        headRow.addView(TextView(this).apply {
            text = str.measureTitle
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val netLabel = repo.getCurrentNetworkLabel(str)
        headRow.addView(TextView(this).apply {
            text = "● $netLabel"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (netLabel == str.netWifi) "#059669" else "#2563EB"))
            background = roundedBg(if (netLabel == str.netWifi) "#ECFDF5" else "#EFF6FF", 16)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        })
        col.addView(headRow)

        col.addView(TextView(this).apply {
            text = str.measureGuide
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setLineSpacing(dpf(4f), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(14)) }
        })

        val resultContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(14), 0, 0) }
        }

        fun renderStatusHint(msg: String) {
            resultContainer.removeAllViews()
            resultContainer.addView(TextView(this).apply {
                text = msg
                textSize = 13.5f
                setTextColor(Color.parseColor("#475569"))
                background = roundedBg("#FFFFFF", 16, "#E8EDF5")
                setPadding(dp(16), dp(16), dp(16), dp(16))
                setLineSpacing(dpf(4f), 1f)
            })
        }

        val savedTime = prefs.getLong("snapshot_time", 0L)
        if (savedTime > 0L) {
            val fmtTime = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(savedTime))
            renderStatusHint(str.startedHint(fmtTime))
        } else {
            renderStatusHint(str.notStartedHint)
        }

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnRow.addView(pillButton(str.btnStartRecord, "#2563EB", "#FFFFFF", null, 14, 13.5f, 12, 13) {
            if (!repo.hasUsagePermission()) {
                Toast.makeText(this, str.permRequiredToast, Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            saveBaselineSnapshot()
            val fmtTime = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            renderStatusHint(str.recordedHint(fmtTime))
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(6), 0)
            }
        })

        btnRow.addView(pillButton(str.btnCheckDelta, "#059669", "#FFFFFF", null, 14, 13.5f, 12, 13) {
            if (!repo.hasUsagePermission()) {
                Toast.makeText(this, str.permRequiredToast, Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            renderDeltaResult(resultContainer)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(6), 0, 0, 0)
            }
        })

        col.addView(btnRow)
        col.addView(resultContainer)
        return scroll
    }

    private fun saveBaselineSnapshot() {
        val now = System.currentTimeMillis()
        val (startMs, endMs) = repo.getTimeRange(SessionRange.THIS_MONTH, getResetHour())
        val apps = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages(), str)
        val arr = JSONArray()
        apps.forEach {
            val obj = JSONObject()
            obj.put("uid", it.uid)
            obj.put("m", it.mobileTotal)
            obj.put("w", it.wifiTotal)
            arr.put(obj)
        }
        prefs.edit()
            .putLong("snapshot_time", now)
            .putString("snapshot_json", arr.toString())
            .apply()
    }

    private fun renderDeltaResult(container: LinearLayout) {
        container.removeAllViews()
        val savedTime = prefs.getLong("snapshot_time", 0L)
        val rawJson = prefs.getString("snapshot_json", null)
        if (savedTime == 0L || rawJson == null) {
            container.addView(TextView(this).apply {
                text = str.clickStartFirst
                textSize = 14f
                setTextColor(Color.parseColor("#475569"))
                background = roundedBg("#FFFFFF", 16, "#E8EDF5")
                setPadding(dp(16), dp(16), dp(16), dp(16))
            })
            return
        }

        val baseMap = mutableMapOf<Int, Pair<Long, Long>>()
        val arr = JSONArray(rawJson)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            baseMap[o.getInt("uid")] = o.getLong("m") to o.getLong("w")
        }

        val (startMs, endMs) = repo.getTimeRange(SessionRange.THIS_MONTH, getResetHour())
        val current = repo.getCombinedAppTraffic(startMs, endMs, getExcludedPackages(), str)

        val deltas = current.mapNotNull { item ->
            val (bm, bw) = baseMap[item.uid] ?: (0L to 0L)
            val dm = (item.mobileTotal - bm).coerceAtLeast(0L)
            val dw = (item.wifiTotal - bw).coerceAtLeast(0L)
            if (dm + dw > 0L) DeltaRow(item.appName, item.packageName, item.isSystemApp, dm, dw) else null
        }.sortedByDescending { it.total }

        val userSum = deltas.filter { !it.isSys }.sumOf { it.total }
        val sysSum = deltas.filter { it.isSys }.sumOf { it.total }
        val fmtStart = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(savedTime))
        val fmtEnd = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        val summaryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        }
        summaryCard.addView(TextView(this).apply {
            text = str.measurePeriod(fmtStart, fmtEnd)
            textSize = 12.5f
            setTextColor(Color.parseColor("#64748B"))
        })
        summaryCard.addView(TextView(this).apply {
            text = str.deltaTotalAdded(fmtBytes(userSum + sysSum))
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, dp(4), 0, dp(6))
        })
        summaryCard.addView(TextView(this).apply {
            text = str.deltaSplit(fmtBytes(userSum), fmtBytes(sysSum))
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
        })
        container.addView(summaryCard)

        if (deltas.isEmpty()) {
            container.addView(TextView(this).apply {
                text = str.deltaEmptyNote
                textSize = 13f
                setTextColor(Color.parseColor("#64748B"))
                background = roundedBg("#FFFFFF", 16, "#E8EDF5")
                setPadding(dp(14), dp(14), dp(14), dp(14))
            })
            return
        }

        deltas.take(30).forEach { row ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg("#FFFFFF", 14, "#E8EDF5")
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4), 0, dp(4)) }
                setOnLongClickListener {
                    copyPackageName(row.pkg)
                    true
                }
            }
            card.addView(ImageView(this).apply {
                setImageDrawable(getAppIcon(row.pkg, row.isSys))
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { setMargins(0, 0, dp(10), 0) }
            })
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(context).apply {
                    val tag = if (row.isSys) str.tagSys else str.tagUser
                    text = "[$tag] ${row.name}"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(context).apply {
                    text = "${str.mobileShortVal("+${fmtBytes(row.dm)}")} · ${str.wifiShortVal("+${fmtBytes(row.dw)}")}"
                    textSize = 12f
                    setTextColor(Color.parseColor("#64748B"))
                })
            }
            card.addView(info)
            card.addView(TextView(this).apply {
                text = "+${fmtBytes(row.total)}"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(if (row.isSys) "#D97706" else "#2563EB"))
                setPadding(dp(8), 0, 0, 0)
            })
            container.addView(card)
        }
    }

    // ==================== TAB 4: 设置（含 7 语言切换） ====================
    private fun buildSettingsView(): View {
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(20))
        }
        scroll.addView(col)

        col.addView(TextView(this).apply {
            text = str.settingsTitle
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(2), 0, dp(2), dp(14))
        })

        // 1. 权限卡
        val granted = repo.hasUsagePermission()
        val permCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(14), dp(14))
        }
        permCard.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.permTitle
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = if (granted) str.permGranted else str.permDenied
                textSize = 12.5f
                setTextColor(Color.parseColor(if (granted) "#059669" else "#DC2626"))
                setPadding(0, dp(3), 0, 0)
            })
        })
        permCard.addView(pillButton(str.goSettings, "#EFF6FF", "#2563EB", null, 12, 13f, 14, 8) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        col.addView(permCard)

        // 2. 语言切换卡
        val langCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, 0) }
        }
        langCard.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.langTitle
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = str.langSub
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
        })
        langCard.addView(pillButton("${str.currentLangDisplay(selectedLang)} ▾", "#F1F5F9", "#0F172A", null, 12, 12.5f, 12, 7) {
            showLanguageDialog()
        })
        col.addView(langCard)

        // 3. 统计设置卡
        val optCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, dp(12)) }
        }

        val resetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        resetRow.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.resetHourTitle
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = str.resetHourSub
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
        })
        resetRow.addView(pillButton(String.format(Locale.US, "%02d:00 ▾", getResetHour()), "#F1F5F9", "#0F172A", null, 12, 13f, 12, 7) {
            val hours = (0..23).map { String.format(Locale.US, "%02d:00", it) }.toTypedArray()
            AlertDialog.Builder(this@MainActivity)
                .setTitle(str.resetHourDialogTitle)
                .setItems(hours) { _, which ->
                    prefs.edit().putInt("reset_hour", which).apply()
                    switchTab(4)
                }
                .show()
        })
        optCard.addView(resetRow)

        optCard.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#EEF2F7"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        })

        val swRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        swRow.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.warnTitle
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = str.warnSub
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
        })
        swRow.addView(Switch(this).apply {
            isChecked = prefs.getBoolean("warn_enabled", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("warn_enabled", checked).apply()
            }
        })
        optCard.addView(swRow)
        col.addView(optCard)

        // 4. 排除应用卡
        val excluded = getExcludedPackages()
        val exclCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFFFF", 16, "#E8EDF5")
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val exclHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        exclHead.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = str.excludedTitle(excluded.size)
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            })
            addView(TextView(context).apply {
                text = str.excludedSub
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(2), 0, 0)
            })
        })
        exclHead.addView(pillButton(str.manageBtn, "#F1F5F9", "#334155", null, 12, 13f, 14, 7) {
            showExcludeDialog()
        })
        exclCard.addView(exclHead)

        if (excluded.isNotEmpty()) {
            exclCard.addView(TextView(this).apply {
                text = excluded.joinToString("\n")
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
                setPadding(0, dp(10), 0, 0)
            })
        }
        col.addView(exclCard)

        val verName = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.06"
        } catch (_: Exception) { "1.0.06" }

        col.addView(TextView(this).apply {
            text = str.versionFooter(verName)
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(20), 0, 0)
        })

        return scroll
    }

    private fun showLanguageDialog() {
        val langs = AppLanguage.values()
        val labels = langs.map {
            if (it == AppLanguage.AUTO) str.langFollowSystem else it.nativeName
        }.toTypedArray()
        val currentIdx = langs.indexOf(selectedLang).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle(str.langDialogTitle)
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosen = langs[which]
                prefs.edit().putString("app_lang", chosen.code).apply()
                reloadStrings()
                monthlyCache.clear()
                updateNavLabels()
                dialog.dismiss()
                switchTab(4)
            }
            .setNegativeButton(str.cancelBtn, null)
            .show()
    }

    private fun showExcludeDialog() {
        val input = EditText(this).apply {
            hint = str.excludeHint
        }
        AlertDialog.Builder(this)
            .setTitle(str.excludeDialogTitle)
            .setView(input)
            .setPositiveButton(str.addBtn) { _, _ ->
                val pkg = input.text.toString().trim()
                if (pkg.isNotEmpty()) {
                    val next = getExcludedPackages().toMutableSet()
                    next.add(pkg)
                    prefs.edit().putStringSet("excluded_pkgs", next).apply()
                    monthlyCache.clear()
                    switchTab(4)
                }
            }
            .setNeutralButton(str.clearAllBtn) { _, _ ->
                prefs.edit().remove("excluded_pkgs").apply()
                monthlyCache.clear()
                switchTab(4)
            }
            .setNegativeButton(str.cancelBtn, null)
            .show()
    }

    private fun buildPermissionBanner(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#FFFBEB", 16, "#FDE68A")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(4), 0, dp(4), dp(12)) }

            addView(TextView(context).apply {
                text = str.permBannerText
                textSize = 13f
                setTextColor(Color.parseColor("#92400E"))
                setPadding(0, 0, 0, dp(10))
            })
            addView(pillButton(str.permBannerBtn, "#D97706", "#FFFFFF", null, 10, 13f, 14, 9) {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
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
            abs >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            abs >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            abs >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun fmtSignedBytes(bytes: Long): String {
        val prefix = if (bytes > 0) "+" else ""
        return "$prefix${fmtBytes(bytes)}"
    }

    // ==================== 列表适配器 ====================
    private inner class AppTrafficAdapter(
        private val items: List<AppTrafficItem>,
        private val totalSum: Long,
        private val netFilter: NetworkFilter,
        private val showTypeBadge: Boolean
    ) : RecyclerView.Adapter<AppTrafficAdapter.VH>() {

        inner class VH(
            val root: LinearLayout,
            val icon: ImageView,
            val badgeTv: TextView,
            val nameTv: TextView,
            val totalTv: TextView,
            val subTv: TextView,
            val bar: SingleBarView
        ) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val card = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg("#FFFFFF", 16, "#E8EDF5")
                setPadding(dp(12), dp(11), dp(14), dp(11))
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4), 0, dp(4)) }
            }

            val iv = ImageView(parent.context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                    setMargins(0, 0, dp(12), 0)
                }
            }

            val rightCol = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val topRow = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val tvBadge = TextView(parent.context).apply {
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(5), dp(1), dp(5), dp(1))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, dp(6), 0) }
            }
            val tvName = TextView(parent.context).apply {
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvTotal = TextView(parent.context).apply {
                textSize = 14.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(8), 0, 0, 0)
            }
            topRow.addView(tvBadge)
            topRow.addView(tvName)
            topRow.addView(tvTotal)

            val tvSub = TextView(parent.context).apply {
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, dp(7))
            }

            val bar = SingleBarView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5))
            }

            rightCol.addView(topRow)
            rightCol.addView(tvSub)
            rightCol.addView(bar)

            card.addView(iv)
            card.addView(rightCol)
            return VH(card, iv, tvBadge, tvName, tvTotal, tvSub, bar)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            val bytes = bytesForFilter(item, netFilter)
            val accentHex = if (item.isSystemApp) "#D97706" else "#2563EB"
            val barHex = if (item.isSystemApp) "#F59E0B" else "#3B82F6"

            holder.icon.setImageDrawable(getAppIcon(item.packageName, item.isSystemApp))
            if (showTypeBadge) {
                holder.badgeTv.visibility = View.VISIBLE
                holder.badgeTv.text = if (item.isSystemApp) str.tagSys else str.tagUser
                holder.badgeTv.setTextColor(Color.parseColor(accentHex))
                holder.badgeTv.background = roundedBg(if (item.isSystemApp) "#FFFBEB" else "#EFF6FF", 6)
            } else {
                holder.badgeTv.visibility = View.GONE
            }

            holder.nameTv.text = item.appName
            holder.totalTv.text = fmtBytes(bytes)
            holder.totalTv.setTextColor(Color.parseColor(accentHex))

            holder.subTv.text = when (netFilter) {
                NetworkFilter.MOBILE -> "${str.upload(fmtBytes(item.mobileTx))}  ·  ${str.download(fmtBytes(item.mobileRx))}"
                NetworkFilter.WIFI -> "${str.upload(fmtBytes(item.wifiTx))}  ·  ${str.download(fmtBytes(item.wifiRx))}"
                NetworkFilter.ALL -> "${str.mobileShortVal(fmtBytes(item.mobileTotal))}  ·  ${str.wifiShortVal(fmtBytes(item.wifiTotal))}"
            }

            val ratio = if (totalSum > 0L) (bytes.toFloat() / totalSum.toFloat()).coerceIn(0.02f, 1f) else 0f
            holder.bar.setProgress(ratio, barHex)
            holder.root.setOnClickListener { showAppDetailDialog(item) }
            holder.root.setOnLongClickListener {
                copyPackageName(item.packageName)
                true
            }
        }
    }

    // ==================== 自定义绘制小组件 ====================
    class SingleBarView(context: Context) : View(context) {
        private var ratio = 0f
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEF2F7") }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6") }
        private val rect = RectF()

        fun setProgress(r: Float, hex: String) {
            ratio = r.coerceIn(0f, 1f)
            fillPaint.color = Color.parseColor(hex)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val h = height.toFloat()
            val w = width.toFloat()
            val rad = h / 2f
            rect.set(0f, 0f, w, h)
            canvas.drawRoundRect(rect, rad, rad, trackPaint)
            if (ratio > 0f) {
                rect.set(0f, 0f, (w * ratio).coerceAtLeast(h), h)
                canvas.drawRoundRect(rect, rad, rad, fillPaint)
            }
        }
    }

    class DualRatioBarView(context: Context, private val leftRatio: Float) : View(context) {
        private val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6") }
        private val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val rad = h / 2f
            rect.set(0f, 0f, w, h)
            canvas.drawRoundRect(rect, rad, rad, rightPaint)
            val lw = (w * leftRatio.coerceIn(0f, 1f))
            if (lw > 0f) {
                rect.set(0f, 0f, lw.coerceAtLeast(h), h)
                canvas.drawRoundRect(rect, rad, rad, leftPaint)
            }
        }
    }

    class NavIconView(context: Context, private val kind: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 1.9f * resources.displayMetrics.density
            color = Color.parseColor("#64748B")
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#64748B")
        }

        fun setSelectedState(active: Boolean) {
            val c = Color.parseColor(if (active) "#2563EB" else "#64748B")
            paint.color = c
            fillPaint.color = c
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            when (kind) {
                0 -> { // 柱状/总览图标
                    val r = w * 0.08f
                    canvas.drawRoundRect(RectF(w * 0.14f, h * 0.50f, w * 0.34f, h * 0.86f), r, r, fillPaint)
                    canvas.drawRoundRect(RectF(w * 0.40f, h * 0.18f, w * 0.60f, h * 0.86f), r, r, fillPaint)
                    canvas.drawRoundRect(RectF(w * 0.66f, h * 0.36f, w * 0.86f, h * 0.86f), r, r, fillPaint)
                }
                1 -> { // 日历/月度图标
                    val r = w * 0.12f
                    canvas.drawRoundRect(RectF(w * 0.14f, h * 0.22f, w * 0.86f, h * 0.86f), r, r, paint)
                    canvas.drawLine(w * 0.14f, h * 0.44f, w * 0.86f, h * 0.44f, paint)
                    canvas.drawLine(w * 0.34f, h * 0.12f, w * 0.34f, h * 0.28f, paint)
                    canvas.drawLine(w * 0.66f, h * 0.12f, w * 0.66f, h * 0.28f, paint)
                    canvas.drawCircle(w * 0.36f, h * 0.64f, w * 0.055f, fillPaint)
                    canvas.drawCircle(w * 0.64f, h * 0.64f, w * 0.055f, fillPaint)
                }
                2 -> { // 四宫格/应用图标
                    val r = w * 0.09f
                    canvas.drawRoundRect(RectF(w * 0.14f, h * 0.14f, w * 0.44f, h * 0.44f), r, r, paint)
                    canvas.drawRoundRect(RectF(w * 0.56f, h * 0.14f, w * 0.86f, h * 0.44f), r, r, paint)
                    canvas.drawRoundRect(RectF(w * 0.14f, h * 0.56f, w * 0.44f, h * 0.86f), r, r, paint)
                    canvas.drawRoundRect(RectF(w * 0.56f, h * 0.56f, w * 0.86f, h * 0.86f), r, r, paint)
                }
                3 -> { // 仪表/测算图标
                    canvas.drawCircle(w * 0.5f, h * 0.52f, w * 0.36f, paint)
                    canvas.drawLine(w * 0.5f, h * 0.52f, w * 0.68f, h * 0.34f, paint)
                    canvas.drawCircle(w * 0.5f, h * 0.52f, w * 0.06f, fillPaint)
                }
                else -> { // 设置滑块图标
                    canvas.drawLine(w * 0.15f, h * 0.32f, w * 0.85f, h * 0.32f, paint)
                    canvas.drawLine(w * 0.15f, h * 0.68f, w * 0.85f, h * 0.68f, paint)
                    canvas.drawCircle(w * 0.36f, h * 0.32f, w * 0.10f, fillPaint)
                    canvas.drawCircle(w * 0.64f, h * 0.68f, w * 0.10f, fillPaint)
                }
            }
        }
    }
}
