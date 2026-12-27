package app.nanquim.engine

import java.io.InputStream
import kotlin.math.*

/** Contas com matrizes 3×3 em linhas e vetores de 3 números. Ângulos em graus. */
internal object V3 {
    const val D = (PI / 180).toFloat()
    fun sub(a: FloatArray, b: FloatArray) = floatArrayOf(a[0] - b[0], a[1] - b[1], a[2] - b[2]); fun add(a: FloatArray, b: FloatArray, k: Float = 1f) = floatArrayOf(a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k); fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]); fun len(a: FloatArray) = sqrt(dot(a, a)); fun norm(a: FloatArray): FloatArray { val l = max(1e-9f, len(a)); return floatArrayOf(a[0] / l, a[1] / l, a[2] / l) }
    /** A parte de a que é perpendicular a d (d com tamanho 1). */
    fun side(a: FloatArray, d: FloatArray) = norm(add(a, d, -dot(a, d)))
    fun mul(a: FloatArray, b: FloatArray) = FloatArray(9) { val r = it / 3 * 3; val c = it % 3; a[r] * b[c] + a[r + 1] * b[c + 3] + a[r + 2] * b[c + 6] }
    fun at(m: FloatArray, v: FloatArray) = floatArrayOf(m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]); fun flip(m: FloatArray) = floatArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8])
    fun rot(x: Float, y: Float, z: Float, deg: Float): FloatArray { val s = sin(deg * D); val c = cos(deg * D); val t = 1 - c; return floatArrayOf(t * x * x + c, t * x * y - s * z, t * x * z + s * y, t * x * y + s * z, t * y * y + c, t * y * z - s * x, t * x * z - s * y, t * y * z + s * x, t * z * z + c) }
    fun rot(a: FloatArray, deg: Float) = rot(a[0], a[1], a[2], deg)
    /** Giro em volta de um vetor cujo tamanho é o ângulo. */
    fun turn(x: Float, y: Float, z: Float): FloatArray { val l = sqrt(x * x + y * y + z * z); return if (l < 1e-5f) rot(0f, 1f, 0f, 0f) else rot(x / l, y / l, z / l, l) }
    fun log(m: FloatArray): FloatArray { val c = ((m[0] + m[4] + m[8] - 1) / 2).coerceIn(-1f, 1f); val a = acos(c); if (a < 1e-4f) return FloatArray(3); if (a > 3.1f) { val x = sqrt(max(0f, (m[0] + 1) / 2)); val y = sqrt(max(0f, (m[4] + 1) / 2)) * (if (m[1] + m[3] < 0) -1 else 1); val z = sqrt(max(0f, (m[8] + 1) / 2)) * (if (m[2] + m[6] < 0) -1 else 1); return floatArrayOf(x * a / D, y * a / D, z * a / D) }; val k = a / (2 * sin(a)) / D; return floatArrayOf((m[7] - m[5]) * k, (m[2] - m[6]) * k, (m[3] - m[1]) * k) }
    /** O menor giro que leva a até b (os dois com tamanho 1). */
    fun arc(a: FloatArray, b: FloatArray): FloatArray { val x = cross(a, b); val l = len(x); return if (l < 1e-6f) rot(1f, 0f, 0f, if (dot(a, b) > 0) 0f else 180f) else rot(x[0] / l, x[1] / l, x[2] / l, atan2(l, dot(a, b)) / D) }
    fun mix(a: FloatArray, b: FloatArray, t: Float): FloatArray { val g = log(mul(flip(a), b)); return mul(a, turn(g[0] * t, g[1] * t, g[2] * t)) }
    fun cols(a: FloatArray, b: FloatArray, c: FloatArray) = floatArrayOf(a[0], b[0], c[0], a[1], b[1], c[1], a[2], b[2], c[2])
}

