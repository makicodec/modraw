package app.nanquim.engine

import java.io.*
import java.util.zip.*
import kotlin.math.*

/** A folha de desenho do corpo (corpo-uv.mc): onde cada ponto da malha alisada cai na textura, quem é vizinho de quem e qual é o espelho do outro lado. */
class SkinMap(s: InputStream, kit: BodyKit) {
    val nq = kit.quads.size / 4; val size = kit.mesh.size; private val solid = kit.mesh.idx
    /** Pontos para a placa de vídeo: os size primeiros são os da malha alisada; depois vêm as cópias, onde a costura da folha divide um ponto. */
    val uv: FloatArray; val idx: IntArray; private val from: IntArray
    /** Vizinho de cada aresta (a do canto k ao k+1): quadrado × 4 + aresta dele, ou -1. */
    val near = IntArray(nq * 4) { -1 }; private val twin: IntArray; private val swap: IntArray
    init { val f = Packed(s, "MU01"); require(f.int() == nq) { "folha de outro corpo" }; val nt = f.int(); require(nt in 100..200_000) { "folha inválida" }; val p = f.cols(nt, 2, 65536); val c = f.cols(nq, 4, nt); twin = f.cols(nq, 1, nq); swap = f.cols(nq, 1, 4)
        // posição na folha em quartos de unidade, para o meio da aresta e o centro darem conta exata
        var ku = IntArray(size + size / 4) { -1 }; var kv = IntArray(ku.size); var nx = IntArray(ku.size) { -1 }; var from = IntArray(size / 4); var n = size
        fun slot(v: Int, a: Int, b: Int): Int { if (ku[v] < 0) { ku[v] = a; kv[v] = b; return v }; var i = v; while (ku[i] != a || kv[i] != b) { if (nx[i] < 0) { if (n == ku.size) { ku = ku.copyOf(n * 2); kv = kv.copyOf(n * 2); nx = nx.copyOf(n * 2).also { it.fill(-1, n) }; from = from.copyOf(n * 2 - size) }; ku[n] = a; kv[n] = b; from[n - size] = v; nx[i] = n; return n++ }; i = nx[i] }; return i }
        idx = IntArray(solid.size); for (q in 0 until nq) for (k in 0 until 4) { val o = q * 24 + k * 6; fun u(j: Int, e: Int): Int { return p[c[q * 4 + (j and 3)] * 2 + e] }; fun mid(j: Int, e: Int): Int { return (u(j, e) + u(j + 1, e)) * 2 }
            val a = slot(solid[o], u(k, 0) * 4, u(k, 1) * 4); val b = slot(solid[o + 1], mid(k, 0), mid(k, 1)); val m = slot(solid[o + 2], (0..3).sumOf { u(it, 0) }, (0..3).sumOf { u(it, 1) }); val d = slot(solid[o + 5], mid(k + 3, 0), mid(k + 3, 1)); idx[o] = a; idx[o + 1] = b; idx[o + 2] = m; idx[o + 3] = a; idx[o + 4] = m; idx[o + 5] = d }
        uv = FloatArray(n * 2) { (if (it and 1 == 0) ku[it / 2] else kv[it / 2]) / 262140f }; this.from = from.copyOf(n - size)
        // vizinhos: o meio da aresta só existe em dois quadrados
        val first = IntArray(size) { -1 }; for (i in 0 until nq * 4) { val m = solid[i * 6 + 1]; val j = first[m]; if (j < 0) first[m] = i else { near[i] = j; near[j] = i } } }
    /** A mesma malha, com a folha: serve para mostrar e para riscar. m é a malha alisada (BodyKit.mesh), com as direções já calculadas. */
    fun wrap(m: Mesh3): Mesh3 { require(m.pos.size == size * 3) { "malha de outro corpo" }; val n = size + from.size; val p = m.pos.copyOf(n * 3); val d = m.nor.copyOf(n * 3); val c = m.col?.copyOf(n * 4); for (i in from.indices) { val a = from[i]; val b = size + i; for (k in 0 until 3) { p[b * 3 + k] = p[a * 3 + k]; d[b * 3 + k] = d[a * 3 + k] }; if (c != null) for (k in 0 until 4) c[b * 4 + k] = c[a * 4 + k] }; return Mesh3(p, d, c, idx, uv) }
    /** O triângulo do outro lado do corpo. Os pesos do segundo e do terceiro canto trocam de lugar. */
    fun mirror(t: Int): Int { val q = t / 8; val k = t % 8 / 2; return twin[q] * 8 + ((swap[q] - k + 4) % 4) * 2 + (1 - t % 2) }
}

/** Onde o toque encostou: triângulo, pesos do segundo e do terceiro canto, ponto, direção para fora e distância. */
class Hit3(val tri: Int, val b1: Float, val b2: Float, val p: FloatArray, val n: FloatArray, val u: Float, val v: Float, val t: Float)

