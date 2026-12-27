package app.nanquim.engine

import java.util.Random
import kotlin.math.*

/** Onde a figura do exercício é desenhada: a tela do tablet ou, nos testes, uma imagem comum. Larguras de linha em dp. */
interface Board {
    /** Pixels por dp. */
    val d: Float
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, col: Int, w: Float = 2f, dash: Boolean = false)
    /** Linha ou forma por pontos x, y, x, y… Com fill = 0 só o contorno; com col = 0 só o miolo. */
    fun path(p: FloatArray, fill: Int, col: Int, w: Float = 2f, close: Boolean = true, dash: Boolean = false)
    fun oval(x: Float, y: Float, rx: Float, ry: Float, fill: Int, col: Int = 0, w: Float = 2f)
    /** Etiqueta com fundo claro, centrada em (x, y). */
    fun tag(t: String, x: Float, y: Float, col: Int = Tint.INK)
    fun man(x: Float, y: Float, h: Float, col: Int)
    /** Número branco dentro de uma bolinha. */
    fun num(t: String, x: Float, y: Float)
    /** Imagem pw × ph esticada no retângulo. */
    fun image(px: IntArray, pw: Int, ph: Int, x: Float, y: Float, w: Float, h: Float)
}
fun Board.seg(l: FloatArray?, col: Int, w: Float = 2f, dash: Boolean = false) { if (l != null) line(l[0], l[1], l[2], l[3], col, w, dash) }
fun Board.dot(x: Float, y: Float, r: Float, col: Int) = oval(x, y, r * d, r * d, col)
fun Board.box(x: Float, y: Float, w: Float, h: Float, fill: Int, col: Int = 0, lw: Float = 2f) = path(floatArrayOf(x, y, x + w, y, x + w, y + h, x, y + h), fill, col, lw)

object Tint {
    const val INK = 0xff24381c.toInt(); const val SOFT = 0x6624381c; const val FAINT = 0x2e24381c; const val ORANGE = 0xffd9822b.toInt(); const val GOOD = 0xff2e8b3d.toInt(); const val PEN = 0xff3a4bb0.toInt(); const val WHITE = -1
    const val LEAF = 0xffb9cf8a.toInt(); const val SAND = 0xffe3b48f.toInt(); const val SKY = 0xffa9c7e6.toInt(); const val PALE = 0xffdfe9c6.toInt(); const val BROWN = 0xff9a5b2e.toInt(); const val MOSS = 0xff5d7d3a.toInt()
    /** Horizonte e pontos de fuga, nas mesmas cores das lições de perspectiva. */
    const val HOR = 0xff3c7a2e.toInt(); val VP = intArrayOf(0xffc4513a.toInt(), 0xff2f6fb0.toInt(), 0xff8a55b5.toInt())
    fun a(c: Int, k: Float) = (c and 0xffffff) or ((k * 255).roundToInt() shl 24)
    fun gray(v: Int) = 0xff000000.toInt() or (v.coerceIn(0, 255) * 0x10101)
    fun mix(a: Int, b: Int, k: Float): Int { fun m(s: Int) = ((a shr s and 255) * (1 - k) + (b shr s and 255) * k).roundToInt() shl s
         return 0xff000000.toInt() or m(16) or m(8) or m(0) }
    fun hsv(h: Float, s: Float, v: Float): Int { val q = ((h % 360) + 360) % 360 / 60; val i = q.toInt() % 6; val f = q - q.toInt(); val p = v * (1 - s); val a = v * (1 - s * f); val b = v * (1 - s * (1 - f)); val (r, g, l) = when (i) { 0 -> Triple(v, b, p); 1 -> Triple(a, v, p); 2 -> Triple(p, v, b); 3 -> Triple(p, a, v); 4 -> Triple(b, p, v); else -> Triple(v, p, a) }
        fun c(x: Float) = (x * 255).roundToInt().coerceIn(0, 255)
             return 0xff000000.toInt() or (c(r) shl 16) or (c(g) shl 8) or c(l) }
    private fun lin(c: Int): Double { val v = c / 255.0; return if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4) }
    /** Cor como o olho vê: claridade de 0 a 100 e dois eixos de cor (CIELAB). */
    fun lab(c: Int): FloatArray { val r = lin(c shr 16 and 255); val g = lin(c shr 8 and 255); val b = lin(c and 255); fun f(t: Double) = if (t > .008856) cbrt(t) else 7.787 * t + 16 / 116.0
        val x = f((.4124 * r + .3576 * g + .1805 * b) / .9505); val y = f(.2126 * r + .7152 * g + .0722 * b); val z = f((.0193 * r + .1192 * g + .9505 * b) / 1.089); return floatArrayOf((116 * y - 16).toFloat(), (500 * (x - y)).toFloat(), (200 * (y - z)).toFloat()) }
    fun light(c: Int) = lab(c)[0]
    fun far(a: Int, b: Int): Float { val p = lab(a); val q = lab(b); return sqrt((0..2).sumOf { ((p[it] - q[it]) * (p[it] - q[it])).toDouble() }).toFloat() }
    /** Cinza com esta claridade. */
    fun tone(l: Float): Int { val y = if (l > 8) ((l + 16) / 116.0).pow(3) else l / 903.3; return gray(((if (y <= .0031308) y * 12.92 else 1.055 * y.pow(1 / 2.4) - .055) * 255).roundToInt()) }
    /** Cor com este matiz e esta saturação, na claridade pedida, até onde existir. */
    fun at(h: Float, s: Float, l: Float): Int { var lo = 0f; var hi = 1f; repeat(12) { val m = (lo + hi) / 2; if (light(hsv(h, s, m)) < l) lo = m else hi = m }; return hsv(h, s, (lo + hi) / 2) }
}

