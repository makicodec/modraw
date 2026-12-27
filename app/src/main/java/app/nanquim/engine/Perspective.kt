package app.nanquim.engine

import kotlin.math.*

/**
 * Guia de perspectiva, em pixels do desenho. Fica fora das camadas: é só uma ajuda na tela.
 * O horizonte passa por (hx, hy) com inclinação roll. PF1 e PF2 moram nele, às distâncias a (esquerda) e b (direita) desse ponto; PF3 é livre.
 * Um ponto de fuga "no infinito" é guardado a FAR pixels: as linhas dele ficam paralelas.
 */
class Guide(var w: Int, var h: Int, var n: Int = 2) {
    var hx = w / 2f; var hy = h * .45f; var roll = 0f; var a = -w * .7f; var b = w * .7f; var zx = w / 2f; var zy = h * 2.6f
    /** Linhas por ponto de fuga, opacidade de 0 a 1, visível, travada e "traço segue a perspectiva". */
    var dens = 14; var alpha = .5f; var on = true; var lock = false; var snap = false
    private val c get() = cos(roll * PI / 180); private val s get() = sin(roll * PI / 180)
    private fun along(x: Double, y: Double) = (x - hx) * c + (y - hy) * s
    /** Distância até o horizonte; positiva abaixo dele. */
    fun under(x: Float, y: Float) = (-(x - hx) * s + (y - hy) * c).toFloat()
    /** Ponto do horizonte à distância t da alça. */
    fun onLine(t: Float) = floatArrayOf((hx + t * c).toFloat(), (hy + t * s).toFloat())
    /** Ponto de fuga 1, 2 ou 3. Os que a guia não tem voltam no infinito, para as linhas que não fogem. */
    fun vp(i: Int): FloatArray = when { i == 1 -> onLine(a); i == 2 -> onLine(if (n > 1) b else FAR); n == 3 -> floatArrayOf(zx, zy); else -> floatArrayOf((hx - FAR * s).toFloat(), (hy + FAR * c).toFloat()) }
    fun far(i: Int): Boolean { val p = vp(i); return hypot(p[0] - w / 2f, p[1] - h / 2f) > FAR * .4f }

    /** Arrasta: 0 = horizonte, 1 e 2 = pontos do horizonte (o horizonte vai junto), 3 = terceiro ponto. Devolve falso quando a posição não existe na prática. */
    fun move(i: Int, x: Float, y: Float): Boolean { val o = floatArrayOf(hx, hy, a, b, zx, zy)
        if (i == 3) { zx = x; zy = y } else { val t = along(x.toDouble(), y.toDouble()).toFloat(); val d = under(x, y); hx = (hx - d * s).toFloat(); hy = (hy + d * c).toFloat(); val gap = w * .08f; if (i == 1) a = if (n > 1) min(t, b - gap) else t; if (i == 2) b = max(t, a + gap) }
        if (n == 3 && !space().ok) { hx = o[0]; hy = o[1]; a = o[2]; b = o[3]; zx = o[4]; zy = o[5]; return false }; return true }
    /** Troca o número de pontos sem perder o horizonte. */
    fun points(k: Int) { if (k == n) return; if (k > 1 && (n == 1 || b - a > FAR / 2)) { val m = a.coerceIn(-w / 2f, w / 2f); a = m - w * .75f; b = m + w * .75f } else if (k == 1) a = ((a + b) / 2).coerceIn(-w * .4f, w * .4f)
        n = k; if (k == 3) { val m = onLine((a + b) / 2); val d = max(h * 1.9f, (b - a) * .75f); val up = under(w / 2f, h / 2f) < 0; zx = (m[0] - (if (up) -d else d) * s).toFloat(); zy = (m[1] + (if (up) -d else d) * c).toFloat() } }

