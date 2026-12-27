import app.nanquim.engine.*
import java.io.File

/** Base do Estudo: cronômetro e registro. */
fun main() {
    var bad = 0; fun ok(n: String, c: Boolean) { println((if (c) "ok   " else "FALHA ") + n); if (!c) bad++ }
    run { val c = Clock(longArrayOf(30_000, 30_000)); ok("começa parado", c.paused && c.left(500) == 30_000L); c.resume(1000); ok("conta para trás", c.left(6000) == 25_000L)
        c.pause(6000); ok("pausa não gasta tempo", c.left(99_000) == 25_000L && c.tick(99_000) == Clock.Ev.NADA); c.resume(100_000); ok("continua de onde parou", c.left(101_000) == 24_000L)
        ok("avisa quando faltam 10 s, uma vez só", c.tick(115_000) == Clock.Ev.FALTA_POUCO && c.tick(115_200) == Clock.Ev.NADA); ok("troca de bloco sozinho", c.tick(125_100) == Clock.Ev.BLOCO && c.idx == 1); ok("o atraso da consulta não rouba tempo do bloco seguinte", c.left(125_100) == 29_900L)
        ok("pular no último encerra", c.skip(130_000) == Clock.Ev.FIM && c.over); ok("soma o tempo trabalhado: ${c.worked(500_000)}", c.worked(500_000) == 35_000L); ok("depois do fim nada muda", c.skip(1) == Clock.Ev.NADA && c.tick(900_000) == Clock.Ev.NADA) }
    run { val c = Clock(longArrayOf(1000, 1000, 1000)); c.resume(0); ok("app travado por 2,5 s: chega no 3º bloco", c.tick(2500) == Clock.Ev.BLOCO && c.idx == 2 && c.left(2500) == 500L); ok("e termina com 3 s", c.tick(9000) == Clock.Ev.FIM && c.worked(9000) == 3000L) }
    run { val c = Clock(longArrayOf(60_000, 60_000)); c.resume(0); c.pause(10_000); c.skip(20_000); ok("pular em pausa continua em pausa", c.paused && c.idx == 1 && c.left(50_000) == 60_000L && c.worked(50_000) == 10_000L) }
    run { val c = Clock(longArrayOf(0)); c.resume(0); ok("sem limite conta para cima e não acaba", c.shown(7_200_000) == 7_200_000L && c.tick(7_200_000) == Clock.Ev.NADA && !c.over) }
    ok("relógio na tela", Studies.clock(59_001, true) == "1:00" && Studies.clock(59_999, false) == "0:59" && Studies.clock(3_661_000, false) == "1:01:01"); ok("duração por extenso", Studies.dur(45_900) == "45 s" && Studies.dur(200_000) == "3 min 20 s" && Studies.dur(3_900_000) == "1 h 5 min" && Studies.dur(120_000) == "2 min")
    val root = File(System.getProperty("java.io.tmpdir"), "estudo${System.nanoTime()}"); try {
        val a = Studies.create(root, Ex.LIVRE, 1000); val b = Studies.create(root, Ex.MEMORIA, 1000); ok("dois no mesmo instante não se misturam", a.dir != b.dir)
        a.title = "Mão = ação: 50% é #1"; a.refName = "foto ção.jpg"; a.ms = 1234; a.save(); b.at = 2000; b.more["dicas"] = "2"; b.open = false; b.save(); val l = Studies.list(root)
        ok("lista do mais novo ao mais velho", l.map { it.at } == listOf(2000L, 1000L)); ok("acentos e símbolos voltam iguais", l[1].title == a.title && l[1].refName == a.refName && l[1].ms == 1234L && l[1].open); ok("dados do exercício e tipo", l[0].kind == Ex.MEMORIA && l[0].more["dicas"] == "2" && !l[0].open)
        File(a.dir, "dados.txt").writeText("lixo"); ok("sem dados e sem desenho some da lista", Studies.list(root).size == 1); a.art.writeText("x"); ok("sem dados mas com desenho continua na lista", Studies.list(root).size == 2)
        ok("não abre pasta de fora", Studies.open(root, "..") == null && Studies.open(root, b.dir.name) != null); b.delete(); ok("excluir tira só aquele", Studies.list(root).size == 1)
    } finally { root.deleteRecursively() }
    println(if (bad == 0) "TUDO CERTO" else "$bad FALHAS"); if (bad > 0) System.exit(1)
}
