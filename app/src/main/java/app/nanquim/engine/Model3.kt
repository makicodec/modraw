package app.nanquim.engine

import java.io.InputStream
import kotlin.math.*

/** Os três modelos e as três aparências. Os arquivos ficam em assets/modelos. */
enum class Body(val label: String, val file: String, val start: Float) { CABECA("Cabeça", "cabeca", 30f), MAO("Mão", "mao", 0f), CORPO("Corpo", "corpo", 25f) }
enum class Skin(val label: String, val tail: String) { SUPERFICIE("Superfície", ""), PLANOS("Planos", "-planos"), MUSCULOS("Músculos", "-musculos") }

/** Malha pronta para a placa de vídeo. y para cima, frente em +z, em metros, com a origem perto do meio do modelo. */
class Mesh3(val pos: FloatArray, val nor: FloatArray, val col: ByteArray?, val idx: IntArray, /** Lugar de cada ponto na folha de desenho (0 a 1), se o modelo aceita riscos. */ val uv: FloatArray? = null, /** Lugar de cada ponto na mecha de cabelo, 4 bytes por ponto; só zeros no corpo. */ val strand: ByteArray? = null, /** Onde começam os triângulos do cabelo. */ val hairAt: Int = idx.size, /** Fibras dos músculos, 8 bytes por ponto (ver MuscleKit.fib). */ val fib: ByteArray? = null) {
    val lo = FloatArray(3) { i -> var v = Float.MAX_VALUE; var k = i; while (k < pos.size) { v = min(v, pos[k]); k += 3 }; v }; val hi = FloatArray(3) { i -> var v = -Float.MAX_VALUE; var k = i; while (k < pos.size) { v = max(v, pos[k]); k += 3 }; v }
    /** A caixa que a câmera enquadra. Ao arrastar um ponto ela fica como estava, para o corpo não mudar de tamanho na tela. */
    var fitLo = lo; var fitHi = hi; /** Meio do couro cabeludo, para a faixa de brilho do cabelo desenhado. */ var crown: FloatArray? = null
    fun fit(m: Mesh3) { fitLo = m.fitLo; fitHi = m.fitHi }
    companion object {
        /** Lê o formato .m3d (diferenças em inteiros de tamanho variável). Com flat, cada triângulo ganha pontos próprios e fica chapado. */
        fun read(s: InputStream, flat: Boolean): Mesh3 {
            val b = s.readBytes(); var p = 4; require(b.size > 32 && String(b, 0, 4, Charsets.US_ASCII) == "MD31") { "modelo 3D inválido" }
            fun int() = ((b[p].toInt() and 255) or (b[p + 1].toInt() and 255 shl 8) or (b[p + 2].toInt() and 255 shl 16) or (b[p + 3].toInt() shl 24)).also { p += 4 }
            fun num(): Int { var r = 0; var h = 0; while (true) { val x = b[p++].toInt(); r = r or (x and 127 shl h); if (x >= 0) break; h += 7 }; return (r ushr 1) xor -(r and 1) }
            val nv = int(); val nt = int(); val tint = int() == 1; require(nv in 3..1_000_000 && nt in 1..2_000_000) { "modelo 3D inválido" }; val o = FloatArray(3) { Float.fromBits(int()) }; val k = Float.fromBits(int()); val pos = FloatArray(nv * 3)
            for (c in 0 until 3) { var v = 0; for (i in 0 until nv) { v += num(); pos[i * 3 + c] = o[c] + v * k } }
            val col = if (tint) ByteArray(nv * 4) else null; if (col != null) for (c in 0 until 3) { var v = 0; for (i in 0 until nv) { v += b[p++]; col[i * 4 + c] = v.toByte() } }
            var v = 0; val idx = IntArray(nt * 3) { v += num(); require(v in 0 until nv) { "modelo 3D inválido" }; v }; return build(pos, col, idx, flat)
        }
        fun build(pos: FloatArray, col: ByteArray?, idx: IntArray, flat: Boolean): Mesh3 {
            val nor = FloatArray(if (flat) idx.size * 3 else pos.size); val q = if (flat) FloatArray(idx.size * 3) else pos; val f = FloatArray(3); var t = 0
            while (t < idx.size) { val a = idx[t] * 3; val b = idx[t + 1] * 3; val c = idx[t + 2] * 3; val ux = pos[b] - pos[a]; val uy = pos[b + 1] - pos[a + 1]; val uz = pos[b + 2] - pos[a + 2]; val vx = pos[c] - pos[a]; val vy = pos[c + 1] - pos[a + 1]; val vz = pos[c + 2] - pos[a + 2]
                f[0] = uy * vz - uz * vy; f[1] = uz * vx - ux * vz; f[2] = ux * vy - uy * vx     // o tamanho é a área: faces maiores pesam mais na média
                for (j in 0 until 3) { val g = idx[t + j] * 3; val h = if (flat) (t + j) * 3 else g; for (c2 in 0 until 3) { nor[h + c2] += f[c2]; if (flat) q[h + c2] = pos[g + c2] } }; t += 3 }
            var i = 0; while (i < nor.size) { val l = sqrt(nor[i] * nor[i] + nor[i + 1] * nor[i + 1] + nor[i + 2] * nor[i + 2]); if (l > 1e-20f) { nor[i] /= l; nor[i + 1] /= l; nor[i + 2] /= l } else nor[i + 1] = 1f; i += 3 }
            return if (flat) Mesh3(q, nor, col?.let { s -> ByteArray(idx.size * 4) { s[idx[it / 4] * 4 + it % 4] } }, IntArray(idx.size) { it }) else Mesh3(pos, nor, col, idx)
        }
    }
}

