package app.nanquim.engine

import kotlin.math.*

enum class Eng(val label: String, val direct: Boolean) {
    PIXEL("Pixel", false), MIX("Mistura de cor", true), SMEAR("Dedo (arrastar)", true), CLONE("Clonar", false), SKETCH("Esboço em teia", false),
    PUSH("Liquefazer: empurrar", true), BLOAT("Liquefazer: inflar", true), PINCH("Liquefazer: contrair", true), TWIRL_L("Liquefazer: girar ↺", true), TWIRL_R("Liquefazer: girar ↻", true),
    BLUR("Desfocar", true), SHARPEN("Nitidez", true), LIGHTEN("Clarear", true), DARKEN("Escurecer", true), SPONGE("Saturar", true), KRITA("Krita", false)
}

/** Parâmetros numéricos do pincel; a interface é gerada a partir desta lista. */
enum class P(val label: String, val min: Float, val max: Float, val def: Float, val group: String, val unit: String = "%") {
    SIZE("Tamanho", 1f, 1000f, 12f, "Básico", " px"),
    OPACITY("Opacidade", 1f, 100f, 100f, "Básico"),
    FLOW("Fluxo", 1f, 100f, 100f, "Básico"),
    STAB("Suavização", 0f, 100f, 10f, "Estabilizador"),
    SAMPLES("Amostras", 1f, 100f, 1f, "Estabilizador", ""),
    DELAY("Atraso (corda)", 0f, 300f, 0f, "Estabilizador", " px"),
    PSTAB("Suavizar pressão", 0f, 100f, 0f, "Estabilizador"),
    TIN("Entrada afinada", 0f, 500f, 0f, "Afinamento", " px"),
    TOUT("Saída afinada", 0f, 500f, 0f, "Afinamento", " px"),
    HARD("Dureza", 0f, 100f, 100f, "Ponta"),
    ROUND("Achatamento", 5f, 100f, 100f, "Ponta"),
    ANGLE("Ângulo", 0f, 360f, 0f, "Ponta", "°"),
    SPACING("Espaçamento", 1f, 200f, 10f, "Ponta"),
    PSIZE("Pressão → tamanho", 0f, 100f, 0f, "Caneta"),
    POPAC("Pressão → opacidade", 0f, 100f, 0f, "Caneta"),
    PFLOW("Pressão → fluxo", 0f, 100f, 0f, "Caneta"),
    GAMMA("Curva de pressão", 25f, 400f, 100f, "Caneta"),
    VSIZE("Velocidade → tamanho", -100f, 100f, 0f, "Caneta"),
    TILT("Inclinação → tamanho", 0f, 300f, 0f, "Caneta"),
    TSOFT("Inclinação → clareza", 0f, 100f, 0f, "Caneta"),
    TMIN("Inclinação a partir de", 0f, 55f, 0f, "Caneta", "°"),
    JSIZE("Variação de tamanho", 0f, 100f, 0f, "Dispersão"),
    JANGLE("Variação de ângulo", 0f, 100f, 0f, "Dispersão"),
    JOPAC("Variação de opacidade", 0f, 100f, 0f, "Dispersão"),
    SCATTER("Espalhamento", 0f, 2000f, 0f, "Dispersão"),
    COUNT("Partículas por passo", 1f, 40f, 1f, "Dispersão", ""),
    JHUE("Variação de matiz", 0f, 100f, 0f, "Cor"),
    JSAT("Variação de saturação", 0f, 100f, 0f, "Cor"),
    JVAL("Variação de brilho", 0f, 100f, 0f, "Cor"),
    SUBMIX("Mistura com a cor secundária", 0f, 100f, 0f, "Cor"),
    PAINT("Quantidade de tinta", 0f, 100f, 50f, "Mistura"),
    STRETCH("Arraste da cor", 0f, 100f, 50f, "Mistura"),
    TEXSTR("Força da textura", 0f, 100f, 0f, "Textura"),
    TEXSCALE("Escala da textura", 25f, 400f, 100f, "Textura"),
    EDGE("Borda de aquarela", 0f, 100f, 0f, "Textura")
}

class Brush(@JvmField var name: String, @JvmField var cat: String = "Meus") {
    @JvmField val v = FloatArray(P.values().size) { P.values()[it].def }
    @JvmField var eng = Eng.PIXEL
    @JvmField var tip = 0
    @JvmField var tex = 0
    @JvmField var mode = Mode.NORMAL
    @JvmField var follow = false
    @JvmField var erase = false
    @JvmField var aa = true
    /** Preset original do Krita (chave em Kr), quando o pincel vem dele. */
    @JvmField var kr: String? = null
    val krita: KPreset? get() = if (eng == Eng.KRITA || eng == Eng.CLONE) kr?.let { Kr.get(it) } else null
    /** Precisa ler os pixels da camada, então não serve para camada vetorial. */
    val reads get() = eng.direct || krita?.reads == true
    /** Qualidade do desenho em que o traço acontece (veja Fine). Tamanhos do pincel continuam na medida escolhida; quem multiplica é o Stroker. */
    @JvmField var fine = 1f
    /** Cópia com as medidas em pontos de verdade. */
    fun real(): Brush { val b = copy(); if (fine != 1f) for (p in arrayOf(P.SIZE, P.DELAY, P.TIN, P.TOUT)) b.v[p.ordinal] *= fine; return b }
    @JvmField var catchUp = true                 // completa a linha até a caneta ao soltar
    operator fun get(p: P) = v[p.ordinal]
    operator fun set(p: P, x: Float) { v[p.ordinal] = x.coerceIn(p.min, p.max) }
    fun copy(n: String = name): Brush { val b = Brush(n, cat); System.arraycopy(v, 0, b.v, 0, v.size); b.eng = eng; b.tip = tip; b.tex = tex; b.mode = mode; b.follow = follow; b.erase = erase; b.aa = aa; b.catchUp = catchUp; b.kr = kr; b.fine = fine; return b }
    fun encode(): String = buildString {
        append("n=").append(name.replace(Regex("[;=\n]"), " ")).append(";c=").append(cat.replace(Regex("[;=\n]"), " "))
        append(";e=").append(eng.name).append(";t=").append(tip).append(";x=").append(tex).append(";m=").append(mode.name)
        append(";f=").append(if (follow) 1 else 0).append(";r=").append(if (erase) 1 else 0).append(";a=").append(if (aa) 1 else 0).append(";u=").append(if (catchUp) 1 else 0)
        kr?.let { append(";k=").append(it) }; if (fine != 1f) append(";q=").append(fine)
        for (p in P.values()) if (this@Brush[p] != p.def) append(';').append(p.name).append('=').append(this@Brush[p])
    }
    companion object {
        fun decode(s: String): Brush {
            val m = s.split(';').mapNotNull { val i = it.indexOf('='); if (i < 0) null else it.substring(0, i) to it.substring(i + 1) }.toMap()
            val b = Brush(m["n"] ?: "Pincel", m["c"] ?: "Meus")
            m["e"]?.let { n -> Eng.values().firstOrNull { it.name == n }?.let { b.eng = it } }
            b.tip = m["t"]?.toIntOrNull() ?: 0; b.tex = m["x"]?.toIntOrNull() ?: 0
            m["m"]?.let { n -> Mode.values().firstOrNull { it.name == n }?.let { b.mode = it } }
            b.follow = m["f"] == "1"; b.erase = m["r"] == "1"; b.aa = m["a"] != "0"; b.catchUp = m["u"] != "0"; b.kr = m["k"]; b.fine = m["q"]?.toFloatOrNull()?.coerceIn(.25f, 8f) ?: 1f
            for (p in P.values()) m[p.name]?.toFloatOrNull()?.let { b[p] = it }
            return b
        }
    }
}

/** Pontas (máscaras 128×128 com níveis reduzidos) e texturas (256×256 contínuas), todas procedurais. */
object Tips {
    val names = mutableListOf("Redonda", "Quadrada", "Giz", "Cerdas", "Respingos", "Folha", "Estrela", "Capim", "Nuvem", "Carvão", "Brilho", "Pétala", "Floco", "Coração", "Corrente", "Renda", "Escama", "Pincel seco")
    private val cache = HashMap<Int, Array<ByteArray>>()
    val texNames = listOf("Nenhuma", "Papel", "Tela", "Aquarela", "Rugosa", "Retícula", "Hachura", "Hachura cruzada", "Madeira")
    private val texCache = HashMap<Int, ByteArray>()

    fun addCustom(name: String, img: ByteArray): Int = synchronized(cache) { val i = names.size; names.add(name); cache[i] = mips(img); i }

    private fun mips(a: ByteArray): Array<ByteArray> {
        val out = ArrayList<ByteArray>(); out.add(a); var s = 128; var c = a
        while (s > 8) {
            val h = s / 2; val n = ByteArray(h * h)
            for (y in 0 until h) for (x in 0 until h) n[y * h + x] = (((c[2 * y * s + 2 * x].toInt() and 255) + (c[2 * y * s + 2 * x + 1].toInt() and 255) + (c[(2 * y + 1) * s + 2 * x].toInt() and 255) + (c[(2 * y + 1) * s + 2 * x + 1].toInt() and 255) + 2) / 4).toByte()
            out.add(n); c = n; s = h
        }
        return out.toTypedArray()
    }

    fun get(i: Int): Array<ByteArray> = synchronized(cache) { cache.getOrPut(i) { mips(make(i)) } }

