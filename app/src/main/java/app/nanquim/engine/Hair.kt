package app.nanquim.engine

import java.io.InputStream
import kotlin.math.*

/** Os penteados de modelos/cabelos.mc (feito por ferramentas/modelos3d/cabelos.py). Cada um é uma touca fina sobre o couro cabeludo mais mechas: curvas com largura, que viram malha aqui. */
class Hair(s: InputStream) {
    /** Cor do cabelo (vermelho, verde e azul). O tom de cada mecha varia em volta dela. */
    enum class Color(val label: String, val rgb: Int) { PRETO("Preto", 0x3A3436), ESCURO("Castanho-escuro", 0x553D31), CASTANHO("Castanho", 0x7D5539), RUIVO("Ruivo", 0xB0562C), LOIRO("Loiro", 0xD3AC6A), GRISALHO("Grisalho", 0x8E8D8F), BRANCO("Branco", 0xDCDAD6), AZUL("Azul", 0x3F69B0), ROSA("Rosa", 0xDA7FA5), VERDE("Verde", 0x4B9273), ROXO("Roxo", 0x7C5AA8), VERMELHO("Vermelho", 0xAE2D36) }
    /** source: nome da peça do OverScore Proxy (CC0) que deu a forma, ou vazio quando o penteado foi criado para o Modraw. */
    class Style internal constructor(val type: String, val name: String, val source: String, internal val thick: IntArray, internal val shade: IntArray, internal val lock: Array<IntArray>, internal val p: FloatArray, internal val n: FloatArray)
    val types: List<String>; val styles: List<Style>; private val cap: IntArray; private val at: FloatArray; private val nv: Int
    init { val f = Packed(s, "MH01"); val nc = f.int(); val nt = f.int(); val ns = f.int(); nv = f.int(); require(nc in 10..20_000 && nt in 1..50 && ns in 1..500 && nv in 100..200_000) { "cabelo inválido" }
        fun row(n: Int): IntArray { var v = 0; return IntArray(n) { v += f.num(); v } }
        fun text(): String { val n = f.b[f.p++].toInt() and 255; return String(f.b, f.p, n, Charsets.UTF_8).also { f.p += n } }
        fun xyz(n: Int, k: Float): FloatArray { val r = FloatArray(n * 3); for (c in 0 until 3) { val q = row(n); for (i in 0 until n) r[i * 3 + c] = q[i] * k }; return r }
        cap = row(nc); require(cap.all { it in 0 until nv }) { "cabelo inválido" }; at = xyz(nc, 1 / 5000f); types = List(nt) { text() }
        styles = List(ns) { val t = f.b[f.p++].toInt(); val name = text(); val src = text(); val nl = f.int(); val np = f.int(); require(t in 0 until nt && nl in 0..5000 && np in 0..200_000) { "cabelo inválido" }; val th = row(nc); val sh = row(nc); val lock = Array(9) { row(nl) }; require(lock[8].all { it > 1 } && lock[8].sum() == np) { "cabelo inválido" }; Style(types[t], name, src, th, sh, lock, xyz(np, 1 / 5000f), xyz(np, 1 / 24f)) } }
    fun of(type: String) = styles.filter { it.type == type }
    fun find(name: String?) = styles.firstOrNull { it.name == name }

    /** Um penteado já no tamanho de um corpo, na postura parada. tone: claro ou escuro de cada ponto; bare: quanto da pele aparece (cabelo raspado). */
    class Worn internal constructor(val style: Style, val pos: FloatArray, val nor: FloatArray, val idx: IntArray, private val tone: FloatArray, private val bare: FloatArray, private val bi: ByteArray, private val bw: ByteArray, val capPoints: Int) {
        val triangles get() = idx.size / 3
        fun paint(c: Color, skin: Int = SKIN) = paint(c.rgb, skin)
        /** Cor por ponto, no formato de Mesh3.col. */
        fun paint(rgb: Int, skin: Int = SKIN): ByteArray { val o = ByteArray(tone.size * 4); for (i in tone.indices) { val k = tone[i]; val b = bare[i]; for (c in 0 until 3) { val h = 16 - c * 8; val x = (rgb shr h and 255).toFloat(); val y = if (k < 1) x * k else x + (255 - x) * (k - 1) * .55f; o[i * 4 + c] = (y + ((skin shr h and 255) - y) * b).roundToInt().coerceIn(0, 255).toByte() } }; return o }
        fun mesh(col: ByteArray) = Mesh3(pos, nor, col, idx)
        /** Leva o cabelo para a pose. A parte de cima segue a cabeça; as pontas, o pescoço e o peito. */
        fun pose(k: Fk, col: ByteArray): Mesh3 { val p = FloatArray(pos.size); val n = FloatArray(pos.size); k.skin(pos, bi, bw, p, nor, n); return Mesh3(p, n, col, idx) }
    }
    private class Out(var nv: Int, var nt: Int) { var pos = FloatArray(nv * 3); var tone = FloatArray(nv); var bare = FloatArray(nv); var w = FloatArray(nv * 5); var idx = IntArray(nt * 3); var v = 0; var t = 0
        fun room(a: Int, b: Int) { if (v + a > nv) { nv = (v + a) * 3 / 2; pos = pos.copyOf(nv * 3); tone = tone.copyOf(nv); bare = bare.copyOf(nv); w = w.copyOf(nv * 5) }; if (t + b * 3 > idx.size) idx = idx.copyOf((t + b * 3) * 3 / 2) }
        fun tri(a: Int, b: Int, c: Int) { idx[t++] = a; idx[t++] = b; idx[t++] = c } }

