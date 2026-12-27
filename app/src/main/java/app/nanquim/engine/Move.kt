package app.nanquim.engine

import java.io.InputStream
import kotlin.math.*

/** Os pontos que a pessoa toca e arrasta. side: 0 = lado esquerdo do modelo, 1 = direito, -1 = meio. */
enum class Grip(val label: String, val side: Int = -1) { CABECA("Cabeça"), PEITO("Peito"), QUADRIL("Quadril"), OMBRO_E("Ombro esquerdo", 0), COTOVELO_E("Cotovelo esquerdo", 0), MAO_E("Mão esquerda", 0), JOELHO_E("Joelho esquerdo", 0), PE_E("Pé esquerdo", 0), OMBRO_D("Ombro direito", 1), COTOVELO_D("Cotovelo direito", 1), MAO_D("Mão direita", 1), JOELHO_D("Joelho direito", 1), PE_D("Pé direito", 1);
    private val kind get() = if (side < 0) ordinal else 3 + (ordinal - 3) % 5
    fun at(k: Fk): FloatArray { val r = k.rest; val b = if (side < 0) 0 else Bones.of(side)
        fun mid(a: Int, c: Int, t: Float) = V3.add(V3.add(FloatArray(3), r.jt(a), 1 - t), r.jt(c), t)
        return when (kind) { 0 -> k.carry(Bones.HEAD, mid(Bones.HEAD, Bones.N, .55f)); 1 -> k.carry(Bones.CHEST, mid(Bones.CHEST, 6, .55f)); 2 -> V3.add(k.at(0), V3.at(k.r[0], V3.sub(r.hips, r.jt(0)))); 3 -> k.at(b + Bones.UA1); 4 -> k.at(b + Bones.LA1); 5 -> k.carry(b + Bones.HAND, mid(b + Bones.HAND, b + Bones.FING + 6, .7f)); 6 -> k.at(b + Bones.LL1); else -> k.at(b + Bones.FOOT) } }
    /** Os ajustes finos de cada ponto: nome e posição em Stance. */
    fun fine(): List<Pair<String, Int>> { val q = if (side < 0) 0 else Stance.of(side); return when (kind) { 0 -> listOf("Abaixar a cabeça" to Stance.NECK, "Inclinar a cabeça" to Stance.NECK + 1, "Virar a cabeça" to Stance.NECK + 2); 1 -> listOf("Curvar as costas" to Stance.SPINE, "Inclinar o tronco" to Stance.SPINE + 1, "Torcer o tronco" to Stance.SPINE + 2); 2 -> listOf("Virar o corpo" to Stance.FACE, "Deitar o corpo" to Stance.TILT, "Inclinar o quadril" to Stance.LEAN); 3 -> listOf("Levantar o braço" to q, "Braço para a frente" to q + 1, "Girar o braço" to q + 2); 4 -> listOf("Dobrar o cotovelo" to q + Stance.ELBOW, "Girar o antebraço" to q + Stance.PRON); 5 -> listOf("Fechar a mão" to q + Stance.FIST, "Dobrar o punho" to q + Stance.WRIST, "Inclinar a mão" to q + Stance.WRIST + 1, "Girar o antebraço" to q + Stance.PRON); 6 -> listOf("Dobrar o joelho" to q + Stance.KNEE, "Levantar a coxa" to q + Stance.HIP, "Abrir a perna" to q + Stance.HIP + 1, "Girar a perna" to q + Stance.HIP + 2); else -> listOf("Levantar o pé" to q + Stance.ANKLE, "Inclinar o pé" to q + Stance.ANKLE + 1, "Dobrar os dedos do pé" to q + Stance.TOE) } }

