package app.nanquim.engine

import kotlin.math.*

/**
 * Checagem de valores: troca cada cor pelo cinza de mesma luminosidade percebida (L* do CIELAB).
 * Dois cinzas têm o mesmo L* quando têm a mesma luminância Y, então basta calcular Y com as cores em luz linear e voltar para sRGB; a média de vermelho, verde e azul erraria feio.
 * Só serve para exibição: quem chama aplica numa cópia.
 */
class Values(val tones: Int = 0, cuts: IntArray = even(tones)) {
    /** Limites entre os tons, em L* (0 preto, 100 branco), sempre crescentes. */
    val cuts: IntArray = cuts.clone().also { c -> for (i in c.indices) c[i] = c[i].coerceIn(maxOf(1, if (i > 0) c[i - 1] + 1 else 1), 99 - (c.size - 1 - i)) }
    private val out = IntArray(65536)
    init { for (y in out.indices) { val v = if (tones < 2) enc(y / 65535.0) else enc(lum(100.0 * band(star(y / 65535.0)) / (tones - 1))); out[y] = v shl 16 or (v shl 8) or v } }
    private fun band(l: Double): Int { var i = 0; while (i < cuts.size && l >= cuts[i]) i++; return i }
    /** Cor já misturada com o papel, ou com transparência não multiplicada. */
    fun of(c: Int) = (c and -0x1000000) or out[minOf(65535, R[c shr 16 and 255] + G[c shr 8 and 255] + B[c and 255])]
    fun apply(p: IntArray) { for (i in p.indices) p[i] = of(p[i]) }

    companion object {
        private fun lin(v: Int): Double { val c = v / 255.0; return if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4) }
        private fun enc(y: Double) = ((if (y <= .0031308) y * 12.92 else 1.055 * y.pow(1 / 2.4) - .055) * 255).roundToInt().coerceIn(0, 255)
        private fun tab(k: Double) = IntArray(256) { (lin(it) * k * 65535).roundToInt() }
        private val R = tab(.2126); private val G = tab(.7152); private val B = tab(.0722)
        /** L* a partir da luminância, e o contrário. */
        fun star(y: Double) = if (y <= 216.0 / 24389) y * 24389 / 27 else 116 * cbrt(y) - 16
        fun lum(l: Double) = if (l <= 8) l * 27 / 24389 else ((l + 16) / 116).pow(3)
        fun star(c: Int) = star((lin(c shr 16 and 255) * .2126 + lin(c shr 8 and 255) * .7152 + lin(c and 255) * .0722))
        fun even(n: Int) = IntArray(maxOf(0, n - 1)) { (100f * (it + 1) / n).roundToInt() }
    }
}
