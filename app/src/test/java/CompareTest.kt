import app.nanquim.engine.*
import kotlin.math.*

/** Comparação com a referência: proporção, ângulo e encaixe pelos pontos. */
fun main() {
    var bad = 0
    fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    val pts = listOf(300.0 to 200.0, 700.0 to 250.0, 520.0 to 900.0, 150.0 to 640.0); val nm = listOf("Olhos", "Boca", "Queixo", "Ombro")
    val same = Compare(1000, 1200, 1000, 1200); pts.forEachIndexed { i, p -> same.marks.add(Mark(nm[i], p.first, p.second, p.first, p.second)) }
    ok("imagem com ela mesma: 0% e 0°", same.diffs().size == 6 && same.diffs().all { abs(it.pct) < 1e-9 && abs(it.deg) < 1e-9 && it.text().isEmpty() })
    val half = Compare(1000, 1200, 500, 600); pts.forEachIndexed { i, p -> half.marks.add(Mark(nm[i], p.first, p.second, p.first / 2, p.second / 2)) }; ok("a mesma imagem em outro tamanho também dá zero", half.diffs().all { abs(it.pct) < 1e-9 && abs(it.deg) < 1e-9 })
    fun rot(p: Pair<Double, Double>, g: Double, k: Double): Pair<Double, Double> { val a = Math.toRadians(g); val u = p.first - 500; val v = p.second - 600; return 500 + (u * cos(a) - v * sin(a)) * k to 600 + (u * sin(a) + v * cos(a)) * k }
    for (g in listOf(10.0, -10.0, 170.0)) { val c = Compare(1000, 1200, 1000, 1200); pts.forEachIndexed { i, p -> val q = rot(p, g, 1.0); c.marks.add(Mark(nm[i], q.first, q.second, p.first, p.second)) }; ok("cópia girada $g° acusa $g° antes do encaixe", c.diffs().all { abs(it.deg - g) < 1e-6 && abs(it.pct) < 1e-6 }); if (g == 10.0) println("     " + c.diffs()[0].text()); ok("  e zero depois", c.fit() && abs(c.rot - g) < 1e-6 && c.diffs().all { abs(it.deg) < 1e-6 && abs(it.pct) < 1e-6 }) }
    for (f in listOf(false, true)) { val c = Compare(1000, 1200, 800, 900); c.flip = f; c.scale = 1.7; c.rot = -33.0; c.tx = 40.0; c.ty = -90.0; for (p in pts) { val q = c.map(p.first, p.second); c.marks.add(Mark("p", q[0], q[1], p.first, p.second)) }; c.reset(); c.flip = f; ok("recupera posição, giro e tamanho" + if (f) " com espelho" else "", c.fit() && abs(c.scale - 1.7) < 1e-9 && abs(c.rot + 33) < 1e-9 && abs(c.tx - 40) < 1e-6 && abs(c.ty + 90) < 1e-6) }
    val t = Compare(1000, 1000, 1000, 1000); t.marks.add(Mark("Olhos", 500.0, 200.0, 500.0, 200.0)); t.marks.add(Mark("Queixo", 500.0, 648.0, 500.0, 600.0)); ok("frase: " + t.diffs()[0].text(), t.diffs()[0].text() == listOf("Distância entre olhos e queixo 12% maior que na referência"))
    t.marks.add(Mark("Ombro", 200.0, 600.0, 200.0, 600.0)); ok("maior diferença vem primeiro", t.diffs().zipWithNext().all { it.first.size >= it.second.size } && t.diffs()[0].size >= 12)
    val k = Compare(1000, 1000, 1000, 1000); k.turn(30.0, 2.0, 100.0, 100.0); val u = k.map(100.0, 100.0); ok("gira em volta do ponto tocado", hypot(u[0] - 100, u[1] - 100) < 1e-9); k.turn(-30.0, .5, 100.0, 100.0); ok("ida e volta", abs(k.tx) < 1e-9 && abs(k.ty) < 1e-9 && abs(k.scale - 1) < 1e-12)
    val m = java.util.TreeMap<String, String>(); t.tx = 3.5; t.flip = true; t.write(m); val r = Compare(1000, 1000, 1000, 1000); r.read(m); ok("guardar e abrir", r.tx == 3.5 && r.flip && r.marks.map { it.name } == listOf("Olhos", "Queixo", "Ombro") && r.marks[1].dy == 648.0); r.read(mapOf("encaixe" to "x", "pontos" to "lixo")); ok("dados estragados não derrubam", r.marks.isEmpty())
    ok("um ponto só não encaixa", !Compare(10, 10, 10, 10).fit()); val z = Compare(100, 100, 100, 100); z.marks.add(Mark("a", 5.0, 5.0, 5.0, 5.0)); z.marks.add(Mark("b", 5.0, 5.0, 5.0, 5.0)); ok("pontos juntos: não mede nem quebra", z.diffs().isEmpty() && !z.fit())
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