    /** Leva o ponto até to, começando em start. O corpo acompanha pelas articulações, sem passar do limite de nenhuma. feet: os pés ficam presos no chão. */
    fun drag(r: Rest, start: Stance, now: Stance, to: FloatArray, feet: Boolean): Stance { val p = now.copy(); val b = if (side < 0) 0 else Bones.of(side); val q = if (side < 0) 0 else Stance.of(side); val spine = (0..2).map { Stance.SPINE + it }; val s0 by lazy { r.fk(start) }; val here = Solve.Point({ at(it) }, to, 1f)
        when (kind) { 0 -> Solve.run(r, p, start, spine + (0..2).map { Stance.NECK + it }, listOf(here)) { if (it < Stance.NECK) 6e-4f else 3e-4f }
            1, 3 -> Solve.run(r, p, start, spine, listOf(here)) { 2e-4f }
            2 -> { val lo = r.floor + .1f; val h = r.hips; p[Stance.PX] = to[0] - h[0]; p[Stance.PY] = max(to[1], lo) - h[1]; p[Stance.PZ] = to[2] - h[2]; if (feet) Solve.plant(r, start, p) }
            4 -> { val hand = Solve.Point({ it.at(b + Bones.HAND) }, s0.at(b + Bones.HAND), .22f); Solve.run(r, p, start, (0..3).map { q + it } + spine, listOf(here, hand)) { if (it < Stance.SIDE) 2.5e-3f else 1e-4f } }
            5 -> { if (p[q + Stance.ELBOW] < 6f) p[q + Stance.ELBOW] = 8f; Solve.run(r, p, start, (0..3).map { q + it } + spine, listOf(here)) { if (it < Stance.SIDE) 2.2e-3f else 1e-4f } }
            6 -> { val foot = Solve.Turn(b + Bones.LL1, s0.r[b + Bones.LL1], .1f); Solve.run(r, p, start, (0..3).map { q + Stance.HIP + it }, listOf(here, foot)) { 1e-4f } }
            else -> { val low = if (feet) r.jt(b + Bones.FOOT)[1] else -9f; if (p[q + Stance.KNEE] < 6f) p[q + Stance.KNEE] = 8f; val goal = Solve.Point({ at(it) }, floatArrayOf(to[0], max(low, to[1]), to[2]), 1f); val flat = Solve.Turn(b + Bones.FOOT, s0.r[b + Bones.FOOT], .03f); Solve.run(r, p, start, (0..3).map { q + Stance.HIP + it } + listOf(q + Stance.ANKLE, q + Stance.ANKLE + 1), listOf(goal, flat)) { 1e-4f } } }
        return p }
}

