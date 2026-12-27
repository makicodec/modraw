package app.nanquim.engine

import java.io.DataInputStream
import java.util.zip.InflaterInputStream
import kotlin.math.*

/*
 * Pincéis do Krita. As fórmulas seguem o código-fonte do Krita (plugins/paintops, libs/brush, libs/image, libs/pigment);
 * as pontas, texturas e parâmetros em resources/krita são os originais do pacote padrão, em domínio público (CC-0).
 */

/** Curva cúbica natural de 0 a 1, igual à KisCubicCurve, guardada em 257 passos. */
class KCurve(s: String) {
    private val t = FloatArray(257)
    init {
        val p = s.split(' ').map { q -> q.split(',').map { it.toDouble() } }; val n = p.size - 1
        val m = DoubleArray(n + 1)
        if (n > 1) { val a = DoubleArray(n + 1); val b = DoubleArray(n + 1)
            for (i in 1 until n) { val h0 = p[i][0] - p[i - 1][0]; val h1 = p[i + 1][0] - p[i][0]; val d = 6 * ((p[i + 1][1] - p[i][1]) / h1 - (p[i][1] - p[i - 1][1]) / h0); val q = 2 * (h0 + h1) - h0 * a[i - 1]; a[i] = h1 / q; b[i] = (d - h0 * b[i - 1]) / q }
            for (i in n - 1 downTo 1) m[i] = b[i] - a[i] * m[i + 1] }
        for (k in 0..256) { val x = k / 256.0
            t[k] = (if (x <= p[0][0]) p[0][1] else if (x >= p[n][0]) p[n][1] else { var i = 0; while (x > p[i + 1][0]) i++; val h = p[i + 1][0] - p[i][0]; val u = (p[i + 1][0] - x) / h; val v = (x - p[i][0]) / h; u * p[i][1] + v * p[i + 1][1] + ((u * u * u - u) * m[i] + (v * v * v - v) * m[i + 1]) * h * h / 6 }).coerceIn(0.0, 1.0).toFloat() }
    }
    fun at(x: Float): Float { val q = x.coerceIn(0f, 1f) * 256; val i = minOf(255, q.toInt()); return t[i] + (t[i + 1] - t[i]) * (q - i) }
}

/** O que a caneta informa em cada carimbo. ang = direção do traço. */
class KInfo { @JvmField var x = 0f; @JvmField var y = 0f; @JvmField var p = 0f; @JvmField var elev = 1f; @JvmField var tdir = 0f; @JvmField var speed = 0f; @JvmField var t = 0f; @JvmField var ang = 0f; @JvmField var dist = 0f; @JvmField var seq = 0; /** Afinamento de entrada e saída. */ @JvmField var tp = 1f
    fun set(o: KInfo): KInfo { x = o.x; y = o.y; p = o.p; elev = o.elev; tdir = o.tdir; speed = o.speed; t = o.t; ang = o.ang; dist = o.dist; seq = o.seq; tp = o.tp; return this }
    fun mix(a: KInfo, b: KInfo, k: Float): KInfo { x = a.x + (b.x - a.x) * k; y = a.y + (b.y - a.y) * k; p = a.p + (b.p - a.p) * k; elev = a.elev + (b.elev - a.elev) * k; tdir = if (abs(a.tdir - b.tdir) > 3.1f) b.tdir else a.tdir + (b.tdir - a.tdir) * k; speed = a.speed + (b.speed - a.speed) * k; t = a.t + (b.t - a.t) * k; tp = a.tp + (b.tp - a.tp) * k; return this }
}

/** Uma opção do Krita: força × sensores com curva. */
class KOpt(s: String) {
    private class Sen(val id: String, val c: KCurve?, val len: Float, val per: Boolean, val off: Float)
    @JvmField val v: Float; private val mode: Int; private val sens: List<Sen>
    init { val i = s.indexOf(':'); val h = s.substring(0, i).split(','); v = h[0].toFloat(); mode = h[1].toInt()
        sens = s.substring(i + 1).split('+').filter { it.isNotEmpty() }.map { q -> val a = q.substringBefore('@'); val r = q.substringAfter('@').split('~'); Sen(a, if (r[0].isEmpty()) null else KCurve(r[0]), r[1].toFloat(), r[2] == "1" || r[2] == "true", r[3].toFloat()) } }
    private var add = 0f; private var sc = 1f; private var hasSc = false; private var abs = 0f; private var hasAbs = false
    val needsTilt get() = sens.any { it.id == "ascension" || it.id == "declination" }
    private fun wrap(x: Float, a: Float, b: Float): Float { val w = b - a; var q = (x - a) % w; if (q < 0) q += w; return q + a }
    private fun calc(f: KInfo, r: java.util.Random, stroke: Float) { add = 0f; hasSc = false; hasAbs = false; sc = 1f; var mx = -1f; var mn = 2f; var sum = 0f; var mul = 1f; var n = 0
        for (s in sens) { var add1 = false; var rot = false
            var x = when (s.id) { "pressure", "pressurein" -> f.p; "fuzzy" -> { add1 = true; r.nextFloat() * 2 - 1 }; "fuzzystroke" -> { add1 = true; stroke * 2 - 1 }; "drawingangle" -> { rot = true; val q = .5f + f.ang / 6.2831855f + s.off / 360f; if (q > 1) q - 1 else q }
                "ascension" -> { add1 = true; (f.tdir / 6.2831855f + .5f) * 2 - 1 }; "declination" -> f.elev; "rand" -> r.nextFloat(); "speed" -> f.speed; "fade" -> (if (s.per) f.seq % s.len.toInt() else minOf(f.seq, s.len.toInt())) / s.len; "distance" -> (if (s.per) f.dist % s.len else minOf(f.dist, s.len)) / s.len; "time" -> (if (s.per) f.t % s.len else minOf(f.t, s.len)) / s.len; else -> 1f }
            if (s.c != null) x = if (add1) s.c.at((x + 1) / 2) * 2 - 1 else if (rot) wrap(s.c.at(wrap(x + .5f, 0f, 1f)) + .5f, 0f, 1f) else s.c.at(x)
            if (add1) add += x else if (rot) { abs = x; hasAbs = true } else { hasSc = true; n++; sum += x; mul *= x; mx = maxOf(mx, x); mn = minOf(mn, x) } }
        if (hasSc) sc = if (n == 1) sum else when (mode) { 1 -> sum; 2 -> mx; 3 -> mn; 4 -> mx - mn; else -> mul }
        hasAdd = sens.any { it.id == "fuzzy" || it.id == "fuzzystroke" || it.id == "ascension" } }
    private var hasAdd = false
    fun size(f: KInfo, r: java.util.Random, stroke: Float, max: Float = 1f, k: Boolean = true): Float { calc(f, r, stroke); return ((if (k) v else 1f) * (if (hasAbs) abs else 1f) * sc * (if (hasAdd) (add + 1) / 2 else 1f)).coerceIn(0f, max) }
    fun turn(f: KInfo, r: java.util.Random, stroke: Float, coef: Float): Float { calc(f, r, stroke); return wrap(2 * (if (hasAbs) abs else 0f) + v * (coef * (if (hasSc) sc * 2 - 1 else 0f) + (if (hasAdd) add else 0f)), -1f, 1f) }
    /** Rotação do carimbo em radianos. */
    fun rot(f: KInfo, r: java.util.Random, stroke: Float) = (1 - turn(f, r, stroke, -1f)) * PI.toFloat()
}

/** Ponta em imagem, com versões reduzidas para diminuir sem serrilhar. */
class KTip(d: DataInputStream) {
    class Lv(@JvmField val w: Int, @JvmField val h: Int, @JvmField val a: ByteArray)
    @JvmField val frames: List<List<Lv>>; private val dims: List<IntArray>
    init { d.readByte(); val n = d.readUnsignedByte(); val k = d.readUnsignedByte(); dims = List(k) { intArrayOf(d.readUnsignedByte(), d.readUnsignedByte()) }
        frames = List(n) { val w = d.readUnsignedShort(); val h = d.readUnsignedShort(); val a = ByteArray(w * h); d.readFully(a); mips(Lv(w, h, a)) } }
    private fun mips(l: Lv): List<Lv> { val o = arrayListOf(l); var c = l; while (minOf(c.w, c.h) > 3) { val w = (c.w + 1) / 2; val h = (c.h + 1) / 2; val a = ByteArray(w * h); for (y in 0 until h) for (x in 0 until w) { val x1 = minOf(c.w - 1, 2 * x + 1); val y1 = minOf(c.h - 1, 2 * y + 1); a[y * w + x] = (((c.a[2 * y * c.w + 2 * x].toInt() and 255) + (c.a[2 * y * c.w + x1].toInt() and 255) + (c.a[y1 * c.w + 2 * x].toInt() and 255) + (c.a[y1 * c.w + x1].toInt() and 255) + 2) / 4).toByte() }; c = Lv(w, h, a); o.add(c) }; return o }
    val w get() = frames[0][0].w; val h get() = frames[0][0].h
    /** Escolhe o quadro como o cano de imagens do GIMP/Krita. */
    fun pick(st: IntArray, f: KInfo, r: java.util.Random): Int { if (frames.size == 1) return 0; var i = 0; var per = frames.size
        for ((k, d) in dims.withIndex()) { val n = maxOf(1, d[0]); per = maxOf(1, per / n)
            val q = when (d[1]) { 1 -> { val z = st[k]; st[k] = (z + 1) % n; z }; 2 -> { var a = f.ang + 2.3561945f; a %= 6.2831855f; if (a < 0) a += 6.2831855f; (a / 6.2831855f * n).toInt() }; 3 -> r.nextInt(n); 4 -> (f.p * (n - 1) + .5f).toInt(); else -> 0 }
            i += per * q }
        return i % frames.size }
}

