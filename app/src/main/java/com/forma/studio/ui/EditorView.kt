package com.forma.studio.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.forma.studio.model.Element
import com.forma.studio.model.Scene
import com.forma.studio.render.Resolver
import com.forma.studio.render.SceneRenderer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Холст редактора: рисует сцену, выделение, сетку и обрабатывает перетаскивание и изменение размера. */
class EditorView(context: Context, private val resolver: Resolver) : View(context) {

    var scene: Scene? = null
    var selected: Element? = null
    var preview: Boolean = false
    var snap: Boolean = true
    var onSelect: ((Element?) -> Unit)? = null
    var onChanged: (() -> Unit)? = null

    private val frame = RectF()
    private val startTime = System.currentTimeMillis()
    private var mode = 0
    private var moved = false
    private var lastX = 0f
    private var lastY = 0f

    private val gridPaint = Paint()
    private val selPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        gridPaint.color = 0x22FFFFFF
        gridPaint.strokeWidth = 1f
        selPaint.style = Paint.Style.STROKE
        selPaint.strokeWidth = context.dp(2).toFloat()
        selPaint.color = Ds.ACCENT
        handlePaint.color = Color.WHITE
        framePaint.style = Paint.Style.STROKE
        framePaint.strokeWidth = context.dp(1).toFloat()
        framePaint.color = Ds.LINE
    }

    private fun computeFrame(s: Scene) {
        val pad = context.dp(14).toFloat()
        val availW = width - pad * 2
        val availH = height - pad * 2
        var fw = availW
        var fh = fw / s.aspect
        if (fh > availH) {
            fh = availH
            fw = fh * s.aspect
        }
        val left = (width - fw) / 2f
        val top = (height - fh) / 2f
        frame.set(left, top, left + fw, top + fh)
    }

    override fun onDraw(canvas: Canvas) {
        val s = scene ?: return
        computeFrame(s)
        canvas.drawColor(Ds.BG)

        val radius = context.dp(22).toFloat()
        canvas.save()
        val clip = Path()
        clip.addRoundRect(frame, radius, radius, Path.Direction.CW)
        canvas.clipPath(clip)
        canvas.translate(frame.left, frame.top)
        SceneRenderer.draw(canvas, s, frame.width(), frame.height(), System.currentTimeMillis() - startTime, resolver)
        canvas.restore()
        canvas.drawRoundRect(frame, radius, radius, framePaint)

        if (!preview) {
            if (snap) drawGrid(canvas)
            val sel = selected
            if (sel != null && sel.visible) drawSelection(canvas, sel)
        }
        if (preview || s.hasAnimation()) postInvalidateOnAnimation()
    }

    private fun drawGrid(canvas: Canvas) {
        for (i in 1 until 10) {
            val x = frame.left + frame.width() * i / 10f
            val y = frame.top + frame.height() * i / 10f
            canvas.drawLine(x, frame.top, x, frame.bottom, gridPaint)
            canvas.drawLine(frame.left, y, frame.right, y, gridPaint)
        }
    }

    private fun drawSelection(canvas: Canvas, e: Element) {
        val cx = frame.left + (e.x + e.w / 2f) * frame.width()
        val cy = frame.top + (e.y + e.h / 2f) * frame.height()
        val hw = e.w * frame.width() / 2f
        val hh = e.h * frame.height() / 2f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(e.rot)
        canvas.drawRect(-hw, -hh, hw, hh, selPaint)
        if (!e.locked) canvas.drawCircle(hw, hh, context.dp(9).toFloat(), handlePaint)
        canvas.restore()
    }

    private fun hit(e: Element, px: Float, py: Float): Boolean {
        val cx = frame.left + (e.x + e.w / 2f) * frame.width()
        val cy = frame.top + (e.y + e.h / 2f) * frame.height()
        val a = Math.toRadians(-e.rot.toDouble())
        val dx = px - cx
        val dy = py - cy
        val lx = (dx * cos(a) - dy * sin(a)).toFloat()
        val ly = (dx * sin(a) + dy * cos(a)).toFloat()
        val pad = context.dp(8).toFloat()
        return abs(lx) <= e.w * frame.width() / 2f + pad && abs(ly) <= e.h * frame.height() / 2f + pad
    }

    private fun topHit(s: Scene, px: Float, py: Float): Element? {
        for (i in s.elements.indices.reversed()) {
            val e = s.elements[i]
            if (e.visible && !e.locked && hit(e, px, py)) return e
        }
        return null
    }

    private fun nearHandle(e: Element, px: Float, py: Float): Boolean {
        val cx = frame.left + (e.x + e.w / 2f) * frame.width()
        val cy = frame.top + (e.y + e.h / 2f) * frame.height()
        val hw = e.w * frame.width() / 2f
        val hh = e.h * frame.height() / 2f
        val r = Math.toRadians(e.rot.toDouble())
        val hx = cx + (hw * cos(r) - hh * sin(r)).toFloat()
        val hy = cy + (hw * sin(r) + hh * cos(r)).toFloat()
        return hypot(px - hx, py - hy) < context.dp(26)
    }

    private fun snapValue(v: Float): Float = (v / 0.025f).roundToInt() * 0.025f

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (preview) return false
        val s = scene ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val sel = selected
                moved = false
                if (sel != null && !sel.locked && sel.visible && nearHandle(sel, ev.x, ev.y)) {
                    mode = 2
                } else {
                    val h = topHit(s, ev.x, ev.y)
                    if (h !== selected) {
                        selected = h
                        onSelect?.invoke(h)
                    }
                    mode = if (h != null) 1 else 0
                }
                lastX = ev.x
                lastY = ev.y
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val sel = selected
                if (sel != null && mode != 0 && frame.width() > 0f) {
                    val dxf = (ev.x - lastX) / frame.width()
                    val dyf = (ev.y - lastY) / frame.height()
                    if (mode == 1) {
                        sel.x += dxf
                        sel.y += dyf
                    } else {
                        sel.w = max(0.02f, sel.w + dxf)
                        sel.h = max(0.01f, sel.h + dyf)
                    }
                    lastX = ev.x
                    lastY = ev.y
                    moved = true
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val sel = selected
                if (sel != null && moved) {
                    if (snap) {
                        sel.x = snapValue(sel.x)
                        sel.y = snapValue(sel.y)
                        sel.w = max(0.025f, snapValue(sel.w))
                        sel.h = max(0.025f, snapValue(sel.h))
                    }
                    onChanged?.invoke()
                    invalidate()
                }
                mode = 0
            }
        }
        return true
    }
}