    private fun make(k: Int): ByteArray {
        val r = java.util.Random(77L + k); val S = 128; val o = FloatArray(S * S)
        fun px(f: (Float, Float) -> Float) { for (y in 0 until S) for (x in 0 until S) { val u = (x + .5f) / 64 - 1; val v = (y + .5f) / 64 - 1; o[y * S + x] = maxOf(o[y * S + x], f(u, v).coerceIn(0f, 1f)) } }
        fun disc(cx: Float, cy: Float, rad: Float, a: Float = 1f) {
            for (y in maxOf(0, ((cy - rad + 1) * 64).toInt() - 1)..minOf(S - 1, ((cy + rad + 1) * 64).toInt() + 1)) for (x in maxOf(0, ((cx - rad + 1) * 64).toInt() - 1)..minOf(S - 1, ((cx + rad + 1) * 64).toInt() + 1)) {
                val d = hypot((x + .5f) / 64 - 1 - cx, (y + .5f) / 64 - 1 - cy); val m = ((rad - d) * 64 + .5f).coerceIn(0f, 1f) * a; if (m > o[y * S + x]) o[y * S + x] = m
            }
        }
        val n = Noise(k.toLong() + 5)
        when (k) {
            2 -> px { u, v -> val d = hypot(u, v); if (d > 1) 0f else ((n.fbm(u * 9 + 20, v * 9 + 20, 4) - .32f - d * d * .25f) * 5) }
            3 -> repeat(70) { val a = r.nextFloat() * 6.283f; val d = sqrt(r.nextFloat()) * .92f; disc(cos(a) * d, sin(a) * d, .02f + r.nextFloat() * .05f, .4f + r.nextFloat() * .6f) }
            4 -> repeat(60) { val a = r.nextFloat() * 6.283f; val d = r.nextFloat().pow(.8f) * .9f; disc(cos(a) * d, sin(a) * d, .015f + (1 - d) * r.nextFloat() * .16f) }
            5 -> px { u, v -> val w = .42f * (1 - u * u) * (1 - .35f * u); val e = (w - abs(v)) * 30; if (abs(v) < .02f) e * .45f else e }
            6 -> px { u, v -> val a = atan2(v, u) + 1.5708f; val d = hypot(u, v); val t = abs(((a / 6.28318f * 5) % 1f + 1f) % 1f - .5f) * 2; (.38f + .58f * t.pow(1.3f) - d) * 30 }
            7 -> for (b in 0 until 9) { val lean = (b - 4) * .16f + (r.nextFloat() - .5f) * .1f; val hgt = .9f + r.nextFloat() * .9f; for (s in 0..90) { val t = s / 90f; disc((b - 4) * .09f + lean * t * t, .95f - hgt * t, .045f * (1 - t) + .006f) } }
            8 -> px { u, v -> val d = hypot(u, v); (1 - d) * 1.6f * (n.fbm(u * 3 + 9, v * 3 + 9, 5) * 1.7f - .35f) }
            9 -> px { u, v -> val d = maxOf(abs(u), abs(v) * 1.5f); if (d > .98f) 0f else (n.fbm(u * 14 + 3, v * 5 + 3, 3) - .38f) * 6 }
            10 -> px { u, v -> val d = hypot(u, v); (.012f / (abs(u) + .012f) + .012f / (abs(v) + .012f)) * (1 - d).coerceAtLeast(0f).pow(1.2f) + (.16f - d) * 6 }
            11 -> px { u, v -> val x = u * .9f + .1f; val w = .55f * sqrt((1 - x * x).coerceAtLeast(0f)) * (.55f + .45f * x); (w - abs(v)) * 25 * (.65f + .35f * (u + 1) / 2) }
            12 -> px { u, v -> val a = atan2(v, u); val d = hypot(u, v); val q = ((a / (PI / 3).toFloat() + 60.5f) % 1f - .5f) * (PI / 3).toFloat(); val x = d * cos(q); val y = abs(d * sin(q)); var m = (.035f - y) * 40; for (b in 1..3) { val bx = b * .25f; val t = x - bx; if (t in 0f..(.24f)) m = maxOf(m, (.028f - abs(y - t)) * 40) }; if (x > .95f) 0f else m }
            13 -> px { u, v -> val x = u * 1.22f; val y = -v * 1.2f + .12f; val q = x * x + y * y - 1f; -(q * q * q - x * x * y * y * y) * 25 }
            14 -> px { u, v -> val d = abs(hypot(u * .75f, v * 1.45f) - .6f); (.12f - d) * 25 }
            15 -> px { u, v -> val d = abs(((u + 1) * 2) % 1f - .5f); val y = v + .1f; val q = abs(hypot(d - 0f, y * .9f) - .38f); if (y < 0) maxOf((.05f - abs(v + .25f)) * 40, 0f) else (.06f - q) * 30 }
            16 -> px { u, v -> val d = hypot(u, v); if (v < 0) (.06f - abs(d - .9f)) * 30 else (.06f - abs(hypot(abs(u) - .9f, v - .9f) - .9f)) * 30 * (if (d < 1.0f) 1f else 0f) }
            17 -> { for (i in 0 until 128) { val a = if (r.nextFloat() < .55f) .3f + r.nextFloat() * .7f else 0f; val w = sqrt((1 - ((i - 64) / 64f).pow(2)).coerceAtLeast(0f)) * .35f; for (x in 0 until S) { val u = (x + .5f) / 64 - 1; if (abs(u) < w) o[i * S + x] = a } } }
            else -> px { u, v -> (1 - hypot(u, v)) * 64 }
        }
        return ByteArray(S * S) { (o[it].coerceIn(0f, 1f) * 255).toInt().toByte() }
    }

    fun texture(i: Int): ByteArray? = if (i <= 0 || i >= texNames.size) null else synchronized(texCache) { texCache.getOrPut(i) {
        val n = Noise(900L + i); val S = 256; val o = FloatArray(S * S)
        for (y in 0 until S) for (x in 0 until S) o[y * S + x] = when (i) {
            1 -> n.tile(x, y, 64, 3)
            2 -> { val a = sin(x * PI / 4).toFloat(); val b = sin(y * PI / 4).toFloat(); .5f + .28f * (if (((x / 8) + (y / 8)) % 2 == 0) a * a else -b * b) + .3f * (n.tile(x, y, 64, 2) - .5f) }
            3 -> n.tile(x, y, 16, 5)
            4 -> { val q = n.tile(x, y, 32, 4); abs(q - .5f) * 3.2f }
            5 -> 1 - Raster.screen(x / 8f, y / 8f, 0)
            6 -> if ((x + y) % 8 < 3) 1f else 0f
            7 -> if ((x + y) % 8 < 2 || (x - y + 256) % 8 < 2) 1f else 0f
            else -> .5f + .5f * sin((n.tile(x, y / 4, 4, 3) * 40)).toFloat()
        }
        // normaliza pelo histograma para que "força" signifique o mesmo em todas
        if (i < 5 || i == 8) { val s = o.clone(); s.sort(); val lo = s[s.size / 50]; val hi = s[s.size * 49 / 50]; for (k in o.indices) o[k] = (o[k] - lo) / (hi - lo) }
        ByteArray(S * S) { (o[it].coerceIn(0f, 1f) * 255).toInt().toByte() }
    } }
}

class Noise(seed: Long) {
    private val p = IntArray(512).also { a -> val l = (0..255).shuffled(java.util.Random(seed)); for (i in 0 until 512) a[i] = l[i and 255] }
    private fun f(t: Float) = t * t * (3 - 2 * t)
    private fun h(x: Int, y: Int) = p[(p[x and 255] + y) and 255] / 255f
    fun at(x: Float, y: Float, per: Int = 256): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt(); val a = f(x - xi); val b = f(y - yi)
        fun m(q: Int) = ((q % per) + per) % per
        val t = h(m(xi), m(yi)) * (1 - a) + h(m(xi + 1), m(yi)) * a; val u = h(m(xi), m(yi + 1)) * (1 - a) + h(m(xi + 1), m(yi + 1)) * a
        return t * (1 - b) + u * b
    }
    fun fbm(x: Float, y: Float, oct: Int): Float { var s = 0f; var a = .5f; var f = 1f; var t = 0f; repeat(oct) { s += at(x * f + it * 17, y * f + it * 31) * a; t += a; a *= .5f; f *= 2 }; return s / t }
    fun tile(x: Int, y: Int, cells: Int, oct: Int): Float { var s = 0f; var a = .5f; var c = cells; var t = 0f; repeat(oct) { s += at(x * c / 256f, y * c / 256f, c) * a; t += a; a *= .6f; c = minOf(256, c * 2) }; return s / t }
}

/** Simetria: devolve transformações afins [a,b,c,d,e,f] (x'=ax+cy+e; y'=bx+dy+f) e se espelha. */
class Sym(@JvmField var n: Int = 1, @JvmField var mirror: Boolean = false, @JvmField var cx: Float = 0f, @JvmField var cy: Float = 0f, @JvmField var angle: Float = 90f) {
    val on get() = n > 1 || mirror
    fun list(): List<Tr> {
        val o = ArrayList<Tr>()
        for (k in 0 until n) {
            val r = 2 * PI * k / n; o.add(mk(cos(r), sin(r), -sin(r), cos(r), false, r))
            if (mirror) { val f = angle * PI / 180 + r / 2 * 2 * .5; o.add(mk(cos(2 * f), sin(2 * f), sin(2 * f), -cos(2 * f), true, 2 * f)) }
        }
        return o
    }
    private fun mk(a: Double, b: Double, c: Double, d: Double, fl: Boolean, ang: Double) = Tr(a.toFloat(), b.toFloat(), c.toFloat(), d.toFloat(), (cx - a * cx - c * cy).toFloat(), (cy - b * cx - d * cy).toFloat(), fl, ang.toFloat())
}
class Tr(@JvmField val a: Float, @JvmField val b: Float, @JvmField val c: Float, @JvmField val d: Float, @JvmField val e: Float, @JvmField val f: Float, @JvmField val flip: Boolean, @JvmField val ang: Float) {
    fun x(x: Float, y: Float) = a * x + c * y + e
    fun y(x: Float, y: Float) = b * x + d * y + f
}

class StrokeOpts(val sel: ByteArray? = null, val lockAlpha: Boolean = false, val sym: Sym = Sym(), val wrap: Boolean = false, val erase: Boolean = false, val sub: Int = -1, val cloneDx: Int = 0, val cloneDy: Int = 0, val cloneSrc: Tiles? = null)

/**
 * Um traço. add() recebe pontos crus; o resultado aparece direto nos blocos do Writer.
 * Motores "não diretos" acumulam num buffer próprio e mesclam sobre o original, então a opacidade não se acumula no cruzamento.
 */