/** Metade de um preset: a ponta principal ou a máscara (pincel duplo). */
class KBrush(val m: Map<String, String>, pre: String) {
    private fun g(k: String) = m[k]
    private val q = m.filterKeys { it.startsWith(pre) && (pre.isNotEmpty() || !it.startsWith("M.")) }.mapKeys { it.key.removePrefix(pre) }
    private fun o(n: String) = q["O.$n"]?.let { KOpt(it) }
    @JvmField val size = o("Size"); @JvmField val opac = o("Opacity"); @JvmField val flow = o("Flow"); @JvmField val rot = o("Rotation"); @JvmField val ratio = o("Ratio"); @JvmField val scatter = o("Scatter"); @JvmField val space = o("Spacing"); @JvmField val sharp = o("Sharpness"); @JvmField val mir = o("Mirror")
    @JvmField val hue = o("h"); @JvmField val sat = o("s"); @JvmField val value = o("v"); @JvmField val rate = o("Rate")
    @JvmField val mh = q["mh"] == "1"; @JvmField val mv = q["mv"] == "1"; @JvmField val sax = q["sax"] ?: ""; @JvmField val iso = q["iso"] == "1"
    @JvmField val sp = q["sp"]?.toFloat() ?: .1f; @JvmField val asp = q["asp"]?.toFloat() ?: 0f; @JvmField val ang = q["ang"]?.toFloat() ?: 0f
    @JvmField val density = q["den"]?.toFloat() ?: 1f; @JvmField val scale = q["scale"]?.toFloat() ?: 1f
    // só nos pincéis do Clip Studio: partículas, espelho, serrilhado, variação de cor
    @JvmField val smax = q["smax"]?.toFloat() ?: 1f; @JvmField val cnt = q["cnt"]?.toFloat() ?: 0f; @JvmField val count = o("Count"); @JvmField val part = o("Part"); @JvmField val psync = q["psync"] == "1"; @JvmField val bias = .5f * 4f.pow(q["bias"]?.toFloat() ?: 0f)
    @JvmField val adj = q["adj"] == "1"; @JvmField val mx = q["mx"] == "1"; @JvmField val area = q["dia"]?.toFloat() ?: 0f
    @JvmField val jc = q["jc"]?.split(',')?.map { it.toFloat() }?.toFloatArray(); @JvmField val jo = List(4) { o("J$it") }
    @JvmField val tip: KTip? = q["file"]?.let { Kr.tip(it) }
    private val au = q["auto"]?.split(',')
    @JvmField val rect = au?.get(0) == "rect"; @JvmField val kind = au?.get(1) ?: "default"
    private val ad = au?.get(2)?.toFloat() ?: (tip?.let { maxOf(it.w, it.h) * scale } ?: 40f); @JvmField val dia = if (area > 0) area else ad; @JvmField val asra = au?.get(3)?.toFloat() ?: 1f
    @JvmField val hf = au?.get(4)?.toFloat() ?: 1f; @JvmField val vf = au?.get(5)?.toFloat() ?: 1f; @JvmField val aa = q["aa"] == "1"
    /** Largura e altura sem girar, na escala 1. */
    @JvmField val bw = tip?.let { it.w * scale } ?: ad; @JvmField val bh = tip?.let { it.h * scale } ?: (ad * asra)
    /** Perfil radial pronto para "gauss" (índice = distância) e "soft" (índice = distância²). */
    @JvmField val lut: FloatArray? = when (kind) {
        "gauss" -> { var fade = 1.0 - (hf + vf) / 2; if (fade == 0.0) fade = 1e-6 else if (fade == 1.0) fade = 1 - 1e-6; val c = 2.5 * (6761 * fade - 10000) / (sqrt(2.0) * 6761 * fade); val al = 1 / (2 * erf(c)); val df = sqrt(2.0) * 12500 / (6761 * fade); FloatArray(1026) { val d = minOf(it, 1024) / 1024.0 * df; (al * (erf(d + c) - erf(d - c))).coerceIn(0.0, 1.0).toFloat() } }
        "soft" -> { val c = KCurve(q["soft"] ?: "0,1 1,0"); FloatArray(1026) { c.at(minOf(it, 1024) / 1024f) } }
        else -> null }
    private fun erf(x: Double): Double { val t = 1 / (1 + .3275911 * abs(x)); val y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - .284496736) * t + .254829592) * t * exp(-x * x); return if (x < 0) -y else y }
}

class KPreset(val name: String, val m: Map<String, String>) {
    val op = m["op"] ?: "paintbrush"; val comp = m["comp"] ?: "normal"; val wash = m["wash"] != "0"; val air = m["air"]?.toFloat() ?: 0f
    val main = KBrush(m, ""); val mask = m["mk"]?.let { KBrush(m, "M.") }; val maskOp = m["mk"]?.substringBefore(',') ?: ""; val maskK = m["mk"]?.substringAfter(',')?.toFloat() ?: 1f
    fun x(k: String, d: Float = 0f) = m["x.$k"]?.toFloatOrNull() ?: d
    fun on(k: String) = m["x.$k"] == "true"
    val dia = when (op) { "roundmarker" -> x("diameter", 40f); "deformbrush" -> x("Brush/diameter", 80f); "spraybrush" -> x("Spray/diameter", 100f); "gridbrush" -> x("Grid/gridWidth", 20f); "curvebrush" -> x("Curve/lineWidth", 1f); "particlebrush" -> 30f; "experimentbrush" -> 5f; else -> main.dia }
    val direct = op == "colorsmudge" || op == "deformbrush"; val reads = direct || op == "filter" || op == "gridbrush" || op == "duplicate"
    val tex: KTex? = m["tex"]?.let { Kr.tex(it, m["tx"]!!) }; val texStr = m["O.TS"]?.let { KOpt(it) }
    val sut = m["sut"] == "1"; val thr = m["thr"] == "1"; val texStroke = m["txs"] == "1" && tex != null; private val ta = (m["txr"]?.toFloat() ?: 0f) * PI.toFloat() / 180; private val tc = cos(ta); private val ts = sin(ta)
    /** Mistura de tinta: quantidade, densidade e arraste. */
    val mix = m["mix"]?.split(',')?.map { it.toFloat() }; val ma = m["O.MA"]?.let { KOpt(it) }; val md = m["O.MD"]?.let { KOpt(it) }; val js = m["js"]?.split(',')?.map { it.toFloat() }
    /** Papel do Clip Studio, que pode girar: quanto da tinta passa no ponto. */
    fun paper(x: Int, y: Int, a: Float, st: Float, k: Float = 1f): Float { val t = tex!!; if (k > 1f) { val e = (x + .5f) / k; val f = (y + .5f) / k; val g = if (ta == 0f) t.at(e, f) else t.at(e * tc - f * ts, e * ts + f * tc); return if (t.mode == 1) maxOf(0f, a - g * st) else a * (1 - st * (1 - g)) }
         val u: Int; val v: Int; if (ta == 0f) { u = x; v = y } else { u = floor(x * tc - y * ts).toInt(); v = floor(x * ts + y * tc).toInt() }
        val g = t.a[Math.floorMod(v, t.h) * t.w + Math.floorMod(u, t.w)]; return if (t.mode == 1) maxOf(0f, a - g * st) else a * (1 - st * (1 - g)) }
}

/** Textura já escalada e com brilho, contraste e corte aplicados. */
class KTex(val w: Int, val h: Int, val a: FloatArray, val mode: Int, val ox: Int, val oy: Int, val rx: Int, val ry: Int) {
    /** Valor entre pontos da textura, para o grão não virar quadradinhos nos desenhos de qualidade alta. */
    fun at(x: Float, y: Float): Float { val u = x - .5f; val v = y - .5f; val ui = floor(u).toInt(); val vi = floor(v).toInt(); val fu = u - ui; val fv = v - vi; val i = Math.floorMod(ui, w); val j = if (i + 1 < w) i + 1 else 0; val r = Math.floorMod(vi, h); val p = r * w; val q = (if (r + 1 < h) r + 1 else 0) * w; return (a[p + i] * (1 - fu) + a[p + j] * fu) * (1 - fv) + (a[q + i] * (1 - fu) + a[q + j] * fu) * fv }
}

