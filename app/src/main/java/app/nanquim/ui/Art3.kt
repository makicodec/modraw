package app.nanquim.ui

import android.opengl.GLES30.*
import app.nanquim.engine.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Lê da placa de vídeo, por pixel, o que o desenho precisa: distância, direção da superfície, cor própria e luz. É um passe à parte: não muda nada no Stage3. */
object Art3 {
    private const val VS = "#version 300 es\nlayout(location=0) in vec3 p; layout(location=1) in vec3 n; layout(location=2) in vec4 c; layout(location=4) in vec4 g; uniform mat4 uV,uP; out highp vec4 vg; out highp vec3 vp,vn; out highp vec4 vc; void main(){ vec4 q=uV*vec4(p,1.); vp=q.xyz; vn=mat3(uV)*n; vc=c; vg=g; gl_Position=uP*q; }"
    // a distância vai em três bytes, para funcionar em qualquer aparelho com OpenGL ES 3
    private const val FS = """#version 300 es
precision highp float;
in vec4 vg; uniform float uH;${Fios.GL}
in vec3 vp,vn; in vec4 vc; layout(location=0) out vec4 a; layout(location=1) out vec4 b; layout(location=2) out vec4 c; uniform vec2 uR; uniform float uI;
void main(){ if(uH>=0.&&vg.w>.001&&fio(vg,vc.a*2.55,uH).z<.5) discard; vec3 N=normalize(vn); if(!gl_FrontFacing) N=-N; a=vec4(N*.5+.5,uI); float t=clamp((-vp.z-uR.x)/(uR.y-uR.x),0.,.999999); vec3 e=fract(t*vec3(1.,255.,65025.)); e.xy-=e.yz/255.; b=vec4(e,1.); c=vc; }"""

    /** Várias malhas numa só, para a sombra de uma cair na outra. A malha sem cor própria leva o tom neutro do Stage3 e fica marcada no quarto byte. */
    fun join(ms: List<Mesh3>): Mesh3 { if (ms.size == 1) return ms[0]; val n = ms.sumOf { it.pos.size }; val pos = FloatArray(n); val nor = FloatArray(n); val idx = IntArray(ms.sumOf { it.idx.size }); val tint = ms.any { it.col != null }; val col = if (tint) ByteArray(n / 3 * 4) else null; var a = 0; var b = 0
        for (m in ms) { System.arraycopy(m.pos, 0, pos, a, m.pos.size); System.arraycopy(m.nor, 0, nor, a, m.nor.size); val v = a / 3; for (i in m.idx) idx[b++] = i + v; if (col != null) for (i in 0 until m.pos.size / 3) { val o = (v + i) * 4; val c = m.col; if (c != null) { for (k in 0 until 3) col[o + k] = c[i * 4 + k] } else { col[o] = 166.toByte(); col[o + 1] = 162.toByte(); col[o + 2] = 155.toByte(); col[o + 3] = -1 } }; a += m.pos.size }
        return Mesh3(pos, nor, col, idx) }
    /** Lado médio dos triângulos, em px. */
    private fun grain(m: Mesh3, v: Cam3.View, h: Int): Float { var s = 0.0; var n = 0; var t = 0; while (t < m.idx.size) { val a = m.idx[t] * 3; val b = m.idx[t + 1] * 3; val x = m.pos[a] - m.pos[b]; val y = m.pos[a + 1] - m.pos[b + 1]; val z = m.pos[a + 2] - m.pos[b + 2]; s += sqrt(x * x + y * y + z * z); n++; t += 9 }; return (s / max(1, n)).toFloat() * h / (2 * v.half) }

    /** Tira a vista como ela está na tela, com o lado maior em px. ms: tudo o que aparece (corpo, cabelo…); sem nada, o modelo da tela. Chame na linha da tela; done volta nela. */
    fun take(v: View3, s: Scene3, px: Int = 1600, ms: List<Mesh3>? = null, cuts: List<Cut> = emptyList(), done: (Shot2?) -> Unit) { val main = v.stage.mesh; if (main == null || v.width == 0 || v.height == 0) return done(null); val k = min(px, 2048) / max(v.width, v.height).toFloat(); val w = max(1, (v.width * k).roundToInt()); val h = max(1, (v.height * k).roundToInt()); val t = Shot3(main, s, w / h.toFloat(), true, true)
        v.queueEvent { val r = try { shoot(v.stage, if (ms.isNullOrEmpty()) listOf(main) else ms, t, w, h, cuts) } catch (e: OutOfMemoryError) { null } catch (e: IllegalStateException) { android.util.Log.e("Modraw", "vista: ${e.message}"); null }; v.post { v.requestRender(); done(r) } } }

