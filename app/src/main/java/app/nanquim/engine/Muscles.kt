package app.nanquim.engine

import java.io.InputStream
import kotlin.math.*

/** Um músculo para estudar. tipo: M músculo, T tendão, B osso, C pele e cartilagem. Os textos ficam em assets/modelos/musculos.txt, na mesma ordem dos números do modelo. */
class Muscle(val id: String, val kind: Char, val color: Int, val name: String, val latin: String, val does: String, val draw: String) {
    /** Entra na lista e recebe nome na tela. */ val named get() = id != "corte" && id != "olho"
    companion object { fun read(s: InputStream): List<Muscle> = s.bufferedReader().readLines().filter { it.isNotBlank() && it[0] != '#' }.map { l -> val p = l.split('|'); require(p.size == 7) { "músculo inválido: $l" }; Muscle(p[0], p[1][0], p[2].toInt(16), p[3], p[4], p[5], p[6]) } }
}

/** Como os músculos são pintados. */
enum class Coat(val label: String) { NATURAL("Natural"), CORES("Uma cor por músculo") }

/** Um modelo de músculos: as massas, o volume de cada músculo por cima delas e, em cada ponto, o sentido das fibras.
 * O corpo também fica preso ao esqueleto e acompanha a pele quando o tipo de corpo muda; a cabeça e a mão são paradas. */
class MuscleKit(s: InputStream, val list: List<Muscle>) {
    /** Só as massas grandes. */ private val base: FloatArray; /** Quanto cada ponto sobe ou desce para formar os músculos, em metros. */ private val rise: FloatArray
    val mus: ByteArray; private val tau: ByteArray; private val edge: ByteArray; private val bun: ByteArray; val idx: IntArray
    /** 8 bytes por ponto, para a placa de vídeo: através e ao longo das fibras (em 0,04 mm), músculo, tendão, distância até a borda (em 0,05 mm) e força dos feixes. */ val fib: ByteArray
    private val nv: Int; private val twin: IntArray; private val bi: ByteArray; private val bw: ByteArray; private val to: IntArray; private val tw: ByteArray; private val chest: IntArray; val moves: Boolean
    init { val f = Packed(s, "MM03"); nv = f.int(); val nt = f.int(); val nb = f.int(); f.int(); require(nv in 100..500_000 && nt in 100..1_000_000 && (nb == 0 || nb == Bones.N)) { "modelo 3D inválido" }; base = f.points(nv); rise = f.bytes(nv, 1).let { b -> FloatArray(nv) { ((b[it].toInt() and 255) - 128) * 5e-5f } }; mus = f.bytes(nv, 1); tau = f.bytes(nv, 1); edge = f.bytes(nv, 1); bun = f.bytes(nv, 1)
        for (m in mus) require((m.toInt() and 255) < list.size) { "modelo 3D inválido" }
        fib = ByteArray(nv * 8); for (c in 0..1) { var v = 0; for (i in 0 until nv) { v += f.num(); fib[i * 8 + c * 2] = v.toByte(); fib[i * 8 + c * 2 + 1] = (v shr 8).toByte() } }; for (i in 0 until nv) { fib[i * 8 + 4] = mus[i]; fib[i * 8 + 5] = tau[i]; fib[i * 8 + 6] = edge[i]; fib[i * 8 + 7] = bun[i] }; idx = f.cols(nt, 3, nv)
        moves = nb > 0; if (moves) { bi = f.bytes(nv, 4); bw = f.bytes(nv, 4); to = f.cols(nv, 3, 1_000_000); tw = f.bytes(nv, 3); chest = f.cols(f.int(), 1, 200_000) } else { bi = ByteArray(0); bw = bi; to = IntArray(0); tw = bi; chest = to }
        // os dois lados de um sulco têm pontos próprios no mesmo lugar: aqui se acha o par, para a luz das massas passar lisa
        val at = HashMap<Long, Int>(nv * 2); twin = IntArray(nv) { i -> fun q(c: Int): Long { return (base[i * 3 + c] * 4e4f).roundToInt().toLong() and 0x1FFFFF }; val k = (q(0) shl 42) or (q(1) shl 21) or q(2); at.getOrPut(k) { i } } }
    /** O peso e a idade mudam a gordura e a pele, não o músculo: aqui entram só em parte. A figura fica um pouco mais forte, para os volumes ficarem claros. */
    fun figure(f: Figure) = f.copy(muscle = min(1f, f.muscle * .75f + .25f), weight = if (f.weight > 0) f.weight * .2f else f.weight * .6f, age = 25 + (f.age - 25) * .3f)

