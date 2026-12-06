package com.forma.studio.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Дизайн-система FORMA Studio: цвета и готовые элементы интерфейса. */
object Ds {
    val BG: Int = 0xFF0B0B0C.toInt()
    val SURFACE: Int = 0xFF141416.toInt()
    val RAISED: Int = 0xFF1B1B1F.toInt()
    val LINE: Int = 0xFF26262A.toInt()
    val TEXT: Int = 0xFFF2F2F2.toInt()
    val MUTED: Int = 0xFF8A8A8A.toInt()
    val ACCENT: Int = 0xFF9B8CFF.toInt()
    val BRAND: IntArray = intArrayOf(0xFFF2F2F2.toInt(), 0xFF9B8CFF.toInt())

    val PALETTE: IntArray = intArrayOf(
        0xFF000000.toInt(), 0xFF111111.toInt(), 0xFFF2F2F2.toInt(), 0xFFFFFFFF.toInt(),
        0xFFFF7A3D.toInt(), 0xFFFF4FA3.toInt(), 0xFF8B5CF6.toInt(), 0xFF22D3EE.toInt(),
        0xFF4ADE80.toInt(), 0xFFFACC15.toInt(), 0xFFEF4444.toInt(), 0xFF3B82F6.toInt(),
        0x558B5CF6.toInt(), 0x66FFFFFF.toInt(), 0x99000000.toInt()
    )
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun roundedBg(context: Context, color: Int, radiusDp: Int, stroke: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(color)
    g.cornerRadius = context.dp(radiusDp).toFloat()
    if (stroke != 0) g.setStroke(context.dp(1), stroke)
    return g
}

fun brandBar(context: Context): GradientDrawable {
    val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, Ds.BRAND)
    g.cornerRadius = context.dp(3).toFloat()
    return g
}

@SuppressLint("ClickableViewAccessibility")
fun View.addPressEffect() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }
        false
    }
}

fun Activity.setupEdgeToEdge(root: View, onInsets: (Int, Int) -> Unit) {
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    root.setOnApplyWindowInsetsListener { _, insets ->
        onInsets(insets.systemWindowInsetTop, insets.systemWindowInsetBottom)
        insets
    }
}

fun label(context: Context, text: String, sizeSp: Float = 13f, color: Int = Ds.TEXT): TextView {
    val tv = TextView(context)
    tv.text = text
    tv.textSize = sizeSp
    tv.setTextColor(color)
    return tv
}

fun chip(context: Context, text: String, selected: Boolean, onClick: () -> Unit): TextView {
    val tv = TextView(context)
    tv.text = text
    tv.textSize = 13f
    tv.gravity = Gravity.CENTER
    tv.setPadding(context.dp(14), context.dp(9), context.dp(14), context.dp(9))
    tv.setTextColor(if (selected) Color.BLACK else Ds.TEXT)
    val fill = if (selected) Ds.TEXT else Ds.RAISED
    val line = if (selected) Ds.TEXT else Ds.LINE
    tv.background = roundedBg(context, fill, 14, line)
    tv.setOnClickListener { onClick() }
    tv.addPressEffect()
    return tv
}

fun hRow(context: Context, items: List<View>): HorizontalScrollView {
    val scroller = HorizontalScrollView(context)
    scroller.isHorizontalScrollBarEnabled = false
    val line = LinearLayout(context)
    line.orientation = LinearLayout.HORIZONTAL
    line.gravity = Gravity.CENTER_VERTICAL
    for (item in items) {
        val existing = item.layoutParams
        val lp = if (existing != null) {
            LinearLayout.LayoutParams(existing.width, existing.height)
        } else {
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        lp.rightMargin = context.dp(8)
        line.addView(item, lp)
    }
    scroller.addView(line)
    return scroller
}

fun swatch(context: Context, color: Int, selected: Boolean, onClick: () -> Unit): View {
    val v = View(context)
    val g = GradientDrawable()
    g.shape = GradientDrawable.OVAL
    g.setColor(color)
    g.setStroke(context.dp(2), if (selected) Color.WHITE else Ds.LINE)
    v.background = g
    v.layoutParams = LinearLayout.LayoutParams(context.dp(32), context.dp(32))
    v.setOnClickListener { onClick() }
    v.addPressEffect()
    return v
}

fun colorRow(context: Context, current: Int, withNone: Boolean, onPick: (Int) -> Unit): HorizontalScrollView {
    val items = ArrayList<View>()
    if (withNone) {
        items.add(chip(context, "нет", current == 0) { onPick(0) })
    }
    for (c in Ds.PALETTE) {
        items.add(swatch(context, c, c == current) { onPick(c) })
    }
    return hRow(context, items)
}

fun seekRow(context: Context, title: String, max: Int, value: Int, shown: (Int) -> String, onChange: (Int) -> Unit, onDone: () -> Unit): LinearLayout {
    val box = LinearLayout(context)
    box.orientation = LinearLayout.VERTICAL
    val head = label(context, title + ": " + shown(value), 12f, Ds.MUTED)
    head.setPadding(0, context.dp(8), 0, 0)
    box.addView(head)
    val s = SeekBar(context)
    s.max = max
    s.progress = value.coerceIn(0, max)
    s.progressTintList = ColorStateList.valueOf(Ds.TEXT)
    s.thumbTintList = ColorStateList.valueOf(Ds.TEXT)
    s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) {
                onChange(progress)
                head.text = title + ": " + shown(progress)
            }
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) { onDone() }
    })
    box.addView(s)
    return box
}

fun primaryButton(context: Context, text: String, onClick: () -> Unit): TextView {
    val tv = TextView(context)
    tv.text = text
    tv.textSize = 14f
    tv.gravity = Gravity.CENTER
    tv.setTextColor(Color.BLACK)
    tv.setPadding(context.dp(18), context.dp(12), context.dp(18), context.dp(12))
    tv.background = roundedBg(context, Ds.TEXT, 16)
    tv.setOnClickListener { onClick() }
    tv.addPressEffect()
    return tv
}

fun askText(activity: Activity, title: String, initial: String, onOk: (String) -> Unit) {
    val input = EditText(activity)
    input.setText(initial)
    input.setSingleLine(false)
    input.setPadding(activity.dp(20), activity.dp(16), activity.dp(20), activity.dp(16))
    AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(title)
        .setView(input)
        .setPositiveButton("Готово") { _, _ -> onOk(input.text.toString()) }
        .setNegativeButton("Отмена", null)
        .show()
}
