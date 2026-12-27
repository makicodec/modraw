package app.nanquim.ui

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import app.nanquim.R
import app.nanquim.engine.*
import kotlin.math.*

/** Estudo de perspectiva: lições com figuras que se mexem, exercícios conferidos e fontes. Não toca em nenhum desenho; só entrega uma guia. */
class PerspectiveActivity : StudyPage() {
    companion object { const val ASK = 9; const val GUIDE = "guia"
        /** Páginas lidas para escrever as lições. O texto e as figuras do app são próprios. */
        val SOURCES = listOf(
            Triple("Guia para Iniciantes em Perspectiva", "Clip Studio, em português", "https://www.clipstudio.net/como-desenhar/archives/173227"),
            Triple("Perspective", "Palomar College, Foundations of Drawing", "https://pressbooks.palomar.edu/art102/?p=2027"),
            Triple("Drawing is Seeing: Perspective", "David DeRoche, Open Oregon", "https://openoregon.pressbooks.pub/drawing/?p=145"),
            Triple("Key Aspects of Perspective", "Kristen Kennedy, LibreTexts", "https://human.libretexts.org/Bookshelves/Art/Studio_Arts/Drawing_Perspectives_II_(Kennedy)/04%3A_Linear_Perspective/4.03%3A_Key_Aspects_of_Perspective"),
            Triple("Eye Level", "BYU-Idaho, horizonte e figuras", "https://courses.byui.edu/art110_new/art110/week01/eye_level.html"),
            Triple("Cone of Vision", "BYU-Idaho, 60° de visão", "https://courses.byui.edu/art110_new/art110/week02/cone_of_vision.html"),
            Triple("Ellipses", "BYU-Idaho, eixos e erros comuns", "https://courses.byui.edu/art110_new/art110/week01/ellipses.html"),
            Triple("Cylinders", "BYU-Idaho, cilindros", "https://courses.byui.edu/art110_new/art110/week01/cylinder.html"),
            Triple("Circles in Perspective", "Universidade de Illinois", "https://gkfweb.math.illinois.edu/public403/perspective/circles/circles.html"),
            Triple("How to Divide Depth in Perspective", "Life Drawing Academy", "https://lifedrawing.academy/life-drawing-academy-news/how-to-divide-depth-in-perspective"),
            Triple("How to Avoid Mistakes in Perspective", "Life Drawing Academy", "https://lifedrawing.academy/life-drawing-academy-news/how-to-avoid-mistakes-when-drawing-in-perspective"),
            Triple("How to Draw Perspective", "Creative Bloq", "https://www.creativebloq.com/how-to/draw-perspective"),
            Triple("How to Draw with Perspective", "Envato Tuts+", "https://design.tutsplus.com/tutorials/how-to-draw-with-perspective--psd-7508"),
            Triple("Learning the Essential Facts of Foreshortening", "Dan Gheno, Artists Network", "https://www.artistsnetwork.com/art-techniques/learning-the-essential-facts-of-foreshortening"),
            Triple("The Essential Guide to Foreshortening in Art", "Rob Lunn, Creative Bloq", "https://creativebloq.com/how-to/foreshortening-in-art")) }
    class Lesson(val name: String, val short: String, val text: String, val play: String, val slip: String, val task: String, val fig: () -> Fig)
    private val lessons = listOf(
        Lesson("Linha do horizonte", "A altura dos seus olhos.", "O horizonte é a altura dos olhos de quem olha a cena. O que está acima dele a gente vê por baixo; o que está abaixo, por cima.\n\nEscolha o horizonte antes de tudo: ele diz se quem olha está deitado, em pé ou no alto.", "Suba e desça a linha verde. Repare no tampo das caixas: ele some quando o horizonte passa por ele.", "Confundir o horizonte com o topo das montanhas. Ele é sempre a altura dos olhos.", "Faça três caixas: uma acima do horizonte, uma cortada por ele e uma abaixo.") { FigHorizon() },
        Lesson("Um ponto de fuga", "Ruas, corredores e quartos de frente.", "Quando você olha uma coisa bem de frente, tudo o que vai para o fundo corre para um único ponto do horizonte.\n\nO que está de frente para você não foge: as horizontais ficam deitadas e as verticais, em pé.", "Arraste o ponto 1 para os lados e para cima. De qual parede você vê mais?", "Deixar o ponto sempre no centro. A cena fica parada; tire-o um pouco do meio.", "Desenhe um corredor com duas portas de cada lado.") { FigOne() },
        Lesson("Dois pontos de fuga", "Casas e caixas vistas de canto.", "Se você vê o canto de uma caixa, cada lado foge para o seu próprio ponto. Os dois ficam na mesma linha do horizonte.\n\nAs verticais continuam em pé. Quase sempre os pontos ficam fora da folha.", "Afaste e aproxime os pontos 1 e 2. Depois suba o horizonte até ver o tampo.", "Pôr um ponto mais alto que o outro. Coisas apoiadas no mesmo chão usam o mesmo horizonte.", "Desenhe uma casa de canto, com porta de um lado e janelas do outro.") { FigTwo() },
        Lesson("Três pontos de fuga", "Olhar muito para cima ou para baixo.", "Quando você levanta ou abaixa a cabeça, as verticais também fogem. Elas vão para um terceiro ponto, longe do horizonte: no alto se você olha para cima, embaixo se olha para baixo.", "Aproxime o ponto 3 da torre e veja o exagero crescer. Troque entre De baixo e De cima.", "Usar três pontos em toda cena. Se a câmera olha reto, as verticais ficam em pé.", "Desenhe um prédio alto visto da calçada, com fileiras de janelas.") { FigThree() },
        Lesson("Distância e cone de visão", "Por que alguns cubos parecem esticados.", "A gente enxerga sem deformar mais ou menos 60° à frente. O círculo azul mostra esse limite: fora dele, os cubos esticam.\n\nPontos de fuga próximos aumentam o ângulo e deformam. Afaste os pontos e o desenho acalma.", "Junte os pontos 1 e 2 e veja o círculo encolher.", "Colocar os dois pontos dentro da folha sem querer. Vale como efeito, mas não como padrão.", "Faça o mesmo cubo duas vezes: com os pontos perto e com os pontos longe.") { FigCone() },
        Lesson("Dividir e repetir", "Diagonais que medem o fundo.", "As duas diagonais de um retângulo se cruzam no meio, mesmo em perspectiva. Com esse X você divide paredes, janelas e pisos.\n\nPara repetir, passe uma linha do alto de um poste pelo meio do poste seguinte: ela acha o lugar do próximo.", "Em Dividir, aumente as divisões. Em Repetir, puxe a alça e veja a cerca toda mudar.", "Dividir com a régua em partes iguais. O que está longe ocupa menos espaço.", "Desenhe uma cerca com seis postes que vai até o fundo.") { FigDiag() },
        Lesson("Elipses", "Rodas, copos e pratos.", "Um círculo em perspectiva vira uma elipse, que toca o meio dos quatro lados de um quadrado em perspectiva.\n\nNo mesmo copo, a boca e o fundo têm aberturas diferentes: a que está mais longe do horizonte é mais redonda.", "Passe o horizonte pelos discos. Troque para Em pé e arraste o ponto 1.", "Fazer pontas nas laterais, como uma bola de futebol americano. A elipse é redonda em toda a volta.", "Desenhe um copo, um prato e uma lata na mesma mesa.") { FigEllipse() },
        Lesson("Pessoas na cena", "O horizonte corta todos no mesmo lugar.", "Se todos têm a mesma altura e pisam o mesmo chão, o horizonte passa pela mesma parte do corpo de todos, perto ou longe.\n\nSeus olhos estão na altura dos deles? Então todas as cabeças ficam na linha.", "Arraste as pessoas pelo chão. Mude a altura dos olhos. A figura marrom é uma criança.", "Diminuir quem está longe e deixar os pés na mesma linha. Longe, o pé também sobe na folha.", "Ponha cinco pessoas na rua, em distâncias diferentes.") { FigPeople() },
        Lesson("Escorço", "Partes do corpo que vêm na sua direção.", "Um braço apontado para você fica mais curto, mas não mais fino. Pense nele como cilindros: as elipses abrem e a parte da frente cobre a de trás.\n\nA mão, mais perto, cresce.", "Leve a mão para perto do ombro: ela vem na sua direção. Leve para longe: o braço fica de lado.", "Desenhar o braço no comprimento que você sabe que ele tem. Meça o que aparece.", "Desenhe um braço apontando para você, começando pelas elipses.") { FigArm() })

