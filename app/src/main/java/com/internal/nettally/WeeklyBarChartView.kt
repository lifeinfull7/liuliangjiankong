package com.internal.nettally

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

class WeeklyBarChartView(context: Context) : View(context) {

    private var data: List<DailyBarData> = emptyList()
    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EEF2F7")
        strokeWidth = dp(1f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = dp(11f)
        textAlign = Paint.Align.CENTER
    }
    private val todayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D4ED8")
        textSize = dp(11f)
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = dp(10f)
        textAlign = Paint.Align.RIGHT
    }
    private val valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = dp(9f)
        textAlign = Paint.Align.CENTER
    }
    private val mobilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
    }
    private val wifiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#10B981")
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
    }
    private val rect = RectF()

    fun setData(items: List<DailyBarData>) {
        data = items
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return

        val leftPad = dp(42f)
        val rightPad = dp(10f)
        val topPad = dp(18f)
        val bottomPad = dp(26f)
        val chartW = width - leftPad - rightPad
        val chartH = height - topPad - bottomPad
        if (chartW <= 0f || chartH <= 0f) return

        val maxRaw = data.maxOfOrNull { max(it.mobileBytes, it.wifiBytes) } ?: 0L
        val maxScale = max(maxRaw.toFloat() * 1.12f, 50f * 1024f * 1024f)

        val steps = 3
        for (i in 0..steps) {
            val ratio = i.toFloat() / steps
            val y = topPad + chartH * (1f - ratio)
            canvas.drawLine(leftPad, y, width - rightPad, y, gridPaint)
            val valBytes = (maxScale * ratio).toLong()
            canvas.drawText(shortFmt(valBytes), leftPad - dp(6f), y + dp(3.5f), axisTextPaint)
        }

        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val todayIndex = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY

        val groupW = chartW / data.size
        val barW = (groupW * 0.27f).coerceAtMost(dp(12f))
        val gap = dp(3f)
        val corner = dp(4f)
        val baseY = topPad + chartH

        data.forEachIndexed { idx, item ->
            val cx = leftPad + groupW * (idx + 0.5f)
            val mH = if (item.mobileBytes > 0L) {
                max((item.mobileBytes / maxScale).coerceIn(0f, 1f) * chartH, dp(4f))
            } else 0f
            val wH = if (item.wifiBytes > 0L) {
                max((item.wifiBytes / maxScale).coerceIn(0f, 1f) * chartH, dp(4f))
            } else 0f

            if (mH > 0f) {
                rect.set(cx - barW - gap / 2f, baseY - mH, cx - gap / 2f, baseY)
                canvas.drawRoundRect(rect, corner, corner, mobilePaint)
            } else {
                rect.set(cx - barW - gap / 2f, baseY - dp(2f), cx - gap / 2f, baseY)
                canvas.drawRoundRect(rect, dp(1f), dp(1f), emptyPaint)
            }

            if (wH > 0f) {
                rect.set(cx + gap / 2f, baseY - wH, cx + barW + gap / 2f, baseY)
                canvas.drawRoundRect(rect, corner, corner, wifiPaint)
            } else {
                rect.set(cx + gap / 2f, baseY - dp(2f), cx + barW + gap / 2f, baseY)
                canvas.drawRoundRect(rect, dp(1f), dp(1f), emptyPaint)
            }

            val dayTotal = item.mobileBytes + item.wifiBytes
            if (dayTotal > 0L) {
                val topY = baseY - max(mH, wH) - dp(4f)
                canvas.drawText(shortFmt(dayTotal), cx, topY, valueTextPaint)
            }

            val labelPaint = if (idx == todayIndex) todayTextPaint else textPaint
            val shortLabel = item.label.replace("周", "")
            canvas.drawText(shortLabel, cx, height - dp(6f), labelPaint)
        }
    }

    private fun shortFmt(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format(Locale.US, "%.1fG", gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return String.format(Locale.US, "%.0fM", mb)
        return "0"
    }
}
