package app.nanquim.ui

import android.animation.ValueAnimator
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/**
 * Mola interrompível: mudar o alvo no meio conserva posição e velocidade, sem salto.
 * response = segundos para chegar perto do alvo; damping 1 = sem balanço.
 */
class Spring(var value: Float, private val response: Float = .32f, private val damping: Float = 1f, private val f: (Float) -> Unit) : Choreographer.FrameCallback {
    var velocity = 0f; var target = value; private set; private var last = 0L; private var on = false; private var end: (() -> Unit)? = null
    val running get() = on
    fun to(t: Float, v: Float? = null, then: (() -> Unit)? = null) {
        target = t; if (v != null) velocity = v; end = then
        if (!ValueAnimator.areAnimatorsEnabled()) { stop(); value = t; velocity = 0f; f(t); then?.invoke(); return }
        if (!on) { on = true; last = 0L; Choreographer.getInstance().postFrameCallback(this) }
    }
    fun snap(v: Float) { stop(); value = v; target = v; velocity = 0f; f(v) }
    fun stop() { if (on) Choreographer.getInstance().removeFrameCallback(this); on = false; end = null }
    override fun doFrame(t: Long) {
        if (!on) return
        val dt = if (last == 0L) 1 / 120f else ((t - last) / 1e9f).coerceIn(.001f, .05f); last = t
        val w = 2 * PI.toFloat() / response; val n = ceil(dt / .004f).toInt(); val h = dt / n
        repeat(n) { val a = -w * w * (value - target) - 2 * damping * w * velocity; velocity += a * h; value += velocity * h }
        val eps = maxOf(.0005f, abs(target) * .0005f)
        if (abs(value - target) < eps && abs(velocity) < eps * 20) { value = target; velocity = 0f; on = false; f(value); val e = end; end = null; e?.invoke() } else { f(value); Choreographer.getInstance().postFrameCallback(this) }
    }
}

/** Encolhe de leve no instante do toque e volta com mola. */
fun View.springy(k: Float = .92f) {
    val s = Spring(1f, .22f, .8f) { scaleX = it; scaleY = it }
    setOnTouchListener { _, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> s.to(k); MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> s.to(1f) }; false }
}
/** Entrada de janelas e pop-ups a partir de um ponto. */
fun View.appear(from: Float = .94f) { alpha = 0f; scaleX = from; scaleY = from; Spring(0f, .28f, .9f) { val q = it; alpha = q.coerceIn(0f, 1f); val z = from + (1 - from) * q; scaleX = z; scaleY = z }.to(1f) }
