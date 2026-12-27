package app.nanquim.engine

/** Um botão da caneta: função, modo (0 automático, 1 clique alterna, 2 só enquanto segura) e sinais que o identificam. */
class PenKey(var action: String, var mode: Int, var signals: Set<String>)

/**
 * Botões da caneta, sem depender do Android (dá para testar no computador).
 * Sinais: B1/B2 = botões do corpo, E = a caneta se anunciou como borracha, K… = o botão chegou como tecla.
 * No modo automático um clique alterna a ferramenta (outro clique volta) e segurar usa só enquanto estiver apertado.
 */
class PenKeys(private val host: Host) {
    interface Host { fun state(): Any; fun restore(s: Any); fun matches(a: String): Boolean; fun apply(a: String); fun home(): String; fun once(a: String) }
    val keys = arrayOf(PenKey(ERASER, 0, setOf()), PenKey("t:pick", 0, setOf()), PenKey(ERASER, 2, setOf()))
    private val down = BooleanArray(3); private val at = LongArray(3); private val used = BooleanArray(3); private val off = BooleanArray(3); private val home = arrayOfNulls<Any>(3)
    private var motion = setOf<String>(); private val held = HashSet<String>(); private val queue = ArrayList<() -> Unit>()
    init { defaults() }
    fun defaults() { set(0, ERASER, 0, setOf("B1", "K308")); set(1, "t:pick", 0, setOf("B2", "K309", "K310")); set(2, ERASER, 2, setOf("E", "K311")) }
    private fun set(i: Int, a: String, m: Int, s: Set<String>) { keys[i].action = a; keys[i].mode = m; keys[i].signals = s }
    fun has(s: String) = keys.any { s in it.signals }
    fun isDown(i: Int) = down[i]
    fun holding(a: String) = keys.indices.any { down[it] && keys[it].action == a }
    /** Ensina: o sinal passa a ser só deste botão. */
    fun learn(i: Int, s: String) { for (k in keys) k.signals = k.signals - s; keys[i].signals = keys[i].signals + s }

    fun motion(s: Set<String>, t: Long, busy: Boolean) { if (s == motion) { if (!busy) flush(); return }; motion = s; refresh(t, busy) }
    fun key(s: String, on: Boolean, t: Long, busy: Boolean) { if (on) held.add(s) else held.remove(s); refresh(t, busy) }
    /** Um traço começou: quem estiver apertado passa a valer como "segurando". */
    fun stroke() { for (i in keys.indices) if (down[i]) used[i] = true }
    /** O traço terminou: aplica o que foi apertado no meio dele. */
    fun flush() { while (queue.isNotEmpty()) queue.removeAt(0)() }
    fun reset(t: Long) { motion = setOf(); held.clear(); refresh(t, false) }
    private fun refresh(t: Long, busy: Boolean) {
        if (!busy) flush()
        for (i in keys.indices) { val n = keys[i].signals.any { it in motion || it in held }; if (n == down[i]) continue; down[i] = n; val f = { if (n) press(i, t) else release(i, t) }; if (busy) queue.add(f) else f() }
    }
    private fun lasting(a: String) = a.startsWith("t:") || a.startsWith("b:") || a == ERASE_WITH
    private fun press(i: Int, t: Long) {
        val k = keys[i]; at[i] = t; used[i] = false; off[i] = false
        if (!lasting(k.action)) { if (k.action != NONE && k.action != SIZE) host.once(k.action); return }
        if (host.matches(k.action)) { off[i] = true; if (k.mode != 2) back(i) } else { home[i] = host.state(); host.apply(k.action) }
    }
    private fun back(i: Int) { val h = home[i]; home[i] = null; if (h != null) host.restore(h) else host.apply(host.home()) }
    private fun release(i: Int, t: Long) { val k = keys[i]; if (!lasting(k.action) || off[i] || k.mode == 1) return; if ((k.mode == 2 || used[i] || t - at[i] > HOLD) && host.matches(k.action)) back(i) }
    fun encode() = keys.joinToString("\n") { it.action + "\t" + it.mode + "\t" + it.signals.joinToString("\u0001") }
    fun decode(s: String) { s.split('\n').take(3).forEachIndexed { i, l -> val q = l.split('\t'); if (q.size == 3) set(i, q[0], q[1].toIntOrNull()?.coerceIn(0, 2) ?: 0, q[2].split('\u0001').filter { it.isNotEmpty() }.toSet()) } }
    companion object { const val ERASER = "t:Borracha"; const val ERASE_WITH = "erase"; const val NONE = "none"; const val SIZE = "size"; const val HOLD = 500L }
}
