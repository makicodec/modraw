package app.nanquim.engine

import kotlin.math.*

enum class Kind(val label: String) { PAINT("Pintura"), VECTOR("Vetorial"), FILL("Preenchimento"), ADJUST("Ajuste"), GROUP("Pasta") }

enum class Adjust(val label: String, val names: List<String>, val min: List<Int>, val max: List<Int>, val def: List<Int>) {
    BC("Brilho/Contraste", listOf("Brilho", "Contraste"), listOf(-100, -100), listOf(100, 100), listOf(0, 0)),
    HSL("Matiz/Saturação/Luminosidade", listOf("Matiz", "Saturação", "Luminosidade"), listOf(-180, -100, -100), listOf(180, 100, 100), listOf(0, 0, 0)),
    LEVELS("Níveis", listOf("Entrada preta", "Gama %", "Entrada branca"), listOf(0, 10, 1), listOf(254, 400, 255), listOf(0, 100, 255)),
    CURVE("Curva de tons", listOf("Sombras", "Meios-tons", "Realces"), listOf(-100, -100, -100), listOf(100, 100, 100), listOf(0, 0, 0)),
    BALANCE("Balanço de cor", listOf("Ciano–Vermelho", "Magenta–Verde", "Amarelo–Azul"), listOf(-100, -100, -100), listOf(100, 100, 100), listOf(0, 0, 0)),
    INVERT("Inverter", listOf(), listOf(), listOf(), listOf()),
    POSTER("Posterizar", listOf("Níveis"), listOf(2), listOf(20), listOf(5)),
    THRESH("Binarizar", listOf("Limiar"), listOf(1), listOf(255), listOf(128)),
    GRAY("Tons de cinza", listOf("Intensidade"), listOf(0), listOf(100), listOf(100)),
    TEMP("Temperatura", listOf("Temperatura", "Tonalidade"), listOf(-100, -100), listOf(100, 100), listOf(0, 0)),
    GRADMAP("Mapa de gradiente", listOf("Matiz escuro", "Matiz claro", "Saturação"), listOf(0, 0, 0), listOf(360, 360, 100), listOf(240, 40, 60));