/** O corpo na pose atual, pronto para achar o ponto tocado. A árvore de caixas é montada uma vez; ao mudar a pose, só as medidas são refeitas. */
class Surface3(val map: SkinMap) {
    var pos = FloatArray(0); private set; var nor = FloatArray(0); private set; private val nq = map.nq; private val order = IntArray(nq) { it }; private var lo = IntArray(0); private var hi = IntArray(0); private var right = IntArray(0); private var box = FloatArray(0)
    private val qb = FloatArray(nq * 6); /** Raio de cada quadrado em volta do centro dele. */ val wide = FloatArray(nq)
    fun center(q: Int) = map.idx[q * 24 + 2]
    fun pose(m: Mesh3) { require(m.pos.size >= map.size * 3 && m.idx.size >= map.idx.size) { "malha de outro corpo" }; pos = m.pos; nor = m.nor; val x = map.idx; val p = pos
        for (q in 0 until nq) { val c = x[q * 24 + 2] * 3; val b = q * 6; val cx = p[c]; val cy = p[c + 1]; val cz = p[c + 2]; var x0 = cx; var y0 = cy; var z0 = cz; var x1 = cx; var y1 = cy; var z1 = cz; var r = 0f
            for (k in 0 until 8) { val i = x[q * 24 + (k shr 1) * 6 + (k and 1)] * 3; val a = p[i]; val d = p[i + 1]; val e = p[i + 2]; if (a < x0) x0 = a; if (a > x1) x1 = a; if (d < y0) y0 = d; if (d > y1) y1 = d; if (e < z0) z0 = e; if (e > z1) z1 = e; val g = (a - cx) * (a - cx) + (d - cy) * (d - cy) + (e - cz) * (e - cz); if (g > r) r = g }
            qb[b] = x0; qb[b + 1] = y0; qb[b + 2] = z0; qb[b + 3] = x1; qb[b + 4] = y1; qb[b + 5] = z1; wide[q] = sqrt(r) }
        if (lo.isEmpty()) build()
        for (i in lo.indices.reversed()) { val b = i * 6; if (right[i] == 0) { for (c in 0 until 3) { box[b + c] = Float.MAX_VALUE; box[b + 3 + c] = -Float.MAX_VALUE }; for (k in lo[i] until hi[i]) grow(b, qb, order[k] * 6) } else { System.arraycopy(box, b + 6, box, b, 6); grow(b, box, right[i] * 6) } } }
    private fun grow(b: Int, s: FloatArray, o: Int) { for (c in 0 until 3) { if (s[o + c] < box[b + c]) box[b + c] = s[o + c]; if (s[o + 3 + c] > box[b + 3 + c]) box[b + 3 + c] = s[o + 3 + c] } }
    private fun build() { val cap = nq * 2; val l = IntArray(cap); val h = IntArray(cap); val r = IntArray(cap); var n = 0; val key = LongArray(nq)
        fun go(a: Int, b: Int) { val i = n++; l[i] = a; h[i] = b; if (b - a <= 3) return; var ax = 0; var big = -1f; for (c in 0 until 3) { var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; for (k in a until b) { val v = qb[order[k] * 6 + c] + qb[order[k] * 6 + 3 + c]; x0 = min(x0, v); x1 = max(x1, v) }; if (x1 - x0 > big) { big = x1 - x0; ax = c } }
            for (k in a until b) { val q = order[k]; key[k] = (((qb[q * 6 + ax] + qb[q * 6 + 3 + ax]) * 1e5f).toLong() shl 20) or q.toLong() }; java.util.Arrays.sort(key, a, b); for (k in a until b) order[k] = (key[k] and 0xFFFFF).toInt(); val m = (a + b) / 2; go(a, m); r[i] = n; go(m, b) }
        go(0, nq); lo = l.copyOf(n); hi = h.copyOf(n); right = r.copyOf(n); box = FloatArray(n * 6) }

    /** O primeiro ponto do corpo na direção d a partir de o. */
    fun pick(o: FloatArray, d: FloatArray): Hit3? { if (lo.isEmpty()) return null; val st = IntArray(64); var sp = 0; st[sp++] = 0; var best = Float.MAX_VALUE; var bt = -1; var b1 = 0f; var b2 = 0f; val x = map.idx; val p = pos; val ix = 1 / d[0]; val iy = 1 / d[1]; val iz = 1 / d[2]; val ox = o[0]; val oy = o[1]; val oz = o[2]
        fun enter(i: Int): Float { val b = i * 6; val ax = (box[b] - ox) * ix; val bx = (box[b + 3] - ox) * ix; val ay = (box[b + 1] - oy) * iy; val by = (box[b + 4] - oy) * iy; val az = (box[b + 2] - oz) * iz; val bz = (box[b + 5] - oz) * iz; val t0 = max(max(min(ax, bx), min(ay, by)), max(min(az, bz), 0f)); val t1 = min(min(max(ax, bx), max(ay, by)), max(az, bz)); return if (t0 <= t1 * 1.000001f) t0 else Float.MAX_VALUE }
        while (sp > 0) { val i = st[--sp]; if (enter(i) >= best) continue; if (right[i] != 0) { val a = i + 1; val b = right[i]; if (enter(a) < enter(b)) { st[sp++] = b; st[sp++] = a } else { st[sp++] = a; st[sp++] = b }; continue }
            for (k in lo[i] until hi[i]) { var t = order[k] * 8; val e = t + 8; while (t < e) { val a = x[t * 3] * 3; val b = x[t * 3 + 1] * 3; val c = x[t * 3 + 2] * 3; val ax = p[b] - p[a]; val ay = p[b + 1] - p[a + 1]; val az = p[b + 2] - p[a + 2]; val bx = p[c] - p[a]; val by = p[c + 1] - p[a + 1]; val bz = p[c + 2] - p[a + 2]; val hx = d[1] * bz - d[2] * by; val hy = d[2] * bx - d[0] * bz; val hz = d[0] * by - d[1] * bx; val det = ax * hx + ay * hy + az * hz
                if (abs(det) > 1e-14f) { val f = 1 / det; val sx = ox - p[a]; val sy = oy - p[a + 1]; val sz = oz - p[a + 2]; val u = f * (sx * hx + sy * hy + sz * hz); if (u > -1e-4f && u < 1.0001f) { val qx = sy * az - sz * ay; val qy = sz * ax - sx * az; val qz = sx * ay - sy * ax; val v = f * (d[0] * qx + d[1] * qy + d[2] * qz); if (v > -1e-4f && u + v < 1.0001f) { val g = f * (bx * qx + by * qy + bz * qz); if (g > 0 && g < best) { best = g; bt = t; b1 = u; b2 = v } } } }; t++ } } }
        return if (bt < 0) null else at(bt, b1.coerceIn(0f, 1f), b2.coerceIn(0f, 1f), best) }
    /** O ponto do corpo naquele lugar do triângulo t. */
    fun at(t: Int, b1: Float, b2: Float, dist: Float = 0f): Hit3 { val a = map.idx[t * 3]; val b = map.idx[t * 3 + 1]; val c = map.idx[t * 3 + 2]; val b0 = 1 - b1 - b2; val z = map.uv; return Hit3(t, b1, b2, FloatArray(3) { pos[a * 3 + it] * b0 + pos[b * 3 + it] * b1 + pos[c * 3 + it] * b2 }, V3.norm(FloatArray(3) { nor[a * 3 + it] * b0 + nor[b * 3 + it] * b1 + nor[c * 3 + it] * b2 }), z[a * 2] * b0 + z[b * 2] * b1 + z[c * 2] * b2, z[a * 2 + 1] * b0 + z[b * 2 + 1] * b1 + z[c * 2 + 1] * b2, dist) }
    fun mirror(h: Hit3) = at(map.mirror(h.tri), h.b2, h.b1, h.t)
    /** O ponto do corpo embaixo do ponto (x, y) de uma tela de w × h. */
    fun pick(v: Cam3.View, x: Float, y: Float, w: Int, h: Int): Hit3? { val m = v.v; val a = (x / w * 2 - 1) / v.p[0]; val b = (1 - y / h * 2) / v.p[5]; return pick(FloatArray(3) { -(m[it * 4] * m[12] + m[it * 4 + 1] * m[13] + m[it * 4 + 2] * m[14]) }, V3.norm(FloatArray(3) { m[it * 4] * a + m[it * 4 + 1] * b - m[it * 4 + 2] })) }
}

