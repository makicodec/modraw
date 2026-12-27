package app.nanquim.engine

import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** O corpo que se mexe: junta tipo de corpo, pose, aparência e detalhe, e devolve a malha pronta. Guarda o que não mudou, para arrastar ficar leve. Usado por uma linha de trabalho só. */
class Doll(val kit: BodyKit, private val open: () -> MuscleKit) {
    /** Um quadro pronto: a malha e onde ficaram os ossos, para os pontos de arrastar. */
    class Frame(val mesh: Mesh3, val fk: Fk, val stance: Stance, /** Só o corpo, sem cabelo. */ val plain: Mesh3 = mesh)
    /** O que se faz com a pele já posada: a folha dos riscos e o cabelo entram aqui. */ var dress: (Mesh3, Rest, Fk) -> Mesh3 = { m, _, _ -> m }
    private var fig: Figure? = null; private var red = false; private lateinit var rest: Rest; private val low = FloatArray(kit.nv * 3)
    private val mus by lazy { open() }; private var base: Relief.Out? = null; private var soft: Relief? = null; private var level = -1f; private var hills: FloatArray? = null; private var toneFor: Rest? = null; private var tone = -1f; private var shape: FloatArray? = null
    /** O corpo parado. Os músculos usam menos gordura e menos idade, por isso têm um corpo próprio. */
    fun rest(f: Figure, muscles: Boolean): Rest { if (fig != f || red != muscles) { rest = kit.rest(if (muscles) mus.figure(f) else f); fig = f; red = muscles; shape = null }; return rest }
    /** detail: na pele, a definição muscular; nos músculos à mostra, quantos aparecem separados. */
    fun pose(f: Figure, p: Stance, skin: Skin, detail: Float): Frame { val r = rest(f, skin == Skin.MUSCULOS); val k = r.fk(p); var plain: Mesh3? = null
        val m = when (skin) {
            Skin.SUPERFICIE -> { k.skin(r.v, kit.bi, kit.bw, low); val v = FloatArray(kit.mesh.size * 3); kit.mesh.run(low, v); if (toneFor !== r || tone != detail) { hills = kit.define(f, detail); toneFor = r; tone = detail }; hills?.let { kit.raise(low, v, it) }; val b = Mesh3.build(v, null, kit.mesh.idx, false); plain = b; dress(b, r, k) }
            Skin.PLANOS -> { k.skin(r.v, kit.bi, kit.bw, low); Mesh3.build(low.copyOf(), null, kit.planes, true) }
            Skin.MUSCULOS -> muscles(r, k, detail) }
        return Frame(m, k, p, plain ?: m) }
    private fun muscles(r: Rest, k: Fk, t: Float): Mesh3 { val u = mus; if (level != t) { base = if (t >= .995f) null else (soft ?: Relief(u.pos, Mesh3.build(u.pos, u.col, u.idx, false).nor, u.col, u.idx, .026f).also { soft = it }).at(t); level = t; shape = null }
        val b = base; val v = shape ?: u.shape(kit, r, b?.pos ?: u.pos).also { shape = it }; val o = FloatArray(v.size); if (b == null) { k.skin(v, u.bi, u.bw, o); return Mesh3.build(o, u.col, u.idx, false) }
        val n = FloatArray(v.size); k.skin(v, u.bi, u.bw, o, b.nor, n); return if (b.sharp <= 0f) Mesh3(o, n, b.col, u.idx) else Mesh3.build(o, b.col, u.idx, false).also { b.mix(it.nor, n) } }
}

/** Arquivo .stl (formato binário): o modelo como está na tela, em milímetros, com o z para cima e apoiado na mesa. */
object Stl {
    /** tall: altura da peça em mm. */
    fun write(o: OutputStream, m: Mesh3, tall: Float) { val k = tall / max(1e-6f, m.hi[1] - m.lo[1]); val cx = (m.lo[0] + m.hi[0]) / 2; val cz = (m.lo[2] + m.hi[2]) / 2; val p = m.pos; var n = 0
        val v = FloatArray(12); fun face(t: Int): Boolean { for (j in 0 until 3) { val g = m.idx[t + j] * 3; v[3 + j * 3] = (p[g] - cx) * k; v[4 + j * 3] = -(p[g + 2] - cz) * k; v[5 + j * 3] = (p[g + 1] - m.lo[1]) * k }
            val ux = v[6] - v[3]; val uy = v[7] - v[4]; val uz = v[8] - v[5]; val wx = v[9] - v[3]; val wy = v[10] - v[4]; val wz = v[11] - v[5]; val x = uy * wz - uz * wy; val y = uz * wx - ux * wz; val z = ux * wy - uy * wx; val l = sqrt(x * x + y * y + z * z); if (l < 1e-9f) return false; v[0] = x / l; v[1] = y / l; v[2] = z / l; return true }
        for (t in m.idx.indices step 3) if (face(t)) n++
        val b = ByteBuffer.allocate(50 * 1024).order(ByteOrder.LITTLE_ENDIAN); val h = ByteArray(80); "Modraw".toByteArray().copyInto(h); o.write(h); b.putInt(n); o.write(b.array(), 0, 4); b.clear()
        for (t in m.idx.indices step 3) if (face(t)) { for (x in v) b.putFloat(x); b.putShort(0); if (!b.hasRemaining()) { o.write(b.array()); b.clear() } }
        o.write(b.array(), 0, b.position()); o.flush() }
}
