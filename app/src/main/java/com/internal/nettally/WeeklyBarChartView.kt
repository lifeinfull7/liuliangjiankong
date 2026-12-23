package com.internal.nettally

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.max

class WeeklyBarChartView(context: Context) : View(context) {

    private var data: List<DailyBarData> = emptyList()

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    private val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 26f
        textAlign = Paint.Align.RIGHT
    }
    private val mobilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
    }
    private val wifiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22C55E")
    }
    private val rect = RectF()

    fun setData(items: List<DailyBarData>) {
        data = items
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return

        val leftPad = 120f
        val rightPad = 24f
        val topPad = 30f
        val bottomPad = 60f
        val chartW = width - leftPad - rightPad
        val chartH = height - topPad - bottomPad
        if (chartW <= 0 || chartH <= 0) return

        val maxRaw = data.maxOfOrNull { max(it.mobileBytes, it.wifiBytes) } ?: 0L
        val maxScale = max(maxRaw.toFloat(), 50f * 1024f * 1024f)

        val steps = 4
        for (i in 0..steps) {
            val ratio = i.toFloat() / steps
            val y = topPad + chartH * (1f - ratio)
            canvas.drawLine(leftPad, y, width - rightPad, y, gridPaint)
            val valBytes = (maxScale * ratio).toLong()
            canvas.drawText(shortFmt(valBytes), leftPad - 14f, y + 8f, axisTextPaint)
        }

        val groupW = chartW / data.size
        val barW = (groupW * 0.28f).coerceAtMost(34f)
        val gap = 6f

        data.forEachIndexed { idx, item ->
            val cx = leftPad + groupW * (idx + 0.5f)
            val mH = (item.mobileBytes / maxScale).coerceIn(0f, 1f) * chartH
            val wH = (item.wifiBytes / maxScale).coerceIn(0f, 1f) * chartH

            rect.set(cx - barW - gap / 2, topPad + chartH - mH, cx - gap / 2, topPad + chartH)
            canvas.drawRoundRect(rect, 8f, 8f, mobilePaint)

            rect.set(cx + gap / 2, topPad + chartH - wH, cx + barW + gap / 2, topPad + chartH)
            canvas.drawRoundRect(rect, 8f, 8f, wifiPaint)

            canvas.drawText(item.label, cx, height - 16f, textPaint)
        }
    }

    private fun shortFmt(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format("%.1fG", gb)
        val mb = bytes / (1024.0 * 1024.0)
        return String.format("%.0fM", mb)
    }
}