    /** Onde estamos: "" = lista, "L2" = lição, "X1" = exercício. */
    private var at = ""; private var fig: FigView? = null; private var drill: DrillView? = null; private val prefs get() = getSharedPreferences("persp", 0)
    override fun onCreate(b: Bundle?) { super.onCreate(b); at = b?.getString("onde") ?: "" }
    override fun onSaveInstanceState(b: Bundle) { super.onSaveInstanceState(b); b.putString("onde", at) }
    override fun content() { if (fig == null && drill == null) build() }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); build() }
    private fun go(s: String) { at = s; build() }
    @Deprecated("") override fun onBackPressed() { if (at == "") super.onBackPressed() else go("") }
    private fun build() { fig = null; drill = null; val n = at.drop(1).toIntOrNull() ?: 0; if (at.startsWith("L") && n in lessons.indices) lesson(n) else if (at.startsWith("X") && n in DrillView.Kind.values().indices) exercise(DrillView.Kind.values()[n]) else { at = ""; hub() }; Tut.changed() }

    /* ---------- lista ---------- */
    private fun LinearLayout.card(cw: Int, icon: String, num: String?, name: String, sub: String, done: Boolean, f: () -> Unit) = addView2(row { layoutParams = ViewGroup.LayoutParams(cw, WC); minimumHeight = dp(76); setPadding(dp(12), dp(8), dp(10), dp(8)); background = pressable(Th.p.raised, dp(10).toFloat()); isClickable = true; isFocusable = true; contentDescription = name
        if (num != null) addView(label(num, 17f, Th.p.onAccent, true).apply { gravity = Gravity.CENTER; background = rect(Th.p.accent, dp(8).toFloat()) }, lp(dp(40), dp(40)).apply { rightMargin = dp(12) }) else addView(ImageView(context).apply { setImageDrawable(Icon(icon, Th.p.onAccent)); background = rect(Th.p.accent, dp(8).toFloat()); setPadding(dp(8), dp(8), dp(8), dp(8)) }, lp(dp(40), dp(40)).apply { rightMargin = dp(12) })
        addView(col { addView(label(name, 15f, bold = true)); addView(label(sub, 13f, Th.p.muted)) }, lp(0, WC, 1f)); if (done) addView(ImageView(context).apply { setImageDrawable(Icon("check", Th.p.ink)); contentDescription = null }, lp(dp(20), dp(20))); setOnClickListener { f() } })
    private var flow: Flow? = null; private fun addView2(v: View) { flow!!.addView(v) }
    private fun hub() = page("Perspectiva") { val seen = prefs.getStringSet("vistas", emptySet())!!
        addView(cat(R.drawable.gata_tricolor, "Vamos dar profundidade?", if (intent.hasExtra("w")) "Mexa na figura e leve a guia dela para o seu desenho." else "Mexa nas figuras, treine e leve a guia para o papel."), lp(MP, WC)); val cw = width(280)
        flow = Flow(context, dp(10)); for ((i, l) in lessons.withIndex()) { own[l.name] = l.short + " Lição com figura que se mexe."; card(cw, "", "${i + 1}", l.name, l.short, "$i" in seen) { go("L$i") } }; addView(flow, lp(MP, WC))
        addView(label("Exercícios", 18f, bold = true).apply { setPadding(dp(4), dp(22), 0, dp(10)) }); flow = Flow(context, dp(10)); for (k in DrillView.Kind.values()) { own[k.label] = k.short; val n = prefs.getInt("vezes${k.name}", 0); card(cw, k.icon, null, k.label, if (n == 0) k.short else "Melhor erro médio: ${num(prefs.getFloat("melhor${k.name}", 0f))}${k.unit}, em $n ${if (n == 1) "vez" else "vezes"}", false) { go("X${k.ordinal}") } }; addView(flow, lp(MP, WC))
        addView(label("Para saber mais", 18f, bold = true).apply { setPadding(dp(4), dp(22), 0, dp(2)) }); addView(label("Páginas que ajudaram a escrever as lições. Abrem no navegador; quase todas estão em inglês.", 13f, Th.p.muted).apply { setPadding(dp(4), 0, 0, dp(6)) })
        flow = Flow(context, dp(4)); for ((n, s, u) in SOURCES) { own[n] = "Abre esta página no navegador."; flow!!.addView(item(n, s, icon = "right") { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: android.content.ActivityNotFoundException) { toast("O aparelho não tem um navegador") } }.apply { contentDescription = n; layoutParams = ViewGroup.LayoutParams(cw, WC) }) }; addView(flow, lp(MP, WC)) }
    private fun num(v: Float) = "%.1f".format(java.util.Locale("pt", "BR"), v)

    /* ---------- moldura das lições e exercícios: figura e texto lado a lado, ou um sobre o outro ---------- */
    private fun frame(title: String, v: View, side: LinearLayout.() -> Unit) { val m = resources.displayMetrics; val land = m.widthPixels > m.heightPixels
        val panel = ScrollView(this).apply { setBackgroundColor(Th.p.panel); isFillViewport = true; addView(col { setPadding(dp(8), dp(8), dp(8), dp(20)); side() }) }
        setContentView(col { setBackgroundColor(Th.p.bg); addView(row { setPadding(dp(8), dp(4), dp(12), dp(4)); addView(icon("left", "Voltar") { go("") }); addView(label(title, 20f, bold = true).apply { setPadding(dp(8), 0, 0, 0); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(0, WC, 1f)); addView(tutorial()) }, lp(MP, WC))
            addView(if (land) row { gravity = Gravity.FILL; addView(v, lp(0, MP, 1f)); addView(panel, lp(dp(340), MP)) } else col { addView(v, lp(MP, 0, 1f)); addView(panel, lp(MP, (m.heightPixels * .42f).roundToInt())) }, lp(MP, 0, 1f)) }) }
    private fun LinearLayout.para(t: String, size: Float = 15f, col: Int = Th.p.text) = addView(label(t, size, col).apply { setPadding(dp(10), dp(4), dp(10), dp(6)); setLineSpacing(0f, 1.12f) }, lp(MP, WC))
    /** Aviso em destaque, com título. */
    private fun LinearLayout.note(h: String, t: String) = addView(col { background = rect(Th.p.raised, dp(8).toFloat(), Th.p.line); setPadding(dp(12), dp(8), dp(12), dp(10)); addView(label(h, 13f, Th.p.ink, true)); addView(label(t, 14f).apply { setLineSpacing(0f, 1.1f) }) }, lp(MP, WC).apply { setMargins(dp(8), dp(6), dp(8), dp(4)) })

    private fun lesson(i: Int) { val l = lessons[i]; val marks = ArrayList<() -> Unit>(); val say = label("", 15f, bold = true).apply { background = rect(Th.soft(60), dp(8).toFloat()); setPadding(dp(12), dp(9), dp(12), dp(9)); minLines = 2; gravity = Gravity.CENTER_VERTICAL }
        prefs.edit().putStringSet("vistas", prefs.getStringSet("vistas", emptySet())!! + "$i").apply()
        val v = FigView(this, l.fig()) { f -> if (say.text.toString() != f.say) say.text = f.say }; fig = v
        frame("${i + 1}. ${l.name}", v) { addView(say, lp(MP, WC).apply { setMargins(dp(8), 0, dp(8), dp(4)) }); val f = v.fig; val knobs = col()
            fun slider() { knobs.removeAllViews(); if (f.knob.isNotEmpty()) knobs.addView(Fill(context, f.knob, f.range.start, f.range.endInclusive, if (f.turn == 0f) (if (f is FigPeople) 155f else 1f) else f.turn) { f.turn = it; v.redo() }) }
            if (f.pick.isNotEmpty()) addView(segs(f.pick, { f.at }, marks) { f.at = it; f.picked(); slider(); v.redo() }); addView(knobs, lp(MP, WC)); slider()
            para(l.text); note("Experimente", l.play); note("Erro comum", l.slip); note("Para praticar", l.task)
            addView(btn("Praticar no desenho", true) { practice(l, v) }, lp(MP, WC).apply { setMargins(dp(8), dp(10), dp(8), dp(4)) })
            addView(row { addView(btn("Anterior") { go("L${i - 1}") }.apply { visibility = if (i > 0) View.VISIBLE else View.INVISIBLE }, lp(0, WC, 1f, dp(4))); addView(btn(if (i < lessons.size - 1) "Próxima" else "Fazer exercícios") { go(if (i < lessons.size - 1) "L${i + 1}" else "X0") }.apply { maxLines = 1 }, lp(0, WC, 1f, dp(4))) }, lp(MP, WC).apply { setMargins(dp(4), 0, dp(4), 0) }) } }
    /** Aberta por um desenho: devolve a guia da figura para ele. Aberta pelo Estudo: cria uma folha nova com a guia. */
    private fun practice(l: Lesson, v: FigView) { if (v.width == 0) return
        if (intent.hasExtra("w")) { setResult(RESULT_OK, Intent().putExtra(GUIDE, v.guide(intent.getIntExtra("w", 2048), intent.getIntExtra("h", 2048)).encode())); finish(); return }
        val m = resources.displayMetrics; val w = m.widthPixels; val h = m.heightPixels
        try { val s = Studies.create(root, Ex.PERSPECTIVA, System.currentTimeMillis()); s.title = "Perspectiva: " + l.name.lowercase(); s.more["w"] = "$w"; s.more["h"] = "$h"; s.save(); GuideDesk.write(GuideDesk.file(s.art), v.guide(w, h)); startActivity(PoseRun.edit(this, s, null)) } catch (e: java.io.IOException) { toast("Não consegui criar o estudo. Confira o espaço livre no aparelho.") } }

    private fun exercise(k: DrillView.Kind) { val marks = ArrayList<() -> Unit>(); val out = col(); var undo: View? = null; var redo: () -> Unit = {}; val v = DrillView(this, k) { redo() }; drill = v
        redo = { undo?.let { it.isEnabled = v.canUndo; it.alpha = if (v.canUndo) 1f else .45f }; out.removeAllViews(); v.score?.let { s -> out.addView(col { background = rect(Th.soft(60), dp(8).toFloat()); setPadding(dp(12), dp(10), dp(12), dp(10)); addView(label("Erro médio: ${num(s.mean)}${k.unit}", 18f, bold = true)); addView(label(Drill.say(s.mean, k.good), 14f)); for (t in s.lines) addView(label(t, 14f, Th.p.muted)) }, lp(MP, WC).apply { setMargins(dp(8), dp(8), dp(8), 0) }) } }
        frame(k.label, v) { if (k.pick.isNotEmpty()) addView(segs(k.pick, { v.at }, marks) { v.at = it; v.fresh() }); para(k.ask)
            addView(row { if (v.draws) undo = btn("Desfazer linha") { v.undo() }.also { addView(it, lp(0, WC, 1f, dp(4))) }; addView(btn("Conferir", true) { val e = v.check(); if (e != null) toast(e) else keep(k, v.score!!.mean) }, lp(0, WC, 1f, dp(4))) }, lp(MP, WC).apply { setMargins(dp(4), 0, dp(4), 0) })
            addView(out, lp(MP, WC)); addView(btn("Outro exercício") { v.fresh() }, lp(MP, WC).apply { setMargins(dp(8), dp(8), dp(8), dp(4)) }); note("Dica", k.tip); redo() } }
    private fun keep(k: DrillView.Kind, mean: Float) { val n = prefs.getInt("vezes${k.name}", 0); val o = prefs.getFloat("melhor${k.name}", Float.MAX_VALUE); prefs.edit().putInt("vezes${k.name}", n + 1).putFloat("melhor${k.name}", min(o, mean)).apply() }
}
