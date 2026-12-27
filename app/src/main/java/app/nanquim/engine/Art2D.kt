package app.nanquim.engine

import java.io.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Um corte no corpo: ponto do plano, direção do plano e até onde ele vale (m). Desenha as elipses que mostram para onde o membro aponta. */
class Cut(val c: FloatArray, val n: FloatArray, val r: Float)

/** A vista do modelo em números por pixel, de cima para baixo: distância, direção da superfície, cor própria e luz. */
class Shot2(val w: Int, val h: Int, val view: Cam3.View, val lo: FloatArray, val hi: FloatArray, val soft: Float, val power: Float, /** Tamanho médio dos triângulos na tela, em px: abaixo disso não há forma, só malha. */ val grain: Float, val cuts: List<Cut> = emptyList()) {
    /** Metros à frente da câmera; 0 = vazio. */
    val z = FloatArray(w * h); /** Direção da superfície vista da câmera, −127 a 127. */ val nor = ByteArray(w * h * 3); val tint = IntArray(w * h) { -1 }; /** Luz que chega, sem a cor do objeto: 1 = 4096. */ val lit = ShortArray(w * h); /** De qual malha é o pixel. */ val part = ByteArray(w * h)
    fun box(): IRect { val r = IRect(); for (y in 0 until h) { var a = -1; var b = 0; for (x in 0 until w) if (z[y * w + x] > 0) { if (a < 0) a = x; b = x }; if (a >= 0) r.add(a, y, b + 1, y + 1) }; return r }
    /** Guarda num arquivo só a parte ocupada. */
    fun write(f: File) { val r = box(); f.outputStream().use { o -> val c = o.channel; val head = ByteBuffer.allocate(4096 + cuts.size * 28)
        head.putInt(MAGIC).putInt(w).putInt(h).putInt(r.x0).putInt(r.y0).putInt(r.x1).putInt(r.y1); for (v in view.v + view.p + floatArrayOf(view.dist, view.half, view.deep) + lo + hi + floatArrayOf(soft, power, grain)) head.putFloat(v); head.putInt(cuts.size); for (k in cuts) { for (v in k.c + k.n) head.putFloat(v); head.putFloat(k.r) }; head.position(head.capacity()); head.flip(); val n = ByteBuffer.allocate(4).putInt(cuts.size); n.flip(); c.write(n); c.write(head)
        val b = ByteBuffer.allocate(max(1, r.w) * 14).order(ByteOrder.LITTLE_ENDIAN); val b2 = BufferedOutputStream(o, 1 shl 18); for (y in r.y0 until r.y1) { b.clear(); for (x in r.x0 until r.x1) { val i = y * w + x; b.putFloat(z[i]); b.putInt(tint[i]); b.putShort(lit[i]); b.put(nor, i * 3, 3); b.put(part[i]) }; b2.write(b.array(), 0, b.position()) }; b2.flush() } }
    companion object { private const val MAGIC = 0x41525432
        fun read(f: File): Shot2 = DataInputStream(BufferedInputStream(f.inputStream(), 1 shl 18)).use { i -> val nc = i.readInt(); if (nc !in 0..999) throw IOException("vista inválida"); val a = ByteArray(4096 + nc * 28); i.readFully(a); val q = ByteBuffer.wrap(a); if (q.int != MAGIC) throw IOException("vista inválida"); val w = q.int; val h = q.int; if (w !in 1..4096 || h !in 1..4096) throw IOException("vista inválida"); val r = IRect(q.int, q.int, q.int, q.int)
            fun fs(n: Int): FloatArray { return FloatArray(n) { q.float } }; val v = fs(16); val p = fs(16); val d = fs(3); val lo = fs(3); val hi = fs(3); val e = fs(3); q.int; val s = Shot2(w, h, Cam3.View(v, p, d[0], d[1], d[2]), lo, hi, e[0], e[1], e[2], List(nc) { Cut(fs(3), fs(3), q.float) })
            val row = ByteArray(max(1, r.w) * 14); val b = ByteBuffer.wrap(row).order(ByteOrder.LITTLE_ENDIAN); for (y in r.y0 until r.y1) { i.readFully(row); b.clear(); for (x in r.x0 until r.x1) { val k = y * w + x; s.z[k] = b.float; s.tint[k] = b.int; s.lit[k] = b.short; b.get(s.nor, k * 3, 3); s.part[k] = b.get() } }; s }
    }
}

/** Ponto de fuga de um dos eixos do espaço: 0 = lados, 1 = altura, 2 = frente. Longe demais para ter um lugar na tela: far, e as linhas seguem (dx, dy). */
class Fuga(val axis: Int, val x: Float, val y: Float, val far: Boolean, val dx: Float, val dy: Float)
/** left e right: altura do horizonte nas bordas da imagem, em px. */
class Vanish(val left: Float, val right: Float, val all: List<Fuga>) { val points get() = all.filter { !it.far } }

/** O jeito do desenho e o que aparece nele. */
class Look(var ink: Ink, var detail: Float, var width: Float, var tones: Int, var shade: Float, var depth: Float, var horizon: Boolean = true, var grid: Boolean = true, var box: Boolean = true, var rings: Boolean = false) {
    enum class Ink { LAPIS, PENA, LIMPA }
    enum class Ready(val label: String) { LAPIS("Rascunho a lápis"), NANQUIM("Nanquim"), ANIME("Anime (tons chapados)"), SUAVE("Sombreado suave"), LINHAS("Só linhas");
        /** tones: 1 = suave, 2 a 4 = tons chapados. shade e depth: 0 = sem. */
        fun look() = when (this) { LAPIS -> Look(Ink.LAPIS, 60f, 100f, 3, 60f, 25f, rings = true); NANQUIM -> Look(Ink.PENA, 65f, 115f, 2, 100f, 0f); ANIME -> Look(Ink.LIMPA, 50f, 100f, 3, 70f, 25f); SUAVE -> Look(Ink.LIMPA, 45f, 75f, 1, 80f, 35f); LINHAS -> Look(Ink.LIMPA, 55f, 100f, 2, 0f, 0f) } }
    fun copy() = Look(ink, detail, width, tones, shade, depth, horizon, grid, box, rings)
}

/** Transforma a vista em desenho. As contas pesadas acontecem uma vez; mudar um ajuste só refaz a camada dele. */
class Art2D(val s: Shot2) {
    enum class Part(val label: String) { BASE("Cor base"), SOMBRA("Sombras"), PERSP("Perspectiva"), SECAO("Seções do corpo"), LINHA("Linhas"), LONGE("Profundidade") }
    /** Uma camada pronta. px com alfa pré-multiplicado, como o resto do app. */
    class Sheet(val part: Part, val px: IntArray, val mode: Mode)
    /** Um traço: pontos em sequência, com distância, importância (need: a partir de que detalhe aparece), contorno externo e sombra em cada ponto. */
    class Line(val x: FloatArray, val y: FloatArray, val z: FloatArray, val need: FloatArray, val out: FloatArray, val dark: FloatArray, val loop: Boolean, val joinA: Boolean, val joinB: Boolean, val fold: Boolean, /** Trecho mais curto que ainda vale, em px: menos que isso é sujeira da malha. */ val min: Float) { val n get() = x.size }

