package app.nanquim.ui

import android.content.Context
import app.nanquim.engine.Fine

/** Qualidade escolhida para desenhos novos. Vale também para as folhas do Estudo. */
object Quality {
    private fun prefs(x: Context) = x.getSharedPreferences("nq", 0)
    fun level(x: Context) = prefs(x).getInt("qualidade", 1).coerceIn(0, 2)
    fun set(x: Context, l: Int) { prefs(x).edit().putInt("qualidade", l).apply() }
    /** Animações têm muitos quadros, então cada um usa menos pontos. */
    fun of(x: Context, w: Int, h: Int, anim: Boolean = false) = Fine.pick(level(x), w, h, Runtime.getRuntime().maxMemory()).let { if (anim) minOf(it, Fine.best(w, h, 5_000_000L)) else it }
    fun name(k: Float) = if (k == 1f) "Qualidade normal" else "Qualidade ${if (k == 1.5f) "1,5" else "${k.toInt()}"}×"
}