object Kr {
    /** Pasta dos pincéis importados pelo usuário. */
    @Volatile var dir: java.io.File? = null
    private fun res(n: String): java.io.InputStream = (if (n.startsWith("sut-")) dir?.let { java.io.File(it, n) }?.takeIf { it.exists() }?.inputStream() else null) ?: Kr::class.java.getResourceAsStream("/krita/$n") ?: throw IllegalStateException("faltou $n")
    val lines: Map<String, Map<String, String>> by lazy { res("presets.txt").bufferedReader().readLines().filter { it.isNotBlank() }.associate { l -> val p = l.split('\t'); p[0] to p.drop(1).associate { it.substringBefore('=') to it.substringAfter('=') } } }
    val names get() = lines.keys.toList()
    private val cache = HashMap<String, KPreset>(); private val tips = HashMap<String, KTip>(); private val texs = HashMap<String, KTex>()
    @Synchronized fun get(n: String): KPreset? = cache[n] ?: (if (n.startsWith("sut-")) user(n) else null) ?: lines[n]?.let { KPreset(n, it).also { p -> cache[n] = p } }
    /** Lê do disco um pincel importado. */
    @Synchronized fun user(n: String): KPreset? = try { tips.keys.removeAll { it.startsWith(n) }; texs.keys.removeAll { it.startsWith(n) }; KPreset(n, res("$n.txt").bufferedReader().use { it.readText() }.split('\t').associate { it.substringBefore('=') to it.substringAfter('=') }).also { cache[n] = it } } catch (e: Exception) { null }
    @Synchronized fun tip(f: String) = tips.getOrPut(f) { DataInputStream(InflaterInputStream(res("$f.tip")).buffered(65536)).use { KTip(it) } }
    @Synchronized fun tex(f: String, s: String) = texs.getOrPut("$f|$s") { val v = s.split(',').map { it.toFloat() }
        DataInputStream(InflaterInputStream(res("$f.pat")).buffered(65536)).use { d -> val w = d.readUnsignedShort(); val h = d.readUnsignedShort(); val b = ByteArray(w * h); d.readFully(b)
            val W = maxOf(2, (w * v[0]).roundToInt()); val H = maxOf(2, (h * v[0]).roundToInt()); val o = FloatArray(W * H)
            for (y in 0 until H) for (x in 0 until W) { // média da área ao reduzir, bilinear ao ampliar
                var q = 0f
                if (v[0] < 1) { val x0 = x * w / W; val x1 = maxOf(x0 + 1, (x + 1) * w / W); val y0 = y * h / H; val y1 = maxOf(y0 + 1, (y + 1) * h / H); var n = 0; for (yy in y0 until minOf(h, y1)) for (xx in x0 until minOf(w, x1)) { q += b[yy * w + xx].toInt() and 255; n++ }; q /= n }
                else if (v[0] == 1f) q = (b[y * w + x].toInt() and 255).toFloat()
                else { val fx = (x + .5f) / v[0] - .5f; val fy = (y + .5f) / v[0] - .5f; val ix = floor(fx).toInt(); val iy = floor(fy).toInt(); val a = fx - ix; val c = fy - iy; fun p(i: Int, j: Int) = (b[(j + h) % h * w + (i + w) % w].toInt() and 255).toFloat()
 q = (p(ix, iy) * (1 - a) + p(ix + 1, iy) * a) * (1 - c) + (p(ix, iy + 1) * (1 - a) + p(ix + 1, iy + 1) * a) * c }
                q = ((q / 255 - v[1] - .5f) * v[2] + .5f).coerceIn(0f, 1f); if (v[3] == 1f) q = 1 - q
                if (v[4] == 1f && (q < v[5] / 255 || q > v[6] / 255)) q = 0f else if (v[4] == 2f && (q < v[5] / 255 || q > v[6] / 255)) q = 1f
                o[y * W + x] = q }
            KTex(W, H, o, v[7].toInt(), v[8].toInt(), v[9].toInt(), v[10].toInt(), v[11].toInt()) } }
    val cats = listOf("a" to "Borrachas", "b" to "Básicos e aerógrafos", "c" to "Lápis", "d" to "Tinta e arte-final", "e" to "Marcadores", "f" to "Pintura a seco", "g" to "Pintura a seco texturizada", "h" to "Giz, pastel e carvão", "i" to "Pintura molhada", "j" to "Aquarelas", "k" to "Misturadores", "l" to "Ajustes e mesclagem", "t" to "Formas", "u" to "Pixel art", "v" to "Experimentais e distorção", "w" to "Mapa normal (3D)", "x" to "Filtros", "y" to "Texturas", "z" to "Carimbos")
    /** Combina o traço principal com o pincel de máscara (alfa 0..255). */
    fun maskOp(op: String, s: Int, d: Int): Int = if (d == 0) 0 else when (op) { "multiply" -> s * d / 255; "darken" -> minOf(s, d); "subtract" -> maxOf(0, d - s); "linear_dodge" -> minOf(255, s + d); "burn" -> if (d == 255) 255 else if (s == 0) 0 else 255 - minOf(255, (255 - d) * 255 / s)
        "overlay" -> if (d < 128) 2 * s * d / 255 else 255 - 2 * (255 - s) * (255 - d) / 255; "dodge" -> if (s == 255) 255 else minOf(255, d * 255 / (255 - s)); "linear_burn" -> maxOf(0, s + d - 255); else -> s * d / 255 }
}

/** Distância e tempo até o próximo carimbo (KisDistanceInformation). */
private class KStep { var sx = .5f; var sy = .5f; var rot = 0f; var iso = true; var every = 0f; var ax = 0f; var ay = 0f; var at = 0f; var lx = 0f; var ly = 0f; var la = 0f; var seq = 0; var dist = 0f; var first = true; var avg = 0f; val idx = IntArray(4)
    fun next(a: KInfo, b: KInfo): Float { val dx = b.x - a.x; val dy = b.y - a.y; val L = hypot(dx, dy); var t = -1f
        if (L > 0) { if (iso || sx == sy) { val need = maxOf(.5f, sx) - ax; t = if (need <= 0) 0f else if (need <= L) need / L else { ax += L; -1f } }
            else { val ra = 1 / maxOf(.5f, sx); val rb = 1 / maxOf(.5f, sy); val g = (ax * ra).pow(2) + (ay * rb).pow(2) - 1
                if (g >= 0) t = 0f else { val c = cos(rot); val s = sin(rot); val ux = abs(c * dx - s * dy); val uy = abs(s * dx + c * dy); val al = (ux * ra).pow(2) + (uy * rb).pow(2); val be = ax * ux * ra * ra + ay * uy * rb * rb; val k = (-be + sqrt(maxOf(0f, be * be - al * g))) / al; if (k in 0f..1f) t = k else { ax += ux; ay += uy } } } }
        if (every > 0 && b.t > a.t) { val n = every - at; val L2 = b.t - a.t; val k = if (n <= 0) 0f else if (n <= L2) n / L2 else { at += L2; -1f }; if (k >= 0 && (t < 0 || k < t)) t = k }
        if (t >= 0) { ax = 0f; ay = 0f; at = 0f }; return t }
}

/** Um traço com um preset do Krita. Desenha em buf (depois mesclado pelo Stroker) ou direto na camada. */
class KStroke(private val wr: Writer, private val b: Brush, val p: KPreset, color0: Int, seed: Long, private val o: StrokeOpts, private val trs: List<Tr>, private val buf: Array<IntArray?>, private val pend: IRect) {
    private val T = wr.tiles; private val W = T.w; private val H = T.h; private val rnd = java.util.Random(seed); private val sr = FloatArray(12) { rnd.nextFloat() }
    private val color = p.js?.let { j -> fun q() = rnd.nextFloat() * 2 - 1
shift(color0, j[0] * q(), j[1] * q(), j[2] * q(), j[3] * rnd.nextFloat()) } ?: color0
    private fun shift(c: Int, h: Float, s: Float, v: Float, sub: Float): Int { val k = if (sub > 0) lerpC(c or -0x1000000, o.sub or -0x1000000, (sub.coerceAtMost(1f) * 255).toInt()) else c; val a = rgb2hsv(k); return hsv2rgb(((a[0] + h * 180) % 360 + 360) % 360, (a[1] + s).coerceIn(0f, 1f), (a[2] + v).coerceIn(0f, 1f)) }
    @JvmField val mbuf: Array<IntArray?>? = if (p.mask != null) arrayOfNulls(T.t.size) else null
    private val us = b[P.SIZE] / p.dia; private val spk = b[P.SPACING] / (Presets.krSpacing(p)).coerceAtLeast(.01f); private val flow = b[P.FLOW] / 100f; private val opM = if (p.wash) 1f else b[P.OPACITY] / 100f; private val extra = b[P.ANGLE] * PI.toFloat() / 180
    private var mask = FloatArray(0); private var X0 = 0; private var Y0 = 0; private var w = 0; private var h = 0
    private val A = KStep(); private val B = KStep(); private val q = KInfo(); private val last = KInfo(); private var has = false; private var t0 = 0f
    private val tox = p.tex?.let { if (it.rx > 0) rnd.nextInt(it.rx) else it.ox } ?: 0; private val toy = p.tex?.let { if (it.ry > 0) rnd.nextInt(it.ry) else it.oy } ?: 0
    private val rate = if (p.air > 0) 1000f / p.air else 0f
    val timed get() = rate > 0
    /** Motores que desenham uma vez por movimento da caneta, não por distância. */
    val whole = p.op == "particlebrush" || p.op == "curvebrush" || p.op == "sketchbrush"
    private val pts = ArrayList<Float>(); private var seen = false

    fun line(a: KInfo, c: KInfo) {
        if (!seen) { seen = true; t0 = a.t }; last.set(c)
        when (p.op) {
            "paintbrush", "duplicate", "filter", "tangentnormal", "roundmarker", "colorsmudge", "deformbrush", "gridbrush", "spraybrush" -> { walk(A, a, c) { f -> dab(p.main, A, f, false) }; if (p.mask != null) walk(B, a, c) { f -> dab(p.mask, B, f, true) } }
            else -> { if (!has) { q.set(a); has = true; A.lx = a.x; A.ly = a.y }; lines(a, c) }
        }
    }
    /** Caneta parada: aerógrafos continuam soltando tinta. */
    fun hold(t: Float) { if (!timed || !seen || t <= last.t) return; val e = KInfo().set(last); e.t = t; walk(A, last, e) { f -> dab(p.main, A, f, false) }; last.t = t }
    /** Toque sem movimento. */
    fun dot(a: KInfo) { if (A.first) { val e = KInfo().set(a); e.x += .01f; line(a, e) } }

    private inline fun walk(s: KStep, a0: KInfo, c: KInfo, f: (KInfo) -> Unit) {
        val a = KInfo().set(a0); val n = KInfo(); var guard = 0
        if (s.first) { s.first = false; s.lx = a.x; s.ly = a.y; s.la = atan2(c.y - a.y, c.x - a.x); q.set(a); q.ang = s.la; f(q); s.seq = 1 }
        while (guard++ < 20000) { val t = s.next(a, c); if (t < 0) break
            n.mix(a, c, t); q.set(n); val dx = n.x - s.lx; val dy = n.y - s.ly; val d = hypot(dx, dy); q.ang = if (d > 1e-4f) atan2(dy, dx) else s.la; s.dist += d; q.dist = s.dist; q.seq = s.seq
            f(q); s.lx = n.x; s.ly = n.y; s.la = q.ang; s.seq++; a.set(n) }
    }

    private val fn = b.fine
    private fun autoSp(v0: Float, k: Float): Float { val v = v0 / fn; return k * fn * (if (v < 1) v else sqrt(v)) }
    private fun spacing(s: KStep, k: KBrush, sc: Float, rot: Float, f: KInfo) { val e = (k.space?.size(f, rnd, sr[6]) ?: 1f) * (if (k === p.main) spk else 1f); val dw = k.bw * sc; val dh = k.bh * sc
        fun g(v: Float) = e * (if (k.asp > 0) autoSp(v, k.asp) else v * k.sp)
        if (k.area > 0) { s.iso = true; s.sx = e * k.sp * k.area * sc; s.sy = s.sx } else if (k.iso) { s.iso = true; s.sx = g(maxOf(dw, dh)); s.sy = s.sx } else { s.iso = false; s.sx = g(dw); s.sy = g(dh); s.rot = rot }
        s.every = if (rate > 0 && k === p.main) { val r = k.rate?.size(f, rnd, sr[7]) ?: 1f; if (r < 1e-3f) 1e9f else rate / r } else 0f }