    /** A forma pronta, antes da pose. */
    class Form(val pos: FloatArray, val nor: FloatArray)
    /** detail: 0 = só as massas grandes, 1 = cada músculo com o volume inteiro. */
    fun form(detail: Float, from: FloatArray = base, more: Float = 1f): Form { val k = detail.coerceIn(0f, 1f); val n = Mesh3.build(from, null, idx, false).nor; join(n); if (k <= 0f) return Form(from, n); val o = FloatArray(from.size) { from[it] + n[it] * rise[it / 3] * k * more }; val m = Mesh3.build(o, null, idx, false).nor; val w = m.copyOf(); join(w); val e = min(1f, k * 1.2f)
        for (i in m.indices) m[i] = w[i] + (m[i] - w[i]) * e; return Form(o, m) }
    private fun join(n: FloatArray) { val s = FloatArray(n.size); for (i in 0 until nv) { val t = twin[i] * 3; for (c in 0 until 3) s[t + c] += n[i * 3 + c] }; for (i in 0 until nv) { val t = twin[i] * 3; val l = max(1e-6f, sqrt(s[t] * s[t] + s[t + 1] * s[t + 1] + s[t + 2] * s[t + 2])); for (c in 0 until 3) n[i * 3 + c] = s[t + c] / l } }

    private var home: FloatArray? = null
    /** As massas levadas para o corpo r. O peito fica de fora: ele cobre o músculo, não muda a forma dele. */
    fun shape(kit: BodyKit, r: Rest): FloatArray { val size = kit.mesh.size * 3; val a = home ?: kit.rest(Figure(0f, 25f, 0f, 0f), true).v.also { home = it }; val d = FloatArray(a.size) { r.v[it] - a[it] }; if (chest.isNotEmpty()) flat(kit.quads, d)
        val u = FloatArray(size); kit.mesh.run(d, u); val o = base.copyOf(); for (i in 0 until nv) for (k in 0 until 3) { val w = (tw[i * 3 + k].toInt() and 255) / 255f; if (w == 0f) continue; val t = to[i * 3 + k] * 3; for (c in 0 until 3) o[i * 3 + c] += u[t + c] * w }; return o }
    private fun flat(q: IntArray, d: FloatArray) { val on = BooleanArray(d.size / 3); for (i in chest) on[i] = true; val e = ArrayList<IntArray>(); for (i in q.indices) { val a = q[i]; val b = q[i / 4 * 4 + (i + 1) % 4]; if (on[a] || on[b]) e.add(intArrayOf(a, b)) }; for (i in chest) for (c in 0 until 3) d[i * 3 + c] = 0f; val s = FloatArray(d.size); val n = IntArray(on.size)
        for (t in 0 until 160) { for (i in chest) { n[i] = 0; for (c in 0 until 3) s[i * 3 + c] = 0f }; for ((a, b) in e) { if (on[a]) { n[a]++; for (c in 0 until 3) s[a * 3 + c] += d[b * 3 + c] }; if (on[b]) { n[b]++; for (c in 0 until 3) s[b * 3 + c] += d[a * 3 + c] } }; for (i in chest) for (c in 0 until 3) { val g = i * 3 + c; d[g] += (s[g] / max(1, n[i]) - d[g]) * .98f } } }