    /** Encaixa o penteado em qualquer corpo da família. */
    fun fit(kit: BodyKit, rest: Rest, style: Style): Worn { require(kit.nv == nv) { "cabelo de outra família de corpos" }; val v = rest.v; val nor = normals(v, kit.quads); val warp = Warp(v); val sk = Skin(rest, nor, kit)
        val np = style.p.size / 3; val p = FloatArray(np * 3); val n = FloatArray(np * 3); warp.run(style.p, style.n, p, n); val l = style.lock; val nl = l[8].size
        // afasta da pele: a margem é a grossura da mecha mais um respiro
        val w = FloatArray(np * 5); val was = FloatArray(3); var a = 0
        for (i in 0 until nl) { val m = l[8][i]; val gap = room(l, i); sk.out(p, a * 3, min(gap, .0014f)); for (k in a + 1 until a + m) sk.out(p, k * 3, gap); for (pass in 0..1) { for (k in a + 1 until a + m - 1) { for (c in 0 until 3) was[c] = (p[(k - 1) * 3 + c] + p[k * 3 + c] * 6 + p[(k + 1) * 3 + c]) / 8; for (c in 0 until 3) p[k * 3 + c] = was[c]; sk.out(p, k * 3, gap) } }
            for (k in a until a + m) sk.weigh(p, k * 3, style.p[k * 3 + 1], w, k * 5)
            for (pass in 0..2) for (c in 0 until 5) { var last = w[a * 5 + c]; for (k in a + 1 until a + m - 1) { val x = w[k * 5 + c]; w[k * 5 + c] = (last + x * 2 + w[(k + 1) * 5 + c]) / 4; last = x } }; a += m }
        val o = Out(26_000, 50_000); cap(kit, v, nor, style, o); val cp = o.v; val q = Lock(style, p, n, w); var tri = 0; a = 0; for (i in 0 until nl) { tri += q.count(i, a, 1f); a += l[8][i] }
        val fine = min(1f, (BUDGET - o.t / 3) / max(1f, tri.toFloat())); a = 0; for (i in 0 until nl) { q.build(i, a, fine, o); a += l[8][i] }
        // confere ponto por ponto, porque a borda das mechas largas também não pode furar
        for (i in cp until o.v) sk.out(o.pos, i * 3, .0004f)
        val pos = o.pos.copyOf(o.v * 3); val idx = o.idx.copyOf(o.t); val bi = ByteArray(o.v * 4); val bw = ByteArray(o.v * 4); weights(o.w, o.v, bi, bw); return Worn(style, pos, Mesh3.build(pos, null, idx, false).nor, idx, o.tone.copyOf(o.v), o.bare.copyOf(o.v), bi, bw, cp) }