/** Os ossos que movem o corpo, na ordem gravada em corpo.mc por ferramentas/modelos3d/corpos.py. */
object Bones {
    private val MID = listOf("root", "spine05", "spine04", "spine03", "spine02", "spine01", "neck01", "neck02", "neck03", "head")
    private val SIDE = listOf("clavicle", "shoulder01", "upperarm01", "upperarm02", "lowerarm01", "lowerarm02", "wrist") + (1..5).flatMap { f -> (1..3).map { "finger$f-$it" } } + listOf("pelvis", "upperleg01", "upperleg02", "lowerleg01", "lowerleg02", "foot", "toes")
    const val N = 68; const val M = 10; const val S = 29; const val CLAV = 0; const val SHO = 1; const val UA1 = 2; const val UA2 = 3; const val LA1 = 4; const val LA2 = 5; const val HAND = 6; const val FING = 7; const val PEL = 22; const val UL1 = 23; const val UL2 = 24; const val LL1 = 25; const val LL2 = 26; const val FOOT = 27; const val TOES = 28; const val CHEST = 5; const val HEAD = 9
    val names = MID + listOf("L", "R").flatMap { s -> SIDE.map { "$it.$s" } }
    val parent = IntArray(N) { i -> if (i < M) i - 1 else { val b = M + (i - M) / S * S; when (val k = i - b) { CLAV -> CHEST; PEL -> 0; in FING until PEL -> if ((k - FING) % 3 == 0) b + HAND else i - 1; else -> i - 1 } } }
    /** Primeiro osso do lado: 0 = esquerdo do modelo, 1 = direito. */
    fun of(side: Int) = M + side * S
}

/** O tipo de corpo. sexo: 0 = homem, 1 = mulher. Só adultos: idade a partir de 25. */
data class Figure(val sex: Float = 1f, val age: Float = 25f, val muscle: Float = 0f, val weight: Float = 0f, val height: Float = 165f) {
    fun fix() = Figure(sex.coerceIn(0f, 1f), age.coerceIn(25f, 90f), muscle.coerceIn(-1f, 1f), weight.coerceIn(-1f, 1f), height.coerceIn(140f, 210f))
    enum class Kind(val label: String, val f: Figure) {
        MULHER("Mulher", Figure(1f, 28f, .1f, -.05f, 165f)), HOMEM("Homem", Figure(0f, 28f, .15f, 0f, 176f)), MAGRA("Mulher magra", Figure(1f, 26f, -.25f, -.75f, 170f)), MAGRO("Homem magro", Figure(0f, 26f, -.2f, -.75f, 180f)), ATLETA_M("Mulher atlética", Figure(1f, 27f, .9f, -.15f, 170f)), ATLETA_H("Homem atlético", Figure(0f, 28f, .72f, -.2f, 182f)), FORTE("Homem muito forte", Figure(0f, 32f, 1f, .55f, 185f)), CHEIA("Mulher gorda", Figure(1f, 35f, -.45f, 1f, 163f)), CHEIO("Homem gordo", Figure(0f, 40f, -.4f, 1f, 176f)), BAIXA("Mulher baixa", Figure(1f, 30f, 0f, .2f, 148f)), ALTO("Homem alto", Figure(0f, 28f, .1f, -.2f, 203f)), IDOSA("Idosa", Figure(1f, 80f, -.35f, .1f, 157f)), IDOSO("Idoso", Figure(0f, 80f, -.3f, .05f, 170f)) }
}

/** A pose: um número por movimento de articulação (graus; o quadril também anda, em metros). */
class Stance(val a: FloatArray = FloatArray(N)) {
    fun copy() = Stance(a.copyOf())
    companion object {
        const val TILT = 0; const val LEAN = 1; const val FACE = 2; const val PX = 3; const val PY = 4; const val PZ = 5; const val SPINE = 6; const val NECK = 9; const val SIDE = 12; const val S = 15; const val N = 42
        const val ARM = 0; const val ELBOW = 3; const val PRON = 4; const val WRIST = 5; const val FIST = 7; const val HIP = 8; const val KNEE = 11; const val ANKLE = 12; const val TOE = 14
        fun of(side: Int) = SIDE + side * S
        /** Quanto cada articulação alcança, em graus. Médias de tabelas clínicas de amplitude, um pouco folgadas, porque quem posa costuma ser flexível. */
        private val side = arrayOf(-66f to 118f, -78f to 105f, -75f to 90f, 0f to 148f, -80f to 85f, -70f to 80f, -30f to 22f, 0f to 100f, -68f to 85f, -32f to 58f, -42f to 48f, 0f to 148f, -50f to 28f, -22f to 35f, -30f to 60f)
        private val mid = arrayOf(-180f to 180f, -180f to 180f, -180f to 180f, -3f to 3f, -3f to 3f, -3f to 3f, -32f to 82f, -36f to 36f, -48f to 48f, -58f to 50f, -42f to 42f, -76f to 76f)
        fun lo(i: Int) = if (i < SIDE) mid[i].first else side[(i - SIDE) % S].first; fun hi(i: Int) = if (i < SIDE) mid[i].second else side[(i - SIDE) % S].second
        fun read(s: String?): Stance? { val v = s?.split(',')?.map { it.toFloatOrNull() ?: return null } ?: return null; if (v.size != N || v.any { !it.isFinite() }) return null; return Stance(FloatArray(N) { v[it].coerceIn(lo(it), hi(it)) }) }
    }
    fun write() = a.joinToString(",") { val v = (it * 1000).roundToInt() / 1000f; v.toString() }
    operator fun get(i: Int) = a[i]; operator fun set(i: Int, v: Float) { a[i] = v.coerceIn(lo(i), hi(i)) }
    /** Troca o lado esquerdo com o direito. */
    fun mirror() = Stance(FloatArray(N) { i -> if (i < SIDE) a[i] * (if (i == LEAN || i == FACE || i == PX || i == SPINE + 1 || i == SPINE + 2 || i == NECK + 1 || i == NECK + 2) -1 else 1) else a[SIDE + (i - SIDE + S) % (2 * S)] })
}