/** Os pincéis do corpo. size: grossura em mm; alpha: opacidade; hard: 1 = borda seca; sz e op: quanto sobra do tamanho e da opacidade com a caneta bem leve; grain: grão do papel. */
enum class Tip3(val label: String, val size: Float, val alpha: Float, val hard: Float, val sz: Float, val op: Float, val grain: Float) { LAPIS("Lápis", 3f, .9f, .45f, .45f, .12f, .45f), NANQUIM("Nanquim", 5f, 1f, 1f, .15f, 1f, 0f), MACIO("Macio", 50f, .5f, 0f, .7f, .05f, 0f), MARCADOR("Marcador", 16f, .45f, .92f, .92f, 1f, 0f), BORRACHA("Borracha", 18f, 1f, .6f, .5f, 1f, 0f);
    val erase get() = this == BORRACHA }
class Pen3(val tip: Tip3, val color: Int, val size: Float = tip.size, val alpha: Float = tip.alpha)

/** O desenho na pele: uma folha n × n de cores já multiplicadas pela transparência. O carimbo é medido em metros sobre o corpo, então o traço atravessa as emendas da folha sem falha. */
class Skin2D(val map: SkinMap, val n: Int = 2048, private val budget: Int = 64 shl 20) {
    val px = IntArray(n * n); private val mask = ByteArray(n * n); private val tn = n / T; private val old = arrayOfNulls<IntArray>(tn * tn); private val used = ArrayList<Int>(); private val up = BooleanArray(tn * tn); private val hot = BooleanArray(tn * tn); private val hots = IntArray(tn * tn); private var nh = 0
    private val seen = IntArray(map.nq); private var tick = 0; private val queue = IntArray(map.nq); private var nqd = 0
    private val bs: IntArray; private val bd: IntArray; private val bf: IntArray     // sangria: cada ponto logo fora de uma peça copia o ponto de dentro mais perto
    private class Step(val tiles: IntArray, val data: ByteArray); private val undos = ArrayDeque<Step>(); private val redos = ArrayDeque<Step>(); private var held = 0
    val canUndo get() = undos.isNotEmpty(); val canRedo get() = redos.isNotEmpty(); val steps get() = undos.size; val memory get() = held; /** Muda a cada alteração: diz se falta salvar. */ @Volatile var version = 0; private set
    val empty get() = px.all { it == 0 }
    init { require(n % T == 0); val src = IntArray(n * n) { -1 }; for (t in 0 until map.idx.size / 3) spans(t) { y, a, b -> for (x in a..b) src[y * n + x] = y * n + x }
        var ring = IntArray(0); val d = ArrayList<IntArray>(); val inside = BooleanArray(n * n) { src[it] >= 0 }
        for (r in 0 until 3) { val o = IntArray(1 shl 17); var c = 0; fun look(i: Int) { val x = i % n; val y = i / n; for (e in 0 until 8) { val a = x + DX[e]; val b = y + DY[e]; if (a in 0 until n && b in 0 until n) { val j = b * n + a; if (src[j] < 0 && c < o.size) { src[j] = src[i]; o[c++] = j } } } }
            if (r == 0) { for (i in inside.indices) if (inside[i] && (i % n == 0 || i % n == n - 1 || i < n || i >= n * n - n || !inside[i - 1] || !inside[i + 1] || !inside[i - n] || !inside[i + n])) look(i) } else for (i in ring) look(i); ring = o.copyOf(c); d.add(ring) }
        val total = d.sumOf { it.size }; bs = IntArray(tn * tn + 1); for (l in d) for (i in l) bs[tile(src[i]) + 1]++; for (i in 0 until tn * tn) bs[i + 1] += bs[i]; val at = bs.copyOf(); bd = IntArray(total); bf = IntArray(total); for (l in d) for (i in l) { val k = at[tile(src[i])]++; bd[k] = i; bf[k] = src[i] } }
    private fun tile(i: Int) = i / n / T * tn + i % n / T
    /** As linhas de pontos da folha dentro do triângulo t, com as bordas incluídas. */
    private inline fun spans(t: Int, f: (Int, Int, Int) -> Unit) { val z = map.uv; val i = map.idx; val a = i[t * 3] * 2; val b = i[t * 3 + 1] * 2; val c = i[t * 3 + 2] * 2; val x0 = z[a] * n; val y0 = z[a + 1] * n; val x1 = z[b] * n; val y1 = z[b + 1] * n; val x2 = z[c] * n; val y2 = z[c + 1] * n
        val ya = max(0, ceil(min(y0, min(y1, y2)) - .501f).toInt()); val yb = min(n - 1, floor(max(y0, max(y1, y2)) - .499f).toInt()); for (y in ya..yb) { val q = y + .5f; var l = Float.MAX_VALUE; var r = -Float.MAX_VALUE
            for (e in 0 until 3) { val ex = if (e == 0) x0 else if (e == 1) x1 else x2; val ey = if (e == 0) y0 else if (e == 1) y1 else y2; val gx = if (e == 0) x1 else if (e == 1) x2 else x0; val gy = if (e == 0) y1 else if (e == 1) y2 else y0; if (ey == gy) { if (abs(ey - q) < 1e-3f) { l = min(l, min(ex, gx)); r = max(r, max(ex, gx)) } } else if (q >= min(ey, gy) - 1e-3f && q <= max(ey, gy) + 1e-3f) { val x = ex + (gx - ex) * ((q - ey) / (gy - ey)).coerceIn(0f, 1f); l = min(l, x); r = max(r, x) } }
            if (l <= r) { val xa = max(0, ceil(l - .502f).toInt()); val xb = min(n - 1, floor(r - .498f).toInt()); if (xa <= xb) f(y, xa, xb) } } }

