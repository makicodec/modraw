package app.nanquim.engine

import kotlin.math.*

/**
 * Tira o tremor do sensor da caneta sem atrasar o traço. Mesma ideia do filtro 1€ (Casiez, Roussel e Vogel, 2012):
 * devagar, onde o tremor aparece, filtra mais; rápido, onde o atraso aparece, quase não filtra.
 * Posição em milímetros de tela, para valer igual em qualquer aparelho e em qualquer zoom.
 */
class Steady {
    /** 0 desligado, 1 leve, 2 médio, 3 forte. */
    @JvmField var level = 1
    @JvmField var x = 0f; @JvmField var y = 0f; @JvmField var p = 0f; @JvmField var tilt = 0f; @JvmField var ori = 0f
    private var tx = 0f; private var ty = 0f; private var t = 0L; private var v = 0f; private var vp = 0f
    private val hx = FloatArray(N); private val hy = FloatArray(N); private val hp = FloatArray(N); private val ht = LongArray(N); private var n = 0

    fun start(x0: Float, y0: Float, p0: Float, tl: Float, o: Float, t0: Long) { n = 0; v = 0f; vp = 0f; t = t0; set(x0, y0, p0, tl, o); tx = sin(tl) * cos(o); ty = sin(tl) * sin(o); put(x0, y0, p0, t0) }
    private fun set(x0: Float, y0: Float, p0: Float, tl: Float, o: Float) { x = x0; y = y0; p = p0; tilt = tl; ori = o }
    private fun put(a: Float, b: Float, c: Float, tm: Long) { val i = n % N; hx[i] = a; hy[i] = b; hp[i] = c; ht[i] = tm; n++ }
    fun add(x0: Float, y0: Float, p0: Float, tl: Float, o: Float, tm: Long) {
        if (level <= 0) { set(x0, y0, p0, tl, o); return }
        val dt = (tm - t).coerceIn(1, 100) / 1000f; t = maxOf(t, tm); put(x0, y0, p0, tm)
        // velocidade medida numa janela de ~25 ms: ponto a ponto, o próprio tremor pareceria movimento
        var k = n - 1; val first = maxOf(0, n - N); while (k > first && tm - ht[k % N] < WIN) k--
        val w = maxOf(tm - ht[k % N], 4L) / 1000f; val i = k % N
        val fall = exp(-dt / .06f)               // cai aos poucos, para não arredondar os cantos
        v = maxOf(hypot(x0 - hx[i], y0 - hy[i]) / w, v * fall); vp = maxOf(abs(p0 - hp[i]) / w, vp * fall)
        val a = k(CUT[level] + BETA[level] * v, dt); x += (x0 - x) * a; y += (y0 - y) * a
        p += (p0 - p) * k(PCUT[level] + 4f * vp, dt)
        // inclinação e direção juntas, como um vetor: a direção não salta quando a caneta está quase em pé
        val b = k(6f, dt); tx += (sin(tl) * cos(o) - tx) * b; ty += (sin(tl) * sin(o) - ty) * b
        tilt = asin(hypot(tx, ty).coerceAtMost(1f)); if (tilt > .01f) ori = atan2(ty, tx)
    }
    private fun k(cut: Float, dt: Float) = 1 - exp(-6.2831855f * cut * dt)
    private companion object { const val N = 32; const val WIN = 25L; val CUT = floatArrayOf(0f, 5f, 3f, 1.5f); val BETA = floatArrayOf(0f, 1.6f, .9f, .45f); val PCUT = floatArrayOf(0f, 10f, 7f, 4f) }
}

/** Decide se um toque é a palma da mão. Sem Android, para dar para testar no computador. */
class PalmGuard {
    @JvmField var on = true
    private var small = Float.MAX_VALUE; private var hover = false; private var hoverT = FAR; private var liftT = FAR
    /** A caneta está no ar, perto da tela. */
    fun hover(inside: Boolean, t: Long) { hover = inside; hoverT = t }
    fun lift(t: Long) { liftT = t }
    fun near(t: Long) = on && (hover && t - hoverT < 10_000 || t - hoverT in 0..250)
    /** A caneta acabou de sair da tela: o toque é a mão se ajeitando. */
    fun justLifted(t: Long) = on && t - liftT in 0..150
    /** A caneta está em uso: perto da tela ou levantada há pouco. */
    fun recent(t: Long) = near(t) || on && t - liftT in 0..1500
    /** Contato largo demais para um dedo. Só vale em telas que já mostraram contatos pequenos, porque algumas informam sempre o mesmo tamanho. */
    fun wide(mm: Float): Boolean { if (!(mm > 1f)) return false; small = minOf(small, mm); return on && mm > 20f && mm > small * 2.2f }
    private companion object { const val FAR = -1_000_000L }
}