/** Um corpo parado, antes da pose: pontos da pele, juntas e as direções de cada articulação. */
class Rest(val v: FloatArray, private val j: FloatArray, val fig: Figure) {
    fun jt(i: Int) = floatArrayOf(j[i * 3], j[i * 3 + 1], j[i * 3 + 2])
    private val up = floatArrayOf(0f, 1f, 0f); private val ex = floatArrayOf(1f, 0f, 0f); private val ez = floatArrayOf(0f, 0f, 1f)
    val floor: Float = run { var m = Float.MAX_VALUE; var i = 1; while (i < v.size) { if (v[i] < m) m = v[i]; i += 3 }; m }; val top: Float = run { var m = -Float.MAX_VALUE; var i = 1; while (i < v.size) { if (v[i] > m) m = v[i]; i += 3 }; m }
    val hips = V3.add(jt(Bones.of(0) + Bones.UL1), jt(Bones.of(1) + Bones.UL1)).let { floatArrayOf(it[0] / 2, it[1] / 2, it[2] / 2) }
    /** Um braço ou uma perna: eixo do osso, eixo da dobradiça, postura neutra (pendurado, dobradiça para a frente ou para trás) e o centro do alcance. */
    class Limb(val sg: Float, val d: FloatArray, val h: FloatArray, val f: FloatArray, val bend: Float, val toNeutral: FloatArray, val q0: FloatArray, val ua: FloatArray, val ub: FloatArray, val c0: FloatArray, val l1: Float, val l2: Float) { var ra = 0f; var rb = 0f; var rc = 0f
        fun swing(a: Float, b: Float) = V3.turn(ua[0] * a + ub[0] * b, ua[1] * a + ub[1] * b, ua[2] * a + ub[2] * b)
        fun ball(a: Float, b: Float, c: Float) = V3.mul(V3.mul(V3.mul(swing(a, b), q0), V3.rot(0f, 1f, 0f, sg * c)), toNeutral)
        /** Contrário de ball: os três ângulos que dão a direção u do osso e o eixo k da dobradiça, vistos do tronco. */
        fun angles(u: FloatArray, k: FloatArray?): FloatArray { val g = V3.log(V3.arc(c0, u)); val a = V3.dot(g, ua); val b = V3.dot(g, ub); if (k == null) return floatArrayOf(a, b, 0f); val m = V3.at(V3.flip(V3.mul(swing(a, b), q0)), V3.side(k, u)); val h0 = V3.at(toNeutral, h); return floatArrayOf(a, b, sg * atan2(h0[2] * m[0] - h0[0] * m[2], h0[0] * m[0] + h0[2] * m[2]) / V3.D) }
    }
    val arm = Array(2) { limb(it, true) }; val leg = Array(2) { limb(it, false) }
    private fun limb(s: Int, arm: Boolean): Limb { val b = Bones.of(s); val sg = if (s == 0) 1f else -1f; val o = jt(b + if (arm) Bones.UA1 else Bones.UL1); val e = jt(b + if (arm) Bones.LA1 else Bones.LL1); val w = jt(b + if (arm) Bones.HAND else Bones.FOOT); val d = V3.norm(V3.sub(e, o)); val f = V3.norm(V3.sub(w, e)); val h = if (arm) V3.norm(V3.cross(d, f)) else V3.side(ex, d); val bend = atan2(V3.dot(V3.cross(d, f), h), V3.dot(d, f)) / V3.D
        val h0 = if (arm) floatArrayOf(-1f, 0f, 0f) else ex; val dn = floatArrayOf(0f, -1f, 0f); val n = V3.mul(V3.cols(dn, h0, V3.cross(dn, h0)), V3.flip(V3.cols(d, h, V3.cross(d, h))))
        val c0 = if (arm) floatArrayOf(sg * sin(60 * V3.D) * cos(30 * V3.D), -cos(60 * V3.D), sin(60 * V3.D) * sin(30 * V3.D)) else floatArrayOf(0f, -cos(45 * V3.D), sin(45 * V3.D)); val ta = if (arm) V3.side(up, c0) else V3.side(ez, c0); val ua = V3.norm(V3.cross(c0, ta)); val tb = V3.cross(ua, c0).let { V3.side(V3.cross(ta, c0), c0) }; val want = if (arm) floatArrayOf(-sg * .5f, 0f, .87f) else floatArrayOf(sg, 0f, 0f); val ub = V3.norm(V3.cross(c0, if (V3.dot(tb, want) > 0) tb else floatArrayOf(-tb[0], -tb[1], -tb[2])))
        val l = Limb(sg, d, h, f, bend, n, V3.arc(dn, c0), ua, ub, c0, V3.len(V3.sub(e, o)), V3.len(V3.sub(w, e))); val r = l.angles(d, h); l.ra = r[0]; l.rb = r[1]; l.rc = r[2]; return l }
    /** Mão: palma, lado do polegar e o giro do antebraço na postura parada. */
    class Hand(val k: FloatArray, val palm: FloatArray, val flex: FloatArray, val dev: FloatArray, val pron: Float, val curl: Array<FloatArray>)
    val hand = Array(2) { s -> val b = Bones.of(s); val sg = if (s == 0) 1f else -1f
        fun fg(f: Int, q: Int) = jt(b + Bones.FING + (f - 1) * 3 + q - 1)
        fun tip(f: Int) = jt(Bones.N + 1 + s * 5 + f - 1)
        val w = jt(b + Bones.HAND); val k = V3.norm(V3.sub(fg(3, 1), w)); val a = V3.side(V3.sub(fg(2, 1), fg(5, 1)), k); val palm = V3.cross(k, a).let { floatArrayOf(it[0] * sg, it[1] * sg, it[2] * sg) }; val l = arm[s]; val t = V3.cross(l.h, l.f); val x = V3.side(a, l.f)
        val p = atan2(V3.dot(V3.cross(t, x), l.f), V3.dot(t, x)) / V3.D * sg
        val curl = Array(15) { i -> val f = i / 3 + 1; val q = i % 3 + 1; val dir = V3.norm(V3.sub(if (q < 3) fg(f, q + 1) else tip(f), fg(f, q))); if (f > 1) V3.norm(V3.cross(dir, palm)) else V3.norm(V3.cross(dir, V3.sub(V3.add(fg(5, 1), palm, .03f), fg(1, q)))) }
        Hand(k, palm, V3.norm(V3.cross(k, palm)), V3.norm(V3.cross(k, a)), p, curl) }
    private fun lift(l: Limb, a: Float, b: Float): Float { val d = V3.at(l.swing(a, b), l.c0); return max(0f, acos((-d[1]).coerceIn(-1f, 1f)) / V3.D - 35) * .22f }
    private val lift0 = FloatArray(2) { lift(arm[it], arm[it].ra, arm[it].rb) }

