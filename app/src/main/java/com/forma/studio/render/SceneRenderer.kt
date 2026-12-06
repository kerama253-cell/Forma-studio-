package com.forma.studio.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.forma.studio.model.Element
import com.forma.studio.model.Project
import com.forma.studio.model.Scene
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Источник внешних данных для рендера: вложенные виджеты и значки приложений. */
interface Resolver {
    fun widgetScene(id: String): Scene?
    fun appIcon(pkg: String): Drawable?
}

object NullResolver : Resolver {
    override fun widgetScene(id: String): Scene? = null
    override fun appIcon(pkg: String): Drawable? = null
}

class AppResolver(private val context: Context, private val project: Project?) : Resolver {
    private val icons = HashMap<String, Drawable>()

    override fun widgetScene(id: String): Scene? = project?.widgets?.firstOrNull { it.id == id }

    override fun appIcon(pkg: String): Drawable? {
        if (pkg.isEmpty()) return null
        val cached = icons[pkg]
        if (cached != null) return cached
        return try {
            val d = context.packageManager.getApplicationIcon(pkg)
            icons[pkg] = d
            d
        } catch (e: Exception) {
            null
        }
    }
}

/** Единый движок отрисовки: редактор, виджеты и живые обои рисуют сцены одним и тем же кодом. */
object SceneRenderer {

    fun draw(c: Canvas, scene: Scene, w: Float, h: Float, t: Long, r: Resolver, depth: Int = 0) {
        val bg = Paint()
        bg.shader = LinearGradient(0f, 0f, w, h, scene.bg, scene.bg2, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, bg)
        for (e in scene.elements) {
            if (e.visible) drawElement(c, e, w, h, t, r, depth)
        }
    }

    private fun tint(color: Int, factor: Float): Int {
        val a = (Color.alpha(color) * factor.coerceIn(0f, 1f)).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun format(pattern: String): String {
        return try {
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
        } catch (ex: Exception) {
            pattern
        }
    }

    private fun typeface(font: String): Typeface = when (font) {
        "thin" -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
        "light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        "bold" -> Typeface.create("sans-serif", Typeface.BOLD)
        else -> Typeface.create("sans-serif", Typeface.NORMAL)
    }

    private fun drawElement(c: Canvas, e: Element, w: Float, h: Float, t: Long, r: Resolver, depth: Int) {
        val sec = t / 1000f * e.speed
        var dx = 0f
        var dy = 0f
        var sc = 1f
        var ra = 0f
        var al = e.alpha
        when (e.anim) {
            "float" -> dy = sin(sec * 1.6f) * e.amp * 0.04f * h
            "drift" -> dx = sin(sec * 1.1f) * e.amp * 0.08f * w
            "pulse" -> sc = 1f + sin(sec * 2.2f) * e.amp * 0.12f
            "spin" -> ra = sec * 60f * e.amp
            "fade" -> al = e.alpha * (0.55f + 0.45f * sin(sec * 2f))
        }

        val hw = e.w * w / 2f
        val hh = e.h * h / 2f
        val rect = RectF(-hw, -hh, hw, hh)
        c.save()
        c.translate((e.x + e.w / 2f) * w + dx, (e.y + e.h / 2f) * h + dy)
        c.rotate(e.rot + ra)
        c.scale(sc, sc)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (e.fill2 != 0) {
            fillPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, tint(e.fill, al), tint(e.fill2, al), Shader.TileMode.CLAMP)
        } else {
            fillPaint.color = tint(e.fill, al)
        }
        val radius = e.corner.coerceIn(0f, 1f) * min(hw, hh)

        when (e.type) {
            "rect" -> {
                c.drawRoundRect(rect, radius, radius, fillPaint)
                drawStroke(c, e, rect, radius, w, al, false)
            }
            "oval" -> {
                c.drawOval(rect, fillPaint)
                drawStroke(c, e, rect, radius, w, al, true)
            }
            "glow" -> {
                val rad = max(max(hw, hh), 1f)
                val glow = Paint(Paint.ANTI_ALIAS_FLAG)
                val base = tint(e.fill, al)
                val edge = Color.argb(0, Color.red(base), Color.green(base), Color.blue(base))
                glow.shader = RadialGradient(0f, 0f, rad, base, edge, Shader.TileMode.CLAMP)
                c.drawCircle(0f, 0f, rad, glow)
            }
            "text", "clock", "date" -> drawText(c, e, rect, h, al)
            "icon" -> drawIcon(c, e, rect, radius, fillPaint, r, al)
            "widget" -> drawWidget(c, e, rect, radius, t, r, depth)
        }
        c.restore()
    }

    private fun drawStroke(c: Canvas, e: Element, rect: RectF, radius: Float, w: Float, al: Float, oval: Boolean) {
        if (e.strokeW <= 0f || e.stroke == 0) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(e.strokeW * w, 1f)
        p.color = tint(e.stroke, al)
        if (oval) c.drawOval(rect, p) else c.drawRoundRect(rect, radius, radius, p)
    }

    private fun drawText(c: Canvas, e: Element, rect: RectF, h: Float, al: Float) {
        val s = when (e.type) {
            "clock" -> format(if (e.text.isBlank()) "H:mm" else e.text)
            "date" -> format(if (e.text.isBlank()) "EEEE, d MMMM" else e.text)
            else -> e.text
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = tint(e.fill, al)
        p.textAlign = Paint.Align.CENTER
        p.typeface = typeface(e.font)
        p.textSize = max(e.textSize * h, 6f)
        var guard = 0
        while (p.measureText(s) > rect.width() && p.textSize > 6f && guard < 200) {
            p.textSize = p.textSize - 1f
            guard++
        }
        val fm = p.fontMetrics
        c.drawText(s, 0f, -(fm.ascent + fm.descent) / 2f, p)
    }

    private fun drawIcon(c: Canvas, e: Element, rect: RectF, radius: Float, plate: Paint, r: Resolver, al: Float) {
        c.drawRoundRect(rect, radius, radius, plate)
        val d = r.appIcon(e.ref)
        if (d != null) {
            val inset = min(rect.width(), rect.height()) * 0.12f
            d.setBounds((rect.left + inset).toInt(), (rect.top + inset).toInt(), (rect.right - inset).toInt(), (rect.bottom - inset).toInt())
            d.alpha = (al.coerceIn(0f, 1f) * 255).toInt()
            d.draw(c)
        }
    }

    private fun drawWidget(c: Canvas, e: Element, rect: RectF, radius: Float, t: Long, r: Resolver, depth: Int) {
        val sub = if (depth < 2) r.widgetScene(e.ref) else null
        if (sub == null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f
            p.color = 0x88FFFFFF.toInt()
            c.drawRoundRect(rect, radius, radius, p)
            return
        }
        c.save()
        val clip = Path()
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        c.clipPath(clip)
        c.translate(rect.left, rect.top)
        draw(c, sub, rect.width(), rect.height(), t, r, depth + 1)
        c.restore()
    }
}
