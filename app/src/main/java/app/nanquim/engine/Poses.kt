package app.nanquim.engine

import java.io.File
import java.util.Properties
import java.util.Random

/** Uma pose da sessão: qual imagem, por quanto tempo e se aparece espelhada. */
class Pose(var uri: String, val ms: Long, val flip: Boolean)

/** Sessão pronta: quantas poses de cada tempo, sempre das mais curtas para as mais longas. */
class PoseSet(var name: String, val n: IntArray = IntArray(TIMES.size)) {
    val count get() = n.sum(); val total get() = n.indices.sumOf { n[it] * TIMES[it] }
    fun times() = n.indices.flatMap { i -> List(n[i]) { TIMES[i] } }
    fun text() = n.indices.filter { n[it] > 0 }.joinToString(", ") { "${n[it]} × ${Studies.dur(TIMES[it])}" }.ifEmpty { "Sem poses" }
    companion object {
        val TIMES = longArrayOf(30_000, 60_000, 120_000, 300_000, 600_000)
        fun starters() = arrayListOf(PoseSet("Aquecimento", intArrayOf(10, 0, 0, 0, 0)), PoseSet("Equilibrada", intArrayOf(0, 5, 4, 2, 0)), PoseSet("Longa", intArrayOf(0, 5, 0, 2, 2)),
            PoseSet("Gesto rápido", intArrayOf(20, 0, 0, 0, 0)), PoseSet("Mãos e pés", intArrayOf(0, 10, 5, 0, 0)), PoseSet("Degraus", intArrayOf(4, 3, 2, 1, 1)), PoseSet("Aula de uma hora", intArrayOf(10, 5, 5, 4, 2)), PoseSet("Luz com calma", intArrayOf(0, 0, 0, 0, 2)))
        fun encode(l: List<PoseSet>) = l.joinToString("\n") { it.n.joinToString(" ") + "\t" + it.name.replace('\n', ' ').replace('\t', ' ') }
        fun decode(s: String?): ArrayList<PoseSet> { val o = ArrayList<PoseSet>(); s?.split('\n')?.forEach { l -> val p = l.split('\t', limit = 2); val v = p[0].split(' ').mapNotNull { it.toIntOrNull() }; if (p.size == 2 && v.size == TIMES.size) o.add(PoseSet(p[1], IntArray(v.size) { v[it].coerceIn(0, 50) })) }; return if (o.isEmpty()) starters() else o }
    }
}

object Poses {
    val TAGS = listOf("Gesto", "Mãos", "Pés", "Rosto", "Corpo inteiro", "Drapeado")
    /** Ordem ao acaso. Uma imagem só volta depois que todas as outras apareceram, e nunca duas vezes seguidas se houver outra. */
    fun order(all: List<String>, n: Int, r: Random): List<String> { val o = ArrayList<String>(); if (all.isEmpty()) return o; var bag = ArrayList<String>(); while (o.size < n) { if (bag.isEmpty()) { bag = ArrayList(all); bag.shuffle(r); if (bag.size > 1 && bag.last() == o.lastOrNull()) { val k = r.nextInt(bag.size - 1); val t = bag[k]; bag[k] = bag.last(); bag[bag.size - 1] = t } }; o.add(bag.removeAt(bag.size - 1)) }; return o }
    fun plan(all: List<String>, s: PoseSet, mirror: Boolean, r: Random): List<Pose> { val t = s.times(); return order(all, t.size, r).mapIndexed { i, u -> Pose(u, t[i], mirror && r.nextBoolean()) } }
}

/** Etiquetas das imagens. A chave é o endereço da imagem; os arquivos da pessoa não são alterados. */
class Tags(private val f: File) {
    private val m = HashMap<String, Int>()
    init { try { f.forEachLine { l -> val i = l.indexOf(' '); if (i > 0) l.take(i).toIntOrNull()?.let { m[l.drop(i + 1)] = it } } } catch (e: java.io.IOException) { } }
    fun of(k: String) = m[k] ?: 0
    fun flip(k: String, t: Int) { val v = of(k) xor (1 shl t); if (v == 0) m.remove(k) else m[k] = v }
    /** Sem etiqueta escolhida entram todas; com várias, entra quem tiver qualquer uma. */
    fun pass(k: String, want: Int) = want == 0 || of(k) and want != 0
    fun save() { f.parentFile?.mkdirs(); val t = File(f.path + ".tmp"); t.bufferedWriter().use { w -> for ((k, v) in m) w.write("$v $k\n") }; if (!t.renameTo(f)) { f.delete(); t.renameTo(f) } }
}

/** Sessão em andamento ou terminada. Gravada a cada troca de pose, para continuar de onde parou. */
class Session(val file: File) {
    val id get() = file.name.removeSuffix(".sessao")
    var at = 0L; var name = ""; var rest = 0L; var w = 2048; var h = 2048; var idx = 0; var over = false; val poses = ArrayList<Pose>()
    @Synchronized fun save() { file.parentFile?.mkdirs(); val p = Properties(); p["data"] = "$at"; p["nome"] = name; p["pausa"] = "$rest"; p["w"] = "$w"; p["h"] = "$h"; p["pose"] = "$idx"; p["fim"] = "$over"; poses.forEachIndexed { i, q -> p["p.$i"] = "${q.ms} ${if (q.flip) 1 else 0} ${q.uri}" }
        val t = File(file.path + ".tmp"); t.writer(Charsets.UTF_8).use { p.store(it, null) }; if (!t.renameTo(file)) { file.delete(); t.renameTo(file) } }
    fun load(): Boolean { val p = Properties(); try { file.reader(Charsets.UTF_8).use { p.load(it) } } catch (e: Exception) { return false }; at = p.getProperty("data")?.toLongOrNull() ?: return false; name = p.getProperty("nome") ?: ""; rest = p.getProperty("pausa")?.toLongOrNull() ?: 0; w = p.getProperty("w")?.toIntOrNull() ?: 2048; h = p.getProperty("h")?.toIntOrNull() ?: 2048; idx = p.getProperty("pose")?.toIntOrNull() ?: 0; over = p.getProperty("fim") == "true"
        poses.clear(); while (true) { val q = (p.getProperty("p.${poses.size}") ?: break).split(' ', limit = 3); if (q.size < 3) break; poses.add(Pose(q[2], q[0].toLongOrNull() ?: 60_000, q[1] == "1")) }; return poses.isNotEmpty() }
    /** Os desenhos desta sessão, na ordem. */
    fun studies(l: List<Study>) = l.filter { it.more["sessao"] == id }.sortedBy { it.pose }
    companion object {
        fun open(root: File, id: String?): Session? = id?.let { Session(File(root, "$it.sessao")).takeIf { s -> s.file.parentFile == root && s.load() } }
        fun list(root: File): List<Session> = (root.listFiles { f -> f.name.endsWith(".sessao") } ?: arrayOf()).mapNotNull { f -> Session(f).takeIf { it.load() } }.sortedByDescending { it.at }
    }
}
val Study.pose get() = more["ordem"]?.toIntOrNull() ?: 0