/** Acha os ângulos que levam pontos do corpo aonde se quer. Mínimos quadrados amortecidos (Levenberg), com cada ângulo preso entre o mínimo e o máximo da articulação. */
internal object Solve {
    abstract class Goal { abstract val n: Int; abstract fun put(k: Fk, o: FloatArray, i: Int) }
    class Point(val f: (Fk) -> FloatArray, val to: FloatArray, val w: Float) : Goal() { override val n = 3; override fun put(k: Fk, o: FloatArray, i: Int) { val x = f(k); for (c in 0 until 3) o[i + c] = (x[c] - to[c]) * w } }
    /** O osso b fica virado como em m. w em metros por radiano. */
    class Turn(val b: Int, val m: FloatArray, val w: Float) : Goal() { override val n = 9; override fun put(k: Fk, o: FloatArray, i: Int) { val r = k.r[b]; for (c in 0 until 9) o[i + c] = (r[c] - m[c]) * w * .7f } }
    /** cost: quanto custa afastar cada ângulo de onde ele estava (metros por grau). Alto = só se mexe quando o resto não alcança. */
    fun run(r: Rest, p: Stance, start: Stance, dof: List<Int>, goals: List<Goal>, steps: Int = 10, cost: (Int) -> Float) { val n = dof.size; val m = goals.sumOf { it.n }; val c = FloatArray(n) { cost(dof[it]) }
        fun res(q: Stance): FloatArray { val o = FloatArray(m); val k = r.fk(q); var i = 0; for (g in goals) { g.put(k, o, i); i += g.n }; return o }
        fun total(e: FloatArray, q: Stance): Float { var s = 0f; for (x in e) s += x * x; for (i in 0 until n) { val d = (q[dof[i]] - start[dof[i]]) * c[i]; s += d * d }; return s }
        var e = res(p); var best = total(e, p); var mu = 1e-7f; var step = 0; while (step++ < steps) { val j = Array(n) { i -> val d = dof[i]; val q = p.copy(); val h = if (p[d] + .5f > Stance.hi(d)) -.5f else .5f; q.a[d] += h; val x = res(q); FloatArray(m) { (x[it] - e[it]) / h } }
            val a = Array(n) { x -> FloatArray(n + 1) { y -> if (y == n) { var s = 0f; for (z in 0 until m) s -= j[x][z] * e[z]; s - c[x] * c[x] * (p[dof[x]] - start[dof[x]]) } else { var s = 0f; for (z in 0 until m) s += j[x][z] * j[y][z]; if (x == y) s + c[x] * c[x] else s } } }
            var moved = false; for (tries in 0 until 4) { val fixed = BooleanArray(n); var d = FloatArray(n)
                // um ângulo que bateria no limite fica nele, e os outros refazem a conta
                for (round in 0 until n) { d = linear(a, fixed, mu); var hit = false; for (i in 0 until n) if (!fixed[i]) { val v = p[dof[i]] + d[i]; if ((v > Stance.hi(dof[i]) && p[dof[i]] >= Stance.hi(dof[i]) - 1e-3f) || (v < Stance.lo(dof[i]) && p[dof[i]] <= Stance.lo(dof[i]) + 1e-3f)) { fixed[i] = true; hit = true } }; if (!hit) break }
                val big = d.maxOf { abs(it) }; val k = if (big > 40f) 40f / big else 1f; val q = p.copy(); for (i in 0 until n) q[dof[i]] = p[dof[i]] + d[i] * k; val x = res(q); val t = total(x, q); if (t < best) { val gain = best - t; for (i in 0 until n) p.a[dof[i]] = q.a[dof[i]]; e = x; best = t; mu = max(1e-9f, mu / 5); moved = gain > 1e-8f; break }; mu *= 12 }
            if (!moved) break } }
    private fun linear(s: Array<FloatArray>, off: BooleanArray, mu: Float): FloatArray { val n = s.size; val a = Array(n) { s[it].copyOf() }; for (i in 0 until n) { a[i][i] += mu; if (off[i]) { for (j in 0..n) a[i][j] = 0f; for (j in 0 until n) a[j][i] = 0f; a[i][i] = 1f } }
        for (i in 0 until n) { var m = i; for (j in i + 1 until n) if (abs(a[j][i]) > abs(a[m][i])) m = j; val t = a[i]; a[i] = a[m]; a[m] = t; val d = a[i][i]; if (abs(d) < 1e-20f) continue; for (j in i + 1 until n) { val f = a[j][i] / d; if (f != 0f) for (k in i..n) a[j][k] -= f * a[i][k] } }
        val x = FloatArray(n); for (i in n - 1 downTo 0) { var v = a[i][n]; for (k in i + 1 until n) v -= a[i][k] * x[k]; x[i] = if (abs(a[i][i]) < 1e-20f) 0f else v / a[i][i] }; return x }
    /** Mantém os dois pés onde estavam em from, dobrando quadril, joelho e tornozelo. Se a perna não alcança, o quadril cede. */
    fun plant(r: Rest, from: Stance, p: Stance) { val k0 = r.fk(from); for (round in 0 until 3) { val miss = FloatArray(3); var most = 0f
        for (s in 0..1) { val b = Bones.of(s) + Bones.FOOT; val q = Stance.of(s); val to = k0.at(b); if (p[q + Stance.KNEE] < 6f) p[q + Stance.KNEE] = 8f; run(r, p, from, (0..3).map { q + Stance.HIP + it } + listOf(q + Stance.ANKLE, q + Stance.ANKLE + 1), listOf(Point({ it.at(b) }, to, 1f), Turn(b, k0.r[b], .06f))) { 3e-5f }; val g = V3.sub(to, r.fk(p).at(b)); if (V3.len(g) > most) { most = V3.len(g); for (c in 0 until 3) miss[c] = g[c] } }
        if (most < .004f) return; for (c in 0 until 3) p[Stance.PX + c] = p[Stance.PX + c] + miss[c] } }
}