    // ---- traço ----
    private var pen = Pen3(Tip3.NANQUIM, 0); private var ink = 0; private var alpha = 255; private var open = false
    fun begin(p: Pen3) { if (open) end(); pen = p; ink = p.color or -0x1000000; alpha = (p.alpha.coerceIn(0f, 1f) * 255).roundToInt(); open = true }
    private fun keep(t: Int): IntArray { val o = IntArray(T * T); val s = t / tn * T * n + t % tn * T; for (y in 0 until T) System.arraycopy(px, s + y * n, o, y * T, T); old[t] = o; used.add(t); return o }
    private fun heat(t: Int) { if (!hot[t]) { hot[t] = true; hots[nh++] = t } }
    /** Junta os quadrados ligados a start que ficam perto do segmento a-b e virados para o lado d. */
    private fun gather(s: Surface3, start: Int, a: FloatArray, b: FloatArray, r: Float, d: FloatArray) { tick++; nqd = 0; seen[start] = tick; queue[nqd++] = start; val p = s.pos; val m = s.nor; val x = map.idx; val ex = b[0] - a[0]; val ey = b[1] - a[1]; val ez = b[2] - a[2]; val l2 = ex * ex + ey * ey + ez * ez; var i = 0
        while (i < nqd) { val q = queue[i++]; for (k in 0 until 4) { val g = map.near[q * 4 + k]; if (g < 0) continue; val o = g / 4; if (seen[o] == tick) continue; seen[o] = tick; val c = x[o * 24 + 2] * 3; val wx = p[c] - a[0]; val wy = p[c + 1] - a[1]; val wz = p[c + 2] - a[2]; val t = if (l2 > 1e-14f) ((wx * ex + wy * ey + wz * ez) / l2).coerceIn(0f, 1f) else 0f; val dx = wx - ex * t; val dy = wy - ey * t; val dz = wz - ez * t; val z = r + s.wide[o]; if (dx * dx + dy * dy + dz * dz > z * z) continue
            var face = m[c] * d[0] + m[c + 1] * d[1] + m[c + 2] * d[2] > EDGE; if (!face) for (j in 0 until 4) { val v = x[o * 24 + j * 6] * 3; if (m[v] * d[0] + m[v + 1] * d[1] + m[v + 2] * d[2] > EDGE) { face = true; break } }; if (face) queue[nqd++] = o } } }
    /** Um pedaço do traço, de a (nulo = ponto solto) até b. Falso se o corpo não liga a até b por perto: aí pinta só b. ra e rb: raios em metros; oa e ob: opacidades, de 0 a 1. */
    fun dab(s: Surface3, a: Hit3?, b: Hit3, ra: Float, rb: Float, oa: Float, ob: Float): Boolean { var from = a; val tex = .0012f; var d = b.n; val rm = max(ra, rb)
        if (a != null) { val q = V3.add(a.n, b.n); if (V3.len(q) < .3f) from = null else { d = V3.norm(q); gather(s, b.tri / 8, a.p, b.p, rm + tex + V3.len(V3.sub(a.p, b.p)) * .3f, d); if (seen[a.tri / 8] != tick) from = null } }      // de um braço para a barriga não há ligação: começa outro traço
        if (from == null) { d = b.n; gather(s, b.tri / 8, b.p, b.p, rm + tex, d) }
        val p0 = from?.p ?: b.p; val r0 = if (from == null) rb else ra; val o0 = if (from == null) ob else oa; val sx = b.p[0] - p0[0]; val sy = b.p[1] - p0[1]; val sz = b.p[2] - p0[2]; val l2 = sx * sx + sy * sy + sz * sz; val inv = if (l2 > 1e-14f) 1 / l2 else 0f; val loose = sqrt(l2) * .3f + .0004f; val p = s.pos; val m = s.nor; val x = map.idx; val z = map.uv; val hard = pen.tip.hard; val grain = pen.tip.grain; nh = 0
        for (qi in 0 until nqd) { val q0 = queue[qi]; for (t in q0 * 8 until q0 * 8 + 8) { val i = x[t * 3]; val j = x[t * 3 + 1]; val k = x[t * 3 + 2]; val i3 = i * 3; val j3 = j * 3; val k3 = k * 3; val ux = (z[j * 2] - z[i * 2]) * n; val uy = (z[j * 2 + 1] - z[i * 2 + 1]) * n; val vx = (z[k * 2] - z[i * 2]) * n; val vy = (z[k * 2 + 1] - z[i * 2 + 1]) * n; val det = ux * vy - uy * vx; if (abs(det) < 1e-6f) continue; val f = 1 / det
            // ponto e direção mudam em linha reta dentro do triângulo: basta saber quanto por passo da folha
            val ax = p[j3] - p[i3]; val ay = p[j3 + 1] - p[i3 + 1]; val az = p[j3 + 2] - p[i3 + 2]; val bx = p[k3] - p[i3]; val by = p[k3 + 1] - p[i3 + 1]; val bz = p[k3 + 2] - p[i3 + 2]; val gx = (ax * vy - bx * uy) * f; val gy = (ay * vy - by * uy) * f; val gz = (az * vy - bz * uy) * f; val hx = (bx * ux - ax * vx) * f; val hy = (by * ux - ay * vx) * f; val hz = (bz * ux - az * vx) * f
            val n0 = m[i3] * d[0] + m[i3 + 1] * d[1] + m[i3 + 2] * d[2]; val n1 = m[j3] * d[0] + m[j3 + 1] * d[1] + m[j3 + 2] * d[2] - n0; val n2 = m[k3] * d[0] + m[k3 + 1] * d[1] + m[k3 + 2] * d[2] - n0; if (n0 < EDGE && n1 + n0 < EDGE && n2 + n0 < EDGE) continue; val gn = (n1 * vy - n2 * uy) * f; val hn = (n2 * ux - n1 * vx) * f
            val cx = ay * bz - az * by; val cy = az * bx - ax * bz; val cz = ax * by - ay * bx; val flat = sqrt(sqrt(cx * cx + cy * cy + cz * cz) * abs(f)); val big = sqrt(max(gx * gx + gy * gy + gz * gz, hx * hx + hy * hy + hz * hz)) * 1.5f; val x0 = z[i * 2] * n; val y0 = z[i * 2 + 1] * n; val least = flat * .7f
            spans(t) { y, xa, xb -> val ey = y + .5f - y0; val e0 = xa + .5f - x0; var wx = p[i3] - p0[0] + gx * e0 + hx * ey; var wy = p[i3 + 1] - p0[1] + gy * e0 + hy * ey; var wz = p[i3 + 2] - p0[2] + gz * e0 + hz * ey; var nd = n0 + gn * e0 + hn * ey
                for (xx in xa..xb) { val face = (nd - EDGE) * 3.5f; if (face > 0) { val h = ((wx * sx + wy * sy + wz * sz) * inv).coerceIn(0f, 1f); val qx = wx - sx * h; val qy = wy - sy * h; val qz = wz - sz * h; val dn = qx * d[0] + qy * d[1] + qz * d[2]; val off = max(0f, abs(dn) - loose); val far = sqrt(max(0f, qx * qx + qy * qy + qz * qz - dn * dn) + off * off); var r = r0 + (rb - r0) * h; var o = o0 + (ob - o0) * h; if (r < least) { o *= r / least; r = least }     // mais fino que um ponto da folha: fica mais claro, não some
                        var dot = flat; if (far > r - big && far > 1e-7f) { val k = dn / far; val ux1 = qx / far - d[0] * k; val uy1 = qy / far - d[1] * k; val uz1 = qz / far - d[2] * k; val s1 = gx * ux1 + gy * uy1 + gz * uz1; val s2 = hx * ux1 + hy * uy1 + hz * uz1; dot = (abs(s1) + abs(s2)) * 1.1f + flat * .1f }     // a folha estica diferente em cada direção: a borda é suavizada na medida certa
                        var c = (r + dot * .5f - far) / max(r * (1 - hard), dot); if (c > 0) { if (c > 1) c = 1f else if (hard < .9f) c = c * c * (3 - 2 * c); var w = c * o * min(1f, face); if (grain > 0) { val g = GRAIN[(y and 127) * 128 + (xx and 127)]; w = ((w - g * grain * (1 - w * .55f)) / (1 - grain * .5f)).coerceIn(0f, 1f) }; val v = (w * 255 + .5f).toInt(); val e = y * n + xx
                            if (v > (mask[e].toInt() and 255)) { mask[e] = v.toByte(); val tl = (y shr 6) * tn + (xx shr 6); val base = (old[tl] ?: keep(tl))[(y and 63) * T + (xx and 63)]; val g = d255(v * alpha); px[e] = if (pen.tip.erase) scale(base, 255 - g) else scale(ink, g) + scale(base, 255 - g); heat(tl) } } }
                    wx += gx; wy += gy; wz += gz; nd += gn } } } }
        flush(); return a == null || from != null }
    /** Leva a borda das peças para fora e avisa quem mostra o que mudou. */
    private fun flush() { if (nh == 0) return; for (h in 0 until nh) bleed(hots[h]) { t -> if (old[t] == null) keep(t) }; synchronized(up) { for (h in 0 until nh) up[hots[h]] = true }; for (h in 0 until nh) hot[hots[h]] = false; nh = 0; version++ }
    private inline fun bleed(t: Int, first: (Int) -> Unit) { for (k in bs[t] until bs[t + 1]) { val d = bd[k]; val v = px[bf[k]]; if (px[d] != v) { val o = tile(d); first(o); px[d] = v; heat(o) } } }
    fun end() { if (!open) return; open = false; if (used.isNotEmpty()) push(used.toIntArray()) { old[it]!! }; close() }
    fun cancel() { if (!open) return; open = false; for (t in used) { put(t, old[t]!!, 0); heat(t) }; mark(); close() }
    private fun close() { for (t in used) { old[t] = null; val s = t / tn * T * n + t % tn * T; for (y in 0 until T) mask.fill(0, s + y * n, s + y * n + T) }; used.clear() }
    private fun put(t: Int, d: IntArray, at: Int) { val s = t / tn * T * n + t % tn * T; for (y in 0 until T) System.arraycopy(d, at + y * T, px, s + y * n, T) }
    private fun mark() { synchronized(up) { for (h in 0 until nh) up[hots[h]] = true }; for (h in 0 until nh) hot[hots[h]] = false; nh = 0; version++ }

