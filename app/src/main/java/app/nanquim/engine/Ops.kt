package app.nanquim.engine

import kotlin.math.*

/** Operações sobre o documento inteiro ou a camada ativa. O chamador cuida do histórico. */
object Ops {
    private inline fun each(d: Doc, f: (Tiles) -> Tiles) { for (l in d.all()) { l.px = f(l.px); l.mask = l.mask?.let(f) } }
    private fun xf(d: Doc, nw: Int, nh: Int, px: (IntArray) -> IntArray, pt: (Float, Float) -> Pair<Float, Float>, k: Float = 1f) {
        val nm = HashMap<Tiles, Tiles>(); each(d) { t -> nm.getOrPut(t) { val n = Tiles(nw, nh); if (t.t.any { it != null }) n.setFlat(px(t.toFlat())); n } }
        for (l in d.all()) if (l.strokes.isNotEmpty()) l.strokes = l.strokes.map { s -> s.with(pts = s.pts.clone().also { p -> for (i in p.indices step 3) { val q = pt(p[i], p[i + 1]); p[i] = q.first; p[i + 1] = q.second } }, width = s.width * k) }
        d.sel = null; d.w = nw; d.h = nh
    }
    fun crop(d: Doc, x: Int, y: Int, w: Int, h: Int) { val ow = d.w; val oh = d.h; xf(d, w, h, { s -> val o = IntArray(w * h); for (j in maxOf(0, -y) until minOf(h, oh - y)) { val a = maxOf(0, -x); val b = minOf(w, ow - x); if (b > a) System.arraycopy(s, (j + y) * ow + a + x, o, j * w + a, b - a) }; o }, { a, b -> a - x to b - y }) }
    fun resize(d: Doc, w: Int, h: Int, nearest: Boolean = false) { val ow = d.w; val oh = d.h; val kx = w / ow.toFloat(); val ky = h / oh.toFloat(); xf(d, w, h, { Raster.resize(it, ow, oh, w, h, nearest) }, { a, b -> a * kx to b * ky }, sqrt(kx * ky)) }
    /** Muda a qualidade: mais (ou menos) pontos para o mesmo desenho. Traços vetoriais são refeitos; o resto é ampliado uma vez, e o que vier depois já nasce nítido. */
    fun refine(d: Doc, to: Float) {
        val from = d.fine; if (from == to) return; val r = to / from; val dpi = Fine.base(d.dpi); val w = maxOf(1, (d.w * r).roundToInt()); val h = maxOf(1, (d.h * r).roundToInt()); val ow = d.w; val oh = d.h
        for (l in d.all()) if (l.kind == Kind.VECTOR && l.strokes.isNotEmpty()) l.px = Tiles(ow, oh)
        xf(d, w, h, { Raster.resize(it, ow, oh, w, h) }, { a, b -> a * r to b * r })
        for (l in d.all()) { if (l.border > 0) l.border = maxOf(1, (l.border * r).roundToInt()); if (l.tone > 0) l.tone = maxOf(3, (l.tone * r).roundToInt()); if (l.strokes.isNotEmpty()) { l.strokes = l.strokes.map { s -> s.with(brush = s.brush.copy().also { it.fine = s.brush.fine * r }) }; if (l.kind == Kind.VECTOR) Vec.render(l, w, h) } }
        d.dpi = (dpi * to).roundToInt()
    }
    fun flip(d: Doc, horiz: Boolean) { val w = d.w; val h = d.h; xf(d, w, h, { s -> IntArray(w * h) { val x = it % w; val y = it / w; if (horiz) s[y * w + w - 1 - x] else s[(h - 1 - y) * w + x] } }, { a, b -> if (horiz) w - a to b else a to h - b }) }
    fun rot90(d: Doc, cw: Boolean) { val w = d.w; val h = d.h; xf(d, h, w, { s -> IntArray(w * h) { val x = it % h; val y = it / h; if (cw) s[(h - 1 - x) * w + y] else s[x * w + w - 1 - y] } }, { a, b -> if (cw) h - b to a else b to w - a }) }

