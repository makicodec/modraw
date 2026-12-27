package app.nanquim.engine

import java.util.Random

/** Todos os módulos com exercícios e o treino do dia. */
object Trainer {
    val mods by lazy { listOf(TrainPersp.mod, TrainLine.mod, TrainEye.mod, TrainLight.mod, TrainColor.mod, TrainFigure.mod, TrainFrame.mod, TrainStyle.mod) }
    fun of(id: String?) = mods.firstOrNull { it.id == id }
    fun find(id: String): Pair<Mod, Exer>? { for (m in mods) m.all.firstOrNull { it.id == id }?.let { return m to it }; return null }
    /** Seis exercícios, um de cada módulo sorteado, com um de perspectiva sempre. O mesmo dia dá sempre a mesma lista. */
    fun daily(day: Long, n: Int = 6): List<Exer> { val r = Random(day * 7919 + 13); val rest = mods.drop(1).toMutableList().also { it.shuffle(r) }.take(n - 1); return (listOf(TrainPersp.mod) + rest).map { m -> val l = m.all.filter { it.id !in NEEDS_PEN }; l[r.nextInt(l.size)] }.toMutableList().also { it.shuffle(r) } }
    /** Estes só funcionam com a caneta, então não entram no treino do dia. */
    val NEEDS_PEN = setOf("pressao", "firme")
}
