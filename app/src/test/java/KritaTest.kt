import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

/** Refaz o traço de referência com cada preset do Krita. Uso: pasta de saída, bands.raw, filtro opcional. */
fun main(a: Array<String>) {
    val dir = File(a[0]); dir.mkdirs(); val raw = File(a[1]).readBytes(); var slow = ArrayList<Pair<Long, String>>()
    val only = a.getOrNull(2)?.split(';')
    for (n in Kr.names) {
        if (only != null && only.none { n.startsWith(it) }) continue
        val b = Presets.krita(n); val p = b.krita!!; val t = Tiles(900, 300)
        if (b.reads || n[0] == 'a' || n[0] == 'l') { val w = Writer(t); for (i in 0 until 270000) { val A = raw[i * 4 + 3].toInt() and 255; w.set(i % 900, i / 900, scale(argb(255, raw[i * 4 + 2].toInt() and 255, raw[i * 4 + 1].toInt() and 255, raw[i * 4].toInt() and 255), A)) } }
        val s = Stroker(Writer(t), b, argb(255, 38, 84, 160), 5, StrokeOpts(cloneDx = -60, cloneDy = 40, cloneSrc = t.copy())); val t0 = System.nanoTime()
        for (i in 0..110) { val q = i / 110f; s.add(70 + 760 * q, 150 + 75 * sin(2 * PI.toFloat() * q), maxOf(.01f, sin(PI.toFloat() * q)), 0f, 0f, i * 16f); if (i % 3 == 0) s.flush() }
        s.finish(); slow.add((System.nanoTime() - t0) / 1000000 to n)
        save(IntArray(270000) { t.get(it % 900, it / 900) }, 900, 300, File(dir, "$n.png"))
    }
    println("tempos (ms, traço de 660 ms): " + slow.sortedByDescending { it.first }.take(25).joinToString { "${it.second}=${it.first}" })
}
