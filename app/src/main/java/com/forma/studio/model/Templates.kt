package com.forma.studio.model

object Templates {
    const val SCREEN_ASPECT = 0.46f

    private fun el(type: String, name: String, x: Float, y: Float, w: Float, h: Float, init: Element.() -> Unit = {}): Element {
        val e = Element(type = type, name = name, x = x, y = y, w = w, h = h)
        e.init()
        return e
    }

    fun project(name: String, kind: String): Project {
        val p = Project(name = name)
        val slide = Scene(name = "Главный экран", aspect = SCREEN_ASPECT)
        val widget = Scene(name = "Часы", aspect = 2f, bg = 0x00000000, bg2 = 0x00000000)
        when (kind) {
            "minimal" -> {
                slide.bg = 0xFF000000.toInt()
                slide.bg2 = 0xFF0B0B10.toInt()
                slide.elements.add(el("glow", "Свечение", 0.1f, 0.62f, 0.8f, 0.37f) {
                    fill = 0x558B5CF6; anim = "float"; amp = 0.6f
                })
                slide.elements.add(el("clock", "Время", 0.05f, 0.08f, 0.9f, 0.14f) {
                    textSize = 0.11f; font = "thin"
                })
                slide.elements.add(el("date", "Дата", 0.05f, 0.22f, 0.9f, 0.04f) {
                    textSize = 0.018f; fill = 0xFF9A9A9A.toInt()
                })
                widget.elements.add(el("rect", "Карточка", 0f, 0f, 1f, 1f) {
                    fill = 0xCC121212.toInt(); corner = 0.35f; stroke = 0xFF26262A.toInt(); strokeW = 0.004f
                })
                widget.elements.add(el("clock", "Время", 0.05f, 0.1f, 0.9f, 0.55f) {
                    textSize = 0.42f; font = "thin"
                })
                widget.elements.add(el("date", "Дата", 0.05f, 0.65f, 0.9f, 0.2f) {
                    textSize = 0.14f; fill = 0xFF9A9A9A.toInt()
                })
            }
            "neon" -> {
                slide.bg = 0xFF0A0A1F.toInt()
                slide.bg2 = 0xFF2A0F3D.toInt()
                slide.elements.add(el("glow", "Фиолетовое", 0f, 0.1f, 0.9f, 0.4f) {
                    fill = 0x778B5CF6; anim = "drift"; amp = 0.7f
                })
                slide.elements.add(el("glow", "Бирюзовое", 0.3f, 0.55f, 0.8f, 0.4f) {
                    fill = 0x6622D3EE; anim = "float"; amp = 0.8f; speed = 0.8f
                })
                slide.elements.add(el("clock", "Время", 0.05f, 0.1f, 0.9f, 0.14f) {
                    textSize = 0.11f; font = "bold"
                })
                widget.elements.add(el("rect", "Стекло", 0f, 0f, 1f, 1f) {
                    fill = 0x55FFFFFF; fill2 = 0x22FFFFFF; corner = 0.35f; stroke = 0x55FFFFFF; strokeW = 0.004f
                })
                widget.elements.add(el("clock", "Время", 0.05f, 0.15f, 0.9f, 0.6f) {
                    textSize = 0.45f; font = "bold"
                })
            }
            else -> {
                slide.bg = 0xFF000000.toInt()
                slide.bg2 = 0xFF000000.toInt()
            }
        }
        p.slides.add(slide)
        if (kind != "blank") p.widgets.add(widget)
        return p
    }
}