    /** Onde cada osso está na pose p. */
    fun fk(p: Stance): Fk { val a = p.a; val r = arrayOfNulls<FloatArray>(Bones.N); val o = FloatArray(Bones.N * 3)
        val base = V3.mul(V3.rot(0f, 1f, 0f, a[Stance.FACE]), V3.mul(V3.rot(1f, 0f, 0f, a[Stance.TILT]), V3.rot(0f, 0f, 1f, a[Stance.LEAN])))
        fun put(i: Int, m: FloatArray) { r[i] = m; val q = Bones.parent[i]; if (q < 0) { val t = V3.at(m, V3.sub(jt(0), hips)); for (c in 0 until 3) o[c] = hips[c] + a[Stance.PX + c] + t[c] } else { val t = V3.at(r[q]!!, V3.sub(jt(i), jt(q))); for (c in 0 until 3) o[i * 3 + c] = o[q * 3 + c] + t[c] } }
        put(0, base); for (i in 1..5) put(i, V3.mul(r[i - 1]!!, V3.turn(a[Stance.SPINE] * SF[i - 1], a[Stance.SPINE + 2] * ST[i - 1], a[Stance.SPINE + 1] * .2f))); for (i in 6..9) put(i, V3.mul(r[i - 1]!!, V3.turn(a[Stance.NECK] * .25f, a[Stance.NECK + 2] * NT[i - 6], a[Stance.NECK + 1] * .25f)))
        val chest = r[Bones.CHEST]!!
        for (s in 0..1) { val b = Bones.of(s); val q = Stance.of(s); val l = arm[s]; val h = hand[s]; val aa = a[q]; val ab = a[q + 1]; val ac = a[q + 2]; val sw = V3.mul(chest, V3.mul(l.swing(aa, ab), l.q0)); val u1 = V3.mul(V3.mul(sw, V3.rot(0f, 1f, 0f, l.sg * (l.rc + (ac - l.rc) * .5f))), l.toNeutral); val u2 = V3.mul(V3.mul(sw, V3.rot(0f, 1f, 0f, l.sg * ac)), l.toNeutral)
            val cl = V3.mul(chest, V3.turn(0f, -l.sg * (ab - l.rb).coerceIn(-60f, 70f) * .13f, l.sg * (lift(l, aa, ab) - lift0[s]))); put(b, cl); put(b + Bones.SHO, V3.mix(cl, u1, .35f)); put(b + Bones.UA1, u1); put(b + Bones.UA2, u2)
            val e = V3.mul(u2, V3.rot(l.h, a[q + Stance.ELBOW] - l.bend)); val pr = l.sg * (a[q + Stance.PRON] - h.pron); put(b + Bones.LA1, V3.mul(e, V3.rot(l.f, pr * .25f))); put(b + Bones.LA2, V3.mul(e, V3.rot(l.f, pr * .7f))); put(b + Bones.HAND, V3.mul(V3.mul(V3.mul(e, V3.rot(l.f, pr)), V3.rot(h.flex, a[q + Stance.WRIST])), V3.rot(h.dev, a[q + Stance.WRIST + 1])))
            val g = a[q + Stance.FIST] / 100 - .12f; for (i in 0 until 15) { val k = b + Bones.FING + i; put(k, V3.mul(r[Bones.parent[k]]!!, V3.rot(h.curl[i], g * (if (i < 3) TH[i] else FI[i % 3])))) }
            val t = leg[s]; val ha = a[q + Stance.HIP]; val hb = a[q + Stance.HIP + 1]; val hc = a[q + Stance.HIP + 2]; val tw = V3.mul(base, V3.mul(t.swing(ha, hb), t.q0)); val t1 = V3.mul(V3.mul(tw, V3.rot(0f, 1f, 0f, t.sg * (t.rc + (hc - t.rc) * .4f))), t.toNeutral); val t2 = V3.mul(V3.mul(tw, V3.rot(0f, 1f, 0f, t.sg * hc)), t.toNeutral)
            put(b + Bones.PEL, V3.mix(base, t1, .15f)); put(b + Bones.UL1, t1); put(b + Bones.UL2, t2); val k = V3.mul(t2, V3.rot(t.h, a[q + Stance.KNEE] - t.bend)); put(b + Bones.LL1, k); put(b + Bones.LL2, k)
            put(b + Bones.FOOT, V3.mul(V3.mul(k, V3.rot(-1f, 0f, 0f, a[q + Stance.ANKLE])), V3.rot(0f, 0f, -t.sg, a[q + Stance.ANKLE + 1]))); put(b + Bones.TOES, V3.mul(r[b + Bones.FOOT]!!, V3.rot(-1f, 0f, 0f, a[q + Stance.TOE])))
            // o quadril gira em volta da junta da coxa, que não sai do lugar na bacia
            for (i in intArrayOf(Bones.UL1)) { val z = V3.at(base, V3.sub(jt(b + i), jt(0))); for (c in 0 until 3) o[(b + i) * 3 + c] = o[c] + z[c] }
            for (i in Bones.UL2..Bones.TOES) { val m = b + i; val n = m - 1; val z = V3.at(r[n]!!, V3.sub(jt(m), jt(n))); for (c in 0 until 3) o[m * 3 + c] = o[n * 3 + c] + z[c] } }
        @Suppress("UNCHECKED_CAST") return Fk(this, r as Array<FloatArray>, o) }
    private companion object { val SF = floatArrayOf(.22f, .24f, .2f, .2f, .14f); val ST = floatArrayOf(.1f, .12f, .18f, .3f, .3f); val NT = floatArrayOf(.15f, .2f, .3f, .35f); val TH = floatArrayOf(28f, 38f, 60f); val FI = floatArrayOf(88f, 104f, 68f) }
}