    /** A câmera que veria estes pontos de fuga. */
    fun space(): Space { val up = doubleArrayOf(s, -c, 0.0)
        if (n == 1) { val p = vp(1); return Space(p[0].toDouble(), p[1].toDouble(), w * .9, doubleArrayOf(c, s, 0.0), up, doubleArrayOf(0.0, 0.0, 1.0), true) }
        val p1 = vp(1); val p2 = vp(2)
        if (n == 3) { val z = vp(3); val ax = p1[0].toDouble(); val ay = p1[1].toDouble(); val bx = p2[0].toDouble(); val by = p2[1].toDouble(); val zx = z[0].toDouble(); val zy = z[1].toDouble()
            // o ortocentro do triângulo dos três pontos é o ponto para onde a câmera olha
            val a1 = bx - zx; val b1 = by - zy; val c1 = ax * a1 + ay * b1; val a2 = ax - zx; val b2 = ay - zy; val c2 = bx * a2 + by * b2; val det = a1 * b2 - a2 * b1; val x = (c1 * b2 - c2 * b1) / det; val y = (a1 * c2 - a2 * c1) / det; val f2 = -((ax - x) * (bx - x) + (ay - y) * (by - y))
            if (abs(det) > 1e-6 && f2 > w * .02 * w * .02) { val f = sqrt(f2); val u = dir(zx - x, zy - y, f); val k = if (under(z[0], z[1]) > 0) -1 else 1; return Space(x, y, f, dir(bx - x, by - y, f), DoubleArray(3) { u[it] * k }, dir(ax - x, ay - y, f), true) } }
        val m = (b - a) * .02; val t = along(w / 2.0, h / 2.0).coerceIn(a + m, b - m); val o = onLine(t.toFloat()); val f = sqrt((t - a) * (b - t)); val x = o[0].toDouble(); val y = o[1].toDouble()
        return Space(x, y, f, dir((b - t) * c, (b - t) * s, f), up, dir((a - t) * c, (a - t) * s, f), n == 2) }

    /** Raios de um ponto de fuga dentro do retângulo: x0, y0, x1, y1 de cada linha. O primeiro ponto é o mais perto do PF. */
    fun rays(i: Int, x0: Float, y0: Float, x1: Float, y1: Float, k: Int = dens): List<FloatArray> { val p = vp(i); val px = p[0].toDouble(); val py = p[1].toDouble(); val out = ArrayList<FloatArray>()
        val base = if (i < 3) roll * PI / 180 else (roll + 90) * PI / 180; var lo = 0.0; var hi = 0.0; val inside = p[0] in x0..x1 && p[1] in y0..y1; val step: Double
        if (inside) { step = PI / k; hi = 2 * PI - step / 2 } else { val mid = atan2((y0 + y1) / 2 - py, (x0 + x1) / 2 - px); lo = 9.0; hi = -9.0; for (q in listOf(x0 to y0, x1 to y0, x0 to y1, x1 to y1)) { val d = turn(atan2(q.second - py, q.first - px) - mid); lo = min(lo, d); hi = max(hi, d) }; step = (hi - lo) / k; val off = turnHalf(mid - base); lo += off; hi += off }
        var j = ceil(lo / step - 1e-6).toLong(); while (j * step <= hi) { val t = base + j * step; clip(px, py, cos(t), sin(t), x0, y0, x1, y1, false)?.let { out.add(it) }; if (!inside) clip(px, py, -cos(t), -sin(t), x0, y0, x1, y1, false)?.let { out.add(it) }; j++ }; return out }
    /** O horizonte dentro do retângulo. */
    fun line(x0: Float, y0: Float, x1: Float, y1: Float) = clip(hx.toDouble(), hy.toDouble(), c, s, x0, y0, x1, y1, true)

    /** Prende o traço às direções da guia, com a mesma conta das réguas. Os pontos que faltam ficam no infinito. */
    fun ruler() = Ruler(7, FloatArray(6) { vp(it / 2 + 1)[it % 2] })

    fun copy() = decode(encode())!!
    /** A mesma guia para outra tela: leva o retângulo (x, y, pw, ph) desta para uma tela de W × H, sem deformar. */
    fun into(W: Int, H: Int, x: Float = 0f, y: Float = 0f, pw: Float = w.toFloat(), ph: Float = h.toFloat()): Guide { val k = max(W / pw, H / ph); val dx = W / 2f - (x + pw / 2) * k; val dy = H / 2f - (y + ph / 2) * k; val g = copy(); g.w = W; g.h = H; g.hx = hx * k + dx; g.hy = hy * k + dy; g.a = (a * k).coerceIn(-FAR, FAR); g.b = (b * k).coerceIn(-FAR, FAR); g.zx = (zx * k + dx).coerceIn(-FAR, FAR); g.zy = (zy * k + dy).coerceIn(-FAR, FAR); return g }
    /** Tamanho da imagem mudou na mesma proporção: a guia acompanha. Corte ou tela maior: continua nos mesmos pixels. */
    fun resized(W: Int, H: Int): Guide = if (abs(W / w.toFloat() / (H / h.toFloat()) - 1) < .01f) into(W, H) else copy().also { it.w = W; it.h = H }
    /** Horizonte inclinado em volta do meio da página. */
    fun tilt(d: Float) { val o = (d - roll) * PI / 180; val cx = w / 2.0; val cy = h / 2.0; fun r(x: Float, y: Float) = floatArrayOf((cx + (x - cx) * cos(o) - (y - cy) * sin(o)).toFloat(), (cy + (x - cx) * sin(o) + (y - cy) * cos(o)).toFloat())
    val p = r(hx, hy); hx = p[0]; hy = p[1]; val q = r(zx, zy); zx = q[0]; zy = q[1]; roll = d }

