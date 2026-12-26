package com.example.data.prefs

/**
 * The look of the app: any non-empty combination of three styles, each with its own job.
 *
 * - [m3e]: component structure, shapes, type scale, motion and color roles (Material 3 Expressive)
 * - [original]: flowing background, gradients, glowing outlines and the island bar
 * - [liquid]: the material everything is made of (refracting glass)
 */
data class UiStyle(val m3e: Boolean, val original: Boolean, val liquid: Boolean) {

    /** Material on its own, where the official measurements apply as they are. */
    val plainM3e: Boolean get() = m3e && !original && !liquid

    /** Material and the app's own style together, with or without glass: each has its part then. */
    val blend: Boolean get() = m3e && original

    /** The same without glass. */
    val solidBlend: Boolean get() = blend && !liquid

    /** Stored form. Never empty. */
    val code: String
        get() = UiStyleLayer.entries.filter { has(it) }.joinToString("+") { it.name }

    fun has(layer: UiStyleLayer): Boolean = when (layer) {
        UiStyleLayer.M3E -> m3e
        UiStyleLayer.ORIGINAL -> original
        UiStyleLayer.LIQUID -> liquid
    }

    /** Turns [layer] on or off. The last remaining layer stays on. */
    fun toggled(layer: UiStyleLayer): UiStyle {
        val next = when (layer) {
            UiStyleLayer.M3E -> copy(m3e = !m3e)
            UiStyleLayer.ORIGINAL -> copy(original = !original)
            UiStyleLayer.LIQUID -> copy(liquid = !liquid)
        }
        return if (next.m3e || next.original || next.liquid) next else this
    }

    companion object {
        val DEFAULT = UiStyle(m3e = true, original = true, liquid = false)

        val ALL: List<UiStyle> = listOf(
            UiStyle(true, false, false),
            UiStyle(false, true, false),
            UiStyle(false, false, true),
            UiStyle(true, true, false),
            UiStyle(true, false, true),
            UiStyle(false, true, true),
            UiStyle(true, true, true)
        )

        fun fromCode(raw: String?): UiStyle {
            val names = raw.orEmpty().split('+').map { it.trim().uppercase() }
            val style = UiStyle(
                m3e = UiStyleLayer.M3E.name in names,
                original = UiStyleLayer.ORIGINAL.name in names,
                liquid = UiStyleLayer.LIQUID.name in names
            )
            return if (style.m3e || style.original || style.liquid) style else DEFAULT
        }
    }
}

enum class UiStyleLayer(val label: String, val description: String) {
    M3E("M3E", "Googleのガイドラインに沿った部品・文字・動き"),
    ORIGINAL("完全独自", "流れる背景・グラデーション・光る縁・島型バー"),
    LIQUID("Liquid Glass", "後ろの景色が屈折して見えるガラス素材")
}