/** Ossos posicionados. */
class Fk(val rest: Rest, val r: Array<FloatArray>, val o: FloatArray) {
    fun at(b: Int) = floatArrayOf(o[b * 3], o[b * 3 + 1], o[b * 3 + 2])
    /** Um ponto da postura parada levado junto com o osso b. */
    fun carry(b: Int, x: FloatArray) = V3.add(at(b), V3.at(r[b], V3.sub(x, rest.jt(b))))
    /** Leva os pontos v (e as direções n, se houver) para a pose. bi e bw: até 4 ossos e pesos (somam 255) por ponto. */
    fun skin(v: FloatArray, bi: ByteArray, bw: ByteArray, out: FloatArray, n: FloatArray? = null, nout: FloatArray? = null) { val m = FloatArray(Bones.N * 12); for (b in 0 until Bones.N) { val q = r[b]; val j = rest.jt(b); for (i in 0 until 3) { for (k in 0 until 3) m[b * 12 + i * 4 + k] = q[i * 3 + k] / 255; m[b * 12 + i * 4 + 3] = (o[b * 3 + i] - (q[i * 3] * j[0] + q[i * 3 + 1] * j[1] + q[i * 3 + 2] * j[2])) / 255 } }
        val t = FloatArray(12); val c = v.size / 3; for (i in 0 until c) { val g = i * 4; val w0 = bw[g].toInt() and 255; val b0 = bi[g] * 12; for (k in 0 until 12) t[k] = m[b0 + k] * w0; for (z in 1 until 4) { val w = bw[g + z].toInt() and 255; if (w == 0) break; val b = bi[g + z] * 12; for (k in 0 until 12) t[k] += m[b + k] * w }
            val x = v[i * 3]; val y = v[i * 3 + 1]; val s = v[i * 3 + 2]; out[i * 3] = t[0] * x + t[1] * y + t[2] * s + t[3]; out[i * 3 + 1] = t[4] * x + t[5] * y + t[6] * s + t[7]; out[i * 3 + 2] = t[8] * x + t[9] * y + t[10] * s + t[11]
            if (n != null && nout != null) { val a = n[i * 3]; val d = n[i * 3 + 1]; val e = n[i * 3 + 2]; nout[i * 3] = t[0] * a + t[1] * d + t[2] * e; nout[i * 3 + 1] = t[4] * a + t[5] * d + t[6] * e; nout[i * 3 + 2] = t[8] * a + t[9] * d + t[10] * e } } }
}