/** Poses prontas. As direções são do ponto de vista do modelo: x para o lado de fora, y para cima, z para a frente. */
enum class Ready3(val label: String) { EM_PE("Em pé"), RELAXADO("Apoio numa perna"), ANDANDO("Andando"), CORRENDO("Correndo"), SENTADO("Sentado"), AGACHADO("Agachado"), JOELHO("Um joelho no chão"), BRACOS("Braços para cima"), SOCO("Soco"), DANCA("Dança"), PULO("Pulo"), DEITADO("Deitado");
    fun make(kit: BodyKit, r: Rest): Stance { val p = Stance()
        fun v(x: Float, y: Float, z: Float) = V3.norm(floatArrayOf(x, y, z))
        fun out(s: Int, u: FloatArray) = if (s == 0) u else floatArrayOf(-u[0], u[1], u[2])
        fun arm(s: Int, up: FloatArray, fore: FloatArray, pron: Float = 0f, fist: Float = 25f) { val c = V3.flip(r.fk(p).r[Bones.CHEST]); val u = V3.at(c, out(s, up)); val f = V3.at(c, out(s, fore)); val g = r.arm[s].angles(u, V3.cross(u, f)); val q = Stance.of(s); for (i in 0..2) p[q + i] = g[i]; p[q + Stance.ELBOW] = acos(V3.dot(u, f).coerceIn(-1f, 1f)) / V3.D; p[q + Stance.PRON] = pron; p[q + Stance.FIST] = fist }
        fun leg(s: Int, th: FloatArray, sh: FloatArray, foot: Float? = 8f, ankle: Float = 0f, toe: Float = 0f) { val c = V3.flip(r.fk(p).r[0]); val u = V3.at(c, out(s, th)); val f = V3.at(c, out(s, sh)); val q = Stance.of(s); val bend = acos(V3.dot(u, f).coerceIn(-1f, 1f)) / V3.D; val g = r.leg[s].angles(u, if (bend > 12) V3.cross(u, f) else V3.at(c, floatArrayOf(1f, 0f, if (s == 0) -.1f else .1f))); for (i in 0..2) p[q + Stance.HIP + i] = g[i]; p[q + Stance.KNEE] = bend; p[q + Stance.ANKLE] = ankle; p[q + Stance.TOE] = toe
            if (foot != null) { val b = Bones.of(s) + Bones.FOOT; Solve.run(r, p, p.copy(), listOf(q + Stance.ANKLE, q + Stance.ANKLE + 1), listOf(Solve.Turn(b, V3.rot(0f, 1f, 0f, if (s == 0) foot else -foot), .1f))) { 1e-6f } } }
        fun spine(f: Float, side: Float = 0f, twist: Float = 0f) { p[Stance.SPINE] = f; p[Stance.SPINE + 1] = side; p[Stance.SPINE + 2] = twist }
        fun neck(f: Float, side: Float = 0f, twist: Float = 0f) { p[Stance.NECK] = f; p[Stance.NECK + 1] = side; p[Stance.NECK + 2] = twist }
        val hang = v(.13f, -1f, .0f); val hangF = v(.1f, -1f, .22f)
        when (this) {
            EM_PE -> for (s in 0..1) { arm(s, hang, hangF); leg(s, v(.045f, -1f, .02f), v(.045f, -1f, -.02f)) }
            RELAXADO -> { p[Stance.LEAN] = -7f; p[Stance.FACE] = -6f; spine(2f, 11f, 8f); neck(4f, -5f, -14f); arm(0, hang, hangF); arm(1, v(.5f, -.85f, -.2f), v(-.25f, -.35f, .55f), 60f, 40f); leg(0, v(.1f, -1f, .24f), v(.1f, -1f, -.16f), 24f); leg(1, v(-.02f, -1f, .02f), v(-.02f, -1f, 0f)) }
            ANDANDO -> { p[Stance.FACE] = 5f; spine(3f, 0f, -9f); neck(-2f, 0f, 4f); arm(0, v(.12f, -1f, -.36f), v(.08f, -1f, .1f)); arm(1, v(.1f, -1f, .3f), v(.02f, -.8f, .6f)); leg(0, v(.03f, -1f, .42f), v(.03f, -1f, .3f), 6f, 6f); leg(1, v(.03f, -1f, -.3f), v(.03f, -1f, -.62f), null, 4f, 32f) }
            CORRENDO -> { p[Stance.TILT] = 10f; p[Stance.FACE] = 6f; spine(8f, 0f, -14f); neck(-12f, 0f, 7f); arm(0, v(.3f, -.6f, -.8f), v(-.05f, -.45f, .9f), 0f, 70f); arm(1, v(.18f, -.85f, .5f), v(-.25f, .6f, .75f), 0f, 70f); leg(0, v(.03f, -.45f, .9f), v(.03f, -.95f, -.35f), null, 8f); leg(1, v(.03f, -.9f, -.38f), v(.03f, -.45f, -.9f), null, -30f, 20f) }
            SENTADO -> { spine(6f); neck(2f); for (s in 0..1) { leg(s, v(.17f, -.04f, 1f), v(.08f, -1f, .02f)); arm(s, v(.14f, -.93f, .3f), v(-.04f, -.22f, .97f), 60f) } }
            AGACHADO -> { p[Stance.TILT] = 26f; spine(26f); neck(-24f); for (s in 0..1) { leg(s, v(.42f, .12f, .9f), v(.1f, -.85f, -.52f), 26f, 20f); arm(s, v(.25f, -.5f, .85f), v(-.35f, -.2f, .9f), 40f, 40f) } }
            JOELHO -> { p[Stance.TILT] = 4f; spine(10f, 0f, 6f); neck(2f); leg(0, v(.12f, -.08f, 1f), v(.05f, -1f, -.02f)); leg(1, v(.08f, -1f, -.06f), v(.04f, -.2f, -1f), null, -36f); arm(0, v(.2f, -.8f, .55f), v(-.1f, -.1f, 1f), 70f); arm(1, hang, hangF) }
            BRACOS -> { spine(-10f); neck(-16f); for (s in 0..1) { arm(s, v(.35f, 1f, .02f), v(.12f, 1f, .1f), -20f, 5f); leg(s, v(.12f, -1f, .01f), v(.12f, -1f, -.02f), 12f) } }
            SOCO -> { p[Stance.FACE] = -30f; p[Stance.TILT] = 5f; spine(6f, 0f, 34f); neck(0f, 0f, -10f); arm(1, v(-.15f, .02f, 1f), v(-.3f, .03f, 1f), 80f, 100f); arm(0, v(.4f, -.9f, .1f), v(-.3f, .8f, .6f), 40f, 100f); leg(0, v(.15f, -.85f, .5f), v(.1f, -1f, -.25f), 0f); leg(1, v(.3f, -.95f, -.35f), v(.25f, -.85f, -.55f), null, 6f, 25f) }
            DANCA -> { p[Stance.LEAN] = 4f; spine(-8f, -10f, 12f); neck(-8f, 10f, 20f); arm(0, v(.9f, .5f, .15f), v(.4f, .95f, .15f), -10f, 12f); arm(1, v(.85f, -.25f, .35f), v(.55f, .1f, .8f), 30f, 12f); leg(1, v(.0f, -1f, .03f), v(.0f, -1f, -.03f), 25f); leg(0, v(.6f, -.75f, .45f), v(-.35f, -.9f, -.25f), null, -44f) }
            PULO -> { spine(-6f); neck(-10f); arm(0, v(.7f, .75f, .15f), v(.45f, .95f, .1f), 0f, 5f); arm(1, v(.8f, .4f, .1f), v(.6f, .85f, .1f), 0f, 5f); leg(0, v(.25f, -.35f, .95f), v(.05f, -.8f, -.65f), null, -30f); leg(1, v(.15f, -.95f, -.35f), v(.1f, -.6f, -.8f), null, -42f); p[Stance.PY] = .35f; return p }
            DEITADO -> { p[Stance.TILT] = -90f; spine(-2f); neck(6f, 0f, 14f); arm(0, v(.45f, -.05f, .9f).let { floatArrayOf(.55f, .04f, .83f).let(V3::norm) }, v(.25f, .08f, .95f), -30f); arm(1, v(.85f, .03f, -.5f), v(-.1f, .12f, -1f), -20f); leg(0, v(.1f, .02f, 1f), v(.1f, -.02f, 1f), null, -25f); leg(1, v(.12f, .62f, .78f), v(.05f, -.75f, .66f), null, -20f) } }
        land(kit, r, p); return p }
    companion object { /** Encosta no chão o ponto mais baixo do corpo. */
        fun land(kit: BodyKit, r: Rest, p: Stance, up: Float = 0f) { val o = FloatArray(r.v.size); r.fk(p).skin(r.v, kit.bi, kit.bw, o); var m = Float.MAX_VALUE; var i = 1; while (i < o.size) { if (o[i] < m) m = o[i]; i += 3 }; p[Stance.PY] = p[Stance.PY] + r.floor - m + up } }
}

