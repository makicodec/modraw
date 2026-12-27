package app.nanquim.engine

import kotlin.math.abs
import kotlin.math.sqrt

/** Modos de mesclagem: união dos modos do Clip Studio Paint com os mais usados do Krita. */
enum class Mode(val label: String, val psd: String, val ora: String, val sep: Boolean = true) {
    NORMAL("Normal", "norm", "svg:src-over"),
    DARKEN("Escurecer", "dark", "svg:darken"),
    MULTIPLY("Multiplicar", "mul ", "svg:multiply"),
    BURN("Subexposição de cor", "idiv", "svg:color-burn"),
    LINEAR_BURN("Subexposição linear", "lbrn", "krita:linear_burn"),
    SUBTRACT("Subtrair", "fsub", "krita:subtract"),
    DARKER("Cor mais escura", "dkCl", "krita:darker color", false),
    LIGHTEN("Clarear", "lite", "svg:lighten"),
    SCREEN("Tela", "scrn", "svg:screen"),
    DODGE("Superexposição de cor", "div ", "svg:color-dodge"),
    GLOW_DODGE("Superexposição brilhante", "div ", "svg:color-dodge"),
    ADD("Adicionar", "lddg", "svg:plus"),
    ADD_GLOW("Adicionar (brilho)", "lddg", "svg:plus"),
    LIGHTER("Cor mais clara", "lgCl", "krita:lighter color", false),
    OVERLAY("Sobrepor", "over", "svg:overlay"),
    SOFT("Luz suave", "sLit", "svg:soft-light"),
    HARD("Luz direta", "hLit", "svg:hard-light"),
    VIVID("Luz brilhante", "vLit", "krita:vivid_light"),
    LINEAR("Luz linear", "lLit", "krita:linear light"),
    PIN("Luz do pino", "pLit", "krita:pin_light"),
    HARDMIX("Mistura sólida", "hMix", "krita:hard mix"),
    DIFF("Diferença", "diff", "krita:diff"),
    EXCLUSION("Exclusão", "smud", "krita:exclusion"),
    DIVIDE("Dividir", "fdiv", "krita:divide"),
    HUE("Matiz", "hue ", "svg:hue", false),
    SAT("Saturação", "sat ", "svg:saturation", false),
    COLOR("Cor", "colr", "svg:color", false),
    LUM("Luminosidade", "lum ", "svg:luminosity", false),
    GRAIN_MERGE("Fundir grão", "norm", "krita:grain_merge"),
    GRAIN_EXTRACT("Extrair grão", "norm", "krita:grain_extract"),
    GEOMETRIC("Média geométrica", "norm", "krita:geometric_mean"),
    AVERAGE("Média (Allanon)", "norm", "krita:allanon"),
    NEGATION("Negação", "norm", "krita:negation"),
    REFLECT("Refletir", "norm", "krita:reflect"),
    GLOW("Fulgor", "norm", "krita:glow"),
    FREEZE("Congelar", "norm", "krita:freeze"),
    HEAT("Aquecer", "norm", "krita:heat"),
    PARALLEL("Paralelo", "norm", "krita:parallel"),
    AND("Binário E", "norm", "krita:and"),
    OR("Binário OU", "norm", "krita:or"),
    XOR("Binário XOU", "norm", "krita:xor"),
    BEHIND("Atrás", "norm", "krita:behind"),
    ERASE("Apagar", "norm", "svg:dst-out");
}