    /** Roda na linha da placa de vídeo. */
    fun shoot(stage: Stage3, ms: List<Mesh3>, t: Shot3, w: Int, h: Int, cuts: List<Cut> = emptyList()): Shot2? { val m = join(ms); val photo = stage.photo(m, t, w, h) ?: return null; val o = Shot2(w, h, t.view, m.lo, m.hi, t.soft, t.power, grain(m, t.view, h), cuts)
        val n = m.pos.size / 3; val fb = IntArray(1); val rb = IntArray(4); val bufs = IntArray(3); val va = IntArray(1); var prog = 0; while (glGetError() != GL_NO_ERROR) { }
        val p = t.view.p; val near = p[14] / (p[10] - 1); val far = (p[14] / (p[10] + 1)).let { if (it.isFinite() && it > near) it else t.view.dist + t.view.deep * 2 }
        try { prog = program(); glGenVertexArrays(1, va, 0); glGenBuffers(3, bufs, 0); glBindVertexArray(va[0])
            val b = ByteBuffer.allocateDirect(n * 28).order(ByteOrder.nativeOrder()); for (i in 0 until n) { for (c in 0 until 3) b.putFloat(m.pos[i * 3 + c]); for (c in 0 until 3) b.putFloat(m.nor[i * 3 + c]); val c = m.col; if (c != null) b.put(c, i * 4, 4) else b.putInt(-1) }; b.position(0); val x = ByteBuffer.allocateDirect(m.idx.size * 4).order(ByteOrder.nativeOrder()); x.asIntBuffer().put(m.idx)
            glBindBuffer(GL_ARRAY_BUFFER, bufs[0]); glBufferData(GL_ARRAY_BUFFER, b.capacity(), b, GL_STREAM_DRAW); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, bufs[1]); glBufferData(GL_ELEMENT_ARRAY_BUFFER, x.capacity(), x, GL_STREAM_DRAW)
            glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 28, 0); glEnableVertexAttribArray(1); glVertexAttribPointer(1, 3, GL_FLOAT, false, 28, 12); glEnableVertexAttribArray(2); glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 28, 24)
            // o cabelo some nos mesmos pontos em que some na foto
            val g = m.strand; if (g != null) { val q = ByteBuffer.allocateDirect(g.size).order(ByteOrder.nativeOrder()); q.put(g); q.position(0); glBindBuffer(GL_ARRAY_BUFFER, bufs[2]); glBufferData(GL_ARRAY_BUFFER, g.size, q, GL_STREAM_DRAW); glEnableVertexAttribArray(4); glVertexAttribPointer(4, 4, GL_UNSIGNED_BYTE, true, 4, 0) } else glVertexAttrib4f(4, 0f, 0f, 0f, 0f)
            glGenFramebuffers(1, fb, 0); glGenRenderbuffers(4, rb, 0); glBindFramebuffer(GL_FRAMEBUFFER, fb[0])
            for (i in 0..3) { glBindRenderbuffer(GL_RENDERBUFFER, rb[i]); glRenderbufferStorage(GL_RENDERBUFFER, if (i < 3) GL_RGBA8 else GL_DEPTH_COMPONENT24, w, h); glFramebufferRenderbuffer(GL_FRAMEBUFFER, if (i < 3) GL_COLOR_ATTACHMENT0 + i else GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, rb[i]) }
            glDrawBuffers(3, intArrayOf(GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1, GL_COLOR_ATTACHMENT2), 0); if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) return null
            glViewport(0, 0, w, h); glDisable(GL_BLEND); glDisable(GL_CULL_FACE); glDisable(GL_DITHER); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDepthMask(true); glClearColor(0f, 0f, 0f, 0f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT); glUseProgram(prog)
            glUniformMatrix4fv(glGetUniformLocation(prog, "uV"), 1, false, t.view.v, 0); glUniformMatrix4fv(glGetUniformLocation(prog, "uP"), 1, false, p, 0); glUniform2f(glGetUniformLocation(prog, "uR"), near, far); glUniform1f(glGetUniformLocation(prog, "uH"), if (g != null) t.real else -1f); var from = 0; for ((i, q) in ms.withIndex()) { glUniform1f(glGetUniformLocation(prog, "uI"), min(i, 255) / 255f); glDrawElements(GL_TRIANGLES, q.idx.size, GL_UNSIGNED_INT, from * 4); from += q.idx.size }
            glPixelStorei(GL_PACK_ALIGNMENT, 1); val r = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()); val row = ByteArray(w * 4)
            for (i in 0..2) { glReadBuffer(GL_COLOR_ATTACHMENT0 + i); r.position(0); glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, r); for (y in 0 until h) { r.position((h - 1 - y) * w * 4); r.get(row); val at = y * w; for (xx in 0 until w) { val k = xx * 4; val e = at + xx; val c0 = row[k].toInt() and 255; val c1 = row[k + 1].toInt() and 255; val c2 = row[k + 2].toInt() and 255; val c3 = row[k + 3].toInt() and 255     // o OpenGL lê de baixo para cima
                when (i) { 0 -> { o.nor[e * 3] = (c0 - 127.5f).roundToInt().coerceIn(-127, 127).toByte(); o.nor[e * 3 + 1] = (c1 - 127.5f).roundToInt().coerceIn(-127, 127).toByte(); o.nor[e * 3 + 2] = (c2 - 127.5f).roundToInt().coerceIn(-127, 127).toByte(); o.part[e] = c3.toByte() }
                    1 -> if (c3 > 0) o.z[e] = near + (far - near) * (c0 / 255f + c1 / 65025f + c2 / 16581375f)
                    else -> o.tint[e] = if (c3 > 127) -1 else argb(255, c0, c1, c2) } } } }
            if (glGetError() != GL_NO_ERROR) return null
        } finally { glBindFramebuffer(GL_FRAMEBUFFER, 0); glBindVertexArray(0); glBindBuffer(GL_ARRAY_BUFFER, 0); glUseProgram(0); glEnable(GL_DITHER); glDeleteFramebuffers(1, fb, 0); glDeleteRenderbuffers(4, rb, 0); glDeleteBuffers(3, bufs, 0); glDeleteVertexArrays(1, va, 0); if (prog != 0) glDeleteProgram(prog) }
        val c = IntArray(w * h); photo.getPixels(c, 0, w, 0, 0, w, h); photo.recycle(); light(o, c); return o }

    private val lin = FloatArray(256) { val c = it / 255f; if (c <= .04045f) c / 12.92f else ((c + .055f) / 1.055f).pow(2.4f) }
    /** Tira da foto a cor do objeto e sobra só a luz que chega em cada ponto. Contrário das contas de cor do Stage3. */
    internal fun light(o: Shot2, c: IntArray) { val w = o.w; val h = o.h
        fun raw(v: Int): Float { val x = lin[v]; return if (x <= .7f) x else .7f - .3f * ln(max(.004f, (1 - x) / .3f)) }
        fun own(v: Int): Float { return min((v / 255f).pow(2.2f) * 1.55f, 1f) }
        val hit = BooleanArray(w * h); Par.rows(h) { y -> for (x in 0 until w) { val i = y * w + x; if (o.z[i] == 0f) continue; val q = c[i]; val t = o.tint[i]; val a = if (t == -1) .57f else max(.02f, .3f * own(t shr 16 and 255) + .59f * own(t shr 8 and 255) + .11f * own(t and 255)); val l = .3f * raw(q shr 16 and 255) + .59f * raw(q shr 8 and 255) + .11f * raw(q and 255); o.lit[i] = (l / a * 4096).toInt().coerceIn(0, 32767).toShort()
            // na beirada a foto já vem misturada com o fundo: esse pixel copia a luz do vizinho de dentro
            hit[i] = x > 0 && x < w - 1 && y > 0 && y < h - 1 && o.z[i - 1] > 0 && o.z[i + 1] > 0 && o.z[i - w] > 0 && o.z[i + w] > 0 } }
        for (y in 1 until h - 1) for (x in 1 until w - 1) { val i = y * w + x; if (o.z[i] == 0f || hit[i]) continue; for (d in intArrayOf(-1, 1, -w, w, -w - 1, -w + 1, w - 1, w + 1)) if (hit[i + d]) { o.lit[i] = o.lit[i + d]; break } } }
    private fun program(): Int { val p = glCreateProgram(); for ((k, s) in listOf(GL_VERTEX_SHADER to VS, GL_FRAGMENT_SHADER to FS)) { val i = glCreateShader(k); glShaderSource(i, s); glCompileShader(i); val r = IntArray(1); glGetShaderiv(i, GL_COMPILE_STATUS, r, 0); check(r[0] != 0) { "sombreador: " + glGetShaderInfoLog(i) }; glAttachShader(p, i); glDeleteShader(i) }; glLinkProgram(p); val r = IntArray(1); glGetProgramiv(p, GL_LINK_STATUS, r, 0); check(r[0] != 0) { "sombreador: " + glGetProgramInfoLog(p) }; return p }
}