    fun encode() = listOf(w, h, n, hx, hy, roll, a, b, zx, zy, dens, alpha, on, lock, snap).joinToString(" ", "MG1 ")
    companion object {
        const val FAR = 1e7f
        fun decode(t: String?): Guide? = try { val p = t!!.trim().split(' '); if (p[0] != "MG1" || p.size < 16) null else Guide(p[1].toInt(), p[2].toInt(), p[3].toInt().coerceIn(1, 3)).apply { val f = p.subList(4, 11).map { it.toFloat() }; require(w > 0 && h > 0 && f.all { it.isFinite() }); hx = f[0]; hy = f[1]; roll = f[2]; a = f[3]; b = f[4]; zx = f[5]; zy = f[6]; dens = p[11].toInt().coerceIn(4, 60); alpha = p[12].toFloat().coerceIn(.05f, 1f); on = p[13] == "true"; lock = p[14] == "true"; snap = p[15] == "true" } } catch (e: RuntimeException) { null }

        /** Pontos de partida para uma tela de w × h. */
        fun ready(r: Ready, w: Int, h: Int): Guide { val g = Guide(w, h, r.n); g.hx = w / 2f; g.hy = h * r.y; g.a = w * r.a; g.b = w * r.b; val m = (g.a + g.b) / 2; g.zx = g.hx + m; g.zy = g.hy + r.z * max(h.toFloat(), (g.b - g.a) * .6f); return g }

        /**
         * Guia a partir de uma câmera, para um objeto alinhado aos eixos.
         * yaw: giro do objeto em volta da vertical, em graus (0 = de frente, 1 ponto de fuga). pitch: quanto a câmera olha para baixo (positivo) ou para cima (negativo).
         * focal: distância focal em pixels = altura da imagem / (2 · tan(abertura vertical / 2)). roll: câmera inclinada para o lado. cx, cy: centro da câmera na imagem.
         */
        fun fromCamera(w: Int, h: Int, yaw: Float, pitch: Float, focal: Float, roll: Float = 0f, cx: Float = w / 2f, cy: Float = h / 2f): Guide {
            val y = yaw * PI / 180; val p = pitch * PI / 180; val r = roll * PI / 180
            fun v(x: Double, d: Double, z: Double): DoubleArray { val a = x * cos(r) - d * sin(r); val b = x * sin(r) + d * cos(r); return doubleArrayOf(a * focal + cx * z, b * focal + cy * z, z) }
            return fromVps(w, h, v(cos(y), -sin(y) * sin(p), sin(y) * cos(p)), v(-sin(y), -cos(y) * sin(p), cos(y) * cos(p)), v(0.0, cos(p), sin(p))) }
        /** Guia a partir da matriz de câmera do OpenGL (projeção × vista × modelo, em colunas, y para cima). Serve direto para M4.mul(view.p, view.v). */
        fun fromMatrix(w: Int, h: Int, m: FloatArray): Guide { fun v(i: Int): DoubleArray { val x = m[i * 4].toDouble(); val y = m[i * 4 + 1].toDouble(); val q = m[i * 4 + 3].toDouble(); return doubleArrayOf((x + q) * w / 2, (q - y) * h / 2, q) }; return fromVps(w, h, v(0), v(2), v(1)) }
        /** Pontos de fuga dos eixos x, z (horizontais) e y (vertical), como (x·q, y·q, q); q perto de zero = no infinito. */
        fun fromVps(w: Int, h: Int, x: DoubleArray, z: DoubleArray, y: DoubleArray): Guide {
            fun inf(p: DoubleArray) = abs(p[2]) * 60 * max(w, h) < hypot(p[0] - p[2] * w / 2, p[1] - p[2] * h / 2)
            val g = Guide(w, h, 2); val l0 = x[1] * z[2] - x[2] * z[1]; val l1 = x[2] * z[0] - x[0] * z[2]; val l2 = x[0] * z[1] - x[1] * z[0]; val k = hypot(l0, l1)     // reta que passa pelos dois
            var ux = 1.0; var uy = 0.0; if (k > 1e-12) { ux = l1 / k; uy = -l0 / k; if (ux < 0 || ux == 0.0 && uy < 0) { ux = -ux; uy = -uy }; val d = (l0 * w / 2 + l1 * h / 2 + l2) / k; g.hx = (w / 2 - l0 / k * d).coerceIn(-FAR * .3, FAR * .3).toFloat(); g.hy = (h / 2 - l1 / k * d).coerceIn(-FAR * .3, FAR * .3).toFloat() } else g.hy = (if (y[2] < 0) FAR else -FAR) * .3f     // câmera a pino: o horizonte some
            g.roll = (atan2(uy, ux) * 180 / PI).toFloat(); fun at(p: DoubleArray) = ((p[0] / p[2] - g.hx) * ux + (p[1] / p[2] - g.hy) * uy).coerceIn(-FAR.toDouble(), FAR.toDouble()).toFloat()
            val ix = inf(x); val iz = inf(z); val iy = inf(y); if (!iy) { g.zx = (y[0] / y[2]).toFloat(); g.zy = (y[1] / y[2]).toFloat() }
            when { ix && iz -> { g.a = -FAR; g.b = FAR }; ix || iz -> { val q = at(if (ix) z else x); if (iy) { g.n = 1; g.a = q; g.b = q + w } else if (q > 0) { g.a = -FAR; g.b = q } else { g.a = q; g.b = FAR } }; else -> { val p = at(x); val q = at(z); g.a = min(p, q); g.b = max(p, q) } }
            if (!iy) g.n = 3; return g }

        private fun dir(x: Double, y: Double, z: Double): DoubleArray { val l = sqrt(x * x + y * y + z * z); return doubleArrayOf(x / l, y / l, z / l) }
        private fun turn(d: Double): Double { var q = d; while (q > PI) q -= 2 * PI; while (q < -PI) q += 2 * PI; return q }
        private fun turnHalf(d: Double): Double { var q = d; while (q > PI / 2) q -= PI; while (q < -PI / 2) q += PI; return q }
        /** Parte de uma reta (both) ou semirreta que cai dentro do retângulo. */
        fun clip(px: Double, py: Double, dx: Double, dy: Double, x0: Float, y0: Float, x1: Float, y1: Float, both: Boolean): FloatArray? { var lo = if (both) -1e18 else 0.0; var hi = 1e18
            for (k in 0..1) { val p = if (k == 0) px else py; val d = if (k == 0) dx else dy; val a = (if (k == 0) x0 else y0) - p; val b = (if (k == 0) x1 else y1) - p; if (abs(d) < 1e-15) { if (a > 0 || b < 0) return null } else { lo = max(lo, min(a / d, b / d)); hi = min(hi, max(a / d, b / d)) } }
            return if (hi - lo < 1e-6) null else floatArrayOf((px + dx * lo).toFloat(), (py + dy * lo).toFloat(), (px + dx * hi).toFloat(), (py + dy * hi).toFloat()) }
    }
    /** Prontos: n pontos, altura do horizonte, PF1, PF2 (em larguras) e PF3 (sinal: para baixo ou para cima). */
    enum class Ready(val label: String, val n: Int, val y: Float, val a: Float, val b: Float, val z: Float) { RUA("Rua", 1, .46f, -.06f, .5f, 1f), QUARTO("Quarto", 2, .42f, -.62f, .95f, 1f), BAIXO("Prédio visto de baixo", 3, .92f, -.85f, 1.05f, -1.15f), CIMA("Visto de cima", 3, -.12f, -1f, .8f, 1.15f) }
}