object Blend {
    private fun ch(m: Mode, b: Int, s: Int): Int = when (m) {
        Mode.DARKEN -> minOf(b, s)
        Mode.MULTIPLY -> d255(b * s)
        Mode.BURN -> if (b == 255) 255 else if (s == 0) 0 else 255 - minOf(255, (255 - b) * 255 / s)
        Mode.LINEAR_BURN -> maxOf(0, b + s - 255)
        Mode.SUBTRACT -> maxOf(0, b - s)
        Mode.LIGHTEN -> maxOf(b, s)
        Mode.SCREEN -> 255 - d255((255 - b) * (255 - s))
        Mode.DODGE, Mode.GLOW_DODGE -> if (b == 0) 0 else if (s == 255) 255 else minOf(255, b * 255 / (255 - s))
        Mode.ADD, Mode.ADD_GLOW -> minOf(255, b + s)
        Mode.OVERLAY -> if (b < 128) d255(2 * b * s) else 255 - d255(2 * (255 - b) * (255 - s))
        Mode.HARD -> if (s < 128) d255(2 * b * s) else 255 - d255(2 * (255 - b) * (255 - s))
        Mode.SOFT -> {
            val cb = b / 255f; val cs = s / 255f
            val r = if (cs <= 0.5f) cb - (1 - 2 * cs) * cb * (1 - cb) else {
                val d = if (cb <= 0.25f) ((16 * cb - 12) * cb + 4) * cb else sqrt(cb)
                cb + (2 * cs - 1) * (d - cb)
            }
            c8(r * 255)
        }
        Mode.VIVID -> if (s < 128) { if (s == 0) (if (b == 255) 255 else 0) else c8(255 - (255 - b) * 255 / (2 * s)) } else { if (s == 255) (if (b == 0) 0 else 255) else c8(b * 255 / (2 * (255 - s))) }
        Mode.LINEAR -> c8(b + 2 * s - 255)
        Mode.PIN -> if (s < 128) minOf(b, 2 * s) else maxOf(b, 2 * s - 255)
        Mode.HARDMIX -> if (b + s >= 255) 255 else 0
        Mode.DIFF -> abs(b - s)
        Mode.EXCLUSION -> b + s - d255(2 * b * s)
        Mode.DIVIDE -> if (s == 0) (if (b == 0) 0 else 255) else minOf(255, b * 255 / s)
        Mode.GRAIN_MERGE -> c8(b + s - 128)
        Mode.GRAIN_EXTRACT -> c8(b - s + 128)
        Mode.GEOMETRIC -> sqrt((b * s).toFloat()).toInt()
        Mode.AVERAGE -> (b + s) / 2
        Mode.NEGATION -> 255 - abs(255 - b - s)
        Mode.REFLECT -> if (s == 255) 255 else minOf(255, b * b / (255 - s))
        Mode.GLOW -> if (b == 255) 255 else minOf(255, s * s / (255 - b))
        Mode.FREEZE -> if (b == 255) 255 else if (s == 0) 0 else 255 - minOf(255, (255 - b) * (255 - b) / s)
        Mode.HEAT -> if (s == 255) 255 else if (b == 0) 0 else 255 - minOf(255, (255 - s) * (255 - s) / b)
        Mode.PARALLEL -> if (b == 0 || s == 0) 0 else 2 * b * s / (b + s)
        Mode.AND -> b and s
        Mode.OR -> b or s
        Mode.XOR -> b xor s
        else -> s
    }