    private val w = s.w; private val h = s.h; private val z = s.z; private val k = max(w, h) / 1600f
    /** Altura visível, em metros: a medida de "salto grande" depende do enquadramento. */
    private val unit = s.view.half * 2; private val zn: Float; private val zf: Float
    init { var a = Float.MAX_VALUE; var b = 0f; for (v in z) if (v > 0) { if (v < a) a = v; if (v > b) b = v }; zn = if (b == 0f) 1f else a; zf = max(zn * 1.0001f, b) }

    /* ---------- bordas entre pixels ---------- */
    private val hn = w * (h + 1); private val nc = hn + (w + 1) * h
    /** Bordas ligadas em sequência. Uma borda fica entre dois pixels: de 0 a hn − 1 entre um de cima e um de baixo, depois entre esquerda e direita. kind > 0: o pixel da frente é o segundo. */
    private inner class Trail(val kind: ByteArray) {
        val used = BooleanArray(nc)
        fun a(c: Int) = if (c < hn) c - w else { val y = (c - hn) / (w + 1); y * w + (c - hn) % (w + 1) - 1 }
        fun b(c: Int) = if (c < hn) c else { val y = (c - hn) / (w + 1); y * w + (c - hn) % (w + 1) }
        fun near(c: Int) = if (kind[c] > 0) b(c) else a(c)
        private fun next(c: Int, v: Int, split: BooleanArray): Int { val y = v / (w + 1); val x = v % (w + 1); val zc = z[near(c)]; var best = -1; var bd = Float.MAX_VALUE; var many = 0; var rim = -1; var rd = 0f
            for (q in 0 until 4) { val o = when (q) { 0 -> if (x < w) y * w + x else -1; 1 -> if (x > 0) y * w + x - 1 else -1; 2 -> if (y < h) hn + v else -1; else -> if (y > 0) hn + v - w - 1 else -1 }; if (o < 0 || o == c || kind[o].toInt() == 0) continue; many++; if (used[o]) continue
                var d = abs(z[near(o)] - zc); if ((abs(kind[o].toInt()) == 3) != (abs(kind[c].toInt()) == 3)) d += unit * .02f; if (abs(kind[c].toInt()) == 1 && abs(kind[o].toInt()) != 1) d += unit * .008f; if (abs(kind[o].toInt()) == 1) { rim = o; rd = d }; if (d < bd) { bd = d; best = o } }
            // seguindo a silhueta, só entra no corpo se o degrau de dentro explica o salto da silhueta
            if (rim >= 0 && best != rim && abs(kind[c].toInt()) == 1 && abs(z[a(best)] - z[b(best)]) < .6f * rd) { best = rim; bd = rd }
            if (many > 1) split[0] = true; return if (bd < unit * .012f || (best >= 0 && abs(kind[best].toInt()) == 1 && abs(kind[c].toInt()) == 1)) best else { if (many > 0) split[0] = true; -1 } }
        /** Os dois cantos da borda c. */
        private fun ends(c: Int) = if (c < hn) { val y = c / w; val x = c % w; intArrayOf(y * (w + 1) + x, y * (w + 1) + x + 1) } else { val v = c - hn; intArrayOf(v, v + w + 1) }
        fun each(min: Int, f: (IntArray, Boolean, Boolean, Boolean) -> Unit) { var buf = IntArray(4096); for (c0 in 0 until nc) { if (kind[c0].toInt() == 0 || used[c0]) continue; used[c0] = true; val e0 = ends(c0); val join = BooleanArray(2); var loop = false; val halves = arrayOfNulls<IntArray>(2)
            for (side in 0..1) { var n = 0; var c = c0; var v = e0[side]; val split = BooleanArray(1); while (true) { split[0] = false; val o = next(c, v, split); if (o < 0) { if (side == 0 && v == e0[1] && n > 2) loop = true; break }; used[o] = true; if (n == buf.size) buf = buf.copyOf(n * 2); buf[n++] = o; val e = ends(o); v = if (e[0] == v) e[1] else e[0]; c = o }; join[side] = split[0]; halves[side] = buf.copyOf(n); if (loop) break }
            val a = halves[0]!!; val b = halves[1] ?: IntArray(0); if (a.size + b.size + 1 < min) continue; val o = IntArray(a.size + b.size + 1); for (i in a.indices) o[a.size - 1 - i] = a[i]; o[a.size] = c0; System.arraycopy(b, 0, o, a.size + 1, b.size); f(o, loop, join[0], join[1]) } }
        fun x(c: Int) = if (c < hn) c % w + .5f else ((c - hn) % (w + 1)).toFloat(); fun y(c: Int) = if (c < hn) (c / w).toFloat() else (c - hn) / (w + 1) + .5f
    }
    private fun rank(j: Float, top: Float, low: Float) = (100 * ln(top / max(j, 1e-9f)) / ln(top / low)).coerceIn(0f, 130f)

    private class Edges(val kind: ByteArray, val need: FloatArray)
    /** Onde a forma termina: fundo atrás (1), outra parte do corpo atrás (2) ou quina (3). Em superfície lisa que só se afasta, a distância muda aos poucos e nada é marcado. */
    private fun edges(): Edges { val kind = ByteArray(nc); val need = FloatArray(nc); val nr = s.nor
        fun ang(a: Int, b: Int): Float { val i = a * 3; val j = b * 3; val x = nr[i] - nr[j]; val y = nr[i + 1] - nr[j + 1]; val t = nr[i + 2] - nr[j + 2]; return sqrt((x * x + y * y + t * t).toFloat()) / 127 }
        fun test(c: Int, a: Int, b: Int, inA: Boolean, inB: Boolean, a2: Int, b2: Int) { val za = if (inA) z[a] else 0f; val zb = if (inB) z[b] else 0f; if ((za == 0f && zb == 0f) || !inA || !inB) return     // na moldura o corpo só está cortado: não há contorno
            if (za == 0f || zb == 0f) { kind[c] = if (za == 0f) 1 else -1; return }
            if ((s.tint[a] == -1) != (s.tint[b] == -1)) { kind[c] = if (za < zb) -2 else 2; need[c] = 12f; return }     // onde o cabelo encontra a pele
            val back = if (za < zb) b2 else a2; if (back < 0 || z[back] == 0f) return     // a última fileira de pixels de uma forma redonda não é outra forma
            val d = abs(za - zb); val sa = if (a2 >= 0 && z[a2] > 0) abs(za - z[a2]) else 0f; val sb = if (b2 >= 0 && z[b2] > 0) abs(zb - z[b2]) else 0f; var j = d - 1.6f * max(sa, sb); if (s.part[a] != s.part[b]) j = max(j, unit * .004f)
            if (j > unit * .0012f && d > unit * .0016f) { kind[c] = if (za < zb) -2 else 2; need[c] = rank(j / unit, .05f, .0016f); return }
            val g = ang(a, b); if (g > .2f) { val q = g - 1.4f * max(if (a2 >= 0 && z[a2] > 0) ang(a, a2) else 0f, if (b2 >= 0 && z[b2] > 0) ang(b, b2) else 0f); if (q > .16f) { kind[c] = if (za < zb) -3 else 3; need[c] = rank(q, 1f, .27f) } } }
        Par.rows(h + 1) { y -> for (x in 0 until w) { val i = y * w + x; test(i, i - w, i, y > 0, y < h, if (y > 1) i - 2 * w else -1, if (y < h - 1) i + w else -1) } }
        Par.rows(h) { y -> for (x in 0..w) { val i = y * w + x; test(hn + y * (w + 1) + x, i - 1, i, x > 0, x < w, if (x > 1) i - 2 else -1, if (x < w - 1) i + 1 else -1) } }
        return Edges(kind, need) }

