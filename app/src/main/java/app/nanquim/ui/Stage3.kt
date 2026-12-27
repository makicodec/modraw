package app.nanquim.ui

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.view.*
import app.nanquim.engine.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.*
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** O que a placa de vídeo precisa para um quadro. Calculado na tela principal e entregue pronto. */
class Shot3(m: Mesh3, s: Scene3, asp: Float, val fine: Boolean, /** Para virar desenho: os fios marcam menos a luz. */ val calm: Boolean = false) { val real = s.real; /** Detalhe das fibras, músculo tocado, cores de estudo e linhas de contorno. */ val flesh = floatArrayOf(s.detail, s.sel.toFloat(), if (s.look == Coat.CORES) 1f else 0f, if (s.lines) 1f else 0f)
    val view = s.cam.view(m, asp); val dir = s.lamp.dir(); val power = s.lamp.power; val hard = s.lamp.hard; val soft = s.lamp.soft; val map: FloatArray; val range: Float; val depth: Float; val blur: Float
    init { val (q, r) = s.lamp.map(m, view, asp); map = q; range = r; val d = sqrt((0 until 3).sumOf { (m.hi[it] - m.lo[it]).toDouble().pow(2) }).toFloat() * 1.02f; depth = 1 / d; val big = min(d, .6f); blur = big * (.075f * (1 - hard).pow(1.6f) + .003f) }
}

/** As contas do cabelo na placa de vídeo. g traz o lugar na mecha (lado, altura, largura e número); R é o realismo.
 * Os fios nascem de um ruído esticado ao longo da mecha. De longe ele some aos poucos, para não cintilar. */
internal object Fios { const val GL = """
float ha(vec2 p){ vec3 q=fract(vec3(p.xyx)*.1031); q+=dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }
float ruido(vec2 p){ vec2 i=floor(p); vec2 f=p-i; f=f*f*(3.-2.*f); return mix(mix(ha(i),ha(i+vec2(1.,0.)),f.x),mix(ha(i+vec2(0.,1.)),ha(i+vec2(1.,1.)),f.x),f.y); }
float ruido3(vec3 p){ float z=floor(p.z); float f=p.z-z; f=f*f*(3.-2.*f); return mix(ruido(p.xy+z*17.3),ruido(p.xy+z*17.3+17.3),f); }
/* x: tom do fio; y: desvio do brilho; z: quanto do ponto está coberto (0 a 1) */
vec3 fio(vec4 g,float dens,float R){ float r=smoothstep(.15,1.,R); float s=floor(g.w*255.+.5);
 if(s>254.5){ vec3 q=g.xyz*300.; float w=length(fwidth(q)); float f=clamp(1.5-w*1.1,0.,1.); float n=mix(.5,ruido3(q*1.25),f); float m=mix(.5,ruido3(q*.35),clamp(1.5-w*.3,0.,1.)); return vec3((n-.5)*.55*r+(m-.5)*.3*r,0.,mix(1.,clamp((dens*2.6-n-.25)*2.2+.5,0.,1.),smoothstep(.2,.6,R))); }
 float hw=max(g.z*25.5,.3); float a=g.x*hw*2.; float w=fwidth(a)+1e-4; float b=a+s*41.+(ruido(vec2(s*3.7,g.y*5.))-.5)*hw*.7*r; float f1=clamp(1.45-w/.42,0.,1.); float f2=clamp(1.5-w/1.9,0.,1.);
 float n1=ruido(vec2(b/.42,g.y*6.+s)); float n2=ruido(vec2(b/1.9,g.y*3.5+s*2.)); float e=min(g.x,1.-g.x)*2.; float t=clamp((1.-g.y)/.30,0.,1.); float d=min(smoothstep(-.12,.62,e)*1.25,mix(.30,1.25,t)); float n=clamp((mix(.5,n1,f1)*.55+mix(.5,n2,f2)*.45-.5)*1.7+.5,0.,1.);
 float soft=max(max(f1,f2)*.16,.06)+(1.-max(f1,f2))*.5; return vec3((n1-.5)*f1*.95*r+(n2-.5)*f2*.85*r,(n1-.5)*f1*.5+(n2-.5)*f2*.5,mix(1.,clamp((d-n)/soft*.5+.5,0.,1.),smoothstep(.22,.62,R))); }""" }

