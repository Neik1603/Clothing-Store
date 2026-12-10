package com.example.clothingstore.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.ceil

class BarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var bars: List<Pair<String, Double>> = emptyList()
    private var selIndex = -1
    private val dp = resources.displayMetrics.density
    private val rect = RectF()

    private val paintNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF80CBC4.toInt() }
    private val paintHigh = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00897B.toInt() }
    private val paintSel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF9A825.toInt() }
    private val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF757575.toInt()
        textSize = 11 * dp
        textAlign = Paint.Align.CENTER
    }
    private val paintTip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00897B.toInt()
        textSize = 12 * dp
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    fun setData(list: List<Pair<String, Double>>) {
        bars = list
        selIndex = -1
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val maxV = bars.maxOfOrNull { it.second } ?: 0.0
        if (bars.isEmpty() || maxV <= 0.0) {
            canvas.drawText("Chưa có đơn hàng trong khoảng này", w / 2, h / 2, paintLabel)
            return
        }
        val topPad = 28 * dp
        val bottomPad = 22 * dp
        val side = 6 * dp
        val chartH = h - topPad - bottomPad
        val slot = (w - 2 * side) / bars.size
        val barW = slot * 0.6f
        val step = ceil(bars.size / 7.0).toInt().coerceAtLeast(1)
        val maxIdx = bars.indices.maxByOrNull { bars[it].second } ?: 0

        bars.forEachIndexed { i, bar ->
            val cx = side + slot * i + slot / 2
            val minH = if (bar.second > 0) 3 * dp else 0f
            val bh = (bar.second / maxV * chartH).toFloat().coerceAtLeast(minH)
            rect.set(cx - barW / 2, topPad + chartH - bh, cx + barW / 2, topPad + chartH)
            val paint = when {
                i == selIndex -> paintSel
                i == maxIdx -> paintHigh
                else -> paintNormal
            }
            canvas.drawRoundRect(rect, 4 * dp, 4 * dp, paint)
            if (i % step == 0) canvas.drawText(bar.first, cx, h - 6 * dp, paintLabel)
        }

        if (selIndex in bars.indices) {
            val cx = side + slot * selIndex + slot / 2
            canvas.drawText(
                Money.format(bars[selIndex].second),
                cx.coerceIn(60 * dp, w - 60 * dp),
                16 * dp,
                paintTip
            )
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (bars.isEmpty()) return super.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val slot = (width - 12 * dp) / bars.size
                selIndex = ((e.x - 6 * dp) / slot).toInt().coerceIn(0, bars.size - 1)
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}