/** Os músculos presos ao mesmo esqueleto. Cada ponto acompanha 4 pontos da pele quando o tipo de corpo muda. */
class MuscleKit(s: InputStream) {
    val pos: FloatArray; val col: ByteArray; val bi: ByteArray; val bw: ByteArray; val idx: IntArray; private val to: IntArray; private val tw: ByteArray; private var base: Rest? = null
    init { val f = Packed(s, "MM02"); val nv = f.int(); val nt = f.int(); require(nv in 100..500_000 && nt in 100..1_000_000) { "modelo 3D inválido" }; pos = f.points(nv); col = ByteArray(nv * 4); for (c in 0 until 3) { var v = 0; for (i in 0 until nv) { v += f.b[f.p++]; col[i * 4 + c] = v.toByte() } }; bi = f.bytes(nv, 4); bw = f.bytes(nv, 4); to = f.cols(nv, 4, 200_000); tw = f.bytes(nv, 4); idx = f.cols(nt, 3, nv) }
    /** O peso e a idade mudam a gordura e a pele, não o músculo: aqui entram só em parte. */
    fun figure(f: Figure) = f.copy(weight = if (f.weight > 0) f.weight * .3f else f.weight * .6f, age = 25 + (f.age - 25) * .3f)
    /** from: os pontos no corpo de origem (inteiros ou já simplificados). */
    fun shape(kit: BodyKit, r: Rest, from: FloatArray = pos): FloatArray { val b = base ?: kit.rest(Figure(0f, 25f, 0f, 0f), true).also { base = it }; val o = from.copyOf(); for (i in 0 until pos.size / 3) for (k in 0 until 4) { val w = (tw[i * 4 + k].toInt() and 255) / 255f; val t = to[i * 4 + k] * 3; for (c in 0 until 3) o[i * 3 + c] += (r.v[t + c] - b.v[t + c]) * w }; return o }
}

