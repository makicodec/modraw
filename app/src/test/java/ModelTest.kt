import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

private var bad = 0
private fun m3(n: String, c: Boolean, x: Any = "") { println((if (c) "ok     " else "FALHOU ") + n + " " + x); if (!c) bad++ }
/** Aproximar com os dedos: o ponto embaixo deles fica parado, até o limite de 60 vezes. */
fun perto(m: Mesh3): Boolean { val c = Cam3(25f, 8f); c.center(m); val asp = .8f; val x = .06f; val y = -.10f; fun onde(p: FloatArray) = c.view(m, asp).let { v -> val q = M4.at(v.v, p[0], p[1], p[2]); val k = v.dist / -q[2]; floatArrayOf(q[0] * k / (2 * v.half), -q[1] * k / (2 * v.half)) }
    val v = c.view(m, asp); val r = v.v; val e = floatArrayOf(x * 2 * v.half, -y * 2 * v.half); val p = FloatArray(3) { c.at[it] + r[it * 4] * e[0] + r[it * 4 + 1] * e[1] }; val a = onde(p); var worst = 0f; repeat(9) { c.scaleAt(1.5f, x, y, m, asp); val b = onde(p); worst = maxOf(worst, kotlin.math.hypot(b[0] - a[0], b[1] - a[1])) }; repeat(9) { c.scaleAt(1.5f, x, y, m, asp) }; return worst < .002f && c.zoom == Cam3.ZOOM && c.view(m, asp).let { w -> w.v.all { it.isFinite() } && w.p.all { it.isFinite() } } }

