import app.nanquim.engine.*
import kotlin.math.*

/** Firmeza do sensor: mede tremor e atraso com uma caneta simulada a 200 leituras por segundo. */
fun main() {
    var bad = 0; fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    val sg = .04f                                     // tremor do sensor simulado: 0,04 mm
    /** Reta a v mm/s: devolve o tremor de lado (mm) e o atraso ao longo da linha (mm). */
    fun line(lv: Int, v: Float): Pair<Float, Float> { val s = Steady(); s.level = lv; val r = java.util.Random(4); var j = 0.0; var d = 0.0; var c = 0; s.start(0f, 0f, .5f, 0f, 0f, 0)
        for (i in 1..1200) { val x = v * i * .005f; s.add(x + r.nextGaussian().toFloat() * sg, r.nextGaussian().toFloat() * sg, .5f, 0f, 0f, i * 5L); if (i > 200) { j += s.y * s.y; d += x - s.x; c++ } }; return sqrt(j / c).toFloat() to (d / c).toFloat() }
    for (lv in 0..3) for (v in listOf(3f, 10f, 50f, 300f)) { val (j, d) = line(lv, v); println("  nível $lv a ${v.toInt()} mm/s: tremor %.3f mm, atraso %.3f mm".format(j, d)) }
    val z = line(0, 5f).first; ok("desligado não muda nada", abs(z - sg) < .003f)
    ok("leve corta o tremor lento pela metade", line(1, 5f).first < z * .55f); ok("forte corta mais que médio, e médio mais que leve", line(3, 5f).first < line(2, 5f).first && line(2, 5f).first < line(1, 5f).first)
    ok("leve atrasa menos de 0,15 mm até no traço rápido", listOf(3f, 10f, 50f, 300f, 800f).all { line(1, it).second < .15f }); ok("forte atrasa menos de 0,45 mm", listOf(3f, 10f, 50f, 300f, 800f).all { line(3, it).second < .45f })
    // canto vivo a 100 mm/s: quanto o traço passa longe da ponta do canto
    fun corner(lv: Int): Float { val s = Steady(); s.level = lv; s.start(0f, 0f, .5f, 0f, 0f, 0); var m = 99f; for (i in 1..80) { val q = i * .5f; s.add(if (q < 20) q else 20f, if (q < 20) 0f else q - 20, .5f, 0f, 0f, i * 5L); m = minOf(m, hypot(s.x - 20, s.y)) }; return m }
    ok("canto continua vivo no leve: ${corner(1)} mm", corner(1) < .12f)
    // pressão: tremor menor com a mão parada e soltura rápida preservada
    run { val s = Steady(); val r = java.util.Random(2); s.start(0f, 0f, .5f, 0f, 0f, 0); var e = 0.0; for (i in 1..600) { s.add(i * .1f, 0f, .5f + r.nextGaussian().toFloat() * .01f, 0f, 0f, i * 5L); if (i > 100) e += (s.p - .5).pow(2) }; val sd = sqrt(e / 500); ok("pressão mais estável (%.4f de 0.0100)".format(sd), sd < .0065)
        var w = 0f; for (i in 1..10) { val p = .5f - i * .05f; s.add(60f + i, 0f, p, 0f, 0f, 3000 + i * 5L); w = maxOf(w, s.p - p) }; ok("soltar rápido em 50 ms atrasa pouco a pressão (%.3f)".format(w), w < .09f) }
    // direção da caneta passando de +180° para -180° não dá a volta
    run { val s = Steady(); s.start(0f, 0f, .5f, .8f, 3.1f, 0); var m = 9f; for (i in 1..100) { s.add(i.toFloat(), 0f, .5f, .8f, -3.1f, i * 5L); m = minOf(m, abs(s.ori)) }; ok("direção não dá a volta", m > 3f && abs(s.tilt - .8f) < .01f) }
    run { val s = Steady(); s.start(1f, 1f, .5f, 0f, 0f, 10); s.add(2f, 2f, .6f, 0f, 0f, 10); s.add(3f, 3f, .6f, 0f, 0f, 5); ok("hora repetida ou fora de ordem não quebra", s.x.isFinite() && s.p.isFinite()) }
    // palma
    run { val g = PalmGuard(); ok("tela que só informa contatos grandes não bloqueia", !g.wide(40f) && !g.wide(42f)); val h = PalmGuard(); h.wide(6f); ok("dedo de 12 mm passa, palma de 28 mm não", !h.wide(12f) && h.wide(28f)); h.on = false; ok("desligada não bloqueia", !h.wide(28f))
        val k = PalmGuard(); ok("sem caneta, tudo livre", !k.near(5000) && !k.justLifted(5000)); k.hover(true, 6000); ok("caneta no ar", k.near(9000) && !k.near(17000)); k.hover(false, 9000); ok("saiu do ar", k.near(9100) && !k.near(9400)); k.lift(10000); ok("logo após o traço", k.justLifted(10100) && !k.justLifted(10200)) }
    // lápis novos: nomes únicos, salvam e abrem iguais, e a inclinação só vale depois de 35°
    run { val l = Presets.all().filter { it.cat == "Lápis" }; ok("23 lápis, sem nome repetido", l.size == 23 && l.map { it.name }.toSet().size == 23); ok("salvam e abrem iguais", l.all { b -> val q = Brush.decode(b.encode()); q.v.contentEquals(b.v) && q.name == b.name && q.tex == b.tex && q.tip == b.tip && q.mode == b.mode })
        fun ink(n: String, deg: Float): Pair<Int, Int> { val t = Tiles(400, 200); val b = l.first { it.name == n }.copy(); b[P.JSIZE] = 0f; b[P.JOPAC] = 0f; b[P.SIZE] = 14f; val s = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts()); for (i in 0..40) s.add(40f + i * 8, 100f, .8f, deg * PI.toFloat() / 180); s.finish(); var hgt = 0; var top = 0; for (y in 0 until 200) { var sum = 0; for (x in 100 until 300) sum += t.get(x, y) ushr 24; if (sum > 400) hgt++; top = maxOf(top, sum / 200) }; return hgt to top }
        val a = ink("Lápis 2B", 0f); val b = ink("Lápis 2B", 33f); val c = ink("Lápis 2B", 58f); println("  2B em pé $a, a 33° $b, deitado $c (largura, escuro)"); ok("posição normal não muda o traço", a == b); ok("deitar alarga e clareia", c.first > a.first * 2 && c.second < a.second)
        /** Escuro médio do miolo do traço, em várias alturas, para o grão do papel não enganar a conta. */
        fun dark(n: String): Int { var s = 0L; var c = 0; for (h in 0..7) { val t = Tiles(500, 400); val b = l.first { it.name == n }.copy(); b[P.SIZE] = 24f; val y0 = 60f + h * 37; val k = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts()); for (i in 0..50) k.add(40f + i * 8, y0, .8f); k.finish(); for (y in y0.toInt() - 3..y0.toInt() + 3) for (x in 80 until 400) { s += t.get(x, y) ushr 24; c++ } }; return (s / c).toInt() }
        val g = listOf("Lápis 4H", "Lápis 2H", "Lápis HB", "Lápis 2B", "Lápis 4B", "Lápis 8B").map { dark(it) }; println("  escuro de 4H a 8B: $g"); ok("de 4H a 8B, cada vez mais escuro", g.zipWithNext().all { it.first < it.second }) }
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) kotlin.system.exitProcess(1)
}
