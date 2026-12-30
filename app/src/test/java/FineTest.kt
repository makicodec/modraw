import app.nanquim.engine.*
import java.io.ByteArrayOutputStream
import kotlin.math.*

private var bad = 0
private fun f(n: String, v: Boolean, d: String = "") { println((if (v) "ok     " else "FALHA  ") + n + if (d.isEmpty()) "" else " ($d)"); if (!v) bad++ }
private fun doc(k: Float, w: Int = 2048, h: Int = 2048): Doc { val d = Doc(Fine.side(w, k), Fine.side(h, k)); d.dpi = (300 * k).roundToInt(); d.paper = -1; val l = d.newLayer(Kind.PAINT, "Camada 1"); d.root.add(l); d.active = l.id; return d }
/** O mesmo gesto da mão, feito de longe, num desenho de qualidade k. */
private fun risco(d: Doc, b0: Brush, pts: List<FloatArray>, k: Float = d.fine): IRect { val b = b0.copy(); b.fine = k; val s = Stroker(Writer(d.cur!!.px), b, 0xff1f2b22.toInt(), 7, StrokeOpts()); val r = IRect(); for ((i, p) in pts.withIndex()) { s.add(p[0] * k, p[1] * k, p[2], 0f, 0f, i * 8f); r.add(s.flush()) }; r.add(s.finish()); return r }
private fun onda(x: Float, y: Float, w: Float, h: Float, n: Int = 40) = List(n) { val t = it / (n - 1f); floatArrayOf(x + w * t, y + h * sin(t * 9f), .35f + .5f * sin(t * 3.1f)) }
private fun cinza(d: Doc, x: Int, y: Int, w: Int, h: Int, lado: Int, k: Float = d.fine): FloatArray { val p = d.flatten(); return FloatArray(lado * lado) { i -> val u = (x + (i % lado + .5f) * w / lado) * k; val v = (y + (i / lado + .5f) * h / lado) * k; (lum(Raster.sample(p, d.w, d.h, u - .5f, v - .5f)) / 255f) } }
private fun dif(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += abs(a[i] - b[i]); return s / a.size * 255 }
private fun ms(n: Int = 5, g: () -> Unit): Float { g(); var m = Float.MAX_VALUE; repeat(n) { val t = System.nanoTime(); g(); m = minOf(m, (System.nanoTime() - t) / 1e6f) }; return m }