    /** Os músculos que incham quando a articulação trabalha: quais pontos sobem e quanto, de cada lado. */
    private class Pump(val at: IntArray, val k: FloatArray, val side: Int, val how: (Stance, Int) -> Float)
    private val pumps by lazy { fun one(mm: Float, vararg id: String, how: (Stance, Int) -> Float) = (0..1).map { s -> val on = BooleanArray(list.size) { list[it].id in id }; val a = (0 until nv).filter { on[mus[it].toInt() and 255] && (base[it * 3] > 0) == (s == 0) && edge[it] != 0.toByte() }.toIntArray(); Pump(a, FloatArray(a.size) { i -> val e = min(1f, (edge[a[i]].toInt() and 255) / 240f); val t = (tau[a[i]].toInt() and 255) / 255f; e * e * (3 - 2 * e) * (1 - t) * mm / 1000 }, s, how) }
        fun up(x: Float, a: Float, b: Float) = ((x - a) / (b - a)).coerceIn(0f, 1f)
        one(9f, "biceps") { p, q -> up(p[q + Stance.ELBOW], 25f, 130f) } + one(4f, "braquiorradial") { p, q -> up(p[q + Stance.ELBOW], 40f, 130f) } + one(4f, "triceps") { p, q -> 1 - up(p[q + Stance.ELBOW], 0f, 30f) } + one(6f, "biceps_femoral", "semitendineo") { p, q -> up(p[q + Stance.KNEE], 30f, 130f) } + one(4f, "vasto_medial", "vasto_lateral", "reto_femoral") { p, q -> 1 - up(p[q + Stance.KNEE], 0f, 20f) } + one(5f, "gastrocnemio") { p, q -> up(-p[q + Stance.ANKLE], 10f, 45f) } }
    /** Os músculos na pose. */
    fun pose(k: Fk, f: Form, p: Stance, look: Coat, detail: Float): Mesh3 { var v = f.pos; if (detail > .15f) for (u in pumps) { val x = u.how(p, Stance.of(u.side)) * detail; if (x < .01f) continue; if (v === f.pos) v = v.copyOf(); for (i in u.at.indices) { val g = u.at[i] * 3; val a = x * u.k[i]; for (c in 0 until 3) v[g + c] += f.nor[g + c] * a } }
        val o = FloatArray(v.size); val n = FloatArray(v.size); k.skin(v, bi, bw, o, f.nor, n); return Mesh3(o, n, paint(look, detail), idx, fib = fib) }
    /** O modelo parado, como está no arquivo. */
    fun still(detail: Float, look: Coat): Mesh3 { val f = form(detail); return Mesh3(f.pos, f.nor, paint(look, detail), idx, fib = fib) }

    private var inked: ByteArray? = null; private var inkOf: Pair<Coat, Int>? = null
    /** A cor de cada ponto. */
    fun paint(look: Coat, detail: Float): ByteArray { val key = look to (detail * 100).roundToInt(); inked?.let { if (inkOf == key) return it }; val o = ByteArray(nv * 4); val eye = list.indexOfFirst { it.id == "olho" }; val line = .1f + .32f * detail
        val own = Array(list.size) { i -> val m = list[i]; if (m.kind == 'M' && look == Coat.NATURAL) { val g = 1 + ((i * 37 % 11) / 10f - .5f) * .13f; floatArrayOf(.57f * g, .185f * g, .155f * g) } else if (m.kind == 'M' || m.id == "orelha" || m.id == "nariz") FloatArray(3) { (m.color shr (16 - it * 8) and 255) / 255f * .93f } else if (m.kind == 'T') TENDON else BONE }
        for (i in 0 until nv) { val m = mus[i].toInt() and 255; val c = own[m]; val t = (tau[i].toInt() and 255) / 255f * (if (list[m].kind != 'M') 0f else if (look == Coat.NATURAL) 1f else .72f); val b = (bun[i].toInt() and 255) / 255f; val d = (edge[i].toInt() and 255) / 20f; val g = if (m == eye) 1f else 1 - line * exp(-d * d / 5f)
            for (k in 0 until 3) { val x = if (m == eye) (if (b > .75f) .05f else if (b > .25f) IRIS[k] else .9f) else (c[k] + (TENDON[k] - c[k]) * t) * g; o[i * 4 + k] = (x * 255).roundToInt().coerceIn(0, 255).toByte() } }
        inked = o; inkOf = key; return o }

