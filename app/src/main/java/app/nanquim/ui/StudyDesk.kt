package app.nanquim.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.SystemClock
import android.view.*
import android.widget.*
import app.nanquim.engine.*
import java.io.File
import kotlin.math.roundToInt

/** Avisos sonoros do cronômetro, no volume de mídia. */
object Chime {
    private var g: ToneGenerator? = null
    fun play(e: Clock.Ev) { try { val t = g ?: ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { g = it }; when (e) { Clock.Ev.FALTA_POUCO -> t.startTone(ToneGenerator.TONE_PROP_BEEP, 120); Clock.Ev.BLOCO -> t.startTone(ToneGenerator.TONE_PROP_BEEP2, 300); Clock.Ev.FIM -> t.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700); else -> {} } } catch (e: RuntimeException) { g = null } }     // sem áudio livre, segue em silêncio
}

/** Tempo escolhido: ms por bloco (0 = sem limite) e quantos blocos. */
class Plan(var ms: Long = 0, var n: Int = 1) { fun blocks() = if (ms == 0L) longArrayOf(0) else LongArray(n) { ms } }
private val TIMES = listOf("Sem limite" to 0L, "30 s" to 30_000L, "1 min" to 60_000L, "2 min" to 120_000L, "5 min" to 300_000L, "10 min" to 600_000L)
fun LinearLayout.planForm(p: Plan) { val x = context; val pr = x.getSharedPreferences("nq", 0); val sum = x.label("", 13f, Th.p.muted).apply { setPadding(dp(14), dp(2), dp(14), dp(4)) }
    fun say() { sum.text = if (p.ms == 0L) "O tempo conta para cima, sem fim." else "${p.n} × ${Studies.dur(p.ms)}, total de ${Studies.dur(p.ms * p.n)}." }
    addView(x.choice("Tempo", TIMES.map { it.first } + "Personalizado…", TIMES.indexOfFirst { it.second == p.ms }.let { if (it < 0) TIMES.size else it }) { i -> if (i < TIMES.size) { p.ms = TIMES[i].second; say() } else x.askText("Minutos por bloco", "3", true) { t -> val v = t.replace(',', '.').toFloatOrNull(); if (v == null || v < .1f || v > 600f) x.toast("Use de 0,1 a 600 minutos") else { p.ms = (v * 60_000).toLong(); say() } } })
    addView(Fill(x, "Blocos", 1f, 20f, p.n.toFloat()) { p.n = it.roundToInt(); say() }); addView(sum); say()
    addView(x.toggle("Som do cronômetro", pr.getBoolean("studySound", true)) { pr.edit().putBoolean("studySound", it).apply() }) }

/** Mesa de estudo dentro do editor: referência, cronômetro e registro. Não toca nas camadas; só lê o desenho na hora de guardar. */
class StudyDesk(private val a: EditorActivity, private val ed: Ed, private val cv: CanvasView, id: String?, private val plan: LongArray?) {
    companion object { fun root(x: Context) = File(x.filesDir, "estudos").apply { mkdirs() }; const val BLIND = "A referência fica escondida até você terminar"; const val HINTS = 3; const val HINT_MS = 5000L }
    /** WORK desenhando, LOOK observando a referência, REST pausa entre poses, GONE saindo desta tela. */
    private enum class Stage { WORK, LOOK, REST, GONE }
    private var stage = Stage.WORK; private var look: LookView? = null; private var held: Clock? = null; private var go = false; private var busyAt = 0L; private var savedAt = 0L
    val st: Study? = id?.let { Studies.open(root(a), it) }; val ref = RefState(); var panel: RefPanel? = null; private set
    /** Desenho de memória em andamento: nada na tela pode mostrar a referência. */
    val blind get() = st?.kind == Ex.MEMORIA && st.open
    val run: Session? = st?.takeIf { it.open }?.let { Session.open(root(a), it.more["sessao"]) }
    var clock: Clock? = null; private set; private var work = Clock(longArrayOf(0)); private val past = st?.ms ?: 0L; private var asleep = false; private var visible = true; private var last = 0L
    private var root: FrameLayout? = null; private var pill: LinearLayout? = null; private var wish: TextView? = null; private var wished = true; private var tTime: TextView? = null; private var tBlock: TextView? = null; private var bPause: IconBtn? = null
    var chime: (Clock.Ev) -> Unit = { Chime.play(it) }
    /** Tela dividida em tons e guia de luz (ToneSplit.kt). */
    val tone = ToneSplit(a, ed, cv, this)
    private val refFile = st?.ref ?: File(root(a), "atual.jpg"); private val now get() = SystemClock.elapsedRealtime(); private fun dp(v: Int) = a.dp(v)
    init { val p = ed.prefs; ref.dock = p.getBoolean("refDock", true); ref.frac = p.getFloat("refFrac", .4f)
        if (st != null) { ref.name = st.refName; ref.open = refFile.exists() && !blind } else if (p.getString("refFor", null) == ed.file.path) { ref.name = p.getString("refName", "")!!; ref.open = p.getBoolean("refOpen", false) && refFile.exists() } }

