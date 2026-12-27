package app.nanquim.engine

import kotlin.math.*

object Raster {
    /** Limiar 0..1 de retícula em (u,v) medidos em células. 0 ponto, 1 linha, 2 quadrado, 3 ruído. */
    fun screen(u: Float, v: Float, shape: Int): Float {
        val a = u - floor(u) - .5f; val b = v - floor(v) - .5f
        return when (shape) {
            1 -> abs(b) * 2
            2 -> maxOf(abs(a), abs(b)).let { it * it * 4 }
            3 -> { val h = (floor(u * 4).toInt() * 374761393) xor (floor(v * 4).toInt() * 668265263); (((h xor (h ushr 13)) * 1274126177) ushr 24) / 255f }
            else -> { val d = a * a + b * b; val q = (.5f - abs(a)).let { it * it } + (.5f - abs(b)).let { it * it }; if (d <= q) (d * PI.toFloat()).coerceAtMost(.5f + (d - q) * .5f) else 1 - (q * PI.toFloat()).coerceAtMost(.5f) }
        }
    }

    /** Polígono (x,y,...) → cobertura com suavização. Regra par-ímpar; vários contornos permitidos. */
    fun poly(cont: List<FloatArray>, w: Int, h: Int, aa: Boolean = true): ByteArray {
        val o = ByteArray(w * h); val SS = if (aa) 5 else 1
        var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (p in cont) for (i in p.indices step 2) { y0 = minOf(y0, p[i + 1]); y1 = maxOf(y1, p[i + 1]) }
        if (y1 < y0) return o
        val ya = maxOf(0, floor(y0).toInt()); val yb = minOf(h, ceil(y1).toInt() + 1)
        if (yb <= ya) return o
        Par.rows(yb - ya) { r ->
            val y = ya + r; val acc = FloatArray(w + 2); val xs = ArrayList<Float>(); var any = false
            for (s in 0 until SS) {
                val fy = y + (s + .5f) / SS; xs.clear()
                for (p in cont) { val n = p.size / 2; if (n < 3) continue; var j = n - 1
                    for (i in 0 until n) { val ay = p[j * 2 + 1]; val by = p[i * 2 + 1]; if ((ay > fy) != (by > fy)) xs.add(p[j * 2] + (fy - ay) / (by - ay) * (p[i * 2] - p[j * 2])); j = i } }
                xs.sort(); var i = 0
                while (i + 1 < xs.size) {
                    val a = xs[i].coerceIn(0f, w.toFloat()); val b = xs[i + 1].coerceIn(0f, w.toFloat()); i += 2; if (b <= a) continue; any = true
                    // acumula cobertura por diferenças
                    val ia = a.toInt(); val ib = b.toInt()
                    if (ia == ib) { acc[ia] += b - a; acc[ia + 1] -= b - a } else {
                        val fa = ia + 1 - a; acc[ia] += fa; acc[ia + 1] += 1 - fa; val fb = b - ib; acc[ib] -= 1 - fb; acc[ib + 1] -= fb
                    }
                }
            }
            if (any) { var c = 0f; for (x in 0 until w) { c += acc[x]; val v = c / SS; o[y * w + x] = if (aa) c8(v * 255).toByte() else if (v >= .5f) -1 else 0 } }
        }
        return o
    }
    fun rect(x0: Float, y0: Float, x1: Float, y1: Float) = floatArrayOf(x0, y0, x1, y0, x1, y1, x0, y1)
    fun roundRect(x0: Float, y0: Float, x1: Float, y1: Float, r0: Float): FloatArray {
        val a = minOf(x0, x1); val b = maxOf(x0, x1); val c = minOf(y0, y1); val d = maxOf(y0, y1); val r = minOf(r0, (b - a) / 2, (d - c) / 2); val o = ArrayList<Float>()
        for ((q, p) in listOf(b - r to d - r, a + r to d - r, a + r to c + r, b - r to c + r).withIndex()) for (i in 0..10) { val t = (q + i / 10f) * PI.toFloat() / 2; o.add(p.first + cos(t) * r); o.add(p.second + sin(t) * r) }
        return o.toFloatArray()
    }
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): FloatArray { val n = (maxOf(rx, ry).toInt() / 2).coerceIn(24, 400); return FloatArray(n * 2) { val t = it / 2 * 2 * PI / n; if (it % 2 == 0) cx + (cos(t) * rx).toFloat() else cy + (sin(t) * ry).toFloat() } }
    fun ngon(cx: Float, cy: Float, r: Float, n: Int, rot: Float, inner: Float = 1f): FloatArray { val m = if (inner < 1f) n * 2 else n; return FloatArray(m * 2) { val k = it / 2; val t = rot + k * 2 * PI.toFloat() / m; val q = if (inner < 1f && k % 2 == 1) r * inner else r; if (it % 2 == 0) cx + cos(t) * q else cy + sin(t) * q } }

    fun combine(a: ByteArray?, b: ByteArray, op: Int): ByteArray? {   // 0 nova 1 somar 2 subtrair 3 interseção
        val r = if (op == 0) b else ByteArray(b.size) { val x = if (a == null) (if (op == 1) 0 else 255) else a[it].toInt() and 255; val y = b[it].toInt() and 255
            when (op) { 1 -> maxOf(x, y); 2 -> d255(x * (255 - y)); else -> minOf(x, y) }.toByte() }
        return if (r.all { it.toInt() == 0 }) null else r
    }

    /** Preenche pixels do Writer com cor através de uma máscara. */
    fun fill(wr: Writer, m: ByteArray, sel: ByteArray?, lockAlpha: Boolean, mode: Mode = Mode.NORMAL, op: Int = 255, col: (Int, Int) -> Int): IRect {
        val T = wr.tiles; val r = IRect()
        for (ti in T.t.indices) {
            val ox = ti % T.tw * TS; val oy = ti / T.tw * TS; var a: IntArray? = null
            for (y in 0 until minOf(TS, T.h - oy)) for (x in 0 until minOf(TS, T.w - ox)) {
                val i = (y + oy) * T.w + x + ox; var k = m[i].toInt() and 255; if (k == 0) continue
                if (sel != null) k = d255(k * (sel[i].toInt() and 255)); k = d255(k * op); if (k == 0) continue
                if (a == null) a = wr.tile(ti)
                val j = y * TS + x; val s = scale(premul(col(x + ox, y + oy)), k); val d = a[j]
                a[j] = if (lockAlpha) { val da = d ushr 24; if (da == 0) 0 else scale(Blend.px(mode, unpremul(d) or -0x1000000, s) or -0x1000000, da) } else Blend.px(mode, d, s)
            }
            if (a != null) r.add(ox, oy, ox + TS, oy + TS)
        }
        return r.clip(T.w, T.h)
    }

    private fun dist(a: Int, b: Int): Int { val x = maxOf(abs((a shr 16 and 255) - (b shr 16 and 255)), abs((a shr 8 and 255) - (b shr 8 and 255)), abs((a and 255) - (b and 255))); return maxOf(x, abs((a ushr 24) - (b ushr 24))) }

    /** Região contígua (ou global) semelhante à semente. gap fecha vãos no contorno; grow expande sob a linha. */
    fun flood(img: IntArray, w: Int, h: Int, sx: Int, sy: Int, tol: Int, gap: Int, grow: Int, contiguous: Boolean, soft: Boolean = true): ByteArray? {
        if (sx < 0 || sy < 0 || sx >= w || sy >= h) return null
        val c = img[sy * w + sx]; val wall = BooleanArray(w * h); Par.rows(h) { y -> for (x in 0 until w) wall[y * w + x] = dist(img[y * w + x], c) > tol }
        val m: BooleanArray
        if (!contiguous) m = BooleanArray(w * h) { !wall[it] } else {
            var g = gap; var w2 = wall
            if (g > 0) { w2 = grow(wall, w, h, g); if (w2[sy * w + sx]) { g = 0; w2 = wall } }
            m = span(w2, w, h, intArrayOf(sy * w + sx))
            if (g > 0) { val e = grow(m, w, h, g + 1); for (i in e.indices) m[i] = e[i] && !wall[i] }
        }
        return finish(m, w, h, grow, soft)
    }
    private fun finish(m0: BooleanArray, w: Int, h: Int, grow: Int, soft: Boolean): ByteArray {
        var m = m0
        if (grow > 0) m = grow(m, w, h, grow) else if (grow < 0) { val inv = grow(BooleanArray(m.size) { !m0[it] }, w, h, -grow); m = BooleanArray(m.size) { !inv[it] } }
        val o = ByteArray(w * h)
        Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; o[i] = if (!soft) (if (m[i]) -1 else 0) else if (m[i]) -1 else {
            var n = 0; if (x > 0 && m[i - 1]) n++; if (x < w - 1 && m[i + 1]) n++; if (y > 0 && m[i - w]) n++; if (y < h - 1 && m[i + w]) n++; (if (n >= 2) 128 else if (n == 1) 64 else 0).toByte() } } }
        return o
    }
    private fun grow(a: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val t = BooleanArray(w * h); val o = BooleanArray(w * h)
        Par.rows(h) { y -> var last = -99999; for (x in 0 until w) { if (a[y * w + x]) last = x; if (x - last <= r) t[y * w + x] = true }; last = 99999999; for (x in w - 1 downTo 0) { if (a[y * w + x]) last = x; if (last - x <= r) t[y * w + x] = true } }
        Par.rows(w) { x -> var last = -99999; for (y in 0 until h) { if (t[y * w + x]) last = y; if (y - last <= r) o[y * w + x] = true }; last = 99999999; for (y in h - 1 downTo 0) { if (t[y * w + x]) last = y; if (last - y <= r) o[y * w + x] = true } }
        return o
    }
    private fun span(wall: BooleanArray, w: Int, h: Int, seeds: IntArray): BooleanArray {
        val m = BooleanArray(w * h); var st = IntArray(4096); var n = 0
        fun push(i: Int) { if (n == st.size) st = st.copyOf(n * 2); st[n++] = i }
        for (s in seeds) if (!wall[s] && !m[s]) push(s)
        while (n > 0) {
            val i = st[--n]; if (m[i]) continue; val y = i / w; var a = i; while (a > y * w && !wall[a - 1] && !m[a - 1]) a--
            var up = false; var dn = false; var k = a
            while (k < (y + 1) * w && !wall[k] && !m[k]) {
                m[k] = true
                if (y > 0) { val f = !wall[k - w] && !m[k - w]; if (f && !up) push(k - w); up = f }
                if (y < h - 1) { val f = !wall[k + w] && !m[k + w]; if (f && !dn) push(k + w); dn = f }
                k++
            }
        }
        return m
    }
    /** "Envolver e preencher": tudo que está fechado por linhas dentro do laço. */
    fun enclose(img: IntArray, w: Int, h: Int, lasso: ByteArray, tol: Int, gap: Int, grow: Int): ByteArray? {
        // cor de fundo = a mais comum na borda do laço
        val hist = HashMap<Int, Int>(); val edge = ArrayList<Int>()
        for (y in 0 until h) for (x in 0 until w) { val i = y * w + x; if (lasso[i].toInt() == 0) continue
            if (x == 0 || y == 0 || x == w - 1 || y == h - 1 || lasso[i - 1].toInt() == 0 || lasso[i + 1].toInt() == 0 || lasso[i - w].toInt() == 0 || lasso[i + w].toInt() == 0) { edge.add(i); hist[img[i]] = (hist[img[i]] ?: 0) + 1 } }
        val bg = hist.maxByOrNull { it.value }?.key ?: return null
        val line = BooleanArray(w * h) { dist(img[it], bg) > tol }
        var wall = if (gap > 0) grow(line, w, h, gap) else line
        val out0 = span(BooleanArray(w * h) { wall[it] || lasso[it].toInt() == 0 }, w, h, edge.toIntArray())
        val out = if (gap > 0) { val e = grow(out0, w, h, gap + 1); BooleanArray(w * h) { e[it] && !line[it] } } else out0
        wall = line
        val inn = BooleanArray(w * h) { lasso[it].toInt() != 0 && !out[it] && !wall[it] }
        if (inn.none { it }) return null
        return finish(inn, w, h, grow, true)
    }

    fun feather(s: ByteArray, w: Int, h: Int, r: Int): ByteArray { val a = IntArray(w * h) { (s[it].toInt() and 255) shl 24 }; val b = Filters.gauss(a, w, h, r.toFloat()); return ByteArray(w * h) { (b[it] ushr 24).toByte() } }
    fun growSel(s: ByteArray, w: Int, h: Int, r: Int): ByteArray? { val m = BooleanArray(w * h) { (s[it].toInt() and 255) >= 128 }; val o = finish(m, w, h, r, true); return if (o.all { it.toInt() == 0 }) null else o }
    fun outlineSel(s: ByteArray, w: Int, h: Int, r: Int): ByteArray? { val a = growSel(s, w, h, r) ?: return null; val b = growSel(s, w, h, -r); return if (b == null) a else combine(a, b, 2) }

    /** Gradiente entre dois pontos. tipo: 0 linear 1 radial 2 cônico 3 refletido 4 espiral 5 quadrado */
    fun gradient(type: Int, x0: Float, y0: Float, x1: Float, y1: Float, stops: List<Pair<Float, Int>>, repeat: Boolean): (Int, Int) -> Int {
        val dx = x1 - x0; val dy = y1 - y0; val L = maxOf(1f, hypot(dx, dy)); val base = atan2(dy, dx)
        val lut = IntArray(1024) { val t = it / 1023f; val k = stops.indexOfLast { s -> s.first <= t }.coerceAtLeast(0); val a = stops[k]; val b = stops[minOf(k + 1, stops.size - 1)]
            val f = if (b.first <= a.first) 0f else ((t - a.first) / (b.first - a.first)).coerceIn(0f, 1f); unpremul(lerpC(premul(a.second), premul(b.second), (f * 255).roundToInt())) }
        return { x, y ->
            val px = x + .5f - x0; val py = y + .5f - y0
            var t = when (type) {
                1 -> hypot(px, py) / L
                2 -> { val a = (atan2(py, px) - base) / (2 * PI.toFloat()); a - floor(a) }
                3 -> abs(px * dx + py * dy) / (L * L)
                4 -> { val a = (atan2(py, px) - base) / (2 * PI.toFloat()); val q = a + hypot(px, py) / L; q - floor(q) }
                5 -> maxOf(abs(px * dx + py * dy), abs(-px * dy + py * dx)) / (L * L)
                else -> (px * dx + py * dy) / (L * L)
            }
            if (repeat) { t = abs(t) % 2f; if (t > 1) t = 2 - t }
            val hs = (x * 73856093) xor (y * 19349663)
            lut[(t.coerceIn(0f, 1f) * 1023 + (((hs xor (hs ushr 11)) and 255) / 256f - .5f) * 3).toInt().coerceIn(0, 1023)]
        }
    }

    fun sample(s: IntArray, w: Int, h: Int, fx: Float, fy: Float): Int {
        val x = floor(fx).toInt(); val y = floor(fy).toInt(); if (x < -1 || y < -1 || x >= w || y >= h) return 0
        fun g(a: Int, b: Int) = if (a < 0 || b < 0 || a >= w || b >= h) 0 else s[b * w + a]
        val a = ((fx - x) * 255).roundToInt(); val b = ((fy - y) * 255).roundToInt()
        return lerpC(lerpC(g(x, y), g(x + 1, y), a), lerpC(g(x, y + 1), g(x + 1, y + 1), a), b)
    }

    /** Homografia que leva o retângulo 0,0,w,h aos 4 cantos (x,y ×4: SE, SD, ID, IE). */
    fun homography(w: Float, h: Float, q: FloatArray): DoubleArray {
        val dx1 = (q[2] - q[4]).toDouble(); val dx2 = (q[6] - q[4]).toDouble(); val sx = (q[0] - q[2] + q[4] - q[6]).toDouble()
        val dy1 = (q[3] - q[5]).toDouble(); val dy2 = (q[7] - q[5]).toDouble(); val sy = (q[1] - q[3] + q[5] - q[7]).toDouble()
        val det = dx1 * dy2 - dx2 * dy1; val g = if (det == 0.0) 0.0 else (sx * dy2 - dx2 * sy) / det; val k = if (det == 0.0) 0.0 else (dx1 * sy - sx * dy1) / det
        return doubleArrayOf((q[2] - q[0] + g * q[2]) / w, (q[6] - q[0] + k * q[6]) / h, q[0].toDouble(), (q[3] - q[1] + g * q[3]) / w, (q[7] - q[1] + k * q[7]) / h, q[1].toDouble(), g / w, k / h, 1.0)
    }
    fun invert(m: DoubleArray): DoubleArray? {
        val a = m[4] * m[8] - m[5] * m[7]; val b = m[3] * m[8] - m[5] * m[6]; val c = m[3] * m[7] - m[4] * m[6]; val d = m[0] * a - m[1] * b + m[2] * c; if (abs(d) < 1e-12) return null
        return doubleArrayOf(a / d, (m[2] * m[7] - m[1] * m[8]) / d, (m[1] * m[5] - m[2] * m[4]) / d, -b / d, (m[0] * m[8] - m[2] * m[6]) / d, (m[2] * m[3] - m[0] * m[5]) / d, c / d, (m[1] * m[6] - m[0] * m[7]) / d, (m[0] * m[4] - m[1] * m[3]) / d)
    }
    fun warpQuad(s: IntArray, sw: Int, sh: Int, q: FloatArray, w: Int, h: Int): IntArray {
        val o = IntArray(w * h); val inv = invert(homography(sw.toFloat(), sh.toFloat(), q)) ?: return o
        val x0 = maxOf(0, floor(minOf(q[0], q[2], minOf(q[4], q[6]))).toInt() - 1); val x1 = minOf(w, ceil(maxOf(q[0], q[2], maxOf(q[4], q[6]))).toInt() + 1)
        val y0 = maxOf(0, floor(minOf(q[1], q[3], minOf(q[5], q[7]))).toInt() - 1); val y1 = minOf(h, ceil(maxOf(q[1], q[3], maxOf(q[5], q[7]))).toInt() + 1)
        if (y1 <= y0 || x1 <= x0) return o
        val area = abs((q[0] * q[3] - q[2] * q[1]) + (q[2] * q[5] - q[4] * q[3]) + (q[4] * q[7] - q[6] * q[5]) + (q[6] * q[1] - q[0] * q[7])) / 2
        val ss = ceil(sqrt(sw * sh / maxOf(1f, area))).toInt().coerceIn(1, 4)   // superamostragem ao reduzir
        val exact = ss == 1 && q[0] % 1f == 0f && q[1] % 1f == 0f && q[2] - q[0] == sw.toFloat() && q[3] == q[1] && q[6] == q[0] && q[7] - q[1] == sh.toFloat() && q[4] == q[2] && q[5] == q[7]
        Par.rows(y1 - y0) { r -> val y = y0 + r
            for (x in x0 until x1) {
                if (exact) { val u = x - q[0].toInt(); val v = y - q[1].toInt(); if (u in 0 until sw && v in 0 until sh) o[y * w + x] = s[v * sw + u]; continue }
                var a = 0; var rr = 0; var g = 0; var b = 0
                for (j in 0 until ss) for (i in 0 until ss) { val X = x + (i + .5) / ss; val Y = y + (j + .5) / ss; val z = inv[6] * X + inv[7] * Y + inv[8]; if (z <= 0) continue
                    val c = sample(s, sw, sh, ((inv[0] * X + inv[1] * Y + inv[2]) / z - .5).toFloat(), ((inv[3] * X + inv[4] * Y + inv[5]) / z - .5).toFloat()); a += c ushr 24; rr += c shr 16 and 255; g += c shr 8 and 255; b += c and 255 }
                val n = ss * ss; o[y * w + x] = argb((a + n / 2) / n, (rr + n / 2) / n, (g + n / 2) / n, (b + n / 2) / n)
            } }
        return o
    }
    /** Malha nx×ny de pontos (x,y), interpolação bilinear por célula subdividida. */
    fun warpMesh(s: IntArray, sw: Int, sh: Int, p: FloatArray, nx: Int, ny: Int, w: Int, h: Int): IntArray {
        val o = IntArray(w * h); val D = 8
        fun pt(u: Float, v: Float): FloatArray { val cx = minOf(nx - 2, (u * (nx - 1)).toInt()); val cy = minOf(ny - 2, (v * (ny - 1)).toInt()); val a = u * (nx - 1) - cx; val b = v * (ny - 1) - cy
            fun g(i: Int, j: Int, k: Int) = p[((cy + j) * nx + cx + i) * 2 + k]
            return FloatArray(2) { k -> (g(0, 0, k) * (1 - a) + g(1, 0, k) * a) * (1 - b) + (g(0, 1, k) * (1 - a) + g(1, 1, k) * a) * b } }
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray, ua: Float, va: Float, ub: Float, vb: Float, uc: Float, vc: Float) {
            val d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (abs(d) < 1e-6f) return
            for (y in maxOf(0, floor(minOf(a[1], b[1], c[1])).toInt())..minOf(h - 1, ceil(maxOf(a[1], b[1], c[1])).toInt())) for (x in maxOf(0, floor(minOf(a[0], b[0], c[0])).toInt())..minOf(w - 1, ceil(maxOf(a[0], b[0], c[0])).toInt())) {
                val X = x + .5f - a[0]; val Y = y + .5f - a[1]; val l = (X * (c[1] - a[1]) - (c[0] - a[0]) * Y) / d; val m = ((b[0] - a[0]) * Y - X * (b[1] - a[1])) / d
                if (l < -1e-4f || m < -1e-4f || l + m > 1.0001f) continue
                o[y * w + x] = sample(s, sw, sh, (ua + (ub - ua) * l + (uc - ua) * m) * sw - .5f, (va + (vb - va) * l + (vc - va) * m) * sh - .5f)
            }
        }
        val U = (nx - 1) * D; val V = (ny - 1) * D
        for (j in 0 until V) for (i in 0 until U) { val u0 = i / U.toFloat(); val u1 = (i + 1) / U.toFloat(); val v0 = j / V.toFloat(); val v1 = (j + 1) / V.toFloat(); val a = pt(u0, v0); val b = pt(u1, v0); val c = pt(u1, v1); val d = pt(u0, v1)
            tri(a, b, c, u0, v0, u1, v0, u1, v1); tri(a, c, d, u0, v0, u1, v1, u0, v1) }
        return o
    }
    fun resize(s: IntArray, sw: Int, sh: Int, w: Int, h: Int, nearest: Boolean = false): IntArray {
        if (nearest) return IntArray(w * h) { s[(it / w) * sh / h * sw + (it % w) * sw / w] }
        return warpQuad(s, sw, sh, floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat()), w, h).also { o -> if (w > sw || h > sh) edgeFix(s, sw, sh, o, w, h) }
    }
    /** Na ampliação, repete a borda em vez de esmaecer para transparente. */
    private fun edgeFix(s: IntArray, sw: Int, sh: Int, o: IntArray, w: Int, h: Int) {
        fun g(x: Float, y: Float) = sample(s, sw, sh, x.coerceIn(0f, sw - 1f), y.coerceIn(0f, sh - 1f))
  val mx = w / sw + 1; val my = h / sh + 1
        for (y in 0 until h) for (x in 0 until w) if (x < mx || y < my || x >= w - mx || y >= h - my) o[y * w + x] = g((x + .5f) * sw / w - .5f, (y + .5f) * sh / h - .5f)
    }
}