    private fun dab(k: KBrush, s: KStep, f: KInfo, msk: Boolean) {
        when (p.op) { "roundmarker" -> { marker(s, f); return }; "deformbrush" -> { deform(s, f); return }; "gridbrush" -> { grid(s, f); return }; "spraybrush" -> { spray(s, f); return } }
        val mul = if (msk) b[P.SIZE] * p.maskK / k.dia else us
        val so = (k.size?.size(f, rnd, sr[0], k.smax) ?: 1f) * f.tp; if (k.area > 0) { csp(k, s, f, msk, mul, so); return }
        val sc = so * mul
        if (sc * maxOf(k.bw, k.bh) <= .02f) { s.iso = true; s.sx = .5f; s.sy = .5f; return }
        val rot = k.rot?.rot(f, rnd, sr[1]) ?: 0f; val ra = k.ratio?.size(f, rnd, sr[2]) ?: 1f
        var x = f.x; var y = f.y
        if (k.scatter != null && k.sax.isNotEmpty()) { val a = rot + k.ang; val c = abs(cos(a)); val z = abs(sin(a)); val hh = k.bh * sc * ra; val ww = k.bw * sc; val d = maxOf(ww * c + hh * z, ww * z + hh * c); val v = k.scatter.size(f, rnd, sr[3], 5f); val j = (2 * rnd.nextFloat() - 1) * d * v
            if (k.sax == "xy") { x += j; y += (2 * rnd.nextFloat() - 1) * d * v } else if (k.sax == "x") { x += cos(f.ang) * j; y += sin(f.ang) * j } else { x -= sin(f.ang) * j; y += cos(f.ang) * j } }
        val op = if (msk) k.opac?.size(f, rnd, sr[4]) ?: 1f else (k.opac?.size(f, rnd, sr[4], 1f, false) ?: 1f) * opM; val fl = (k.flow?.size(f, rnd, sr[5], 1f, msk) ?: 1f) * (if (msk) 1f else flow)
        val mr = k.mir != null && k.mir.size(f, rnd, sr[8]) >= .5f; val mh = k.mh && mr; val mv = k.mv && mr
        val fr = k.tip?.pick(s.idx, f, rnd) ?: 0
        var col = color
        if (!msk) { if (p.op == "tangentnormal") col = normal(f); if (k.hue != null || k.sat != null || k.value != null) col = hsvShift(col, k.hue?.turn(f, rnd, sr[9], 1f) ?: 0f, k.sat?.let { sv(it, f) } ?: 0f, k.value?.let { sv(it, f) } ?: 0f) }
        val tx = if (!msk && p.tex != null) p.texStr?.size(f, rnd, sr[10]) ?: 1f else -1f
        val rx = f.x; val ry = f.y; val sh = if (k.sharp != null) k.sharp.size(f, rnd, sr[11]) else -1f
        s.avg = if (op > s.avg) op else .1f * op + .9f * s.avg
        for (i in trs.indices) { val t = trs[i]; wrap(t.x(x, y), t.y(x, y), hypot(k.bw, k.bh) * sc / 2 + 2) { px, py ->
            if (p.op == "colorsmudge") { smudge(i, k, sc, ra, rot + extra, mh, mv, t, px, py, fr, tx, f, col); return@wrap }
            if (shape(k, sc, ra, rot + extra, mh, mv, t, px, py, fr, sh)) { if (tx >= 0) texture(tx); if (msk) put(mbuf!!, op, s.avg, fl, 0xffffff, true) else put(buf, op, s.avg, fl, col, p.wash) } } }
        spacing(s, k, sc, rot + extra + k.ang, f)
    }
    /** Carimbo do Clip Studio: uma ponta, ou várias partículas espalhadas dentro do tamanho do pincel. */
    private fun csp(k: KBrush, s: KStep, f: KInfo, msk: Boolean, mul: Float, so: Float) {
        val spray = k.cnt > 0; val n = if (spray) (k.cnt * (k.count?.size(f, rnd, sr[8]) ?: 1f)).roundToInt().coerceIn(1, 200) else 1; val R = k.area * mul * so / 2; val x0 = f.x; val y0 = f.y
        val op = if (msk) 1f else k.opac?.size(f, rnd, sr[4], 1f, false) ?: 1f; var fl = (k.flow?.size(f, rnd, sr[5], 1f, msk) ?: 1f) * (if (msk) 1f else flow); if (k.adj && !spray && fl < 1) fl = 1 - (1 - fl).pow((k.sp * (if (msk) 1f else spk)).coerceIn(.01f, 1f)); s.avg = if (op > s.avg) op else .1f * op + .9f * s.avg
        if (R * 2 > .1f) for (j in 0 until n) { var x = x0; var y = y0; var sc = mul * so
            if (spray) { val a = rnd.nextFloat() * 6.2831855f; val d = R * rnd.nextFloat().pow(k.bias); x += cos(a) * d; y += sin(a) * d; sc = mul * (k.part?.size(f, rnd, sr[3], 10f) ?: 1f) * (if (k.psync) so else f.tp) }
            if (p.thr) sc = maxOf(sc, 1 / maxOf(k.bw, k.bh)); if (sc * maxOf(k.bw, k.bh) < .1f) continue
            val rot = (k.rot?.rot(f, rnd, sr[1]) ?: 0f) + extra; val ra = k.ratio?.size(f, rnd, sr[2]) ?: 1f; val mr = k.mir != null && k.mir.size(f, rnd, sr[8]) >= .5f; val fr = k.tip?.pick(s.idx, f, rnd) ?: 0
            var col = color; if (!msk && k.jc != null) { val J = k.jc; fun q(i: Int): Float { val lo = J[4 + i]; return J[i] * (k.jo[i]?.size(f, rnd, 0f) ?: 1f) * (if (lo > 1) 1f else lo + (1 - lo) * rnd.nextFloat()) }; col = shift(color, q(0), q(1), q(2), q(3)) }
            val st = if (!msk && p.tex != null && !p.texStroke) p.texStr?.size(f, rnd, sr[10]) ?: 1f else -1f
            for (i in trs.indices) { val t = trs[i]; wrap(t.x(x, y), t.y(x, y), hypot(k.bw, k.bh) * sc / 2 + 2) { px, py ->
                if (shape(k, sc, ra, rot, k.mh && mr, k.mv && mr, t, px, py, fr, if (p.thr) 2f else -1f)) { if (st >= 0) for (yy in 0 until h) for (xx in 0 until w) { val m = yy * w + xx; if (mask[m] > 0) mask[m] = p.paper(xx + X0, yy + Y0, mask[m], st, fn) }
                    if (p.mix != null) blend(i, op * b[P.OPACITY] / 100f * fl, f, col) else put(if (msk) mbuf!! else buf, op, s.avg, fl, if (msk) 0xffffff else col, true, k.mx) } } } }
        spacing(s, k, mul * so, 0f, f)
    }
    private val run = FloatArray(trs.size * 4); private val ron = BooleanArray(trs.size)
    /** Mistura de tinta: pega a cor de baixo, junta com a do pincel e deposita. Trabalha em 16 bits. */
    private fun blend(bi: Int, k: Float, f: KInfo, col: Int) {
        if (k <= .001f) return; val A = p.ma?.size(f, rnd, 0f) ?: p.mix!![0]; val D = p.md?.size(f, rnd, 0f) ?: p.mix!![1]; val S = p.mix!![2]; val c = FloatArray(4); val s = FloatArray(4); var tw = 0f; val q = maxOf(1, minOf(w, h) / 9)
        var yy = q / 2; while (yy < h) { var xx = q / 2; while (xx < w) { val m = mask[yy * w + xx]; if (m > .02f) { rd(X0 + xx, Y0 + yy, c, 0); for (i in 0..3) s[i] += c[i] * m; tw += m }; xx += q }; yy += q }
        if (tw <= 0) { rd((X0 + w / 2).coerceIn(0, W - 1), (Y0 + h / 2).coerceIn(0, H - 1), s, 0); tw = 1f }; val z = bi * 4
        for (i in 0..3) { val v = s[i] / tw; run[z + i] = if (ron[bi]) run[z + i] * S + v * (1 - S) else v }; ron[bi] = true
        val ra = run[z] / 65535; val wt = A + (1 - A) * ra; if (wt <= .001f) return; val bA = 65535 * (ra + (1 - ra) * D); fun mixed(i: Int, v: Int) = (A * v * 257f + (1 - A) * run[z + i]) / wt / 65535 * bA
        val bR = mixed(1, col shr 16 and 255); val bG = mixed(2, col shr 8 and 255); val bB = mixed(3, col and 255)
        tiles { ti, x0t, y0t, x1, y1, ox, oy -> val d = wr.tile(ti); val a = hi(ti)
            for (yq in y0t until y1) for (xq in x0t until x1) { var m = mask[(yq - Y0) * w + xq - X0] * k; if (m <= 1e-4f) continue; if (p.texStroke) m = p.paper(xq, yq, m, p.texStr?.v ?: 1f, fn); if (o.sel != null) m *= (o.sel[yq * W + xq].toInt() and 255) / 255f; if (m <= 0) continue
                val i = (yq - oy) * TS + xq - ox; val j = i * 4; fun g(n: Int) = (a[j + n].toInt() and 65535).toFloat()
 val a0 = g(0); var nA = a0 + (bA - a0) * m; var nR = g(1); nR += (bR - nR) * m; var nG = g(2); nG += (bG - nG) * m; var nB = g(3); nB += (bB - nB) * m
                if (o.lockAlpha) { if (a0 < 1 || nA < 1) continue; val e = a0 / nA; nA = a0; nR = minOf(a0, nR * e); nG = minOf(a0, nG * e); nB = minOf(a0, nB * e) }
                a[j] = (nA + .5f).toInt().toShort(); a[j + 1] = (nR + .5f).toInt().toShort(); a[j + 2] = (nG + .5f).toInt().toShort(); a[j + 3] = (nB + .5f).toInt().toShort(); val A8 = (nA / 257 + .5f).toInt(); d[i] = argb(A8, minOf(A8, (nR / 257 + .5f).toInt()), minOf(A8, (nG / 257 + .5f).toInt()), minOf(A8, (nB / 257 + .5f).toInt())) } }
        pend.add(X0, Y0, X0 + w, Y0 + h)
    }
    private inline fun wrap(x: Float, y: Float, e: Float, f: (Float, Float) -> Unit) { f(x, y); if (o.wrap && !p.direct) for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) { val nx = x + dx * W; val ny = y + dy * H; if (nx + e > 0 && nx - e < W && ny + e > 0 && ny - e < H) f(nx, ny) } }
    private fun sv(k: KOpt, f: KInfo): Float { val st = k.v; return (k.size(f, rnd, .5f) * st + .5f - st / 2) * 2 - 1 }
    private fun hsvShift(c: Int, h: Float, s: Float, v: Float): Int { val a = rgb2hsv(c); var H = a[0] + h * 180; if (H < 0) H += 360; if (H >= 360) H -= 360; val S = if (s < 0) a[1] * (1 + s) else a[1] + (1 - a[1]) * s * a[1]; val V = if (v < 0) a[2] * (1 + v) else a[2] + (1 - a[2]) * v; return hsv2rgb(H, S.coerceIn(0f, 1f), V.coerceIn(0f, 1f)) }
    private fun normal(f: KInfo): Int { val d = (f.tdir / 6.2831855f + .5f) * 6.2831855f; val e = f.elev * PI.toFloat() / 2; val r = .5f + cos(e) * sin(d) * .5f; val g = .5f + cos(e) * cos(d) * .5f; val z = sin(e); return -0x1000000 or ((r * 255).roundToInt() shl 16) or ((g * 255).roundToInt() shl 8) or (z * 255).roundToInt() }

    private fun box(x: Float, y: Float, ex: Float, ey: Float): Boolean { X0 = maxOf(0, floor(x - ex).toInt()); Y0 = maxOf(0, floor(y - ey).toInt()); val x1 = minOf(W, ceil(x + ex).toInt() + 1); val y1 = minOf(H, ceil(y + ey).toInt() + 1); w = x1 - X0; h = y1 - Y0; if (w <= 0 || h <= 0) return false; if (mask.size < w * h) mask = FloatArray(w * h); return true }

    /** Calcula a máscara do carimbo no retângulo X0,Y0,w,h. */
    private fun shape(k: KBrush, sc: Float, ra: Float, rot: Float, mh: Boolean, mv: Boolean, t: Tr, x0: Float, y0: Float, fr: Int, sh: Float): Boolean {
        var x = x0; var y = y0
        if (sh >= 0 && (sh <= 1 || k.bw * sc < 3)) { val sh = minOf(1f, sh); val xi = floor(x - k.bw * sc / 2 + .5f) + k.bw * sc / 2; val yi = floor(y - k.bh * sc / 2 + .5f) + k.bh * sc / 2; x += (xi - x) * sh; y += (yi - y) * sh; if (b[P.SIZE] <= 1.01f && k.dia <= 1.01f) { x = floor(x0) + .5f; y = floor(y0) + .5f } }
        val a = rot + k.ang; val ca = cos(a); val sa = sin(a); val hw = maxOf(1f, k.bw * sc) / 2; val hh = maxOf(1f, k.bh * sc * ra) / 2
        // local = giro · inversa da simetria
        val ia = if (t.flip) t.a else t.a; val ib = t.b; val ic = t.c; val id = t.d
        val m00 = ca * ia - sa * ic; val m01 = ca * ib - sa * id; val m10 = sa * ia + ca * ic; val m11 = sa * ib + ca * id
        val ex = abs(m00) * hw + abs(m10) * hh + 1; val ey = abs(m01) * hw + abs(m11) * hh + 1
        if (!box(x, y, ex, ey)) return false
        val M = mask; val w = w; val h = h; val X0 = X0; val Y0 = Y0
        val f: (Int) -> Unit
        if (k.tip != null) { val L = k.tip.frames[fr]; val s0 = sc * k.scale; var lv = 0; var q = s0; while (lv < L.size - 1 && q <= .5f) { lv++; q *= 2 }; val l = L[lv]; val sx = l.w / (k.tip.w * s0).coerceAtLeast(1e-3f) * (if (mh) -1 else 1) * k.tip.w / L[0].w; val sy = l.h / (k.tip.h * s0 * ra).coerceAtLeast(1e-3f) * (if (mv) -1 else 1) * k.tip.h / L[0].h; val cx = l.w / 2f - .5f; val cy = l.h / 2f - .5f; val px = l.a; val lw = l.w; val lh = l.h
            f = { yy -> val dy = yy + Y0 + .5f - y; val e = yy * w
                for (xx in 0 until w) { val dx = xx + X0 + .5f - x; val u = (m00 * dx + m01 * dy) * sx + cx; val v = (m10 * dx + m11 * dy) * sy + cy
                    if (u <= -1 || v <= -1 || u >= lw || v >= lh) M[e + xx] = 0f else { val ui = floor(u).toInt(); val vi = floor(v).toInt(); val fa = u - ui; val fb = v - vi; val r0 = vi * lw + ui
                        val p00 = if (ui >= 0 && vi >= 0) px[r0].toInt() and 255 else 0; val p10 = if (ui + 1 < lw && vi >= 0) px[r0 + 1].toInt() and 255 else 0; val p01 = if (ui >= 0 && vi + 1 < lh) px[r0 + lw].toInt() and 255 else 0; val p11 = if (ui + 1 < lw && vi + 1 < lh) px[r0 + lw + 1].toInt() and 255 else 0
                        M[e + xx] = ((p00 * (1 - fa) + p10 * fa) * (1 - fb) + (p01 * (1 - fa) + p11 * fa) * fb) / 255f } } }
        } else { val rx = k.bw * sc / 2; val ry = k.bh * sc * ra / 2; val gx = 1 / rx; val gy = 1 / ry; val lut = k.lut; val aa = k.aa; val rect = k.rect
            val hfx = if (k.hf == 0f) 1f else gx / k.hf; val vfy = if (k.vf == 0f) 1f else gy / k.vf
            val ss = if (aa && lut == null && (rx < 5 || ry < 5)) (if (rx < .5f || ry < .5f) 6 else 3) else 1
            val fs = maxOf(0f, 1 - 1 / rx); val fv = if (lut != null) at(lut, if (k.kind == "soft") fs * fs else fs) else 0f; val gs = k.kind == "gauss"
            fun v(u: Float, vv: Float): Float { val ax = abs(u); val ay = abs(vv)
                if (lut != null) { val d2 = (ax * gx) * (ax * gx) + (ay * gy) * (ay * gy); if (d2 > 1) return 0f; if (gs) { val d = sqrt(d2); return if (aa && d > fs) fv * (1 - (d - fs) / (1 - fs)) else at(lut, d) }; return if (aa && d2 > fs * fs) fv * (1 - (d2 - fs * fs) / (1 - fs * fs)) else at(lut, d2) }
                if (rect) { val nx = ax * gx; val ny = ay * gy; if (nx > 1 || ny > 1) return 0f; val e = if (aa) 1f else 0f; val qx = (ax + e) * hfx; val qy = (ay + e) * vfy; val ox = nx * (qx - 1) / (qx - nx); val oy = ny * (qy - 1) / (qy - ny); var r = 0f; if (qx > 1) r = ox; if (ox < oy && qy > 1) r = oy; return 1 - r }
                val n = (ax * gx) * (ax * gx) + (ay * gy) * (ay * gy); if (n > 1) return 0f; val e = if (aa) 1f else 0f; val qx = (ax + e) * hfx; val qy = (ay + e) * vfy; val nf = qx * qx + qy * qy; return if (nf < 1) 1f else 1 - n * (nf - 1) / (nf - n) }
            f = { yy -> val e = yy * w
                for (xx in 0 until w) M[e + xx] = if (ss == 1) { val dx = xx + X0 + .5f - x; val dy = yy + Y0 + .5f - y; v(m00 * dx + m01 * dy, m10 * dx + m11 * dy) } else { var s = 0f; for (j in 0 until ss) for (i in 0 until ss) { val dx = xx + X0 + (i + .5f) / ss - x; val dy = yy + Y0 + (j + .5f) / ss - y; s += v(m00 * dx + m01 * dy, m10 * dx + m11 * dy) }; s / (ss * ss) } } }
        if (w * h > 40000) Par.rows(h, f) else for (yy in 0 until h) f(yy)
        if (k.density < 1) for (i in 0 until w * h) if (M[i] > 0 && rnd.nextFloat() > k.density) M[i] = 0f
        if (sh > 1) { for (i in 0 until w * h) M[i] = if (M[i] >= .5f) 1f else 0f } else if (sh >= 0) { val tol = 1 - sh; for (i in 0 until w * h) M[i] = if (M[i] > tol + .002f) 1f else 0f }
        return true
    }
    private fun at(l: FloatArray, d: Float): Float { val q = d * 1024; val i = q.toInt(); return l[i] + (l[i + 1] - l[i]) * (q - i) }
    private fun texture(st: Float) { val t = p.tex!!; val M = mask; val add = 1 - st
        for (yy in 0 until h) { val r = ((yy + Y0 + toy) % t.h) * t.w; for (xx in 0 until w) { val i = yy * w + xx; val m = M[i]; if (m <= 0) continue; val v = if (fn > 1f) t.at((xx + X0 + .5f) / fn + tox, (yy + Y0 + .5f) / fn + toy) else t.a[r + (xx + X0 + tox) % t.w]; M[i] = if (t.mode == 1) maxOf(0f, m - v - add) else m * v * st } } }

    private inline fun tiles(f: (ti: Int, x0: Int, y0: Int, x1: Int, y1: Int, ox: Int, oy: Int) -> Unit) { for (ty in Y0 / TS..(Y0 + h - 1) / TS) for (tx in X0 / TS..(X0 + w - 1) / TS) f(ty * T.tw + tx, maxOf(X0, tx * TS), maxOf(Y0, ty * TS), minOf(X0 + w, tx * TS + TS), minOf(Y0 + h, ty * TS + TS), tx * TS, ty * TS) }

    /** KoCompositeOpAlphaDarken "creamy" (wash) ou sobreposição comum (build-up). */
    private fun put(bf: Array<IntArray?>, op: Float, avg: Float, fl: Float, col: Int, wash: Boolean, mx: Boolean = false) {
        val rgb = col and 0xffffff; val clone = p.op == "duplicate"; val up = op * 255; val av = avg * 255; val X0 = X0; val Y0 = Y0; val w = w
        tiles { ti, x0, y0, x1, y1, ox, oy -> var a = bf[ti]
            for (y in y0 until y1) { var i = (y - oy) * TS + x0 - ox - 1; var mi = (y - Y0) * w + x0 - X0 - 1
                for (x in x0 until x1) { i++; mi++; var m = mask[mi]; if (m <= .0015f) continue
                    if (a == null) { a = IntArray(TN); bf[ti] = a }
                    var sc = rgb; if (clone) { val s = unpremul((o.cloneSrc ?: T).get(x + o.cloneDx, y + o.cloneDy)); if (s ushr 24 == 0) continue; m *= (s ushr 24) / 255f; sc = s and 0xffffff }
                    val c = a!![i]; val dA = (c ushr 24).toFloat(); val sA = m * up; var nA: Float; var k = 1f
                    if (mx) { val s = sA * fl; nA = maxOf(dA, s); k = if (s >= dA) 1f else 0f }
                    else if (wash) { val full = if (avg > op) { if (av > dA) (av - sA) * (dA / av) + sA else dA } else if (up > dA) (up - dA) * m + dA else dA; nA = dA + (full - dA) * fl; k = sA / 255 }
                    else { val s = sA * fl; nA = s + dA - s * dA / 255; k = if (nA > 0) s / nA else 0f }
                    val dc = c and 0xffffff; val rg = if (dA == 0f || dc == sc) sc else mixc(dc, sc, k)
                    a[i] = (minOf(255, (nA + .5f).toInt()) shl 24) or rg } } }
        pend.add(X0, Y0, X0 + w, Y0 + h)
    }
    private fun mixc(a: Int, c: Int, k: Float): Int { fun q(s: Int): Int { val u = a shr s and 255; return (u + ((c shr s and 255) - u) * k + .5f).toInt() shl s }; return q(16) or q(8) or q(0) }

    /* ---------- mistura de cor (motor clássico) em 16 bits ---------- */
    private val ov = if (p.op == "colorsmudge") arrayOfNulls<ShortArray>(T.t.size * 1) else null
    private val sx = FloatArray(trs.size); private val sy = FloatArray(trs.size); private val son = BooleanArray(trs.size); private var tmp = FloatArray(0)
    private val srate = p.m["O.SmudgeRate"]?.let { KOpt(it) }; private val crate = p.m["O.ColorRate"]?.let { KOpt(it) }; private val srad = p.m["O.SmudgeRadius"]?.let { KOpt(it) }; private val dull = p.m["smode"] == "1"
    private fun hi(ti: Int): ShortArray = ov!![ti] ?: ShortArray(TN * 4).also { n -> ov[ti] = n; val a = T.t[ti]; if (a != null) for (i in 0 until TN) { val c = a[i]; n[i * 4] = ((c ushr 24) * 257).toShort(); n[i * 4 + 1] = ((c shr 16 and 255) * 257).toShort(); n[i * 4 + 2] = ((c shr 8 and 255) * 257).toShort(); n[i * 4 + 3] = ((c and 255) * 257).toShort() } }
    private fun rd(x: Int, y: Int, o: FloatArray, at: Int) { if (x < 0 || y < 0 || x >= W || y >= H) { o[at] = 0f; o[at + 1] = 0f; o[at + 2] = 0f; o[at + 3] = 0f; return }; val a = hi(y / TS * T.tw + x / TS); val i = ((y % TS) * TS + x % TS) * 4; o[at] = (a[i].toInt() and 65535).toFloat(); o[at + 1] = (a[i + 1].toInt() and 65535).toFloat(); o[at + 2] = (a[i + 2].toInt() and 65535).toFloat(); o[at + 3] = (a[i + 3].toInt() and 65535).toFloat() }
    private fun smudge(bi: Int, k: KBrush, sc: Float, ra: Float, rot: Float, mh: Boolean, mv: Boolean, t: Tr, x0: Float, y0: Float, fr: Int, tx: Float, f: KInfo, col: Int) {
        var x = x0; var y = y0
        if (!dull) { val hx = k.bw * sc / 2; val hy = k.bh * sc / 2; x = floor(x0 - hx) + hx; y = floor(y0 - hy) + hy }
        val px = sx[bi]; val py = sy[bi]; val first = !son[bi]; son[bi] = true; sx[bi] = x; sy[bi] = y; if (first) return
        if (!shape(k, sc, ra, rot, mh, mv, t, x, y, fr, -1f)) return; if (tx >= 0) texture(tx)
        val op = (k.opac?.size(f, rnd, sr[4], 1f, false) ?: 1f) * b[P.OPACITY] / 100f; val sm = (srate?.size(f, rnd, .5f) ?: 1f) * op * flow; val cr = crate?.size(f, rnd, .5f) ?: 0f; val ca = (cr * op * maxOf(1 - (srate?.v ?: 1f), .2f)).coerceIn(0f, 1f)
        if (sm <= 0) return
        val cR = (col shr 16 and 255) * 257f; val cG = (col shr 8 and 255) * 257f; val cB = (col and 255) * 257f; val n = w * h; val s = FloatArray(4)
        if (dull) { val rr = minOf(3f, srad?.let { it.size(f, rnd, .5f, 300f) / 100 } ?: 0f); val hw = (rr * w / 2).toInt(); val hh = (rr * h / 2).toInt(); val st = maxOf(1, maxOf(hw, hh) / 6); val c = FloatArray(4); var cn = 0; val cx = floor(px).toInt(); val cy = floor(py).toInt()
            var yy = -(hh / st) * st; while (yy <= hh) { var xx = -(hw / st) * st; while (xx <= hw) { rd(cx + xx, cy + yy, c, 0); for (i in 0..3) s[i] += c[i]; cn++; xx += st }; yy += st }; for (i in 0..3) s[i] /= cn.toFloat() }
        else { if (tmp.size < n * 4) tmp = FloatArray(n * 4); val dx = (px - x).roundToInt(); val dy = (py - y).roundToInt(); for (yy in 0 until h) for (xx in 0 until w) if (mask[yy * w + xx] > 0) rd(X0 + xx + dx, Y0 + yy + dy, tmp, (yy * w + xx) * 4) }
        val i1 = 1 - ca
        tiles { ti, x0t, y0t, x1, y1, ox, oy -> val d = wr.tile(ti); val a = hi(ti)
            for (yy in y0t until y1) for (xx in x0t until x1) { val mi = (yy - Y0) * w + xx - X0; var m = mask[mi] * sm; if (m <= 1e-4f) continue
                if (o.sel != null) { m *= (o.sel[yy * W + xx].toInt() and 255) / 255f; if (m <= 0) continue }
                val i = (yy - oy) * TS + xx - ox; val j = i * 4; var bA: Float; var bR: Float; var bG: Float; var bB: Float
                if (dull) { bA = s[0]; bR = s[1]; bG = s[2]; bB = s[3] } else { bA = tmp[mi * 4]; bR = tmp[mi * 4 + 1]; bG = tmp[mi * 4 + 2]; bB = tmp[mi * 4 + 3] }
                if (ca > 0) { bA = bA * i1 + 65535 * ca; bR = bR * i1 + cR * ca; bG = bG * i1 + cG * ca; bB = bB * i1 + cB * ca }
                val a0 = (a[j].toInt() and 65535).toFloat(); val r0 = (a[j + 1].toInt() and 65535).toFloat(); val g0 = (a[j + 2].toInt() and 65535).toFloat(); val b0 = (a[j + 3].toInt() and 65535).toFloat()
                var nA = a0 + (bA - a0) * m; var nR = r0 + (bR - r0) * m; var nG = g0 + (bG - g0) * m; var nB = b0 + (bB - b0) * m
                if (o.lockAlpha) { if (a0 < 1 || nA < 1) continue; val z = a0 / nA; nA = a0; nR = minOf(a0, nR * z); nG = minOf(a0, nG * z); nB = minOf(a0, nB * z) }
                a[j] = (nA + .5f).toInt().toShort(); a[j + 1] = (nR + .5f).toInt().toShort(); a[j + 2] = (nG + .5f).toInt().toShort(); a[j + 3] = (nB + .5f).toInt().toShort()
                val A8 = (nA / 257 + .5f).toInt(); d[i] = argb(A8, minOf(A8, (nR / 257 + .5f).toInt()), minOf(A8, (nG / 257 + .5f).toInt()), minOf(A8, (nB / 257 + .5f).toInt())) } }
        pend.add(X0, Y0, X0 + w, Y0 + h)
    }

    /* ---------- motores especiais ---------- */
    private fun capsule(x0: Float, y0: Float, r0: Float, x1: Float, y1: Float, r1: Float): Boolean { val r = maxOf(r0, r1) + 1.5f; val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2; if (!box(cx, cy, abs(x1 - x0) / 2 + r, abs(y1 - y0) / 2 + r)) return false; val dx = x1 - x0; val dy = y1 - y0; val l = dx * dx + dy * dy
        for (yy in 0 until h) for (xx in 0 until w) { val px = xx + X0 + .5f - x0; val py = yy + Y0 + .5f - y0; val t = if (l < 1e-6f) 0f else ((px * dx + py * dy) / l).coerceIn(0f, 1f); mask[yy * w + xx] = (r0 + (r1 - r0) * t + .5f - hypot(px - dx * t, py - dy * t)).coerceIn(0f, 1f) }; return true }
    private var mr = -1f
    private fun marker(s: KStep, f: KInfo) { val r = b[P.SIZE] / 2; if (mr < 0) mr = r; for (t in trs) { val ax = t.x(s.lx, s.ly); val ay = t.y(s.lx, s.ly); val cx = t.x(f.x, f.y); val cy = t.y(f.x, f.y); if (capsule(ax, ay, mr, cx, cy, r)) put(buf, 1f, 1f, flow, color, true) }; mr = r; s.iso = true; s.sx = maxOf(.5f, r * 2 * .1f * spk); s.sy = s.sx }

    private fun deform(s: KStep, f: KInfo) {
        val r = b[P.SIZE] / 2; val act = p.x("Deform/deformAction", 5f).toInt(); val am = p.x("Deform/deformAmount", .3f) * flow; s.iso = true; s.sx = maxOf(.5f, r * p.x("Brush/spacing", .15f) * spk); s.sy = s.sx
        val mx = f.x - s.lx; val my = f.y - s.ly; if (act == 5 && s.seq == 0) return
        val op = p.main.opac?.size(f, rnd, .5f) ?: 1f
        for (t in trs) { val x = t.x(f.x, f.y); val y = t.y(f.x, f.y); val dx = (t.a * mx + t.c * my) * am; val dy = (t.b * mx + t.d * my) * am; if (!box(x, y, r + 1, r + 1)) continue
            val pad = 3 + ceil(maxOf(abs(dx), abs(dy)) + (if (act == 5) 0f else r * am)).toInt(); val sx0 = X0 - pad; val sy0 = Y0 - pad; val sw = w + 2 * pad; val shh = h + 2 * pad; val src = IntArray(sw * shh); for (yy in 0 until shh) for (xx in 0 until sw) src[yy * sw + xx] = T.get(xx + sx0, yy + sy0)
            fun at(i: Int, j: Int) = src[(j - sy0).coerceIn(0, shh - 1) * sw + (i - sx0).coerceIn(0, sw - 1)]
            tiles { ti, x0, y0, x1, y1, ox, oy -> val d = wr.tile(ti)
                for (yy in y0 until y1) for (xx in x0 until x1) { val ux = xx + .5f - x; val uy = yy + .5f - y; val n = (ux * ux + uy * uy) / (r * r); if (n > 1) continue
                    val vx: Float; val vy: Float; if (act == 5) { vx = ux - dx * (1 - n); vy = uy - dy * (1 - n) } else { val fa = 1 + (if (act == 1) am else -am); val z = (1 - n) * fa + n; vx = ux / z; vy = uy / z }
                    val fx = x + vx - .5f; val fy = y + vy - .5f; val gx = floor(fx).toInt(); val gy = floor(fy).toInt(); val a = ((fx - gx) * 255).toInt(); val c = ((fy - gy) * 255).toInt(); var v = lerpC(lerpC(at(gx, gy), at(gx + 1, gy), a), lerpC(at(gx, gy + 1), at(gx + 1, gy + 1), a), c)
                    var m = op; if (o.sel != null) { m *= (o.sel[yy * W + xx].toInt() and 255) / 255f; if (m <= 0) continue }; val i = (yy - oy) * TS + xx - ox; val old = d[i]; if (m < 1) v = lerpC(old, v, (m * 255).toInt())
                    if (o.lockAlpha) { val z = old ushr 24; val q = v ushr 24; if (z == 0 || q == 0) continue; if (z != q) v = scale(unpremul(v) or -0x1000000, z) }
                    d[i] = v } }
            pend.add(X0, Y0, X0 + w, Y0 + h) }
    }

    private fun old(x: Int, y: Int): Int = if (x < 0 || y < 0 || x >= W || y >= H) 0 else wr.orig[y / TS * T.tw + x / TS]?.get((y % TS) * TS + x % TS) ?: 0
    private fun grid(s: KStep, f: KInfo) { val c = maxOf(2f, b[P.SIZE]); val g = 25f / 20 * c; val gx = floor((f.x - g / 2 + c / 2) / c) * c; val gy = floor((f.y - g / 2 + c / 2) / c) * c; s.iso = true; s.sx = maxOf(1f, c * .5f * spk); s.sy = s.sx
        for (t in trs) for (j in 0..1) for (i in 0..1) { val x0 = gx + i * c; val y0 = gy + j * c; val cx = t.x(x0 + c / 2, y0 + c / 2); val cy = t.y(x0 + c / 2, y0 + c / 2); val v = unpremul(old(floor(cx).toInt(), floor(cy).toInt())); if (v ushr 24 == 0) continue; if (!box(cx - .5f, cy - .5f, c / 2 - .5f, c / 2 - .5f)) continue; w = minOf(w, ceil(c).toInt()); h = minOf(h, ceil(c).toInt()); java.util.Arrays.fill(mask, 0, w * h, (v ushr 24) / 255f); put(buf, 1f, 1f, 1f, v, true) } }

    private fun spray(s: KStep, f: KInfo) {
        val k = p.main; val sz = k.size?.size(f, rnd, sr[0]) ?: 1f; val R = b[P.SIZE] / 2 * (if (k.size == null) 1f else sz); val n = p.x("Spray/particleCount", 1f).toInt(); val ga = p.on("Spray/gaussianDistribution"); val ss = p.x("Spray/scale", 1f); var col = color; var alp = 1f; val po = (k.opac?.size(f, rnd, sr[4], 1f, false) ?: 1f) * opM
        s.iso = true; s.sx = maxOf(.5f, b[P.SIZE] / 2 * p.x("Spray/spacing", .5f) * spk); s.sy = s.sx; val rr = k.rate?.size(f, rnd, sr[7]) ?: 1f; s.every = if (rate <= 0 || rr < 1e-3f) (if (rate > 0) 1e9f else 0f) else rate / rr
        for (c in 0 until n) { val a = rnd.nextFloat() * 6.2831855f; val len = if (ga) { var g: Float; do { g = abs(rnd.nextGaussian().toFloat()) * .5f } while (g > 1); g } else rnd.nextFloat()
            var rz = p.x("ShapeDynamics/fixedAngle"); rz = rnd.nextFloat() * 6.2831855f * p.x("ShapeDynamics/randomRotationWeight"); val ps = if (p.on("ShapeDynamics/randomSize")) rnd.nextFloat() else 1f
            if (c == 0 || p.on("ColorOption/colorPerParticle")) { if (p.on("ColorOption/useRandomHSV")) col = hsvShift(color, p.x("ColorOption/hue") / 180 * rnd.nextFloat(), p.x("ColorOption/saturation") / 100 * rnd.nextFloat(), p.x("ColorOption/value") / 100 * rnd.nextFloat()); if (p.on("ColorOption/useRandomOpacity")) alp = rnd.nextFloat() }
            val x = f.x + R * cos(a) * len * ss; val y = f.y + R * sin(a) * len * ss; val fr = k.tip?.pick(s.idx, f, rnd) ?: 0; val sc = maxOf(ps * b[P.SIZE] / p.dia, 1f / k.dia)
            for (t in trs) if (shape(k, sc, 1f, -rz, false, false, t, t.x(x, y), t.y(x, y), fr, -1f)) put(buf, alp * po, alp * po, flow, col, false) } }

    /** Linhas: esboço em teia, curva, partículas, cerdas e preenchimento de forma. */
    private fun lines(a: KInfo, c: KInfo) { when (p.op) {
        "sketchbrush" -> { val R = b[P.SIZE] / 2 * (p.main.size?.size(c, rnd, .5f) ?: 1f); val lw = maxOf(1f, p.x("Sketch/lineWidth", 1f)) * fn; val op = (p.main.opac?.size(c, rnd, .5f, 1f, false) ?: 1f) * opM; val dd = p.on("Sketch/distanceDensity"); val of = p.x("Sketch/offset", 30f) / 100; val pr = 1 - p.x("Sketch/probability", 1f)
            pts.add(c.x); pts.add(c.y); seg(a.x, a.y, c.x, c.y, lw, op, color, false); var i = maxOf(0, pts.size - 6000)
            while (i < pts.size) { val dx = pts[i] - c.x; val dy = pts[i + 1] - c.y; if (dx * dx + dy * dy < R * R && rnd.nextFloat() >= (if (dd) (dx * dx + dy * dy) / (R * R * (1 - pr)) else pr)) { val cc = if (p.on("Sketch/randomRGB")) argb(255, ((color shr 16 and 255) * rnd.nextFloat()).toInt(), ((color shr 8 and 255) * rnd.nextFloat()).toInt(), ((color and 255) * rnd.nextFloat()).toInt()) else color; seg(c.x + dx * of, c.y + dy * of, pts[i] - dx * of, pts[i + 1] - dy * of, lw, op, cc, false) }; i += 2 } }
        "curvebrush" -> { val n = p.x("Curve/strokeHistorySize", 30f).toInt(); pts.add(c.x); pts.add(c.y); while (pts.size > n * 2) { pts.removeAt(0); pts.removeAt(0) }; val lw = b[P.SIZE]; val op = (p.main.opac?.size(c, rnd, .5f, 1f, false) ?: 1f) * opM; seg(a.x, a.y, c.x, c.y, lw, op, color, false)
            if (pts.size >= n * 2) { val m = n / 2 * 2; var lx = pts[0]; var ly = pts[1]; for (i in 1..14) { val t = i / 14f; val u = 1 - t; val x = u * u * pts[0] + 2 * u * t * pts[m] + t * t * pts[n * 2 - 2]; val y = u * u * pts[1] + 2 * u * t * pts[m + 1] + t * t * pts[n * 2 - 1]; seg(lx, ly, x, y, lw, op, color, false); lx = x; ly = y } } }
        "particlebrush" -> particles(a, c)
        "hairybrush" -> hairs(a, c)
        else -> { if (pts.isEmpty()) { pts.add(a.x); pts.add(a.y); fill.add(a.x, a.y, a.x, a.y) }; pts.add(c.x); pts.add(c.y); fill.add(minOf(a.x, c.x), minOf(a.y, c.y), maxOf(a.x, c.x), maxOf(a.y, c.y)); shapeDirty = true; pend.add(0, 0, W, H) } } }
    private fun seg(x0: Float, y0: Float, x1: Float, y1: Float, lw: Float, op: Float, col: Int, wash: Boolean) { for (t in trs) if (capsule(t.x(x0, y0), t.y(x0, y0), lw / 2, t.x(x1, y1), t.y(x1, y1), lw / 2)) put(buf, op, op, flow, col, wash) }

    private class FBox { var x0 = 1e9f; var y0 = 1e9f; var x1 = -1e9f; var y1 = -1e9f; fun add(a: Float, b: Float, c: Float, d: Float) { x0 = minOf(x0, a); y0 = minOf(y0, b); x1 = maxOf(x1, c); y1 = maxOf(y1, d) } }
    private val fill = FBox(); private var shapeDirty = false
    /** Chamado antes de mesclar: a forma preenchida é refeita inteira. */
    fun beforeMerge() { if (!shapeDirty) return; shapeDirty = false; for (a in buf) a?.fill(0)
        for (t in trs) { val q = FloatArray(pts.size) { if (it % 2 == 0) t.x(pts[it], pts[it + 1]) else t.y(pts[it - 1], pts[it]) }; val e = FBox(); for (i in q.indices step 2) e.add(q[i], q[i + 1], q[i], q[i + 1]); if (box((e.x0 + e.x1) / 2, (e.y0 + e.y1) / 2, (e.x1 - e.x0) / 2 + 1, (e.y1 - e.y0) / 2 + 1)) { java.util.Arrays.fill(mask, 0, w * h, 0f); poly(q); put(buf, 1f, 1f, 1f, color, true) } } }
    private fun poly(q: FloatArray) { val n = q.size / 2; val S = 4; val xs = FloatArray(n); val ds = IntArray(n)
        for (yy in 0 until h * S) { val y = Y0 + (yy + .5f) / S; var c = 0
            for (i in 0 until n) { val j = (i + 1) % n; val y0 = q[i * 2 + 1]; val y1 = q[j * 2 + 1]; if ((y0 <= y) == (y1 <= y)) continue; val x = q[i * 2] + (q[j * 2] - q[i * 2]) * (y - y0) / (y1 - y0); var k = c++; while (k > 0 && xs[k - 1] > x) { xs[k] = xs[k - 1]; ds[k] = ds[k - 1]; k-- }; xs[k] = x; ds[k] = if (y1 > y0) 1 else -1 }
            var wn = 0; for (i in 0 until c - 1) { wn += ds[i]; if (wn == 0) continue; val a = maxOf(0f, xs[i] - X0); val b = minOf(w.toFloat(), xs[i + 1] - X0); if (b <= a) continue; val ia = a.toInt(); val ib = minOf(w - 1, b.toInt()); val r = yy / S * w; for (x in ia..ib) mask[r + x] = minOf(1f, mask[r + x] + (minOf(b, x + 1f) - maxOf(a, x.toFloat())).coerceAtLeast(0f) / S) } } }

    /* pontos com peso, somados antes de entrar no traço */
    private var pt = FloatArray(4096); private var pn = 0
    private fun dotAt(x: Float, y: Float, a: Float) { if (pn + 3 > pt.size) pt = pt.copyOf(pt.size * 2); pt[pn++] = x; pt[pn++] = y; pt[pn++] = a }
    private fun flushDots(add: Boolean) { for (t in trs) { val e = FBox(); for (i in 0 until pn step 3) { val x = t.x(pt[i], pt[i + 1]); val y = t.y(pt[i], pt[i + 1]); if (abs(x) < 1e6f && abs(y) < 1e6f) e.add(x, y, x, y) }; if (e.x1 < e.x0 || !box((e.x0 + e.x1) / 2, (e.y0 + e.y1) / 2, (e.x1 - e.x0) / 2 + 1, (e.y1 - e.y0) / 2 + 1)) continue; java.util.Arrays.fill(mask, 0, w * h, 0f)
        for (i in 0 until pn step 3) { val x = t.x(pt[i], pt[i + 1]) - X0; val y = t.y(pt[i], pt[i + 1]) - Y0; if (!(abs(x) < 1e6f && abs(y) < 1e6f)) continue; val ix = floor(x).toInt(); val iy = floor(y).toInt(); val fx = x - ix; val fy = y - iy; val a = pt[i + 2]
            fun p(xx: Int, yy: Int, v: Float) { if (xx in 0 until w && yy in 0 until h) { val j = yy * w + xx; mask[j] = if (add) minOf(1f, mask[j] + (v * 255).roundToInt() / 255f) else maxOf(mask[j], v) } }
            p(ix, iy, (1 - fx) * (1 - fy) * a); p(ix + 1, iy, fx * (1 - fy) * a); p(ix, iy + 1, (1 - fx) * fy * a); p(ix + 1, iy + 1, fx * fy * a) }
        val op = (p.main.opac?.size(last, rnd, .5f, 1f, false) ?: 1f) * opM; put(buf, op, op, flow, color, p.wash) }; pn = 0 }
    private var pp: Array<DoubleArray>? = null
    private fun particles(a: KInfo, c: KInfo) { val n = p.x("Particle/count", 50f).toInt(); val it = p.x("Particle/iterations", 10f).toInt(); val g = p.x("Particle/gravity", .9f).toDouble(); val wt = p.x("Particle/weight", .2f)
        val q = pp ?: Array(4) { k -> DoubleArray(n) { if (k % 2 == 0) a.x.toDouble() else a.y.toDouble() } }.also { pp = it }
        for (i in 0 until it) for (j in 0 until n) { val ac = (j + it) * .5; q[2][j] = (q[2][j] + (c.x - q[0][j]) * ac) * g; q[3][j] = (q[3][j] + (c.y - q[1][j]) * ac) * g; q[0][j] += q[2][j] * 3e-5; q[1][j] += q[3][j] * 3e-5; dotAt(q[0][j].toFloat(), q[1][j].toFloat(), wt) }
        flushDots(true) }
    private var hair: FloatArray? = null
    private fun hairs(a: KInfo, c: KInfo) { val k = p.main; val t = k.tip!!
        val hb = hair ?: run { val sc = b[P.SIZE] / k.dia * k.scale; val l = t.frames[0]; var lv = 0; var q = sc; while (lv < l.size - 1 && q <= .5f) { lv++; q *= 2 }; val f = l[lv]; val r = java.util.Random(0); val o = ArrayList<Float>(); val wd = (t.w * sc).toInt(); val ht = (t.h * sc).toInt(); val den = p.x("HairyBristle/density", 100f) / 100
            for (y in 0 until ht) for (x in 0 until wd) { val v = (f.a[minOf(f.h - 1, y * f.h / ht) * f.w + minOf(f.w - 1, x * f.w / wd)].toInt() and 255) / 255f; if (v > 0 && r.nextFloat() <= den) { o.add(x - wd / 2f); o.add(y - ht / 2f); o.add(v); o.add(0f); o.add(0f) } }; o.toFloatArray().also { hair = it } }
        val sc = (k.size?.size(c, rnd, .5f) ?: 1f) * p.x("HairyBristle/scale", 1f); c.ang = atan2(c.y - a.y, c.x - a.x); val rot = -(k.rot?.rot(c, rnd, .5f) ?: 0f); val rf = p.x("HairyBristle/random"); val ca = cos(rot) * sc; val sa = sin(rot) * sc; val conn = p.on("HairyBristle/isConnected")
        for (i in hb.indices step 5) { val x = hb[i] + (rnd.nextFloat() * 2 - 1) * rf; val y = hb[i + 1] + (rnd.nextFloat() * 2 - 1) * rf; val ex = ca * x - sa * y; val ey = sa * x + ca * y; val sx = if (conn && has2) hb[i + 3] else ex; val sy = if (conn && has2) hb[i + 4] else ey; hb[i + 3] = ex; hb[i + 4] = ey
            val x0 = a.x + sx - .5f; val y0 = a.y + sy - .5f; val dx = c.x + ex - .5f - x0; val dy = c.y + ey - .5f - y0; val n = maxOf(1, hypot(dx, dy).roundToInt()); for (j in 0 until n) dotAt(x0 + dx * j / n, y0 + dy * j / n, hb[i + 2]) }
        has2 = true; flushDots(true) }
    private var has2 = false

    /* ---------- filtro como pincel ---------- */
    val filter = p.op == "filter"; private val ft = if (filter) arrayOfNulls<IntArray>(T.t.size) else null
    private val sharp = p.name.contains("Sharpen")
    /** Bloco da camada original já filtrado, calculado só quando preciso. */
    fun filtered(ti: Int): IntArray = ft!![ti] ?: IntArray(TN).also { r -> ft[ti] = r
        val rad = if (sharp) 4 else 5; val sg = .3f * rad + .3f; val K = ceil(sg * 3).toInt(); val g = FloatArray(2 * K + 1) { exp(-(it - K) * (it - K) / (2 * sg * sg)) }; val gs = g.sum(); for (i in g.indices) g[i] /= gs
        val ox = ti % T.tw * TS; val oy = ti / T.tw * TS; val m = TS + 2 * K; val s = IntArray(m * TS); val tmpA = FloatArray(TS * m * 4)
        for (y in 0 until m) for (x in 0 until TS) { var a = 0f; var rr = 0f; var gg = 0f; var bb = 0f; for (i in -K..K) { val c = old((ox + x + i).coerceIn(0, W - 1), (oy + y - K).coerceIn(0, H - 1)); val v = g[i + K]; a += (c ushr 24) * v; rr += (c shr 16 and 255) * v; gg += (c shr 8 and 255) * v; bb += (c and 255) * v }; val j = (y * TS + x) * 4; tmpA[j] = a; tmpA[j + 1] = rr; tmpA[j + 2] = gg; tmpA[j + 3] = bb }
        for (y in 0 until TS) for (x in 0 until TS) { val q = FloatArray(4); for (i in -K..K) { val j = ((y + K + i) * TS + x) * 4; for (c in 0..3) q[c] += tmpA[j + c] * g[i + K] }
            r[y * TS + x] = if (!sharp) { val a = (q[0] + .5f).toInt(); argb(a, minOf(a, (q[1] + .5f).toInt()), minOf(a, (q[2] + .5f).toInt()), minOf(a, (q[3] + .5f).toInt())) } else { val c = old(ox + x, oy + y); val a = c ushr 24; val l0 = lum(c); val l1 = .299f * q[1] + .587f * q[2] + .114f * q[3]; val d = (l0 - l1) * p.x("amount", 2f); fun z(v: Int) = (v + d + .5f).toInt().coerceIn(0, a)
 argb(a, z(c shr 16 and 255), z(c shr 8 and 255), z(c and 255)) } }
        s.size }
}
