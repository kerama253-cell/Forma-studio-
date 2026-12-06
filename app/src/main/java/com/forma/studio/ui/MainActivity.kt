package com.forma.studio.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.forma.studio.data.ProjectStore
import com.forma.studio.model.Project
import com.forma.studio.model.Templates
import com.forma.studio.model.newId
import com.forma.studio.render.AppResolver
import com.forma.studio.render.SceneRenderer
import com.forma.studio.widget.StudioWidgets
import java.text.DateFormat
import java.util.Date

/** Главный экран студии: список проектов, создание, импорт и экспорт. */
class MainActivity : Activity() {

    private lateinit var store: ProjectStore
    private lateinit var scroll: ScrollView
    private lateinit var column: LinearLayout
    private var topInset = 0
    private var bottomInset = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProjectStore(this)
        column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        scroll = ScrollView(this)
        scroll.setBackgroundColor(Ds.BG)
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(scroll)
        setupEdgeToEdge(scroll) { top, bottom ->
            topInset = top
            bottomInset = bottom
            column.setPadding(dp(20), top + dp(28), dp(20), bottom + dp(32))
        }
        column.setPadding(dp(20), dp(52), dp(20), dp(32))
    }

    override fun onResume() {
        super.onResume()
        render()
        StudioWidgets.updateAll(this)
    }

    private fun render() {
        column.removeAllViews()
        column.addView(label(this, "FORMA Studio", 32f))
        val bar = View(this)
        bar.background = brandBar(this)
        val barLp = LinearLayout.LayoutParams(dp(72), dp(4))
        barLp.topMargin = dp(10)
        column.addView(bar, barLp)
        column.addView(label(this, "Студия оформления телефона: слайды экрана, свои виджеты и живые обои. Это не лаунчер, рабочий стол Android остаётся вашим.", 14f, Ds.MUTED).also {
            it.setPadding(0, dp(12), 0, dp(18))
        })

        val actions = ArrayList<View>()
        actions.add(primaryButton(this, "Новый проект") { newProjectDialog() })
        actions.add(chip(this, "Импорт", false) { importDialog() })
        column.addView(hRow(this, actions))

        val projects = store.list()
        if (projects.isEmpty()) {
            val empty = label(this, "Проектов пока нет. Нажмите «Новый проект» и выберите шаблон.", 14f, Ds.MUTED)
            empty.setPadding(0, dp(28), 0, 0)
            column.addView(empty)
        }
        for (p in projects) column.addView(card(p))
    }

    private fun card(p: Project): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = roundedBg(this, Ds.SURFACE, 22, Ds.LINE)
        row.setPadding(dp(14), dp(14), dp(14), dp(14))

        val thumb = ImageView(this)
        thumb.scaleType = ImageView.ScaleType.FIT_XY
        thumb.setImageBitmap(thumbnail(p))
        row.addView(thumb, LinearLayout.LayoutParams(dp(54), dp(117)))

        val info = LinearLayout(this)
        info.orientation = LinearLayout.VERTICAL
        info.setPadding(dp(16), 0, 0, 0)
        info.addView(label(this, p.name, 18f))
        val stamp = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(p.updated))
        info.addView(label(this, "Слайдов: " + p.slides.size + "  ·  Виджетов: " + p.widgets.size, 12f, Ds.MUTED))
        info.addView(label(this, "Изменён: " + stamp, 12f, Ds.MUTED))
        row.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        row.setOnClickListener {
            val intent = Intent(this, EditorActivity::class.java)
            intent.putExtra("project", p.id)
            startActivity(intent)
        }
        row.setOnLongClickListener {
            projectMenu(p)
            true
        }
        row.addPressEffect()
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(14)
        row.layoutParams = lp
        return row
    }

    private fun thumbnail(p: Project): Bitmap {
        val w = 180
        val h = 390
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val scene = p.slides.firstOrNull()
        if (scene != null) {
            try {
                SceneRenderer.draw(Canvas(bmp), scene, w.toFloat(), h.toFloat(), 0L, AppResolver(this, p))
            } catch (e: Exception) { }
        }
        return bmp
    }

    private fun newProjectDialog() {
        val names = arrayOf("Минимал (чёрный, часы, свечение)", "Неон (градиент и анимация)", "Пустой проект")
        val kinds = arrayOf("minimal", "neon", "blank")
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Шаблон проекта")
            .setItems(names) { _, which ->
                askText(this, "Название проекта", "Мой стиль") { name ->
                    val p = Templates.project(name.ifBlank { "Проект" }, kinds[which])
                    store.save(p)
                    val intent = Intent(this, EditorActivity::class.java)
                    intent.putExtra("project", p.id)
                    startActivity(intent)
                }
            }
            .show()
    }

    private fun importDialog() {
        askText(this, "Вставьте JSON проекта", "") { text ->
            val p = store.importJson(text)
            if (p == null) {
                Toast.makeText(this, "Не удалось прочитать проект", Toast.LENGTH_LONG).show()
            } else {
                render()
            }
        }
    }

    private fun projectMenu(p: Project) {
        val items = arrayOf("Переименовать", "Дублировать", "Экспорт (текст JSON)", "Удалить")
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(p.name)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> askText(this, "Название", p.name) { name ->
                        p.name = name.ifBlank { p.name }
                        store.save(p)
                        render()
                    }
                    1 -> {
                        val copy = Project.fromJson(p.toJson())
                        copy.id = newId()
                        copy.name = p.name + " (копия)"
                        store.save(copy)
                        render()
                    }
                    2 -> {
                        val send = Intent(Intent.ACTION_SEND)
                        send.type = "text/plain"
                        send.putExtra(Intent.EXTRA_TEXT, store.exportJson(p))
                        startActivity(Intent.createChooser(send, "Экспорт проекта"))
                    }
                    3 -> AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Удалить «" + p.name + "»?")
                        .setPositiveButton("Удалить") { _, _ ->
                            store.delete(p.id)
                            render()
                        }
                        .setNegativeButton("Отмена", null)
                        .show()
                }
            }
            .show()
    }
}
