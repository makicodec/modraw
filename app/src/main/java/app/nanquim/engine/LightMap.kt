package app.nanquim.engine

import kotlin.math.*

/** O que o guia de luz marca no desenho. */
enum class Spot(val label: String) { LUZ("Luz"), SOMBRA("Sombra"), MEIO("Meio-tom"), OLHO("Contraste") }
/** Um ponto achado: x e y de 0 a 1 na medida do desenho; l = claridade (L*) ali. */
class SpotAt(val kind: Spot, val x: Float, val y: Float, val l: Float)
/** Luz posta pela pessoa e a esfera que ela ilumina, de 0 a 1 na medida do desenho. z: 1 na frente do papel, 0 de lado, -1 atrás. */
class Glow(var x: Float, var y: Float, var bx: Float, var by: Float, var z: Int = 1)

/** Resultado da leitura. dx e dy apontam para onde está a luz (y para baixo); os dois em zero com front = luz de frente. */
class LightRead(val state: State, val spots: List<SpotAt> = listOf(), val dx: Float = 0f, val dy: Float = 0f, val front: Boolean = false, val cx: Float = .5f, val cy: Float = .5f) {
    /** VAZIO: nada pintado, ou só linhas. LISO: pintado, mas quase sem claro e escuro. */
    enum class State { VAZIO, LISO, OK }
    val aimed get() = dx != 0f || dy != 0f
    fun of(k: Spot) = spots.firstOrNull { it.kind == k }
    fun words() = when { front -> "de frente"; !aimed -> null; else -> LightMap.words(dx, dy) }
}

/**
 * Acha luz, sombra e direção da luz numa versão pequena do desenho (lado maior perto de 200). Não desenha nada e não muda nada.
 * Linhas finas não contam como sombra: o que interessa são as massas. Fundo liso que encosta na borda (o papel) fica de fora.
 */
