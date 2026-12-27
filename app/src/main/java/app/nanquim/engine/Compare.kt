package app.nanquim.engine

import kotlin.math.*

/** O mesmo lugar marcado nas duas imagens, cada um na medida da sua própria imagem. */
class Mark(var name: String, var dx: Double, var dy: Double, var rx: Double, var ry: Double)
/** Diferença entre dois pontos: pct = quanto a distância no desenho passa da referência; deg = giro da linha, positivo no sentido horário. */
class Diff(val a: Mark, val b: Mark, val pct: Double, val deg: Double) {
    /** Um desvio de 1° desloca a ponta da linha em 1,75% do comprimento: assim as duas medidas entram na mesma escala. */
    val size get() = maxOf(abs(pct), abs(deg) * 1.75)
    val big get() = abs(pct) >= Compare.PCT || abs(deg) >= Compare.DEG
    /** Frases diretas, uma para a distância e outra para o ângulo, só do que passa do limite. */
    fun text(): List<String> { val o = ArrayList<String>(); val n = low(a.name); val m = low(b.name)
        if (abs(pct) >= Compare.PCT) o.add("Distância entre $n e $m ${num(abs(pct))}% ${if (pct > 0) "maior" else "menor"} que na referência")
        if (abs(deg) >= Compare.DEG) o.add("Linha entre $n e $m girada ${num(abs(deg))}° no sentido ${if (deg > 0) "horário" else "anti-horário"}"); return o }
    private fun low(s: String) = s.replaceFirstChar { it.lowercase() }
    companion object { fun num(v: Double) = v.roundToInt().toString() }
}

/** Comparação do desenho com a referência. A referência se move, gira e muda de tamanho, sempre em proporção; o desenho fica parado. */
class Compare(val dw: Int, val dh: Int, val rw: Int, val rh: Int) {
    /** Centro da referência em relação ao centro do desenho, em pontos do desenho; giro em graus. */
    var tx = 0.0; var ty = 0.0; var rot = 0.0; var scale = 1.0; var flip = false
    val marks = ArrayList<Mark>()
    init { reset() }
    fun reset() { tx = 0.0; ty = 0.0; rot = 0.0; flip = false; scale = minOf(dw / rw.toDouble(), dh / rh.toDouble()) }
    /** Ponto da referência levado para o desenho. */
    fun map(x: Double, y: Double): DoubleArray { val u = (x - rw / 2.0) * (if (flip) -scale else scale); val v = (y - rh / 2.0) * scale; val a = Math.toRadians(rot); return doubleArrayOf(u * cos(a) - v * sin(a) + dw / 2.0 + tx, u * sin(a) + v * cos(a) + dh / 2.0 + ty) }
    fun move(x: Double, y: Double) { tx += x; ty += y }
    /** Gira e muda o tamanho em volta de um ponto do desenho. */
    fun turn(d: Double, k: Double, x: Double = dw / 2.0 + tx, y: Double = dh / 2.0 + ty) { val n = (scale * k).coerceIn(.005, 200.0); val q = n / scale; scale = n; rot = wrap(rot + d); val a = Math.toRadians(d); val u = dw / 2.0 + tx - x; val v = dh / 2.0 + ty - y; tx = x + (u * cos(a) - v * sin(a)) * q - dw / 2.0; ty = y + (u * sin(a) + v * cos(a)) * q - dh / 2.0 }
    /** Melhor encaixe pelos pontos marcados (mínimos quadrados), sem deformar. Precisa de dois pontos separados. */
    fun fit(): Boolean {
        if (marks.size < 2) return false
        val s = if (flip) -1.0 else 1.0; val n = marks.size; val px = marks.sumOf { (it.rx - rw / 2.0) * s } / n; val py = marks.sumOf { it.ry - rh / 2.0 } / n; val qx = marks.sumOf { it.dx - dw / 2.0 } / n; val qy = marks.sumOf { it.dy - dh / 2.0 } / n
        var a = 0.0; var b = 0.0; var z = 0.0; for (m in marks) { val u = (m.rx - rw / 2.0) * s - px; val v = m.ry - rh / 2.0 - py; val x = m.dx - dw / 2.0 - qx; val y = m.dy - dh / 2.0 - qy; a += u * x + v * y; b += u * y - v * x; z += u * u + v * v }
        val k = hypot(a, b) / z; if (z < 1 || k.isNaN() || k < .005) return false
        scale = k; val t = atan2(b, a); rot = wrap(Math.toDegrees(t)); tx = qx - k * (px * cos(t) - py * sin(t)); ty = qy - k * (px * sin(t) + py * cos(t)); return true
    }
    /** Todos os pares, da maior diferença para a menor. */
    fun diffs(): List<Diff> { val o = ArrayList<Diff>(); for (i in marks.indices) for (j in i + 1 until marks.size) { val a = marks[i]; val b = marks[j]; val p = map(a.rx, a.ry); val q = map(b.rx, b.ry); val r = hypot(q[0] - p[0], q[1] - p[1]); val d = hypot(b.dx - a.dx, b.dy - a.dy); if (r < 2 || d < 2) continue     // perto demais para medir
            o.add(Diff(a, b, (d / r - 1) * 100, wrap(Math.toDegrees(atan2(b.dy - a.dy, b.dx - a.dx) - atan2(q[1] - p[1], q[0] - p[0]))))) }; return o.sortedByDescending { it.size } }

    fun write(m: MutableMap<String, String>) { m["encaixe"] = listOf(tx, ty, rot, scale, if (flip) 1.0 else 0.0).joinToString(" "); m["pontos"] = marks.joinToString("\n") { "${it.dx} ${it.dy} ${it.rx} ${it.ry} ${it.name.replace('\n', ' ')}" } }
    fun read(m: Map<String, String>) { m["encaixe"]?.split(' ')?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 5 && it.all { v -> v.isFinite() } && it[3] > 0 }?.let { tx = it[0]; ty = it[1]; rot = it[2]; scale = it[3]; flip = it[4] > 0 }
        marks.clear(); m["pontos"]?.split('\n')?.forEach { l -> val p = l.split(' ', limit = 5); val n = p.take(4).mapNotNull { it.toDoubleOrNull() }; if (p.size == 5 && n.size == 4) marks.add(Mark(p[4], n[0], n[1], n[2], n[3])) } }
    companion object {
        /** Abaixo disto a diferença se confunde com a precisão do toque. */
        const val PCT = 3.0; const val DEG = 2.0
        fun wrap(d: Double): Double { var v = d % 360; if (v > 180) v -= 360; if (v <= -180) v += 360; return v }
    }
}
