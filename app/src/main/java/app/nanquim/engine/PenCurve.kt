package app.nanquim.engine

import kotlin.math.pow

/**
 * Calibração global da caneta: pressão do hardware → pressão usada pelos pincéis.
 * lo/hi = faixa que a mão realmente alcança; out0 = saída mínima; mid = saída no meio da faixa (0,5 = linear 1:1).
 */
class PenCurve(@JvmField var lo: Float = 0f, @JvmField var hi: Float = 1f, @JvmField var mid: Float = .5f, @JvmField var out0: Float = 0f) {
    fun map(p: Float): Float {
        val t = ((p - lo) / (hi - lo).coerceAtLeast(.02f)).coerceIn(0f, 1f)
        if (mid == .5f && out0 == 0f) return t
        val g = (kotlin.math.ln(mid.coerceIn(.05f, .95f)) / kotlin.math.ln(.5f))
        return out0 + (1 - out0) * t.pow(g)
    }
    fun encode() = "$lo,$hi,$mid,$out0"
    companion object {
        fun decode(s: String?): PenCurve { val v = s?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return PenCurve(); return if (v.size == 4) PenCurve(v[0], v[1], v[2], v[3]) else PenCurve() }
        /** Ajusta a faixa a partir de amostras de um traço leve e de um traço forte. */
        fun calibrate(light: List<Float>, strong: List<Float>): PenCurve? {
            if (light.size < 8 || strong.size < 8) return null
            val a = light.sorted(); val b = strong.sorted(); val lo = a[a.size / 10]; val hi = b[b.size * 8 / 10]
            return if (hi - lo < .08f) null else PenCurve((lo * .8f), hi)
        }
    }
}