    fun raster(d: Doc, l: Layer) { val f = d.flattenLayer(l); l.kind = Kind.PAINT; l.children = null; l.strokes = emptyList(); l.mask = null; l.tint = false; l.tone = 0; l.border = 0; l.px = Tiles(d.w, d.h).also { it.setFlat(f) } }
    fun mergeDown(d: Doc): Boolean {
        val l = d.cur ?: return false; val p = d.parentOf(l.id) ?: return false; val i = p.indexOf(l); if (i <= 0) return false; val b = p[i - 1]
        if (b.kind == Kind.ADJUST || b.kind == Kind.GROUP) return false
        val t = Doc(d.w, d.h); t.onion = false; val op = b.opacity; val md = b.mode; val cl = b.clip; b.opacity = 255; b.mode = Mode.NORMAL; b.clip = false; t.root.add(b); t.root.add(l); val v = b.visible; b.visible = true; val f = t.flatten(false)
        b.kind = Kind.PAINT; b.strokes = emptyList(); b.mask = null; b.tint = false; b.tone = 0; b.border = 0; b.px = Tiles(d.w, d.h).also { it.setFlat(f) }; b.opacity = op; b.mode = md; b.clip = cl; b.visible = v
        p.removeAt(i); d.active = b.id; return true
    }
    fun mergeVisible(d: Doc) { val pap = d.paper; d.paper = 0; val f = d.flatten(false); d.paper = pap; val l = d.newLayer(Kind.PAINT, d.uniqueName("Mesclada")); l.px.setFlat(f); d.root.removeAll { it.visible }; d.root.add(l); d.active = l.id }
    fun flattenAll(d: Doc) { val f = d.flatten(); val l = d.newLayer(Kind.PAINT, "Fundo"); l.px.setFlat(f); d.root.clear(); d.root.add(l); d.active = l.id }
    fun stampVisible(d: Doc) { val pap = d.paper; d.paper = 0; val f = d.flatten(false); d.paper = pap; val l = d.newLayer(Kind.PAINT, d.uniqueName("Cópia do visível")); l.px.setFlat(f); d.insertAbove(l) }

    /** Conteúdo selecionado da camada (sem alterar). */
    fun lift(d: Doc, t: Tiles, cut: Boolean): IntArray {
        val f = t.toFlat(); val s = d.sel
        if (s == null) { if (cut) t.t.fill(null); return f }
        val o = IntArray(f.size); for (i in f.indices) { val m = s[i].toInt() and 255; if (m != 0 && f[i] != 0) { o[i] = scale(f[i], m); if (cut) f[i] = scale(f[i], 255 - m) } }
        if (cut) t.setFlat(f); return o
    }
    fun drop(t: Tiles, o: IntArray, w: Int, h: Int) { val f = t.toFlat(); for (i in f.indices) if (o[i] != 0) f[i] = over(f[i], o[i]); t.setFlat(f) }
    fun boundsOf(f: IntArray, w: Int, h: Int): IRect { val r = IRect(); for (y in 0 until h) { var a = -1; var b = -1; for (x in 0 until w) if (f[y * w + x] ushr 24 != 0) { if (a < 0) a = x; b = x }; if (a >= 0) r.add(a, y, b + 1, y + 1) }; return r }
    fun cropPx(f: IntArray, w: Int, r: IRect): IntArray { val o = IntArray(r.w * r.h); for (y in 0 until r.h) System.arraycopy(f, (y + r.y0) * w + r.x0, o, y * r.w, r.w); return o }

    fun clear(d: Doc, t: Tiles) { val s = d.sel; if (s == null) { t.t.fill(null); return }; lift(d, t, true) }
    fun filter(d: Doc, src: Tiles, f: Filter, p: IntArray, fg: Int, bg: Int): Tiles {
        val a = src.toFlat(); val o = f.run(a, d.w, d.h, p, fg, bg); val s = d.sel; if (s != null) for (i in o.indices) o[i] = lerpC(a[i], o[i], s[i].toInt() and 255)
        return Tiles(d.w, d.h).also { it.setFlat(o) }
    }
    fun selFromLayer(d: Doc, l: Layer) { val f = l.px.toFlat(); val o = ByteArray(f.size) { (f[it] ushr 24).toByte() }; d.sel = if (o.all { it.toInt() == 0 }) null else o }
    fun maskFromSel(d: Doc, l: Layer) { val m = Tiles(d.w, d.h); d.sel?.let { s -> m.setFlat(IntArray(s.size) { (255 - (s[it].toInt() and 255)) shl 24 }) }; l.mask = m; l.maskOn = true }

