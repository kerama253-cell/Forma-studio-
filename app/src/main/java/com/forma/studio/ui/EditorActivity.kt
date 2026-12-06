package com.forma.studio.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.forma.studio.data.ProjectStore
import com.forma.studio.data.StudioPrefs
import com.forma.studio.model.Element
import com.forma.studio.model.Project
import com.forma.studio.model.Scene
import com.forma.studio.model.Templates
import com.forma.studio.render.AppResolver
import com.forma.studio.render.SceneRenderer
import com.forma.studio.wallpaper.StudioWallpaperService
import com.forma.studio.widget.StudioWidgets

/** Визуальный редактор: холст, объекты, слои, анимации, сцены, применение проекта. */
class EditorActivity : Activity() {

    private lateinit var store: ProjectStore
    private lateinit var project: Project
    private lateinit var resolver: AppResolver
    private lateinit var editor: EditorView
    private lateinit var root: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var addStrip: View
    private lateinit var tabRow: LinearLayout
    private lateinit var panelScroll: ScrollView
    private lateinit var panel: LinearLayout
    private lateinit var previewButton: TextView

    private lateinit var scene: Scene
    private var inWidgets = false
    private var tab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProjectStore(this)
        val id = intent.getStringExtra("project")
        val loaded = if (id != null) store.load(id) else null
        if (loaded == null) {
            finish()
            return
        }
        project = loaded
        if (project.slides.isEmpty()) project.slides.add(Scene(name = "Главный экран", aspect = Templates.SCREEN_ASPECT))
        scene = project.slides[0]
        resolver = AppResolver(this, project)