    // ---- desfazer: guarda só os pedaços que mudaram, comprimidos ----
    private fun pack(t: IntArray, f: (Int) -> IntArray): Step { val b = ByteArray(t.size * T * T * 4); val v = java.nio.ByteBuffer.wrap(b).asIntBuffer(); for (i in t) v.put(f(i)); val z = Deflater(1); z.setInput(b); z.finish(); val o = ByteArrayOutputStream(b.size / 12 + 64); val w = ByteArray(1 shl 14); while (!z.finished()) o.write(w, 0, z.deflate(w)); z.end(); return Step(t, o.toByteArray()) }
    private fun push(t: IntArray, f: (Int) -> IntArray) { for (r in redos) held -= r.data.size; redos.clear(); val s = pack(t, f); undos.addLast(s); held += s.data.size; while (undos.size > 1 && (held > budget || undos.size > 80)) held -= undos.removeFirst().data.size }
    private fun now(t: Int): IntArray { val o = IntArray(T * T); val s = t / tn * T * n + t % tn * T; for (y in 0 until T) System.arraycopy(px, s + y * n, o, y * T, T); return o }
    private fun swap(a: ArrayDeque<Step>, b: ArrayDeque<Step>): Boolean { if (open) end(); val s = a.removeLastOrNull() ?: return false; val back = pack(s.tiles) { now(it) }; val z = Inflater(); z.setInput(s.data); val r = ByteArray(s.tiles.size * T * T * 4); var i = 0; while (i < r.size) { val k = z.inflate(r, i, r.size - i); if (k == 0) break; i += k }; z.end(); val d = IntArray(r.size / 4); java.nio.ByteBuffer.wrap(r).asIntBuffer().get(d); for ((k, t) in s.tiles.withIndex()) { put(t, d, k * T * T); heat(t) }; held += back.data.size - s.data.size; b.addLast(back); mark(); return true }
    fun undo() = swap(undos, redos)
    fun redo() = swap(redos, undos)
    /** Apaga tudo. Dá para desfazer. */
    fun clear() { if (open) end(); val t = (0 until tn * tn).filter { i -> now(i).any { it != 0 } }.toIntArray(); if (t.isEmpty()) return; push(t) { now(it) }; val z = IntArray(T * T); for (i in t) { put(i, z, 0); heat(i) }; mark() }
    /** Entrega os pedaços que mudaram desde a última vez: x, y, largura e altura. Pode ser chamado por outra linha. */
    fun drain(all: Boolean = false, f: (Int, Int, Int, Int) -> Unit) { val c = synchronized(up) { val c = up.copyOf(); up.fill(false); c }; if (all) return f(0, 0, n, n); for (y in 0 until tn) { var x = 0; while (x < tn) { if (!c[y * tn + x]) { x++; continue }; val a = x; while (x < tn && c[y * tn + x]) x++; f(a * T, y * T, (x - a) * T, T) } } }