/** Matrizes 4×4 em colunas, na ordem que o OpenGL espera. */
object M4 {
    fun mul(a: FloatArray, b: FloatArray) = FloatArray(16) { i -> val r = i % 4; val c = i / 4 * 4; a[r] * b[c] + a[r + 4] * b[c + 1] + a[r + 8] * b[c + 2] + a[r + 12] * b[c + 3] }
    /** Ponto transformado, já dividido pela profundidade. */
    fun at(m: FloatArray, x: Float, y: Float, z: Float): FloatArray { val w = m[3] * x + m[7] * y + m[11] * z + m[15]; return FloatArray(4) { if (it == 3) w else (m[it] * x + m[it + 4] * y + m[it + 8] * z + m[it + 12]) / w } }
}

/** Câmera em volta do modelo. yaw e pitch em graus; zoom 1 = modelo inteiro na tela; focal em mm, como numa câmera de quadro inteiro (36 × 24). */
class Cam3(var yaw: Float = 0f, var pitch: Float = 0f, var zoom: Float = 1f, var focal: Float = 70f, val at: FloatArray = FloatArray(3)) {
    companion object { const val NEAR = 15f; const val FAR = 200f; const val ZOOM = 60f }
    fun turn(dx: Float, dy: Float) { yaw = ((yaw + dx + 180f) % 360f + 360f) % 360f - 180f; pitch = (pitch + dy).coerceIn(-89f, 89f) }
    fun scale(k: Float) { zoom = (zoom * k).coerceIn(.4f, ZOOM) }
    /** Aproxima sem tirar do lugar o ponto que está em x, y, contados do meio da tela em alturas de tela (y para baixo). */
    fun scaleAt(k: Float, x: Float, y: Float, m: Mesh3, asp: Float) { val a = zoom; scale(k); val q = zoom / a - 1; pan(-x * q, -y * q, m, asp) }
    private fun rot(): FloatArray { val a = yaw * PI.toFloat() / 180; val b = pitch * PI.toFloat() / 180; val ca = cos(a); val sa = sin(a); val cb = cos(b); val sb = sin(b); return floatArrayOf(ca, sb * sa, -cb * sa, 0f, 0f, cb, sb, 0f, sa, -sb * ca, cb * ca, 0f, 0f, 0f, 0f, 1f) }
    /** Altura visível no plano do alvo, em metros. */
    fun frame(m: Mesh3, asp: Float): Float { val a = m.fitLo; val b = m.fitHi; val h = b[1] - a[1]; val w = hypot(b[0] - a[0], b[2] - a[2]).coerceAtMost(max(b[0] - a[0], b[2] - a[2]) * 1.15f); return max(h, w / asp) * 1.2f / zoom }
    /** Desloca o alvo por uma parte da altura da tela; o alvo não sai da caixa do modelo. */
    fun pan(dx: Float, dy: Float, m: Mesh3, asp: Float) { val r = rot(); val f = frame(m, asp); for (i in 0 until 3) at[i] = (at[i] - (r[i * 4] * dx - r[i * 4 + 1] * dy) * f).coerceIn(m.fitLo[i], m.fitHi[i]) }
    fun center(m: Mesh3) { m.fitLo = m.lo; m.fitHi = m.hi; for (i in 0 until 3) at[i] = (m.lo[i] + m.hi[i]) / 2; zoom = 1f }
    class View(val v: FloatArray, val p: FloatArray, val dist: Float, val half: Float, val deep: Float) {
        /** Onde o ponto do modelo aparece: x e y de 0 a 1 (y para baixo) e a distância até a câmera. */
        fun screen(x: FloatArray): FloatArray { val q = M4.at(v, x[0], x[1], x[2]); val s = M4.at(p, q[0], q[1], q[2]); return floatArrayOf((s[0] + 1) / 2, (1 - s[1]) / 2, -q[2]) }
        /** O ponto do modelo que aparece em x, y (de 0 a 1) a essa distância da câmera. */
        fun world(x: Float, y: Float, deep: Float): FloatArray { val cx = (x * 2 - 1) * deep / p[0] - v[12]; val cy = (1 - y * 2) * deep / p[5] - v[13]; val cz = -deep - v[14]; return FloatArray(3) { v[it * 4] * cx + v[it * 4 + 1] * cy + v[it * 4 + 2] * cz } }
    }
    /** Mudar a distância focal afasta ou aproxima a câmera e o modelo continua do mesmo tamanho. A câmera nunca entra no modelo: no zoom forte, quem aproxima é a lente. */
    fun view(m: Mesh3, asp: Float): View {
        val r = rot(); val f = frame(m, asp); val small = if (asp >= 1f) f else f * asp; var deep = 0f; var back = 0f; var near = 0f; for (i in 0 until 3) { val z = r[i * 4 + 2]; val a = z * (m.lo[i] - at[i]); val b = z * (m.hi[i] - at[i]); deep += max(a, b); back += min(a, b); near += max(z * (m.fitLo[i] - at[i]), z * (m.fitHi[i] - at[i])) }
        val t = 12f / focal; val dist = max(small / (2 * t), near * 1.08f + .01f); val h = f / 2; val n = max((dist - deep) * .8f, dist * .02f); val z = dist - back * 1.05f + .01f
        val v = r.copyOf(); for (i in 0 until 3) v[12 + i] = -(r[i] * at[0] + r[4 + i] * at[1] + r[8 + i] * at[2]); v[14] -= dist
        val p = FloatArray(16); p[5] = dist / h; p[0] = p[5] / asp; p[10] = -(z + n) / (z - n); p[14] = -2 * z * n / (z - n); p[11] = -1f; return View(v, p, dist, h, max(deep, -back))
    }
}