object LightMap {
    private val LIN = FloatArray(256) { val c = it / 255.0; (if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)).toFloat() }
    /** px = cores com alfa pré-multiplicado; paper = cor do papel, 0 se for transparente. */
    fun read(px: IntArray, w: Int, h: Int, paper: Int = -1): LightRead {
        val n = w * h; if (n < 64) return LightRead(LightRead.State.VAZIO)
        val bg = if (paper ushr 24 == 0) -1 else paper; val c = IntArray(n) { if (px[it] ushr 24 == 255) px[it] else over(bg, px[it]) }
        val back = backdrop(c, w, h); var m = BooleanArray(n) { !back[it] }; if (back.any { it }) m = shrink(m, w, h)
        val area = m.count { it }; if (area < maxOf(40, n / 250)) return LightRead(LightRead.State.VAZIO)
        val raw = FloatArray(n) { val k = c[it]; Values.star((LIN[k shr 16 and 255] * .2126f + LIN[k shr 8 and 255] * .7152f + LIN[k and 255] * .0722f).toDouble()).toFloat() }
        val s = soft(soft(edge(edge(raw, m, w, h, 2, true), m, w, h, 2, false), m, w, h), m, w, h)
        val hist = IntArray(201); for (i in 0 until n) if (m[i]) hist[(s[i] * 2).roundToInt().coerceIn(0, 200)]++
        fun pct(q: Float): Float { var a = 0; val t = area * q; for (i in 0..200) { a += hist[i]; if (a > t) return i / 2f }; return 100f }
        val lo = pct(.005f); val hi = pct(.995f); val span = hi - lo; val mid = pct(.5f)
        // sobras de linhas que se cruzam não bastam: o claro e o escuro precisam ocupar algum espaço
        if (span < 12f || (0..200).sumOf { if (abs(it / 2f - mid) > 6) hist[it] else 0 } < area * .03f) return LightRead(LightRead.State.LISO)
        val out = ArrayList<SpotAt>(); fun put(k: Spot, i: Int) { out.add(SpotAt(k, (i % w + .5f) / w, (i / w + .5f) / h, s[i])) }
        val band = maxOf(2f, span * .06f); val top = core(BooleanArray(n) { m[it] && s[it] >= hi - band }, w, h).first; put(Spot.LUZ, top); put(Spot.SOMBRA, core(BooleanArray(n) { m[it] && s[it] <= lo + band }, w, h).first)
        // meio-tom: o valor mais comum entre os dois, se ocupar espaço de verdade
        val a = ((lo + span * .25f) * 2).toInt(); val b = ((lo + span * .75f) * 2).toInt(); var best = -1; var bn = 0; for (i in a..b) { var q = 0; for (j in i - 6..i + 6) q += hist.getOrElse(j) { 0 }; if (q > bn) { bn = q; best = i } }
        if (best >= 0) { val (i, z) = core(BooleanArray(n) { m[it] && abs(s[it] - best / 2f) <= maxOf(3f, span * .08f) }, w, h); if (z > area * .03f) put(Spot.MEIO, i) }
        // contraste: maior diferença entre vizinhos, sem contar o recorte contra o papel
        val d = FloatArray(n); val mx = edge(s, m, w, h, 3, true); val mn = edge(s, m, w, h, 3, false); for (i in 0 until n) if (m[i]) d[i] = mx[i] - mn[i]
        val wide = soft(soft(soft(d, m, w, h, 2), m, w, h, 2), m, w, h, 2); var top2 = 0f; for (i in 0 until n) if (m[i]) top2 = maxOf(top2, wide[i])
        if (top2 > 0) { val e = core(BooleanArray(n) { m[it] && wide[it] >= top2 * .9f }, w, h).first; var f = e; for (y in maxOf(0, e / w - 4)..minOf(h - 1, e / w + 4)) for (x in maxOf(0, e % w - 4)..minOf(w - 1, e % w + 4)) if (m[y * w + x] && d[y * w + x] > d[f] + .5f) f = y * w + x; if (d[f] >= maxOf(10f, span * .3f)) put(Spot.OLHO, f) }
        return aim(s, m, w, h, area, out)
    }

    /** Direção: para que lado a claridade cresce em cada forma. Formas que discordam se anulam, e aí nada é afirmado. */
    private fun aim(s: FloatArray, m: BooleanArray, w: Int, h: Int, area: Int, out: List<SpotAt>): LightRead {
        var vx = 0.0; var vy = 0.0; var tot = 0.0; var front = 0.0; var gx = 0.0; var gy = 0.0; val (lab, size) = parts(m, w, h)
        for (k in size.indices) { val a = size[k]; if (a < area * .04f) continue
            var mx = 0.0; var my = 0.0; var ms = 0.0; for (i in s.indices) if (lab[i] == k) { mx += i % w; my += i / w; ms += s[i] }; mx /= a; my /= a; ms /= a; gx += mx * a; gy += my * a; tot += a
            var xx = 0.0; var xy = 0.0; var yy = 0.0; var xs = 0.0; var ys = 0.0; var ss = 0.0; for (i in s.indices) if (lab[i] == k) { val x = i % w - mx; val y = i / w - my; val v = s[i] - ms; xx += x * x; xy += x * y; yy += y * y; xs += x * v; ys += y * v; ss += v * v }
            if (ss / a < 6) continue; xx /= a; xy /= a; yy /= a; xs /= a; ys /= a; val sd = sqrt(ss / a)
            // tira o efeito da forma comprida: raiz inversa da matriz de espalhamento
            val q = sqrt(maxOf(1e-6, xx * yy - xy * xy)); val t = sqrt(xx + yy + 2 * q); val ra = (xx + q) / t; val rb = xy / t; val rc = (yy + q) / t; val det = ra * rc - rb * rb; if (det < 1e-6) continue
            val ux = (rc * xs - rb * ys) / det; val uy = (ra * ys - rb * xs) / det; val r = hypot(ux, uy) / sd; val lr = hypot(xs, ys)
            if (r > .3) { val px = ux / hypot(ux, uy) + xs / lr; val py = uy / hypot(ux, uy) + ys / lr; val l = maxOf(1e-6, hypot(px, py)); vx += px / l * a * r; vy += py / l * a * r }
            // luz de frente: clara no meio e escura em toda a volta
            var rs = 0.0; var rr = 0.0; var rm = 0.0; for (i in s.indices) if (lab[i] == k) rm += far(i % w - mx, i / w - my, ra, rb, rc, det); rm /= a
            for (i in s.indices) if (lab[i] == k) { val z = far(i % w - mx, i / w - my, ra, rb, rc, det) - rm; rs += z * (s[i] - ms); rr += z * z }
            if (r < .3 && rr > 0) front += a * -rs / sqrt(rr * ss) }
        if (tot == 0.0) return LightRead(LightRead.State.OK, out); val cx = ((gx / tot + .5) / w).toFloat(); val cy = ((gy / tot + .5) / h).toFloat(); val l = hypot(vx, vy)
        return if (l / tot >= .36) LightRead(LightRead.State.OK, out, (vx / l).toFloat(), (vy / l).toFloat(), false, cx, cy) else LightRead(LightRead.State.OK, out, 0f, 0f, front / tot > .6, cx, cy)
    }
    private fun far(x: Double, y: Double, ra: Double, rb: Double, rc: Double, det: Double): Double { val u = (rc * x - rb * y) / det; val v = (ra * y - rb * x) / det; return u * u + v * v }

    /** Papel ou fundo liso: a cor que domina a borda, seguida de fora para dentro. Vazio se a borda não tem cor dominante. */
    private fun backdrop(c: IntArray, w: Int, h: Int): BooleanArray {
        val o = BooleanArray(c.size); val rim = ArrayList<Int>(); for (x in 0 until w) { rim.add(x); rim.add((h - 1) * w + x) }; for (y in 1 until h - 1) { rim.add(y * w); rim.add(y * w + w - 1) }
        val g = rim.groupBy { c[it] shr 3 and 0x1f1f1f }.maxByOrNull { it.value.size }!!.value
        fun mean(k: Int): Int { return g.sumOf { c[it] shr k and 255 } / g.size }
        val r = mean(16); val e = mean(8); val b = mean(0)
        fun same(i: Int) = abs((c[i] shr 16 and 255) - r) <= 9 && abs((c[i] shr 8 and 255) - e) <= 9 && abs((c[i] and 255) - b) <= 9
        if (rim.count { same(it) } < rim.size * .35f) return o
        val q = IntArray(c.size); var n = 0; for (i in rim) if (!o[i] && same(i)) { o[i] = true; q[n++] = i }; var k = 0
        while (k < n) { val i = q[k++]; val x = i % w; fun go(j: Int) { if (!o[j] && same(j)) { o[j] = true; q[n++] = j } }; if (x > 0) go(i - 1); if (x < w - 1) go(i + 1); if (i >= w) go(i - w); if (i < c.size - w) go(i + w) }
        return o
    }
    private fun shrink(m: BooleanArray, w: Int, h: Int) = BooleanArray(m.size) { val x = it % w; val y = it / w; m[it] && (x == 0 || m[it - 1]) && (x == w - 1 || m[it + 1]) && (y == 0 || m[it - w]) && (y == h - 1 || m[it + w]) }
    /** Maior (ou menor) valor em volta, só dentro da figura. Maior seguido de menor apaga linhas finas e escuras. */
    private fun edge(s: FloatArray, m: BooleanArray, w: Int, h: Int, r: Int, max: Boolean) = FloatArray(s.size) { i -> if (!m[i]) 0f else { val x = i % w; val y = i / w; var v = s[i]; for (b in maxOf(0, y - r)..minOf(h - 1, y + r)) for (a in maxOf(0, x - r)..minOf(w - 1, x + r)) { val j = b * w + a; if (m[j] && (if (max) s[j] > v else s[j] < v)) v = s[j] }; v } }
    private fun soft(s: FloatArray, m: BooleanArray, w: Int, h: Int, r: Int = 1) = FloatArray(s.size) { i -> if (!m[i]) 0f else { val x = i % w; val y = i / w; var v = 0f; var n = 0; for (b in maxOf(0, y - r)..minOf(h - 1, y + r)) for (a in maxOf(0, x - r)..minOf(w - 1, x + r)) { val j = b * w + a; if (m[j]) { v += s[j]; n++ } }; v / n } }
    private fun parts(m: BooleanArray, w: Int, h: Int): Pair<IntArray, List<Int>> {
        val lab = IntArray(m.size) { -1 }; val size = ArrayList<Int>(); val q = IntArray(m.size)
        for (s in m.indices) if (m[s] && lab[s] < 0) { val id = size.size; var n = 0; var k = 0; lab[s] = id; q[n++] = s; while (k < n) { val i = q[k++]; val x = i % w; fun go(j: Int) { if (m[j] && lab[j] < 0) { lab[j] = id; q[n++] = j } }; if (x > 0) go(i - 1); if (x < w - 1) go(i + 1); if (i >= w) go(i - w); if (i < m.size - w) go(i + w) }; size.add(n) }
        return lab to size
    }
    /** O miolo da maior mancha: o ponto mais longe das bordas dela. Devolve também o tamanho da mancha. */
    private fun core(m: BooleanArray, w: Int, h: Int): Pair<Int, Int> {
        val (lab, size) = parts(m, w, h); if (size.isEmpty()) return 0 to 0; val k = size.indices.maxByOrNull { size[it] }!!; val d = FloatArray(m.size); var mx = 0f; var my = 0f
        fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) 0f else d[y * w + x]
        for (i in m.indices) if (lab[i] == k) { val x = i % w; val y = i / w; mx += x; my += y; d[i] = minOf(at(x - 1, y) + 1, at(x, y - 1) + 1, minOf(at(x - 1, y - 1), at(x + 1, y - 1)) + 1.41f) }
        for (i in m.indices.reversed()) if (lab[i] == k) { val x = i % w; val y = i / w; d[i] = minOf(d[i], minOf(at(x + 1, y) + 1, at(x, y + 1) + 1, minOf(at(x + 1, y + 1), at(x - 1, y + 1)) + 1.41f)) }
        mx /= size[k]; my /= size[k]; var b = -1; var bs = -1e9f; for (i in m.indices) if (lab[i] == k) { val s = d[i] - .05f * hypot(i % w - mx, i / w - my); if (s > bs) { bs = s; b = i } }; return b to size[k]
    }

    fun words(dx: Float, dy: Float) = when (((atan2(-dy, dx) * 180 / PI + 382.5) / 45).toInt() % 8) { 0 -> "da direita"; 1 -> "do alto, à direita"; 2 -> "do alto"; 3 -> "do alto, à esquerda"; 4 -> "da esquerda"; 5 -> "de baixo, à esquerda"; 6 -> "de baixo"; else -> "de baixo, à direita" }
    /** Ângulo entre duas direções, em graus. */
    fun gap(ax: Float, ay: Float, bx: Float, by: Float) = Math.toDegrees(acos(((ax * bx + ay * by) / maxOf(1e-6f, hypot(ax, ay) * hypot(bx, by))).coerceIn(-1f, 1f).toDouble())).toFloat()

    /** Esfera de referência de n×n, com alfa pré-multiplicado, iluminada por quem está em (x, y, z): direita, baixo, frente. */
    fun ball(n: Int, x: Float, y: Float, z: Float, v: Values? = null): IntArray { val l = maxOf(1e-6f, sqrt(x * x + y * y + z * z)); val r = n / 2f
        return IntArray(n * n) { val a = (it % n + .5f - r) / (r - .5f); val b = (it / n + .5f - r) / (r - .5f); val q = sqrt(a * a + b * b); val al = ((1 - q) * r + .5f).coerceIn(0f, 1f); if (al <= 0) return@IntArray 0
            val c = sqrt(maxOf(0f, 1 - a * a - b * b)); val d = (a * x + b * y + c * z) / l; val hz = z / l + 1; val hl = maxOf(1e-6f, sqrt(x * x / l / l + y * y / l / l + hz * hz)); val sp = maxOf(0f, (a * x / l + b * y / l + c * hz) / hl).pow(40) * .35f
            val e = .035f + .05f * maxOf(0f, -d) + .72f * maxOf(0f, d) + if (d > 0) sp else 0f; val g = ((if (e <= .0031308f) e * 12.92f else 1.055f * minOf(1f, e).pow(1 / 2.4f) - .055f) * 255).roundToInt().coerceIn(0, 255)
            val k = argb(255, g, g, g).let { o -> v?.of(o) ?: o }; premul((k and 0xffffff) or ((al * 255).roundToInt() shl 24)) } }
    /** Vetor da luz posta pela pessoa, em medida de desenho w×h. */
    fun dir(p: Glow, w: Int, h: Int): FloatArray { val x = (p.x - p.bx) * w; val y = (p.y - p.by) * h; val l = hypot(x, y); val e = when { p.z > 0 -> .7f; p.z == 0 -> .08f; else -> -.6f }; if (l < 1e-3f) return floatArrayOf(0f, 0f, 1f); val k = sqrt(1 - e * e) / l; return floatArrayOf(x * k, y * k, e) }

    fun write(l: List<Glow>) = l.joinToString("\n") { "${it.x} ${it.y} ${it.bx} ${it.by} ${it.z}" }
    fun parse(s: String): List<Glow> = s.split('\n').mapNotNull { r -> val v = r.trim().split(' ').mapNotNull { it.toFloatOrNull() }; if (v.size == 5 && v.all { it.isFinite() && abs(it) < 10 }) Glow(v[0], v[1], v[2], v[3], v[4].toInt().coerceIn(-1, 1)) else null }.take(MAX)
    const val MAX = 6
}