class Stroker(private val wr: Writer, brush: Brush, private val color: Int, private val seed: Long, private val o: StrokeOpts) {
    private val b = brush.real(); private val fn = b.fine
    private val T = wr.tiles; private val W = T.w; private val H = T.h
    private val buf = arrayOfNulls<IntArray>(T.t.size)
    private var rnd = java.util.Random(seed)
    private val trs = o.sym.list()
    val dirty = IRect()
    private val pend = IRect()
    private val rec = ArrayList<Float>()           // x,y,pressão,inclinação
    val points: FloatArray get() = FloatArray(rec.size / 4 * 3) { rec[it / 3 * 4 + it % 3] }
    private val erase = o.erase || b.erase
    private val kp = b.krita; private val direct = b.eng.direct || kp?.direct == true
    private fun kst() = kp?.let { KStroke(wr, b, it, color, seed, o, trs, buf, pend) }; private var ks: KStroke? = kst(); private var kd = 0f
    private val k0 = KInfo(); private val k1 = KInfo(); private var tdir = 0f; private var tms = 0f; private var kt = 0f; private var kv = 0f
    private val hsv = rgb2hsv(color); private val jitterCol = b[P.JHUE] > 0 || b[P.JSAT] > 0 || b[P.JVAL] > 0 || b[P.SUBMIX] > 0
    private val tex = if (b[P.TEXSTR] > 0) Tips.texture(b.tex) else null
    private val tip = if (b.tip >= 2 && b.tip < Tips.names.size) Tips.get(b.tip) else null
    private val edge: IntArray? = if (b[P.EDGE] > 0) IntArray(256) { val a = it / 255f; val t = ((a - .4f) / .6f).coerceIn(0f, 1f); (255 * a * (1 - b[P.EDGE] / 100f * .78f * t * t * (3 - 2 * t))).toInt() } else null
    private var mask = FloatArray(0); private var scr = IntArray(0)

    // estado do caminho
    private var sx = 0f; private var sy = 0f; private var sp = 0f; private var tx = 0f; private var ty = 0f; private var tp = 0f; private var tilt = 0f
    private var n = 0; private var ax = 0f; private var ay = 0f; private var ap = 0f; private var bx = 0f; private var by = 0f; private var bp = 0f
    private var acc = 0f; private var dist = 0f; private var total = -1f; private var dir = 0f; private var speed = 0f; private var ldx = 0f; private var ldy = 0f; private var hasDab = false
    private class Sm { var a = 0f; var r = 0f; var g = 0f; var b = 0f; var on = false; var x = 0f; var y = 0f }
    private var sms = List(trs.size) { Sm() }
    private val web = ArrayList<Float>()
    private var dabNo = 0

    // estabilizador: corda (atraso) → média de N amostras → suavização exponencial
    private val ns = b[P.SAMPLES].roundToInt().coerceAtLeast(1); private val ring = FloatArray(ns * 2); private var rn = 0
    private var rx = 0f; private var ry = 0f
    /** Ponto já estabilizado e ponto real da caneta, para desenhar a "corda" na tela. */
    val tipX get() = sx; val tipY get() = sy; val penX get() = tx; val penY get() = ty
    val needsTick get() = n > 0 && (ks?.timed == true || (ns > 1 || b[P.STAB] > 0) && hypot(rx - sx, ry - sy) > .5f * fn)

    fun add(x: Float, y: Float, p: Float, tl: Float = 0f, ori: Float = 0f, t: Float = tms + 8f) {
        tilt = tl; tdir = if (tl < .02f) 0f else atan2(-sin(ori), -cos(ori)); if (n > 0) kv += ((hypot(x - tx, y - ty) / maxOf(1f, t - tms) / (30f * fn)).coerceAtMost(1f) - kv) * .3f; tms = maxOf(tms, t); tx = x; ty = y; tp = p
        if (n == 0) { sx = x; sy = y; sp = p; rx = x; ry = y; for (i in 0 until ns) { ring[i * 2] = x; ring[i * 2 + 1] = y }; point(x, y, p); return }
        smooth(x, y, p)
    }
    /** Chamado a cada quadro com a caneta parada: o traço continua alcançando a caneta. */
    fun tick(t: Float = tms + 16f) { if (n == 0) return; tms = maxOf(tms, t); if (hypot(rx - sx, ry - sy) > .5f * fn) smooth(tx, ty, tp); if (ks?.timed == true && hypot(rx - sx, ry - sy) < 2f * fn && n > 1) { ks?.hold(tms); kt = tms } }
    private fun smooth(x: Float, y: Float, p: Float) {
        val rope = b[P.DELAY]
        if (rope > 0) { val d = hypot(x - rx, y - ry); if (d > rope) { rx = x - (x - rx) / d * rope; ry = y - (y - ry) / d * rope } } else { rx = x; ry = y }
        var ax = rx; var ay = ry
        if (ns > 1) { ring[rn * 2] = rx; ring[rn * 2 + 1] = ry; rn = (rn + 1) % ns; ax = 0f; ay = 0f; for (i in 0 until ns) { ax += ring[i * 2]; ay += ring[i * 2 + 1] }; ax /= ns; ay /= ns }
        val k = 1f / (1f + b[P.STAB] * .2f); val kp = 1f / (1f + b[P.PSTAB] * .08f)
        sx += (ax - sx) * k; sy += (ay - sy) * k; sp += (p - sp) * kp
        point(sx, sy, sp)
    }
    private fun point(x: Float, y: Float, p: Float) {
        if (n > 0 && hypot(x - bx, y - by) < .3f && total < 0) { if (p > bp) bp = p; if (n == 1 && rec.size >= 4) rec[2] = maxOf(rec[2], p); return }
        rec.add(x); rec.add(y); rec.add(p); rec.add(tilt); path(x, y, p)
    }
    private fun path(x: Float, y: Float, p: Float) {
        when (n) {
            0 -> { ax = x; ay = y; ap = p; bx = x; by = y; bp = p }
            1 -> { bx = x; by = y; bp = p; seg(ax, ay, ap, (ax + x) / 2, (ay + y) / 2, (ap + p) / 2, (ax + x) / 2, (ay + y) / 2, (ap + p) / 2) }
            else -> { seg((ax + bx) / 2, (ay + by) / 2, (ap + bp) / 2, bx, by, bp, (bx + x) / 2, (by + y) / 2, (bp + p) / 2); ax = bx; ay = by; ap = bp; bx = x; by = y; bp = p }
        }
        n++
    }
    private fun seg(x0: Float, y0: Float, p0: Float, cx: Float, cy: Float, cp: Float, x1: Float, y1: Float, p1: Float) {
        val len = hypot(cx - x0, cy - y0) + hypot(x1 - cx, y1 - cy); if (len < 1e-4f) return
        ks?.let { kseg(it, x0, y0, p0, cx, cy, cp, x1, y1, p1, len); return }
        speed += (len - speed) * .3f
        val st = maxOf(1, ceil(len / 3).toInt()); var px = x0; var py = y0
        if (!hasDab) { dir = atan2(cy - y0, cx - x0); dab(x0, y0, p0) }
        for (i in 1..st) {
            val t = i / st.toFloat(); val u = 1 - t
            val qx = u * u * x0 + 2 * u * t * cx + t * t * x1; val qy = u * u * y0 + 2 * u * t * cy + t * t * y1; val qp = u * u * p0 + 2 * u * t * cp + t * t * p1
            val d = hypot(qx - px, qy - py); if (d < 1e-5f) continue
            dir = atan2(qy - py, qx - px)
            var pos = 0f
            while (true) {
                val sz = dia(qp); val sp = maxOf(if (b.aa) .4f else 1f, sz * b[P.SPACING] / 100f * (if (b.tip == 0 || b.follow) 1f else 1f))
                val need = sp - acc
                if (pos + need > d) { acc += d - pos; break }
                pos += maxOf(need, .01f); acc = 0f; dist += sp
                dab(px + (qx - px) * pos / d, py + (qy - py) * pos / d, qp)
            }
            px = qx; py = qy
        }
    }
    private fun kset(k: KInfo, x: Float, y: Float, p: Float, t: Float) { k.x = x; k.y = y; k.p = press(p); k.elev = 1 - (tilt / 1.0471976f).coerceIn(0f, 1f); k.tdir = tdir; k.speed = kv; k.t = t; k.tp = taper(kd) }
    /** O trecho curvo vai para o motor do Krita em pedaços retos, com hora e inclinação. */
    private fun kseg(ks: KStroke, x0: Float, y0: Float, p0: Float, cx: Float, cy: Float, cp: Float, x1: Float, y1: Float, p1: Float, len: Float) {
        if (!hasDab) { hasDab = true; kt = if (total >= 0) 0f else maxOf(0f, tms - 8); kset(k0, x0, y0, p0, kt) }
        val t1 = if (total >= 0) kt + len else maxOf(kt, tms); val st = if (ks.whole) 1 else ceil(len / 4).toInt().coerceIn(1, 64)
        for (i in 1..st) { val t = i / st.toFloat(); val u = 1 - t
            kset(k1, u * u * x0 + 2 * u * t * cx + t * t * x1, u * u * y0 + 2 * u * t * cy + t * t * y1, u * u * p0 + 2 * u * t * cp + t * t * p1, kt + (t1 - kt) * t); kd += hypot(k1.x - k0.x, k1.y - k0.y); k1.tp = taper(kd); ks.line(k0, k1); k0.set(k1) }
        kt = t1
    }
    private fun press(p: Float) = if (b[P.GAMMA] == 100f) p.coerceIn(0f, 1f) else p.coerceIn(0f, 1f).pow(100f / b[P.GAMMA])
    private fun dia(p: Float): Float {
        var s = b[P.SIZE] * (1 - b[P.PSIZE] / 100f * (1 - press(p)))
        if (b[P.VSIZE] != 0f) { val q = (speed / (40f * fn)).coerceIn(0f, 1f); s *= if (b[P.VSIZE] < 0) 1 + b[P.VSIZE] / 100f * q * .85f else 1 - b[P.VSIZE] / 100f * (1 - q) * .85f }
        if (b[P.TILT] > 0) s *= 1 + b[P.TILT] / 100f * lean()
        return maxOf(.3f, s * taper(dist))
    }
    /** Quanto a caneta está deitada, de 0 a 1. Com "a partir de", a posição normal de escrever não conta (a maioria das canetas mede até 60°). */
    private fun lean(): Float { val m = b[P.TMIN] * PI.toFloat() / 180; return (if (m > 0) (tilt - m) / (1.0471976f - m) else tilt / 1.2f).coerceIn(0f, 1f) }
    private fun taper(dist: Float): Float { var s = 1f
        if (b[P.TIN] > 0 && dist < b[P.TIN]) s *= .04f + .96f * sin(dist / b[P.TIN] * PI.toFloat() / 2)
        if (total >= 0 && b[P.TOUT] > 0) { val q = total - dist; if (q < b[P.TOUT]) s *= .04f + .96f * sin(maxOf(0f, q) / b[P.TOUT] * PI.toFloat() / 2) }
        return s }
    private fun j() = rnd.nextFloat() * 2 - 1

