package app.nanquim.engine

import kotlin.math.*

/**
 * Qualidade do desenho: quantos pontos de verdade cabem em cada ponto da medida escolhida.
 * Um desenho de 2048 com qualidade 2 tem 4096 pontos de lado; pincéis e medidas acompanham, então tudo parece do mesmo tamanho.
 * O número fica guardado nos pontos por polegada (300 vira 600), e por isso o formato .nqm e o tamanho impresso não mudam.
 */
object Fine {
    val LEVELS = floatArrayOf(1f, 1.5f, 2f, 3f, 4f)
    /** Pontos no total: "Alta" fica até HIGH; "Máxima", até MOST, se a memória do aparelho deixar. */
    const val HIGH = 22_000_000L; const val MOST = 40_000_000L
    fun of(dpi: Int): Float { for (b in intArrayOf(300, 72)) for (k in LEVELS) if ((b * k).roundToInt() == dpi) return k; return 1f }
    fun base(dpi: Int): Int = (dpi / of(dpi)).roundToInt().let { if (it == 72) 72 else 300 }
    fun side(v: Int, k: Float) = maxOf(1, (v * k).roundToInt())
    /** A maior qualidade em que o desenho de w × h (na medida escolhida) não passa de tantos pontos. */
    fun best(w: Int, h: Int, most: Long): Float = LEVELS.last { k -> k == 1f || side(w, k).toLong() * side(h, k) <= most && maxOf(side(w, k), side(h, k)) <= 16000 }
    /** nível: 0 normal, 1 alta, 2 máxima; mem = memória que o app pode usar. Na alta cabem ao menos seis camadas cheias (4 bytes por ponto). */
    fun pick(level: Int, w: Int, h: Int, mem: Long): Float = when (level) { 0 -> 1f; 1 -> best(w, h, minOf(HIGH, mem / 26)); else -> best(w, h, minOf(MOST, mem / 13)) }
}