        buildUi()
        openScene(scene, false)
    }

    override fun onPause() {
        save()
        StudioWidgets.updateAll(this)
        super.onPause()
    }

    private fun save() {
        store.save(project)
    }

    // ---------- Каркас интерфейса ----------

    private fun buildUi() {
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ds.BG)
        root.setPadding(0, dp(30), 0, 0)

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(14), dp(6), dp(14), dp(6))
        top.addView(chip(this, "‹", false) { finish() })
        titleView = label(this, "", 14f)
        titleView.setPadding(dp(12), 0, dp(8), 0)
        top.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        previewButton = chip(this, "Просмотр", false) { togglePreview() }
        top.addView(previewButton)
        val applyLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        applyLp.leftMargin = dp(8)
        top.addView(chip(this, "Применить", true) { applyDialog() }, applyLp)
        root.addView(top)

        editor = EditorView(this, resolver)
        editor.onSelect = { refreshPanel() }
        editor.onChanged = {
            save()
            if (tab == 0) refreshPanel()
        }
        root.addView(editor, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val adds = ArrayList<View>()
        adds.add(chip(this, "▭ Прямоугольник", false) { addElement("rect") })
        adds.add(chip(this, "◯ Овал", false) { addElement("oval") })
        adds.add(chip(this, "T Текст", false) { addElement("text") })
        adds.add(chip(this, "Часы", false) { addElement("clock") })
        adds.add(chip(this, "Дата", false) { addElement("date") })
        adds.add(chip(this, "✦ Свечение", false) { addElement("glow") })
        adds.add(chip(this, "▣ Иконка", false) { addElement("icon") })
        adds.add(chip(this, "⧉ Виджет", false) { addElement("widget") })
        val strip = hRow(this, adds)
        strip.setPadding(dp(14), dp(6), dp(14), dp(6))
        addStrip = strip
        root.addView(strip)

        tabRow = LinearLayout(this)
        tabRow.orientation = LinearLayout.HORIZONTAL
        tabRow.setPadding(dp(14), dp(2), dp(14), dp(6))
        root.addView(tabRow)

        panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(dp(16), dp(4), dp(16), dp(24))
        panelScroll = ScrollView(this)
        panelScroll.isVerticalScrollBarEnabled = false
        panelScroll.background = roundedBg(this, Ds.SURFACE, 22, Ds.LINE)
        panelScroll.addView(panel)
        val panelH = (resources.displayMetrics.heightPixels * 0.30f).toInt()
        val panelLp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, panelH)
        panelLp.leftMargin = dp(10)
        panelLp.rightMargin = dp(10)
        panelLp.bottomMargin = dp(10)
        root.addView(panelScroll, panelLp)

        setContentView(root)
        setupEdgeToEdge(root) { topInset, bottomInset ->
            root.setPadding(0, topInset, 0, bottomInset)
        }
    }

    private fun togglePreview() {
        editor.preview = !editor.preview
        val on = editor.preview
        val vis = if (on) View.GONE else View.VISIBLE
        addStrip.visibility = vis
        tabRow.visibility = vis
        panelScroll.visibility = vis
        previewButton.text = if (on) "Правка" else "Просмотр"
        editor.invalidate()
    }

    private fun openScene(s: Scene, widget: Boolean) {
        scene = s
        inWidgets = widget
        editor.scene = s
        editor.selected = null
        titleView.text = project.name + "  ·  " + s.name
        refreshPanel()
        editor.invalidate()
    }

    private fun changed() {
        save()
        editor.invalidate()
    }

    // ---------- Добавление объектов ----------

    private fun addElement(type: String) {
        val e = Element(type = type)
        val a = scene.aspect
        when (type) {
            "rect" -> {
                e.name = "Прямоугольник"
                e.x = 0.15f; e.y = 0.4f; e.w = 0.7f; e.h = 0.12f
            }
            "oval" -> {
                e.name = "Овал"
                e.x = 0.3f; e.y = 0.4f; e.w = 0.4f; e.h = 0.4f * a
                e.corner = 1f
            }
            "text" -> {
                e.name = "Текст"
                e.text = "Текст"
                e.x = 0.15f; e.y = 0.45f; e.w = 0.7f; e.h = 0.08f
                e.textSize = 0.05f
            }
            "clock" -> {
                e.name = "Время"
                e.x = 0.05f; e.y = 0.1f; e.w = 0.9f; e.h = 0.14f
                e.textSize = 0.11f; e.font = "thin"
            }
            "date" -> {
                e.name = "Дата"
                e.x = 0.05f; e.y = 0.24f; e.w = 0.9f; e.h = 0.04f
                e.textSize = 0.018f
            }
            "glow" -> {
                e.name = "Свечение"
                e.x = 0.1f; e.y = 0.3f; e.w = 0.8f; e.h = 0.8f * a
                e.fill = 0x778B5CF6; e.anim = "float"
            }
            "icon" -> {
                e.name = "Значок"
                e.x = 0.4f; e.y = 0.5f; e.w = 0.2f; e.h = 0.2f * a
                e.fill = 0xFF1B1B1F.toInt(); e.corner = 0.5f
            }
            "widget" -> {
                if (project.widgets.isEmpty()) {
                    Toast.makeText(this, "Сначала создайте виджет: вкладка Сцены, кнопка + Виджет", Toast.LENGTH_LONG).show()
                    return
                }
                e.name = "Виджет"
                e.x = 0.06f; e.y = 0.34f; e.w = 0.88f; e.h = 0.88f * a / 2f
                e.corner = 0.3f
                e.ref = project.widgets[0].id
            }
        }
        scene.elements.add(e)
        editor.selected = e
        tab = 0
        changed()
        refreshPanel()
        if (type == "icon") pickApp(e)
        if (type == "widget" && project.widgets.size > 1) pickWidget(e)
    }

    private fun pickApp(e: Element) {
        val pm = packageManager
        val query = Intent(Intent.ACTION_MAIN)
        query.addCategory(Intent.CATEGORY_LAUNCHER)
        val found = pm.queryIntentActivities(query, 0)
        val labels = ArrayList<String>()
        val packages = ArrayList<String>()
        val sorted = found.sortedBy { it.loadLabel(pm).toString().lowercase() }
        for (ri in sorted) {
            labels.add(ri.loadLabel(pm).toString())
            packages.add(ri.activityInfo.packageName)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Приложение для значка")
            .setItems(labels.toTypedArray()) { _, which ->
                e.ref = packages[which]
                e.name = labels[which]
                changed()
                refreshPanel()
            }
            .show()
    }

    private fun pickWidget(e: Element) {
        val names = Array(project.widgets.size) { i -> project.widgets[i].name }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Какой виджет показать")
            .setItems(names) { _, which ->
                e.ref = project.widgets[which].id
                changed()
                refreshPanel()
            }
            .show()
    }

    // ---------- Нижняя панель ----------

    private fun refreshPanel() {
        tabRow.removeAllViews()
        val names = arrayOf("Свойства", "Слои", "Анимация", "Сцены")
        for (i in names.indices) {
            val c = chip(this, names[i], tab == i) {
                tab = i
                refreshPanel()
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = dp(6)
            tabRow.addView(c, lp)
        }
        panel.removeAllViews()
        when (tab) {
            0 -> buildProps()
            1 -> buildLayers()
            2 -> buildAnim()
            else -> buildScenes()
        }
    }

    private fun section(text: String) {
        val tv = label(this, text, 12f, Ds.MUTED)
        tv.setPadding(0, dp(14), 0, dp(6))
        panel.addView(tv)
    }

    private fun hint(text: String) {
        val tv = label(this, text, 13f, Ds.MUTED)
        tv.setPadding(0, dp(16), 0, 0)
        panel.addView(tv)
    }

    private fun buildProps() {
        val e = editor.selected
        if (e == null) {
            hint("Коснитесь объекта на экране или добавьте новый кнопками выше. Перетаскивайте объект пальцем, белый кружок в углу меняет размер.")
            return
        }
        panel.addView(hRow(this, listOf(
            chip(this, e.name, false) { askText(this, "Название", e.name) { v -> e.name = v.ifBlank { e.name }; changed(); refreshPanel() } },
            chip(this, "Дублировать", false) { duplicateSelected() },
            chip(this, if (e.locked) "Разблокировать" else "Закрепить", false) { e.locked = !e.locked; changed(); refreshPanel() },
            chip(this, "Удалить", false) { deleteSelected() }
        )))

        if (e.isText()) {
            section("Текст")
            val label = if (e.type == "text") "Изменить текст" else "Формат времени"
            val items = ArrayList<View>()
            items.add(chip(this, label, false) {
                askText(this, label, e.text) { v -> e.text = v; changed() }
            })
            for (f in arrayOf("thin", "light", "normal", "bold")) {
                val title = when (f) {
                    "thin" -> "Тонкий"
                    "light" -> "Лёгкий"
                    "bold" -> "Жирный"
                    else -> "Обычный"
                }
                items.add(chip(this, title, e.font == f) { e.font = f; changed(); refreshPanel() })
            }
            panel.addView(hRow(this, items))
            panel.addView(seekRow(this, "Размер текста", 40, (e.textSize * 100).toInt(), { v -> "$v%" }, { v -> e.textSize = maxOf(v, 1) / 100f; editor.invalidate() }, { save() }))
        }
        if (e.type == "icon") {
            section("Значок")
            panel.addView(hRow(this, listOf(chip(this, "Выбрать приложение", false) { pickApp(e) })))
        }
        if (e.type == "widget") {
            section("Виджет")
            panel.addView(hRow(this, listOf(chip(this, "Выбрать виджет", false) { pickWidget(e) })))
        }

        section(if (e.isText() || e.type == "glow") "Цвет" else "Заливка")
        panel.addView(colorRow(this, e.fill, false) { c -> e.fill = c; changed(); refreshPanel() })
        if (e.type == "rect" || e.type == "oval") {
            section("Градиент до цвета")
            panel.addView(colorRow(this, e.fill2, true) { c -> e.fill2 = c; changed(); refreshPanel() })
            section("Обводка")
            panel.addView(colorRow(this, e.stroke, true) { c -> e.stroke = c; changed(); refreshPanel() })
            panel.addView(seekRow(this, "Толщина обводки", 30, (e.strokeW * 1000).toInt(), { v -> "$v" }, { v -> e.strokeW = v / 1000f; editor.invalidate() }, { save() }))
        }
        if (e.type == "rect" || e.type == "icon" || e.type == "widget") {
            panel.addView(seekRow(this, "Скругление", 100, (e.corner * 100).toInt(), { v -> "$v%" }, { v -> e.corner = v / 100f; editor.invalidate() }, { save() }))
        }
        panel.addView(seekRow(this, "Поворот", 360, (e.rot + 180f).toInt().coerceIn(0, 360), { v -> (v - 180).toString() + "°" }, { v -> e.rot = (v - 180).toFloat(); editor.invalidate() }, { save() }))
        panel.addView(seekRow(this, "Прозрачность", 100, (e.alpha * 100).toInt(), { v -> "$v%" }, { v -> e.alpha = v / 100f; editor.invalidate() }, { save() }))
    }

    private fun buildLayers() {
        if (scene.elements.isEmpty()) {
            hint("В этой сцене пока нет объектов.")
            return
        }
        for (i in scene.elements.indices.reversed()) {
            val e = scene.elements[i]
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, dp(6), 0, dp(6))
            val name = label(this, e.name + "  ·  " + e.type, 14f, if (editor.selected === e) Ds.ACCENT else Ds.TEXT)
            name.setOnClickListener {
                editor.selected = e
                tab = 0
                refreshPanel()
                editor.invalidate()
            }
            row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val tools = ArrayList<View>()
            tools.add(chip(this, if (e.visible) "Видим" else "Скрыт", false) { e.visible = !e.visible; changed(); refreshPanel() })
            tools.add(chip(this, "↑", false) { moveLayer(i, 1) })
            tools.add(chip(this, "↓", false) { moveLayer(i, -1) })
            row.addView(hRow(this, tools))
            panel.addView(row)
        }
    }

    private fun moveLayer(index: Int, dir: Int) {
        val target = index + dir
        if (target < 0 || target >= scene.elements.size) return
        val e = scene.elements.removeAt(index)
        scene.elements.add(target, e)
        changed()
        refreshPanel()
    }

    private fun buildAnim() {
        val e = editor.selected
        if (e == null) {
            hint("Выберите объект, чтобы настроить его анимацию. Анимации сразу играют на холсте и в живых обоях.")
            return
        }
        section("Движение: " + e.name)
        val kinds = arrayOf("none", "float", "drift", "pulse", "spin", "fade")
        val titles = arrayOf("Нет", "Парение", "Дрейф", "Пульс", "Вращение", "Мерцание")
        val items = ArrayList<View>()
        for (i in kinds.indices) {
            items.add(chip(this, titles[i], e.anim == kinds[i]) { e.anim = kinds[i]; changed(); refreshPanel() })
        }
        panel.addView(hRow(this, items))
        panel.addView(seekRow(this, "Скорость", 50, (e.speed * 10).toInt(), { v -> (v / 10f).toString() + "x" }, { v -> e.speed = maxOf(v, 1) / 10f; editor.invalidate() }, { save() }))
        panel.addView(seekRow(this, "Амплитуда", 100, (e.amp * 100).toInt(), { v -> "$v%" }, { v -> e.amp = v / 100f; editor.invalidate() }, { save() }))
    }

    private fun buildScenes() {
        section("Слайды экрана")
        for (s in project.slides) panel.addView(sceneRow(s, false))
        panel.addView(hRow(this, listOf(chip(this, "+ Слайд", false) {
            val s = Scene(name = "Слайд " + (project.slides.size + 1), aspect = Templates.SCREEN_ASPECT)
            project.slides.add(s)
            save()
            openScene(s, false)
        })))

        section("Виджеты (многоразовые)")
        for (s in project.widgets) panel.addView(sceneRow(s, true))
        panel.addView(hRow(this, listOf(
            chip(this, "+ Виджет 2:1", false) { addWidgetScene(2f) },
            chip(this, "+ Виджет 1:1", false) { addWidgetScene(1f) }
        )))

        section("Текущая сцена: " + scene.name)
        panel.addView(label(this, "Фон", 12f, Ds.MUTED))
        panel.addView(colorRow(this, scene.bg, false) { c -> scene.bg = c; changed(); refreshPanel() })
        panel.addView(label(this, "Фон, градиент до", 12f, Ds.MUTED).also { it.setPadding(0, dp(8), 0, 0) })
        panel.addView(colorRow(this, scene.bg2, false) { c -> scene.bg2 = c; changed(); refreshPanel() })
        panel.addView(hRow(this, listOf(
            chip(this, if (editor.snap) "Сетка: вкл" else "Сетка: выкл", false) { editor.snap = !editor.snap; editor.invalidate(); refreshPanel() },
            chip(this, "Переименовать", false) { askText(this, "Название сцены", scene.name) { v -> scene.name = v.ifBlank { scene.name }; changed(); openScene(scene, inWidgets) } },
            chip(this, "Дублировать", false) { duplicateScene() },
            chip(this, "Удалить", false) { deleteScene() }
        )).also { it.setPadding(0, dp(10), 0, 0) })
    }

    private fun sceneRow(s: Scene, widget: Boolean): View {
        val active = s === scene
        return chip(this, (if (active) "● " else "") + s.name, active) { openScene(s, widget) }.also {
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = dp(6)
            it.layoutParams = lp
        }
    }

    private fun addWidgetScene(aspect: Float) {
        val s = Scene(name = "Виджет " + (project.widgets.size + 1), aspect = aspect, bg = 0x00000000, bg2 = 0x00000000)
        project.widgets.add(s)
        save()
        openScene(s, true)
    }

    private fun duplicateScene() {
        val copy = scene.duplicate()
        if (inWidgets) project.widgets.add(copy) else project.slides.add(copy)
        save()
        openScene(copy, inWidgets)
    }

    private fun deleteScene() {
        val list = if (inWidgets) project.widgets else project.slides
        if (!inWidgets && list.size <= 1) {
            Toast.makeText(this, "Нужен хотя бы один слайд", Toast.LENGTH_SHORT).show()
            return
        }
        list.remove(scene)
        save()
        val next = if (list.isNotEmpty()) list[0] else project.slides[0]
        openScene(next, list.isNotEmpty() && inWidgets)
    }

    private fun duplicateSelected() {
        val e = editor.selected ?: return
        val copy = e.duplicate()
        scene.elements.add(copy)
        editor.selected = copy
        changed()
        refreshPanel()
    }

    private fun deleteSelected() {
        val e = editor.selected ?: return
        scene.elements.remove(e)
        editor.selected = null
  