    /** Alisa uma sequência sem encolher as curvas: o que o filtro tira a mais é devolvido. */
    private fun ease(v: FloatArray, loop: Boolean, sg: Float, twice: Boolean = true): FloatArray { val n = v.size; val r = min(ceil(sg * 2.6f).toInt(), if (loop) n / 2 else n - 1); if (r < 1) return v; val g = FloatArray(r + 1) { exp(-it * it / (2 * sg * sg)) }; var sum = g[0]; for (i in 1..r) sum += 2 * g[i]
        fun pass(a: FloatArray) = FloatArray(n) { i -> var t = a[i] * g[0]; for (j in 1..r) { val p = i - j; val q = i + j; t += g[j] * ((if (p >= 0) a[p] else if (loop) a[p + n] else 2 * a[0] - a[-p]) + (if (q < n) a[q] else if (loop) a[q - n] else 2 * a[n - 1] - a[2 * n - 2 - q])) }; t / sum }
        val a = pass(v); if (!twice) return a; val b = pass(a); return FloatArray(n) { 2 * a[it] - b[it] } }

    /* ---------- desfoque que respeita o contorno ---------- */
    /** Quanto a distância muda de um pixel para o outro na própria superfície. */
    private val slope by lazy { val o = FloatArray(w * h); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; val c = z[i]; if (c == 0f) continue; fun d(j: Int, ok: Boolean): Float { return if (ok && z[j] > 0) abs(z[j] - c) else 1e3f }; val a = min(d(i - 1, x > 0), d(i + 1, x < w - 1)); val b = min(d(i - w, y > 0), d(i + w, y < h - 1)); o[i] = max(if (a > 99) 0f else a, if (b > 99) 0f else b).coerceAtMost(unit * .02f) } }; o }
    /** Mistura só com vizinhos do corpo e da mesma profundidade, para a luz de um braço não vazar para o tronco. */
    private fun calm(src: FloatArray, times: Int, gap: Float): FloatArray { val sl = slope; var a = src; var b = FloatArray(w * h); var o = FloatArray(w * h); val g = floatArrayOf(.375f, .25f, .0625f); val r = s.box()
        for (t in 0 until times) { val st = 1 shl (times - 1 - t); val lim = gap * st; for (dir in 0..1) { val step = if (dir == 0) st else st * w; val from = a; val to = b
            Par.rows(r.h) { yy -> val y = yy + r.y0; for (x in r.x0 until r.x1) { val i = y * w + x; val zi = z[i]; if (zi == 0f) continue; val sz = sl[i] * st * 1.8f; var sum = from[i] * g[0]; var wt = g[0]; for (q in 1..2) for (sg in -1..1 step 2) { val p = (if (dir == 0) x else y) + sg * q * st; if (p < 0 || p >= (if (dir == 0) w else h)) continue; val j = i + sg * q * step; val zj = z[j]; if (zj == 0f) continue; val e = 2 - abs(zj - zi) / ((lim + sz) * q); if (e <= 0) continue; val m = g[q] * min(1f, e); sum += from[j] * m; wt += m }; to[i] = sum / wt } }
            if (a === src) { a = b; b = o } else { val q = a; a = b; b = q } } }; return a }

    /** Quanto a superfície está de frente para quem olha, já alisado. */
    private fun facing(sg: Float): FloatArray { val f = FloatArray(w * h); val px = 2 / (s.view.p[0] * w); val py = 2 / (s.view.p[5] * h); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f) continue; val rx = (x + .5f - w / 2f) * px; val ry = -(y + .5f - h / 2f) * py; f[i] = ((s.nor[i * 3 + 2] - rx * s.nor[i * 3] - ry * s.nor[i * 3 + 1]) / 127f / sqrt(1 + rx * rx + ry * ry)).coerceIn(-.2f, 1f) } }
        return soft(f, sg) }
    private fun soft(f: FloatArray, sg: Float): FloatArray { val r = ceil(sg * 2.8f).toInt(); val g = FloatArray(r + 1) { exp(-it * it / (2 * sg * sg)) }; val b = s.box(); val o = FloatArray(w * h); val n = FloatArray(w * h); val t = FloatArray(w * h)
        Par.rows(b.h) { yy -> val y = yy + b.y0; for (x in b.x0 until b.x1) { val i = y * w + x; var a = 0f; var q = 0f; for (j in -r..r) { val p = x + j; if (p < b.x0 || p >= b.x1) continue; val e = i + j; if (z[e] == 0f) continue; val m = g[abs(j)]; a += f[e] * m; q += m }; o[i] = a; n[i] = q } }
        Par.rows(b.h) { yy -> val y = yy + b.y0; for (x in b.x0 until b.x1) { val i = y * w + x; if (z[i] == 0f) continue; var a = 0f; var q = 0f; for (j in -r..r) { val p = y + j; if (p < b.y0 || p >= b.y1) continue; val e = i + j * w; val m = g[abs(j)]; a += o[e] * m; q += n[e] * m }; t[i] = a / q } }; return t }

    /* ---------- luz ---------- */
    /** Só a luz direta, de 0 a 1, sem a ambiente. */
    private fun light(): FloatArray { val f = FloatArray(w * h); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f) continue; f[i] = (s.lit[i] / 4096f - s.soft * .75f) / max(.2f, s.power) } }; return f }
    private val calmLight by lazy { calm(light(), 4, unit * .006f) }

    /* ---------- traços ---------- */
    /** Todos os traços possíveis, do essencial ao miúdo. O ajuste de detalhe só escolhe entre eles. */
    val lines: List<Line> by lazy { val o = ArrayList<Line>(); val e = edges(); val tr = Trail(e.kind); val sg = 5.2f * k.coerceAtLeast(.5f)
        tr.each((14 * k).roundToInt().coerceAtLeast(8)) { c, loop, ja, jb -> val n = c.size; val nd = FloatArray(n) { e.need[c[it]] }; val out = FloatArray(n) { if (abs(e.kind[c[it]].toInt()) == 1) 1f else 0f }; val crease = c.count { abs(e.kind[it].toInt()) == 3 } > n / 2
            o.add(Line(ease(FloatArray(n) { tr.x(c[it]) }, loop, sg), ease(FloatArray(n) { tr.y(c[it]) }, loop, sg), ease(FloatArray(n) { z[tr.near(c[it])] }, loop, sg * 2, false), ease(nd, loop, sg * 1.6f, false), ease(out, loop, sg * 2, false), ease(FloatArray(n) { 1 - calmLight[tr.near(c[it])].coerceIn(0f, 1f) }, loop, sg * 3, false), loop, ja, jb, crease, if (crease) 42 * k else 9 * k)) }
        folds(o, e.kind); o }

    /** Dobras e sulcos: vales da imagem "de frente para quem olha". É onde o desenhista marca músculo, dobra de pele, boca e olho. */
    private fun folds(o: ArrayList<Line>, kind: ByteArray) { val sg = max(2.3f * k, s.grain * .7f).coerceIn(1.3f, 14f); val f = facing(sg); val b = s.box(); val far = clear(kind, (sg * 1.7f).roundToInt().coerceAtLeast(2)); val st = FloatArray(w * h); val ox = FloatArray(w * h); val oy = FloatArray(w * h); val dir = FloatArray(w * h); val sq = sg * sg
        Par.rows(max(0, b.h - 2)) { yy -> val y = yy + b.y0 + 1; for (x in b.x0 + 1 until b.x1 - 1) { val i = y * w + x; if (!far[i]) continue; val m = f[i]; val gx = (f[i + 1] - f[i - 1]) / 2; val gy = (f[i + w] - f[i - w]) / 2; val xx = f[i + 1] + f[i - 1] - 2 * m; val yy2 = f[i + w] + f[i - w] - 2 * m; val xy = (f[i + w + 1] + f[i - w - 1] - f[i + w - 1] - f[i - w + 1]) / 4
            val q = sqrt((xx - yy2) * (xx - yy2) / 4 + xy * xy); val l = (xx + yy2) / 2 + q; if (l * sq < .005f) continue; val a = .5f * atan2(2 * xy, xx - yy2); val ex = cos(a); val ey = sin(a); val t = -(gx * ex + gy * ey) / l; if (abs(t * ex) > .6f || abs(t * ey) > .6f) continue; st[i] = l * sq; ox[i] = x + .5f + t * ex; oy[i] = y + .5f + t * ey; dir[i] = a + PI.toFloat() / 2 } }
        val seeds = ArrayList<Int>(); for (y in b.y0 until b.y1) for (x in b.x0 until b.x1) if (st[y * w + x] > .011f) seeds.add(y * w + x); seeds.sortByDescending { st[it] }; val used = BooleanArray(w * h); val min = 16 * k
        fun walk(i0: Int, flip: Int): List<Int> { val r = ArrayList<Int>(); var i = i0; var dx = cos(dir[i]) * flip; var dy = sin(dir[i]) * flip; while (true) { var best = -1; var bc = 9f; for (v in -1..1) for (u in -1..1) { if (u == 0 && v == 0) continue; val j = i + v * w + u; if (j < 0 || j >= st.size || st[j] == 0f || used[j]) continue; val px = ox[j] - ox[i]; val py = oy[j] - oy[i]; val l = sqrt(px * px + py * py); if (l < 1e-3f) continue; val c = (px * dx + py * dy) / l; if (c < .45f) continue; val t = abs(cos(dir[j]) * dx + sin(dir[j]) * dy); val cost = l * .5f + (1 - c) + (1 - t); if (t > .5f && cost < bc) { bc = cost; best = j } }
                if (best < 0) return r; val px = ox[best] - ox[i]; val py = oy[best] - oy[i]; val sgn = if (cos(dir[best]) * dx + sin(dir[best]) * dy < 0) -1 else 1; val nx = cos(dir[best]) * sgn; val ny = sin(dir[best]) * sgn; mark(i, used, st, dir); used[best] = true; r.add(best); dx = nx; dy = ny; i = best } }
        for (i in seeds) { if (used[i]) continue; used[i] = true; val a = walk(i, 1); val c = walk(i, -1); val p = c.reversed() + i + a; if (p.size < min) continue; val n = p.size; val sm = 3f * k.coerceAtLeast(.5f); val d = ease(FloatArray(n) { rank(st[p[it]], .3f, .011f) }, false, 6 * k, false)
            o.add(Line(ease(FloatArray(n) { ox[p[it]] }, false, sm), ease(FloatArray(n) { oy[p[it]] }, false, sm), FloatArray(n) { z[p[it]] }, d, FloatArray(n), ease(FloatArray(n) { 1 - calmLight[p[it]].coerceIn(0f, 1f) }, false, 8 * k, false), false, false, false, true, 16 * k)) } }
    private fun mark(i: Int, used: BooleanArray, st: FloatArray, dir: FloatArray) { for (v in -1..1) for (u in -1..1) { val j = i + v * w + u; if (j >= 0 && j < st.size && st[j] > 0 && abs(cos(dir[j] - dir[i])) > .7f) used[j] = true } }
    /** Pixels do corpo a mais de r px de qualquer contorno. */
    private fun clear(e: ByteArray, r: Int): BooleanArray { val a = IntArray(w * h) { 9999 }; Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f || e[i].toInt() != 0 || e[i + w].toInt() != 0 || e[hn + y * (w + 1) + x].toInt() != 0 || e[hn + y * (w + 1) + x + 1].toInt() != 0) a[i] = 0 }; for (x in 1 until w) { val i = y * w + x; a[i] = min(a[i], a[i - 1] + 1) }; for (x in w - 2 downTo 0) { val i = y * w + x; a[i] = min(a[i], a[i + 1] + 1) } }
        val o = BooleanArray(w * h); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (a[i] <= r) continue; var ok = true; for (j in max(-r, -y)..min(r, h - 1 - y)) { val q = a[i + j * w]; if (q * q + j * j <= r * r) { ok = false; break } }; o[i] = ok } }; return o }

    private fun noise(t: Float, seed: Int): Float { val i = floor(t).toInt(); val f = t - i; fun r(j: Int): Float { var q = j * 374761393 + seed * 668265263; q = (q xor (q ushr 13)) * 1274126177; return ((q xor (q ushr 16)) and 0xffff) / 32768f - 1 }; val u = f * f * (3 - 2 * f); return r(i) * (1 - u) + r(i + 1) * u }

    /** Cobertura (0 a 255) dos traços escolhidos. */
    private fun ink(l: Look, need: Float): ByteArray { val o = ByteArray(w * h); val base = 3.1f * k * l.width / 100; val pena = l.ink == Look.Ink.PENA; val lapis = l.ink == Look.Ink.LAPIS; val mid = max(zf - zn, unit * .3f)
        fun stamp(x0: Float, y0: Float, r0: Float, x1: Float, y1: Float, r1: Float, op: Float) { val m = max(r0, r1) + 1; val ax = max(0, floor(min(x0, x1) - m).toInt()); val bx = min(w - 1, ceil(max(x0, x1) + m).toInt()); val ay = max(0, floor(min(y0, y1) - m).toInt()); val by = min(h - 1, ceil(max(y0, y1) + m).toInt()); val dx = x1 - x0; val dy = y1 - y0; val q = dx * dx + dy * dy
            for (y in ay..by) for (x in ax..bx) { val px = x + .5f - x0; val py = y + .5f - y0; val t = if (q < 1e-6f) 0f else ((px * dx + py * dy) / q).coerceIn(0f, 1f); val ex = px - dx * t; val ey = py - dy * t; val r = r0 + (r1 - r0) * t; val e = max(r, .5f); val c = (e + .5f - sqrt(ex * ex + ey * ey)).coerceIn(0f, 1f) * min(1f, r * 2) * op; if (c <= 0) continue; val v = (c * 255).toInt(); val i = y * w + x; if (v > (o[i].toInt() and 255)) o[i] = v.toByte() } }
        for ((id, a) in lines.withIndex()) { val n = a.n; val len = FloatArray(n); for (i in 1 until n) len[i] = len[i - 1] + hypot(a.x[i] - a.x[i - 1], a.y[i] - a.y[i - 1])
            // a força de cada ponto neste nível de detalhe; os trechos fracos somem afinando
            val pw = FloatArray(n) { ((need + 9 - a.need[it]) / 18).coerceIn(0f, 1f) }; var i = 0; while (i < n) { if (pw[i] <= 0) { i++; continue }; var j = i; var top = 0f; while (j < n && pw[j] > 0) { top = max(top, pw[j]); j++ }; val from = i; val to = j - 1; i = j; val all = from == 0 && to == n - 1; val size = len[to] - len[from]; if (top < .5f || size < a.min * (1.35f - need * .0035f)) continue
                val loop = a.loop && all; val ta = !(loop || (from == 0 && a.joinA)); val tb = !(loop || (to == n - 1 && a.joinB)); val tip = min(size * .42f, base * (if (a.fold) 16 else 11)); val kind = if (a.fold) .52f else .7f
                fun rad(q: Int): Float { val nearer = 1 - (a.z[q] - zn) / mid; var r = base / 2 * (kind + (1.12f - kind) * a.out[q]) * (.7f + .55f * nearer.coerceIn(0f, 1f)) * (.45f + .55f * pw[q]); r *= if (pena) .62f + .95f * a.dark[q] else .85f + .3f * a.dark[q]; r *= 1 + (if (pena) .22f else .1f) * noise(len[q] / (70 * k), id); val u = len[q] - len[from]; val v = len[to] - len[q]; if (ta && u < tip) r *= sin(PI.toFloat() / 2 * (.12f + .88f * u / tip)); if (tb && v < tip) r *= sin(PI.toFloat() / 2 * (.12f + .88f * v / tip)); return r }
                for (rep in 0 until if (lapis) 2 else 1) { val am = if (lapis) base * (if (rep == 0) .22f else .62f) else 0f; val op = if (!lapis) 1f else if (rep == 0) .82f else .5f
                    fun ax(q: Int): Float { return a.x[q] + am * noise(len[q] / (48 * k), id * 7 + rep) }; fun ay(q: Int): Float { return a.y[q] + am * noise(len[q] / (43 * k), id * 7 + rep + 3) }
                    var px = ax(from); var py = ay(from); var pr = rad(from); var q = from; while (q < to) { val nx = min(to, q + 2); val cx = ax(nx); val cy = ay(nx); val cr = rad(nx); stamp(px, py, pr, cx, cy, cr, op); px = cx; py = cy; pr = cr; q = nx }; if (loop) stamp(px, py, pr, ax(from), ay(from), rad(from), op) } } }
        return o }
    /** Grão do papel, de 0 a 1. */
    private fun paper(x: Int, y: Int): Float { fun r(a: Int, b: Int): Float { var q = a * 374761393 + b * 668265263; q = (q xor (q ushr 13)) * 1274126177; return ((q xor (q ushr 16)) and 0xffff) / 65535f }; val t = max(1f, 1.6f * k); val fx = x / t; val fy = y / t; val i = fx.toInt(); val j = fy.toInt(); val u = fx - i; val v = fy - j; return (r(i, j) * (1 - u) + r(i + 1, j) * u) * (1 - v) + (r(i, j + 1) * (1 - u) + r(i + 1, j + 1) * u) * v }

    fun linhas(l: Look): IntArray { val m = ink(l, l.detail.coerceIn(0f, 100f)); val c = when (l.ink) { Look.Ink.LAPIS -> 0x3b3a40; Look.Ink.PENA -> 0x0c0b10; else -> 0x2a2230 }; val lapis = l.ink == Look.Ink.LAPIS; val o = IntArray(w * h)
        Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; var a = m[i].toInt() and 255; if (a == 0) continue; if (lapis) a = (a * (.72f + .45f * paper(x, y))).toInt().coerceAtMost(255); o[i] = premul((a shl 24) or c) } }; return o }

    /* ---------- manchas ---------- */
    /** Recorte do corpo com borda lisa, 0 a 255. */
    private val shape by lazy { val f = FloatArray(w * h); val b = s.box(); b.x0 = max(0, b.x0 - 4); b.y0 = max(0, b.y0 - 4); b.x1 = min(w, b.x1 + 4); b.y1 = min(h, b.y1 + 4); val t = FloatArray(w * h); val g = floatArrayOf(.3f, .23f, .12f)
        Par.rows(b.h) { yy -> val y = yy + b.y0; for (x in b.x0 until b.x1) { var a = 0f; for (j in -2..2) { val p = x + j; if (p in 0 until w && z[y * w + p] > 0) a += g[abs(j)] }; t[y * w + x] = a } }
        Par.rows(b.h) { yy -> val y = yy + b.y0; for (x in b.x0 until b.x1) { var a = 0f; for (j in -2..2) { val p = y + j; if (p in 0 until h) a += t[p * w + x] * g[abs(j)] }; f[y * w + x] = a } }
        ByteArray(w * h) { (((f[it] - .5f) * 2.2f + .5f).coerceIn(0f, 1f) * 255).toInt().toByte() } }

    fun base(l: Look): IntArray { val o = IntArray(w * h); val m = shape; val flat = l.ink != Look.Ink.LIMPA; Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; val a = m[i].toInt() and 255; if (a == 0) continue; val c = if (flat) 0xffffff else local(i); o[i] = premul((a shl 24) or (c and 0xffffff)) } }; return o }
    /** Cor própria clareada, para receber sombra por cima. */
    private fun local(i: Int): Int { var j = i; if (z[i] == 0f) { j = -1; val y = i / w; val x = i % w; for (r in 1..3) { for (v in -r..r) for (u in -r..r) if (j < 0 && x + u in 0 until w && y + v in 0 until h && z[i + v * w + u] > 0) j = i + v * w + u; if (j >= 0) break } }; if (j < 0) return 0xf7e8da; val c = s.tint[j]; if (c and 0xffffff == 0xffffff) return 0xf7e8da; fun q(v: Int): Int { return (v + (255 - v) * .28f).toInt() }; return argb(255, q(c shr 16 and 255), q(c shr 8 and 255), q(c and 255)) }

    /** Onde a luz fica abaixo do corte t: 0 a 1, com borda lisa e sem ilhas pequenas. */
    private fun under(f: FloatArray, t: Float, small: Int): FloatArray { val dark = BooleanArray(w * h) { z[it] > 0 && f[it] < t }; tidy(dark, small); val o = FloatArray(w * h)
        Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f) continue; fun at(j: Int, ok: Boolean): Float { return if (ok && z[j] > 0) f[j] else f[i] }; val gx = at(i + 1, x < w - 1) - at(i - 1, x > 0); val gy = at(i + w, y < h - 1) - at(i - w, y > 0); val g = max(sqrt(gx * gx + gy * gy) / 2, .0015f); val c = ((t - f[i]) / g + .5f).coerceIn(0f, 1f); o[i] = if (dark[i]) max(c, .5f) else min(c, .5f); if (dark[i] != (f[i] < t)) o[i] = if (dark[i]) 1f else 0f } }; return o }
    /** Junta ao redor as manchas e os furos menores que n pixels. */
    private fun tidy(m: BooleanArray, n: Int) { val seen = BooleanArray(w * h); var q = IntArray(4096); for (i0 in m.indices) { if (seen[i0] || z[i0] == 0f) continue; val v = m[i0]; var a = 0; var b = 0; q[b++] = i0; seen[i0] = true; while (a < b) { val i = q[a++]; val x = i % w; for (d in 0 until 4) { val j = when (d) { 0 -> if (x > 0) i - 1 else -1; 1 -> if (x < w - 1) i + 1 else -1; 2 -> i - w; else -> i + w }; if (j < 0 || j >= m.size || seen[j] || z[j] == 0f || m[j] != v) continue; seen[j] = true; if (b == q.size) q = q.copyOf(b * 2); q[b++] = j } }; if (b < n) for (p in 0 until b) m[q[p]] = !v } }

    fun sombras(l: Look): IntArray { val o = IntArray(w * h); if (l.shade <= 0) return o; val f = calmLight; val m = shape; val st = l.shade / 100; val small = (260 * k * k).toInt().coerceAtLeast(12)
        if (l.tones <= 1) { Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f) continue; val d = (1 - (f[i] / .82f).coerceIn(0f, 1f)).pow(1.15f); val a = (d * st * .92f * (m[i].toInt() and 255)).toInt(); if (a > 0) o[i] = premul((a shl 24) or if (l.ink == Look.Ink.LIMPA) 0x6d5a78 else 0x3b3a40) } }; edge(o); return o }
        val cuts = when (l.tones) { 2 -> floatArrayOf(.26f); 3 -> floatArrayOf(.46f, .1f); else -> floatArrayOf(.62f, .34f, .07f) }; val us = cuts.map { under(f, it, small) }
        when (l.ink) {
            Look.Ink.LIMPA -> { val col = when (l.tones) { 2 -> intArrayOf(0xb49cba); 3 -> intArrayOf(0xd9bfc8, 0x9c86ad); else -> intArrayOf(0xeed6d2, 0xc0a5ba, 0x8d79a3) }; Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f || us[0][i] == 0f) continue; var c = 0; for (q in us.indices) { val a = (us[q][i] * 255).toInt(); if (a > 0) c = lerpC(c, col[q] or -0x1000000, a) }; o[i] = scale(scale(c, (st * 255 * 1.15f).toInt().coerceAtMost(255)), m[i].toInt() and 255) } } }
            // pena: a massa mais escura vira preto e a passagem é feita de linhas que afinam até sumir
            Look.Ink.PENA -> hatch(o, f, m) { v, _ -> val e = .36f + .12f * (l.tones - 2); val d = ((e - v) / e).coerceIn(0f, 1f); if (v < .015f) 1f else if (d <= 0) 0f else (.1f + .62f * d) * st }.also { val core = under(f, .02f, small * 2); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (core[i] > 0) { val a = (core[i] * st * (m[i].toInt() and 255)).toInt(); o[i] = over(o[i], premul((a shl 24) or 0x0c0b10)) } } } }
            // lápis: um véu leve de grafite e riscos soltos por cima, cruzados na parte mais escura
            else -> Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f || us[0][i] == 0f) continue; var a = us[0][i] * .13f * (.5f + paper(x, y)); for (q in us.indices) { val c = us[q][i]; if (c > 0) a = 1 - (1 - a) * (1 - c * pencil(x, y, q)) }; val v = (a * st * (m[i].toInt() and 255)).toInt(); if (v > 0) o[i] = premul((v shl 24) or 0x45434c) } } }
        edge(o); return o }
    /** Leva a mancha até debaixo do contorno, para não sobrar um fio claro entre a cor e a linha. */
    private fun edge(o: IntArray) { val m = shape; val b = s.box(); for (y in max(1, b.y0 - 2) until min(h - 1, b.y1 + 2)) for (x in max(1, b.x0 - 2) until min(w - 1, b.x1 + 2)) { val i = y * w + x; if (z[i] > 0 || m[i].toInt() == 0) continue; for (j in intArrayOf(i - 1, i + 1, i - w, i + w)) if (z[j] > 0) { val c = unpremul(o[j]); val a = (c ushr 24) * (m[i].toInt() and 255) / max(1, m[j].toInt() and 255); o[i] = premul((min(255, a) shl 24) or (c and 0xffffff)); break } } }
    private fun hatch(o: IntArray, f: FloatArray, m: ByteArray, thick: (Float, Int) -> Float) { val gap = 7.5f * k; Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (z[i] == 0f) continue; val t = thick(f[i], i); if (t <= 0) continue; val u = (x * .5f + y * .866f) / gap + .22f * noise((x * .866f - y * .5f) / (60 * k), 5); val d = abs(u - floor(u) - .5f) * gap; val r = t * gap / 2; val a = ((r + .5f - d).coerceIn(0f, 1f) * min(1f, r * 2) * (m[i].toInt() and 255)).toInt(); if (a > 0) o[i] = premul((a shl 24) or 0x0c0b10) } } }
    /** Riscos de lápis: cada um com a sua força e grossura, com falhas do papel. q: cada tom risca numa direção. */
    private fun pencil(x: Int, y: Int, q: Int): Float { val g = 6.4f * k; val t = floatArrayOf(.72f, .5f, -.62f)[q % 3]; val ca = cos(t); val sa = sin(t); val along = x * ca - y * sa; val u = (x * sa + y * ca) / g + .5f * noise(along / (150 * k), 11 + q); val id = floor(u); val f = abs(u - id - .5f) * g; val press = .55f + .45f * noise(along / (55 * k) + id * 17.3f, 23 + q); val r = g * (.16f + .14f * press); return ((r + .5f - f).coerceIn(0f, 1f) * (.25f + .55f * press) * (.5f + .7f * paper(x, y))).coerceIn(0f, 1f) }

    /** Perspectiva aérea: o que está longe perde força e puxa para o azul claro. Fica por cima das linhas. */
    fun longe(l: Look): IntArray { val o = IntArray(w * h); if (l.depth <= 0) return o; val b = s.box(); val r = ceil(3.4f * k * max(1f, l.width / 100)).toInt(); val range = max(zf - zn, unit * .22f); val d = calm(z.copyOf(), 2, unit * .004f); val st = l.depth / 100 * .95f; val m = shape
        Par.rows(h) { y -> if (y >= b.y0 - r && y < b.y1 + r) for (x in max(0, b.x0 - r) until min(w, b.x1 + r)) { val i = y * w + x; var v = d[i]; if (v == 0f) { var best = Int.MAX_VALUE; for (q in max(-r, -y)..min(r, h - 1 - y)) for (p in max(-r, -x)..min(r, w - 1 - x)) { val j = i + q * w + p; val e = q * q + p * p; if (e < best && e <= r * r && d[j] > 0) { best = e; v = d[j] } }; if (v == 0f) continue }
            val t = ((v - zn) / range).coerceIn(0f, 1f); val a = (t * t * (3 - 2 * t) * .3f + t * .7f) * st * 255; o[i] = premul((a.toInt() shl 24) or 0xdce9f5) } }; return o }

    /* ---------- perspectiva ---------- */
    /** Desenha retas 3D. O que passa atrás do corpo não aparece por cima dele. */
    private inner class Pen3(val o: IntArray) { val v = s.view.v; val p0 = s.view.p[0]; val p5 = s.view.p[5]
        fun cam(a: FloatArray) = FloatArray(3) { v[it] * a[0] + v[4 + it] * a[1] + v[8 + it] * a[2] + v[12 + it] }
        fun px(c: FloatArray) = floatArrayOf((c[0] / -c[2] * p0 / 2 + .5f) * w, (.5f - c[1] / -c[2] * p5 / 2) * h, -c[2])
        /** at: opacidade pelo caminho (0 a 1), em metros de verdade. */
        fun line(a: FloatArray, b: FloatArray, wide: Float, col: Int, op: Float, back: Float, at: ((Float) -> Float)? = null) { var p = cam(a); var q = cam(b); val near = zn * .12f; if (p[2] > -near && q[2] > -near) return; var ta = 0f; var tb = 1f; if (p[2] > -near) { ta = (-near - p[2]) / (q[2] - p[2]); p = FloatArray(3) { p[it] + (q[it] - p[it]) * ta } } else if (q[2] > -near) { tb = (-near - p[2]) / (q[2] - p[2]); q = FloatArray(3) { p[it] + (q[it] - p[it]) * tb } }
            val s0 = px(p); val s1 = px(q); flat(s0[0], s0[1], s1[0], s1[1], wide, col) { t, i -> val iz = (1 - t) / s0[2] + t / s1[2]; val dz = 1 / iz; val real = ta + (tb - ta) * (t / s1[2]) * dz; var f = op; if (at != null) f *= at(real); if (z[i] > 0 && dz > z[i] + unit * .004f) f *= back else if (z[i] > 0) f *= .5f; f } }
        /** Reta na tela, cada pixel uma vez só. */
        fun flat(x0: Float, y0: Float, x1: Float, y1: Float, wide: Float, col: Int, op: (Float, Int) -> Float) { val dx = x1 - x0; val dy = y1 - y0; val l2 = dx * dx + dy * dy; if (l2 < 1e-6f || !l2.isFinite()) return; val l = sqrt(l2); val r = wide / 2; val m = r + 1; val tall = abs(dy) > abs(dx); val a0 = if (tall) min(y0, y1) else min(x0, x1); val a1 = if (tall) max(y0, y1) else max(x0, x1); val lim = if (tall) h else w; val other = if (tall) w else h; val spread = m * l / (if (tall) abs(dy) else abs(dx))
            for (u in max(0, floor(a0 - m).toInt())..min(lim - 1, ceil(a1 + m).toInt())) { val t0 = if (tall) (u + .5f - y0) / dy else (u + .5f - x0) / dx; val c = if (tall) x0 + dx * t0 else y0 + dy * t0; for (e in max(0, floor(c - spread).toInt())..min(other - 1, ceil(c + spread).toInt())) { val x = if (tall) e else u; val y = if (tall) u else e; val ex = x + .5f - x0; val ey = y + .5f - y0; val t = (ex * dx + ey * dy) / l2; if (t < 0 || t > 1) continue; val d = abs(ex * dy - ey * dx) / l; val cov = (max(r, .5f) + .5f - d).coerceIn(0f, 1f) * min(1f, r * 2); if (cov <= 0) continue; val i = y * w + x; val g = (cov * op(t, i) * 255).toInt(); if (g > 0) o[i] = over(o[i], premul((min(255, g) shl 24) or col)) } } }
    }
    fun persp(l: Look): IntArray { val o = IntArray(w * h); val p = Pen3(o); val vn = vanish(s.view, w, h); val lo = s.lo; val hi = s.hi; val tall = max(hi[1] - lo[1], max(hi[0] - lo[0], hi[2] - lo[2])); val cx = (lo[0] + hi[0]) / 2; val cz = (lo[2] + hi[2]) / 2
        if (l.grid) { val cell = tall / 7; val n = 14; val r = cell * n; val gx = floor(cx / cell) * cell; val gz = floor(cz / cell) * cell
            for (i in -n..n) for (ax in 0..1) { val f = i * cell; val main = i % 7 == 0; val a = if (ax == 0) floatArrayOf(gx + f, lo[1], gz - r) else floatArrayOf(gx - r, lo[1], gz + f); val b = if (ax == 0) floatArrayOf(gx + f, lo[1], gz + r) else floatArrayOf(gx + r, lo[1], gz + f); p.line(a, b, (if (main) 1.9f else 1.2f) * k, 0x5f8aa6, if (main) .75f else .5f, 0f) { t -> val q = (t * 2 - 1) * r; (1 - sqrt(q * q + f * f) / r).coerceIn(0f, 1f).let { it * (2 - it) } } } }
        if (l.box) { val c = Array(8) { floatArrayOf(if (it and 1 == 0) lo[0] else hi[0], if (it and 2 == 0) lo[1] else hi[1], if (it and 4 == 0) lo[2] else hi[2]) }; val col = intArrayOf(0xc8553d, 0x4f8f4a, 0x3d6fc8)
            for (ax in 0..2) { val g = vn.all.first { it.axis == ax }; for (i in 0 until 8) if (i shr ax and 1 == 0) { val a = c[i]; val b = c[i or (1 shl ax)]; p.line(a, b, 2.4f * k, col[ax], .95f, 0f); if (!l.horizon) continue
                // a mesma aresta continua até o ponto de fuga
                val s0 = p.px(p.cam(a)); val s1 = p.px(p.cam(b)); val e = if (g.far) hypot(w.toFloat(), h.toFloat()).let { floatArrayOf(s1[0] + g.dx * it, s1[1] + g.dy * it) } else floatArrayOf(g.x, g.y); val from = if (g.far) s1 else if (hypot(s0[0] - g.x, s0[1] - g.y) < hypot(s1[0] - g.x, s1[1] - g.y)) s0 else s1; if (g.far) continue; clip(from[0], from[1], e[0], e[1])?.let { q -> p.flat(q[0], q[1], q[2], q[3], 1.3f * k, col[ax]) { _, j -> if (z[j] > 0) 0f else .5f } } } } }
        if (l.horizon) { p.flat(0f, vn.left, w.toFloat(), vn.right, 2.6f * k, 0x6b4fa3) { _, j -> if (z[j] > 0) 0f else .85f }; for (g in vn.points) for (q in 0 until 2) { val r = (if (q == 0) 13 else 6) * k; if (g.x in -r..w + r && g.y in -r..h + r) { val n = 40; for (i in 0 until n) { val a = i * 2 * PI.toFloat() / n; val b = (i + 1) * 2 * PI.toFloat() / n; p.flat(g.x + r * cos(a), g.y + r * sin(a), g.x + r * cos(b), g.y + r * sin(b), 2.2f * k, 0x6b4fa3) { _, _ -> .9f } } } } }
        return o }
    /** Corta a reta pela moldura da imagem. */
    private fun clip(x0: Float, y0: Float, x1: Float, y1: Float): FloatArray? { var a = 0f; var b = 1f; val dx = x1 - x0; val dy = y1 - y0; for (q in 0 until 4) { val p = when (q) { 0 -> -dx; 1 -> dx; 2 -> -dy; else -> dy }; val r = when (q) { 0 -> x0 + 9; 1 -> w + 9 - x0; 2 -> y0 + 9; else -> h + 9 - y0 }; if (p == 0f) { if (r < 0) return null } else { val t = r / p; if (p < 0) a = max(a, t) else b = min(b, t) } }; return if (a >= b) null else floatArrayOf(x0 + dx * a, y0 + dy * a, x0 + dx * b, y0 + dy * b) }
    /** Fatias na superfície: onde o plano de cada corte passa pelo corpo. */
    private fun rings(o: IntArray) { val v = s.view.v; val iv = FloatArray(9) { v[it / 3 * 4 + it % 3] }; val qx = 2 / (s.view.p[0] * w); val qy = 2 / (s.view.p[5] * h); val tall = s.hi[1] - s.lo[1]
        val cs = if (s.cuts.isNotEmpty()) s.cuts else List(13) { Cut(floatArrayOf(0f, s.lo[1] + tall * (it + 1) / 14, 0f), floatArrayOf(0f, 1f, 0f), 99f) }; val a = ByteArray(w * h)
        for (c in cs) { val n = FloatArray(3) { v[it] * c.n[0] + v[4 + it] * c.n[1] + v[8 + it] * c.n[2] }; val m = FloatArray(3) { v[it] * c.c[0] + v[4 + it] * c.c[1] + v[8 + it] * c.c[2] + v[12 + it] }; val off = n[0] * m[0] + n[1] * m[1] + n[2] * m[2]; val r2 = c.r * c.r
            fun f(i: Int): Float { val d = z[i]; if (d == 0f) return Float.NaN; val x = (i % w + .5f - w / 2f) * qx * d; val y = -(i / w + .5f - h / 2f) * qy * d; val e = (x - m[0]) * (x - m[0]) + (y - m[1]) * (y - m[1]) + (-d - m[2]) * (-d - m[2]); return if (e > r2) Float.NaN else n[0] * x + n[1] * y - n[2] * d - off }
            // distância até o plano dividida por quanto ela muda por pixel: dá a distância na tela
            val b = s.box(); Par.rows(max(0, b.h - 1)) { yy -> val y = yy + b.y0; for (x in b.x0 until b.x1 - 1) { val i = y * w + x; val t = f(i); if (t.isNaN()) continue; val gx = f(i + 1) - t; val gy = f(i + w) - t; val g = sqrt(gx * gx + gy * gy); if (g.isNaN() || g < 1e-7f || g > unit * .03f) continue; val q = (1.15f * k + .5f - abs(t) / g).coerceIn(0f, 1f); val e = (q * 200).toInt(); if (e > (a[i].toInt() and 255)) a[i] = e.toByte() } } }
        for (i in a.indices) { val e = a[i].toInt() and 255; if (e > 0) o[i] = over(o[i], premul((e shl 24) or 0xd0722a)) } }

    /* ---------- montagem ---------- */
    fun make(p: Part, l: Look) = Sheet(p, when (p) { Part.PERSP -> persp(l); Part.SECAO -> IntArray(w * h).also { if (l.rings) rings(it) }; Part.BASE -> base(l); Part.SOMBRA -> sombras(l); Part.LINHA -> linhas(l); Part.LONGE -> longe(l) }, if (p == Part.SOMBRA && l.ink == Look.Ink.LIMPA) Mode.MULTIPLY else Mode.NORMAL)

    companion object {
        /** Horizonte e pontos de fuga da câmera, em px. O horizonte é onde ficam todas as direções paralelas ao chão. */
        fun vanish(view: Cam3.View, w: Int, h: Int): Vanish { val v = view.v; val p0 = view.p[0]; val p5 = view.p[5]; val big = 40f * hypot(w.toFloat(), h.toFloat())
            fun hor(x: Float): Float { val rx = (2 * x / w - 1) / p0; val up = v[5].let { if (abs(it) < 1e-5f) (if (it < 0) -1e-5f else 1e-5f) else it }; return (.5f - (v[6] - v[4] * rx) / up * p5 / 2) * h }
            return Vanish(hor(0f), hor(w.toFloat()), List(3) { a -> val x = v[a * 4]; val y = v[a * 4 + 1]; val d = v[a * 4 + 2]; val sx = x * p0 * w; val sy = -y * p5 * h; val l = hypot(sx, sy).coerceAtLeast(1e-9f); val u = if (abs(d) < 1e-7f) Float.MAX_VALUE else (x / -d * p0 / 2 + .5f) * w; val t = if (abs(d) < 1e-7f) Float.MAX_VALUE else (.5f - y / -d * p5 / 2) * h; val far = abs(d) < 1e-7f || hypot(u - w / 2f, t - h / 2f) > big; Fuga(a, if (far) 0f else u, if (far) 0f else t, far, sx / l, sy / l) }) }
        /** Fatias dos membros, do tronco e da cabeça na pose. */
        fun cuts(k: Fk): List<Cut> { val o = ArrayList<Cut>(); val r = k.rest; val tall = r.top - r.floor
            fun limb(a: Int, b: Int, ts: FloatArray, rad: Float) { val p = k.at(a); val q = k.at(b); val n = V3.norm(V3.sub(q, p)); for (t in ts) o.add(Cut(FloatArray(3) { p[it] + (q[it] - p[it]) * t }, n, rad * tall)) }
            for (s in 0..1) { val b = Bones.of(s); limb(b + Bones.UA1, b + Bones.LA1, floatArrayOf(.4f, .75f), .055f); limb(b + Bones.LA1, b + Bones.HAND, floatArrayOf(.15f, .5f, .88f), .04f); limb(b + Bones.UL1, b + Bones.LL1, floatArrayOf(.3f, .6f, .88f), .085f); limb(b + Bones.LL1, b + Bones.FOOT, floatArrayOf(.25f, .58f, .9f), .06f) }
            limb(0, Bones.CHEST, floatArrayOf(.12f, .5f, .9f), .16f); limb(6, 9, floatArrayOf(.45f), .06f); return o }
    }
}