    /** Função por pixel (rgb não pré-multiplicado). */
    fun fn(p: IntArray): (Int) -> Int {
        fun lut(f: (Int) -> Int): (Int) -> Int { val t = IntArray(256) { c8(f(it)) }; return { c -> (c and -0x1000000) or (t[c shr 16 and 255] shl 16) or (t[c shr 8 and 255] shl 8) or t[c and 255] } }
        fun lut3(f: (Int, Int) -> Int): (Int) -> Int { val t = Array(3) { k -> IntArray(256) { c8(f(k, it)) } }; return { c -> (c and -0x1000000) or (t[0][c shr 16 and 255] shl 16) or (t[1][c shr 8 and 255] shl 8) or t[2][c and 255] } }
        return when (this) {
            BC -> { val k = if (p[1] >= 0) 1f + p[1] / 100f * 3f else 1f + p[1] / 100f; lut { ((it - 128) * k + 128 + p[0] * 1.6f).roundToInt() } }
            LEVELS -> { val lo = p[0]; val hi = maxOf(lo + 1, p[2]); val g = 100f / p[1]; lut { (((it - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f).pow(g) * 255).roundToInt() } }
            CURVE -> lut { val x = it / 255f; val s = (1 - x) * (1 - x) * x * 4; val m = x * (1 - x) * 4; val h = x * x * (1 - x) * 4; ((x + (p[0] * s * .5f + p[1] * m * .3f + p[2] * h * .5f) / 100f) * 255).roundToInt() }
            BALANCE -> lut3 { k, v -> val m = 1f - abs(v - 128) / 170f; (v + p[k] * m).roundToInt() }
            TEMP -> lut3 { k, v -> v + when (k) { 0 -> p[0] * 2 / 5 + p[1] / 5; 1 -> -p[1] * 2 / 5; else -> -p[0] * 2 / 5 + p[1] / 5 } }
            INVERT -> { c -> c xor 0xffffff }
            POSTER -> { val n = p[0] - 1; lut { ((it * n / 255f).roundToInt() * 255f / n).roundToInt() } }
            THRESH -> { c -> (c and -0x1000000) or (if (lum(c) >= p[0]) 0xffffff else 0) }
            GRAY -> { val m = p[0] * 255 / 100; { c -> val l = lum(c); (c and -0x1000000) or (d255((c shr 16 and 255) * (255 - m) + l * m) shl 16) or (d255((c shr 8 and 255) * (255 - m) + l * m) shl 8) or d255((c and 255) * (255 - m) + l * m) } }
            HSL -> { c ->
                val h = rgb2hsv(c); var o = hsv2rgb(h[0] + p[0], (h[1] * (1 + p[1] / 100f)).coerceIn(0f, 1f), h[2])
                val l = p[2]; if (l != 0) { val t = if (l > 0) 255 else 0; val m = abs(l) * 255 / 100; o = argb(255, d255((o shr 16 and 255) * (255 - m) + t * m), d255((o shr 8 and 255) * (255 - m) + t * m), d255((o and 255) * (255 - m) + t * m)) }
                (c and -0x1000000) or (o and 0xffffff)
            }
            GRADMAP -> { val t = IntArray(256) { val v = it / 255f; hsv2rgb(p[0] + (p[1] - p[0]) * v, p[2] / 100f * (1 - abs(v - .5f) * .8f), v) and 0xffffff }; { c -> (c and -0x1000000) or t[lum(c)] } }
        }
    }
}

/** Traço vetorial: pontos já estabilizados + pincel, re-renderizável. pts = x,y,pressão,... */
class VStroke(val pts: FloatArray, val brush: Brush, val color: Int, val seed: Long, val width: Float = 1f) {
    fun with(pts: FloatArray = this.pts, color: Int = this.color, width: Float = this.width, brush: Brush = this.brush) = VStroke(pts, brush, color, seed, width)
}

class Layer(@JvmField val id: Int, @JvmField var kind: Kind, @JvmField var name: String, w: Int, h: Int) {
    @JvmField var px = Tiles(w, h)
    @JvmField var mask: Tiles? = null            // alfa = quanto ESCONDE
    @JvmField var maskOn = true
    @JvmField var visible = true
    @JvmField var opacity = 255
    @JvmField var mode = Mode.NORMAL
    @JvmField var clip = false
    @JvmField var lockAlpha = false
    @JvmField var locked = false
    @JvmField var reference = false
    @JvmField var draft = false                  // rascunho: fora da exportação
    @JvmField var tag = 0                        // cor da etiqueta
    @JvmField var tint = false                   // "cor da camada"
    @JvmField var tintA = 0xff2f6fdb.toInt(); @JvmField var tintB = -1
    @JvmField var tone = 0                       // frequência da retícula em pixels; 0 = desligada
    @JvmField var toneAngle = 45; @JvmField var toneShape = 0
    @JvmField var border = 0; @JvmField var borderColor = -1
    @JvmField var fill = -1
    @JvmField var adj = Adjust.BC; @JvmField var adjP = intArrayOf(0, 0)
    @JvmField var strokes: List<VStroke> = emptyList()
    @JvmField var children: MutableList<Layer>? = if (kind == Kind.GROUP) mutableListOf() else null
    @JvmField var open = true
    @JvmField var anim = false                   // pasta de animação: cada filho é um quadro
    @JvmField var through = false                // pasta "atravessar"

    fun copy(newId: Int = id): Layer {
        val l = Layer(newId, kind, name, 1, 1)
        l.px = px.copy(); l.mask = mask?.copy(); l.maskOn = maskOn; l.visible = visible; l.opacity = opacity; l.mode = mode; l.clip = clip
        l.lockAlpha = lockAlpha; l.locked = locked; l.reference = reference; l.draft = draft; l.tag = tag; l.tint = tint; l.tintA = tintA; l.tintB = tintB
        l.tone = tone; l.toneAngle = toneAngle; l.toneShape = toneShape; l.border = border; l.borderColor = borderColor; l.fill = fill; l.adj = adj; l.adjP = adjP.clone()
        l.strokes = strokes; l.open = open; l.anim = anim; l.through = through
        l.children = children?.map { it.copy() }?.toMutableList()
        return l
    }
}

class Snap(val w: Int, val h: Int, val root: List<Layer>, val sel: ByteArray?, val active: Int, val label: String)

class Doc(@JvmField var w: Int, @JvmField var h: Int) {
    @JvmField var root = mutableListOf<Layer>()  // índice 0 = fundo
    @JvmField var active = 0
    @JvmField var sel: ByteArray? = null         // sempre substituída, nunca alterada no lugar
    @JvmField var frame = 0
    @JvmField var onion = true
    @JvmField var fps = 8
    @JvmField var dpi = 300
    @JvmField var paper = 0                      // 0 = transparente
    private var nextId = 1

