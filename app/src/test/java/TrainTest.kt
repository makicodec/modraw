import app.nanquim.engine.*
import java.util.Random
import kotlin.math.*

/** Folha que não desenha: só confere se os números são válidos. */
class Nada(override val d: Float) : Board {
    var bad = 0; private fun ok(vararg v: Float) { if (v.any { !it.isFinite() }) bad++ }
    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, col: Int, w: Float, dash: Boolean) = ok(x0, y0, x1, y1)
    override fun path(p: FloatArray, fill: Int, col: Int, w: Float, close: Boolean, dash: Boolean) = ok(*p)
    override fun oval(x: Float, y: Float, rx: Float, ry: Float, fill: Int, col: Int, w: Float) = ok(x, y, rx, ry)
    override fun tag(t: String, x: Float, y: Float, col: Int) = ok(x, y)
    override fun num(t: String, x: Float, y: Float) = ok(x, y)
    override fun man(x: Float, y: Float, h: Float, col: Int) = ok(x, y, h)
    override fun image(px: IntArray, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float) = ok(x, y, w, h)
}

/** Resolve o exercício como ele deve ser resolvido. */
fun solve(t: Task) { if (t.draws) { t.strokes.clear(); t.strokes.addAll(t.perfect ?: t.aims.map { Stroke(Trace.even(it.ideal, 90)) }) } else if (t.pegs.isNotEmpty()) for (p in t.pegs) p.move(p.gx, p.gy) else if (t.dials.isNotEmpty()) for (q in t.dials) q.v = q.goal else { t.taps.clear(); t.taps.addAll(t.order) } }