/** Um traço da pessoa: pontos x, y e a pressão em cada ponto. */
class Stroke(val p: FloatArray, val f: FloatArray = FloatArray(p.size / 2) { .5f })

/** Medidas de um traço. */
object Trace {
    fun len(p: FloatArray): Float { var l = 0f; for (i in 2 until p.size - 1 step 2) l += hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]); return l }
    /** O mesmo caminho com n pontos igualmente espaçados. */
    fun even(p: FloatArray, n: Int = 64): FloatArray { val t = len(p); val o = FloatArray(n * 2); if (p.size < 4 || t <= 0) { for (i in 0 until n) { o[i * 2] = p[0]; o[i * 2 + 1] = p[1] }; return o }; var k = 2; var at = 0f; var sg = hypot(p[2] - p[0], p[3] - p[1])
        for (i in 0 until n) { val want = t * i / (n - 1); while (at + sg < want && k + 3 < p.size) { at += sg; k += 2; sg = hypot(p[k] - p[k - 2], p[k + 1] - p[k - 1]) }; val u = if (sg > 0) ((want - at) / sg).coerceIn(0f, 1f) else 0f; o[i * 2] = p[k - 2] + (p[k] - p[k - 2]) * u; o[i * 2 + 1] = p[k - 1] + (p[k + 1] - p[k - 1]) * u }; return o }
    fun near(x: Float, y: Float, p: FloatArray): Float { var b = Float.MAX_VALUE; for (i in 2 until p.size - 1 step 2) { val dx = p[i] - p[i - 2]; val dy = p[i + 1] - p[i - 1]; val q = dx * dx + dy * dy; val t = if (q > 0) (((x - p[i - 2]) * dx + (y - p[i - 1]) * dy) / q).coerceIn(0f, 1f) else 0f; b = min(b, hypot(p[i - 2] + dx * t - x, p[i - 1] + dy * t - y)) }; return if (p.size < 4) hypot(p[0] - x, p[1] - y) else b }
    /** Distância média entre dois caminhos, nos dois sentidos: faltar um pedaço também conta. */
    fun gap(a: FloatArray, b: FloatArray): Float { val p = even(a); val q = even(b); var s = 0f; for (i in p.indices step 2) s += near(p[i], p[i + 1], q) + near(q[i], q[i + 1], p); return s / p.size }
    fun size(p: FloatArray): Float { var x0 = 1e9f; var x1 = -1e9f; var y0 = 1e9f; var y1 = -1e9f; for (i in p.indices step 2) { x0 = min(x0, p[i]); x1 = max(x1, p[i]); y0 = min(y0, p[i + 1]); y1 = max(y1, p[i + 1]) }; return hypot(x1 - x0, y1 - y0) }
    /** Quanto o traço se afasta do certo, em % do tamanho da forma. */
    fun off(s: FloatArray, ideal: FloatArray) = gap(s, ideal) / max(1f, size(ideal)) * 100
    /** Ângulo da reta que melhor passa pelo traço, de 0 a 180 graus. */
    fun angle(p: FloatArray): Float { val l = Drill.fit(p) ?: return 0f; return (((atan2(l[3], l[2]) * 180 / PI) + 360) % 180).toFloat() }
    fun turn(a: Float, b: Float): Float { val d = abs(a - b) % 180; return min(d, 180 - d) }
    /** Quanto uma reta treme ou entorta, em % do comprimento. */
    fun bend(p: FloatArray): Float { val q = even(p); val l = Drill.fit(q) ?: return 0f; var s = 0f; for (i in q.indices step 2) s += abs((q[i] - l[0]) * l[3] - (q[i + 1] - l[1]) * l[2]); return s / (q.size / 2) / max(1f, len(q)) * 100 }
}