    /** Ajuste da cabeça do corpo médio para a deste corpo: escala, giro e inclinação que melhor casam o couro cabeludo, mais a diferença local perto da pele. */
    private inner class Warp(v: FloatArray) { val m = FloatArray(12); val e = FloatArray(cap.size * 3); val inv: FloatArray
        init { val s = Array(4) { DoubleArray(7) }; for (i in cap.indices) { val x = doubleArrayOf(at[i * 3].toDouble(), at[i * 3 + 1].toDouble(), at[i * 3 + 2].toDouble(), 1.0); for (r in 0 until 4) { for (c in 0 until 4) s[r][c] += x[r] * x[c]; for (c in 0 until 3) s[r][4 + c] += x[r] * v[cap[i] * 3 + c] } }
            for (i in 0 until 4) { val b = (i until 4).maxByOrNull { abs(s[it][i]) }!!; val t = s[i]; s[i] = s[b]; s[b] = t; val d = s[i][i]; for (c in i until 7) s[i][c] /= d; for (r in 0 until 4) if (r != i) { val k = s[r][i]; for (c in i until 7) s[r][c] -= k * s[i][c] } }
            for (c in 0 until 3) for (r in 0 until 4) m[c * 4 + r] = s[r][4 + c].toFloat(); for (i in cap.indices) for (c in 0 until 3) e[i * 3 + c] = v[cap[i] * 3 + c] - (m[c * 4] * at[i * 3] + m[c * 4 + 1] * at[i * 3 + 1] + m[c * 4 + 2] * at[i * 3 + 2] + m[c * 4 + 3])
            val a = floatArrayOf(m[0], m[1], m[2]); val b = floatArrayOf(m[4], m[5], m[6]); val c = floatArrayOf(m[8], m[9], m[10]); inv = V3.cross(b, c) + V3.cross(c, a) + V3.cross(a, b) }
        fun run(p: FloatArray, n: FloatArray, o: FloatArray, on: FloatArray) { for (i in 0 until p.size / 3) { val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]; var sw = .06f; var dx = 0f; var dy = 0f; var dz = 0f
            if (y > .56f) for (k in cap.indices) { val a = x - at[k * 3]; val b = y - at[k * 3 + 1]; val c = z - at[k * 3 + 2]; val d = a * a + b * b + c * c; if (d > .0025f) continue; val g = 1 - d / .0025f; val w = g * g * g; sw += w; dx += e[k * 3] * w; dy += e[k * 3 + 1] * w; dz += e[k * 3 + 2] * w }
            o[i * 3] = m[0] * x + m[1] * y + m[2] * z + m[3] + dx / sw; o[i * 3 + 1] = m[4] * x + m[5] * y + m[6] * z + m[7] + dy / sw; o[i * 3 + 2] = m[8] * x + m[9] * y + m[10] * z + m[11] + dz / sw
            val a = n[i * 3]; val b = n[i * 3 + 1]; val c = n[i * 3 + 2]; val q = V3.norm(floatArrayOf(inv[0] * a + inv[1] * b + inv[2] * c, inv[3] * a + inv[4] * b + inv[5] * c, inv[6] * a + inv[7] * b + inv[8] * c)); for (k in 0 until 3) on[i * 3 + k] = q[k] } } }

    /** Pele perto do cabelo, em caixinhas de 2 cm, para achar depressa o ponto mais próximo. */
    internal class Skin(rest: Rest, val n: FloatArray, kit: BodyKit) { private val v = rest.v; private val w = FloatArray(kit.nv * 5); private val lo = FloatArray(3) { Float.MAX_VALUE }; private val d = IntArray(3); private val head: IntArray; private val next = IntArray(kit.nv); private val hits = IntArray(4); private val hd = FloatArray(4); private val yh = rest.jt(Bones.HEAD)[1]; private val yc = yh - .19f * (rest.top - yh) / .14f
        init { val low = rest.jt(Bones.CHEST)[1] - .22f; val hi = FloatArray(3) { -Float.MAX_VALUE }; val wide = abs(rest.jt(Bones.of(0) + Bones.UA2)[0]); val use = (0 until min(kit.nv, 13380)).filter { v[it * 3 + 1] > low && abs(v[it * 3]) < wide }; for (i in use) for (c in 0 until 3) { lo[c] = min(lo[c], v[i * 3 + c]); hi[c] = max(hi[c], v[i * 3 + c]) }; for (c in 0 until 3) { d[c] = ((hi[c] - lo[c]) / CELL).toInt() + 1 }; head = IntArray(d[0] * d[1] * d[2]) { -1 }
            for (i in use) { val b = cell(i * 3); next[i] = head[b]; head[b] = i; for (z in 0 until 4) { val k = kit.bw[i * 4 + z].toInt() and 255; if (k > 0) w[i * 5 + when (val q = kit.bi[i * 4 + z].toInt()) { 9 -> 0; 8 -> 1; 7 -> 2; 6 -> 3; else -> 4 }] += k / 255f } } }
        private fun cell(k: Int): Int { val x = ((v[k] - lo[0]) / CELL).toInt(); val y = ((v[k + 1] - lo[1]) / CELL).toInt(); val z = ((v[k + 2] - lo[2]) / CELL).toInt(); return (y * d[2] + z) * d[0] + x }
        /** Os 4 pontos da pele mais próximos; devolve quantos achou. */
        private fun near(p: FloatArray, o: Int, far: Int): Int { var c = 0; val x = floor((p[o] - lo[0]) / CELL).toInt(); val y = floor((p[o + 1] - lo[1]) / CELL).toInt(); val z = floor((p[o + 2] - lo[2]) / CELL).toInt(); for (r in 0..far) { for (yy in y - r..y + r) { if (yy < 0 || yy >= d[1]) continue; for (zz in z - r..z + r) { if (zz < 0 || zz >= d[2]) continue; val side = abs(yy - y) == r || abs(zz - z) == r; var xx = x - r; while (xx <= x + r) { if (xx in 0 until d[0]) { var i = head[(yy * d[2] + zz) * d[0] + xx]; while (i >= 0) { val a = p[o] - v[i * 3]; val b = p[o + 1] - v[i * 3 + 1]; val e = p[o + 2] - v[i * 3 + 2]; val q = a * a + b * b + e * e
                if (c < 4 || q < hd[3]) { var k = if (c < 4) c++ else 3; while (k > 0 && hd[k - 1] > q) { hd[k] = hd[k - 1]; hits[k] = hits[k - 1]; k-- }; hd[k] = q; hits[k] = i }; i = next[i] } }; xx += if (side || r == 0) 1 else 2 * r } } }; if (c == 4 && hd[3] < (r * CELL) * (r * CELL)) break }; return c }
        private val g = FloatArray(4)
        /** Distância até a pele (negativa = dentro) e a direção para fora, em g. */
        fun dist(p: FloatArray, o: Int, far: Int = 4): Float { val c = near(p, o, far); if (c == 0) return 9f; var s = 0f; var x = 0f; var y = 0f; var z = 0f; var t = 0f; for (k in 0 until c) { val i = hits[k] * 3; val w = 1 / (hd[k] + 4e-6f); s += w; x += n[i] * w; y += n[i + 1] * w; z += n[i + 2] * w; t += w * ((p[o] - v[i]) * n[i] + (p[o + 1] - v[i + 1]) * n[i + 1] + (p[o + 2] - v[i + 2]) * n[i + 2]) }; val l = max(1e-9f, sqrt(x * x + y * y + z * z)); g[0] = x / l; g[1] = y / l; g[2] = z / l; return t / s }
        fun out(p: FloatArray, o: Int, gap: Float) { for (r in 0 until 3) { val a = dist(p, o); if (a >= gap) return; val k = gap - a + .0003f; for (c in 0 until 3) p[o + c] += g[c] * k } }
        /** Pesos nos ossos cabeça, pescoço (3) e peito: colado na pele segue a pele; solto, muda aos poucos com a altura. */
        fun weigh(p: FloatArray, o: Int, y0: Float, w5: FloatArray, q: Int) { val c = near(p, o, 2); val e = if (c == 0) 9f else sqrt(hd[0]); val t = ((yh - .02f - p[o + 1]) / (yh - .02f - yc)).coerceIn(0f, 1f); val s = t * t * (3 - 2 * t); val f = ((e - .008f) / .022f).coerceIn(0f, 1f); val a = max(0f, 1 - 2 * s); val z = max(0f, 2 * s - 1); w5[q] = a * f; w5[q + 1] = 0f; w5[q + 2] = (1 - a - z) * f; w5[q + 3] = 0f; w5[q + 4] = z * f
            if (f < 1) { var k = 0f; for (i in 0 until c) k += 1 / (hd[i] + 1e-5f); for (i in 0 until c) { val u = (1 - f) / (hd[i] + 1e-5f) / k; for (b in 0 until 5) w5[q + b] += w[hits[i] * 5 + b] * u } } }
        private companion object { const val CELL = .02f } }

    /** Touca: a pele do couro cabeludo levantada alguns milímetros. Fora da linha do cabelo ela passa para baixo da pele, e o encontro das duas desenha a linha. */
    private fun cap(kit: BodyKit, v: FloatArray, nor: FloatArray, s: Style, o: Out) { val n = nv; val a = v.copyOf(); val b = FloatArray(n * 3); val on = IntArray(n) { -1 }; for (i in cap.indices) { val k = cap[i]; on[k] = i; val t = s.thick[i] / 8000f; for (c in 0 until 3) a[k * 3 + c] += nor[k * 3 + c] * t; b[k * 3] = s.thick[i].toFloat(); b[k * 3 + 1] = s.shade[i].toFloat() }
        val m = kit.mesh; val p = FloatArray(m.size * 3); val q = FloatArray(m.size * 3); m.run(a, p); m.run(b, q); val w = FloatArray(n * 3); for (k in cap) for (z in 0 until 4) { val x = kit.bw[k * 4 + z].toInt() and 255; if (x > 0) w[k * 3 + when (kit.bi[k * 4 + z].toInt()) { 9 -> 0; 8 -> 1; else -> 2 }] += x / 255f }; val r = FloatArray(m.size * 3); m.run(w, r); val to = IntArray(m.size) { -1 }
        for (f in 0 until kit.quads.size / 4) { var ok = true; for (k in 0 until 4) if (on[kit.quads[f * 4 + k]] < 0) ok = false; if (!ok) continue; var t = f * 24; while (t < f * 24 + 24) { if (q[m.idx[t] * 3] > 0 || q[m.idx[t + 1] * 3] > 0 || q[m.idx[t + 2] * 3] > 0) { o.room(3, 1); val e = IntArray(3) { c -> val i = m.idx[t + c]; if (to[i] < 0) { to[i] = o.v; for (h in 0 until 3) o.pos[o.v * 3 + h] = p[i * 3 + h]; val z = q[i * 3 + 1]; o.tone[o.v] = 1 + max(z, -60f) / 128; o.bare[o.v] = ((-60 - z) / 67).coerceIn(0f, 1f) * .85f; val x = r[i * 3]; val y = r[i * 3 + 1]; val g = max(1e-6f, x + y + r[i * 3 + 2]); o.w[o.v * 5] = x / g; o.w[o.v * 5 + 1] = y / g; o.w[o.v * 5 + 2] = 1 - (x + y) / g; o.v++ }; to[i] }; o.tri(e[0], e[1], e[2]) }; t += 3 } } }

    /** Transforma cada mecha em malha. */
    private class Lock(s: Style, val p: FloatArray, val n: FloatArray, val w: FloatArray) { val l = s.lock; private val c = FloatArray(400 * 3); private val u = FloatArray(400 * 3); private val path = FloatArray(400 * 3); private val out = FloatArray(400 * 3); private val run = FloatArray(64)
        fun len(a: Int, m: Int): Float { var s = 0f; run[0] = 0f; for (k in a + 1 until a + m) { s += hypot(hypot(p[k * 3] - p[k * 3 - 3], p[k * 3 + 1] - p[k * 3 - 2]), p[k * 3 + 2] - p[k * 3 - 1]); if (k - a < 64) run[k - a] = s }; return s }
        fun sides(i: Int) = when (l[0][i]) { FLAT -> if (l[2][i] < 60 || l[5][i] > 0 && l[2][i] < 150) 4 else if (l[5][i] > 0 || l[2][i] < 130) 6 else 8; BRAID -> 8; TWIST -> 5; else -> 6 }
        /** Quantos anéis: mais onde a mecha enrola. */
        fun rings(i: Int, a: Int, fine: Float): Int { val m = l[8][i]; val s = len(a, m); val per = max(.004f, l[6][i] / 2000f); val base = s / .013f + 3; val r = when (l[0][i]) { FLAT -> if (l[5][i] > 0) max(base, s / per * 8) else if (l[5][i] < 0) max(base, s / per * 6) else base; BRAID -> s / per * 13; TWIST -> s / per * 3; TUBE -> max(base, s / per * 4); else -> m.toFloat() }; return if (l[0][i] == TIE) m else (r * (if (l[0][i] == TWIST) max(.7f, fine) else fine)).roundToInt().coerceIn(if (l[2][i] < 60) 4 else 5, 399) }
        fun count(i: Int, a: Int, fine: Float) = rings(i, a, fine) * sides(i) * 2 * (if (l[0][i] == BRAID) 3 else 1)
        private fun taper(k: Int, t: Float) = when (k) { 0 -> { val a = min(1f, t / .22f); val z = max(0f, (t - .55f) / .45f); (.55f + .45f * a * (2 - a)) * (1 - z * z * .97f) } 1 -> { val a = min(1f, t / .2f); val z = max(0f, (t - .7f) / .3f); (.6f + .4f * a) * (1 - z * z * .75f) } 5 -> (if (t < .15f) .5f + t / .3f else 1f) * (1 - .97f * t * t.pow(.35f))
            4 -> (1 - t * .2f) * sqrt(((1 - t) / .035f).coerceIn(.02f, 1f)) * sqrt((t / .02f + .3f).coerceIn(0f, 1f)); else -> 1f }
        fun build(i: Int, a: Int, fine: Float, o: Out) { val m = l[8][i]; val s = len(a, m); val r = rings(i, a, fine); val kind = l[0][i]; val hw = l[2][i] / 20000f; val hh = l[3][i] / 20000f; val amp = l[5][i] / 20000f; val per = max(.004f, l[6][i] / 2000f); val ph = l[7][i] / 60f; val shade = l[4][i].toFloat(); val seg = FloatArray(r)
            // caminho liso (Catmull-Rom) e o lado de fora
            var k = 0; for (q in 0 until r) { val d = s * q / (r - 1); while (k < m - 2 && run[k + 1] < d) k++; val f = ((d - run[k]) / max(1e-6f, run[k + 1] - run[k])).coerceIn(0f, 1f); seg[q] = a + k + f; val k0 = (a + max(0, k - 1)) * 3; val k1 = (a + k) * 3; val k2 = k1 + 3; val k3 = (a + min(m - 1, k + 2)) * 3; for (z in 0 until 3) { val x1 = p[k1 + z]; val x2 = p[k2 + z]; val x0 = p[k0 + z]; val x3 = p[k3 + z]; path[q * 3 + z] = x1 + .5f * f * (x2 - x0 + f * (2 * x0 - 5 * x1 + 4 * x2 - x3 + f * (3 * (x1 - x2) + x3 - x0))); out[q * 3 + z] = n[k1 + z] * (1 - f) + n[k2 + z] * f } }
            if (kind == BRAID) { for (g in 0 until 3) { for (q in 0 until r) { side(path, out, q, r); val d = s * q / (r - 1); val f = 2 * PI.toFloat() * (d / per + g / 3f); val e = taper(4, q / (r - 1f)) * (1.08f - .3f * q / r); val x = sin(f) * hw * .56f * e; val y = sin(2 * f) * hh * .40f * e; for (z in 0 until 3) { c[q * 3 + z] = path[q * 3 + z] + bx[z] * x + ox[z] * y; u[q * 3 + z] = ox[z] + bx[z] * sin(f) * .55f } }; ring(i, r, 8, hw * .50f, hh * .60f, shade + (g - 1) * 5, seg, o, 4, s, per, ph) }; return }
            if (amp != 0f && kind != TWIST) { for (q in 0 until r) { side(path, out, q, r); val d = s * q / (r - 1); val f = 2 * PI.toFloat() * (d / per + ph); val e = abs(amp) * min(1f, d / .045f) * (if (amp > 0) 1 - .35f * q / r else 1f); val x = cos(f) * e; val y = if (amp > 0) sin(f) * e else 0f; for (z in 0 until 3) { c[q * 3 + z] = path[q * 3 + z] + bx[z] * x + ox[z] * y; u[q * 3 + z] = if (amp > 0) bx[z] * cos(f) + ox[z] * sin(f) else ox[z] + bx[z] * cos(f) * .35f } } } else { System.arraycopy(path, 0, c, 0, r * 3); System.arraycopy(out, 0, u, 0, r * 3) }
            ring(i, r, sides(i), hw, hh, shade, seg, o, l[1][i], s, per, ph) }
        private val ox = FloatArray(3); private val bx = FloatArray(3)
        /** Lado de fora (ox) e largura (bx), os dois retos em relação ao caminho. */
        private fun side(p: FloatArray, n: FloatArray, q: Int, r: Int) { val a = max(0, q - 1) * 3; val b = min(r - 1, q + 1) * 3; val e = q * 3; var x = p[b] - p[a]; var y = p[b + 1] - p[a + 1]; var z = p[b + 2] - p[a + 2]; var l = max(1e-9f, sqrt(x * x + y * y + z * z)); x /= l; y /= l; z /= l; val d = n[e] * x + n[e + 1] * y + n[e + 2] * z; ox[0] = n[e] - x * d; ox[1] = n[e + 1] - y * d; ox[2] = n[e + 2] - z * d; l = sqrt(ox[0] * ox[0] + ox[1] * ox[1] + ox[2] * ox[2]); if (l < 1e-4f) { ox[0] = 1 - x * x; ox[1] = -x * y; ox[2] = -x * z; l = max(1e-6f, sqrt(ox[0] * ox[0] + ox[1] * ox[1] + ox[2] * ox[2])) }; for (c in 0 until 3) ox[c] /= l; bx[0] = y * ox[2] - z * ox[1]; bx[1] = z * ox[0] - x * ox[2]; bx[2] = x * ox[1] - y * ox[0] }
        private fun ring(i: Int, r: Int, sd: Int, hw: Float, hh: Float, shade: Float, seg: FloatArray, o: Out, tap: Int, s: Float, per: Float, ph: Float) { o.room(r * sd, r * sd * 2 + sd * 2); val kind = l[0][i]; val loop = kind == TIE; val px = if (sd == 8) X8 else if (kind != FLAT) null else if (sd == 6) X6 else X4; val py = if (sd == 8) Y8 else if (sd == 6) Y6 else Y4; val pt = if (sd == 8) T8 else if (sd == 6) T6 else T4; val v0 = o.v
            for (q in 0 until r) { side(c, u, q, r); val t = q / (r - 1f); val d = s * t; val k = taper(tap, t); var w1 = hw * k; var h1 = hh * (.35f + .65f * k) * (if (t > .97f || t < .001f) .3f else 1f); var add = 0f; var sx = 0f
                if (kind == TUBE) { val g = 1 + .10f * sin(6.2832f * (d / per + ph)) + .07f * sin(6.2832f * (d / per * 1.7f + ph * 3)); w1 *= g; h1 = hh * k * g; add = (g - 1) * 70 } else if (kind == TWIST) { val e = q % 3; val g = if (e == 0) .74f else 1.08f; w1 *= g; h1 = hh * k * g; sx = if (e == 0) 0f else (if (q / 3 % 2 == 0) .2f else -.2f) * hw; add = if (e == 0) -30f else 7f } else if (kind == TIE) h1 = hh
                val dark = if (kind == FLAT) -24 * max(0f, 1 - t / .14f) + 8 * max(0f, (t - .6f) / .4f) else if (kind == TIE) 0f else -14 * max(0f, 1 - t / .06f); val a = seg[q].toInt(); val f = seg[q] - a; val z = (if (f > 0) a + 1 else a) * 5
                for (j in 0 until sd) { val x: Float; val y: Float; if (px != null) { x = px[j] * w1; y = py[j] * h1 } else { val g = 6.2832f * j / sd; x = cos(g) * w1 + sx; y = sin(g) * h1 }; for (e in 0 until 3) o.pos[o.v * 3 + e] = c[q * 3 + e] + bx[e] * x + ox[e] * y; o.tone[o.v] = (1 + (shade + dark + add + (if (px != null) pt[j] else if (kind == TIE) 0f else 8 * sin(6.2832f * j / sd))) / 128).coerceIn(.25f, 1.6f); for (e in 0 until 5) o.w[o.v * 5 + e] = w[a * 5 + e] * (1 - f) + w[z + e] * f; o.v++ } }
            for (q in 0 until r - 1) for (j in 0 until sd) { val a = v0 + q * sd + j; val b = v0 + q * sd + (j + 1) % sd; o.tri(a, b + sd, b); o.tri(a, a + sd, b + sd) }
            val e = v0 + (r - 1) * sd; for (j in 1 until sd - 1) { if (loop) break; o.tri(v0, v0 + j, v0 + j + 1); o.tri(e, e + j + 1, e + j) } } }

    companion object { /** Cor da pele que aparece no cabelo raspado: a mesma do corpo sem cor. */ const val SKIN = 0xA6A19B; const val BUDGET = 58_000
        internal const val FLAT = 0; internal const val TUBE = 1; internal const val BRAID = 2; internal const val TWIST = 3; internal const val TIE = 4
        // corte da mecha: meia-lua com sulcos em cima, para a luz desenhar os fios
        private val X8 = floatArrayOf(1f, .62f, .30f, -.12f, -.55f, -1f, -.45f, .45f); private val Y8 = floatArrayOf(0f, .82f, .58f, 1f, .66f, 0f, -.6f, -.6f); private val T8 = floatArrayOf(-20f, 7f, -11f, 9f, -6f, -20f, -26f, -26f)
        private val X6 = floatArrayOf(1f, .5f, -.1f, -.6f, -1f, 0f); private val Y6 = floatArrayOf(0f, .9f, .7f, .9f, 0f, -.7f); private val T6 = floatArrayOf(-16f, 8f, -8f, 6f, -16f, -24f)
        private val X4 = floatArrayOf(1f, 0f, -1f, 0f); private val Y4 = floatArrayOf(0f, 1f, 0f, -.7f); private val T4 = floatArrayOf(-8f, 6f, -8f, -20f)
        private fun room(l: Array<IntArray>, i: Int) = when (l[0][i]) { FLAT -> l[3][i] / 20000f * .7f + max(0, l[5][i]) / 20000f * .8f; BRAID -> l[3][i] / 20000f * .95f; TIE -> l[3][i] / 20000f; else -> l[3][i] / 20000f } + .0012f
        fun normals(v: FloatArray, q: IntArray): FloatArray { val n = FloatArray(v.size); var f = 0; while (f < q.size) { val a = q[f] * 3; val b = q[f + 1] * 3; val c = q[f + 2] * 3; val d = q[f + 3] * 3; val ux = v[c] - v[a]; val uy = v[c + 1] - v[a + 1]; val uz = v[c + 2] - v[a + 2]; val wx = v[d] - v[b]; val wy = v[d + 1] - v[b + 1]; val wz = v[d + 2] - v[b + 2]; val x = uy * wz - uz * wy; val y = uz * wx - ux * wz; val z = ux * wy - uy * wx; for (k in 0 until 4) { val i = q[f + k] * 3; n[i] += x; n[i + 1] += y; n[i + 2] += z }; f += 4 }; var i = 0; while (i < n.size) { val l = sqrt(n[i] * n[i] + n[i + 1] * n[i + 1] + n[i + 2] * n[i + 2]); if (l > 1e-20f) { n[i] /= l; n[i + 1] /= l; n[i + 2] /= l }; i += 3 }; return n }
        private val CHAIN = intArrayOf(9, 8, 7, 6, 5)
        private fun weights(w: FloatArray, n: Int, bi: ByteArray, bw: ByteArray) { val o = IntArray(5); for (i in 0 until n) { var s = 0f; for (c in 0 until 5) o[c] = c; for (a in 1 until 5) { var b = a; while (b > 0 && w[i * 5 + o[b]] > w[i * 5 + o[b - 1]]) { val t = o[b]; o[b] = o[b - 1]; o[b - 1] = t; b-- } }; for (c in 0 until 4) s += w[i * 5 + o[c]]; var left = 255; for (c in 1 until 4) { val x = (w[i * 5 + o[c]] / s * 255).toInt(); bi[i * 4 + c] = CHAIN[o[c]].toByte(); bw[i * 4 + c] = x.toByte(); left -= x }; bi[i * 4] = CHAIN[o[0]].toByte(); bw[i * 4] = left.toByte() } }
    }
}

