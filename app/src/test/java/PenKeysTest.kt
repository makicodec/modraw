import app.nanquim.engine.*
fun main() {
    var tool = "t:Lápis"; val once = ArrayList<String>(); var bad = 0
    val k = PenKeys(object : PenKeys.Host { override fun state(): Any = tool; override fun restore(s: Any) { tool = s as String }; override fun matches(a: String) = tool == a; override fun apply(a: String) { tool = a }; override fun home() = "t:Caneta"; override fun once(a: String) { once.add(a) } })
    fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    val b1 = setOf("B1"); val none = setOf<String>()
    k.motion(b1, 0, false); k.motion(none, 120, false); ok("clique liga a borracha", tool == "t:Borracha")
    k.motion(b1, 1000, false); k.motion(none, 1100, false); ok("outro clique volta ao lápis", tool == "t:Lápis")
    k.motion(b1, 2000, false); k.stroke(); k.motion(none, 2200, true); ok("no meio do traço nada muda", tool == "t:Borracha"); k.flush(); ok("segurar e desenhar volta ao soltar", tool == "t:Lápis")
    k.motion(b1, 3000, false); k.motion(none, 4000, false); ok("segurar sem desenhar volta", tool == "t:Lápis")
    k.motion(b1, 5000, true); k.motion(none, 5100, true); ok("clique durante o traço espera", tool == "t:Lápis"); k.flush(); ok("clique durante o traço vale depois", tool == "t:Borracha"); tool = "t:Pincel"
    k.motion(b1, 6000, false); k.motion(none, 6100, false); k.motion(b1, 6500, false); k.motion(none, 6600, false); ok("volta para a ferramenta escolhida por último", tool == "t:Pincel")
    k.keys[0].mode = 1; k.motion(b1, 7000, false); k.stroke(); k.motion(none, 9000, false); ok("modo alternar permanece", tool == "t:Borracha"); k.motion(b1, 9500, false); k.motion(none, 9600, false); ok("modo alternar volta", tool == "t:Pincel")
    k.keys[0].mode = 2; k.motion(b1, 10000, false); ok("modo segurar liga", tool == "t:Borracha"); k.motion(none, 10050, false); ok("modo segurar volta sempre", tool == "t:Pincel")
    k.keys[1].action = "undo"; k.motion(setOf("B2"), 11000, false); k.motion(none, 11050, false); ok("ação única roda uma vez", once == listOf("undo"))
    k.motion(setOf("E"), 12000, false); ok("ponta borracha", tool == "t:Borracha"); k.motion(none, 12100, false); ok("ponta borracha volta", tool == "t:Pincel")
    k.learn(0, "E"); ok("ensinar tira o sinal dos outros", "E" in k.keys[0].signals && "E" !in k.keys[2].signals)
    k.keys[1].action = "t:pick"; k.key("K309", true, 13000, false); ok("botão que chega como tecla", tool == "t:pick"); k.key("K309", false, 14000, false); ok("tecla solta volta", tool == "t:Pincel")
    k.keys[0].mode = 0; tool = "t:Borracha"; k.motion(setOf("E"), 15000, false); k.motion(none, 15100, false); ok("já na borracha: clique vai para o desenho", tool != "t:Borracha")
    val e = k.encode(); val k2 = PenKeys(object : PenKeys.Host { override fun state(): Any = 0; override fun restore(s: Any) {}; override fun matches(a: String) = false; override fun apply(a: String) {}; override fun home() = ""; override fun once(a: String) {} }); k2.decode(e); ok("salvar e ler", k2.encode() == e)
    println(if (bad == 0) "TUDO OK" else "$bad falhas"); if (bad > 0) System.exit(1)
}