/** Leitor dos arquivos .mc e .m3d: diferenças em inteiros de tamanho variável. */
internal class Packed(s: InputStream, tag: String) { val b = s.readBytes(); var p = 4
    init { require(b.size > 32 && String(b, 0, 4, Charsets.US_ASCII) == tag) { "modelo 3D inválido" } }
    fun int() = ((b[p].toInt() and 255) or (b[p + 1].toInt() and 255 shl 8) or (b[p + 2].toInt() and 255 shl 16) or (b[p + 3].toInt() shl 24)).also { p += 4 }; fun float() = Float.fromBits(int())
    fun num(): Int { var r = 0; var h = 0; while (true) { val x = b[p++].toInt(); r = r or (x and 127 shl h); if (x >= 0) break; h += 7 }; return (r ushr 1) xor -(r and 1) }
    fun points(n: Int): FloatArray { val o = FloatArray(3) { float() }; val k = float(); val r = FloatArray(n * 3); for (c in 0 until 3) { var v = 0; for (i in 0 until n) { v += num(); r[i * 3 + c] = o[c] + v * k } }; return r }
    fun cols(n: Int, w: Int, top: Int): IntArray { val r = IntArray(n * w); for (c in 0 until w) { var v = 0; for (i in 0 until n) { v += num(); require(v in 0 until top) { "modelo 3D inválido" }; r[i * w + c] = v } }; return r }
    fun bytes(n: Int, w: Int): ByteArray { val r = ByteArray(n * w); for (c in 0 until w) for (i in 0 until n) r[i * w + c] = b[p++]; return r }
}