    // ---- arquivo ----
    fun save(o: OutputStream) = Files.png(px, n, n, o)
    /** Troca o desenho pelo da imagem, que precisa ter o mesmo tamanho da folha. Limpa o histórico. */
    fun load(d: IntArray, w: Int) { require(d.size == n * n && w == n) { "desenho de outro tamanho" }; if (open) cancel(); System.arraycopy(d, 0, px, 0, d.size); for (t in 0 until tn * tn) { bleed(t) { }; heat(t) }; undos.clear(); redos.clear(); held = 0; mark() }
    fun load(s: InputStream) { val (d, w) = unpng(s); load(d, w) }
    companion object { const val T = 64; private const val EDGE = .06f; private val DX = intArrayOf(-1, 1, 0, 0, -1, 1, -1, 1); private val DY = intArrayOf(0, 0, -1, 1, -1, -1, 1, 1)
        /** Grão do papel: ruído fino e um pouco borrado, que se repete sem emenda. */
        private val GRAIN = FloatArray(128 * 128).also { g -> val r = java.util.Random(7); val a = FloatArray(g.size) { r.nextFloat() }; for (y in 0 until 128) for (x in 0 until 128) { var s = 0f; for (i in -1..1) for (j in -1..1) s += a[(y + i and 127) * 128 + (x + j and 127)] * (if (i == 0 && j == 0) 4 else if (i * j == 0) 1 else 0); g[y * 128 + x] = ((s / 8 - .5f) * 1.7f + .5f).coerceIn(0f, 1f) } }
        /** Lê um PNG de 8 bits com transparência, como os que o app grava. */
        fun unpng(s: InputStream): Pair<IntArray, Int> { val i = DataInputStream(BufferedInputStream(s)); require(i.readLong() == -0x76afb1b8f2f5e5f6L) { "não é um PNG" }; var w = 0; var h = 0; val z = ByteArrayOutputStream()
            while (true) { val l = i.readInt(); require(l in 0..(1 shl 27)) { "PNG inválido" }; val t = i.readInt(); val b = ByteArray(l); i.readFully(b); i.readInt(); if (t == 0x49484452) { val v = java.nio.ByteBuffer.wrap(b); w = v.int; h = v.int; require(w in 1..8192 && h in 1..8192 && b[8].toInt() == 8 && b[9].toInt() == 6 && b[12].toInt() == 0) { "PNG de outro tipo" } } else if (t == 0x49444154) z.write(b) else if (t == 0x49454E44) break }
            require(w > 0) { "PNG inválido" }; val o = IntArray(w * h); val r = DataInputStream(InflaterInputStream(ByteArrayInputStream(z.toByteArray()))); var a = ByteArray(w * 4); var p = ByteArray(w * 4)
            for (y in 0 until h) { val f = r.readUnsignedByte(); r.readFully(a); for (x in a.indices) { val l = if (x < 4) 0 else a[x - 4].toInt() and 255; val u = p[x].toInt() and 255; val c = if (x < 4) 0 else p[x - 4].toInt() and 255; a[x] = (a[x] + when (f) { 0 -> 0; 1 -> l; 2 -> u; 3 -> (l + u) / 2; else -> { val q = l + u - c; val e = abs(q - l); val g = abs(q - u); val k = abs(q - c); if (e <= g && e <= k) l else if (g <= k) u else c } }).toByte() }
                for (x in 0 until w) o[y * w + x] = premul(argb(a[x * 4 + 3].toInt() and 255, a[x * 4].toInt() and 255, a[x * 4 + 1].toInt() and 255, a[x * 4 + 2].toInt() and 255)); val t = a; a = p; p = t }; return o to w }
    }
}