/** O desenho montado como documento do app: uma camada por parte. Trocar um ajuste refaz só o que depende dele. */
class ArtDoc(val art: Art2D) {
    private val w = art.s.w; private val h = art.s.h; val hidden = HashSet<Art2D.Part>(); private val made = HashMap<Art2D.Part, String>()
    private class Slot(val px: Tiles, val mode: Mode); private val slots = HashMap<Art2D.Part, Slot>()
    private fun key(p: Art2D.Part, l: Look) = when (p) { Art2D.Part.BASE -> "${l.ink}"; Art2D.Part.SOMBRA -> "${l.ink} ${l.tones} ${l.shade}"; Art2D.Part.PERSP -> "${l.horizon} ${l.grid} ${l.box}"; Art2D.Part.SECAO -> "${l.rings}"; Art2D.Part.LINHA -> "${l.ink} ${l.detail} ${l.width}"; Art2D.Part.LONGE -> "${l.depth} ${l.width}" }
    fun set(l: Look) { for (p in Art2D.Part.values()) { val k = key(p, l); if (made[p] == k) continue; val s = art.make(p, l); slots[p] = Slot(Tiles(w, h).also { it.setFlat(s.px) }, s.mode); made[p] = k } }
    fun empty(p: Art2D.Part) = slots[p]?.px?.t?.all { it == null } ?: true
    /** Documento comum, com papel branco. blank: acrescenta em cima uma camada vazia, já escolhida, para desenhar. */
    fun doc(blank: Boolean): Doc { val d = Doc(w, h); d.paper = -1; for (p in Art2D.Part.values()) { if (empty(p)) continue; val q = slots[p]!!; val l = d.newLayer(Kind.PAINT, p.label); l.px = q.px.copy(); l.mode = q.mode; l.visible = p !in hidden; d.root.add(l) }; if (blank || d.root.isEmpty()) d.root.add(d.newLayer(Kind.PAINT, "Camada 1")); d.active = d.root.last().id; return d }
}