/** Desenha o modelo com OpenGL ES 3, sem biblioteca. Um passe faz o mapa de sombra da luz principal, outro pinta. */
class Stage3(private val fail: (String) -> Unit) : GLSurfaceView.Renderer {
    @Volatile var mesh: Mesh3? = null; @Volatile var shot: Shot3? = null; @Volatile var back = 0
    /** PELE: desenho sobre o corpo; nulo = sem textura. */ @Volatile var skin: Skin2D? = null; private val tex = SkinTex()
    private var on: Mesh3? = null; private var vao = 0; private var bufs = IntArray(2); private var n = 0; private var paint = 0; private var wig = 0; private var meat = 0; private var fbo = 0; private var fib: ByteArray? = null; private var dark = 0; private var sbo = 0; private var strand: ByteArray? = null; private var sfbo = 0; private var stex = 0; private var size = 0; private var w = 1; private var h = 1; private var ready = false
    /** Aparelho mais lento: menos amostras na sombra enquanto o modelo se move. A imagem parada continua na melhor qualidade. */
    private var level = 0; private var last = 0L; private var sum = 0L; private var count = 0; val pace get() = level
    private fun vs(hair: Boolean, meat: Boolean = false) = "#version 300 es\nlayout(location=0) in vec3 p; layout(location=1) in vec3 n; layout(location=2) in vec4 c; layout(location=3) in vec2 t; ${if (hair) "layout(location=4) in vec4 g; out highp vec4 vg; out float va;" else if (meat) "layout(location=5) in vec2 g; layout(location=6) in vec4 e; out highp vec2 vf; out highp vec4 ve;" else ""} out vec2 vt; uniform mat4 uV,uP; uniform vec4 uC; out vec3 vp,vn,vc; void main(){ vt=t; ${if (hair) "vg=g; va=c.a*2.55;" else if (meat) "vf=g*.04; ve=e;" else ""} vec4 q=uV*vec4(p,1.); vp=q.xyz; vn=mat3(uV)*n; vc=uC.a>.5?uC.rgb:min(pow(c.rgb,vec3(2.2))*1.55,vec3(1.)); gl_Position=uP*q; }"
    private fun fs(hair: Boolean, meat: Boolean = false) = """#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 vp,vn,vc; out vec4 o; uniform vec3 uL; uniform vec4 uI; uniform mat4 uS; uniform vec4 uB; uniform int uN; uniform sampler2DShadow uM; in vec2 vt; uniform sampler2D uK; uniform float uT; uniform vec3 uR,uQ;
${if (hair) "in vec4 vg; in float va;" + Fios.GL else if (meat) "in vec2 vf; in vec4 ve; uniform vec4 uF;" + Fios.GL else ""}
float sombra(vec3 N){ vec3 q=(uS*vec4(vp+N*uB.w,1.)).xyz; vec3 g=mat3(uS)*N; g.z=min(g.z,-uB.z*.15); float a=6.2831853*fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715)))); float sh=0.;
  for(int i=0;i<uN;i++){ float r=sqrt((float(i)+.5)/float(uN)); float t=a+float(i)*2.3999632; vec2 e=vec2(cos(t),sin(t))*r*uB.x; sh+=texture(uM,vec3(q.xy+e,q.z-uB.y*dot(e,g.xy)/g.z-uB.z*.0012)); }
  return sh/float(uN); }
void main(){ vec3 A=vc; vec3 N=normalize(vn); vec3 V=normalize(-vp); float v=dot(N,V); if(v<0.) N-=2.*v*V; ${if (meat) MEAT else ""} float d=dot(N,uL); vec3 c; ${if (hair) HAIR else BODY}
 c=mix(c,1.-exp(-(c-.7)/.3)*.3,step(.7,c)); o=vec4(mix(12.92*c,1.055*pow(max(c,1e-5),vec3(1./2.4))-.055,step(.0031308,c)),${if (hair) "clamp(f.z,0.,1.)" else "1."}); }"""
    private val vd = "#version 300 es\nlayout(location=0) in vec3 p; uniform mat4 uV,uS; void main(){ gl_Position=vec4((uS*(uV*vec4(p,1.))).xyz*2.-1.,1.); }"
    private val fd = "#version 300 es\nprecision mediump float; void main(){}"

