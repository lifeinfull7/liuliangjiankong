package com.internal.nettally

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

class MonthlyBarChartView(context: Context) : View(context) {

    private var data: List<MonthlyBarData> = emptyList()
    private var netFilter: NetworkFilter = NetworkFilter.ALL
    private var selectedIndex: Int = -1
    var onMonthSelected: ((Int) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private var downX = 0f
    private var downY = 0f

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EEF2F7")
        strokeWidth = dp(1f)
    }
    private val selectedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EFF6FF")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = dp(9.5f)
        textAlign = Paint.Align.CENTER
    }
    private val selectedTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        textSize = dp(10f)
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = dp(9.5f)
        textAlign = Paint.Align.RIGHT
    }
    private val valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = dp(8f)
        textAlign = Paint.Align.CENTER
    }
    private val selectedValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        textSize = dp(8.5f)
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val userPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
    }
    private val sysPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
    }
    private val rect = RectF()

    fun setData(items: List<MonthlyBarData>, filter: NetworkFilter, selectedMonthIdx: Int) {
        data = items
        netFilter = filter
        selectedIndex = selectedMonthIdx
        invalidate()
    }

    fun setSelectedMonth(idx: Int) {
        selectedIndex = idx
        invalidate()
    }

    private fun userBytes(item: MonthlyBarData): Long = when (netFilter) {
        NetworkFilter.ALL -> item.userTotal
        NetworkFilter.MOBILE -> item.userMobile
        NetworkFilter.WIFI -> item.userWifi
    }

    private fun sysBytes(item: MonthlyBarData): Long = when (netFilter) {
        NetworkFilter.ALL -> item.sysTotal
        NetworkFilter.MOBILE -> item.sysMobile
        NetworkFilter.WIFI -> item.sysWifi
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (data.isEmpty()) return super.onTouchEvent(event)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                if (dx < dp(16f) && dy < dp(16f)) {
                    val leftPad = dp(40f)
                    val rightPad = dp(8f)
                    val chartW = width - leftPad - rightPad
                    if (chartW > 0f) {
                        val relX = (event.x - leftPad).coerceIn(0f, chartW - 1f)
                        val idx = ((relX / chartW) * data.size).toInt().coerceIn(0, data.size - 1)
                        selectedIndex = idx
                        invalidate()
                        onMonthSelected?.invoke(idx)
                    }
                    performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return

        val leftPad = dp(40f)
        val rightPad = dp(8f)
        val topPad = dp(20f)
        val bottomPad = dp(26f)
        val chartW = width - leftPad - rightPad
        val chartH = height - topPad - bottomPad
        if (chartW <= 0f || chartH <= 0f) return

        val maxRaw = data.maxOfOrNull { max(userBytes(it), sysBytes(it)) } ?: 0L
        val maxScale = max(maxRaw.toFloat() * 1.15f, 100f * 1024f * 1024f)

        val steps = 3
        for (i in 0..steps) {
            val ratio = i.toFloat() / steps
            val y = topPad + chartH * (1f - ratio)
            canvas.drawLine(leftPad, y, width - rightPad, y, gridPaint)
            val valBytes = (maxScale * ratio).toLong()
            canvas.drawText(shortFmt(valBytes), leftPad - dp(5f), y + dp(3.5f), axisTextPaint)
        }

        val groupW = chartW / data.size
        val barW = (groupW * 0.30f).coerceAtMost(dp(9f))
        val gap = dp(2f)
        val corner = dp(3f)
        val baseY = topPad + chartH

        data.forEachIndexed { idx, item ->
            val cx = leftPad + groupW * (idx + 0.5f)
            val isSel = idx == selectedIndex

            if (isSel) {
                rect.set(
                    leftPad + groupW * idx + dp(1.5f),
                    topPad - dp(4f),
                    leftPad + groupW * (idx + 1) - dp(1.5f),
                    height - dp(2f)
                )
                canvas.drawRoundRect(rect, dp(7f), dp(7f), selectedBgPaint)
            }

            val uBytes = userBytes(item)
            val sBytes = sysBytes(item)
            val uH = if (uBytes > 0L) max((uBytes / maxScale).coerceIn(0f, 1f) * chartH, dp(4f)) else 0f
            val sH = if (sBytes > 0L) max((sBytes / maxScale).coerceIn(0f, 1f) * chartH, dp(4f)) else 0f

            // 左侧柱：用户APP（蓝）
            if (uH > 0f) {
                rect.set(cx - barW - gap / 2f, baseY - uH, cx - gap / 2f, baseY)
                canvas.drawRoundRect(rect, corner, corner, userPaint)
            } else {
                rect.set(cx - barW - gap / 2f, baseY - dp(2f), cx - gap / 2f, baseY)
                canvas.drawRoundRect(rect, dp(1f), dp(1f), emptyPaint)
            }

            // 右侧柱：系统APP（橙）
            if (sH > 0f) {
                rect.set(cx + gap / 2f, baseY - sH, cx + barW + gap / 2f, baseY)
                canvas.drawRoundRect(rect, corner, corner, sysPaint)
            } else {
                rect.set(cx + gap / 2f, baseY - dp(2f), cx + barW + gap / 2f, baseY)
                canvas.drawRoundRect(rect, dp(1f), dp(1f), emptyPaint)
            }

            // 顶部总计标注
            val total = uBytes + sBytes
            if (total > 0L) {
                val topY = baseY - max(uH, sH) - dp(4f)
                val vPaint = if (isSel) selectedValuePaint else valueTextPaint
                canvas.drawText(shortFmt(total), cx, topY, vPaint)
            }

            val lPaint = if (isSel) selectedTextPaint else textPaint
            canvas.drawText("${item.month}月", cx, height - dp(7f), lPaint)
        }
    }

    private fun shortFmt(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 10.0) return String.format(Locale.US, "%.0fG", gb)
        if (gb >= 1.0) return String.format(Locale.US, "%.1fG", gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return String.format(Locale.US, "%.0fM", mb)
        return "0"
    }
}