fun main() {
    val dir = listOf("app/src/main/assets", "src/main/assets").map { File(it) }.first { it.exists() }
    val guia = File(dir, "modelos/musculos.txt").inputStream().use { Muscle.read(it) }; val repetido = guia.groupBy { it.id }.any { it.value.size > 1 }
    m3("músculos com nome, função e dica de desenho", guia.size > 80 && !repetido && guia.all { it.name.isNotBlank() && it.latin.isNotBlank() && it.does.length > 6 && it.draw.length > 20 && it.kind in "MTBC" }, "${guia.size} partes")
    for (b in Body.values()) { val u = File(dir, "modelos/${b.file}-musculos.mc").inputStream().use { MuscleKit(it, guia) }; val a = u.still(1f, Coat.NATURAL); val c = u.still(1f, Coat.CORES)
        m3("${b.label}: fibras em todos os pontos", a.fib!!.size == a.pos.size / 3 * 8 && a.fib!!.any { it != 0.toByte() } && !a.col!!.contentEquals(c.col!!)); val e = u.spots.map { it.mus }.distinct(); m3("${b.label}: cada nome fica no músculo certo", e.size > (if (b == Body.MAO) 13 else if (b == Body.CABECA) 14 else 70) && u.spots.all { (u.mus[it.at].toInt() and 255) == it.mus }, "${e.size} nomes")
        // tocar no meio de um músculo que está de frente acha esse músculo
        val v = Cam3(0f, 0f, 1f, 200f).also { it.center(a) }.view(a, .7f); var hit = 0; var miss = ""; val t0 = System.nanoTime(); for (q in u.spots) { val g = q.at * 3; if (a.nor[g + 2] < .8f) continue; val p = floatArrayOf(a.pos[g], a.pos[g + 1], a.pos[g + 2]); val z = v.screen(p); val t = Ray3.pick(a, v, z[0], z[1]); if (t < 0) continue; if (u.of(t) == q.mus) hit++ else miss += " " + guia[q.mus].id + ">" + guia[u.of(t)].id }; m3("${b.label}: o toque acha o músculo", hit >= 2 && miss.count { it == ' ' } <= hit / 4, "$hit certos, atrás de outro:$miss, ${(System.nanoTime() - t0) / 1_000_000} ms") }
    for (b in Body.values()) for (k in Skin.values()) { val s = Scene3(b, k); val t0 = System.nanoTime(); val m = if (k == Skin.MUSCULOS) File(dir, s.file).inputStream().use { MuscleKit(it, guia) }.still(1f, Coat.NATURAL) else File(dir, s.file).inputStream().use { Mesh3.read(it, k == Skin.PLANOS) }; val ms = (System.nanoTime() - t0) / 1_000_000
        val n = m.idx.size / 3; val h = m.hi[1] - m.lo[1]; val unit = (0 until m.nor.size step 3).all { abs(hypot(hypot(m.nor[it], m.nor[it + 1]), m.nor[it + 2]) - 1) < .001f }
        // volume com sinal: positivo quando as faces olham para fora
        var vol = 0.0; for (t in m.idx.indices step 3) { val p = FloatArray(9) { m.pos[m.idx[t + it / 3] * 3 + it % 3] }; vol += (p[0] * (p[4] * p[8] - p[5] * p[7]) - p[1] * (p[3] * p[8] - p[5] * p[6]) + p[2] * (p[3] * p[7] - p[4] * p[6])) / 6.0 }
        m3("${s.name}: lido em $ms ms", n in 800..(if (k == Skin.MUSCULOS) 230_000 else 120_000) && unit && h in .2f..1.8f && (m.col != null) == (k == Skin.MUSCULOS), "$n triângulos, ${(h * 100).roundToInt()} cm"); m3("  faces para fora", vol > 0, "%.5f m³".format(vol)) }
    val m = File(dir, "modelos/corpo.m3d").inputStream().use { Mesh3.read(it, false) }
    // enquadramento: o modelo inteiro cabe, em qualquer giro, formato de tela e lente
    var out = 0f; var near = true; for (asp in listOf(.6f, 1f, 1.8f)) for (yaw in -180..180 step 30) for (f in listOf(35f, 70f, 200f)) { val c = Cam3(yaw.toFloat(), 0f, 1f, f); c.center(m); val v = c.view(m, asp); val q = M4.mul(v.p, v.v); for (i in m.pos.indices step 3 * 37) { val p = M4.at(q, m.pos[i], m.pos[i + 1], m.pos[i + 2]); out = max(out, max(abs(p[0]), abs(p[1]))); if (abs(p[2]) > 1 || p[3] <= 0) near = false } }
    m3("o corpo inteiro cabe na tela", out <= 1f, "borda em ${"%.2f".format(out)}"); m3("nada é cortado na profundidade", near)
    fun shoulder(f: Float): Float { val c = Cam3(0f, 0f, 1f, f); c.center(m); val v = c.view(m, 1f); val q = M4.mul(v.p, v.v); return M4.at(q, c.at[0], c.at[1] + .5f, c.at[2])[1] }
    m3("trocar a lente não muda o tamanho", abs(shoulder(15f) - shoulder(200f)) < 1e-3f, "${shoulder(15f)} ${shoulder(200f)}")
    var inside = false; for (z in listOf(1f, 4f, 14f, 60f)) for (p in listOf(-89f, 0f, 60f, 89f)) for (y in listOf(0f, 90f, 137f)) { val c = Cam3(y, p, z, 15f); c.center(m); c.zoom = z; val v = c.view(m, 1.5f); for (i in m.pos.indices step 3 * 37) if (M4.at(v.v, m.pos[i], m.pos[i + 1], m.pos[i + 2])[2] > -.005f) inside = true }
    m3("a câmera nunca entra no modelo", !inside)
    m3("aproximar mantém o ponto embaixo dos dedos, até 60 vezes", perto(m))
    val c = Cam3(40f, 20f); c.center(m); val a0 = c.at.copyOf(); val q0 = c.view(m, 1f).let { M4.mul(it.p, it.v) }; c.pan(.1f, .05f, m, 1f); val p = M4.at(c.view(m, 1f).let { M4.mul(it.p, it.v) }, a0[0], a0[1], a0[2]); m3("deslocar acompanha o dedo", abs(p[0] - .2f) < .03f && abs(p[1] + .1f) < .03f, "${p[0]} ${p[1]}")
    c.turn(500f, 500f); m3("giro dá a volta e para no alto", c.yaw in -180f..180f && c.pitch == 89f, "${c.yaw} ${c.pitch}")
    // girar para a direita mostra o lado esquerdo do modelo: um ponto na frente anda para a direita
    val g = Cam3(20f, 0f); g.center(m); m3("arrastar para a direita gira para a direita", M4.at(g.view(m, 1f).v, g.at[0], g.at[1], g.at[2] + .1f)[0] > 0); g.yaw = 0f; g.pitch = 20f; m3("arrastar para baixo mostra o alto", M4.at(g.view(m, 1f).v, g.at[0], g.at[1], g.at[2] + .1f)[1] < 0)
    // mapa de sombra: tudo o que aparece fica dentro; profundidade cresce para longe da luz
    var miss = 0; for (r in Lamp.Ready.values()) for (z in listOf(1f, 6f)) { val cam = Cam3(30f, 10f); cam.center(m); cam.zoom = z; val v = cam.view(m, 1.4f); val vp = M4.mul(v.p, v.v); val l = Lamp().apply { set(r) }; val s = l.map(m, v, 1.4f).first; for (i in m.pos.indices step 3 * 7) { val e = M4.at(vp, m.pos[i], m.pos[i + 1], m.pos[i + 2]); if (abs(e[0]) > 1 || abs(e[1]) > 1) continue; val w = M4.at(v.v, m.pos[i], m.pos[i + 1], m.pos[i + 2]); val u = M4.at(s, w[0], w[1], w[2]); if (u[0] < 0 || u[0] > 1 || u[1] < 0 || u[1] > 1 || u[2] < 0 || u[2] > 1) miss++ }; val d = l.dir(); if (M4.at(s, d[0], d[1], d[2])[2] >= M4.at(s, 0f, 0f, 0f)[2]) miss += 1000 }
    m3("a sombra cobre tudo o que aparece", miss == 0, miss)
    val d = Lamp.Ready.values().associateWith { Lamp().apply { set(it) }.dir() }; m3("luzes prontas do lado certo", d[Lamp.Ready.FRONTAL]!![2] > .9f && d[Lamp.Ready.LATERAL]!![0] < -.9f && d[Lamp.Ready.CONTRA]!![2] < -.6f && d[Lamp.Ready.BAIXO]!![1] < -.8f && d[Lamp.Ready.QUARENTA]!!.let { it[0] < 0 && it[1] > 0 && it[2] > 0 })
    val s = Scene3(Body.MAO, Skin.MUSCULOS); s.cam.turn(12f, -7f); s.cam.focal = 35f; s.lamp.set(Lamp.Ready.CONTRA); s.tone = .73f; s.real = .25f; s.look = Coat.CORES; s.names = true; m3("ajustes voltam iguais", Scene3.read(s.write()).let { it.write() == s.write() && it.look == Coat.CORES && it.names && !it.lines && it.tone == .73f && it.real == .25f }); m3("ajuste antigo, sem definição na pele, continua valendo", Scene3.read(s.write().split(' ').dropLast(5).joinToString(" ")).let { it.body == Body.MAO && it.tone == Scene3().tone && it.real == Hair.REAL }); m3("ajuste antigo, sem realismo do cabelo, continua valendo", Scene3.read(s.write().split(' ').dropLast(4).joinToString(" ")).let { it.tone == .73f && it.real == Hair.REAL }); m3("ajuste estragado vira o padrão", listOf(null, "", "X Y", "MAO PLANOS 1 2 3", s.write().replace("35.0", "NaN")).all { Scene3.read(it).write() == Scene3().write() })
    val raw = File(dir, "modelos/mao.m3d").readBytes(); var safe = true; for (cut in listOf(0, 10, 40, 5000, raw.size - 3)) try { Mesh3.read(raw.copyOf(cut).inputStream(), false); safe = false } catch (e: RuntimeException) { }; m3("arquivo cortado é recusado sem travar", safe)
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) kotlin.system.exitProcess(1)
}
