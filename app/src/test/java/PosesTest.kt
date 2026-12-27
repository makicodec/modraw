import app.nanquim.engine.*
import java.io.File
import java.util.Random

/** Sessão de poses: sorteio sem repetição, sessões prontas, etiquetas e retomada. */
fun main() {
    var bad = 0
    fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    val all = (1..7).map { "i$it" }; var rep = true; var seg = true; val firsts = HashSet<String>()
    for (s in 0L..500L) { val o = Poses.order(all, 23, Random(s)); firsts.add(o[0]); for (k in 0 until 21 step 7) if (o.subList(k, k + 7).toSet().size != 7) rep = false; if (o.zipWithNext().any { it.first == it.second }) seg = false }
    ok("só repete depois de usar todas", rep); ok("nunca a mesma duas vezes seguidas", seg); ok("a primeira varia", firsts.size == 7); ok("pasta vazia e uma imagem só", Poses.order(listOf(), 5, Random(1)).isEmpty() && Poses.order(listOf("a"), 3, Random(1)) == listOf("a", "a", "a"))
    val p = PoseSet.starters(); ok("prontas: " + p.joinToString("; ") { it.name + " " + it.text() }, p[0].times() == List(10) { 30_000L } && p[1].times() == List(5) { 60_000L } + List(4) { 120_000L } + List(2) { 300_000L } && p[2].times() == List(5) { 60_000L } + List(2) { 300_000L } + List(2) { 600_000L })
    ok("guardar sessões prontas", PoseSet.decode(PoseSet.encode(p)).map { it.name + it.text() } == p.map { it.name + it.text() } && PoseSet.decode("lixo").size == p.size)
    val q = Poses.plan(all, p[0], true, Random(3)); ok("espelho ao acaso", q.any { it.flip } && q.any { !it.flip } && Poses.plan(all, p[0], false, Random(3)).none { it.flip })
    val dir = File(System.getProperty("java.io.tmpdir"), "poses-teste-${System.nanoTime()}").apply { mkdirs() }
    val s = Session(File(dir, "5.sessao")); s.at = 5; s.name = "Aquecimento çã"; s.rest = 5000; s.w = 10; s.h = 20; s.poses.addAll(q.map { Pose("content://a/b%20c d", it.ms, it.flip) }); s.idx = 3; s.save(); val r = Session.open(dir, "5")!!
    ok("sessão volta igual", r.name == s.name && r.idx == 3 && !r.over && r.rest == 5000L && r.poses.size == 10 && r.poses.zip(s.poses).all { it.first.uri == it.second.uri && it.first.flip == it.second.flip && it.first.ms == it.second.ms }); ok("endereço de fora é recusado", Session.open(dir, "../5") == null)
    val t = Tags(File(dir, "e.txt")); t.flip("content://x y", 0); t.flip("content://x y", 3); t.flip("content://z", 1); t.save(); val u = Tags(File(dir, "e.txt")); ok("etiquetas", u.of("content://x y") == 9 && u.pass("content://z", 2) && !u.pass("content://z", 1) && u.pass("nada", 0) && !u.pass("nada", 8))
    val a = Study(File(dir, "11")).also { it.dir.mkdirs(); it.kind = Ex.MEMORIA; it.ref.writeText("abc"); it.seal(); it.save() }; val b = Study(File(dir, "12")).also { it.dir.mkdirs(); it.open = false; it.ref.writeText("abc"); it.seal(); it.save() }; ok("mesma imagem, mesma marca", a.group == b.group && a.group in Studies.hidden(Studies.list(dir))); a.open = false; a.save(); ok("ao terminar, a referência volta", Studies.hidden(Studies.list(dir)).isEmpty())
    dir.deleteRecursively(); println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
