package app.nanquim.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.R
import app.nanquim.engine.*
import java.time.LocalDate

/** O que a pessoa já treinou: resultados por exercício e nível, dias seguidos, treino do dia e lições vistas. */
object Past {
    fun prefs(x: Context) = x.getSharedPreferences("treino", 0); fun today() = LocalDate.now().toEpochDay()
    fun level(x: Context, e: Exer) = prefs(x).getInt("nivel.${e.id}", 0).coerceIn(0, 2)
    fun setLevel(x: Context, e: Exer, v: Int) = prefs(x).edit().putInt("nivel.${e.id}", v).apply()
    fun of(x: Context, e: Exer, lv: Int = level(x, e)) = Record.read(prefs(x).getString("r.${e.id}.$lv", null))
    private fun days(x: Context) = prefs(x).getStringSet("dias", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()
    fun streak(x: Context) = Record.streak(days(x), today())
    /** Guarda um resultado e marca o dia. Só os últimos 400 dias ficam. */
    fun add(x: Context, e: Exer, lv: Int, v: Float) { val p = prefs(x); val d = days(x) + today(); p.edit().putString("r.${e.id}.$lv", Record.add(p.getString("r.${e.id}.$lv", null), v)).putStringSet("dias", d.filter { it > today() - 400 }.map { "$it" }.toSet()).apply() }
    fun seen(x: Context): Set<String> = prefs(x).getStringSet("vistas", emptySet())!!
    fun see(x: Context, k: String) { val s = seen(x); if (k !in s) prefs(x).edit().putStringSet("vistas", s + k).apply() }
    fun dayDone(x: Context, day: Long): Set<Int> { val p = prefs(x); return if (p.getLong("diaN", -1) != day) emptySet() else p.getString("diaOk", "")!!.split(' ').mapNotNull { it.toIntOrNull() }.toSet() }
    fun dayMark(x: Context, day: Long, i: Int) = prefs(x).edit().putLong("diaN", day).putString("diaOk", (dayDone(x, day) + i).joinToString(" ")).apply()
    /** Resumo do nível atual, ou nada se nunca foi feito. */
    fun line(x: Context, e: Exer): String? { val lv = level(x, e); val l = of(x, e, lv).takeLast(10); if (l.isEmpty()) return null; return Exer.LEVELS[lv] + ": " + if (e.picks) "${l.count { it == 0f }} de ${l.size} certas" else "erro médio ${e.num(l.average().toFloat())} em ${l.size} ${if (l.size == 1) "vez" else "vezes"}" }
}

/** Módulos com lições e exercícios corrigidos, e o treino do dia. Não toca em nenhum desenho. */
class TrainActivity : StudyPage() {
    /** "" = lista do módulo, "D" = treino do dia, "L2" = lição, "Ereta" = exercício, "H2" = exercício do treino do dia. */
    private var at = ""; private var home = ""; private var seed = 0L; private var view: TrainView? = null; private var style = 0; private var counted = false; private val run = ArrayList<Float>(); private var series = false; private var up = 0
    private val mod by lazy { Trainer.of(intent.getStringExtra("mod")) ?: Trainer.mods[1] }; private var dia = 0L
    override fun onCreate(b: Bundle?) { super.onCreate(b); home = when { intent.getBooleanExtra("hoje", false) -> "D"; intent.hasExtra("ex") -> "E" + intent.getStringExtra("ex"); intent.hasExtra("licao") -> "L${intent.getIntExtra("licao", 0)}"; else -> "" }; at = b?.getString("onde") ?: home; seed = b?.getLong("sorte") ?: System.nanoTime(); style = b?.getInt("estilo") ?: 0; dia = b?.getLong("dia") ?: Past.today() }
    override fun onSaveInstanceState(b: Bundle) { super.onSaveInstanceState(b); b.putString("onde", at); b.putLong("sorte", seed); b.putInt("estilo", style); b.putLong("dia", dia) }
    override fun content() { if (view == null) build() }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); build() }
    private fun go(s: String) { at = s; seed = System.nanoTime(); counted = false; run.clear(); series = false; build() }
    /** Lição aberta pela lista volta para a lista; aberta de fora, fecha. */
    private fun back() { if (at == home || home.startsWith("L") || home.startsWith("E")) finish() else go(home) }
    @Deprecated("") override fun onBackPressed() = back()
    override fun train(m: Mod, e: Exer) = go("E" + e.id)
    private fun build() { view = null; val n = at.drop(1).toIntOrNull(); val e = if (at.startsWith("E")) Trainer.find(at.drop(1)) else null
        when { at == "D" -> { dia = Past.today(); daily() }; at.startsWith("L") && n != null && n in mod.pages.indices -> lesson(n); at.startsWith("H") && n != null -> Trainer.daily(dia).getOrNull(n)?.let { exercise(it, n) }; e != null -> exercise(e.second, -1); else -> { at = ""; hub() } }; Tut.changed() }

    /* ---------- lista do módulo ---------- */
    private fun hub() = page(mod.ex.label) { val cw = width(280); val seen = Past.seen(context); val grouped = mod.pages.any { it.group.isNotEmpty() }
        addView(cat(R.drawable.gata_tricolor, mod.short, "Veja a lição, treine com correção e leve uma proposta para o papel."), lp(MP, WC))
        fun pages(l: List<Page>) { for (p in l) { val i = mod.pages.indexOf(p); own[p.name] = p.short + " Lição com figura que se mexe."; card(cw, "", "${i + 1}", p.name, p.short, "${mod.id}/${p.name}" in seen) { go("L$i") } } }
        if (grouped) { val names = listOf("Todos") + mod.groups.map { it.first }; for (q in names) own["Ver $q"] = "Mostra só este estilo na lista."; addView(Flow(context, dp(6)).apply { for ((i, q) in names.withIndex()) addView(btn(q, i == style) { style = i; build() }.apply { isSelected = i == style; contentDescription = "Ver $q" }) }, lp(MP, WC))
            for ((i, g) in mod.groups.withIndex()) if (style == 0 || style == i + 1) { title2(g.first); flow = Flow(context, dp(10)); pages(mod.pages.filter { it.group == g.first }); addView(flow, lp(MP, WC).apply { bottomMargin = dp(10) }); trainCards(mod, g.second, cw); if (style > 0) mod.pages.filter { it.group == g.first }.flatMap { it.ideas }.let { l -> if (l.isNotEmpty()) { title2("Para o papel"); ideas(l, cw) } } }
            if (style == 0) papers(mod.ex, cw, true) }
        else { title2("Lições"); flow = Flow(context, dp(10)); pages(mod.pages); addView(flow, lp(MP, WC)); for ((g, l) in mod.groups) { title2(g); trainCards(mod, l, cw) }; papers(mod.ex, cw, true) }
        sources(mod.links, cw) }
    private fun LinearLayout.ideas(l: List<Idea>, cw: Int) { flow = Flow(context, dp(10)); for (i in l) { own[i.name] = "Uma proposta para desenhar no papel, sem correção."; card(cw, "pencil", null, i.name, "${i.min} min sugeridos", false) { idea(mod.ex, i, true) } }; addView(flow, lp(MP, WC)) }

    /* ---------- lição ---------- */
    private fun lesson(i: Int) { val p = mod.pages[i]; Past.see(this, "${mod.id}/${p.name}"); val say = label("", 15f, bold = true).apply { background = rect(Th.soft(60), dp(8).toFloat()); setPadding(dp(12), dp(9), dp(12), dp(9)); minLines = 2; gravity = Gravity.CENTER_VERTICAL }
        val dials = col(); var shown: Task? = null
        val v = TrainView(this, p.make, true) { view?.task?.let { t -> t.say?.invoke()?.let { if (say.text.toString() != it) say.text = it }; if (t !== shown) { shown = t; dials.removeAllViews(); for (q in t.dials) dials.addView(Fill(this, q.name, q.lo, q.hi, q.v, q.unit, dec = q.dec) { q.v = it; view?.touched() }) } } }; v.seed = 3; v.lv = 1; view = v
        frame(p.name, v, { back() }) { addView(say, lp(MP, WC).apply { setMargins(dp(8), 0, dp(8), dp(4)) }); addView(dials, lp(MP, WC)); para(p.text); note("Experimente", p.play); note("Erro comum", p.slip)
            if (p.steps.isNotEmpty()) note("Passo a passo", p.steps.withIndex().joinToString("\n") { "${it.index + 1}. ${it.value}" })
            for (d in p.ideas) { own[d.name] = "Uma proposta para desenhar no papel, sem correção."; addView(item(d.name, "Proposta para o papel, ${d.min} min", icon = "pencil") { idea(mod.ex, d, true) }.apply { contentDescription = d.name }, lp(MP, WC).apply { setMargins(dp(8), dp(4), dp(8), 0) }) }
            val g = mod.groups.firstOrNull { it.first == p.group }?.second ?: mod.all; addView(btn("Treinar isto", true) { go("E" + g[0].id) }.apply { visibility = if (mod.id == "persp") View.GONE else View.VISIBLE }, lp(MP, WC).apply { setMargins(dp(8), dp(10), dp(8), dp(4)) })
            addView(row { addView(btn("Anterior") { go("L${i - 1}") }.apply { visibility = if (i > 0) View.VISIBLE else View.INVISIBLE }, lp(0, WC, 1f, dp(4))); addView(btn("Próxima") { go("L${i + 1}") }.apply { visibility = if (i < mod.pages.size - 1) View.VISIBLE else View.INVISIBLE }, lp(0, WC, 1f, dp(4))) }, lp(MP, WC).apply { setMargins(dp(4), 0, dp(4), 0) }) } }

    /* ---------- treino do dia ---------- */
    private fun daily() = page("Treino do dia") { val l = Trainer.daily(dia); val ok = Past.dayDone(context, dia); val cw = width(280); val n = Past.streak(context); val next = l.indices.firstOrNull { it !in ok }
        addView(cat(R.drawable.gato_preto, if (next == null) "Feito por hoje!" else if (ok.isEmpty()) "Seis exercícios, uns cinco minutos" else "Faltam ${l.size - ok.size}", when { n > 1 -> "$n dias seguidos treinando."; next == null -> "Amanhã tem outros seis."; else -> "Cada dia traz exercícios diferentes." }), lp(MP, WC))
        flow = Flow(context, dp(10)); for ((i, e) in l.withIndex()) { val m = Trainer.find(e.id)!!.first; own[e.label] = e.short + " O app corrige na hora."; card(cw, e.icon, null, e.label, m.ex.label, i in ok) { go("H$i") } }; addView(flow, lp(MP, WC))
        if (next != null) addView(btn(if (ok.isEmpty()) "Começar treino" else "Continuar treino", true) { go("H$next") }, lp(WC, WC).apply { topMargin = dp(16) }) }

    /* ---------- exercício ---------- */
    private fun exercise(e: Exer, today: Int) { val marks = ArrayList<() -> Unit>(); val out = col(); val acts = row(); val dials = col(); val ask = label("", 16f, bold = true).apply { background = rect(Th.soft(60), dp(8).toFloat()); setPadding(dp(12), dp(9), dp(12), dp(9)) }; val step = label("", 13f, Th.p.muted, true).apply { setPadding(dp(12), 0, dp(12), dp(4)) }; var shown: Task? = null; var undo: View? = null; lateinit var v: TrainView
        fun lv() = Past.level(this, e)
        fun fresh(same: Boolean = false) { if (!same) { seed = System.nanoTime(); counted = false }; v.seed = seed; v.lv = lv(); v.build() }
        fun next() { if (today >= 0) { val ok = Past.dayDone(this, dia); val l = Trainer.daily(dia); val k = (1..l.size).map { (today + it) % l.size }.firstOrNull { it !in ok }; go(if (k == null) "D" else "H$k") } else { if (series && run.size >= SERIES) run.clear(); fresh() } }
        fun score() { val m = v.check { e.num(it) }; if (m == null) { toast(v.task?.need ?: "Falta responder"); return }; if (counted) return v.touched(); counted = true; Past.add(this, e, lv(), m.mean); if (series) run.add(m.mean); if (today >= 0) Past.dayMark(this, dia, today); up = Record.next(Past.of(this, e), e.good, lv()); v.touched() }
        fun redo() { val t = v.task ?: return; val m = v.marks
            if (t !== shown) { shown = t; ask.text = t.note; ask.visibility = if (t.note.isEmpty()) View.GONE else View.VISIBLE; dials.removeAllViews(); for (q in t.dials) dials.addView(Fill(this, q.name, q.lo, q.hi, q.v, q.unit, dec = q.dec) { if (v.marks == null) { q.v = it; v.invalidate() } }.apply { own[q.name] = "Ajusta a resposta deste exercício." })
                acts.removeAllViews(); undo = null }
            step.text = if (today >= 0) "Treino do dia: ${today + 1} de 6" else if (series) "Série: ${run.size.let { if (counted) it else it + 1 }.coerceIn(1, SERIES)} de $SERIES" else ""; step.visibility = if (step.text.isEmpty()) View.GONE else View.VISIBLE
            val want = if (m == null) "a" else "b"; if (acts.tag != want || acts.childCount == 0) { acts.tag = want; acts.removeAllViews()
                if (m == null) { undo = if (t.draws || t.order.size > 1) btn("Apagar o último") { v.undo() }.also { acts.addView(it, lp(0, WC, 1f, dp(4))) } else null; acts.addView(btn("Conferir", true) { score() }, lp(0, WC, 1f, dp(4))) }
                else { undo = null; acts.addView(btn("Tentar de novo") { fresh(true) }, lp(0, WC, 1f, dp(4))); acts.addView(btn(if (today >= 0) "Continuar" else "Próximo", true) { next() }, lp(0, WC, 1f, dp(4))) }
                out.removeAllViews(); if (m != null) result(out, e, m, marks) { fresh() } }
            undo?.let { it.isEnabled = t.canUndo; it.alpha = if (t.canUndo) 1f else .45f } }
        v = TrainView(this, e.make, false) { redo() }; view = v; v.seed = seed; v.lv = lv()
        frame(e.label, v, { back() }) { addView(segs(Exer.LEVELS, { lv() }, marks) { Past.setLevel(context, e, it); run.clear(); fresh() }); addView(step, lp(MP, WC)); addView(ask, lp(MP, WC).apply { setMargins(dp(8), dp(2), dp(8), dp(4)) }); para(e.ask); if (e.id in Trainer.NEEDS_PEN) para("Este exercício mede a força da caneta. Com o dedo ele não funciona.", 13f, Th.p.muted)
            addView(dials, lp(MP, WC)); addView(acts, lp(MP, WC).apply { setMargins(dp(4), dp(2), dp(4), 0) }); addView(out, lp(MP, WC)); note("Dica", e.tip)
            if (today < 0) addView(btn("Fazer $SERIES seguidos") { series = true; run.clear(); fresh() }, lp(MP, WC).apply { setMargins(dp(8), dp(8), dp(8), dp(4)) }) }
        redo() }
    private fun result(out: LinearLayout, e: Exer, m: Marks, marks: List<() -> Unit>, fresh: () -> Unit) { val lv = Past.level(this, e); val l = Past.of(this, e, lv)
        out.addView(col { background = rect(Th.soft(60), dp(8).toFloat()); setPadding(dp(12), dp(10), dp(12), dp(10)); accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            if (e.picks) { addView(label(if (m.mean == 0f) "Certo!" else "Ainda não", 18f, bold = true)); for (t in m.lines) if (m.mean > 0) addView(label(t, 14f)) } else { addView(label("Erro médio: ${e.num(m.mean)}", 18f, bold = true)); addView(label(Drill.say(m.mean, e.good).replace("As linhas verdes mostram", "O verde mostra").replace("Olhe as linhas verdes", "Olhe o verde"), 14f)); for (t in m.lines) addView(label(t, 14f, Th.p.muted)) } }, lp(MP, WC).apply { setMargins(dp(8), dp(8), dp(8), 0) })
        if (series && run.size >= SERIES) out.addView(label("Série completa. " + if (e.picks) "${run.count { it == 0f }} de $SERIES certas." else "Erro médio da série: ${e.num(run.average().toFloat())}.", 15f, bold = true).apply { setPadding(dp(12), dp(8), dp(12), 0) })
        if (l.size > 1) { out.addView(label(if (e.picks) "Últimas respostas: cheia é certa, vazia é errada" else "Últimas vezes: coluna baixa é erro pequeno, e a linha marca o muito bom", 12f, Th.p.muted).apply { setPadding(dp(12), dp(8), dp(12), dp(2)) }); out.addView(PastView(this, l, e.good, e.picks), lp(MP, WC).apply { setMargins(dp(12), 0, dp(12), 0) }) }
        if (up != lv) out.addView(btn("${if (up > lv) "Subir" else "Voltar"} para o nível ${Exer.LEVELS[up].lowercase()}") { Past.setLevel(this, e, up); run.clear(); for (f in marks) f(); fresh() }, lp(MP, WC).apply { setMargins(dp(8), dp(6), dp(8), 0) }) }
    companion object { const val SERIES = 5 }
}