/** Câmera de uma guia: leva pontos do espaço (x e z no chão, y para cima, em metros) para a imagem e de volta. */
class Space(val cx: Double, val cy: Double, val f: Double, val x: DoubleArray, val y: DoubleArray, val z: DoubleArray, val ok: Boolean) {
    /** Altura dos olhos acima do chão. */
    var eye = 1.6
    fun cam(a: Double, b: Double, c: Double) = DoubleArray(3) { a * x[it] + (b - eye) * y[it] + c * z[it] }
    /** Ponto na imagem, ou nada se está atrás de quem olha. */
    fun at(a: Double, b: Double, c: Double): FloatArray? = px(cam(a, b, c))
    fun px(q: DoubleArray): FloatArray? = if (q[2] < NEAR) null else floatArrayOf((cx + f * q[0] / q[2]).toFloat(), (cy + f * q[1] / q[2]).toFloat())
    /** Segmento na imagem, cortado perto dos olhos. */
    fun seg(p: DoubleArray, q: DoubleArray): FloatArray? { var a = cam(p[0], p[1], p[2]); var b = cam(q[0], q[1], q[2]); if (a[2] < NEAR && b[2] < NEAR) return null; if (a[2] < NEAR || b[2] < NEAR) { val t = (NEAR - a[2]) / (b[2] - a[2]); val m = DoubleArray(3) { a[it] + (b[it] - a[it]) * t }; m[2] = NEAR; if (a[2] < NEAR) a = m else b = m }; val s = px(a)!!; val e = px(b)!!; return floatArrayOf(s[0], s[1], e[0], e[1]) }
    /** Lugar do chão que aparece no ponto (u, v): x, z e profundidade. Nada acima do horizonte. */
    fun ground(u: Float, v: Float): DoubleArray? { val d = doubleArrayOf(u - cx, v - cy, f); val k = dot(d, y); if (k > -1e-9) return null; val t = -eye / k; val p = DoubleArray(3) { d[it] * t }; return doubleArrayOf(dot(p, x), dot(p, z), p[2]) }
    /** Altura que leva o ponto (a, 0, c) do chão até a linha v da imagem. */
    fun rise(a: Double, c: Double, v: Float): Double { val q = cam(a, 0.0, c); val t = v - cy; return (t * q[2] - f * q[1]) / (f * y[1] - t * y[2]) }
    /** Raio, na imagem, do cone de visão com esta abertura em graus. */
    fun cone(deg: Double) = f * tan(deg * PI / 360)
    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    companion object { const val NEAR = .05 }
}