    /** Guia de perspectiva sobre o desenho. */
    val guide = GuideDesk(a, ed, cv)
    /** O desenho terminou de abrir. */
    fun ready() { guide.ready(); val mine = st != null || ed.prefs.getString("refFor", null) == ed.file.path; if (mine && refFile.exists() && !blind) ed.work(false, { Refs.load(refFile) }) { b -> ref.bmp = b; if (b == null) ref.open = false; panel?.sync(); grayRef() }
        if (st?.kind == Ex.VALORES && st.open) setValues(true)
        if (blind) { val left = st!!.more["falta"]?.toLongOrNull() ?: 0; if (left > 0) return look(left); clock = Clock(longArrayOf(0)); if (visible) run() else asleep = true; views(); a.insets(); return }
        if (run != null) { clock = Clock(longArrayOf(maxOf(500L, (st!!.more["tempo"]?.toLongOrNull() ?: 60_000) - past))); PoseRun.ahead(a, root(a), run, st.pose + 1); if (visible) run() else asleep = true; views(); a.insets(); return }
        if (st != null && clock == null) { clock = Clock(if (past == 0L && plan != null) plan else longArrayOf(0)); if (visible) run() else asleep = true } }     // retomado depois: o tempo segue sem limite
    private fun touch() { if (work.paused && clock?.paused != true) work.resume(now) }

    /* ---------- cronômetro ---------- */
    fun begin(p: LongArray) { clock = Clock(p); run(); views(); a.insets() }
    private fun run() { clock?.resume(now); if (stage == Stage.WORK) work.resume(now); tick.run() }
    fun toggle() { val c = clock ?: return; if (c.over) return; if (c.paused) run() else { c.pause(now); work.pause(now); show() } }
    fun skip() { clock?.let { react(it.skip(now)) } }
    private fun react(e: Clock.Ev) { if (e == Clock.Ev.NADA) return; if (ed.prefs.getBoolean("studySound", true)) chime(e); val c = clock ?: return
        if (e == Clock.Ev.FIM && stage == Stage.LOOK) return endLook(); if (e == Clock.Ev.FIM && stage == Stage.REST) { stage = Stage.GONE; return go() }; if (e == Clock.Ev.FIM && run != null) return nextPose()
        if (e == Clock.Ev.BLOCO) a.hint("Bloco ${c.idx + 1} de ${c.plan.size}") else if (e == Clock.Ev.FIM) a.hint("Tempo encerrado. Continue ou toque em Terminei") ; show() }
    private val tick = object : Runnable { override fun run() { val c = clock ?: return; val v = pill ?: return; v.removeCallbacks(this); react(c.tick(now)); if (clock !== c || stage == Stage.GONE) return; show(); guard(); if (!c.paused && !c.over) v.postDelayed(this, 200) } }
    private fun show() { val c = clock ?: return; tTime?.let { val s = if (c.over) "Tempo!" else Studies.clock(c.shown(now), c.limit); if (it.text.toString() != s) it.text = s; it.setTextColor(if (c.paused) Th.p.muted else Th.p.text) }; tBlock?.text = when { stage == Stage.LOOK -> "Observe"; stage == Stage.REST -> "até a pose ${st!!.pose + 2}"; run != null -> "pose ${st!!.pose + 1} de ${run.poses.size}"; else -> "${c.idx + 1} de ${c.plan.size}" }
        val ic = if (c.paused) "Continuar cronômetro" else "Pausar cronômetro"; bPause?.let { if (it.contentDescription != ic) { it.contentDescription = ic; it.tooltipText = ic; it.set(if (c.paused) "play" else "pause") }; it.isEnabled = !c.over } }
    /** Fora da tela o tempo para, e volta sozinho só se estava correndo. */
    fun stop() { visible = false; asleep = !work.paused || clock?.let { !it.paused && !it.over } == true; clock?.pause(now); work.pause(now); if (stage == Stage.LOOK) { look?.visibility = View.INVISIBLE; left() } }
    fun start() { visible = true; look?.visibility = View.VISIBLE; if (go) { go = false; go() }; if (asleep) { asleep = false; run() } }