/** Réguas: atraem o traço para uma guia. Pontos p em coordenadas da tela. */
class Ruler(@JvmField var type: Int, @JvmField val p: FloatArray) {
    @JvmField var on = true
    private var dx = 0f; private var dy = 0f; private var sx = 0f; private var sy = 0f; private var ready = false; private var r0 = 0f; private var vx = 0f; private var vy = 0f; private var isVp = false; private var side = 0f
    fun begin(x: Float, y: Float) { sx = x; sy = y; ready = false; side = 0f; if (type == 3) { r0 = hypot(x - p[0], y - p[1]) }; if (type == 4) r0 = hypot((x - p[0]) / rx(), (y - p[1]) / ry()) }
    private fun rx() = maxOf(1f, abs(p[2] - p[0])); private fun ry() = maxOf(1f, abs(p[3] - p[1]))
    private fun proj(x: Float, y: Float): FloatArray { val l = dx * dx + dy * dy; val t = ((x - sx) * dx + (y - sy) * dy) / l; return floatArrayOf(sx + dx * t, sy + dy * t) }
    /** Nulo enquanto a direção ainda não está decidida. */
    fun snap(x: Float, y: Float): FloatArray? {
        when (type) {
            0 -> { dx = p[2] - p[0]; dy = p[3] - p[1]; if (dx == 0f && dy == 0f) return floatArrayOf(x, y); val ox = sx; val oy = sy; sx = p[0]; sy = p[1]; val r = proj(x, y); sx = ox; sy = oy; return r }
            1 -> { dx = p[2] - p[0]; dy = p[3] - p[1]; return if (dx == 0f && dy == 0f) floatArrayOf(x, y) else proj(x, y) }
            2 -> { dx = p[0] - sx; dy = p[1] - sy; return if (hypot(dx, dy) < 2) floatArrayOf(x, y) else proj(x, y) }
            3 -> { val d = hypot(x - p[0], y - p[1]); return if (d < .01f) floatArrayOf(sx, sy) else floatArrayOf(p[0] + (x - p[0]) * r0 / d, p[1] + (y - p[1]) * r0 / d) }
            4 -> { val u = (x - p[0]) / rx(); val v = (y - p[1]) / ry(); val d = hypot(u, v); return if (d < 1e-4f) floatArrayOf(sx, sy) else floatArrayOf(p[0] + u * r0 / d * rx(), p[1] + v * r0 / d * ry()) }
            else -> {
                if (!ready) {
                    val mx = x - sx; val my = y - sy; val ml = hypot(mx, my); if (ml < 5) return null
                    var best = -1f
                    fun test(ax: Float, ay: Float) { val l = hypot(ax, ay); if (l < 1e-3f) return; val c = abs(mx * ax + my * ay) / (l * ml); if (c > best) { best = c; dx = ax; dy = ay } }
                    val vps = type - 4   // 5→1 ponto, 6→2 pontos, 7→3 pontos
                    for (i in 0 until vps) test(p[i * 2] - sx, p[i * 2 + 1] - sy)
                    if (vps < 3) test(0f, 1f); if (vps < 2) test(1f, 0f)
                    ready = true
                }
                return proj(x, y)
            }
        }
    }
    companion object { val names = listOf("Reta", "Linhas paralelas", "Linhas radiais", "Círculos concêntricos", "Elipse", "Perspectiva 1 ponto", "Perspectiva 2 pontos", "Perspectiva 3 pontos") 
        fun make(t: Int, w: Int, h: Int): Ruler { val W = w.toFloat(); val H = h.toFloat(); return Ruler(t, when (t) { 0, 1 -> floatArrayOf(W * .2f, H * .6f, W * .8f, H * .4f); 2, 3 -> floatArrayOf(W / 2, H / 2); 4 -> floatArrayOf(W / 2, H / 2, W * .8f, H * .7f); 5 -> floatArrayOf(W / 2, H * .4f); 6 -> floatArrayOf(W * .02f, H * .4f, W * .98f, H * .4f); else -> floatArrayOf(W * .02f, H * .35f, W * .98f, H * .35f, W / 2, H * 1.2f) }) } }
}