    private companion object {
        /** Músculos: vf traz a posição através (x) e ao longo (y) das fibras, em mm; ve, o músculo, o tendão, a distância até a borda e a força dos feixes.
         * As fibras são três ruídos esticados, do fio ao feixe. Cada um some quando fica menor que um pixel, para não cintilar de longe, e aparece ao aproximar. */
        const val MEAT = """{ float id=floor(ve.x*255.+.5); float ta=ve.y; float D=ve.z*12.75; float bu=id==2.?0.:ve.w; float fb=smoothstep(.0,.1,bu)*smoothstep(.1,.75,uF.x); float w=fwidth(vf.x)+1e-4;
 float f1=clamp(1.5-w/.42,0.,1.),f2=clamp(1.5-w/1.2,0.,1.),f3=clamp(1.5-w/3.6,0.,1.); float r1=ruido(vec2(vf.x/.42+id*7.,vf.y/11.))-.5,r2=ruido(vec2(vf.x/1.25+id*3.,vf.y/26.))-.5,r3=ruido(vec2(vf.x/4.6+id,vf.y/75.))-.5; float bk=.35+bu*.65;
 float e=(r1*f1*.55+r2*f2*.95+r3*f3*1.15*bk)*fb; vec3 cr=vec3(.95,.86,.67); float mt=ta*(1.-ta)*4.*(1.-uF.z*.5); A=mix(A,cr,clamp(e*mt*2.2,0.,.8)); A*=clamp(1.+e*mix(.95,.34,ta),.25,1.8);
 float he=(r1*f1*.13+r2*f2*.42+r3*f3*1.5*bk)*fb*mix(1.,.55,ta)*.001; vec3 sx=dFdx(vp),sy=dFdy(vp); vec3 R1=cross(sy,N),R2=cross(N,sx); float dt=dot(sx,R1); vec3 gr=sign(dt)*(dFdx(he)*R1+dFdy(he)*R2); vec3 Nb=abs(dt)*N-gr; N=length(Nb)>1e-12?normalize(Nb):N;
 float px=fwidth(D); float sm=(1.-smoothstep(.1,max(.6,px*1.05),D))*mix(.74,.36,smoothstep(.4,1.5,px))+exp(-D*.5)*.27; A*=1.-sm*mix(.12,1.,uF.x)*(id==2.?.3:1.);
 if(uF.w>.5&&bu>.01){ float wu=fwidth(vf.y); float q=abs(fract(vf.y/8.)-.5)*8.; float lw=max(.3,wu*.8); A=mix(A,uF.z>.5?A*.22:vec3(.93,.80,.55),(1.-smoothstep(lw*.45,lw*1.25,q))*clamp(2.2-wu*.55,0.,1.)*.85); }
 if(uF.y>=0.){ if(abs(uF.y-id)>.5) A=mix(A,vec3(dot(A,vec3(.3,.59,.11))*.55+.05),.8); else A=min(A*1.18+.015,vec3(1.)); } }"""
        const val BODY = """if(uT>.5){ vec4 k=texture(uK,vt); if(k.a>.002) A=A*(1.-k.a)+pow(k.rgb/k.a,vec3(2.2))*k.a; } float w=(1.-uI.y)*.12; float k=max((d+w)/(1.+w),0.); k=pow(k,1.+w); float sh=k>0.?sombra(N):1.;
 vec3 H=normalize(uL+V); float s=pow(max(dot(N,H),0.),mix(10.,34.,uI.y))*.07*step(0.,d); float amb=uI.z*(.72+.34*N.y)*(.62+.5*max(dot(N,V),0.));
 c=A*(amb+uI.x*k*sh)+uI.x*s*sh;"""
        /** Cabelo: a luz desliza ao longo do fio. No desenho, sombra em dois tons e uma faixa de brilho; no real, dois brilhos suaves que acompanham os fios. */
        const val HAIR = """float R=uR.x; float calm=1.-.6*uR.y; vec3 f=fio(vg,va,R); if(f.z<uR.z) discard; float re=smoothstep(.1,.8,R); A=mix(A,mix(vec3(dot(A,vec3(.3,.59,.11))),A,.86)*.66,re)*max(.12,1.+f.x*calm);
 vec3 px=dFdx(vp),py=dFdy(vp); float ax=dFdx(vg.x),ay=dFdy(vg.x); vec3 T=px*ay-py*ax; float dt=dFdx(vg.y)*ay-dFdy(vg.y)*ax; float tl=length(T); T=tl>1e-9&&vg.w<.998?T/tl*(dt<0.?-1.:1.):normalize(cross(N,vec3(1.,.01,0.))); T=normalize(T-N*dot(T,N));
 float w=mix((1.-uI.y)*.12,.30,re); float k=max((d+w)/(1.+w),0.); float two=smoothstep(.16,.34,k)*.78+k*.18; float tl2=dot(T,uL); float kk=mix(k,k*sqrt(max(0.,1.-tl2*tl2))*1.18,.55*re); k=mix(two,kk,smoothstep(0.,.55,R)); float sh=k>0.?sombra(N):1.;
 vec3 H=normalize(uL+V); float face=smoothstep(-.05,.45,d)*smoothstep(-.1,.3,dot(N,V)+.15); vec3 T1=normalize(T+N*(f.y*.42*calm-.10)); vec3 T2=normalize(T+N*(f.y*.50*calm+.16)); float h1=dot(T1,H),h2=dot(T2,H); float s1=pow(max(0.,1.-h1*h1),mix(40.,120.,uI.y)*.5),s2=pow(max(0.,1.-h2*h2),26.);
 float zig=(ha(vec2(floor(vg.w*255.+.5),3.))-.5)*.05+(abs(fract(vg.x*2.)-.5)-.25)*.09; float ring=dot(normalize(vp-uQ),H)+zig; float band=smoothstep(.835,.845,ring)*smoothstep(.925,.915,ring-zig*1.6)*smoothstep(.1,.3,d)*step(vg.w,.998);
 vec3 glow=mix((A*.9+.10)*band*.8,(vec3(.05)+A*.75)*s1*(.55+.9*max(f.y+.5,0.))+A*.62*s2,re)*face*calm*(vg.w>.998?.3:1.); float amb=uI.z*(.72+.34*N.y)*(.62+.5*max(dot(N,V),0.));
 c=A*(amb+uI.x*k*sh)+uI.x*glow*sh;"""
    }