fun main() {
    for (b in listOf(300, 72)) for (k in Fine.LEVELS) f("qualidade $k guardada em $b", Fine.of((b * k).roundToInt()) == k && Fine.base((b * k).roundToInt()) == b); f("arquivo antigo é normal", Fine.of(300) == 1f && Fine.of(72) == 1f && Fine.of(350) == 1f)
    val mem = 576L shl 20; for ((w, h) in listOf(2048 to 2048, 1440 to 2160, 2480 to 3508, 1748 to 2480, 1080 to 1350, 1920 to 1080, 1600 to 6000)) { val a = Fine.pick(1, w, h, mem); val m = Fine.pick(2, w, h, mem); println("       $w×$h  alta $a = ${Fine.side(w, a)}×${Fine.side(h, a)}   máxima $m = ${Fine.side(w, m)}×${Fine.side(h, m)}"); f("alta ajuda $w×$h", a > 1f && m >= a) }
    for (mb in listOf(192, 256, 384, 512, 576)) { val a = Fine.pick(1, 2048, 2048, mb.toLong() shl 20); val p = Fine.side(2048, a).toLong().let { it * it * 4 }; f("com $mb MB cabem seis camadas cheias na alta", a == 1f || p * 6 <= mb.toLong() shl 20, "qualidade $a") }

    // aparência: visto na medida escolhida, o traço é o mesmo; de perto, tem mais detalhe de verdade
    val alvo = 8f; val todos = Presets.all().filter { !it.eng.direct && it.eng != Eng.CLONE && it.aa }; var pior = 0f; var qual = ""; var fios = 0f; val nit = ArrayList<Float>()
    for (b in todos) { val o = onda(60f, 128f, 130f, 26f); val r = listOf(1f, 2f).map { k -> val d = doc(k, 256, 256); risco(d, b, o); d }
        val a = r[0].small(64, 64); val c = r[1].small(64, 64); var s = 0f; var n = 0; for (i in a.indices) { val p = lum(a[i]); val q = lum(c[i]); if (p < 250 || q < 250) { s += abs(p - q); n++ } }; val e = if (n == 0) 0f else s / n; if (b[P.SCATTER] == 0f && b[P.JSIZE] == 0f && b[P.JANGLE] == 0f && b.eng == Eng.PIXEL) { if (b.tip >= 2) fios = maxOf(fios, e) else if (e > pior) { pior = e; qual = b.name } }; if (e > 12) println("       ${b.name}: diferença ${"%.1f".format(e)}") }
    f("pincéis parecem os mesmos na qualidade alta", pior < 14f, "pior $qual ${"%.1f".format(pior)} de 255")
    f("pontas de cerdas ficam parecidas", fios < 24f, "%.1f".format(fios))
    val pen = Presets.all().first { it.name == "Caneta G" }; val olho = onda(100f, 100f, 40f, 8f); val ref = doc(alvo, 256, 256).also { risco(it, pen, olho, alvo) }; val cr = cinza(ref, 90, 80, 60, 40, 400, alvo)
    val er = listOf(1f, 2f, 3f, 4f).map { k -> val d = doc(k, 256, 256); risco(d, pen, olho); dif(cinza(d, 90, 80, 60, 40, 400), cr) }; println("       traço de longe, erro de perto por qualidade 1, 2, 3, 4: " + er.joinToString { "%.2f".format(it) }); f("traço de longe melhora de verdade", er[1] < er[0] * .62f && er[2] < er[1] && er[3] < er[2])

    val roda = List(13) { val t = it * PI.toFloat() / 6; floatArrayOf(128f + 30 * cos(t), 128f + 30 * sin(t), .6f) }; fun lento(k: Float): Doc { val d = doc(k, 256, 256); val b = pen.copy(); b.fine = k; b[P.STAB] = 15f; val s = Stroker(Writer(d.cur!!.px), b, 0xff1f2b22.toInt(), 7, StrokeOpts()); var t = 0f; for (p in roda) { s.add(p[0] * k, p[1] * k, p[2], 0f, 0f, t); t += 8; repeat(9) { if (s.needsTick) s.tick(t); t += 16 } }; s.finish(); return d }
    val lr = cinza(lento(alvo.coerceAtMost(4f)), 88, 88, 80, 80, 400); val l1 = dif(cinza(lento(1f), 88, 88, 80, 80, 400), lr); val l2 = dif(cinza(lento(2f), 88, 88, 80, 80, 400), lr); f("curva feita devagar tem a mesma forma em qualquer qualidade", l2 < l1 * .62f, "%.2f e %.2f".format(l1, l2))

    // trocar a qualidade do desenho aberto
    val d = doc(1f, 512, 512); risco(d, pen, onda(60f, 100f, 300f, 40f)); d.cur!!.border = 4; val v = d.newLayer(Kind.VECTOR, "Vetor"); d.root.add(v); v.strokes = listOf(VStroke(FloatArray(60) { val i = it / 3; when (it % 3) { 0 -> 80f + i * 15; 1 -> 300f + 30 * sin(i * .7f); else -> .8f } }, pen.copy(), 0xff1f2b22.toInt(), 3)); Vec.render(v, 512, 512)
    val antes = d.small(128, 128); val h = History(1L shl 30); h.push(d.snap("Qualidade")); val velho = d.root.map { it.copy() }; Ops.refine(d, 2f); f("tamanho, pontos por polegada e borda", d.w == 1024 && d.h == 1024 && d.dpi == 600 && d.cur!!.border == 8 && d.fine == 2f)
    val dep = d.small(128, 128); var e = 0f; for (i in antes.indices) e = maxOf(e, abs(lum(antes[i]) - lum(dep[i])).toFloat()); f("o desenho continua no lugar", e < 40, "maior diferença $e")
    val io = ByteArrayOutputStream().also { Files.save(d, it) }.toByteArray(); val g = Files.load(io.inputStream()); f("arquivo guarda a qualidade", g.fine == 2f && g.w == 1024 && g.all().first { it.kind == Kind.VECTOR }.strokes[0].brush.fine == 2f && g.flatten().contentEquals(d.flatten()))
    val zip = java.util.zip.GZIPInputStream(io.inputStream()).readBytes(); f("arquivo é um GZIP comum, que as versões antigas abrem", zip.size > 100 && java.nio.ByteBuffer.wrap(zip).int == 0x4e514d31); for (n in listOf(0, 1, 524288, 524289, 9_000_001)) { val a = ByteArray(n) { (it * 31 + it / 977).toByte() }; val o = ByteArrayOutputStream(); FastGzip(o).use { q -> var i = 0; while (i < n) { val m = minOf(n - i, 70_001); q.write(a, i, m); i += m } }; f("compressão de $n bytes", java.util.zip.GZIPInputStream(o.toByteArray().inputStream()).readBytes().contentEquals(a)) }
    run { val q = doc(1f, 300, 300); Raster.fill(Writer(q.cur!!.px), ByteArray(300 * 300) { -1 }, null, false, Mode.NORMAL, 255) { x, y -> argb(255, x and 255, y and 255, 9) }; val c = q.cur!!; q.root.add(c.copy().also { it.name = "Cópia" }); val r = Files.load(ByteArrayOutputStream().also { Files.save(q, it) }.toByteArray().inputStream()); val a = r.root[0].px; val b = r.root[1].px
        f("camada duplicada divide a memória ao reabrir", a.t.indices.all { a.t[it] === b.t[it] } && a.t.any { it != null }); val antesB = b.t[0]!!.copyOf(); Writer(a).let { w -> Raster.fill(w, ByteArray(300 * 300) { -1 }, null, false, Mode.NORMAL, 255) { _, _ -> -1 } }; f("mudar uma não muda a outra", b.t[0]!!.contentEquals(antesB) && !a.t[0]!!.contentEquals(antesB)) }
    h.undo(d); f("desfazer volta a qualidade", d.w == 512 && d.dpi == 300 && d.small(128, 128).contentEquals(antes)); h.redo(d); f("refazer também", d.w == 1024 && d.dpi == 600)
    f("pincel guarda e lê", Brush.decode(pen.copy().also { it.fine = 1.5f }.encode()).fine == 1.5f && !pen.encode().contains(";q="))

    // refazer só o que mudou
    val z = doc(2f, 512, 512); risco(z, pen, onda(60f, 100f, 300f, 40f)); val s0 = z.snap("a"); val r = risco(z, pen, onda(300f, 400f, 100f, 20f)); val c = IRect(); f("acha o pedaço que mudou", changed(s0.root, z.root, c) && !c.empty && c.x0 <= r.x0 && c.y0 <= r.y0 && c.x1 >= r.x1 && c.y1 >= r.y1 && c.w < z.w); z.cur!!.opacity = 100; f("mudança de camada refaz tudo", !changed(s0.root, z.root, IRect()))
    val fl = z.flatten(); val sm = z.small(z.w, z.h); f("redução sem perda no mesmo tamanho", fl.contentEquals(sm))

    // memória: blocos lisos divididos, histórico na medida
    val m = doc(2f, 512, 512); m.cur!!.px.setFlat(IntArray(m.w * m.h) { -0xff8800 }); val f0 = m.flatten(); m.tidy(emptyList()); f("blocos lisos viram um só", m.cur!!.px.t.filterNotNull().distinctBy { System.identityHashCode(it) }.size <= 1 + 2 * ((m.w + TS - 1) / TS) && m.flatten().contentEquals(f0)); val ms0 = m.snap("a"); val hm = History(1L shl 30, 1L shl 30); risco(m, pen, onda(60f, 100f, 300f, 40f)); m.tidy(ms0.root); hm.push(ms0, m); f("riscar por cima não mexe no bloco dividido", m.flatten().count { it != f0[0] } in 1 until f0.size / 2 && ms0.cost > 0 && ms0.cost < f0.size * 4); hm.undo(m); f("desfazer volta igual", m.flatten().contentEquals(f0))
    val io2 = ByteArrayOutputStream().also { Files.save(m, it) }.toByteArray(); f("arquivo com blocos divididos abre igual", Files.load(io2.inputStream()).flatten().contentEquals(f0))
    val hp = History(3_000_000L, 1L shl 40); for (i in 0..40) { val s = m.snap("$i"); risco(m, pen, onda(20f, 20f + i * 11, 460f, 9f)); hp.push(s, m) }; f("histórico respeita o limite", hp.labels().size in 2..30, "${hp.labels().size} passos"); val hq = History(1L shl 40, 1L); repeat(3) { val s = m.snap("$it"); risco(m, pen, onda(20f, 300f, 460f, 9f)); hq.push(s, m) }; f("sem espaço ainda dá para desfazer um passo", hq.labels().size == 1)

    // tempo, por qualidade
    println("       qualidade  traço(ms por ponto)  pincel de 300  tela toda, 3 camadas  miniatura  guardar  arquivo")
    val air = Presets.all().first { it.name == "Macio" }.copy().also { it[P.SIZE] = 300f }
    for (k in listOf(1f, 2f, 3f)) { val q = doc(k); val o = onda(200f, 900f, 1500f, 500f, 200); risco(q, pen, o); val tp = ms(3) { risco(q, pen, o) } / 200; val ta = ms(2) { risco(q, air, o) } / 200; for (i in 0..1) { val l = q.newLayer(Kind.PAINT, "c$i"); q.root.add(l); q.active = l.id; risco(q, air, o) }; val tw = (q.w + TS - 1) / TS; val tt = ms(3) { Par.each(tw * tw) { q.renderTile(it % tw, it / tw) } }; val tm = ms(2) { q.small(480, 480) }; var by = 0; val ts = ms(1) { by = ByteArrayOutputStream().also { Files.save(q, it) }.size() }
        println("       %-9s  %-19.2f  %-13.2f  %-20.0f  %-9.0f  %-7.0f  %.1f MB".format("$k", tp, ta, tt, tm, ts, by / 1e6)) }
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