/** Nível de detalhe dos músculos: junta o que está perto numa superfície só, em duas medidas. 0 = só as massas grandes, 1 = o modelo inteiro. */
class Relief(private val pos: FloatArray, private val nor: FloatArray, private val col: ByteArray, idx: IntArray, wide: Float) {
    private class Level(val p: FloatArray, val n: FloatArray, val c: ByteArray)
    private val area = FloatArray(pos.size / 3).also { a -> var t = 0; while (t < idx.size) { val i = idx[t] * 3; val j = idx[t + 1] * 3; val k = idx[t + 2] * 3; val ux = pos[j] - pos[i]; val uy = pos[j + 1] - pos[i + 1]; val uz = pos[j + 2] - pos[i + 2]; val vx = pos[k] - pos[i]; val vy = pos[k + 1] - pos[i + 1]; val vz = pos[k + 2] - pos[i + 2]; val x = uy * vz - uz * vy; val y = uz * vx - ux * vz; val z = ux * vy - uy * vx; val s = sqrt(x * x + y * y + z * z) * 1e4f; a[idx[t]] += s; a[idx[t + 1]] += s; a[idx[t + 2]] += s; t += 3 } }
    private val big = level(wide); private val mid = level(wide * .42f)
    class Out(val pos: FloatArray, val nor: FloatArray, val col: ByteArray, val sharp: Float) { /** Mistura a luz das faces de verdade (real) com a alisada. */ fun mix(real: FloatArray, smooth: FloatArray) { for (i in real.indices) real[i] = real[i] * sharp + smooth[i] * (1 - sharp) } }
    /** sharp: quanto da luz vem das faces de verdade; o resto vem das direções alisadas. */
    fun at(t: Float): Out { val x = t.coerceIn(0f, 1f) * 2; val a = if (x < 1) big else mid; val k = if (x < 1) x else x - 1; val bp = if (x < 1) mid.p else pos; val bc = if (x < 1) mid.c else col; val bn = if (x < 1) mid.n else a.n
        return Out(FloatArray(pos.size) { a.p[it] + (bp[it] - a.p[it]) * k }, FloatArray(pos.size) { a.n[it] + (bn[it] - a.n[it]) * k }, ByteArray(col.size) { val u = a.c[it].toInt() and 255; val v = bc[it].toInt() and 255; (u + (v - u) * k).roundToInt().toByte() }, if (x < 1) 0f else k) }
    private fun level(r: Float): Level { val n = pos.size / 3; var cap = 1; while (cap < n * 2) cap *= 2; val key = IntArray(cap) { -1 }; val sum = FloatArray(cap * 10)
        fun slot(k: Int): Int { var h = (k * -1640531527 ushr 8) and (cap - 1); while (key[h] != k) { if (key[h] == -1) { key[h] = k; return h }; h = (h + 1) and (cap - 1) }; return h }
        val at = IntArray(n * 8); val wt = FloatArray(n * 8)
        // cada ponto entra nas 8 casas em volta, com o peso da área dele. As paredes de um vão se anulam e sobra a direção da massa
        for (i in 0 until n) { val gx = pos[i * 3] / r + 400; val gy = pos[i * 3 + 1] / r + 400; val gz = pos[i * 3 + 2] / r + 400; val ix = gx.toInt(); val iy = gy.toInt(); val iz = gz.toInt(); val fx = gx - ix; val fy = gy - iy; val fz = gz - iz
            for (c in 0 until 8) { val h = slot(((ix + (c and 1)) * 1000 + iy + (c shr 1 and 1)) * 1000 + iz + (c shr 2)); val w = (if (c and 1 == 0) 1 - fx else fx) * (if (c and 2 == 0) 1 - fy else fy) * (if (c and 4 == 0) 1 - fz else fz); at[i * 8 + c] = h * 10; wt[i * 8 + c] = w; val a = w * area[i]; val o = h * 10; sum[o] += a; for (d in 0 until 3) { sum[o + 1 + d] += pos[i * 3 + d] * a; sum[o + 4 + d] += nor[i * 3 + d] * a; sum[o + 7 + d] += (col[i * 4 + d].toInt() and 255) * a } } }
        val op = FloatArray(n * 3); val on = FloatArray(n * 3); val oc = ByteArray(n * 4); val a = FloatArray(10); for (i in 0 until n) { a.fill(0f); for (c in 0 until 8) { val o = at[i * 8 + c]; val w = wt[i * 8 + c]; for (d in 0 until 10) a[d] += sum[o + d] * w }; val w = max(1e-9f, a[0]); val l = sqrt(a[4] * a[4] + a[5] * a[5] + a[6] * a[6]); val sure = ((l / w - .2f) / .3f).coerceIn(0f, 1f); var d = 0f; for (c in 0 until 3) d += (a[1 + c] / w - pos[i * 3 + c]) * a[4 + c] / max(1e-9f, l)
            for (c in 0 until 3) { val m = a[4 + c] / max(1e-9f, l); on[i * 3 + c] = m * sure + nor[i * 3 + c] * (1 - sure); op[i * 3 + c] = pos[i * 3 + c] + m * d * sure; oc[i * 4 + c] = (a[7 + c] / w).roundToInt().coerceIn(0, 255).toByte() } }
        return Level(op, on, oc) }
}