/** Um traço da caneta, em pontos da tela: alisa o caminho, acha o corpo embaixo e carimba. A câmera e a pose não mudam durante o traço. */
class Stroke3(private val skin: Skin2D, private val body: Surface3, private val view: Cam3.View, private val w: Int, private val h: Int, private val pen: Pen3, private val mirror: Boolean) {
    private var n = 0; private var x0 = 0f; private var y0 = 0f; private var p0 = 0f; private var mx = 0f; private var my = 0f; private var mp = 0f; private var a: Hit3? = null; private var b: Hit3? = null; private var ra = 0f; private var oa = 0f; private var ax = 0f; private var ay = 0f; private var wide = 2f; private val rad = pen.size / 2000f
    init { skin.begin(pen) }
    fun add(x: Float, y: Float, p: Float) { if (n++ == 0) { x0 = x; y0 = y; p0 = p; mx = x; my = y; mp = p; put(x, y, p, true); return }; val ex = (x0 + x) / 2; val ey = (y0 + y) / 2; val ep = (p0 + p) / 2; walk(ex, ey, ep); x0 = x; y0 = y; p0 = p; mx = ex; my = ey; mp = ep }
    /** Do último meio até o próximo, com a curva passando perto da amostra que está entre eles. */
    private fun walk(ex: Float, ey: Float, ep: Float) { val l = hypot(x0 - mx, y0 - my) + hypot(ex - x0, ey - y0); val k = ceil(l / (wide * .5f).coerceIn(1.5f, 12f)).toInt().coerceIn(1, 80); val sx = mx; val sy = my; val sp = mp; for (i in 1..k) { val t = i / k.toFloat(); val u = 1 - t; put(sx * u * u + 2 * x0 * u * t + ex * t * t, sy * u * u + 2 * y0 * u * t + ey * t * t, sp * u * u + 2 * p0 * u * t + ep * t * t, false) } }
    private fun put(x: Float, y: Float, p: Float, force: Boolean) { val t = pen.tip; val q = p.coerceIn(0f, 1f); val r = rad * (t.sz + (1 - t.sz) * q); val o = t.op + (1 - t.op) * q; if (!force && a != null && hypot(x - ax, y - ay) < max(.8f, wide * .08f) && r < ra * 1.03f && o < oa + .02f) return
        val g = body.pick(view, x, y, w, h); val was = a; val twin = b
        if (g == null) { if (was != null) rim(x, y, r, o, true) { true }; a = null; b = null } else { if (was == null && !force) rim(x, y, r, o, false) { true }
            if (!to(g, r, o) && was != null) { val mid = (was.t + g.t) / 2; val front = was.t < g.t; a = was; b = twin; rim(x, y, r, o, true) { (it.t < mid) == front }; a = null; b = null; rim(x, y, r, o, false) { (it.t < mid) != front }; to(g, r, o) } }     // passou para outra parte do corpo, que está atrás ou na frente
        ax = x; ay = y }
    /** O risco vai até a beirada da parte onde estava (out) ou começa na beirada da parte nova. Acha a beirada cortando o caminho ao meio. */
    private inline fun rim(x: Float, y: Float, r: Float, o: Float, out: Boolean, mine: (Hit3) -> Boolean) { var lo = 0f; var hi = 1f; var best: Hit3? = null; for (i in 0 until 6) { val t = (lo + hi) / 2; val q = body.pick(view, ax + (x - ax) * t, ay + (y - ay) * t, w, h); if (q != null && mine(q)) { best = q; if (out) lo = t else hi = t } else if (out) hi = t else lo = t }; best?.let { to(it, r, o) } }
    /** Falso quando o corpo não liga o ponto anterior a este. */
    private fun to(g: Hit3, r: Float, o: Float): Boolean { val v = view.v; val deep = -(v[2] * g.p[0] + v[6] * g.p[1] + v[10] * g.p[2] + v[14]); wide = max(1f, r * view.p[5] * h / 2 / max(.01f, deep)); val pr = if (a == null) r else ra; val po = if (a == null) o else oa
        val ok = skin.dab(body, a, g, pr, r, po, o); if (mirror) { val m = body.mirror(g); skin.dab(body, b, m, pr, r, po, o); b = m }; a = g; ra = r; oa = o; return ok }
    fun end() { if (n > 1) { walk(x0, y0, p0); put(x0, y0, p0, true) }; skin.end() }
    fun cancel() = skin.cancel()
}

