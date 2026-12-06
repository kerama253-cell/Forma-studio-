package com.forma.studio.widget

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import com.forma.studio.R
import com.forma.studio.data.ProjectStore
import com.forma.studio.data.StudioPrefs
import com.forma.studio.render.AppResolver
import com.forma.studio.render.SceneRenderer
import com.forma.studio.ui.Ds
import com.forma.studio.ui.MainActivity
import com.forma.studio.ui.chip
import com.forma.studio.ui.dp
import com.forma.studio.ui.label
import com.forma.studio.ui.primaryButton

open class StudioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) StudioWidgets.update(context, appWidgetManager, id)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        StudioWidgets.update(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = StudioPrefs(context)
        for (id in appWidgetIds) prefs.clearWidget(id)
    }
}

class StudioWidgetSmall : StudioWidgetProvider()

class StudioWidgetWide : StudioWidgetProvider()

/**
 * Виджеты Android показывают готовую картинку (RemoteViews), поэтому дизайн виджета из студии
 * рисуется в изображение и обновляется при открытии студии и раз в 30 минут.
 */
object StudioWidgets {

    fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val density = context.resources.displayMetrics.density
        val options = manager.getAppWidgetOptions(id)
        var wpx = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160) * density).toInt().coerceIn(120, 900)
        var hpx = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110) * density).toInt().coerceIn(120, 900)
        while (wpx * hpx > 600000) {
            wpx = wpx * 9 / 10
            hpx = hpx * 9 / 10
        }

        val bmp = Bitmap.createBitmap(wpx, hpx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val target = StudioPrefs(context).widgetTarget(id)
        val project = if (target != null) ProjectStore(context).load(target.first) else null
        val scene = project?.widgets?.firstOrNull { it.id == target?.second }
        if (scene != null) {
            SceneRenderer.draw(canvas, scene, wpx.toFloat(), hpx.toFloat(), 0L, AppResolver(context, project))
        } else {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG)
            bg.color = 0xFF141416.toInt()
            canvas.drawRoundRect(0f, 0f, wpx.toFloat(), hpx.toFloat(), hpx * 0.2f, hpx * 0.2f, bg)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG)
            tp.color = Color.WHITE
            tp.textAlign = Paint.Align.CENTER
            tp.textSize = hpx * 0.14f
            canvas.drawText("Выберите виджет", wpx / 2f, hpx / 2f, tp)
        }

        val views = RemoteViews(context.packageName, R.layout.studio_widget)
        views.setImageViewBitmap(R.id.widget_image, bmp)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.widget_image, open)
        manager.updateAppWidget(id, views)
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val classes = listOf(StudioWidgetSmall::class.java, StudioWidgetWide::class.java)
        for (cls in classes) {
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            for (id in ids) {
                try { update(context, manager, id) } catch (e: Exception) { }
            }
        }
    }
}

/** Выбор дизайна виджета при добавлении виджета на главный экран. */
class StudioWidgetConfigActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val widgetId = intent.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setBackgroundColor(Ds.BG)
        column.setPadding(dp(20), dp(48), dp(20), dp(32))
        column.addView(label(this, "Выберите виджет", 26f))
        column.addView(label(this, "Дизайны виджетов из ваших проектов", 13f, Ds.MUTED))

        var count = 0
        for (project in ProjectStore(this).list()) {
            for (scene in project.widgets) {
                count++
                val row = chip(this, project.name + "  ·  " + scene.name, false) {
                    StudioPrefs(this).setWidgetTarget(widgetId, project.id, scene.id)
                    StudioWidgets.update(this, AppWidgetManager.getInstance(this), widgetId)
                    val result = Intent()
                    result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    setResult(RESULT_OK, result)
                    finish()
                }
                row.gravity = Gravity.START
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.topMargin = dp(12)
                column.addView(row, lp)
            }
        }
        if (count == 0) {
            column.addView(label(this, "Пока нет ни одного виджета. Создайте его в FORMA Studio: проект, вкладка Сцены, кнопка Виджет.", 14f, Ds.MUTED))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(20)
            column.addView(primaryButton(this, "Открыть студию") {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }, lp)
        }
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ds.BG)
        scroll.addView(column)
        setContentView(scroll)
    }
}