    private fun dab(x0: Float, y0: Float, p0: Float) {
        val p = press(p0); val d0 = dia(p0); hasDab = true
        val cnt = b[P.COUNT].roundToInt()
        if (b.eng == Eng.SKETCH) { sketch(x0, y0, p, d0); return }
        for (c in 0 until cnt) {
            dabNo++
            val d = d0 * (1 - b[P.JSIZE] / 100f * rnd.nextFloat() * .95f)
            var x = x0; var y = y0
            if (b[P.SCATTER] > 0) { val a = rnd.nextFloat() * 6.2832f; val q = sqrt(rnd.nextFloat()) * b[P.SCATTER] / 100f * b[P.SIZE] * .5f * (if (b[P.PSIZE] > 0) .4f + .6f * p else 1f); x += cos(a) * q; y += sin(a) * q }
            val ang = b[P.ANGLE] * PI.toFloat() / 180 + (if (b.follow) dir else 0f) + j() * b[P.JANGLE] / 100f * PI.toFloat()
            val al = (1 - b[P.POPAC] / 100f * (1 - p)) * (if (b[P.TSOFT] > 0) 1 - b[P.TSOFT] / 100f * lean() else 1f) * (1 - b[P.JOPAC] / 100f * rnd.nextFloat())
            val fl = b[P.FLOW] / 100f * (1 - b[P.PFLOW] / 100f * (1 - p))
            var col = color
            if (jitterCol) {
                if (b[P.SUBMIX] > 0) col = lerpC(color, o.sub or -0x1000000, (rnd.nextFloat() * b[P.SUBMIX] * 2.55f).toInt())
                val h = if (b[P.SUBMIX] > 0) rgb2hsv(col) else hsv
                col = hsv2rgb(h[0] + j() * b[P.JHUE] * 1.8f, (h[1] + j() * b[P.JSAT] / 100f).coerceIn(0f, 1f), (h[2] + j() * b[P.JVAL] / 100f).coerceIn(0f, 1f))
            }
            for (i in trs.indices) { val t = trs[i]; stamp(i, t.x(x, y), t.y(x, y), d / 2, if (t.flip) t.ang - ang else ang + t.ang, t.flip, al, fl, col) }
        }
        ldx = x0; ldy = y0
    }