    fun newLayer(k: Kind, name: String) = Layer(nextId++, k, name, w, h)
    fun freshId() = nextId++
    fun all(): List<Layer> { val o = ArrayList<Layer>(); fun go(l: List<Layer>) { for (x in l) { o.add(x); x.children?.let { go(it) } } }; go(root); return o }
    /** Bloqueada direto ou por estar numa pasta bloqueada. */
    fun isLocked(l: Layer): Boolean { fun go(ls: List<Layer>, up: Boolean): Boolean? { for (q in ls) { val k = up || q.locked; if (q === l) return k; q.children?.let { c -> go(c, k)?.let { return it } } }; return null }; return go(root, false) ?: l.locked }
    fun find(id: Int) = all().firstOrNull { it.id == id }
    val cur: Layer? get() = find(active)
    fun parentOf(id: Int): MutableList<Layer>? { fun go(l: MutableList<Layer>): MutableList<Layer>? { for (x in l) { if (x.id == id) return l; x.children?.let { c -> go(c)?.let { return it } } }; return null }; return go(root) }
    fun groupOf(id: Int): Layer? = all().firstOrNull { g -> g.children?.any { it.id == id } == true }
    fun insertAbove(l: Layer) {
        val c = cur
        if (c != null && c.kind == Kind.GROUP && c.open) c.children!!.add(l)
        else { val p = parentOf(active) ?: root; val i = p.indexOfFirst { it.id == active }; p.add(if (i < 0) p.size else i + 1, l) }
        active = l.id
    }
    fun uniqueName(base: String): String { val names = all().map { it.name }.toSet(); var i = 1; while ("$base $i" in names) i++; return "$base $i" }

    fun snap(label: String) = Snap(w, h, root.map { it.copy() }, sel, active, label)
    fun restore(s: Snap) {
        w = s.w; h = s.h; root = s.root.map { it.copy() }.toMutableList(); sel = s.sel; active = s.active
        nextId = maxOf(nextId, (all().maxOfOrNull { it.id } ?: 0) + 1)
        if (find(active) == null) active = root.lastOrNull()?.id ?: 0
    }
    fun selAt(x: Int, y: Int): Int { val s = sel ?: return 255; return s[y * w + x].toInt() and 255 }
    fun selBounds(): IRect {
        val s = sel ?: return IRect(0, 0, w, h); val r = IRect()
        for (y in 0 until h) { var a = -1; var b = -1; for (x in 0 until w) if (s[y * w + x].toInt() != 0) { if (a < 0) a = x; b = x }; if (a >= 0) r.add(a, y, b + 1, y + 1) }
        return r
    }

    /* ----- composição ----- */
    /** exp = exportação: ignora rascunhos e papel-cebola. only != null: compõe só camadas de referência. */
    fun renderTile(tx: Int, ty: Int, exp: Boolean = false, only: ((Layer) -> Boolean)? = null, frameIdx: Int = frame): IntArray {
        val d = IntArray(TN)
        if (paper != 0 && only == null) d.fill(premul(paper))
        group(root, tx, ty, d, exp, only, frameIdx)
        return d
    }

    private fun group(ls: List<Layer>, tx: Int, ty: Int, d: IntArray, exp: Boolean, only: ((Layer) -> Boolean)?, fr: Int) {
        var i = 0
        while (i < ls.size) {
            val l = ls[i]
            var j = i + 1
            while (j < ls.size && ls[j].clip) j++
            if (l.visible && !(exp && l.draft)) {
                val clips = j > i + 1 && (i + 1 until j).any { ls[it].visible && !(exp && ls[it].draft) }
                if (l.kind == Kind.ADJUST) { adjust(l, tx, ty, d) }
                else if (l.kind == Kind.GROUP && l.through && !clips && l.opacity == 255 && l.mask == null && !l.anim) group(l.children!!, tx, ty, d, exp, only, fr)
                else {
                    val b = content(l, tx, ty, exp, only, fr)
                    if (b != null) {
                        if (clips) {
                            val al = ByteArray(TN) { (b[it] ushr 24).toByte() }
                            for (k in i + 1 until j) {
                                val c = ls[k]; if (!c.visible || (exp && c.draft)) continue
                                if (c.kind == Kind.ADJUST) { adjust(c, tx, ty, b); continue }
                                val cb = content(c, tx, ty, exp, only, fr) ?: continue
                                for (p in 0 until TN) {
                                    val a = al[p].toInt() and 255; if (a == 0 || cb[p] == 0) continue
                                    // "atop": compõe como se a base fosse opaca e reaplica o alfa dela
                                    val bs = if (a == 255) b[p] else unpremul(b[p]) or -0x1000000
                                    val r = Blend.px(c.mode, bs, scale(cb[p], c.opacity))
                                    b[p] = if (c.mode == Mode.ERASE) scale(r, a) else scale(r or -0x1000000, a)
                                }
                            }
                        }
                        Blend.buf(l.mode, d, b, l.opacity)
                    }
                }
            }
            i = j
        }
    }

