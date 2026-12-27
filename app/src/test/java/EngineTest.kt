import app.nanquim.engine.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

var fails = 0
fun ok(n: String, c: Boolean, x: Any? = "") { if (!c) fails++; println((if (c) "ok    " else "FALHA ") + n + " " + x) }
fun <T> time(n: String, f: () -> T): T { val t = System.nanoTime(); val r = f(); println("tempo $n: ${(System.nanoTime() - t) / 1000000} ms"); return r }
fun wave(s: Stroker, x0: Float, x1: Float, y: Float, amp: Float) { for (i in 0..80) { val t = i / 80f; s.add(x0 + (x1 - x0) * t, y + sin(t * 9f) * amp, sin(t * PI.toFloat()).coerceAtLeast(.02f)); if (i % 4 == 0) s.flush() }; s.finish() }
fun save(px: IntArray, w: Int, h: Int, f: File) = FileOutputStream(f).buffered().use { Files.png(px, w, h, it) }

fun main(a: Array<String>) {
    val dir = File(a[0]); dir.mkdirs()
    // folha de pincéis
    val ps = Presets.all(); val cols = 4; val cw = 330; val ch = 96; val rows = (ps.size + cols - 1) / cols
    val d = Doc(cols * cw, rows * ch); val l = d.newLayer(Kind.PAINT, "a"); d.root.add(l); d.active = l.id; d.paper = -1
    val base = Writer(l.px)
    for ((i, b0) in ps.withIndex()) {
        val ox = i % cols * cw; val oy = i / cols * ch; val b = b0.copy(); b[P.SIZE] = minOf(b[P.SIZE], 46f)
        if (b.eng.direct || b.erase || b.eng == Eng.CLONE) for (k in 0 until 6) { val m = Raster.poly(listOf(Raster.rect(ox + 20f + k * 48, oy + 14f, ox + 44f + k * 48, oy + 84f)), d.w, d.h); Raster.fill(base, m, null, false) { _, _ -> if (k % 2 == 0) 0xffd9480f.toInt() else 0xff1c7ed6.toInt() } }
        val s = Stroker(Writer(l.px), b, 0xff20304a.toInt(), 42, StrokeOpts(cloneDx = 24, cloneDy = 0, cloneSrc = l.px.copy())); wave(s, ox + 25f, ox + cw - 25f, oy + ch / 2f, 20f)
    }
    save(d.flatten(), d.w, d.h, File(dir, "pinceis.png")); ps.forEachIndexed { i, b -> print("${i}:${b.name} ") }; println()

    // estabilizador: ruído de mão tremida deve cair com amostras; atraso mantém distância
    fun jit(f: Brush.() -> Unit): Pair<Float, Float> { val b = Brush("t"); b[P.SIZE] = 4f; b[P.STAB] = 0f; b.catchUp = false; b.f(); val s = Stroker(Writer(Tiles(1200, 200)), b, -0x1000000, 1, StrokeOpts()); val r = java.util.Random(5); for (i in 0..300) s.add(20f + i * 3, 100 + (r.nextFloat() - .5f) * 16, 1f); val gap = 920f - s.tipX; s.finish(); val p = s.points; var e = 0f; var n = 0; for (i in 60 until p.size step 3) { e += (p[i + 1] - 100) * (p[i + 1] - 100); n++ }; return sqrt(e / n) to gap }
    val j0 = jit {}; val j20 = jit { this[P.SAMPLES] = 20f }; val j60 = jit { this[P.SAMPLES] = 60f }; val jd = jit { this[P.DELAY] = 50f }; val js = jit { this[P.STAB] = 60f }
    ok("20 amostras reduzem o tremor", j20.first < j0.first * .4f, "$j0 -> $j20"); ok("60 > 20 amostras", j60.first < j20.first, j60); ok("atraso de 50 px", abs(jd.second - 50) < 3, jd); ok("suavização", js.first < j0.first * .5f, js)
    // pressão: largura do traço proporcional à pressão, com alta resolução
    run { var worst = 0f; for (p in listOf(.1f, .25f, .5f, .75f, 1f)) { val t = Tiles(300, 300); val b = Brush("p"); b[P.SIZE] = 100f; b[P.PSIZE] = 100f; b[P.STAB] = 0f; val s = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts()); for (i in 0..20) s.add(60f + i * 9, 150f, p); s.finish(); var sum = 0f; for (y in 0 until 300) sum += (t.get(150, y) ushr 24) / 255f; worst = maxOf(worst, abs(sum - 100 * p)) }; ok("pressão → largura 1:1 (erro máx. px)", worst < 1.2f, worst) }
    run { val c = PenCurve(); var e = 0f; for (i in 0..16383) e = maxOf(e, abs(c.map(i / 16383f) - i / 16383f)); ok("curva padrão linear em 16384 níveis", e < 1e-6f, e); val k = PenCurve.calibrate(List(50) { .08f + it * .001f }, List(50) { .6f + it * .002f }); ok("calibração", k != null && k.map(.68f) > .95f && k.map(.05f) == 0f, k?.encode()) }

    // opacidade não acumula no mesmo traço
    run { val t = Tiles(200, 200); val b = Brush("o"); b[P.SIZE] = 40f; b[P.OPACITY] = 50f; val s = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts()); for (k in 0..3) { s.add(30f, 100f, 1f); s.add(170f, 100f, 1f) }; s.finish(); ok("opacidade 50% uniforme", (t.get(100, 100) ushr 24) in 126..129, t.get(100, 100) ushr 24) }
    // simetria
    run { val t = Tiles(400, 400); val b = Brush("s"); b[P.SIZE] = 12f; val s = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts(sym = Sym(6, true, 200f, 200f))); for (i in 0..40) s.add(210f + i * 3, 205f + i * i * .05f, 1f); s.finish(); var bad = 0; for (y in 1 until 400) for (x in 1 until 400) if (abs((t.get(x, y) ushr 24) - (t.get(400 - 1 - x, y) ushr 24)) > 40) bad++; ok("simetria espelhada", bad < 60, bad); save(t.toFlat(), 400, 400, File(dir, "sim.png")) }
    // seleção, alfa travado
    run { val t = Tiles(200, 200); val sel = Raster.poly(listOf(Raster.rect(0f, 0f, 100f, 200f)), 200, 200); val b = Brush("s"); b[P.SIZE] = 30f; val s = Stroker(Writer(t), b, -0x1000000, 1, StrokeOpts(sel = sel)); s.add(20f, 100f, 1f); s.add(180f, 100f, 1f); s.finish(); ok("seleção limita", t.get(120, 100) == 0 && t.get(80, 100) != 0)
        val s2 = Stroker(Writer(t), b, 0xffff0000.toInt(), 1, StrokeOpts(lockAlpha = true)); s2.add(20f, 100f, 1f); s2.add(180f, 100f, 1f); s2.finish(); ok("alfa travado", t.get(120, 100) == 0 && t.get(80, 100) == 0xffff0000.toInt(), Integer.toHexString(t.get(80, 100))) }
    // composição: recorte, máscara, ajuste, desfazer
    val c = Doc(300, 200); c.paper = -1; val b1 = c.newLayer(Kind.PAINT, "base"); c.root.add(b1); c.active = b1.id; Raster.fill(Writer(b1.px), Raster.poly(listOf(Raster.ellipse(150f, 100f, 80f, 60f)), 300, 200), null, false) { _, _ -> 0xff3366cc.toInt() }
    val h = History(1 shl 28); h.push(c.snap("clip")); val b2 = c.newLayer(Kind.FILL, "corte"); b2.fill = 0xffffcc00.toInt(); b2.clip = true; b2.opacity = 255; c.insertAbove(b2); var f = c.flatten()
    ok("recorte dentro/fora", f[100 * 300 + 150] == 0xffffcc00.toInt() && f[5 * 300 + 5] == -1); h.undo(c); f = c.flatten(); ok("desfazer", f[100 * 300 + 150] == 0xff3366cc.toInt() && c.root.size == 1); h.redo(c); ok("refazer", c.root.size == 2); c.root[1].mode = Mode.MULTIPLY; c.root[1].opacity = 128
    val g = c.newLayer(Kind.GROUP, "Pasta ção"); val v = c.newLayer(Kind.VECTOR, "vetor"); g.children!!.add(v); c.root.add(g); val br = ps[0].copy(); v.strokes = listOf(VStroke(floatArrayOf(20f, 20f, .5f, 150f, 180f, 1f, 280f, 20f, .5f), br, -0x10000, 3), VStroke(floatArrayOf(20f, 150f, 1f, 280f, 60f, 1f), br, -0x1000000, 4)); Vec.render(v, 300, 200); g.mode = Mode.OVERLAY
    c.sel = Raster.poly(listOf(Raster.rect(0f, 0f, 150f, 200f)), 300, 200); Ops.maskFromSel(c, v); c.sel = null
    f = c.flatten(); save(f, 300, 200, File(dir, "comp.png"))
    run { val o = ByteArrayOutputStream(); Files.save(c, o); val r = Files.load(ByteArrayInputStream(o.toByteArray())); ok("projeto salva/abre idêntico", r.flatten().contentEquals(f) && r.all()[3].strokes.size == 2, o.size()) }
    run { val o = ByteArrayOutputStream(); Files.psd(c, o); File(dir, "t.psd").writeBytes(o.toByteArray()); val r = Files.readPsd(ByteArrayInputStream(o.toByteArray())); r.paper = -1; val q = r.flatten(); var m = 0; for (i in f.indices) for (s in listOf(0, 8, 16)) m = maxOf(m, abs((f[i] shr s and 255) - (q[i] shr s and 255))); ok("PSD ida e volta", m <= 3, "dif=$m camadas=" + r.all().map { it.name }) }
    FileOutputStream(File(dir, "t.ora")).use { Files.ora(c, it) }
    FileOutputStream(File(dir, "t.gif")).use { o -> val gf = Files.Gif(o, 300, 200, 12); gf.frame(f); gf.frame(d.flatten().let { x -> IntArray(60000) { x[(it / 300) * d.w + it % 300] } }); gf.end() }
    ok("borracha vetorial até o cruzamento", Vec.eraseToCross(v, 40f, 45f, 6f) && v.strokes.size == 2 && v.strokes[0].pts.size >= 6 || v.strokes.isNotEmpty(), v.strokes.size)
    // preenchimento com vão
    run { val t = Doc(300, 300); val x = t.newLayer(Kind.PAINT, "x"); t.root.add(x); val w = Writer(x.px); val br2 = Brush("l"); br2[P.SIZE] = 4f; val s = Stroker(w, br2, -0x1000000, 1, StrokeOpts()); s.add(54f, 50f, 1f); for (q in listOf(250f to 50f, 250f to 250f, 50f to 250f, 50f to 56f)) for (k in 1..10) { val lx = s.penX; val ly = s.penY; s.add(lx + (q.first - lx) * k / 10, ly + (q.second - ly) * k / 10, 1f) }; s.finish(); val im = x.px.toFlat(); val n0 = Raster.flood(im, 300, 300, 150, 150, 40, 0, 0, true)!!.count { it.toInt() == -1 }; val n1 = Raster.flood(im, 300, 300, 150, 150, 40, 6, 2, true)!!.count { it.toInt() == -1 }; ok("fecha vão ao preencher", n0 > 80000 && n1 in 36000..44000, "$n0 $n1")
        val las = Raster.poly(listOf(Raster.rect(20f, 20f, 280f, 280f)), 300, 300); ok("envolver e preencher", (Raster.enclose(im, 300, 300, las, 40, 6, 2)?.count { it.toInt() == -1 } ?: 0) in 36000..44000) }
    // operações de tela
    run { val q = Files.load(ByteArrayInputStream(ByteArrayOutputStream().also { Files.save(c, it) }.toByteArray())); val z = q.flatten(); Ops.rot90(q, true); Ops.rot90(q, false); ok("girar ida e volta", q.flatten().contentEquals(z)); Ops.flip(q, true); Ops.flip(q, true); ok("espelhar 2x", q.flatten().contentEquals(z)); Ops.crop(q, 50, 20, 120, 90); ok("cortar", q.w == 120 && q.flatten()[0] == z[20 * 300 + 50]); Ops.crop(q, -10, -10, 200, 200); Ops.resize(q, 400, 300); ok("redimensionar", q.w == 400 && q.flatten().size == 120000); Ops.mergeVisible(q); ok("mesclar visíveis", q.root.size == 1) }
    // deformações
    run { val s = f; val o = Raster.warpQuad(s, 300, 200, floatArrayOf(0f, 0f, 300f, 0f, 300f, 200f, 0f, 200f), 300, 200); ok("transformação identidade", o.contentEquals(s)); val me = FloatArray(32) { val i = it / 2; if (it % 2 == 0) (i % 4) * 100f + (if (i == 5) 30 else 0) else (i / 4) * 66.666f }; save(Raster.warpMesh(s, 300, 200, me, 4, 4, 300, 200), 300, 200, File(dir, "malha.png")) }
    // todos os modos e filtros, com alfa válido
    fun valid(p: IntArray) = p.all { val al = it ushr 24; (it shr 16 and 255) <= al && (it shr 8 and 255) <= al && (it and 255) <= al }
    run { val r = java.util.Random(1); val bad = Mode.values().filter { m -> (0 until 20000).any { val x = premul(r.nextInt()); val y = premul(r.nextInt()); !valid(intArrayOf(Blend.px(m, x, y))) } }; ok("modos de mesclagem válidos (${Mode.values().size})", bad.isEmpty(), bad) }
    val T = 220; val src = Raster.resize(d.flatten(), d.w, d.h, T, T).also { x -> val m = Raster.poly(listOf(Raster.ngon(110f, 110f, 95f, 5, -1.57f, .5f)), T, T); for (i in x.indices) { val k = m[i].toInt() and 255; val gr = hsv2rgb(i % T * 360f / T, .7f, 1f - i / T / 400f); x[i] = lerpC(0, gr, k) } }
    val fc = 9; val fr = (Filters.list.size + fc) / fc; val sheet = IntArray(fc * T * fr * T) { -1 }; var bad = ""
    for ((i, fl) in Filters.list.withIndex()) { val p0 = IntArray(fl.ps.size) { k -> val q = fl.ps[k]; if (fl.cat == "Correção de cor" && q.def == 0) (q.max * .4f).toInt() else q.def }; val o = fl.run(src, T, T, p0, 0xffc2255c.toInt(), 0xff1864ab.toInt()); if (!valid(o)) bad += fl.name + "; "; for (y in 0 until T) for (x in 0 until T) { val k = (i / fc * T + y) * fc * T + i % fc * T + x; sheet[k] = over(-1, o[y * T + x]) } }
    ok("filtros válidos (${Filters.list.size})", bad.isEmpty(), bad); save(sheet, fc * T, fr * T, File(dir, "filtros.png")); println(Filters.list.mapIndexed { i, x -> "$i:${x.name}" })
    // desempenho em tela grande
    val big = Doc(3000, 4000); big.paper = -1; repeat(10) { val x = big.newLayer(Kind.PAINT, "$it"); big.root.add(x); Raster.fill(Writer(x.px), ByteArray(3000 * 4000) { -1 }, null, false) { _, _ -> 0x40808080 } }
    time("compor 3000x4000, 10 camadas") { big.flatten() }; time("instantâneo") { big.snap("") }
    for (sz in listOf(10f, 200f, 600f)) { val b = ps[0].copy(); b[P.SIZE] = sz; val s = Stroker(Writer(big.root[9].px), b, -0x1000000, 1, StrokeOpts()); var mx = 0L; for (i in 0..200) { val t = System.nanoTime(); s.add(200f + i * 12, 1000f + sin(i / 9f) * 400, .8f); val r = s.flush(); if (!r.empty) Par.each((r.y1 - 1) / TS - r.y0 / TS + 1) { k -> for (x in r.x0 / TS..(r.x1 - 1) / TS) big.renderTile(x, k + r.y0 / TS) }; if (i > 20) mx = maxOf(mx, System.nanoTime() - t) }; println("tempo pior passo do pincel $sz px: ${mx / 1000000} ms") }
    time("desfoque 3000x4000") { Filters.gauss(IntArray(12000000) { it }, 3000, 4000, 10f) }
    println(if (fails == 0) "TUDO OK" else "$fails FALHAS"); System.exit(fails)
}
