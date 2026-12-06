package com.forma.studio.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

/** Один объект сцены. Все координаты и размеры заданы долями сцены (0..1). */
class Element(
    var id: String = newId(),
    var type: String = "rect",
    var name: String = "Объект",
    var x: Float = 0.3f,
    var y: Float = 0.4f,
    var w: Float = 0.4f,
    var h: Float = 0.1f,
    var rot: Float = 0f,
    var fill: Int = 0xFFF2F2F2.toInt(),
    var fill2: Int = 0,
    var corner: Float = 0.3f,
    var stroke: Int = 0,
    var strokeW: Float = 0f,
    var text: String = "",
    var textSize: Float = 0.05f,
    var font: String = "light",
    var alpha: Float = 1f,
    var anim: String = "none",
    var speed: Float = 1f,
    var amp: Float = 0.5f,
    var ref: String = "",
    var visible: Boolean = true,
    var locked: Boolean = false
) {
    fun isText(): Boolean = type == "text" || type == "clock" || type == "date"

    fun duplicate(): Element {
        val copy = fromJson(toJson())
        copy.id = newId()
        copy.x = (copy.x + 0.03f).coerceAtMost(0.9f)
        copy.y = (copy.y + 0.02f).coerceAtMost(0.9f)
        return copy
    }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id)
        o.put("type", type)
        o.put("name", name)
        o.put("x", x.toDouble())
        o.put("y", y.toDouble())
        o.put("w", w.toDouble())
        o.put("h", h.toDouble())
        o.put("rot", rot.toDouble())
        o.put("fill", fill)
        o.put("fill2", fill2)
        o.put("corner", corner.toDouble())
        o.put("stroke", stroke)
        o.put("strokeW", strokeW.toDouble())
        o.put("text", text)
        o.put("textSize", textSize.toDouble())
        o.put("font", font)
        o.put("alpha", alpha.toDouble())
        o.put("anim", anim)
        o.put("speed", speed.toDouble())
        o.put("amp", amp.toDouble())
        o.put("ref", ref)
        o.put("visible", visible)
        o.put("locked", locked)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Element = Element(
            id = o.optString("id", newId()),
            type = o.optString("type", "rect"),
            name = o.optString("name", "Объект"),
            x = o.optDouble("x", 0.3).toFloat(),
            y = o.optDouble("y", 0.4).toFloat(),
            w = o.optDouble("w", 0.4).toFloat(),
            h = o.optDouble("h", 0.1).toFloat(),
            rot = o.optDouble("rot", 0.0).toFloat(),
            fill = o.optInt("fill", 0xFFF2F2F2.toInt()),
            fill2 = o.optInt("fill2", 0),
            corner = o.optDouble("corner", 0.3).toFloat(),
            stroke = o.optInt("stroke", 0),
            strokeW = o.optDouble("strokeW", 0.0).toFloat(),
            text = o.optString("text", ""),
            textSize = o.optDouble("textSize", 0.05).toFloat(),
            font = o.optString("font", "light"),
            alpha = o.optDouble("alpha", 1.0).toFloat(),
            anim = o.optString("anim", "none"),
            speed = o.optDouble("speed", 1.0).toFloat(),
            amp = o.optDouble("amp", 0.5).toFloat(),
            ref = o.optString("ref", ""),
            visible = o.optBoolean("visible", true),
            locked = o.optBoolean("locked", false)
        )
    }
}

/** Сцена: слайд экрана телефона или дизайн виджета. */
class Scene(
    var id: String = newId(),
    var name: String = "Слайд",
    var aspect: Float = 0.46f,
    var bg: Int = 0xFF000000.toInt(),
    var bg2: Int = 0xFF000000.toInt(),
    val elements: MutableList<Element> = ArrayList()
) {
    fun hasAnimation(): Boolean = elements.any { it.visible && it.anim != "none" }
    fun hasClock(): Boolean = elements.any { it.visible && (it.type == "clock" || it.type == "widget") }

    fun duplicate(): Scene {
        val copy = fromJson(toJson())
        copy.id = newId()
        copy.name = name + " (копия)"
        return copy
    }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id)
        o.put("name", name)
        o.put("aspect", aspect.toDouble())
        o.put("bg", bg)
        o.put("bg2", bg2)
        val arr = JSONArray()
        for (e in elements) arr.put(e.toJson())
        o.put("elements", arr)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Scene {
            val list = ArrayList<Element>()
            val arr = o.optJSONArray("elements")
            if (arr != null) {
                for (i in 0 until arr.length()) list.add(Element.fromJson(arr.getJSONObject(i)))
            }
            return Scene(
                id = o.optString("id", newId()),
                name = o.optString("name", "Слайд"),
                aspect = o.optDouble("aspect", 0.46).toFloat(),
                bg = o.optInt("bg", 0xFF000000.toInt()),
                bg2 = o.optInt("bg2", 0xFF000000.toInt()),
                elements = list
            )
        }
    }
}

/** Проект: набор слайдов экрана и набор многоразовых виджетов. */
class Project(
    var id: String = newId(),
    var name: String = "Новый проект",
    val slides: MutableList<Scene> = ArrayList(),
    val widgets: MutableList<Scene> = ArrayList(),
    var updated: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("format", "forma-project")
        o.put("version", 1)
        o.put("id", id)
        o.put("name", name)
        o.put("updated", updated)
        val s = JSONArray()
        for (x in slides) s.put(x.toJson())
        o.put("slides", s)
        val w = JSONArray()
        for (x in widgets) w.put(x.toJson())
        o.put("widgets", w)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Project {
            val slides = ArrayList<Scene>()
            val widgets = ArrayList<Scene>()
            val s = o.optJSONArray("slides")
            if (s != null) for (i in 0 until s.length()) slides.add(Scene.fromJson(s.getJSONObject(i)))
            val w = o.optJSONArray("widgets")
            if (w != null) for (i in 0 until w.length()) widgets.add(Scene.fromJson(w.getJSONObject(i)))
            return Project(
                id = o.optString("id", newId()),
                name = o.optString("name", "Проект"),
                slides = slides,
                widgets = widgets,
                updated = o.optLong("updated", System.currentTimeMillis())
            )
        }
    }
}
