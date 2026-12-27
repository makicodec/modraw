package app.nanquim.ui

import android.annotation.TargetApi
import android.graphics.*
import android.os.Build
import kotlin.math.*

/** Mostra o desenho muito ampliado com bordas lisas e nítidas, sem quadradinhos. Só muda o que aparece na tela: o desenho e a exportação ficam iguais. */
class Lens {
    companion object { const val FROM = 2.5f; const val MAX = 128f; private const val PAD = 4
        /** Curva suave por 12 pontos vizinhos. Onde há contraste, separa a cor clara da escura e refaz a borda na nitidez da tela. */
        private const val CODE = """uniform shader img; uniform float2 size; uniform float q;
float4 at(float2 p){ return img.eval(clamp(p,float2(0.5),size-0.5)); }
half4 main(float2 p){ float2 b=floor(p-0.5)+0.5; float2 f=p-b; float2 g=1.0-f;
 float4 wx=float4(g.x*g.x*g.x,4.0-3.0*f.x*f.x*(2.0-f.x),4.0-3.0*g.x*g.x*(2.0-g.x),f.x*f.x*f.x)/6.0; float4 wy=float4(g.y*g.y*g.y,4.0-3.0*f.y*f.y*(2.0-f.y),4.0-3.0*g.y*g.y*(2.0-g.y),f.y*f.y*f.y)/6.0;
 float4 kx=float4(-0.5*f.x*g.x*g.x,1.0+f.x*f.x*(1.5*f.x-2.5),1.0+g.x*g.x*(1.5*g.x-2.5),-0.5*g.x*f.x*f.x); float4 ky=float4(-0.5*f.y*g.y*g.y,1.0+f.y*f.y*(1.5*f.y-2.5),1.0+g.y*g.y*(1.5*g.y-2.5),-0.5*g.y*f.y*f.y);
 float4 c01=at(b+float2(0.0,-1.0)); float4 c02=at(b+float2(1.0,-1.0)); float4 c10=at(b+float2(-1.0,0.0)); float4 c11=at(b); float4 c12=at(b+float2(1.0,0.0)); float4 c13=at(b+float2(2.0,0.0)); float4 c20=at(b+float2(-1.0,1.0)); float4 c21=at(b+float2(0.0,1.0)); float4 c22=at(b+float2(1.0,1.0)); float4 c23=at(b+float2(2.0,1.0)); float4 c31=at(b+float2(0.0,2.0)); float4 c32=at(b+float2(1.0,2.0));
 float w01=wx.y*wy.x,w02=wx.z*wy.x,w10=wx.x*wy.y,w11=wx.y*wy.y,w12=wx.z*wy.y,w13=wx.w*wy.y,w20=wx.x*wy.z,w21=wx.y*wy.z,w22=wx.z*wy.z,w23=wx.w*wy.z,w31=wx.y*wy.w,w32=wx.z*wy.w;
 float sw=w01+w02+w10+w11+w12+w13+w20+w21+w22+w23+w31+w32;
 float4 s=(c01*w01+c02*w02+c10*w10+c11*w11+c12*w12+c13*w13+c20*w20+c21*w21+c22*w22+c23*w23+c31*w31+c32*w32)/sw;
 float k01=kx.y*ky.x,k02=kx.z*ky.x,k10=kx.x*ky.y,k11=kx.y*ky.y,k12=kx.z*ky.y,k13=kx.w*ky.y,k20=kx.x*ky.z,k21=kx.y*ky.z,k22=kx.z*ky.z,k23=kx.w*ky.z,k31=kx.y*ky.w,k32=kx.z*ky.w;
 float4 r=clamp((c01*k01+c02*k02+c10*k10+c11*k11+c12*k12+c13*k13+c20*k20+c21*k21+c22*k22+c23*k23+c31*k31+c32*k32)/(k01+k02+k10+k11+k12+k13+k20+k21+k22+k23+k31+k32),float4(min(min(c11,c12),min(c21,c22))),float4(max(max(c11,c12),max(c21,c22))));
 float3 L=float3(0.3,0.59,0.11); float m=dot(s.rgb,L); float4 hi=s*1e-5,lo=s*1e-5; float nh=1e-5,nl=1e-5; float d,a;
 d=dot(c01.rgb,L)-m; a=sqrt(w01)*abs(d)*d*d; if(d>0.0){hi+=c01*a;nh+=a;}else{lo+=c01*a;nl+=a;}
 d=dot(c02.rgb,L)-m; a=sqrt(w02)*abs(d)*d*d; if(d>0.0){hi+=c02*a;nh+=a;}else{lo+=c02*a;nl+=a;}
 d=dot(c10.rgb,L)-m; a=sqrt(w10)*abs(d)*d*d; if(d>0.0){hi+=c10*a;nh+=a;}else{lo+=c10*a;nl+=a;}
 d=dot(c11.rgb,L)-m; a=sqrt(w11)*abs(d)*d*d; if(d>0.0){hi+=c11*a;nh+=a;}else{lo+=c11*a;nl+=a;}
 d=dot(c12.rgb,L)-m; a=sqrt(w12)*abs(d)*d*d; if(d>0.0){hi+=c12*a;nh+=a;}else{lo+=c12*a;nl+=a;}
 d=dot(c13.rgb,L)-m; a=sqrt(w13)*abs(d)*d*d; if(d>0.0){hi+=c13*a;nh+=a;}else{lo+=c13*a;nl+=a;}
 d=dot(c20.rgb,L)-m; a=sqrt(w20)*abs(d)*d*d; if(d>0.0){hi+=c20*a;nh+=a;}else{lo+=c20*a;nl+=a;}
 d=dot(c21.rgb,L)-m; a=sqrt(w21)*abs(d)*d*d; if(d>0.0){hi+=c21*a;nh+=a;}else{lo+=c21*a;nl+=a;}
 d=dot(c22.rgb,L)-m; a=sqrt(w22)*abs(d)*d*d; if(d>0.0){hi+=c22*a;nh+=a;}else{lo+=c22*a;nl+=a;}
 d=dot(c23.rgb,L)-m; a=sqrt(w23)*abs(d)*d*d; if(d>0.0){hi+=c23*a;nh+=a;}else{lo+=c23*a;nl+=a;}
 d=dot(c31.rgb,L)-m; a=sqrt(w31)*abs(d)*d*d; if(d>0.0){hi+=c31*a;nh+=a;}else{lo+=c31*a;nl+=a;}
 d=dot(c32.rgb,L)-m; a=sqrt(w32)*abs(d)*d*d; if(d>0.0){hi+=c32*a;nh+=a;}else{lo+=c32*a;nl+=a;}
 hi/=nh; lo/=nl; float h=dot(hi.rgb,L),l=dot(lo.rgb,L); float k=h-l; if(k<0.06) return half4(r); float t=smoothstep(0.5-q,0.5+q,(m-l)/k); return half4(mix(r,mix(lo,hi,t),smoothstep(0.10,0.34,k))); }""" }
    private var part: Bitmap? = null; private var pc = Canvas(); private var x0 = 0; private var y0 = 0; private var seen = IntArray(0); private val src = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }; private val plain = Paint(Paint.FILTER_BITMAP_FLAG); private val fine = Paint(); private val bm = Matrix()
    private var gl: Any? = null; private var bad = Build.VERSION.SDK_INT < 33

    /** t: blocos de lado B, bw por linha; r: o que aparece, em pontos do desenho de w × h. Devolve falso quando não deu para montar o pedaço. */
    fun draw(c: Canvas, t: Array<Bitmap>, bw: Int, B: Int, w: Int, h: Int, r: RectF, scale: Float, busy: Boolean = false): Boolean { if (busy) pace()
        val l = (floor(r.left).toInt() - PAD).coerceAtLeast(0) and 31.inv(); val u = (floor(r.top).toInt() - PAD).coerceAtLeast(0) and 31.inv(); val e = (ceil(r.right).toInt() + PAD).coerceAtMost(w); val b = (ceil(r.bottom).toInt() + PAD).coerceAtMost(h); if (e <= l || b <= u) return true
        val nw = min((e - l + 63) and 63.inv(), w - l); val nh = min((b - u + 63) and 63.inv(), h - u); val old = part; var fresh = false
        val p: Bitmap = if (old != null && old.width == nw && old.height == nh) old else (try { Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888) } catch (x: OutOfMemoryError) { return false }).also { part = it; pc = Canvas(it); fresh = true }
        if (l != x0 || u != y0) { x0 = l; y0 = u; fresh = true }
        val i0 = l / B; val i1 = (l + nw - 1) / B; val j0 = u / B; val j1 = (u + nh - 1) / B; val ids = IntArray((i1 - i0 + 1) * (j1 - j0 + 1)) { t[(j0 + it / (i1 - i0 + 1)) * bw + i0 + it % (i1 - i0 + 1)].generationId }
        if (fresh || !ids.contentEquals(seen)) { for (j in j0..j1) for (i in i0..i1) pc.drawBitmap(t[j * bw + i], (i * B - l).toFloat(), (j * B - u).toFloat(), src); seen = ids; if (!bad) feed(p) }
        val ok = !bad && !(busy && slow) && c.isHardwareAccelerated && try { if (gl == null) feed(p); set(scale); true } catch (x: RuntimeException) { bad = true; false }
        if (ok) { c.save(); c.translate(l.toFloat(), u.toFloat()); c.drawRect(0f, 0f, (min(e, l + nw) - l).toFloat(), (min(b, u + nh) - u).toFloat(), fine); c.restore() } else c.drawBitmap(p, l.toFloat(), u.toFloat(), plain)
        return true }
    /** Aparelho lento: com a caneta ou os dedos em movimento, usa a versão simples; parado, volta a nítida. */
    var slow = false; private set; private var last = 0L; private var sum = 0L; private var n = 0
    private fun pace() { val t = System.nanoTime() / 1000; val dt = t - last; last = t; if (dt < 80_000) { sum += dt; if (++n == 30) { if (sum / n > 24_000) slow = true; sum = 0; n = 0 } } }
    @TargetApi(33) private fun shader() = (gl as? RuntimeShader) ?: RuntimeShader(CODE).also { gl = it; fine.shader = it }
    private fun feed(p: Bitmap) { if (Build.VERSION.SDK_INT >= 33) try { val s = shader(); s.setInputShader("img", BitmapShader(p, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_NEAREST }); s.setFloatUniform("size", p.width.toFloat(), p.height.toFloat()); fine.shader = s } catch (x: RuntimeException) { bad = true } }
    private fun set(scale: Float) { if (Build.VERSION.SDK_INT >= 33) { val s = shader(); s.setFloatUniform("q", (.62f / scale).coerceIn(.012f, .3f)); fine.shader = s } }
    fun drop() { part = null; seen = IntArray(0); gl = null; fine.shader = null }
}