    private fun l(r: Int, g: Int, b: Int) = (r * 77 + g * 151 + b * 28) shr 8
    private fun clipColor(r: Int, g: Int, b: Int): Int {
        val y = l(r, g, b).coerceIn(0, 255); val n = minOf(r, g, b); val x = maxOf(r, g, b)
        var rr = r; var gg = g; var bb = b
        if (n < 0 && y != n) { rr = y + (rr - y) * y / (y - n); gg = y + (gg - y) * y / (y - n); bb = y + (bb - y) * y / (y - n) }
        if (x > 255 && x != y) { rr = y + (rr - y) * (255 - y) / (x - y); gg = y + (gg - y) * (255 - y) / (x - y); bb = y + (bb - y) * (255 - y) / (x - y) }
        return argb(0, c8(rr), c8(gg), c8(bb))
    }
    private fun setLum(r: Int, g: Int, b: Int, y: Int): Int { val d = y - l(r, g, b); return clipColor(r + d, g + d, b + d) }
    private fun setSat(r: Int, g: Int, b: Int, s: Int): Int {
        val mn = minOf(r, g, b); val mx = maxOf(r, g, b)
        if (mx == mn) return 0
        return argb(0, (r - mn) * s / (mx - mn), (g - mn) * s / (mx - mn), (b - mn) * s / (mx - mn))
    }
    private fun nonSep(m: Mode, b: Int, s: Int): Int {
        val br = b shr 16 and 255; val bg = b shr 8 and 255; val bb = b and 255
        val sr = s shr 16 and 255; val sg = s shr 8 and 255; val sb = s and 255
        return when (m) {
            Mode.DARKER -> if (l(sr, sg, sb) < l(br, bg, bb)) s else b
            Mode.LIGHTER -> if (l(sr, sg, sb) > l(br, bg, bb)) s else b
            Mode.HUE -> { val c = setSat(sr, sg, sb, maxOf(br, bg, bb) - minOf(br, bg, bb)); setLum(c shr 16 and 255, c shr 8 and 255, c and 255, l(br, bg, bb)) }
            Mode.SAT -> { val c = setSat(br, bg, bb, maxOf(sr, sg, sb) - minOf(sr, sg, sb)); setLum(c shr 16 and 255, c shr 8 and 255, c and 255, l(br, bg, bb)) }
            Mode.COLOR -> setLum(sr, sg, sb, l(br, bg, bb))
            else -> setLum(br, bg, bb, l(sr, sg, sb))
        }
    }

    /** Mescla s sobre d (ambas pré-multiplicadas). */
    fun px(m: Mode, d: Int, s: Int): Int {
        val sa = s ushr 24
        if (sa == 0) return d
        if (m == Mode.NORMAL) return over(d, s)
        val da = d ushr 24
        if (m == Mode.ERASE) return scale(d, 255 - sa)
        if (m == Mode.BEHIND) return over(s, d)
        if (da == 0) return s
        if (m == Mode.ADD_GLOW || m == Mode.GLOW_DODGE) {
            // variantes "brilho": a cor pré-multiplicada entra direto, sem esmaecer com o alfa
            val a = sa + da - d255(sa * da)
            val sp = s; val u = unpremul(d)
            fun k(sh: Int): Int { val b = u shr sh and 255; return minOf(a, d255(da * ch(m, b, sp shr sh and 255)) + d255((sp shr sh and 255) * (255 - da))) }
            return argb(a, k(16), k(8), k(0))
        }
        val ud = unpremul(d); val us = unpremul(s)
        val bl = if (m.sep) argb(0, ch(m, ud shr 16 and 255, us shr 16 and 255), ch(m, ud shr 8 and 255, us shr 8 and 255), ch(m, ud and 255, us and 255)) else nonSep(m, ud, us)
        val both = d255(sa * da)
        val a = sa + da - both
        val r = d255((s shr 16 and 255) * (255 - da)) + d255((d shr 16 and 255) * (255 - sa)) + d255((bl shr 16 and 255) * both)
        val g = d255((s shr 8 and 255) * (255 - da)) + d255((d shr 8 and 255) * (255 - sa)) + d255((bl shr 8 and 255) * both)
        val b = d255((s and 255) * (255 - da)) + d255((d and 255) * (255 - sa)) + d255((bl and 255) * both)
        return argb(a, minOf(a, r), minOf(a, g), minOf(a, b))
    }

    fun buf(m: Mode, d: IntArray, s: IntArray, op: Int) {
        if (m == Mode.NORMAL) { for (i in d.indices) { val c = s[i]; if (c != 0) d[i] = over(d[i], scale(c, op)) } }
        else for (i in d.indices) { val c = s[i]; if (c != 0) d[i] = px(m, d[i], scale(c, op)) }
    }
}