/** Um traço pedido: o caminho certo e como medir o erro. */
class Aim(val ideal: FloatArray, val name: String, val err: (Stroke) -> Float) {
    /** 0 = em cima do certo; perto de 1 = longe demais para ser esta linha. */
    fun cost(s: Stroke): Float { val z = max(1f, Trace.size(ideal)); val a = Drill.fit(s.p) ?: return 9f; val b = Drill.fit(ideal)!!; return hypot(a[0] - b[0], a[1] - b[1]) / z + Trace.gap(s.p, ideal) / z + abs(Trace.size(s.p) / z - 1).coerceAtMost(1f) * .25f }
}
/** Um ponto que se arrasta. rail diz por onde ele pode andar; gx, gy é o lugar certo. */
class Peg(x: Float, y: Float, val gx: Float, val gy: Float, val name: String, val unit: Float, val mark: String = "", val rail: ((Float, Float) -> FloatArray)? = null, val err: ((Peg) -> Float)? = null) {
    var x = x; var y = y
    fun move(u: Float, v: Float) { val q = rail?.invoke(u, v) ?: floatArrayOf(u, v); x = q[0]; y = q[1] }
    fun miss() = err?.invoke(this) ?: (hypot(x - gx, y - gy) / unit * 100)
}
/** Lugar que se toca para responder. */
class Zone(val x: Float, val y: Float, val rx: Float, val ry: Float)
/** Barra de ajuste. */
class Dial(val name: String, val lo: Float, val hi: Float, var v: Float, val goal: Float, val unit: String = "", val dec: Int = 0)

class Marks(val mean: Float, val lines: List<String>)

/** Um exercício sorteado, pronto para fazer. Usa um só jeito de responder: traços, pontos, toques ou barras. */
class Task {
    /** Pedido próprio deste sorteio. */
    var note = ""; var show: Board.(Boolean) -> Unit = {}; val aims = ArrayList<Aim>(); val pegs = ArrayList<Peg>(); val spots = ArrayList<Zone>(); val dials = ArrayList<Dial>()
    /** Toques certos, na ordem. */
    var order = listOf<Int>(); val taps = ArrayList<Int>()
    /** Correção própria. Devolve nada quando ainda falta fazer. */
    var judge: ((List<Stroke>, (Float) -> String) -> Marks?)? = null
    /** Uma resposta perfeita, para mostrar em verde e para os testes. */
    var perfect: List<Stroke>? = null; var need = "Faça um traço primeiro."
    /** Frase viva das lições. */
    var say: (() -> String)? = null
    var presses = false; val strokes = ArrayList<Stroke>(); var got = arrayOfNulls<Stroke>(0)
    val draws get() = aims.isNotEmpty() || perfect != null