    private fun adjust(l: Layer, tx: Int, ty: Int, d: IntArray) {
        val f = l.adj.fn(l.adjP); val m = if (l.maskOn) l.mask?.t?.get(ty * l.mask!!.tw + tx) else null
        var li = 0; var lo = 0; var has = false
        for (p in 0 until TN) {
            val c = d[p]; if (c == 0) continue
            val o: Int
            if (has && c == li) o = lo else { o = premul(f(unpremul(c))); li = c; lo = o; has = true }
            val k = if (m != null) d255((255 - (m[p] ushr 24)) * l.opacity) else l.opacity
            d[p] = lerpC(c, o, k)
        }
    }

    /** Conteúdo da camada com efeitos e máscara, em buffer novo (ou nulo se vazio). */
    private fun content(l: Layer, tx: Int, ty: Int, exp: Boolean, only: ((Layer) -> Boolean)?, fr: Int): IntArray? {
        val ti = ty * ((w + TS - 1) / TS) + tx
        var b: IntArray? = when (l.kind) {
            Kind.GROUP -> {
                val g = IntArray(TN); val ch = l.children!!
                if (l.anim && ch.isNotEmpty()) {
                    val n = ch.size; val k = ((fr % n) + n) % n
                    if (onion && !exp && only == null) for ((o, t) in listOf(-1 to 0xffe0483c.toInt(), 1 to 0xff3c7be0.toInt())) {
                        val q = k + o; if (q < 0 || q >= n) continue
                        val s = IntArray(TN); group(listOf(ch[q]), tx, ty, s, exp, only, fr)
                        for (p in 0 until TN) if (s[p] != 0) g[p] = over(g[p], scale(t, d255((s[p] ushr 24) * 90)))
                    }
                    group(listOf(ch[k]), tx, ty, g, exp, only, fr)
                } else group(ch, tx, ty, g, exp, only, fr)
                g
            }
            Kind.FILL -> if (only != null && !only(l)) null else IntArray(TN).also { it.fill(premul(l.fill)) }
            Kind.ADJUST -> null
            else -> if (only != null && !only(l)) null else if (l.border > 0) borderTile(l, tx, ty) else l.px.t[ti]?.clone()
        }
        if (b == null) return null
        if (l.tint) for (p in 0 until TN) { val c = b[p]; if (c == 0) continue; val a = c ushr 24; val y = lum(unpremul(c)); b[p] = scale(lerpC(l.tintA or -0x1000000, l.tintB or -0x1000000, y), a) }
        if (l.tone > 0) tone(l, b, tx, ty)
        if (l.maskOn) l.mask?.let { mk -> mk.t[ti]?.let { m -> for (p in 0 until TN) b[p] = scale(b[p], 255 - (m[p] ushr 24)) } }
        return b
    }

    private fun tone(l: Layer, b: IntArray, tx: Int, ty: Int) {
        val an = l.toneAngle * PI / 180; val ca = (cos(an) / l.tone).toFloat(); val sa = (sin(an) / l.tone).toFloat()
        for (y in 0 until TS) for (x in 0 until TS) {
            val c = b[y * TS + x]; if (c == 0) continue
            val a = c ushr 24; val dens = (255 - d255(lum(unpremul(c)) * a) - (255 - a)) / 255f   // escuro e opaco = ponto maior
            val gx = tx * TS + x + .5f; val gy = ty * TS + y + .5f
            val u = gx * ca + gy * sa; val v = -gx * sa + gy * ca
            val t = Raster.screen(u, v, l.toneShape)
            val cov = ((dens - t) * l.tone * 1.2f + .5f).coerceIn(0f, 1f)
            b[y * TS + x] = if (dens <= .003f) 0 else argb((cov * 255).toInt(), 0, 0, 0)
        }
    }