/** Miniatura do desenho mantida bloco a bloco, com o que a tela acabou de calcular: ler a luz não custa uma nova composição. */
class Mini(val dw: Int, val dh: Int) {
    val step: Int; init { var s = 1; while (maxOf(dw, dh) / s > 256 && s < TS) s *= 2; step = s }
    val w = (dw + step - 1) / step; val h = (dh + step - 1) / step; val px = IntArray(w * h)
    /** p = bloco de TS×TS com alfa pré-multiplicado. */
    fun put(p: IntArray, tx: Int, ty: Int) { val cw = minOf(TS, dw - tx * TS); val ch = minOf(TS, dh - ty * TS); var y = 0
        while (y < ch) { val y1 = minOf(ch, y + step); var x = 0; while (x < cw) { val x1 = minOf(cw, x + step); var ag = 0L; var rb = 0L; for (b in y until y1) { var i = b * TS + x; val e = b * TS + x1; while (i < e) { val c = p[i++]; ag += (c ushr 8 and 0xff).toLong() or ((c ushr 24).toLong() shl 32); rb += (c and 0xff).toLong() or ((c ushr 16 and 0xff).toLong() shl 32) } }
            val n = (y1 - y) * (x1 - x); val k = n / 2; px[(ty * TS + y) / step * w + (tx * TS + x) / step] = argb((((ag ushr 32) + k) / n).toInt(), (((rb ushr 32) + k) / n).toInt(), (((ag and 0xffffffffL) + k) / n).toInt(), (((rb and 0xffffffffL) + k) / n).toInt()); x = x1 }; y = y1 } }
}