    /* ---------- telas ---------- */
    fun attach(r: FrameLayout) { root = r; views(); tone.attach(r); guide.attach(r) }
    private fun views() { val r = root ?: return; panel?.let { r.removeView(it) }; panel = null; pill?.let { it.removeCallbacks(tick); r.removeView(it) }; pill = null; wish?.let { r.removeView(it) }; wish = null; val at = r.indexOfChild(cv) + 1
        look?.let { (it.parent as? ViewGroup)?.removeView(it); r.addView(it, at, FrameLayout.LayoutParams(MP, MP)) }
        if (ref.open) { panel = RefPanel(a, ref, { cv.busy }, { pick() }, { k -> if (k == RefPanel.REDO) views(); a.insets(); if (k != RefPanel.MOVE) savePrefs(); if (k == RefPanel.REDO || k == RefPanel.DONE && ref.dock) cv.fit() }, { close() }).also { r.addView(it, at, FrameLayout.LayoutParams(1, 1)) } }
        clock?.let { c -> val phone = a.resources.configuration.screenWidthDp < 600
            pill = a.row { background = rect(Th.p.panel, dp(22).toFloat(), Th.p.line); elevation = dp(6).toFloat(); setPadding(dp(14), 0, dp(4), 0); isClickable = true
                tTime = a.label("", 20f, bold = true).apply { fontFeatureSettings = "tnum"; contentDescription = null; minWidth = dp(56) }.also { addView(it) }; tBlock = null
                if (c.plan.size > 1 || stage != Stage.WORK || run != null) tBlock = a.label("", 13f, Th.p.muted).apply { setPadding(dp(6), 0, dp(4), 0) }.also { addView(it) }
                bPause = null
                if (stage == Stage.LOOK) { addView(a.btn(if (held == null) "Começar a desenhar" else "Esconder", true) { endLook() }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4))); return@row }
                if (stage == Stage.REST) { addView(a.btn("Próxima agora", true) { skip() }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4))); addView(a.btn("Encerrar sessão") { endRun() }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4))); return@row }
                if (st?.more?.get("pedido") != null) addView(a.btn("Pedido") { wished = !wished; wish?.visibility = if (wished) View.VISIBLE else View.GONE }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4)))
                bPause = a.icon("pause", "Pausar cronômetro") { toggle() }.also { addView(it) }; if (c.plan[0] > 0) addView(a.icon("skip", if (run != null) "Ir para a próxima pose" else "Pular bloco") { skip() })
                if (!phone) { val p = ed.prefs; fun on() = p.getBoolean("studySound", true)
                    addView(a.icon(if (on()) "sound" else "mute", "Som do cronômetro") { v -> p.edit().putBoolean("studySound", !on()).apply(); (v as IconBtn).set(if (on()) "sound" else "mute"); a.hint(if (on()) "Som ligado" else "Som desligado") }) }
                if (blind && st!!.more["dica"] != "nao") { val n = HINTS - hints(); addView(a.btn(if (n > 0) "Dica ($n)" else "Sem dicas") { hint() }.apply { minHeight = dp(36); isEnabled = n > 0; if (n <= 0) setTextColor(Th.p.muted); contentDescription = "Ver dica" }, lp(WC, WC, 0f, dp(4))) }
                if (run != null) addView(a.btn("Encerrar sessão") { endRun() }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4))) else addView(a.btn("Terminei", true) { finish() }.apply { minHeight = dp(36) }, lp(WC, WC, 0f, dp(4))); if (st == null) addView(a.icon("close", "Fechar cronômetro", false, 40) { clock = null; views() }) }
            r.addView(pill, at + (if (panel != null) 1 else 0) + if (look != null) 1 else 0, FrameLayout.LayoutParams(WC, dp(48), Gravity.TOP or Gravity.START)); show(); if (!c.paused && !c.over) pill!!.post(tick)
            if (stage == Stage.WORK) st?.more?.get("pedido")?.let { t -> wish = a.label(t, 14f).apply { background = rect(Th.p.panel, dp(10).toFloat(), Th.p.line); elevation = dp(6).toFloat(); setPadding(dp(14), dp(10), dp(14), dp(10)); setLineSpacing(0f, 1.1f); maxWidth = dp(360); isClickable = true; contentDescription = "Esconder o pedido"; visibility = if (wished) View.VISIBLE else View.GONE; setOnClickListener { wished = false; visibility = View.GONE } }.also { r.addView(it, r.indexOfChild(pill) + 1, FrameLayout.LayoutParams(WC, WC, Gravity.TOP or Gravity.START)) } } } }
    /** Reserva o espaço da referência presa e posiciona as janelas. Chamado pelo editor depois de calcular os painéis dele. */
    fun place(top: Int) { placeAll(top); guide.place() }
    private fun placeAll(top: Int) { val m = a.resources.displayMetrics; val sw = m.widthPixels.toFloat(); val sh = (root?.height ?: 0).let { if (it > 0) it.toFloat() else m.heightPixels.toFloat() }; val g = dp(8)
        panel?.let { p -> val q = p.layoutParams as FrameLayout.LayoutParams; if (ref.dock) { if (sw > sh) { val w = (sw * ref.frac).coerceIn(dp(200).toFloat(), maxOf(dp(200).toFloat(), sw - cv.insL - cv.insR - dp(200))); q.width = w.toInt(); q.height = MP; q.gravity = Gravity.END; q.setMargins(0, top, cv.insR.toInt(), 0); cv.insR += q.width }
            else { q.width = MP; q.height = (sh * ref.frac).coerceIn(dp(160).toFloat(), maxOf(dp(160).toFloat(), sh - top - dp(200))).toInt(); q.gravity = Gravity.TOP; q.setMargins(cv.insL.toInt(), top, cv.insR.toInt(), 0); cv.insT += q.height } }
            else { val d = m.density; ref.w = minOf(ref.w, (sw - cv.insL) / d - 16); ref.h = minOf(ref.h, (sh - top) / d - 16); q.width = (ref.w * d).toInt(); q.height = (ref.h * d).toInt(); val x0 = cv.insL / d + 4; val y0 = top / d + 4; if (ref.x < 0) ref.x = (sw - cv.insR) / d - ref.w - 8; ref.x = ref.x.coerceIn(x0, maxOf(x0, sw / d - ref.w - 4)); ref.y = ref.y.coerceIn(y0, maxOf(y0, sh / d - ref.h - 4)); q.gravity = Gravity.TOP or Gravity.START; q.setMargins((ref.x * d).toInt(), (ref.y * d).toInt(), 0, 0) }; p.layoutParams = q }
        look?.let { v -> val q = v.layoutParams as FrameLayout.LayoutParams; q.setMargins(cv.insL.toInt(), cv.insT.toInt(), cv.insR.toInt(), 0); v.layoutParams = q }
        pill?.let { v -> val q = v.layoutParams as FrameLayout.LayoutParams; q.setMargins(cv.insL.toInt() + g, cv.insT.toInt() + g, g, 0); v.layoutParams = q }; wish?.let { v -> val q = v.layoutParams as FrameLayout.LayoutParams; q.setMargins(cv.insL.toInt() + g, cv.insT.toInt() + g + dp(54), g, 0); v.layoutParams = q }; tone.place() }

    /* ---------- referência ---------- */
    fun pick() = if (blind) a.hint(BLIND) else a.pickImage { u -> open(u) }
    fun open(u: Uri, called: String? = null) { if (blind) return a.hint(BLIND); val n = called ?: Import.name(a, u)?.substringBeforeLast('.') ?: "Imagem"; ed.work(true, { Refs.take(a, u, refFile); Refs.load(refFile) }) { b -> if (b == null) { a.hint("Não consegui abrir essa imagem"); return@work }; ref.bmp = b; ref.name = n; ref.flip = false; ref.fit(); ref.gray = null; grayRef(); st?.let { it.refName = n; it.save() }; touch(); showRef(true) } }
    fun showRef(o: Boolean) { if (o && blind) return a.hint(BLIND)
        val was = ref.open; ref.open = o; savePrefs(); if (was != o || panel == null) { views(); a.insets(); cv.fit() } else panel?.sync() }
    private fun close() = showRef(false)
    private fun savePrefs() { val e = ed.prefs.edit().putBoolean("refDock", ref.dock).putFloat("refFrac", ref.frac); if (st == null && ref.bmp != null) e.putString("refFor", ed.file.path).putString("refName", ref.name).putBoolean("refOpen", ref.open); e.apply() }

    /* ---------- sessão de poses ---------- */
    /** Fim do tempo ou pulo: guarda o desenho sem perguntar e segue. Com stop, a sessão termina aqui. */
    fun nextPose(stop: Boolean = false) { if (stage != Stage.WORK) return; val s = st!!; val r = run!!; stage = Stage.GONE; cv.lock(true); a.settle(); clock?.pause(now); work.pause(now); val ms = past + (clock?.worked(now) ?: 0)
        ed.save { ed.keep(s, refFile) { s.ms = ms; s.open = false; s.save(); r.idx = s.pose + 1; r.over = stop || r.idx >= r.poses.size; r.save()
            if (r.over) { PoseRun.clean(root(a), r); a.sessionDone(r.id) } else if (r.rest > 0) { stage = Stage.REST; clock = Clock(longArrayOf(r.rest)); if (visible) run() else asleep = true; views(); a.insets() } else go() } } }
    private fun go() { val r = run ?: return; if (!visible) { go = true; return }; PoseRun.next(a, root(a), r) { i -> if (a.isDestroyed) return@next; if (!visible) { go = true; return@next }; if (i != null) a.openPose(i) else { r.over = true; try { r.save() } catch (e: java.io.IOException) { }; a.hint("Não consegui abrir as próximas imagens"); a.sessionDone(r.id) } } }
    private fun endRun() { val r = run ?: return; if (stage == Stage.REST) { stage = Stage.GONE; clock?.pause(now); r.over = true; r.save(); PoseRun.clean(root(a), r); a.sessionDone(r.id) } else nextPose(true) }
    /** Na sessão, grava nos respiros entre traços, no máximo a cada 10 s: se o app fechar de repente, pouco se perde. */
    private fun guard() { if (cv.busy) busyAt = now; if (stage == Stage.LOOK && held == null && now - savedAt > 2000) { savedAt = now; left() }
        if (run != null && stage == Stage.WORK && now - busyAt > 1200 && now - savedAt > 10_000) { savedAt = now; if (ed.dirty || !ed.file.exists()) ed.save(); keep() } }

    /* ---------- desenho de memória ---------- */
    private fun hints() = st?.more?.get("dicas")?.toIntOrNull() ?: 0
    private fun left() { if (held == null) st?.let { s -> s.more["falta"] = "${clock?.left(now) ?: 0}"; try { s.save() } catch (e: java.io.IOException) { } } }
    /** Mostra a referência por um tempo contado. O desenho fica travado e a tela não aparece em capturas nem na lista de recentes. */
    private fun look(ms: Long, tip: Boolean = false) { cv.lock(true); a.window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE); if (tip) { held = clock; clock?.pause(now); work.pause(now) }
        ed.work(false, { Refs.load(refFile) }) { b -> stage = Stage.LOOK; clock = Clock(longArrayOf(ms)); if (b == null) { a.hint("Não consegui abrir a referência"); endLook(); return@work }; look = LookView(a, b); if (visible) run() else asleep = true; views(); a.insets() } }
    private fun endLook() { if (stage != Stage.LOOK) return; look?.let { (it.parent as? ViewGroup)?.removeView(it) }; look = null; a.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE); stage = Stage.WORK; cv.lock(false); val s = st!!
        if (held == null) { s.more["falta"] = "0"; try { s.save() } catch (e: java.io.IOException) { } }; clock = held ?: Clock(longArrayOf(0)); held = null; if (visible) run() else asleep = true; views(); a.insets() }
    /** A dica é gravada antes de aparecer: fechar o app não devolve a dica. */
    private fun hint() { if (stage != Stage.WORK || cv.busy || hints() >= HINTS) return; val s = st!!; s.more["dicas"] = "${hints() + 1}"; try { s.save() } catch (e: java.io.IOException) { a.hint("Não consegui registrar a dica"); return }; look(HINT_MS, true) }

    /* ---------- checagem de valores ---------- */
    var onValues: () -> Unit = {}; private var gseq = 0
    private fun cuts(n: Int) = ed.prefs.getString("valCuts$n", null)?.split(',')?.mapNotNull { it.toIntOrNull() }?.toIntArray()?.takeIf { it.size == n - 1 } ?: Values.even(n)
    private fun chosen(): Values { val n = ed.prefs.getInt("valTones", 0); return if (n < 3) Values() else Values(n, cuts(n)) }
    fun setValues(on: Boolean) { tone.arm(on); ed.view(if (on) chosen() else null); grayRef(); onValues() }
    fun toggleValues() { setValues(ed.values == null); a.hint(tone.said() ?: if (ed.values != null) "Vendo em cinza. As cores do desenho continuam guardadas" else "Vendo em cores") }
    /** A referência em cinza é calculada fora da tela principal; pedidos antigos são descartados. */
    private fun grayRef() { tone.look(); val v = ed.values?.takeIf { ed.prefs.getBoolean("valRef", true) }; val b = ref.bmp; val k = ++gseq; if (v == null || b == null) { ref.gray = null; panel?.view?.invalidate(); return }; ed.work(false, { if (k == gseq) tint(b, v) else null }) { g -> if (g != null && k == gseq) { ref.gray = g; panel?.view?.invalidate() } } }
    fun valuesDialog() { if (ed.values == null) setValues(true); val p = ed.prefs
        a.sheet("Checagem de valores", dim = false) { d -> d.window?.setGravity(Gravity.BOTTOM or Gravity.END); val box = context.col(); val bar = ToneBar(context)
            fun redo() { setValues(true); bar.v = ed.values }
            fun limits() { box.removeAllViews(); val n = p.getInt("valTones", 0); if (n < 3) return; val c = cuts(n); val names = listOf("preto") + (if (n == 3) listOf("médio") else if (n == 4) listOf("escuro", "claro") else listOf("escuro", "médio", "claro")) + "branco"; val fs = ArrayList<Fill>()
                fun save(i: Int, x: Int) { c[i] = x.coerceIn(if (i > 0) c[i - 1] + 1 else 1, if (i < c.size - 1) c[i + 1] - 1 else 99); fs[i].value = c[i].toFloat(); p.edit().putString("valCuts$n", c.joinToString(",")).apply(); redo() }
                for (i in c.indices) box.addView(Fill(context, "Limite entre ${names[i]} e ${names[i + 1]}", 1f, 99f, c[i].toFloat()) { save(i, it.roundToInt()) }.also { fs.add(it) })
                box.addView(context.btn("Limites iguais") { p.edit().remove("valCuts$n").apply(); limits(); redo() }, lp(WC, WC).apply { setMargins(dp(8), dp(4), 0, dp(4)) }) }
            addView(context.toggle("Ver em cinza", true) { setValues(it); if (!it) d.dismiss() }); addView(bar, lp(MP, dp(44)).apply { setMargins(dp(8), dp(2), dp(8), dp(6)) })
            addView(context.choice("Tons", listOf("Todos os cinzas", "3 tons", "4 tons", "5 tons"), maxOf(0, p.getInt("valTones", 0) - 2)) { p.edit().putInt("valTones", if (it == 0) 0 else it + 2).apply(); limits(); redo() }); addView(box); tone.form(this, d) { redo() }
            addView(context.toggle("Aplicar também à referência", p.getBoolean("valRef", true)) { p.edit().putBoolean("valRef", it).apply(); grayRef() }); limits(); bar.v = ed.values } }

    /* ---------- registro ---------- */
    /** Guarda o andamento de um estudo aberto, para retomar se o app fechar. */
    fun keep() { savePrefs(); val s = st ?: return; if (!s.open) return; s.ms = past + work.worked(now); s.title = ed.title; try { s.save() } catch (e: java.io.IOException) { a.hint("Não consegui guardar o tempo do estudo") } }
    fun finish() { if (run != null) return endRun(); if (stage != Stage.WORK) return; if (!a.canFinish() || now - last < 1500) return; last = now; if (ed.flo != null) ed.commitFloat(); clock?.pause(now); work.pause(now); show(); val s = st ?: Studies.create(root(a), Ex.LIVRE, System.currentTimeMillis())
        val rf = if (ref.bmp != null) refFile else null; val nm = ref.name; val ms = past + work.worked(now)
        fun end() = ed.keep(s, rf) { s.ms = ms; s.title = ed.title; s.refName = if (rf != null) nm else ""; s.open = false; s.seal(); s.save(); if (st == null) { clock = null; work = Clock(longArrayOf(0)); views(); a.insets() }; a.studyDone(s.dir.name, st != null, s.kind == Ex.COMPARAR || s.kind == Ex.MEMORIA) }
        if (st != null) ed.save { end() } else end() }
    fun menu(): List<Triple<String, String?, () -> Unit>> = listOf(
        Triple("Painel de referência", if (ref.open) "Aberto" else if (ref.bmp != null) ref.name else "Uma imagem ao lado do desenho") { showRef(!ref.open) }, Triple("Abrir imagem de referência…", "Do aparelho") { pick() },
        Triple("Modelo 3D…", "Cabeça, mão e corpo com luz, para usar como referência") { if (blind) a.hint(BLIND) else a.openModel() },
        Triple("Guia de perspectiva…", guide.state) { guide.dialog() },
        Triple("Cronômetro…", if (clock != null) "Em uso" else "Tempo livre ou por blocos") { if (run != null || blind) return@Triple a.hint("O tempo já está contando neste exercício"); val p = Plan(); a.sheet("Cronômetro") { d -> planForm(p); addView(a.row { gravity = Gravity.END; setPadding(0, dp(4), dp(8), 0); addView(a.btn("Começar", true) { d.dismiss(); begin(p.blocks()); a.insets() }, lp(WC, WC, 0f, dp(4))) }, lp(MP, WC)) }; Unit },
        Triple("Checagem de valores…", if (ed.values != null) "Ligada" else "Luz e sombra em cinza. Tecla V") { valuesDialog() }, Triple("Terminar e guardar estudo", "Vai para o histórico, com o tempo e a referência") { finish() }, Triple("Exercícios e histórico", "Salva o desenho e abre a tela Estudo") { a.toStudies() })
}

/** Escala de cinza em cima e, embaixo, como ela fica com os tons escolhidos. */
class ToneBar(x: Context) : View(x) {
    var v: Values? = null; set(q) { field = q; invalidate() }
    private val p = Paint(); init { contentDescription = "Escala de tons" }
    override fun onDraw(c: Canvas) { val h = height / 2f; val n = 100; for (i in 0 until n) { val g = (Values.lum(i + .5).let { if (it <= .0031308) it * 12.92 else 1.055 * Math.pow(it, 1 / 2.4) - .055 } * 255).roundToInt().coerceIn(0, 255); val k = argb(255, g, g, g); val a = width * i / n.toFloat(); val b = width * (i + 1f) / n + 1; p.color = k; c.drawRect(a, 0f, b, h, p); p.color = v?.of(k) ?: k; c.drawRect(a, h, b, height.toFloat(), p) } }
}