    /** Balão ou quadro de mangá: contorno + preenchimento num só passo. */
    fun balloon(d: Doc, wr: Writer, shapes: List<FloatArray>, thick: Float, line: Int, fill: Int) {
        // une as formas por máximo, depois desenha contorno por dilatação
        var m = ByteArray(d.w * d.h); for (s in shapes) { val k = Raster.poly(listOf(s), d.w, d.h); for (i in m.indices) if ((k[i].toInt() and 255) > (m[i].toInt() and 255)) m[i] = k[i] }
        val t = Doc(d.w, d.h); val l = Layer(1, Kind.PAINT, "", d.w, d.h); l.px.setFlat(IntArray(m.size) { scale(fill, m[it].toInt() and 255) }); l.border = maxOf(1, thick.roundToInt()); l.borderColor = line; t.root.add(l)
        val f = t.flatten(); Raster.fill(wr, ByteArray(m.size) { if (f[it] != 0) -1 else 0 }, d.sel, false) { x, y -> unpremul(f[y * d.w + x]) }
    }
    /** Página de quadrinhos: cada quadro vira uma pasta com máscara e camada de fundo + bordas. */
    fun panels(d: Doc, rows: List<Int>, margin: Int, gutter: Int, thick: Int) {
        val hgt = (d.h - 2 * margin - gutter * (rows.size - 1)) / rows.size; var n = 1; val rects = ArrayList<FloatArray>()
        for ((r, c) in rows.withIndex()) { val wd = (d.w - 2 * margin - gutter * (c - 1)) / c; for (i in 0 until c) { val x = (margin + i * (wd + gutter)).toFloat(); val y = (margin + r * (hgt + gutter)).toFloat(); rects.add(Raster.rect(x, y, x + wd, y + hgt)) } }
        for (q in rects) panel(d, q, n++)
        val b = d.newLayer(Kind.PAINT, "Bordas dos quadros"); val wr = Writer(b.px)
        for (q in rects) border(d, wr, q, thick); d.root.add(b)
    }
    fun panel(d: Doc, q: FloatArray, n: Int) { val g = d.newLayer(Kind.GROUP, "Quadro $n"); val m = Raster.poly(listOf(q), d.w, d.h); g.mask = Tiles(d.w, d.h).also { it.setFlat(IntArray(m.size) { i -> (255 - (m[i].toInt() and 255)) shl 24 }) }; val bg = d.newLayer(Kind.FILL, "Fundo"); bg.fill = -1; g.children!!.add(bg); val l = d.newLayer(Kind.PAINT, "Desenho $n"); g.children!!.add(l); d.root.add(g); d.active = l.id }
    fun border(d: Doc, wr: Writer, q: FloatArray, t: Int) { var cx = 0f; var cy = 0f; val n = q.size / 2; for (i in 0 until n) { cx += q[i * 2] / n; cy += q[i * 2 + 1] / n }
        for (i in 0 until n) { val j = (i + 1) % n; val ax = q[i * 2]; val ay = q[i * 2 + 1]; val bx = q[j * 2]; val by = q[j * 2 + 1]; val l = hypot(bx - ax, by - ay); val ux = (bx - ax) / l * t / 2; val uy = (by - ay) / l * t / 2; val m = Raster.poly(listOf(floatArrayOf(ax - ux - uy, ay - uy + ux, bx + ux - uy, by + uy + ux, bx + ux + uy, by + uy - ux, ax - ux + uy, ay - uy - ux)), d.w, d.h); Raster.fill(wr, m, null, false) { _, _ -> -0x1000000 } } }
}