    private fun stamp(bi: Int, x: Float, y: Float, r: Float, ang: Float, flip: Boolean, al: Float, fl: Float, col: Int) {
        stamp1(bi, x, y, r, ang, flip, al, fl, col)
        if (o.wrap && !direct) {
            val e = r + 2
            for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) { val nx = x + dx * W; val ny = y + dy * H; if (nx + e > 0 && nx - e < W && ny + e > 0 && ny - e < H) stamp1(bi, nx, ny, r, ang, flip, al, fl, col) }
        }
    }

    private fun stamp1(bi: Int, x: Float, y: Float, r0: Float, ang: Float, flip: Boolean, al: Float, fl: Float, col: Int) {
        if (!x.isFinite() || !y.isFinite()) return
        val r = maxOf(.5f, r0); val amp = if (r0 < .5f) r0 * 2 else 1f
        val ext = if (tip != null || b.tip == 1) r * 1.42f + 1 else r + 1
        val X0 = maxOf(0, floor(x - ext).toInt()); val Y0 = maxOf(0, floor(y - ext).toInt()); val X1 = minOf(W, ceil(x + ext).toInt() + 1); val Y1 = minOf(H, ceil(y + ext).toInt() + 1)
        val sm = sms[bi]; val px = sm.x; val py = sm.y; val first = !sm.on; sm.x = x; sm.y = y
        if (X1 <= X0 || Y1 <= Y0) { sm.on = true; if (first) { sm.a = 0f }; return }
        val w = X1 - X0; val h = Y1 - Y0
        if (mask.size < w * h) mask = FloatArray(w * h)
        shape(x, y, r, ang, flip, X0, Y0, w, h, amp)
        if (tex != null) {
            val s = b[P.TEXSTR] / 100f; val sc = 100f / b[P.TEXSCALE] / fn
            if (fn > 1f) for (yy in 0 until h) { val v = (yy + Y0 + .5f) * sc - .5f + 256; val vi = v.toInt(); val fv = v - vi; val a = (vi and 255) * 256; val c = (vi + 1 and 255) * 256; for (xx in 0 until w) { val m = mask[yy * w + xx]; if (m > 0) { val u = (xx + X0 + .5f) * sc - .5f + 256; val ui = u.toInt(); val fu = u - ui; val i = ui and 255; val j = ui + 1 and 255; fun g(k: Int): Int { return tex[k].toInt() and 255 }; val z = (g(a + i) * (1 - fu) + g(a + j) * fu) * (1 - fv) + (g(c + i) * (1 - fu) + g(c + j) * fu) * fv; mask[yy * w + xx] = maxOf(0f, m - s * (1 - z / 255f)) } } } else
            for (yy in 0 until h) { val v = ((yy + Y0) * sc).toInt() and 255; for (xx in 0 until w) { val m = mask[yy * w + xx]; if (m > 0) mask[yy * w + xx] = maxOf(0f, m - s * (1 - (tex[v * 256 + (((xx + X0) * sc).toInt() and 255)].toInt() and 255) / 255f)) } }
        }
        if (direct) directDab(sm, first, px, py, x, y, r, X0, Y0, w, h, al * fl * b[P.OPACITY] / 100f, col)
        else deposit(X0, Y0, w, h, al, fl, col)
        pend.add(X0, Y0, X1, Y1)
    }

    private fun shape(x: Float, y: Float, r: Float, ang: Float, flip: Boolean, X0: Int, Y0: Int, w: Int, h: Int, amp: Float) {
        val ca = cos(ang); val sa = sin(ang); val rd = 100f / b[P.ROUND]; val hard = b[P.HARD] / 100f
        val big = w * h > 60000; val M = mask
        val f: (Int) -> Unit
        if (tip == null && b.tip != 1) {
            val e = maxOf(1f, (1 - hard) * r); val soft = e > 1.5f; val R = r + .5f; val simple = rd == 1f
            val cx = if (b.aa) x else floor(x) + (if (b[P.SIZE].roundToInt() % 2 == 1) .5f else 0f); val cy = if (b.aa) y else floor(y) + (if (b[P.SIZE].roundToInt() % 2 == 1) .5f else 0f)
            f = { yy ->
                val dy = yy + Y0 + .5f - cy
                for (xx in 0 until w) {
                    val dx = xx + X0 + .5f - cx
                    val d2 = if (simple) dx * dx + dy * dy else { val u = dx * ca + dy * sa; val v = (dy * ca - dx * sa) * rd; u * u + v * v }
                    M[yy * w + xx] = if (!b.aa) (if (d2 <= r * r + .01f) 1f else 0f) else if (d2 >= R * R) 0f else { var m = (R - sqrt(d2)) / e; if (m >= 1f) amp else { if (soft) m = m * m * (3 - 2 * m); m * amp } }
                }
            }
        } else if (b.tip == 1) {
            f = { yy -> val dy = yy + Y0 + .5f - y
                for (xx in 0 until w) { val dx = xx + X0 + .5f - x; val u = abs(dx * ca + dy * sa); val v = abs(dy * ca - dx * sa) * rd
                    val m = ((r + .5f - u).coerceIn(0f, 1f) * (r + .5f - v).coerceIn(0f, 1f)) * amp; M[yy * w + xx] = if (b.aa) m else if (m >= .5f) 1f else 0f } }
        } else {
            var lv = 0; var s = 128; while (lv < tip!!.size - 1 && s / 2 >= r * 2) { lv++; s /= 2 }
            val tp = tip[lv]; val k = s / (2 * r); val fy = if (flip) -1f else 1f
            fun at(i: Int, q: Int) = if (i < 0 || q < 0 || i >= s || q >= s) 0 else tp[q * s + i].toInt() and 255
            f = { yy -> val dy = yy + Y0 + .5f - y
                for (xx in 0 until w) { val dx = xx + X0 + .5f - x
                    val u = (dx * ca + dy * sa + r) * k - .5f; val v = (((dy * ca - dx * sa) * rd) * fy + r) * k - .5f
                    if (u <= -1 || v <= -1 || u >= s || v >= s) M[yy * w + xx] = 0f
                    else { val ui = floor(u).toInt(); val vi = floor(v).toInt(); val a = u - ui; val c = v - vi
                        val m = ((at(ui, vi) * (1 - a) + at(ui + 1, vi) * a) * (1 - c) + (at(ui, vi + 1) * (1 - a) + at(ui + 1, vi + 1) * a) * c) / 255f * amp
                        M[yy * w + xx] = if (b.aa) m else if (m >= .5f) 1f else 0f } } }
        }
        if (big) Par.rows(h, f) else for (yy in 0 until h) f(yy)
    }

    private inline fun tiles(X0: Int, Y0: Int, w: Int, h: Int, f: (ti: Int, x0: Int, y0: Int, x1: Int, y1: Int, ox: Int, oy: Int) -> Unit) {
        for (ty in Y0 / TS..(Y0 + h - 1) / TS) for (tx in X0 / TS..(X0 + w - 1) / TS)
            f(ty * T.tw + tx, maxOf(X0, tx * TS), maxOf(Y0, ty * TS), minOf(X0 + w, tx * TS + TS), minOf(Y0 + h, ty * TS + TS), tx * TS, ty * TS)
    }

    private fun deposit(X0: Int, Y0: Int, w: Int, h: Int, al: Float, fl: Float, col: Int) {
        val hardMode = fl >= .995f && !jitterCol; val Tg = al * 255; val rgb = col and 0xffffff; val clone = b.eng == Eng.CLONE
        tiles(X0, Y0, w, h) { ti, x0, y0, x1, y1, ox, oy ->
            var a = buf[ti]
            for (y in y0 until y1) for (x in x0 until x1) {
                val m = mask[(y - Y0) * w + x - X0]; if (m <= 0.002f) continue
                if (a == null) { a = IntArray(TN); buf[ti] = a }
                val i = (y - oy) * TS + x - ox; val c = a!![i]; val dA = c ushr 24
                var tg = Tg; var rg = rgb
                if (clone) { val s = unpremul((o.cloneSrc ?: T).get(x + o.cloneDx, y + o.cloneDy)); if (s ushr 24 == 0) continue; tg *= (s ushr 24) / 255f; rg = s and 0xffffff }
                if (hardMode) { val nA = (m * tg + .5f).toInt(); if (nA > dA) a[i] = (nA shl 24) or rg }
                else {
                    val k = m * fl
                    val hs = ((x * 73856093) xor (y * 19349663) xor (dabNo * 83492791)); val di = ((hs xor (hs ushr 13)) and 255) / 256f
                    val nA = if (tg > dA) minOf(255, dA + ((tg - dA) * k + di).toInt()) else dA
                    val nr = if (dA == 0) rg else if (jitterCol || clone) { val q = (k * 255).toInt(); lerpC(c or -0x1000000, rg or -0x1000000, q) and 0xffffff } else rg
                    a[i] = (nA shl 24) or nr
                }
            }
        }
    }

    private fun sketch(x: Float, y: Float, p: Float, d: Float) {
        val R = d * 1.5f + 6; val al = (1 - b[P.POPAC] / 100f * (1 - p))
        for (t in trs) line(t.x(ldx.takeIf { web.isNotEmpty() } ?: x, ldy.takeIf { web.isNotEmpty() } ?: y), t.y(ldx.takeIf { web.isNotEmpty() } ?: x, ldy.takeIf { web.isNotEmpty() } ?: y), t.x(x, y), t.y(x, y), al)
        var i = maxOf(0, web.size - 1600)
        while (i < web.size) { val qx = web[i]; val qy = web[i + 1]; val q = hypot(qx - x, qy - y); if (q < R && q > d * .3f && rnd.nextFloat() < .22f) for (t in trs) line(t.x(qx, qy), t.y(qx, qy), t.x(x, y), t.y(x, y), al * .35f); i += 2 }
        web.add(x); web.add(y); ldx = x; ldy = y
    }
    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, al: Float) { val k = fn.roundToInt(); if (k <= 1) thin(x0, y0, x1, y1, al) else { val l = maxOf(.01f, hypot(x1 - x0, y1 - y0)); val ux = -(y1 - y0) / l; val uy = (x1 - x0) / l; for (i in 0 until k) { val q = i - (k - 1) / 2f; thin(x0 + ux * q, y0 + uy * q, x1 + ux * q, y1 + uy * q, al) } } }
    private fun thin(x0: Float, y0: Float, x1: Float, y1: Float, al: Float) {
        val n = maxOf(1, (hypot(x1 - x0, y1 - y0) * 1.5f).toInt())
        for (i in 0..n) { val x = x0 + (x1 - x0) * i / n; val y = y0 + (y1 - y0) * i / n; val X = floor(x - .5f).toInt(); val Y = floor(y - .5f).toInt(); val a = x - .5f - X; val c = y - .5f - Y
            put(X, Y, (1 - a) * (1 - c) * al); put(X + 1, Y, a * (1 - c) * al); put(X, Y + 1, (1 - a) * c * al); put(X + 1, Y + 1, a * c * al); pend.add(maxOf(0, X), maxOf(0, Y), minOf(W, X + 2), minOf(H, Y + 2)) }
    }
    private fun put(x: Int, y: Int, m: Float) {
        if (x < 0 || y < 0 || x >= W || y >= H || m < .01f) return
        val ti = y / TS * T.tw + x / TS; val a = buf[ti] ?: IntArray(TN).also { buf[ti] = it }; val i = (y % TS) * TS + x % TS; val dA = a[i] ushr 24
        a[i] = ((dA + ((255 - dA) * m * .7f).toInt()) shl 24) or (color and 0xffffff)
    }

    private fun read(x0: Int, y0: Int, w: Int, h: Int) { if (scr.size < w * h) scr = IntArray(w * h); for (y in 0 until h) for (x in 0 until w) scr[y * w + x] = T.get(x + x0, y + y0) }

    private fun directDab(sm: Sm, first: Boolean, px: Float, py: Float, x: Float, y: Float, r: Float, X0: Int, Y0: Int, w: Int, h: Int, k0: Float, col: Int) {
        val e = b.eng; val dx = x - px; val dy = y - py
        sm.on = true
        if (e == Eng.MIX) {
            var a = 0f; var rr = 0f; var g = 0f; var bb = 0f; var n = 0; val st = maxOf(1, (r / 4).toInt())
            var yy = maxOf(0, (y - r * .7f).toInt()); while (yy < minOf(H.toFloat(), y + r * .7f + 1)) { var xx = maxOf(0, (x - r * .7f).toInt()); while (xx < minOf(W.toFloat(), x + r * .7f + 1)) { val c = T.get(xx, yy); a += c ushr 24; rr += c shr 16 and 255; g += c shr 8 and 255; bb += c and 255; n++; xx += st }; yy += st }
            if (n == 0) return
            a /= n; rr /= n; g /= n; bb /= n
            val s = if (first) 0f else b[P.STRETCH] / 100f * .98f
            sm.a = a + (sm.a - a) * s; sm.r = rr + (sm.r - rr) * s; sm.g = g + (sm.g - g) * s; sm.b = bb + (sm.b - bb) * s
            val q = b[P.PAINT] / 100f
            // tinta com alfa cheio; sobre transparente a mistura não escurece porque tudo é pré-multiplicado
            val pa = 255f; val A = sm.a + (pa - sm.a) * q
            val dep = argb(c8(A), minOf(c8(A), c8(sm.r + ((col shr 16 and 255) - sm.r) * q)), minOf(c8(A), c8(sm.g + ((col shr 8 and 255) - sm.g) * q)), minOf(c8(A), c8(sm.b + ((col and 255) - sm.b) * q)))
            apply(X0, Y0, w, h, k0) { _, _, _, c, m -> lerpC(c, dep, m) }
            return
        }
        if (first && (e == Eng.SMEAR || e == Eng.PUSH)) return
        val pad = when (e) { Eng.SMEAR, Eng.PUSH -> minOf(400, ceil(maxOf(abs(dx), abs(dy))).toInt() + 2); Eng.BLUR, Eng.SHARPEN -> 2; Eng.LIGHTEN, Eng.DARKEN, Eng.SPONGE -> 0; else -> 2 + (r * .12f).toInt() }
        val sx = X0 - pad; val sy = Y0 - pad; val sw = w + 2 * pad; val sh = h + 2 * pad
        read(sx, sy, sw, sh)
        fun at(ix: Int, iy: Int) = scr[(iy - sy).coerceIn(0, sh - 1) * sw + (ix - sx).coerceIn(0, sw - 1)]
        fun bi(fx: Float, fy: Float): Int { val gx = floor(fx).toInt(); val gy = floor(fy).toInt(); val a = ((fx - gx) * 255).toInt(); val c = ((fy - gy) * 255).toInt(); return lerpC(lerpC(at(gx, gy), at(gx + 1, gy), a), lerpC(at(gx, gy + 1), at(gx + 1, gy + 1), a), c) }
        when (e) {
            Eng.SMEAR -> { val q = (b[P.PAINT] * 1.28f * .3f).toInt(); val pc = col or -0x1000000; apply(X0, Y0, w, h, k0) { xx, yy, _, c, m -> var s = bi(xx - dx, yy - dy); if (q > 0) s = lerpC(s, pc, q); lerpC(c, s, m) } }
            Eng.PUSH -> apply(X0, Y0, w, h, 1f) { xx, yy, mf, c, _ -> val q = mf * k0; if (q < .004f) c else bi(xx - dx * q, yy - dy * q) }
            Eng.BLOAT, Eng.PINCH -> { val s = if (e == Eng.BLOAT) -.1f else .1f; apply(X0, Y0, w, h, 1f) { xx, yy, mf, _, _ -> val q = 1 + s * mf * k0; bi(x - .5f + (xx + .5f - x) * q, y - .5f + (yy + .5f - y) * q) } }
            Eng.TWIRL_L, Eng.TWIRL_R -> { val s = if (e == Eng.TWIRL_L) .1f else -.1f; apply(X0, Y0, w, h, 1f) { xx, yy, mf, _, _ -> val t = s * mf * k0; val ux = xx + .5f - x; val uy = yy + .5f - y; val c = cos(t); val z = sin(t); bi(x - .5f + ux * c - uy * z, y - .5f + ux * z + uy * c) } }
            Eng.BLUR, Eng.SHARPEN -> apply(X0, Y0, w, h, k0) { xx, yy, _, c, m ->
                var a = 0; var rr = 0; var g = 0; var bb = 0
                for (q in -2..2) for (z in -2..2) { val v = at(xx + z, yy + q); a += v ushr 24; rr += v shr 16 and 255; g += v shr 8 and 255; bb += v and 255 }
                if (e == Eng.BLUR) lerpC(c, argb((a + 12) / 25, (rr + 12) / 25, (g + 12) / 25, (bb + 12) / 25), m)
                else { val ca = c ushr 24; fun s(v: Int, avg: Int) = (v + (v - avg / 25) * m / 400).coerceIn(0, ca)
 argb(ca, s(c shr 16 and 255, rr), s(c shr 8 and 255, g), s(c and 255, bb)) } }
            Eng.LIGHTEN -> apply(X0, Y0, w, h, k0 * .25f) { _, _, _, c, m -> lerpC(c, scale(-1, c ushr 24), m) }
            Eng.DARKEN -> apply(X0, Y0, w, h, k0 * .25f) { _, _, _, c, m -> lerpC(c, c and -0x1000000, m) }
            Eng.SPONGE -> apply(X0, Y0, w, h, k0 * .25f) { _, _, _, c, m -> val a = c ushr 24; val l = lum(c); fun s(v: Int) = (v + (v - l) * m / 200).coerceIn(0, a)
 argb(a, s(c shr 16 and 255), s(c shr 8 and 255), s(c and 255)) }
            else -> {}
        }
    }

    private inline fun apply(X0: Int, Y0: Int, w: Int, h: Int, k: Float, f: (x: Int, y: Int, mf: Float, c: Int, m: Int) -> Int) {
        tiles(X0, Y0, w, h) { ti, x0, y0, x1, y1, ox, oy ->
            val a = wr.tile(ti)
            for (y in y0 until y1) for (x in x0 until x1) {
                var mf = mask[(y - Y0) * w + x - X0]; if (mf <= .002f) continue
                if (o.sel != null) { mf *= (o.sel[y * W + x].toInt() and 255) / 255f; if (mf <= 0f) continue }
                val i = (y - oy) * TS + x - ox; val c = a[i]
                val m = (mf * k * 255 + .5f).toInt(); var r = f(x, y, mf, c, m)
                if (o.lockAlpha) { val ca = c ushr 24; if (ca == 0) continue; val ra = r ushr 24; r = if (ra == 0) c else if (ra == ca) r else scale(unpremul(r) or -0x1000000, ca) }
                a[i] = r
            }
        }
    }

    /** Aplica o que mudou desde a última chamada; devolve a área alterada. */
    fun flush(): IRect {
        val r = pend.copy().clip(W, H); pend.clear()
        if (r.empty) return r
        if (!direct) { ks?.beforeMerge(); merge(r) }
        dirty.add(r); return r
    }
    private fun merge(r: IRect) {
        val op = if (kp != null && !kp.wash) 255 else (b[P.OPACITY] * 2.55f + .5f).toInt(); val md = b.mode; val mb = ks?.mbuf; val mo = kp?.maskOp ?: ""; val pap = kp?.takeIf { it.texStroke }; val pst = pap?.texStr?.v ?: 1f; val ks = ks
        val jobs = ArrayList<IntArray>()
        tiles(r.x0, r.y0, r.w, r.h) { ti, x0, y0, x1, y1, ox, oy -> if (buf[ti] != null) { wr.tile(ti); if (ks != null && ks.filter) ks.filtered(ti); jobs.add(intArrayOf(ti, x0 - ox, y0 - oy, x1 - ox, y1 - oy, ox, oy)) } }
        val f = { k: Int ->
            val q = jobs[k]; val s = buf[q[0]]!!; val d = T.t[q[0]]!!; val or = wr.orig[q[0]]; val mk = mb?.get(q[0]); val fl = if (ks != null && ks.filter) ks.filtered(q[0]) else null
            for (y in q[2] until q[4]) for (x in q[1] until q[3]) {
                val i = y * TS + x; val base = if (or != null) or[i] else 0; val c = s[i]; var a = c ushr 24
                if (a == 0) { d[i] = base; continue }
                if (edge != null) a = edge[a]
                if (mb != null) { a = Kr.maskOp(mo, if (mk == null) 0 else mk[i] ushr 24, a); if (a == 0) { d[i] = base; continue } }
                if (pap != null) a = (pap.paper(x + q[5], y + q[6], a / 255f, pst, fn) * 255 + .5f).toInt()
                a = d255(a * op)
                if (o.sel != null) a = d255(a * (o.sel[(y + q[6]) * W + x + q[5]].toInt() and 255))
                d[i] = if (fl != null) { val z = lerpC(base, fl[i], a); if (!o.lockAlpha) z else if (z ushr 24 == 0) base else scale(unpremul(z) or -0x1000000, base ushr 24) } else if (erase) { if (o.lockAlpha) base else scale(base, 255 - a) } else {
                    val sp = scale(c or -0x1000000, a)
                    if (o.lockAlpha) { val ba = base ushr 24; if (ba == 0) 0 else scale(Blend.px(md, unpremul(base) or -0x1000000, sp) or -0x1000000, ba) }
                    else Blend.px(md, base, sp)
                }
            }
        }
        if (jobs.size > 4) Par.each(jobs.size, f) else for (k in jobs.indices) f(k)
    }

    fun finish(): IRect {
        if (n == 0) return IRect()
        if (total < 0) {
            if (b.catchUp) { val x = sx; val y = sy; val p = sp; val k = maxOf(2, (hypot(tx - x, ty - y) / 8).toInt()); for (i in 1..k) { val t = i / k.toFloat(); point(x + (tx - x) * t, y + (ty - y) * t, p + (tp - p) * t) } }
            if (b[P.TOUT] > 0 && !direct) { tail(); var t = 0f; for (i in 4 until rec.size step 4) t += hypot(rec[i] - rec[i - 4], rec[i + 1] - rec[i - 3]); restart(t); return flush() }
        }
        tail(); return flush()
    }
    private fun tail() { if (!hasDab && ks != null) { kset(k0, bx, by, bp, tms); ks?.dot(k0); hasDab = true } else if (!hasDab) dab(bx, by, bp) else if (n >= 2) seg((ax + bx) / 2, (ay + by) / 2, (ap + bp) / 2, bx, by, bp, bx, by, bp) }
    private fun restart(len: Float) {
        for (i in buf.indices) buf[i]?.fill(0)
        rnd = java.util.Random(seed); sms = List(trs.size) { Sm() }; n = 0; acc = 0f; dist = 0f; speed = 0f; hasDab = false; dabNo = 0; web.clear(); total = len; kd = 0f; if (ks != null) ks = kst()
        for (i in 0 until rec.size step 4) { tilt = rec[i + 3]; path(rec[i], rec[i + 1], rec[i + 2]) }
        tail(); pend.add(dirty)
    }
    /** Redesenha a partir de pontos já processados (camadas vetoriais, figuras). */
    fun replay(pts: FloatArray): IRect {
        var len = 0f; for (i in 3 until pts.size step 3) len += hypot(pts[i] - pts[i - 3], pts[i + 1] - pts[i - 2])
        total = len; for (i in pts.indices step 3) { rec.add(pts[i]); rec.add(pts[i + 1]); rec.add(pts[i + 2]); rec.add(0f); path(pts[i], pts[i + 1], pts[i + 2]) }
        tail(); return flush()
    }
}

