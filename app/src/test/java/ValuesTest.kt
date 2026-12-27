import app.nanquim.engine.*
import kotlin.math.*

/** Checagem de valores: cinza por luminosidade percebida, tons e limites. */
fun main() {
    var bad = 0; fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    fun g(v: Int) = argb(255, v, v, v)
    val v = Values()
    ok("os 256 cinzas não mudam", (0..255).all { v.of(g(it)) == g(it) })
    val r = java.util.Random(5); var e = 0.0; repeat(200_000) { val c = r.nextInt() or -0x1000000; e = maxOf(e, abs(Values.star(c) - Values.star(v.of(c)))) }; ok("L* igual ao da cor original (erro máx. %.3f)".format(e), e < .45)
    ok("valores de referência do CIELAB", abs(Values.star(argb(255, 255, 0, 0)) - 53.24) < .02 && abs(Values.star(argb(255, 0, 255, 0)) - 87.73) < .02 && abs(Values.star(argb(255, 0, 0, 255)) - 32.30) < .02 && abs(Values.star(-1) - 100) < .001)
    val am = v.of(argb(255, 255, 255, 0)) and 255; val az = v.of(argb(255, 0, 0, 255)) and 255; ok("amarelo ($am) bem mais claro que azul ($az); a média daria 170 e 85", am > 240 && az in 70..80)
    ok("transparência preservada", v.of(0x40ff0000) ushr 24 == 0x40)
    for (n in 3..5) { val t = Values(n); val s = (0..255).map { t.of(g(it)) and 255 }; ok("$n tons: ${s.distinct()}", s.distinct().size == n && s.first() == 0 && s.last() == 255 && s.zipWithNext().all { it.first <= it.second }) }
    val t = Values(3, intArrayOf(20, 80)); ok("limites ajustados valem", (0..255).all { val l = Values.star(g(it)); if (abs(l - 20) < .3 || abs(l - 80) < .3) true else (t.of(g(it)) and 255) == when { l < 20 -> 0; l < 80 -> 119; else -> 255 } })
    ok("limites nunca se cruzam", Values(5, intArrayOf(90, 10, 10, 200)).cuts.toList().let { it == it.sorted().distinct() && it.all { q -> q in 1..99 } })
    val p = IntArray(TN) { r.nextInt() or -0x1000000 }; repeat(300) { v.apply(p.clone()) }; val z = System.nanoTime(); repeat(1000) { v.apply(p.clone()) }; val us = (System.nanoTime() - z) / 1e6; println("custo por bloco de 128 px: %.1f µs".format(us)); ok("barato", us < 400)
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