/** Luz principal, presa a quem olha: girar o modelo não muda o lado da luz. az: 0 = da frente, negativo = da esquerda, 180 = de trás. alt: 90 = de cima. */
class Lamp(var az: Float = -45f, var alt: Float = 40f, var power: Float = 1f, var hard: Float = .6f, var soft: Float = .25f) {
    /** Direção até a luz, no espaço da câmera. */
    fun dir(): FloatArray { val a = az * PI.toFloat() / 180; val b = alt * PI.toFloat() / 180; return floatArrayOf(sin(a) * cos(b), sin(b), cos(a) * cos(b)) }
    /** Câmera da luz: leva um ponto do espaço da câmera para o mapa de sombra (0 a 1). Cobre só o que aparece na tela, para a sombra não perder nitidez de perto. */
    fun map(m: Mesh3, v: Cam3.View, asp: Float): Pair<FloatArray, Float> {
        val l = dir(); val u = if (abs(l[1]) > .95f) floatArrayOf(0f, 0f, -1f) else floatArrayOf(0f, 1f, 0f); val x = norm(cross(u, l)); val y = cross(l, x)
        val c = M4.at(v.v, (m.lo[0] + m.hi[0]) / 2, (m.lo[1] + m.hi[1]) / 2, (m.lo[2] + m.hi[2]) / 2); val big = .5f * sqrt((0 until 3).sumOf { ((m.hi[it] - m.lo[it]).toDouble()).pow(2) }).toFloat() * 1.02f; val near = hypot(hypot(v.half * 1.25f, v.half * asp * 1.25f), v.deep)
        val r: Float; val o: FloatArray; if (near < big) { r = near; o = floatArrayOf(0f, 0f, -v.dist) } else { r = big; o = c }
        fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        val s = .5f / r; val d = .5f / big; val q = FloatArray(16); for (i in 0 until 3) { q[i * 4] = x[i] * s; q[i * 4 + 1] = y[i] * s; q[i * 4 + 2] = -l[i] * d }; q[12] = .5f - dot(x, o) * s; q[13] = .5f - dot(y, o) * s; q[14] = .5f + dot(l, c) * d; q[15] = 1f; return q to r
    }
    private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun norm(a: FloatArray): FloatArray { val l = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); return FloatArray(3) { a[it] / l } }
    fun set(p: Ready) { az = p.az; alt = p.alt; power = p.power; hard = p.hard; soft = p.soft }
    enum class Ready(val label: String, val az: Float, val alt: Float, val power: Float, val hard: Float, val soft: Float) { FRONTAL("Frontal", 0f, 12f, 1f, .5f, .2f), QUARENTA("45°", -45f, 45f, 1.1f, .6f, .2f), LATERAL("Lateral", -90f, 8f, 1.15f, .7f, .15f), CONTRA("Contraluz", 142f, 35f, 1.9f, .7f, .15f), BAIXO("De baixo", 0f, -65f, 1.1f, .6f, .15f) }
}