    private fun borderTile(l: Layer, tx: Int, ty: Int): IntArray? {
        val r = l.border; val s = TS + 2 * r; val a = IntArray(s * s); var any = false
        for (y in 0 until s) for (x in 0 until s) { val v = l.px.get(tx * TS + x - r, ty * TS + y - r) ushr 24; a[y * s + x] = v; if (v != 0) any = true }
        if (!any) return null
        val far = 1e6f
        // distância² vertical por coluna, depois mínimo por linha
        val dv = FloatArray(s * s) { far }
        for (x in 0 until s) {
            var k = 9999f
            for (y in 0 until s) { val v = a[y * s + x]; k = if (v > 0) minOf(k + 1, 1 - v / 255f) else k + 1; dv[y * s + x] = k }
            k = 9999f
            for (y in s - 1 downTo 0) { val v = a[y * s + x]; k = if (v > 0) minOf(k + 1, 1 - v / 255f) else k + 1; if (k < dv[y * s + x]) dv[y * s + x] = k }
        }
        val o = IntArray(TN); val src = l.px.t[ty * l.px.tw + tx]; val bc = l.borderColor or -0x1000000
        for (y in 0 until TS) for (x in 0 until TS) {
            var m = far
            for (k in -r..r) { val q = dv[(y + r) * s + x + r + k]; if (q <= r + 1) { val z = q * q + k * k; if (z < m) m = z } }
            val c = (r + .5f - sqrt(m)).coerceIn(0f, 1f)
            val under = scale(bc, (c * 255).toInt())
            o[y * TS + x] = if (src != null) over(under, src[y * TS + x]) else under
        }
        return o
    }

    fun flatten(exp: Boolean = true, frameIdx: Int = frame, only: ((Layer) -> Boolean)? = null): IntArray {
        val t = Tiles(w, h)
        Par.each(t.t.size) { i -> t.t[i] = renderTile(i % t.tw, i / t.tw, exp, only, frameIdx) }
        return t.toFlat()
    }
    fun flattenLayer(l: Layer): IntArray {
        val t = Tiles(w, h)
        val op = l.opacity; val md = l.mode; val cl = l.clip; val vis = l.visible
        l.opacity = 255; l.mode = Mode.NORMAL; l.clip = false; l.visible = true
        Par.each(t.t.size) { i -> val d = IntArray(TN); group(listOf(l), i % t.tw, i / t.tw, d, false, null, frame); t.t[i] = d }
        l.opacity = op; l.mode = md; l.clip = cl; l.visible = vis
        return t.toFlat()
    }

    fun animGroup(): Layer? = all().firstOrNull { it.anim }
}

class History(private val budget: Long) {
    private val undo = ArrayDeque<Snap>(); private val redo = ArrayDeque<Snap>()
    val canUndo get() = undo.isNotEmpty(); val canRedo get() = redo.isNotEmpty()
    fun labels() = undo.map { it.label }
    fun push(s: Snap) { undo.addLast(s); redo.clear(); trim() }
    fun undo(d: Doc): String? { val s = undo.removeLastOrNull() ?: return null; redo.addLast(d.snap(s.label)); d.restore(s); return s.label }
    fun redo(d: Doc): String? { val s = redo.removeLastOrNull() ?: return null; undo.addLast(d.snap(s.label)); d.restore(s); return s.label }
    fun clear() { undo.clear(); redo.clear() }
    /** Mantém só o que cabe na memória, contando cada bloco compartilhado uma única vez. */
    private fun trim() {
        while (undo.size > 200) undo.removeFirst()
        val seen = java.util.IdentityHashMap<Any, Boolean>(); var bytes = 0L; var keep = 0
        for (i in undo.indices.reversed()) {
            fun go(ls: List<Layer>) { for (l in ls) { for (t in listOf(l.px, l.mask)) if (t != null) for (a in t.t) if (a != null && seen.put(a, true) == null) bytes += TN * 4; l.children?.let { go(it) } } }
            go(undo[i].root); undo[i].sel?.let { if (seen.put(it, true) == null) bytes += it.size }
            if (bytes > budget && keep >= 3) break
            keep++
        }
        while (undo.size > keep) undo.removeFirst()
    }
}