    override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) { on = null; ready = false; size = 0; vao = 0; sfbo = 0; stex = 0; last = 0; tex.lost()
        strand = null; sbo = 0; fib = null; fbo = 0; try { paint = program(vs(false), fs(false)); wig = program(vs(true), fs(true)); meat = program(vs(false, true), fs(false, true)); dark = program(vd, fd); ready = true } catch (e: IllegalStateException) { fail(e.message ?: "erro") } }
    private fun program(v: String, f: String): Int { val p = glCreateProgram(); for ((t, s) in listOf(GL_VERTEX_SHADER to v, GL_FRAGMENT_SHADER to f)) { val i = glCreateShader(t); glShaderSource(i, s); glCompileShader(i); val r = IntArray(1); glGetShaderiv(i, GL_COMPILE_STATUS, r, 0); check(r[0] != 0) { "sombreador: " + glGetShaderInfoLog(i) }; glAttachShader(p, i); glDeleteShader(i) }; glLinkProgram(p); val r = IntArray(1); glGetProgramiv(p, GL_LINK_STATUS, r, 0); check(r[0] != 0) { "sombreador: " + glGetProgramInfoLog(p) }; return p }
    override fun onSurfaceChanged(g: GL10?, a: Int, b: Int) { w = max(1, a); h = max(1, b) }
    private var made: IntArray? = null; private var flat = IntArray(0); private var raw: ByteBuffer? = null
    /** Leva a malha para a placa de vídeo. Enquanto o corpo se mexe só os pontos mudam, então a lista de triângulos fica como estava. */
    private fun upload(m: Mesh3) { if (vao == 0) { val v = IntArray(1); glGenVertexArrays(1, v, 0); vao = v[0]; glGenBuffers(2, bufs, 0); made = null }; val nv = m.pos.size / 3; if (flat.size < nv * 5) { flat = IntArray(nv * 5); raw = ByteBuffer.allocateDirect(nv * 20).order(ByteOrder.nativeOrder()) }
        val p = m.pos; val q = m.nor; val c = m.col; fun b(x: Float) = (x * 511).toInt() and 1023
        for (i in 0 until nv) { val o = i * 5; val g = i * 3; flat[o] = p[g].toRawBits(); flat[o + 1] = p[g + 1].toRawBits(); flat[o + 2] = p[g + 2].toRawBits(); flat[o + 3] = b(q[g]) or (b(q[g + 1]) shl 10) or (b(q[g + 2]) shl 20); flat[o + 4] = if (c == null) -1 else (c[i * 4].toInt() and 255) or (c[i * 4 + 1].toInt() and 255 shl 8) or (c[i * 4 + 2].toInt() and 255 shl 16) or (c[i * 4 + 3].toInt() shl 24) }
        val r = raw!!; r.clear(); r.asIntBuffer().put(flat, 0, nv * 5); r.limit(nv * 20); glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, bufs[0]); glBufferData(GL_ARRAY_BUFFER, nv * 20, r, GL_DYNAMIC_DRAW)
        if (made !== m.idx) { val x = ByteBuffer.allocateDirect(m.idx.size * 4).order(ByteOrder.nativeOrder()); x.asIntBuffer().put(m.idx); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, bufs[1]); glBufferData(GL_ELEMENT_ARRAY_BUFFER, x.capacity(), x, GL_STATIC_DRAW); made = m.idx }
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 20, 0); glEnableVertexAttribArray(1); glVertexAttribPointer(1, 4, GL_INT_2_10_10_10_REV, true, 20, 12); glEnableVertexAttribArray(2); glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, 20, 16); tex.points(m); hair(m); fibers(m); glBindVertexArray(0); n = m.idx.size; on = m }
    /** O lugar de cada ponto na mecha (atributo 4). Só sobe quando o cabelo muda, não a cada pose. */
    private fun hair(m: Mesh3) { val g = m.strand; if (g == null) { glDisableVertexAttribArray(4); return }; if (sbo == 0) { val i = IntArray(1); glGenBuffers(1, i, 0); sbo = i[0] }; glBindBuffer(GL_ARRAY_BUFFER, sbo); if (strand !== g) { val b = ByteBuffer.allocateDirect(g.size).order(ByteOrder.nativeOrder()); b.put(g); b.position(0); glBufferData(GL_ARRAY_BUFFER, g.size, b, GL_STATIC_DRAW); strand = g }; glEnableVertexAttribArray(4); glVertexAttribPointer(4, 4, GL_UNSIGNED_BYTE, true, 4, 0) }
    /** O sentido das fibras em cada ponto (atributos 5 e 6). Só sobe quando troca o modelo. */
    private fun fibers(m: Mesh3) { val g = m.fib; if (g == null) { glDisableVertexAttribArray(5); glDisableVertexAttribArray(6); return }; if (fbo == 0) { val i = IntArray(1); glGenBuffers(1, i, 0); fbo = i[0] }; glBindBuffer(GL_ARRAY_BUFFER, fbo); if (fib !== g) { val b = ByteBuffer.allocateDirect(g.size).order(ByteOrder.nativeOrder()); b.put(g); b.position(0); glBufferData(GL_ARRAY_BUFFER, g.size, b, GL_STATIC_DRAW); fib = g }; glEnableVertexAttribArray(5); glVertexAttribPointer(5, 2, GL_SHORT, false, 8, 0); glEnableVertexAttribArray(6); glVertexAttribPointer(6, 4, GL_UNSIGNED_BYTE, true, 8, 4) }
    private fun shadow(want: Int) { if (size == want) return; size = want; if (stex != 0) { glDeleteTextures(1, intArrayOf(stex), 0); glDeleteFramebuffers(1, intArrayOf(sfbo), 0) }; val i = IntArray(1); glGenTextures(1, i, 0); stex = i[0]; glBindTexture(GL_TEXTURE_2D, stex); glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT24, want, want)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glGenFramebuffers(1, i, 0); sfbo = i[0]; glBindFramebuffer(GL_FRAMEBUFFER, sfbo); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, stex, 0); glDrawBuffers(1, intArrayOf(GL_NONE), 0); glReadBuffer(GL_NONE) }
    override fun onDrawFrame(g: GL10?) { val s = shot; val m = mesh; if (s != null && !s.fine) { val t = System.nanoTime(); val d = t - last; last = t; if (d < 120_000_000) { sum += d; if (++count == 14) { if (sum / count > 25_000_000 && level < 2) level++; sum = 0; count = 0 } } }; draw(m, s, 0, w, h) }
    private fun draw(m: Mesh3?, s: Shot3?, fbo: Int, w: Int, h: Int) { val go = ready && m != null && s != null
        if (go) { if (on !== m) upload(m!!); shadow(if (s!!.fine || level == 0) 2048 else 1024); glBindVertexArray(vao); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDisable(GL_CULL_FACE); glDisable(GL_BLEND)
            glBindFramebuffer(GL_FRAMEBUFFER, sfbo); glViewport(0, 0, size, size); glClear(GL_DEPTH_BUFFER_BIT); glUseProgram(dark); mat(dark, "uV", s.view.v); mat(dark, "uS", s.map); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(1.5f, 3f); glDrawElements(GL_TRIANGLES, n, GL_UNSIGNED_INT, 0); glDisable(GL_POLYGON_OFFSET_FILL) }
        glBindFramebuffer(GL_FRAMEBUFFER, fbo); glViewport(0, 0, w, h); glClearColor((back shr 16 and 255) / 255f, (back shr 8 and 255) / 255f, (back and 255) / 255f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT); if (!go) return; s!!
        val from = m!!.hairAt.coerceIn(0, n); if (from > 0) { val p = if (m.fib != null) meat else paint; pass(p, m, s); if (p == meat) { val f = s.flesh; glUniform4f(glGetUniformLocation(p, "uF"), f[0], f[1], f[2], f[3]) }; glDrawElements(GL_TRIANGLES, from, GL_UNSIGNED_INT, 0) }
        // as pontas dos fios somem aos poucos: com bordas suavizadas, a placa mistura as amostras em vez de serrilhar
        if (from < n) { pass(wig, m, s); val q = IntArray(1); glGetIntegerv(GL_SAMPLES, q, 0); glUniform3f(glGetUniformLocation(wig, "uR"), s.real, if (s.calm) 1f else 0f, if (q[0] > 1) .1f else .5f); val e = m.crown?.let { M4.at(s.view.v, it[0], it[1], it[2]) } ?: FloatArray(3); glUniform3f(glGetUniformLocation(wig, "uQ"), e[0], e[1], e[2]); glEnable(GL_SAMPLE_ALPHA_TO_COVERAGE); glColorMask(true, true, true, false); glDrawElements(GL_TRIANGLES, n - from, GL_UNSIGNED_INT, from * 4); glColorMask(true, true, true, true); glDisable(GL_SAMPLE_ALPHA_TO_COVERAGE) }; glBindVertexArray(0) }
    /** Liga um dos programas de pintura e entrega a luz, a câmera e o mapa de sombra. */
    private fun pass(paint: Int, m: Mesh3, s: Shot3) {
        fun at(k: String) = glGetUniformLocation(paint, k)
        glUseProgram(paint); mat(paint, "uV", s.view.v); mat(paint, "uP", s.view.p); mat(paint, "uS", s.map); glUniform3f(at("uL"), s.dir[0], s.dir[1], s.dir[2]); glUniform4f(at("uI"), s.power, s.hard, s.soft, 0f); if (m.col == null) glUniform4f(at("uC"), .6f, .565f, .52f, 1f) else glUniform4f(at("uC"), 0f, 0f, 0f, 0f)
        val k = s.depth * s.range * 2; glUniform4f(at("uB"), max(s.blur / (2 * s.range), 1f / size), k * k, s.depth, 2.2f * 2 * s.range / size + .0004f); glUniform1i(at("uN"), if (s.fine) 40 else intArrayOf(12, 6, 3)[level]); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, stex); glUniform1i(at("uM"), 0); tex.bind(paint, if (m.uv != null) skin else null) }
    private fun mat(p: Int, k: String, m: FloatArray) = glUniformMatrix4fv(glGetUniformLocation(p, k), 1, false, m, 0)

    /** Fotografa a cena fora da tela, com as bordas suavizadas. Roda na linha da placa de vídeo. */
    fun photo(m: Mesh3, s: Shot3, w: Int, h: Int): Bitmap? { if (!ready) return null; val f = IntArray(2); val r = IntArray(3); glGenFramebuffers(2, f, 0); glGenRenderbuffers(3, r, 0)
        try { fun rb(i: Int, fmt: Int, n: Int) { glBindRenderbuffer(GL_RENDERBUFFER, r[i]); glRenderbufferStorageMultisample(GL_RENDERBUFFER, n, fmt, w, h) }
            rb(0, GL_RGBA8, 4); rb(1, GL_DEPTH_COMPONENT24, 4); rb(2, GL_RGBA8, 0); glBindFramebuffer(GL_FRAMEBUFFER, f[0]); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, r[0]); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, r[1]); if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) return null
            glBindFramebuffer(GL_FRAMEBUFFER, f[1]); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, r[2]); if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) return null
            draw(m, s, f[0], w, h); glBindFramebuffer(GL_READ_FRAMEBUFFER, f[0]); glBindFramebuffer(GL_DRAW_FRAMEBUFFER, f[1]); glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL_COLOR_BUFFER_BIT, GL_NEAREST); glBindFramebuffer(GL_FRAMEBUFFER, f[1]); val b = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder()); glPixelStorei(GL_PACK_ALIGNMENT, 1); glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, b); if (glGetError() != GL_NO_ERROR) return null
            val o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); o.copyPixelsFromBuffer(b); return Bitmap.createBitmap(o, 0, 0, w, h, android.graphics.Matrix().apply { setScale(1f, -1f) }, false)     // o OpenGL lê de baixo para cima
        } finally { glBindFramebuffer(GL_FRAMEBUFFER, 0); glDeleteFramebuffers(2, f, 0); glDeleteRenderbuffers(3, r, 0) } }

    /** Bordas suavizadas em 4 amostras quando o aparelho tem; senão, sem suavizar. */
    class Pick : GLSurfaceView.EGLConfigChooser { override fun chooseConfig(e: EGL10, d: EGLDisplay): EGLConfig { for (s in listOf(4, 2, 0)) { val a = intArrayOf(EGL10.EGL_RENDERABLE_TYPE, 0x40, EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_SAMPLE_BUFFERS, if (s > 0) 1 else 0, EGL10.EGL_SAMPLES, s, EGL10.EGL_NONE); val n = IntArray(1); val o = arrayOfNulls<EGLConfig>(1); if (e.eglChooseConfig(d, a, o, 1, n) && n[0] > 0) return o[0]!! }; throw IllegalArgumentException("sem OpenGL ES 3") } }
}