/** Desenha no processador, sem placa de vídeo: serve para levar os riscos para o papel, para miniaturas e para os testes. */
object Flat3 {
    /** A vista de w × h só com os riscos, em cores já multiplicadas pela transparência. O corpo não aparece, mas esconde o que está atrás dele. Com body, mostra também o corpo, em cinza sobre fundo claro. */
    fun draw(m: Mesh3, v: Cam3.View, w: Int, h: Int, ink: Skin2D?, body: Boolean = false): IntArray { val nv = m.pos.size / 3; val q = M4.mul(v.p, v.v); val s = FloatArray(nv * 3); val ww = w * 2; val hh = h * 2; val p = m.pos
        for (i in 0 until nv) { val x = p[i * 3]; val y = p[i * 3 + 1]; val z = p[i * 3 + 2]; val c = 1 / (q[3] * x + q[7] * y + q[11] * z + q[15]); s[i * 3] = ((q[0] * x + q[4] * y + q[8] * z + q[12]) * c + 1) * w; s[i * 3 + 1] = (1 - (q[1] * x + q[5] * y + q[9] * z + q[13]) * c) * h; s[i * 3 + 2] = c }
        val out = IntArray(w * h); val job = java.util.concurrent.atomic.AtomicInteger(); val bands = (h + 31) / 32; val nt = m.idx.size / 3; val top = FloatArray(nt); val low = FloatArray(nt); for (t in 0 until nt) { val a = s[m.idx[t * 3] * 3 + 1]; val b = s[m.idx[t * 3 + 1] * 3 + 1]; val c = s[m.idx[t * 3 + 2] * 3 + 1]; top[t] = min(a, min(b, c)); low[t] = max(a, max(b, c)) }
        fun work() { val deep = FloatArray(ww * 64); val who = IntArray(ww * 64); while (true) { val k = job.getAndIncrement(); if (k >= bands) return; val r0 = k * 64; val r1 = min(hh, r0 + 64); deep.fill(0f); who.fill(-1)
            for (t in 0 until nt) { if (low[t] < r0 || top[t] > r1) continue; val a = m.idx[t * 3] * 3; val b = m.idx[t * 3 + 1] * 3; val c = m.idx[t * 3 + 2] * 3; val x0 = s[a]; val y0 = s[a + 1]; val ux = s[b] - x0; val uy = s[b + 1] - y0; val vx = s[c] - x0; val vy = s[c + 1] - y0; val det = ux * vy - uy * vx; if (abs(det) < 1e-9f) continue; val f = 1 / det; val xa = max(0, ceil(min(x0, min(s[b], s[c])) - .5f).toInt()); val xb = min(ww - 1, floor(max(x0, max(s[b], s[c])) - .5f).toInt()); if (xa > xb) continue; val z0 = s[a + 2]; val z1 = s[b + 2] - z0; val z2 = s[c + 2] - z0
                for (y in max(r0, ceil(top[t] - .5f).toInt())..min(r1 - 1, floor(low[t] - .5f).toInt())) { val e = y + .5f - y0; val o = (y - r0) * ww; for (x in xa..xb) { val d = x + .5f - x0; val g = (d * vy - e * vx) * f; if (g < 0) continue; val i = (e * ux - d * uy) * f; if (i < 0 || g + i > 1) continue; val z = z0 + z1 * g + z2 * i; if (z > deep[o + x]) { deep[o + x] = z; who[o + x] = t } } } }
            for (y in r0 / 2 until r1 / 2) for (x in 0 until w) { var ra = 0; var rr = 0; var rg = 0; var rb = 0; for (j in 0 until 4) { val xx = x * 2 + (j and 1); val yy = y * 2 + (j shr 1); val t = who[(yy - r0) * ww + xx]; val c = if (t < 0) (if (body) -0x141415 else 0) else shade(m, s, v, t, xx + .5f, yy + .5f, ink, body); ra += c ushr 24; rr += c shr 16 and 255; rg += c shr 8 and 255; rb += c and 255 }; out[y * w + x] = argb((ra + 2) / 4, (rr + 2) / 4, (rg + 2) / 4, (rb + 2) / 4) } } }
        val th = List(min(4, Runtime.getRuntime().availableProcessors()) - 1) { Thread { work() }.apply { start() } }; work(); th.forEach { it.join() }; return out }
    private fun shade(m: Mesh3, s: FloatArray, v: Cam3.View, t: Int, x: Float, y: Float, ink: Skin2D?, body: Boolean): Int { val a = m.idx[t * 3]; val b = m.idx[t * 3 + 1]; val c = m.idx[t * 3 + 2]; val x0 = s[a * 3]; val y0 = s[a * 3 + 1]; val ux = s[b * 3] - x0; val uy = s[b * 3 + 1] - y0; val vx = s[c * 3] - x0; val vy = s[c * 3 + 1] - y0; val area = ux * vy - uy * vx; val f = 1 / area; val g = ((x - x0) * vy - (y - y0) * vx) * f; val i = ((y - y0) * ux - (x - x0) * uy) * f
        val w0 = (1 - g - i) * s[a * 3 + 2]; val w1 = g * s[b * 3 + 2]; val w2 = i * s[c * 3 + 2]; val k = 1 / (w0 + w1 + w2); val z = m.uv; var r = 0
        if (ink != null && z != null) { val n = ink.n; val u = (z[a * 2] * w0 + z[b * 2] * w1 + z[c * 2] * w2) * k * n; val e = (z[a * 2 + 1] * w0 + z[b * 2 + 1] * w1 + z[c * 2 + 1] * w2) * k * n; val big = sqrt(abs(((z[b * 2] - z[a * 2]) * (z[c * 2 + 1] - z[a * 2 + 1]) - (z[c * 2] - z[a * 2]) * (z[b * 2 + 1] - z[a * 2 + 1])) * f)) * n; r = look(ink.px, n, u, e, big) }
        if (!body) return r; val q = v.v; val nx = m.nor[a * 3] * w0 + m.nor[b * 3] * w1 + m.nor[c * 3] * w2; val ny = m.nor[a * 3 + 1] * w0 + m.nor[b * 3 + 1] * w1 + m.nor[c * 3 + 1] * w2; val nz = m.nor[a * 3 + 2] * w0 + m.nor[b * 3 + 2] * w1 + m.nor[c * 3 + 2] * w2; val l = 1 / max(1e-9f, sqrt(nx * nx + ny * ny + nz * nz)); val cx = (q[0] * nx + q[4] * ny + q[8] * nz) * l; val cy = (q[1] * nx + q[5] * ny + q[9] * nz) * l; val cz = (q[2] * nx + q[6] * ny + q[10] * nz) * l; val d = (.42f + .58f * max(0f, cx * -.5f + cy * .5f + cz * .7f)).coerceAtMost(1f); return scale(over(argb(255, 214, 200, 188), r), (d * 255).toInt()).let { it or -0x1000000 } }
    /** Cor média de um quadrado de lado big em volta do ponto, com passagem suave entre os pontos da folha. */
    private fun look(p: IntArray, n: Int, u: Float, v: Float, big: Float): Int { val k = ceil(big).toInt().coerceIn(1, 6); var a = 0f; var r = 0f; var g = 0f; var b = 0f; for (i in 0 until k) for (j in 0 until k) { val x = u - .5f + ((i + .5f) / k - .5f) * big; val y = v - .5f + ((j + .5f) / k - .5f) * big; val x0 = floor(x).toInt(); val y0 = floor(y).toInt(); val fx = x - x0; val fy = y - y0
        for (e in 0 until 4) { val c = p[(y0 + (e shr 1)).coerceIn(0, n - 1) * n + (x0 + (e and 1)).coerceIn(0, n - 1)]; if (c == 0) continue; val w = (if (e and 1 == 0) 1 - fx else fx) * (if (e shr 1 == 0) 1 - fy else fy); a += (c ushr 24) * w; r += (c shr 16 and 255) * w; g += (c shr 8 and 255) * w; b += (c and 255) * w } }
        val q = 1f / (k * k); return argb(c8(a * q), c8(r * q), c8(g * q), c8(b * q)) }
}

/** Os desenhos de pele guardados: um PNG por nome. */
class Skins(private val dir: File) {
    private fun file(n: String): File { val s = n.trim().replace(Regex("[^\\p{L}\\p{N} _-]"), "").take(60).trim(); require(s.isNotEmpty()) { "nome vazio" }; return File(dir, "$s.png") }
    fun list() = (dir.listFiles { f -> f.name.endsWith(".png") } ?: emptyArray()).sortedByDescending { it.lastModified() }.map { it.name.removeSuffix(".png") }
    fun has(n: String) = file(n).exists()
    /** Grava ao lado e troca no fim, para uma queda não estragar o desenho anterior. */
    fun save(n: String, s: Skin2D) { dir.mkdirs(); val f = file(n); val t = File(dir, f.name + ".novo"); BufferedOutputStream(FileOutputStream(t)).use { s.save(it) }; if (!t.renameTo(f)) { f.delete(); if (!t.renameTo(f)) throw IOException("não consegui gravar") } }
    fun open(n: String, s: Skin2D) = file(n).inputStream().use { s.load(it) }
    fun delete(n: String) = file(n).delete()
}