object Vec {
    /** Reconstrói os pixels de uma camada vetorial. */
    fun render(l: Layer, w: Int, h: Int) {
        l.px = Tiles(w, h)
        for (s in l.strokes) { val b = s.brush.copy(); b[P.SIZE] = b[P.SIZE] * s.width; Stroker(Writer(l.px), b, s.color, s.seed, StrokeOpts()).replay(s.pts) }
    }
    private fun near(s: VStroke, x: Float, y: Float, r: Float): Int { val rr = r + s.brush[P.SIZE] * s.brush.fine * s.width / 2; for (i in s.pts.indices step 3) { if (hypot(s.pts[i] - x, s.pts[i + 1] - y) < rr) return i; if (i >= 3) { val t = segDist(s.pts[i - 3], s.pts[i - 2], s.pts[i], s.pts[i + 1], x, y); if (t < rr) return i } }; return -1 }
    fun segDist(x0: Float, y0: Float, x1: Float, y1: Float, x: Float, y: Float): Float { val dx = x1 - x0; val dy = y1 - y0; val l = dx * dx + dy * dy; val t = if (l == 0f) 0f else (((x - x0) * dx + (y - y0) * dy) / l).coerceIn(0f, 1f); return hypot(x0 + dx * t - x, y0 + dy * t - y) }
    fun hit(l: Layer, x: Float, y: Float, r: Float) = l.strokes.indexOfLast { near(it, x, y, r) >= 0 }
    fun eraseWhole(l: Layer, x: Float, y: Float, r: Float): Boolean { val n = l.strokes.filter { near(it, x, y, r) < 0 }; val c = n.size != l.strokes.size; l.strokes = n; return c }
    /** Apaga do ponto tocado até o cruzamento mais próximo em cada direção. */
    fun eraseToCross(l: Layer, x: Float, y: Float, r: Float): Boolean {
        val out = ArrayList<VStroke>(); var ch = false
        for (s in l.strokes) {
            val i = near(s, x, y, r); if (i < 0) { out.add(s); continue }
            ch = true; val n = s.pts.size / 3; val at = i / 3; var a = -1; var b = n
            for (k in 1 until n) if (crosses(l, s, k)) { if (k <= at) a = k else if (b == n) b = k }
            if (a >= 1) out.add(s.with(pts = s.pts.copyOfRange(0, (a + 1) * 3))); if (b < n - 1) out.add(s.with(pts = s.pts.copyOfRange((b - 1) * 3, n * 3)))
        }
        l.strokes = out; return ch
    }
    private fun crosses(l: Layer, s: VStroke, k: Int): Boolean {
        val p = s.pts; val ax = p[k * 3 - 3]; val ay = p[k * 3 - 2]; val bx = p[k * 3]; val by = p[k * 3 + 1]
        for (q in l.strokes) if (q !== s) for (j in 3 until q.pts.size step 3) {
            val cx = q.pts[j - 3]; val cy = q.pts[j - 2]; val dx = q.pts[j]; val dy = q.pts[j + 1]
            val d1 = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax); val d2 = (bx - ax) * (dy - ay) - (by - ay) * (dx - ax); val d3 = (dx - cx) * (ay - cy) - (dy - cy) * (ax - cx); val d4 = (dx - cx) * (by - cy) - (dy - cy) * (bx - cx)
            if (d1 * d2 < 0 && d3 * d4 < 0) return true
        }
        return false
    }
    /** Ramer–Douglas–Peucker. */
    fun simplify(p: FloatArray, eps: Float): FloatArray {
        val n = p.size / 3; if (n < 3) return p; val keep = BooleanArray(n); keep[0] = true; keep[n - 1] = true
        fun go(a: Int, b: Int) { var m = 0f; var k = -1; for (i in a + 1 until b) { val d = segDist(p[a * 3], p[a * 3 + 1], p[b * 3], p[b * 3 + 1], p[i * 3], p[i * 3 + 1]); if (d > m) { m = d; k = i } }; if (m > eps && k > 0) { keep[k] = true; go(a, k); go(k, b) } }
        go(0, n - 1); return FloatArray(keep.count { it } * 3).also { o -> var j = 0; for (i in 0 until n) if (keep[i]) { o[j++] = p[i * 3]; o[j++] = p[i * 3 + 1]; o[j++] = p[i * 3 + 2] } }
    }
}