    /** Um ponto no meio de cada músculo, de cada lado do corpo, para o nome na tela. */
    class Spot(val mus: Int, val at: Int)
    val spots: List<Spot> by lazy { val r = ArrayList<Spot>(); val by = Array(list.size * 2) { ArrayList<Int>() }; for (i in 0 until nv) by[(mus[i].toInt() and 255) * 2 + if (base[i * 3] > (if (moves) 0f else -9f)) 0 else 1].add(i); for ((j, a) in by.withIndex()) { if (a.size < 12 || !list[j / 2].named) continue; val top = a.maxOf { edge[it].toInt() and 255 } * .9f; val q = a.filter { (edge[it].toInt() and 255) >= top }; val c = FloatArray(3) { k -> q.map { base[it * 3 + k] }.average().toFloat() }; r.add(Spot(j / 2, q.minByOrNull { i -> (0..2).sumOf { (base[i * 3 + it] - c[it]).toDouble().pow(2) } }!!)) }; r }
    /** O músculo que está no triângulo t. */
    fun of(t: Int) = mus[idx[t * 3]].toInt() and 255
    private companion object { val TENDON = floatArrayOf(.87f, .81f, .69f); val BONE = floatArrayOf(.83f, .79f, .67f); val IRIS = floatArrayOf(.34f, .22f, .13f) }
}

/** O primeiro triângulo da malha no caminho de o na direção d; -1 se não há. far: até onde procurar. */
object Ray3 {
    /** Folga nas beiradas dos triângulos: o raio não escapa por entre dois vizinhos. */ private const val E = 2e-3f
    fun hit(m: Mesh3, o: FloatArray, d: FloatArray, far: Float = Float.MAX_VALUE, /** Basta saber se há algo no caminho. */ any: Boolean = false): Int { val p = m.pos; val x = m.idx; var best = far; var r = -1; var t = 0
        while (t < x.size) { val a = x[t] * 3; val b = x[t + 1] * 3; val c = x[t + 2] * 3; val ax = p[a]; val ay = p[a + 1]; val az = p[a + 2]; val e1x = p[b] - ax; val e1y = p[b + 1] - ay; val e1z = p[b + 2] - az; val e2x = p[c] - ax; val e2y = p[c + 1] - ay; val e2z = p[c + 2] - az; val hx = d[1] * e2z - d[2] * e2y; val hy = d[2] * e2x - d[0] * e2z; val hz = d[0] * e2y - d[1] * e2x; val g = e1x * hx + e1y * hy + e1z * hz
            if (abs(g) > 1e-14f) { val i = 1 / g; val sx = o[0] - ax; val sy = o[1] - ay; val sz = o[2] - az; val u = i * (sx * hx + sy * hy + sz * hz); if (u >= -E && u <= 1 + E) { val qx = sy * e1z - sz * e1y; val qy = sz * e1x - sx * e1z; val qz = sx * e1y - sy * e1x; val v = i * (d[0] * qx + d[1] * qy + d[2] * qz); if (v >= -E && u + v <= 1 + E) { val s = i * (e2x * qx + e2y * qy + e2z * qz); if (s > 1e-5f && s < best) { best = s; r = t / 3; if (any) return r } } } }
            t += 3 }
        return r }
    /** O que aparece em x, y da tela (de 0 a 1). */
    fun pick(m: Mesh3, v: Cam3.View, x: Float, y: Float): Int { val a = v.world(x, y, v.dist * .01f); val b = v.world(x, y, v.dist * 2); return hit(m, a, V3.norm(V3.sub(b, a))) }
}