/** A área do modelo. Um dedo, caneta ou mouse gira (ou desloca, conforme o botão); dois dedos deslocam e aproximam; a roda do mouse aproxima; botão direito ou do meio desloca. */
class View3(x: Context, private val s: Scene3, fail: (String) -> Unit) : GLSurfaceView(x) {
    val stage = Stage3 { m -> post { fail(m) } }; /** Toque curto, sem arrastar: x e y de 0 a 1. */ var tap: ((Float, Float) -> Unit)? = null; private var tx = 0f; private var ty = 0f; private var tapping = false; var pan = false; private var lx = 0f; private var ly = 0f; private var ld = 0f; private val still = Runnable { send(true); rested?.invoke() }; /** Chamado quando tudo para de se mexer. */ var rested: (() -> Unit)? = null; private val asp get() = width / max(1, height).toFloat()
    init { contentDescription = "Modelo 3D na tela"; isFocusable = true; isClickable = true; setEGLContextClientVersion(3); setEGLConfigChooser(Stage3.Pick()); preserveEGLContextOnPause = true; stage.back = Th.p.mat; setRenderer(stage); renderMode = RENDERMODE_WHEN_DIRTY }
    /** keep: o corpo só mudou de pose; a câmera fica onde está. */
    fun show(m: Mesh3, center: Boolean, keep: Boolean = false) { if (keep && !center) stage.mesh?.let { m.fit(it) }; stage.mesh = m; if (center) s.cam.center(m) else for (i in 0 until 3) s.cam.at[i] = s.cam.at[i].coerceIn(m.fitLo[i], m.fitHi[i]); if (keep && !center) moved() else send(true) }
    /** Chamado quando a câmera ou o modelo mudam. */ var look: (() -> Unit)? = null; fun eye() = stage.mesh?.let { if (width == 0) null else s.cam.view(it, asp) }
    /** Enquanto se move, quadros leves; 140 ms depois de parar, um quadro na melhor qualidade. */
    fun moved() { send(false); removeCallbacks(still); postDelayed(still, 140) }
    private fun send(fine: Boolean) { val m = stage.mesh ?: return; if (width == 0) return; stage.shot = Shot3(m, s, asp, fine); requestRender(); look?.invoke() }
    override fun onSizeChanged(a: Int, b: Int, c: Int, d: Int) { super.onSizeChanged(a, b, c, d); send(true) }
    fun center() { stage.mesh?.let { s.cam.center(it); moved() } }
    fun zoom(k: Float) { s.cam.scale(k); moved() }
    /** Tira a foto no formato da tela, com o lado maior em px. */
    fun photo(px: Int, f: (Bitmap?) -> Unit) { val m = stage.mesh; if (m == null || width == 0) return f(null); val k = px / max(width, height).toFloat(); val w = max(1, (width * k).roundToInt()); val h = max(1, (height * k).roundToInt()); val t = Shot3(m, s, w / h.toFloat(), true); queueEvent { val b = try { stage.photo(m, t, w, h) } catch (e: OutOfMemoryError) { null }; post { f(b) } } }
    private fun anchor(e: MotionEvent, skip: Int = -1) { var n = 0; lx = 0f; ly = 0f; var a = -1; ld = 0f; for (i in 0 until e.pointerCount) if (i != skip) { lx += e.getX(i); ly += e.getY(i); n++; if (a < 0) a = i else if (n == 2) ld = hypot(e.getX(i) - e.getX(a), e.getY(i) - e.getY(a)) }; lx /= max(1, n); ly /= max(1, n) }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> { anchor(e); tx = e.x; ty = e.y; tapping = true; parent.requestDisallowInterceptTouchEvent(true) }
        MotionEvent.ACTION_POINTER_DOWN -> { tapping = false; anchor(e) }
        MotionEvent.ACTION_POINTER_UP -> anchor(e, e.actionIndex)
        MotionEvent.ACTION_MOVE -> { if (tapping) { if (hypot(e.x - tx, e.y - ty) < dp(7)) return true; tapping = false }; val px = lx; val py = ly; val pd = ld; anchor(e); val dx = lx - px; val dy = ly - py; val m = stage.mesh ?: return true; val side = e.buttonState and (MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_TERTIARY or MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY) != 0
            if (e.pointerCount > 1 || pan || side) { s.cam.pan(dx / height, dy / height, m, asp); if (pd > dp(20) && ld > 0) s.cam.scaleAt(ld / pd, (lx - width / 2f) / height, (ly - height / 2f) / height, m, asp) } else { val k = 200f / min(width, height); s.cam.turn(dx * k, dy * k) }; moved() }
        MotionEvent.ACTION_UP -> { if (tapping && e.eventTime - e.downTime < 500) tap?.invoke(e.x / max(1, width), e.y / max(1, height)); tapping = false; performClick() } }
        return true }
    override fun onGenericMotionEvent(e: MotionEvent): Boolean { if (e.actionMasked != MotionEvent.ACTION_SCROLL) return super.onGenericMotionEvent(e); val m = stage.mesh ?: return true; s.cam.scaleAt(1.12f.pow(e.getAxisValue(MotionEvent.AXIS_VSCROLL)), (e.x - width / 2f) / height, (e.y - height / 2f) / height, m, asp); moved(); return true }
    override fun onKeyDown(k: Int, e: KeyEvent): Boolean { when (k) { KeyEvent.KEYCODE_DPAD_LEFT -> s.cam.turn(-5f, 0f); KeyEvent.KEYCODE_DPAD_RIGHT -> s.cam.turn(5f, 0f); KeyEvent.KEYCODE_DPAD_UP -> s.cam.turn(0f, -5f); KeyEvent.KEYCODE_DPAD_DOWN -> s.cam.turn(0f, 5f); KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS -> s.cam.scale(1.15f); KeyEvent.KEYCODE_MINUS -> s.cam.scale(1 / 1.15f); else -> return super.onKeyDown(k, e) }; moved(); return true }
}