    fun tap(i: Int) { if (order.size == 1) { taps.clear(); taps.add(i) } else if (i in taps) { while (taps.size > 0) { val k = taps.removeAt(taps.size - 1); if (k == i) break } } else if (taps.size < order.size) taps.add(i) }
    val canUndo get() = if (draws) strokes.isNotEmpty() else order.size > 1 && taps.isNotEmpty()
    fun undo() { if (draws) { if (strokes.isNotEmpty()) strokes.removeAt(strokes.size - 1) } else if (taps.isNotEmpty()) taps.removeAt(taps.size - 1) }
    /** Corrige. Sem resposta suficiente, devolve nada e o motivo fica em need. */
    fun check(num: (Float) -> String): Marks? { judge?.let { return it(strokes, num) }
        fun all(e: List<Pair<String, Float>>, more: List<String> = emptyList()) = Marks(e.map { it.second }.average().toFloat(), (if (e.size == 1 && e[0].first.isEmpty()) emptyList() else e.map { "${it.first}: errou ${num(it.second)}" }) + more)
        if (aims.isNotEmpty()) { got = arrayOfNulls(aims.size); val best = FloatArray(aims.size) { .75f }; for (s in strokes) { val i = aims.indices.minByOrNull { aims[it].cost(s) }!!; val c = aims[i].cost(s); if (c < .75f && (got[i] == null || c <= best[i] + .15f)) { got[i] = s; best[i] = c } }; val f = got.count { it == null }
            // Faltou traço: não corrige ainda, para não elogiar um exercício pela metade. Se há traços de sobra mas longe, vale o erro do mais perto.
            if (f == aims.size) { need = if (strokes.isEmpty()) "Faça um traço primeiro." else "Os traços estão longe do lugar. Comece nas marcas laranja."; return null }; if (strokes.size < aims.size) { val k = aims.size - strokes.size; need = if (k == 1) "Falta 1 traço." else "Faltam $k traços."; return null }
            return all(aims.map { a -> a.name to a.err(got[aims.indexOf(a)] ?: strokes.minByOrNull { a.cost(it) }!!) }, if (f > 0) listOf(if (f == 1) "Um traço ficou longe do lugar." else "$f traços ficaram longe do lugar.") else emptyList()) }
        if (pegs.isNotEmpty()) return all(pegs.map { it.name to it.miss() })
        if (dials.isNotEmpty()) return all(dials.map { it.name to abs(it.v - it.goal) })
        if (taps.size < order.size) { need = if (order.size == 1) "Toque na sua resposta primeiro." else "Falta tocar em ${order.size - taps.size}."; return null }
        val bad = order.indices.count { order[it] != taps[it] }; return Marks(bad * 100f / order.size, listOf(if (bad == 0) "Resposta certa!" else if (order.size == 1) "Não era essa. A certa está em verde." else "$bad fora do lugar. Os números verdes mostram a ordem certa.")) }
}

