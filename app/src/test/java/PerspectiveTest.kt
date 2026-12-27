import app.nanquim.engine.*
import kotlin.math.*

/** Guia de perspectiva: pontos de fuga, câmera, linhas, traço preso e correção dos exercícios. */
fun main() {
    var bad = 0; fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHOU ") + n); if (!c) bad++ }
    fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    fun near(a: Float, b: Float, e: Float = .5f) = abs(a - b) <= e
    fun meets(s: Space, g: Guide, i: Int, d: DoubleArray): Boolean { val e = s.seg(doubleArrayOf(.3, .4, 5.0), doubleArrayOf(.3 + d[0], .4 + d[1], 5.0 + d[2]))!!; val v = g.vp(i); return Drill.miss(e, v[0], v[1]) < .02f }
    val r = java.util.Random(4)

    for (k in Guide.Ready.values()) for ((w, h) in listOf(2160 to 1440, 1440 to 2160, 2048 to 2048, 1600 to 6000)) { val g = Guide.ready(k, w, h); val s = g.space(); ok("${k.label} $w×$h tem câmera possível (foco ${s.f.roundToInt()})", s.ok && g.n == k.n && abs(dot(s.x, s.y)) < 1e-6 && abs(dot(s.y, s.z)) < 1e-6 && abs(dot(s.x, s.z)) < 1e-6 && s.y[1] < 0) }
    for (k in Guide.Ready.values()) { val g = Guide.ready(k, 2160, 1440); val s = g.space(); ok("${k.label}: caixa foge para os pontos da guia", meets(s, g, 1, doubleArrayOf(.0, .0, 1.0)) && meets(s, g, 2, doubleArrayOf(1.0, .0, .0)) && meets(s, g, 3, doubleArrayOf(.0, 1.0, .0))) }

    // horizonte = altura dos olhos: pontos a 1,6 m do chão caem nele, a qualquer distância
    val g2 = Guide(1000, 800, 2); g2.tilt(12f); val s2 = g2.space(); ok("tudo o que está na altura dos olhos cai no horizonte", (1..8).all { val p = s2.at(it * .4 - 1, 1.6, it * 1.5)!!; abs(g2.under(p[0], p[1])) < .05f })
    val q = s2.at(.7, .0, 4.0)!!; val b = s2.ground(q[0], q[1])!!; ok("do chão para a tela e de volta", abs(b[0] - .7) < 1e-3 && abs(b[1] - 4) < 1e-3); ok("acima do horizonte não há chão", s2.ground(500f, -900f) == null)
    val y0 = s2.rise(.7, 4.0, 200f); ok("altura até uma linha da tela", near(s2.at(.7, y0, 4.0)!![1], 200f, .01f))

    // câmera -> guia
    fun cam(yaw: Float, p: Float, roll: Float = 0f) = Guide.fromCamera(1600, 1200, yaw, p, 1400f, roll)
    ok("de frente = 1 ponto, no meio", cam(0f, 0f).let { it.n == 1 && near(it.vp(1)[0], 800f) && near(it.vp(1)[1], 600f) }); ok("de canto = 2 pontos, no meio da altura", cam(35f, 0f).let { it.n == 2 && near(it.hy, 600f) && it.a < 0 && it.b > 0 })
    ok("90° é de frente de novo", cam(90f, 0f).let { it.n == 1 && near(it.vp(1)[0], 800f) }); ok("olhando para baixo: horizonte sobe e o terceiro ponto desce", cam(35f, 20f).let { it.n == 3 && near(it.hy, 600f - 1400f * tan(20 * PI / 180).toFloat()) && it.zy > 1200 }); ok("olhando para cima: o contrário", cam(35f, -20f).let { it.n == 3 && it.hy > 1000 && it.zy < 0 })
    ok("de frente e para baixo: um lado no infinito", cam(0f, 15f).let { it.n == 3 && (it.far(1) != it.far(2)) })
    var e1 = 0f; repeat(200) { val yaw = 8 + r.nextFloat() * 74; val p = (6 + r.nextFloat() * 50) * if (r.nextBoolean()) 1 else -1; val g = cam(yaw, p, r.nextFloat() * 30 - 15); val s = g.space(); e1 = max(e1, if (s.ok) max(abs(s.f - 1400).toFloat(), hypot(s.cx - 800, s.cy - 600).toFloat()) else 999f) }; ok("a guia devolve a mesma câmera (erro máx. %.2f px)".format(e1), e1 < 3f)
    // igual à matriz da tela do modelo 3D
    val mesh = Mesh3(floatArrayOf(-.5f, -1f, -.5f, .5f, 1f, .5f, .5f, -1f, .5f), FloatArray(9), null, intArrayOf(0, 1, 2)); var e2 = 0f
    for ((yaw, pit) in listOf(25f to 20f, -40f to -30f, 60f to 5f)) { val c = Cam3(yaw, pit, 1f, 50f); val v = c.view(mesh, 1600 / 1200f); val m = M4.mul(v.p, v.v); val g = Guide.fromMatrix(1600, 1200, m); for (i in 0..2) { val d = FloatArray(3) { if (it == i) 1f else 0f }; fun at(k: Float): FloatArray { val u = M4.at(m, .1f + d[0] * k, .2f + d[1] * k, .1f + d[2] * k); return floatArrayOf((u[0] + 1) * 800, (1 - u[1]) * 600) }; val l = at(-.2f) + at(.2f); val t = (1..3).minOf { n -> Drill.miss(l, g.vp(n)[0], g.vp(n)[1]) }; e2 = max(e2, t) }; val f = 600 / tan(atan(12.0 / 50)); ok("matriz e ângulos dão a mesma guia ($yaw°, $pit°)", Guide.fromCamera(1600, 1200, yaw, pit, f.toFloat()).let { o -> near(o.hy, g.hy, 1f) && near(o.a, g.a, abs(o.a) * .002f + 1) && near(o.b, g.b, abs(o.b) * .002f + 1) && near(o.zy, g.zy, abs(o.zy) * .002f + 1) }) }
    ok("arestas do modelo 3D fogem para a guia (erro máx. %.3f°)".format(e2), e2 < .1f)

    // arrastar
    val g = Guide(1000, 800, 2); g.move(0, 300f, 200f); ok("arrastar o horizonte leva os pontos junto", near(g.vp(1)[1], 200f) && near(g.vp(2)[1], 200f) && near(g.a, -700f)); g.move(1, 5000f, 250f); ok("PF1 não passa do PF2", g.a < g.b && near(g.hy, 250f)); val t3 = Guide.ready(Guide.Ready.CIMA, 1000, 800); val z0 = t3.encode(); ok("terceiro ponto impossível é recusado", !t3.move(3, t3.hx, t3.hy + 5) && t3.encode() == z0)
    for (n in listOf(1, 2, 3, 2, 1, 3)) { g.points(n); if (!g.space().ok) ok("trocar para $n pontos", false) }; ok("trocar o número de pontos sempre dá uma câmera", g.n == 3)
    val inc = Guide.ready(Guide.Ready.BAIXO, 1000, 800); val f0 = inc.space().f; inc.tilt(20f); ok("inclinar gira tudo junto", abs(inc.space().f - f0) < 1)
    // linhas
    var fora = 0; var n = 0; for (k in Guide.Ready.values()) { val o = Guide.ready(k, 2000, 1500); for (i in 1..3) for (l in o.rays(i, 0f, 0f, 2000f, 1500f)) { n++; val v = o.vp(i); if (l[0] < -1 || l[2] > 2001 && l[0] > 2001 || l[1] < -1 || l[1] > 1501 || l[3] < -1 || l[3] > 1501) fora++; if (!o.far(i) && hypot(l[2] - l[0], l[3] - l[1]) > 5 && Drill.miss(l, v[0], v[1]) > .05f) fora++ } }; ok("$n linhas, todas dentro da folha e apontando para o ponto de fuga", fora == 0 && n > 100)
    ok("densidade muda o número de linhas", Guide(1000, 800, 2).let { it.rays(1, 0f, 0f, 1000f, 800f, 10).size < it.rays(1, 0f, 0f, 1000f, 800f, 30).size })
    // traço preso
    var e3 = 0f; for (k in Guide.Ready.values()) { val o = Guide.ready(k, 2000, 1500); repeat(60) { val x = 100 + r.nextFloat() * 1800; val y = 100 + r.nextFloat() * 1300; val i = 1 + r.nextInt(3); val v = o.vp(i); var dx = v[0] - x; var dy = v[1] - y; val l = hypot(dx, dy); if (l < 400) return@repeat; dx /= l; dy /= l; val u = o.ruler(); u.begin(x, y); val pts = ArrayList<Float>(); for (j in 1..30) u.snap(x + dx * j * 8 + (r.nextFloat() - .5f), y + dy * j * 8 + (r.nextFloat() - .5f))?.let { pts.add(it[0]); pts.add(it[1]) }; e3 = max(e3, (1..3).minOf { q2 -> Drill.miss(pts.toFloatArray(), o.vp(q2)[0], o.vp(q2)[1]) }) } }; ok("traço preso vai exatamente para um ponto de fuga (erro máx. %.3f°)".format(e3), e3 < .1f)
    // guardar e adaptar
    val c = Guide.ready(Guide.Ready.QUARTO, 1000, 800).apply { snap = true; lock = true; dens = 22; alpha = .3f; tilt(5f) }; ok("guarda e lê igual", Guide.decode(c.encode())!!.encode() == c.encode()); ok("texto estragado não derruba", Guide.decode("MG1 1 2 x") == null && Guide.decode(null) == null && Guide.decode("") == null && Guide.decode(c.encode().replace("22", "NaN")) == null)
    val d = c.resized(2000, 1600); ok("imagem maior: a guia acompanha", near(d.hy, c.hy * 2) && near(d.a, c.a * 2)); val e = c.resized(1000, 500); ok("corte: continua nos mesmos pixels", e.hy == c.hy && e.h == 500)
    // exercícios
    for (k in 1..2) { var worst = 0f; var err = 0; repeat(300) { val x = Drill.box(r, 900, 640, k); for ((i, a) in x.miss.withIndex()) { val v = x.g.vp(a.vp); val p = FloatArray(40) { j -> val t = (j / 2) / 19f; if (j % 2 == 0) a.x0 + (a.x1 - a.x0) * t else a.y0 + (a.y1 - a.y0) * t }; worst = max(worst, Drill.miss(p, v[0], v[1])); if (Drill.match(x.miss, p) { x.g.vp(it) } != i) err++; for (z in listOf(a.x0, a.x1)) if (z < -1 || z > 901) err++; for (z in listOf(a.y0, a.y1)) if (z < 0 || z > 641) err++ } }; ok("caixa de $k ponto(s): linhas certas têm erro zero (%.3f°) e são reconhecidas ($err)".format(worst), worst < .05f && err == 0) }
    ok("5 graus de desvio são medidos como 5", near(Drill.miss(floatArrayOf(0f, 0f, 100f, 100 * tan(5 * PI / 180).toFloat()), 1e5f, 4.3f), 5f, .05f)); ok("rabisco longe não vira aresta", Drill.box(r, 900, 640, 2).let { x -> Drill.match(x.miss, floatArrayOf(5f, 5f, 8f, 60f)) { x.g.vp(it) } == -1 })
    val m = Drill.middle(100f, 500f, 900f); ok("o meio em perspectiva fica mais perto do fundo (${m.roundToInt()})", m > 320 && near(Drill.depth(100f, 500f, 900f, m), .5f, .001f) && near(Drill.depth(100f, 500f, 900f, 500f), 1f, .001f))
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