/** A família de corpos: um corpo médio mais as variações. Também guarda a malha e quanto cada ponto segue cada osso. */
class BodyKit(s: InputStream) {
    val nv: Int; val quads: IntArray; val planes: IntArray; val bi: ByteArray; val bw: ByteArray; /** O relevo dos músculos em cada ponto da malha alisada: massa e vão (em 0,04 mm) e o quanto o ponto é do peito. */ private val relief: ByteArray; private val nj: Int; private val k: Int; private val mean: FloatArray; private val coef: FloatArray; private val part: Array<ShortArray>
    init { val f = Packed(s, "MC03"); nv = f.int(); val nq = f.int(); val nb = f.int(); nj = nb + f.int(); k = f.int(); val np = f.int(); val nc = f.int(); require(nb == Bones.N && nv in 100..200_000 && nq in 100..200_000 && k in 1..200 && nc == 36 && np in 1..200_000) { "modelo 3D inválido" }
        mean = f.points(nv + nj); coef = FloatArray(108 * k) { f.float() }; part = Array(k) { val r = ShortArray((nv + nj) * 3); for (c in 0 until 3) { var v = 0; for (i in 0 until nv + nj) { v += f.num(); r[i * 3 + c] = v.toShort() } }; r }; bi = f.bytes(nv, 4); bw = f.bytes(nv, 4); quads = f.cols(nq, 4, nv); planes = f.cols(np, 3, nv); relief = f.bytes(nv + f.int() + nq, 3) }
    val mesh by lazy { Smooth(quads, nv) }
    /** Quanto a pele deste corpo sobe ou desce em cada ponto, em metros. t: 0 = pele lisa, 0,5 = em forma, 1 = atleta. Gordura, idade e forma feminina suavizam; músculo realça. */
    fun define(f: Figure, t: Float): FloatArray? { if (t <= .004f) return null; val fat = max(0f, f.weight); val old = ((f.age - 25) / 65).coerceIn(0f, 1f); val k = (.76f + .34f * f.muscle) * (1 - .74f * min(1f, fat)) * (1 + .15f * max(0f, -f.weight)) * (1 - .3f * old) * (1 - .3f * f.sex) * 4e-5f
        val big = k * 1.75f * t.pow(.9f); val thin = k * 1.6f * t.pow(1.7f); return FloatArray(relief.size / 3) { i -> (relief[i * 3] * big + relief[i * 3 + 1] * thin) * (1 - .95f * f.sex * (relief[i * 3 + 2].toInt() and 255) / 255f) } }
    /** Levanta a pele já posada (malha alisada) na direção de fora. low: os pontos antes de alisar. */
    fun raise(low: FloatArray, v: FloatArray, h: FloatArray) { val n = FloatArray(low.size); var q = 0; while (q < quads.size) { val a = quads[q] * 3; val b = quads[q + 1] * 3; val c = quads[q + 2] * 3; val d = quads[q + 3] * 3; val ux = low[c] - low[a]; val uy = low[c + 1] - low[a + 1]; val uz = low[c + 2] - low[a + 2]; val wx = low[d] - low[b]; val wy = low[d + 1] - low[b + 1]; val wz = low[d + 2] - low[b + 2]; val x = uy * wz - uz * wy; val y = uz * wx - ux * wz; val z = ux * wy - uy * wx; for (k in 0 until 4) { val i = quads[q + k] * 3; n[i] += x; n[i + 1] += y; n[i + 2] += z }; q += 4 }
        for (i in 0 until nv) { val o = i * 3; val l = max(1e-12f, sqrt(n[o] * n[o] + n[o + 1] * n[o + 1] + n[o + 2] * n[o + 2])); for (c in 0 until 3) n[o + c] /= l }
        val m = FloatArray(v.size); mesh.run(n, m); for (i in h.indices) { val g = h[i]; if (g != 0f) { val o = i * 3; val l = g / max(1e-6f, sqrt(m[o] * m[o] + m[o + 1] * m[o + 1] + m[o + 2] * m[o + 2])); v[o] += m[o] * l; v[o + 1] += m[o + 1] * l; v[o + 2] += m[o + 2] * l } } }
    private fun three(m: Float) = floatArrayOf(max(0f, -m), 1 - abs(m), max(0f, m))
    /** Os pontos do corpo f. A altura pedida é a altura final, em cm. */
    fun rest(f: Figure, natural: Boolean = false): Rest { val w = FloatArray(108); val g = floatArrayOf(1 - f.sex, f.sex); val t = (f.age - 25) / 65; val a = floatArrayOf(1 - t, t); val m = three(f.muscle); val p = three(if (f.weight > 0) f.weight * 1.25f else f.weight * .88f); for (i in 0 until 36) w[i] = g[i / 18] * a[i / 9 % 2] * m[i / 3 % 3] * p[i % 3]
        val v = blend(w, true); fun tall(v: FloatArray): Float { var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE; var i = 1; while (i < nv * 3) { val y = v[i]; if (y < lo) lo = y; if (y > hi) hi = y; i += 3 }; return hi - lo }
        if (natural) return Rest(v.copyOf(nv * 3), v.copyOfRange(nv * 3, v.size), f)
        val h = FloatArray(108); val need = f.height / 100 - tall(v); val off = if (need < 0) 36 else 72; for (i in 0 until 36) h[off + i] = w[i]; val d = blend(h, false); val one = tall(FloatArray(v.size) { v[it] + d[it] }) - tall(v); val q = if (abs(one) < 1e-4f) 0f else (need / one).coerceIn(-.5f, 1.4f); for (i in v.indices) v[i] += d[i] * q
        return Rest(v.copyOf(nv * 3), v.copyOfRange(nv * 3, v.size), f) }
    private fun blend(w: FloatArray, base: Boolean): FloatArray { val r = if (base) mean.copyOf() else FloatArray(mean.size); for (c in 0 until k) { var s = 0f; for (i in 0 until 108) s += w[i] * coef[i * k + c]; s *= 5e-5f; if (abs(s) > 1e-10f) { val q = part[c]; for (i in r.indices) r[i] += q[i] * s } }; return r }
}