/** Sorteio de um exercício numa folha de w × h, no nível 0, 1 ou 2. */
class Gen(val r: Random, val w: Float, val h: Float, val lv: Int, val d: Float = 1f) {
    val s = min(w, h); val cx = w / 2; val cy = h / 2
    fun f(a: Float, b: Float) = a + (b - a) * r.nextFloat(); fun n(a: Int, b: Int) = a + r.nextInt(b - a + 1); fun sign() = if (r.nextBoolean()) 1f else -1f
    fun <T> by(a: T, b: T, c: T) = when (lv) { 0 -> a; 1 -> b; else -> c }
    fun <T> mixed(l: List<T>) = l.toMutableList().also { it.shuffle(r) }
    /** Anda só na reta entre dois pontos. */
    fun rail(x0: Float, y0: Float, x1: Float, y1: Float): (Float, Float) -> FloatArray = { x, y -> val a = x1 - x0; val b = y1 - y0; val t = (((x - x0) * a + (y - y0) * b) / max(1e-6f, a * a + b * b)).coerceIn(0f, 1f); floatArrayOf(x0 + a * t, y0 + b * t) }
    /** Anda numa roda. */
    fun wheel(x: Float, y: Float, q: Float): (Float, Float) -> FloatArray = { u, v -> val t = atan2(v - y, u - x); floatArrayOf(x + q * cos(t), y + q * sin(t)) }
    fun inside(x0: Float, y0: Float, x1: Float, y1: Float): (Float, Float) -> FloatArray = { x, y -> floatArrayOf(x.coerceIn(x0, x1), y.coerceIn(y0, y1)) }
    fun ln(x0: Float, y0: Float, x1: Float, y1: Float) = floatArrayOf(x0, y0, x1, y1)
    fun ring(x: Float, y: Float, a: Float, b: Float, rot: Float = 0f, from: Float = 0f, to: Float = 360f, k: Int = 72) = FloatArray((k + 1) * 2) { i -> val t = (from + (to - from) * (i / 2) / k) * PI.toFloat() / 180; val q = rot * PI.toFloat() / 180; val u = a * cos(t); val v = b * sin(t); if (i % 2 == 0) x + u * cos(q) - v * sin(q) else y + u * sin(q) + v * cos(q) }
    /** Curva macia que passa pelos pontos. */
    fun smooth(p: FloatArray, close: Boolean = false, k: Int = 12): FloatArray { val n = p.size / 2; val o = ArrayList<Float>(); fun g(i: Int, a: Int) = p[(if (close) (i + n) % n else i.coerceIn(0, n - 1)) * 2 + a]
         val m = if (close) n else n - 1
        for (i in 0 until m) for (j in 0 until k) { val t = j / k.toFloat(); for (a in 0..1) { val p0 = g(i - 1, a); val p1 = g(i, a); val p2 = g(i + 1, a); val p3 = g(i + 2, a); o.add(.5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t)) } }
        if (close) { o.add(o[0]); o.add(o[1]) } else { o.add(p[p.size - 2]); o.add(p[p.size - 1]) }; return o.toFloatArray() }
    fun path(ideal: FloatArray, name: String) = Aim(ideal, name) { Trace.off(it.p, ideal) }
    fun slant(ideal: FloatArray, name: String) = Aim(ideal, name) { Trace.turn(Trace.angle(it.p), Trace.angle(ideal)) }
    fun task(f: Task.() -> Unit) = Task().apply(f)
}

/** Um exercício: textos, medida e sorteio. good = erro que já é muito bom. id vai para o registro: não renomear. */
class Exer(val id: String, val label: String, val short: String, val ask: String, val tip: String, val icon: String, val unit: String, val good: Float, val make: Gen.() -> Task) {
    /** Respostas de tocar: o resultado é certo ou errado. */
    val picks get() = unit == PICK
    fun num(v: Float) = "%.1f".format(java.util.Locale("pt", "BR"), v) + unit
    companion object { const val PICK = " % errado"; val LEVELS = listOf("Fácil", "Médio", "Difícil") }
}
/** Uma lição curta, com figura que se mexe. */
class Page(val name: String, val short: String, val text: String, val play: String, val slip: String, val steps: List<String> = emptyList(), val ideas: List<Idea> = emptyList(), val group: String = "", val make: Gen.() -> Task)
/** Exercício para fazer no papel, sem correção automática. min = minutos sugeridos; 0 = sem limite. */
class Idea(val name: String, val min: Int, val text: String)
class Link(val name: String, val by: String, val url: String)
class Mod(val ex: Ex, val id: String, val short: String, val icon: String, val pages: List<Page>, val groups: List<Pair<String, List<Exer>>>, val links: List<Link>) { val all get() = groups.flatMap { it.second } }

/** Resultados guardados: os últimos erros de cada exercício e nível, do mais antigo ao mais novo. */
object Record {
    const val KEEP = 20
    fun add(old: String?, v: Float) = (read(old) + v).takeLast(KEEP).joinToString(" ") { "%.2f".format(java.util.Locale.ROOT, it) }
    fun read(s: String?) = s?.split(' ')?.mapNotNull { it.toFloatOrNull() }?.filter { it.isFinite() } ?: emptyList()
    /** Sugestão de nível: sobe depois de três resultados bons seguidos, desce depois de três ruins. */
    fun next(l: List<Float>, good: Float, lv: Int): Int { val t = l.takeLast(3); return if (t.size < 3) lv else if (t.all { it <= good } && lv < 2) lv + 1 else if (t.all { it > good * 3 } && lv > 0) lv - 1 else lv }
    /** Dias seguidos de treino até hoje. day = número do dia. */
    fun streak(days: Set<Long>, today: Long): Int { var k = if (today in days) today else today - 1; var n = 0; while (k in days) { n++; k-- }; return n }
}