object Presets {
    /** Espaçamento do preset em %, como aparece no controle. */
    fun krSpacing(p: KPreset) = (when (p.op) { "deformbrush" -> p.x("Brush/spacing", .15f); "spraybrush" -> p.x("Spray/spacing", .5f); "roundmarker" -> .1f; "gridbrush" -> .5f; else -> if (p.main.asp > 0) p.main.asp else p.main.sp } * 100).coerceIn(1f, 200f)
    /** Todos os pincéis do Krita; as borrachas entram também na ferramenta Borracha. */
    fun krita(): List<Brush> = Kr.names.map { krita(it) } + Kr.names.filter { it.startsWith("a)") }.map { krita(it, "Borracha") }
    fun krita(name: String, cat: String = "Krita") = Brush(name, cat).apply { val p = Kr.get(name)!!; kr = name; eng = if (p.op == "duplicate") Eng.CLONE else Eng.KRITA; this[P.SIZE] = p.dia; this[P.SPACING] = krSpacing(p); this[P.STAB] = 0f
        this[P.OPACITY] = p.x("OpacityValue", 1f) * 100; this[P.FLOW] = p.x("FlowValue", 1f) * 100; if (p.op == "colorsmudge" || p.op == "deformbrush") this[P.OPACITY] = 100f
        if (p.comp == "erase") erase = true; mode = when (p.comp) { "add", "linear_dodge" -> Mode.ADD; "multiply" -> Mode.MULTIPLY; "dodge" -> Mode.DODGE; "lighten" -> Mode.LIGHTEN; "overlay" -> Mode.OVERLAY; "color" -> Mode.COLOR; "burn" -> Mode.BURN; "darken" -> Mode.DARKEN; "screen" -> Mode.SCREEN; "luminize" -> Mode.LUM; else -> Mode.NORMAL } }
    private fun b(cat: String, name: String, f: Brush.() -> Unit) = Brush(name, cat).apply(f)
    fun all(): List<Brush> = base().let { l -> val i = l.indexOfLast { it.cat == "Lápis" } + 1; l.take(i) + pencils() + l.drop(i) }
    /** Um lápis: ponta, dureza da borda, cobertura e grão. Deitar a caneta, a partir de 35°, alarga e clareia. */
    private fun pencil(name: String, size: Float, psize: Float, opac: Float, popac: Float, flow: Float, hard: Float, grain: Float, scale: Float = 100f, tex: Int = 1, tilt: Float = 200f, soft: Float = 45f, f: Brush.() -> Unit = {}) = b("Lápis", name) {
        this[P.SIZE] = size; this[P.PSIZE] = psize; this[P.OPACITY] = opac; this[P.POPAC] = popac; this[P.FLOW] = flow; this[P.HARD] = hard; this[P.TEXSTR] = grain; this[P.TEXSCALE] = scale; this.tex = tex; this[P.TILT] = tilt; this[P.TSOFT] = soft; this[P.TMIN] = 35f; f() }
    /** Lápis novos: graduações do grafite, tipos de esboço, sombra e cor. */
    fun pencils(): List<Brush> = listOf(
        pencil("Lápis 4H", 4f, 15f, 45f, 70f, 55f, 80f, 45f, 70f),
        pencil("Lápis 2H", 5f, 25f, 62f, 75f, 60f, 75f, 50f, 80f),
        pencil("Lápis 2B", 9f, 45f, 100f, 80f, 82f, 58f, 56f),
        pencil("Lápis 4B", 12f, 50f, 100f, 70f, 90f, 50f, 54f, 110f),
        pencil("Lápis 8B", 20f, 55f, 100f, 55f, 86f, 55f, 42f, 125f),
        pencil("Lápis real", 8f, 70f, 92f, 80f, 75f, 60f, 72f, 90f) { this[P.JOPAC] = 18f; this[P.JSIZE] = 10f },
        pencil("Lápis de rascunho", 16f, 65f, 85f, 85f, 60f, 40f, 82f, 120f) { this[P.JOPAC] = 30f; this[P.JSIZE] = 20f },
        pencil("Lápis afinado", 10f, 90f, 95f, 60f, 80f, 65f, 60f, 90f) { this[P.TIN] = 35f; this[P.TOUT] = 60f },
        pencil("Lápis de design", 6f, 30f, 95f, 65f, 85f, 75f, 40f, 80f) { this[P.STAB] = 18f },
        pencil("Lapiseira 0,3", 2f, 10f, 90f, 55f, 90f, 90f, 22f, 70f, tilt = 0f, soft = 0f),
        pencil("Lápis deitado", 60f, 25f, 60f, 90f, 35f, 15f, 78f, 130f, tilt = 60f, soft = 20f) { this[P.SPACING] = 6f },
        pencil("Grafite em barra", 44f, 15f, 85f, 85f, 55f, 80f, 75f, 150f, tilt = 60f, soft = 20f) { this.tip = 1; this[P.ROUND] = 35f; this[P.ANGLE] = 30f; this[P.SPACING] = 5f },
        pencil("Lápis de cor", 10f, 35f, 80f, 75f, 60f, 60f, 74f, 110f) { this[P.JVAL] = 3f },
        pencil("Lápis de cor macio", 18f, 40f, 90f, 70f, 70f, 35f, 58f, 140f) { this[P.JVAL] = 3f },
        pencil("Lápis aquarelável", 16f, 45f, 70f, 70f, 60f, 50f, 40f, 130f, tex = 3) { this[P.EDGE] = 45f; this.mode = Mode.MULTIPLY },
        pencil("Lápis carvão", 15f, 60f, 100f, 65f, 85f, 45f, 82f, 120f, tex = 4) { this[P.JOPAC] = 20f },
        pencil("Lápis dermatográfico", 14f, 30f, 95f, 45f, 90f, 80f, 55f, 160f, tex = 4)
    )
    private fun base(): List<Brush> = listOf(
        b("Caneta", "Caneta G") { this[P.SIZE] = 10f; this[P.PSIZE] = 95f; this[P.GAMMA] = 80f; this[P.STAB] = 15f; this[P.SPACING] = 5f },
        b("Caneta", "Caneta Maru") { this[P.SIZE] = 6f; this[P.PSIZE] = 80f; this[P.STAB] = 15f; this[P.SPACING] = 5f; this[P.TIN] = 20f; this[P.TOUT] = 20f },
        b("Caneta", "Nanquim técnico") { this[P.SIZE] = 5f; this[P.STAB] = 20f; this[P.SPACING] = 6f },
        b("Caneta", "Caligrafia") { this[P.SIZE] = 22f; this[P.ROUND] = 18f; this[P.ANGLE] = 45f; this[P.SPACING] = 3f; this[P.STAB] = 15f },
        b("Caneta", "Entrada e saída") { this[P.SIZE] = 12f; this[P.TIN] = 120f; this[P.TOUT] = 120f; this[P.STAB] = 25f; this[P.SPACING] = 5f },
        b("Caneta", "Pena áspera") { this[P.SIZE] = 12f; this[P.PSIZE] = 90f; this[P.TEXSTR] = 45f; this.tex = 4; this[P.SPACING] = 6f; this[P.HARD] = 90f },
        b("Caneta", "Pixel (sem suavização)") { this[P.SIZE] = 1f; this.aa = false; this[P.STAB] = 0f; this[P.SPACING] = 20f },
        b("Caneta", "Marcador") { this[P.SIZE] = 30f; this[P.OPACITY] = 60f; this.tip = 1; this.follow = false; this[P.ROUND] = 45f; this[P.ANGLE] = 60f; this[P.SPACING] = 4f; this.mode = Mode.MULTIPLY },
        b("Lápis", "Lápis HB") { this[P.SIZE] = 7f; this[P.PSIZE] = 40f; this[P.POPAC] = 85f; this[P.HARD] = 60f; this[P.TEXSTR] = 60f; this.tex = 1; this[P.FLOW] = 70f; this[P.TILT] = 300f },
        b("Lápis", "Lápis 6B") { this[P.SIZE] = 14f; this[P.PSIZE] = 50f; this[P.POPAC] = 80f; this[P.HARD] = 40f; this[P.TEXSTR] = 70f; this.tex = 1; this[P.FLOW] = 80f; this[P.TILT] = 300f },
        b("Lápis", "Lapiseira") { this[P.SIZE] = 3f; this[P.PSIZE] = 20f; this[P.POPAC] = 70f; this[P.TEXSTR] = 30f; this.tex = 1 },
        b("Lápis", "Giz pastel") { this[P.SIZE] = 40f; this.tip = 2; this[P.JANGLE] = 100f; this[P.TEXSTR] = 50f; this.tex = 4; this[P.FLOW] = 60f; this[P.POPAC] = 60f; this[P.SPACING] = 12f },
        b("Lápis", "Carvão") { this[P.SIZE] = 46f; this.tip = 9; this.follow = true; this[P.TEXSTR] = 55f; this.tex = 1; this[P.FLOW] = 50f; this[P.POPAC] = 70f; this[P.JSIZE] = 15f; this[P.SPACING] = 8f },
        b("Lápis", "Giz de cera") { this[P.SIZE] = 24f; this[P.HARD] = 70f; this[P.TEXSTR] = 80f; this.tex = 4; this[P.TEXSCALE] = 140f; this[P.POPAC] = 40f },
        b("Pincel", "Aquarela com borda") { this[P.SIZE] = 60f; this[P.HARD] = 55f; this[P.OPACITY] = 85f; this[P.EDGE] = 78f; this[P.PSIZE] = 50f; this[P.TEXSTR] = 18f; this.tex = 3; this[P.STAB] = 5f; this.mode = Mode.MULTIPLY },
        b("Pincel", "Aquarela úmida") { this[P.SIZE] = 80f; this[P.HARD] = 5f; this[P.FLOW] = 18f; this[P.OPACITY] = 60f; this[P.EDGE] = 30f; this[P.PFLOW] = 80f; this.tex = 3; this[P.TEXSTR] = 12f },
        b("Pincel", "Óleo") { this.eng = Eng.MIX; this[P.SIZE] = 40f; this.tip = 3; this[P.PAINT] = 45f; this[P.STRETCH] = 80f; this[P.SPACING] = 5f; this.follow = true; this[P.FLOW] = 90f },
        b("Pincel", "Guache") { this.eng = Eng.MIX; this[P.SIZE] = 40f; this[P.HARD] = 85f; this[P.PAINT] = 65f; this[P.STRETCH] = 40f; this[P.SPACING] = 6f; this[P.PSIZE] = 40f },
        b("Pincel", "Pintura opaca") { this[P.SIZE] = 44f; this[P.HARD] = 75f; this[P.POPAC] = 60f; this[P.FLOW] = 80f; this[P.SPACING] = 8f },
        b("Pincel", "Pincel seco") { this[P.SIZE] = 50f; this.tip = 17; this.follow = true; this[P.SPACING] = 3f; this[P.TEXSTR] = 25f; this.tex = 1; this[P.PSIZE] = 30f },
        b("Pincel", "Sumi-ê") { this[P.SIZE] = 42f; this[P.PSIZE] = 100f; this[P.VSIZE] = -60f; this.tip = 3; this.follow = true; this[P.SPACING] = 2f; this[P.TOUT] = 60f; this[P.STAB] = 15f },
        b("Aerógrafo", "Macio") { this[P.SIZE] = 160f; this[P.HARD] = 0f; this[P.FLOW] = 12f; this[P.PFLOW] = 60f },
        b("Aerógrafo", "Forte") { this[P.SIZE] = 90f; this[P.HARD] = 35f; this[P.FLOW] = 30f; this[P.PFLOW] = 50f },
        b("Aerógrafo", "Spray") { this[P.SIZE] = 6f; this[P.SCATTER] = 1500f; this[P.COUNT] = 14f; this[P.JSIZE] = 80f; this[P.SPACING] = 150f; this[P.JOPAC] = 40f },
        b("Aerógrafo", "Respingos") { this[P.SIZE] = 90f; this.tip = 4; this[P.JANGLE] = 100f; this[P.JSIZE] = 60f; this[P.SCATTER] = 120f; this[P.SPACING] = 45f },
        b("Aerógrafo", "Brilho (adicionar)") { this[P.SIZE] = 120f; this[P.HARD] = 0f; this[P.FLOW] = 15f; this[P.OPACITY] = 70f; this.mode = Mode.ADD_GLOW },
        b("Aerógrafo", "Retícula") { this[P.SIZE] = 120f; this.tex = 5; this[P.TEXSTR] = 100f; this[P.HARD] = 20f; this[P.SPACING] = 8f },
        b("Decoração", "Folhas") { this[P.SIZE] = 50f; this.tip = 5; this[P.JANGLE] = 100f; this[P.JSIZE] = 50f; this[P.SCATTER] = 130f; this[P.SPACING] = 35f; this[P.JHUE] = 8f; this[P.JVAL] = 18f },
        b("Decoração", "Capim") { this[P.SIZE] = 70f; this.tip = 7; this[P.JSIZE] = 40f; this[P.JANGLE] = 6f; this[P.SPACING] = 28f; this[P.JHUE] = 5f; this[P.JVAL] = 15f },
        b("Decoração", "Nuvens") { this[P.SIZE] = 160f; this.tip = 8; this[P.JANGLE] = 100f; this[P.JSIZE] = 50f; this[P.SCATTER] = 60f; this[P.FLOW] = 25f; this[P.SPACING] = 20f },
        b("Decoração", "Estrelas") { this[P.SIZE] = 30f; this.tip = 6; this[P.JANGLE] = 100f; this[P.JSIZE] = 80f; this[P.SCATTER] = 250f; this[P.SPACING] = 90f },
        b("Decoração", "Cintilar") { this[P.SIZE] = 60f; this.tip = 10; this[P.JSIZE] = 60f; this[P.SCATTER] = 200f; this[P.SPACING] = 60f; this.mode = Mode.ADD },
        b("Decoração", "Pétalas") { this[P.SIZE] = 36f; this.tip = 11; this[P.JANGLE] = 100f; this[P.JSIZE] = 60f; this[P.SCATTER] = 250f; this[P.SPACING] = 80f; this[P.JVAL] = 10f },
        b("Decoração", "Neve") { this[P.SIZE] = 40f; this.tip = 12; this[P.JANGLE] = 50f; this[P.JSIZE] = 75f; this[P.SCATTER] = 300f; this[P.SPACING] = 90f },
        b("Decoração", "Corações") { this[P.SIZE] = 34f; this.tip = 13; this[P.JANGLE] = 15f; this[P.JSIZE] = 50f; this[P.SCATTER] = 150f; this[P.SPACING] = 90f },
        b("Decoração", "Corrente") { this[P.SIZE] = 30f; this.tip = 14; this.follow = true; this[P.SPACING] = 58f },
        b("Decoração", "Renda") { this[P.SIZE] = 40f; this.tip = 15; this.follow = true; this[P.SPACING] = 100f },
        b("Decoração", "Hachura") { this[P.SIZE] = 60f; this.tex = 6; this[P.TEXSTR] = 100f; this[P.SPACING] = 6f },
        b("Decoração", "Hachura cruzada") { this[P.SIZE] = 60f; this.tex = 7; this[P.TEXSTR] = 100f; this[P.SPACING] = 6f },
        b("Decoração", "Esboço em teia") { this.eng = Eng.SKETCH; this[P.SIZE] = 30f; this[P.OPACITY] = 80f; this[P.SPACING] = 14f; this[P.STAB] = 5f },
        b("Borracha", "Dura") { this[P.SIZE] = 30f; this.erase = true; this[P.SPACING] = 6f },
        b("Borracha", "Macia") { this[P.SIZE] = 80f; this.erase = true; this[P.HARD] = 0f; this[P.FLOW] = 35f },
        b("Borracha", "Amassável") { this[P.SIZE] = 50f; this.erase = true; this[P.HARD] = 30f; this[P.POPAC] = 90f; this[P.TEXSTR] = 40f; this.tex = 1; this[P.FLOW] = 40f },
        b("Misturar", "Desfocar cor") { this.eng = Eng.MIX; this[P.SIZE] = 50f; this[P.PAINT] = 0f; this[P.STRETCH] = 60f; this[P.HARD] = 40f; this[P.SPACING] = 8f; this[P.FLOW] = 70f },
        b("Misturar", "Dedo") { this.eng = Eng.SMEAR; this[P.SIZE] = 50f; this[P.PAINT] = 0f; this[P.HARD] = 40f; this[P.SPACING] = 4f; this[P.FLOW] = 85f },
        b("Misturar", "Espátula") { this.eng = Eng.SMEAR; this[P.SIZE] = 60f; this[P.PAINT] = 0f; this.tip = 3; this.follow = true; this[P.SPACING] = 3f; this[P.FLOW] = 95f },
        b("Misturar", "Desfoque") { this.eng = Eng.BLUR; this[P.SIZE] = 60f; this[P.HARD] = 20f; this[P.SPACING] = 12f },
        b("Misturar", "Nitidez") { this.eng = Eng.SHARPEN; this[P.SIZE] = 60f; this[P.HARD] = 20f; this[P.FLOW] = 40f; this[P.SPACING] = 15f },
        b("Misturar", "Clarear") { this.eng = Eng.LIGHTEN; this[P.SIZE] = 80f; this[P.HARD] = 0f; this[P.FLOW] = 40f },
        b("Misturar", "Escurecer") { this.eng = Eng.DARKEN; this[P.SIZE] = 80f; this[P.HARD] = 0f; this[P.FLOW] = 40f },
        b("Misturar", "Saturar") { this.eng = Eng.SPONGE; this[P.SIZE] = 80f; this[P.HARD] = 0f; this[P.FLOW] = 40f },
        b("Misturar", "Clonar") { this.eng = Eng.CLONE; this[P.SIZE] = 60f; this[P.HARD] = 50f },
        b("Liquefazer", "Empurrar") { this.eng = Eng.PUSH; this[P.SIZE] = 140f; this[P.HARD] = 0f; this[P.SPACING] = 4f },
        b("Liquefazer", "Inflar") { this.eng = Eng.BLOAT; this[P.SIZE] = 140f; this[P.HARD] = 0f; this[P.SPACING] = 6f },
        b("Liquefazer", "Contrair") { this.eng = Eng.PINCH; this[P.SIZE] = 140f; this[P.HARD] = 0f; this[P.SPACING] = 6f },
        b("Liquefazer", "Girar ↺") { this.eng = Eng.TWIRL_L; this[P.SIZE] = 160f; this[P.HARD] = 0f; this[P.SPACING] = 5f },
        b("Liquefazer", "Girar ↻") { this.eng = Eng.TWIRL_R; this[P.SIZE] = 160f; this[P.HARD] = 0f; this[P.SPACING] = 5f }
    )
}
