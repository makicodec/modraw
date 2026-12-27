package app.nanquim.engine

import java.io.File
import java.util.Properties

/** Exercícios do menu Estudo. O nome da constante vai para o arquivo: não renomear. */
enum class Ex(val label: String) { LIVRE("Estudo livre"), COMPARAR("Comparação com a referência"), VALORES("Checagem de valores"), POSES("Sessão de poses"), MEMORIA("Desenho de memória"), MODELO("Modelo 3D"), PERSPECTIVA("Perspectiva"),
    TRACO("Traço"), MEDIDA("Olho e medida"), LUZ("Luz e sombra"), COR("Cor"), FIGURA("Rosto e corpo"), COMPOSICAO("Composição"), ESTILO("Estilos de arte") }

/**
 * Cronômetro por blocos. Recebe a hora de fora (ms de um relógio que só anda para a frente), então não depende da tela estar acesa nem de quantas vezes é consultado.
 * plan = duração de cada bloco; 0 = sem limite, só conta para cima.
 */
class Clock(val plan: LongArray) {
    enum class Ev { NADA, FALTA_POUCO, BLOCO, FIM }
    var idx = 0; private set; var over = false; private set
    private var done = 0L; private var acc = 0L; private var since = -1L; private var warned = false
    val paused get() = since < 0 && !over
    val limit get() = plan[idx] > 0
    private fun used(now: Long) = acc + if (since >= 0) maxOf(0L, now - since) else 0L
    fun left(now: Long) = if (over) 0L else maxOf(0L, plan[idx] - used(now))
    /** O número na tela: o que falta, ou o que passou quando não há limite. */
    fun shown(now: Long) = if (limit) left(now) else used(now)
    /** Tempo de trabalho somado, sem as pausas. */
    fun worked(now: Long) = done + if (over) 0L else used(now)
    fun resume(now: Long) { if (since < 0 && !over) since = now }
    fun pause(now: Long) { if (since >= 0) { acc = used(now); since = -1 } }
    private fun next(at: Long, spent: Long): Ev { done += spent; acc = 0; warned = false; val run = since >= 0
        if (idx == plan.size - 1) { over = true; since = -1; return Ev.FIM }; idx++; since = if (run) at else -1; return Ev.BLOCO }
    /** Vai para o próximo bloco; no último, encerra. */
    fun skip(now: Long): Ev = if (over) Ev.NADA else next(now, used(now))
    /** Chamar de tempos em tempos. Se o app ficou parado, atravessa vários blocos sem perder a conta. */
    fun tick(now: Long): Ev { var r = Ev.NADA; while (!over && since >= 0 && limit && used(now) >= plan[idx]) r = next(since + plan[idx] - acc, plan[idx])
        if (r == Ev.NADA && !over && since >= 0 && limit && !warned && plan[idx] >= 30_000 && left(now) <= 10_000) { warned = true; return Ev.FALTA_POUCO }; return r }
}

/** Um estudo guardado: uma pasta com o desenho, a referência e estes dados. */
class Study(val dir: File) {
    var at = 0L; var kind = Ex.LIVRE; var ms = 0L; var title = ""; var refName = ""
    /** Verdadeiro até a pessoa terminar: serve para retomar um estudo interrompido. */
    var open = true
    /** Dados próprios de cada exercício, como o número de dicas. */
    val more = java.util.TreeMap<String, String>()
    val art = File(dir, "desenho.nqm"); val thumb = File(dir, "desenho.png"); val final = File(dir, "final.png"); val ref = File(dir, "referencia.jpg")
    private val data = File(dir, "dados.txt")

    /** Grava ao lado e troca no fim: se o app fechar no meio, o registro anterior continua valendo. */
    @Synchronized fun save() { dir.mkdirs(); val p = Properties(); p["data"] = at.toString(); p["tipo"] = kind.name; p["ms"] = ms.toString(); p["titulo"] = title; p["referencia"] = refName; p["aberto"] = open.toString(); for ((k, v) in more) p["x.$k"] = v
        val t = File(dir, "dados.tmp"); t.writer(Charsets.UTF_8).use { p.store(it, null) }; if (!t.renameTo(data)) { data.delete(); t.renameTo(data) } }
    fun load(): Boolean { val p = Properties(); val ok = try { data.reader(Charsets.UTF_8).use { p.load(it) }; p.getProperty("data") != null } catch (e: Exception) { false }
        // sem os dados mas com o desenho: o estudo aparece mesmo assim
        if (!ok) { if (!art.exists() && !final.exists()) return false; at = dir.name.toLongOrNull() ?: dir.lastModified(); title = "Estudo"; return true }
        at = p.getProperty("data").toLongOrNull() ?: 0; kind = Ex.values().firstOrNull { it.name == p.getProperty("tipo") } ?: Ex.LIVRE; ms = p.getProperty("ms")?.toLongOrNull() ?: 0; title = p.getProperty("titulo") ?: ""; refName = p.getProperty("referencia") ?: ""; open = p.getProperty("aberto") == "true"
        for (k in p.stringPropertyNames()) if (k.startsWith("x.")) more[k.drop(2)] = p.getProperty(k); return true }
    fun delete() = dir.deleteRecursively()
    /** Marca que liga estudos feitos com a mesma imagem. */
    val group get() = more["grupo"]
    fun seal() { if (ref.exists()) { val c = java.util.zip.CRC32(); c.update(ref.readBytes()); more["grupo"] = "%08x%x".format(c.value, ref.length()) } else more.remove("grupo") }
}

object Studies {
    fun create(root: File, kind: Ex, now: Long): Study { var n = now; while (!File(root, "$n").mkdirs()) { if (!File(root, "$n").exists()) throw java.io.IOException("não consegui criar a pasta do estudo"); n++ }; return Study(File(root, "$n")).also { it.at = now; it.kind = kind } }
    fun open(root: File, id: String): Study? = File(root, id).takeIf { it.isDirectory && it.parentFile == root }?.let { d -> Study(d).takeIf { it.load() } }
    fun list(root: File): List<Study> = (root.listFiles { f -> f.isDirectory } ?: arrayOf()).mapNotNull { d -> Study(d).takeIf { it.load() } }.sortedByDescending { it.at }
    /** Imagens que não podem aparecer: há um desenho de memória em andamento com elas. */
    fun hidden(l: List<Study>): Set<String> = l.filter { it.kind == Ex.MEMORIA && it.open }.mapNotNull { it.group }.toSet()
    fun clock(ms: Long, up: Boolean): String { val s = if (up) (ms + 999) / 1000 else ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
    fun dur(ms: Long): String { val s = ms / 1000; return when { s < 60 -> "$s s"; s < 3600 -> "${s / 60} min" + if (s % 60 > 0) " ${s % 60} s" else ""; else -> "${s / 3600} h" + if (s / 60 % 60 > 0) " ${s / 60 % 60} min" else "" } }
}