/** Alisa a malha de quadrados (Catmull-Clark, uma vez): quatro vezes mais faces, sem quinas. */
class Smooth(private val q: IntArray, private val nv: Int) {
    private val nq = q.size / 4; private val edge: IntArray; private val ne: Int; val idx: IntArray; val size: Int; private val val_: IntArray
    init { val n = q.size; val keys = LongArray(n) { i -> val a = q[i]; val b = q[i / 4 * 4 + (i + 1) % 4]; (min(a, b).toLong() shl 40) or (max(a, b).toLong() shl 20) or i.toLong() }; keys.sort(); val of = IntArray(n); val e = IntArray(n * 2); var c = -1; var last = -1L; for (k in keys) { val i = (k and 0xFFFFF).toInt(); if (k shr 20 != last) { last = k shr 20; c++; e[c * 4] = (k shr 40).toInt(); e[c * 4 + 1] = (k shr 20 and 0xFFFFF).toInt(); e[c * 4 + 2] = i / 4; e[c * 4 + 3] = i / 4 } else e[c * 4 + 3] = i / 4; of[i] = c }
        ne = c + 1; edge = e.copyOf(ne * 4); size = nv + ne + nq; val_ = IntArray(nv); for (i in 0 until ne) { val_[edge[i * 4]]++; val_[edge[i * 4 + 1]]++ }
        idx = IntArray(nq * 24); var o = 0; for (f in 0 until nq) for (k in 0 until 4) { val a = q[f * 4 + k]; val b = nv + of[f * 4 + k]; val m = nv + ne + f; val d = nv + of[f * 4 + (k + 3) % 4]; idx[o++] = a; idx[o++] = b; idx[o++] = m; idx[o++] = a; idx[o++] = m; idx[o++] = d } }
    fun run(v: FloatArray, out: FloatArray) { val fo = (nv + ne) * 3; val eo = nv * 3; java.util.Arrays.fill(out, 0, eo, 0f)
        for (f in 0 until nq) { val a = q[f * 4] * 3; val b = q[f * 4 + 1] * 3; val c = q[f * 4 + 2] * 3; val d = q[f * 4 + 3] * 3; for (k in 0 until 3) { val s = (v[a + k] + v[b + k] + v[c + k] + v[d + k]) / 4; out[fo + f * 3 + k] = s; out[a + k] += s; out[b + k] += s; out[c + k] += s; out[d + k] += s } }
        for (i in 0 until ne) { val a = edge[i * 4] * 3; val b = edge[i * 4 + 1] * 3; val f = fo + edge[i * 4 + 2] * 3; val g = fo + edge[i * 4 + 3] * 3; for (k in 0 until 3) { val s = v[a + k] + v[b + k]; out[eo + i * 3 + k] = (s + out[f + k] + out[g + k]) / 4; out[a + k] += s; out[b + k] += s } }
        for (i in 0 until nv) { val n = val_[i].toFloat(); for (k in 0 until 3) out[i * 3 + k] = (out[i * 3 + k] / n + (n - 3) * v[i * 3 + k]) / n } }
}