/** O cabelo já com cor, pronto para entrar na malha do corpo. Uma malha só, para a sombra do cabelo cair na pele. Os pontos do corpo vêm primeiro, na mesma ordem. */
class Wig(val worn: Hair.Worn, rgb: Int) {
    private val col = worn.paint(rgb); private var idx = IntArray(0); private var of: IntArray? = null; private var tint = ByteArray(0); private var uv: FloatArray? = null; private var uvOf: FloatArray? = null
    fun on(b: Mesh3, k: Fk): Mesh3 { val h = worn.pose(k, col); val n = b.pos.size; val v = n / 3
        // enquanto só a pose muda, a lista de triângulos e as cores são as mesmas: a placa de vídeo não precisa recebê-las de novo
        if (of !== b.idx || tint.size != v * 4 + col.size) { of = b.idx; idx = b.idx.copyOf(b.idx.size + h.idx.size); for (i in h.idx.indices) idx[b.idx.size + i] = h.idx[i] + v
            tint = ByteArray(v * 4 + col.size); for (i in 0 until v) { val o = i * 4; tint[o] = 166.toByte(); tint[o + 1] = 162.toByte(); tint[o + 2] = 155.toByte(); tint[o + 3] = -1 }; col.copyInto(tint, v * 4) }
        val u = b.uv; if (u == null) { uv = null; uvOf = null } else if (uvOf !== u) { uvOf = u; uv = u.copyOf(u.size + h.pos.size / 3 * 2) }     // o cabelo aponta para o canto vazio da folha: não recebe riscos
        val p = b.pos.copyOf(n + h.pos.size); h.pos.copyInto(p, n); val d = b.nor.copyOf(p.size); h.nor.copyInto(d, n); return Mesh3(p, d, tint, idx, uv) }
}