/** Todos os exercícios: a resposta certa dá erro zero, cabe na folha e a errada é percebida. */
fun main() { var bad = 0; val faults = LinkedHashMap<String, Int>(); fun no(k: String) { bad++; faults[k] = (faults[k] ?: 0) + 1 }
    val sizes = listOf(740f to 650f, 720f to 560f, 1480f to 1300f, 1440f to 1120f, 380f to 380f); val dummy = Nada(1f); val ids = HashSet<String>(); var n = 0
    for (m in Trainer.mods) { for (e in m.all) { if (!ids.add(e.id)) no("${e.id}: nome repetido"); if ('|' in e.label + e.short + e.ask + e.tip) no("${e.id}: texto com barra")
        for (lv in 0..2) for ((si, z) in sizes.withIndex()) for (s in 0 until 60) { val (w, h) = z; val den = if (w > 1000) 2f else 1f; val k = "${m.id}/${e.id} n$lv"; n++; try { val r = Random(s * 31L + si); val t = e.make(Gen(r, w, h, lv, den)); val t2 = e.make(Gen(Random(s * 31L + si), w, h, lv, den))
            fun inn(x: Float, y: Float, q: Float = 2f) = x >= -q && y >= -q && x <= w + q && y <= h + q
            if (s < 6) { t.show(dummy, false) }; if (t.draws) for (q in t.perfect ?: t.aims.map { Stroke(it.ideal) }) { if (!(0 until q.p.size step 2).all { inn(q.p[it], q.p[it + 1]) }) no("$k: traço certo fora da folha") }
            for (p in t.pegs) { if (!inn(p.gx, p.gy)) no("$k: ponto certo fora da folha"); if (!inn(p.x, p.y)) no("$k: ponto começa fora"); val u = p.x; val v = p.y; p.move(u, v); if (hypot(p.x - u, p.y - v) > 3) no("$k: ponto começa fora do trilho"); if (t.pegs.size == 1 && p.miss() < e.good) no("$k: já começa certo") }
            for (q in t.dials) { if (q.goal !in q.lo..q.hi || q.v !in q.lo..q.hi) no("$k: barra não alcança") }
            for (q in t.spots) if (!inn(q.x - q.rx * .6f, q.y - q.ry * .6f) || !inn(q.x + q.rx * .6f, q.y + q.ry * .6f)) no("$k: lugar de tocar fora da folha")
            if (t.spots.isNotEmpty() && (t.order.isEmpty() || t.order.any { it !in t.spots.indices })) no("$k: sem resposta")
            if (t.judge == null && t.aims.size > 1) { solve(t); t.strokes.removeAt(t.strokes.size - 1); if (t.check(e::num) != null) no("$k: corrigiu faltando traço"); t.strokes.clear() }
            solve(t); val c = t.check(e::num); if (c == null) no("$k: resposta certa não aceita (${t.need})") else if (c.mean > max(.6f, e.good * .12f) || !c.mean.isFinite()) no("$k: resposta certa deu erro"); if (s < 6) t.show(dummy, true)
            // resposta ruim
            when { t2.draws -> { val l = (t2.perfect ?: t2.aims.map { Stroke(Trace.even(it.ideal, 40)) }); for ((i, q) in l.withIndex()) t2.strokes.add(Stroke(FloatArray(q.p.size) { j -> val sh = Trace.size(q.p) * .24f; val v = (j / 2) / (q.p.size / 2f); val n = q.p.size; val ex = q.p[n - 2] - q.p[0]; val ey = q.p[n - 1] - q.p[1]; val el = hypot(ex, ey); q.p[j] + sh * (v - .3f) * (if (el > sh) (if (j % 2 == 0) -ey else ex) / el else if (j % 2 == 0) .8f else 1f) * (if (i % 2 == 0) 1 else -1) }, FloatArray(q.f.size) { v -> .2f + .6f * v / q.f.size })); val b = t2.check(e::num); if (b != null && b.mean < e.good) no("$k: resposta ruim passou") }
                t2.pegs.isEmpty() && t2.dials.isEmpty() -> { t2.taps.addAll(if (t2.order.size == 1) listOf((t2.order[0] + 1) % t2.spots.size) else t2.order.reversed()); if (t2.check(e::num)!!.mean < 1) no("$k: toque errado passou") } else -> { val b = t2.check(e::num)!!; if (b.mean < e.good) no("$k: sem mexer já passa") } }
        } catch (x: Exception) { no("$k: ${x.javaClass.simpleName} ${x.message} em ${x.stackTrace.firstOrNull { "Train" in it.className }}") } } }
        for (p in m.pages) for (z in sizes) try { val t = p.make(Gen(Random(5), z.first, z.second, 1, if (z.first > 1000) 2f else 1f)); val r = Random(7); t.show(dummy, false); t.say?.invoke(); repeat(40) { for (q in t.pegs) q.move(r.nextFloat() * z.first, r.nextFloat() * z.second); for (q in t.dials) q.v = q.lo + (q.hi - q.lo) * r.nextFloat(); t.show(dummy, false); if (t.say!!().isBlank()) no("${p.name}: sem frase"); for (q in t.pegs) if (q.x < -2 || q.y < -2 || q.x > z.first + 2 || q.y > z.second + 2) no("${m.id}/${p.name}: ponto sai da folha") } } catch (x: Exception) { no("lição ${p.name}: ${x.javaClass.simpleName} ${x.message} em ${x.stackTrace.firstOrNull { "Train" in it.className }}") } }
    if (dummy.bad > 0) no("números inválidos no desenho: ${dummy.bad}")
    // medidas
    fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHOU ") + n); if (!c) bad++ }
    ok("5 graus são 5 graus", abs(Trace.turn(Trace.angle(floatArrayOf(0f, 0f, 100f, 100 * tan(5 * PI / 180).toFloat())), 0f) - 5) < .05f); ok("180 e 0 graus são a mesma linha", Trace.turn(179f, 1f) == 2f); ok("traço deslocado 10 em 100 dá 10%", abs(Trace.off(floatArrayOf(0f, 10f, 100f, 10f), floatArrayOf(0f, 0f, 100f, 0f)) - 10) < .5f); ok("meio traço é percebido", Trace.off(floatArrayOf(0f, 0f, 50f, 0f), floatArrayOf(0f, 0f, 100f, 0f)) > 5)
    ok("tom de ida e volta", (5..95 step 10).all { abs(Tint.light(Tint.tone(it.toFloat())) - it) < .6f }); ok("cor na claridade pedida", (0 until 360 step 30).all { abs(Tint.light(Tint.at(it.toFloat(), .7f, 45f)) - 45) < 1.2f || Tint.light(Tint.hsv(it.toFloat(), .7f, 1f)) < 45 })
    var s: String? = null; for (i in 1..30) s = Record.add(s, i / 2f); ok("guarda os últimos 20", Record.read(s).size == 20 && Record.read(s).last() == 15f); ok("registro estragado não derruba", Record.read("x 1.5 NaN 2") == listOf(1.5f, 2f)); ok("nível sobe e desce", Record.next(listOf(1f, 1f, 1f), 2f, 0) == 1 && Record.next(listOf(9f, 9f, 9f), 2f, 1) == 0 && Record.next(listOf(9f, 1f, 1f), 2f, 1) == 1 && Record.next(listOf(1f, 1f, 1f), 2f, 2) == 2)
    ok("dias seguidos", Record.streak(setOf(10L, 9L, 8L, 5L), 10) == 3 && Record.streak(setOf(9L, 8L), 10) == 2 && Record.streak(setOf(8L), 10) == 0); ok("treino do dia repete no mesmo dia e tem perspectiva", (0L..400L).all { d -> val x = Trainer.daily(d); x.map { it.id } == Trainer.daily(d).map { it.id } && x.size == 6 && x.distinct().size == 6 && x.any { it in TrainPersp.mod.all } })
    for ((k, v) in faults) println("FALHOU $k ($v vezes)"); println("${ids.size} exercícios, $n sorteios")
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