/** Exercícios de perspectiva: sorteio e correção. Pontos em x, y, x, y… */
object Drill {
    /** Aresta que falta: começo, fim certo e ponto de fuga. */
    class Edge(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val vp: Int)
    /** soft = linhas fracas que só ajudam a saber onde parar. */
    class Box(val g: Guide, val given: List<FloatArray>, val miss: List<Edge>, val soft: List<FloatArray>)
    /** Reta que melhor passa pelo traço: meio e direção. */
    fun fit(p: FloatArray): FloatArray? { val n = p.size / 2; if (n < 2) return null; var mx = 0.0; var my = 0.0; for (i in 0 until n) { mx += p[i * 2]; my += p[i * 2 + 1] }; mx /= n; my /= n; var xx = 0.0; var yy = 0.0; var xy = 0.0; for (i in 0 until n) { val x = p[i * 2] - mx; val y = p[i * 2 + 1] - my; xx += x * x; yy += y * y; xy += x * y }; if (xx + yy < 1e-6) return null; val t = .5 * atan2(2 * xy, xx - yy); return floatArrayOf(mx.toFloat(), my.toFloat(), cos(t).toFloat(), sin(t).toFloat()) }
    /** Quantos graus o traço erra o ponto de fuga: 0 = certo, 90 = de lado. */
    fun miss(p: FloatArray, vx: Float, vy: Float): Float { val l = fit(p) ?: return 90f; val dx = vx - l[0]; val dy = vy - l[1]; val c = abs(dx * l[2] + dy * l[3]); val s = abs(dx * l[3] - dy * l[2]); return (atan2(s, c) * 180 / PI).toFloat() }
    /** Aresta que o traço quis fazer, ou -1 quando ele está longe de todas. */
    fun match(e: List<Edge>, p: FloatArray, vp: (Int) -> FloatArray): Int { var best = -1; var low = 1.1f; val l = fit(p) ?: return -1; var len = 0f; for (i in 2 until p.size step 2) len = max(len, hypot(p[i] - p[0], p[i + 1] - p[1]))
        for ((i, q) in e.withIndex()) { val size = hypot(q.x1 - q.x0, q.y1 - q.y0); if (len < size * .25f) continue; val v = vp(q.vp); val k = hypot(l[0] - (q.x0 + q.x1) / 2, l[1] - (q.y0 + q.y1) / 2) / size + miss(p, v[0], v[1]) / 40; if (k < low) { low = k; best = i } }; return best }
    /** Caixa com arestas faltando, em um retângulo de w × h, com 1 ou 2 pontos de fuga. */
    fun box(r: java.util.Random, w: Int, h: Int, n: Int): Box { fun f(a: Double, b: Double) = a + (b - a) * r.nextDouble()
        val g = Guide(w, h, n); g.hy = (h * f(.2, .34)).toFloat(); if (n == 1) g.a = (w * f(-.3, .3)).toFloat() else { g.a = (-w * f(.42, .47)).toFloat(); g.b = (w * f(.42, .47)).toFloat() }; val given = ArrayList<FloatArray>(); val miss = ArrayList<Edge>(); val soft = ArrayList<FloatArray>()
        if (n == 1) { val v = g.vp(1); val s = min(w, h) * f(.24, .32).toFloat(); val x0 = if (v[0] > w / 2) w * f(.06, .16).toFloat() else w - s * 1.2f - w * f(.06, .16).toFloat(); val x1 = x0 + s * 1.2f; val y1 = h * f(.86, .94).toFloat(); val y0 = y1 - s; val k = f(.4, .55).toFloat()
            fun e(x: Float, y: Float) = Edge(x, y, x + (v[0] - x) * k, y + (v[1] - y) * k, 1)
            given.add(floatArrayOf(x0, y0, x1, y0)); given.add(floatArrayOf(x1, y0, x1, y1)); given.add(floatArrayOf(x1, y1, x0, y1)); given.add(floatArrayOf(x0, y1, x0, y0)); val far = v[0] > w / 2; miss.add(e(x0, y0)); miss.add(e(x1, y0)); val o = e(if (far) x1 else x0, y1); miss.add(o)
        } else { val s = g.space(); val ux = w * f(.42, .58).toFloat(); val uy = h * f(.84, .92).toFloat(); val o = s.ground(ux, uy)!!; val top = s.rise(o[0], o[1], h * f(.5, .58).toFloat()); val dx = o[2] * f(.55, .8); val dz = o[2] * f(.55, .8); fun p(x: Double, y: Double, z: Double) = s.at(o[0] + x, y, o[1] + z)!!
        fun l(a: FloatArray, b: FloatArray) = floatArrayOf(a[0], a[1], b[0], b[1])
        fun e(a: FloatArray, b: FloatArray, i: Int) = Edge(a[0], a[1], b[0], b[1], i)
            val b0 = p(.0, .0, .0); val t0 = p(.0, top, .0); given.add(l(b0, t0)); given.add(l(b0, p(dx, .0, .0))); given.add(l(b0, p(.0, .0, dz))); val tr = p(dx, top, .0); val tl = p(.0, top, dz); val tb = p(dx, top, dz); soft.add(l(p(dx, .0, .0), p(dx, top * 1.12, .0))); soft.add(l(p(.0, .0, dz), p(.0, top * 1.12, dz))); miss.add(e(t0, tl, 1)); miss.add(e(t0, tr, 2)); miss.add(e(tl, tb, 2)); miss.add(e(tr, tb, 1)) }
        return Box(g, given, miss, soft) }
    /** Parede em perspectiva: beirada perto, beirada longe e o meio verdadeiro, em x. */
    fun middle(near: Float, far: Float, vx: Float): Float { val a = 1 / (near - vx); val b = 1 / (far - vx); return vx + 2 / (a + b) }
    /** Posição real (0 a 1) de um ponto x da parede. */
    fun depth(near: Float, far: Float, vx: Float, x: Float): Float { val a = 1 / (near - vx); val b = 1 / (far - vx); return (1 / (x - vx) - a) / (b - a) }
    /** Uma frase gentil para o erro médio; bom = erro pequeno neste exercício. */
    fun say(mean: Float, good: Float) = when { mean <= good * .4f -> "Precisão de régua. Parabéns!"; mean <= good -> "Muito bom! Quase não dá para ver a diferença."; mean <= good * 2.5f -> "Está no caminho. As linhas verdes mostram o lugar certo."; else -> "Bom começo. Olhe as linhas verdes e tente de novo com calma." }
}
