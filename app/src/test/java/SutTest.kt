import app.nanquim.engine.*
import java.io.File
import kotlin.math.*

/** Importa .sut e desenha um traço com cada um. Uso: saída, pasta com .sut, bands.raw. */
object SutTest {
    @JvmStatic fun main(a: Array<String>) {
        val dir = File(a[0]); dir.mkdirs(); Kr.dir = File(dir, "kr"); val raw = File(a[2]).readBytes()
        val fs = File(a[1]).listFiles()!!.filter { it.extension == "sut" }.sortedBy { it.name.substringBefore(' ').toIntOrNull() ?: 0 }
        for (f in fs) { val t0 = System.nanoTime(); val r = Sut.import(f.readBytes(), Kr.dir!!) { null }; val b0 = r.brushes[0]; val t1 = System.nanoTime()
            check(Brush.decode(b0.encode()).encode() == b0.encode()); val b = b0; println("${b.name}: ${r.brushes.size} ${b.encode()} notas=${r.notes} ler=${(t1 - t0) / 1000000}ms"); if (b0 === r.brushes[0] && f.name.startsWith("0")) println(File(Kr.dir, b.kr + ".txt").readText().replace('\t', '\n'))
            val t = Tiles(900, 300); if (b.reads || b.erase) { val w = Writer(t); for (i in 0 until 270000) { if (i / 900 < 150 || b.erase) w.set(i % 900, i / 900, argb(255, raw[i * 4 + 2].toInt() and 255, raw[i * 4 + 1].toInt() and 255, raw[i * 4].toInt() and 255)) } }
            val s = Stroker(Writer(t), b, argb(255, 38, 84, 160), 5, StrokeOpts()); val t2 = System.nanoTime()
            for (i in 0..110) { val q = i / 110f; s.add(70 + 760 * q, 150 + 75 * sin(2 * PI.toFloat() * q), maxOf(.01f, sin(PI.toFloat() * q)), 0f, 0f, i * 16f); if (i % 3 == 0) s.flush() }
            s.finish(); println("  traço ${(System.nanoTime() - t2) / 1000000} ms"); save(IntArray(270000) { t.get(it % 900, it / 900) }, 900, 300, File(dir, "${b.name}.png")) }
        for (x in listOf(ByteArray(0), "SQLite format 3\u0000".toByteArray() + ByteArray(5000), ByteArray(3000) { 7 })) try { Sut.import(x, Kr.dir!!) { null }; println("ERRO: aceitou lixo") } catch (e: IllegalArgumentException) { println("recusa: ${e.message}") }
    }
}