/** Tudo o que está na tela do modelo, para voltar igual na próxima vez. */
class Scene3(var body: Body = Body.CABECA, var skin: Skin = Skin.SUPERFICIE, val cam: Cam3 = Cam3(Body.CABECA.start), val lamp: Lamp = Lamp()) {
    var figure = Figure.Kind.MULHER.f; /** A pose; null = ainda em pé, sem ninguém ter mexido. */ var stance: Stance? = null; /** Detalhe dos músculos à mostra, de 0 a 1. */ var detail = 1f; /** Definição muscular na pele: 0 = lisa, 0,5 = em forma, 1 = atleta. */ var tone = .4f
    /** Pintura dos músculos, linhas de contorno e nomes na tela. */ var look = Coat.NATURAL; var lines = false; var names = false; /** O músculo tocado; -1 = nenhum. */ var sel = -1
    /** O medidor que vale para a aparência atual. */ val fine get() = if (skin == Skin.MUSCULOS) detail else tone
    /** A escultura antiga, que não se mexe. */ var statue = false; /** Pontos de arrastar à vista. */ var grips = true; /** Pés presos no chão. */ var feet = true
    /** Nome do penteado; null = sem cabelo. */ var hair: String? = null; var tint = Hair.Color.CASTANHO.rgb; /** Realismo do cabelo: 0 = desenho, 1 = real. */ var real = Hair.REAL
    /** O corpo que se mexe está na tela. */ val doll get() = body == Body.CORPO && !statue
    val file get() = "modelos/${body.file}${skin.tail}.${if (skin == Skin.MUSCULOS) "mc" else "m3d"}"; val name get() = "${body.label} 3D, ${skin.label.lowercase()}"
    private fun bit(b: Boolean) = if (b) 1 else 0
    fun write() = (listOf(body.name, skin.name, cam.yaw, cam.pitch, cam.focal, lamp.az, lamp.alt, lamp.power, lamp.hard, lamp.soft) + listOf(figure.run { "$sex,$age,$muscle,$weight,$height" }, stance?.write() ?: "-", detail, bit(statue), bit(grips), bit(feet), hair?.replace(' ', '_') ?: "-", tint, tone, real, look.name, bit(lines), bit(names))).joinToString(" ")
    companion object {
        fun read(s: String?): Scene3 { val o = Scene3(); val t = s?.split(' ') ?: return o; try { val f = t.subList(2, min(10, t.size)).map { it.toFloat() }; if (f.size != 8 || f.any { !it.isFinite() }) return o; o.body = Body.valueOf(t[0]); o.skin = Skin.valueOf(t[1]); o.cam.yaw = f[0].coerceIn(-180f, 180f); o.cam.pitch = f[1].coerceIn(-89f, 89f); o.cam.focal = f[2].coerceIn(Cam3.NEAR, Cam3.FAR); o.lamp.az = f[3].coerceIn(-180f, 180f); o.lamp.alt = f[4].coerceIn(-90f, 90f); o.lamp.power = f[5].coerceIn(0f, 2f); o.lamp.hard = f[6].coerceIn(0f, 1f); o.lamp.soft = f[7].coerceIn(0f, 1f)
            if (t.size >= 16) { val g = t[10].split(',').map { it.toFloat() }; if (g.size == 5 && g.all { it.isFinite() }) o.figure = Figure(g[0], g[1], g[2], g[3], g[4]).fix(); o.stance = Stance.read(t[11]); t[12].toFloat().let { if (it.isFinite()) o.detail = it.coerceIn(0f, 1f) }; o.statue = t[13] == "1"; o.grips = t[14] == "1"; o.feet = t[15] == "1" }; if (t.size >= 18) { o.hair = t[16].takeIf { it != "-" }?.replace('_', ' '); o.tint = t[17].toInt() and 0xffffff }; if (t.size >= 19) t[18].toFloat().let { if (it.isFinite()) o.tone = it.coerceIn(0f, 1f) }; if (t.size >= 20) t[19].toFloat().let { if (it.isFinite()) o.real = it.coerceIn(0f, 1f) }; if (t.size >= 23) { o.look = Coat.valueOf(t[20]); o.lines = t[21] == "1"; o.names = t[22] == "1" } } catch (e: IllegalArgumentException) { return Scene3() }; return o }
    }
}
