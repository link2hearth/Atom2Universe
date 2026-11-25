package com.Atom2Universe.app.games.motocross

import kotlin.random.Random

/**
 * Les courses sans fin : des passages tirés au sort ([MotoPassages]), de plus en plus durs, avec
 * un point de passage sur le plat entre deux. Le même [seed] redonne toujours la même piste, ce
 * qui permet de reprendre une course interrompue.
 *
 * Deux courses qui ne se mélangent jamais : la rapide (bosses, sauts, loopings, à pleine vitesse)
 * et le trial ([trial] : rebords, rondins, caisses, au pas d'un bout à l'autre). Sur une même
 * piste, on garde toujours la même allure.
 */
internal object MotoEndless {

    /** Assez de passages pour qu'on ne voie jamais le bout : plusieurs kilomètres. */
    const val PASSAGES = 90
    /** Les vies : chaque chute en coûte une, la course s'arrête à la dernière. */
    const val LIVES = 3

    /** Ce que chaque passage fait gagner (ou perdre) en hauteur, mesuré une fois à mi-intensité. */
    private val rise: FloatArray by lazy {
        FloatArray(MotoPassages.all.size) { MotoBuilder().run { MotoPassages.all[it].build(this, .5f); y } }
    }

    /** La course rapide monte jusqu'à [HIGH] mètres, puis dépense sa hauteur jusqu'au niveau du départ. */
    private const val HIGH = 30f

    fun build(seed: Long, trial: Boolean, log: ((String) -> Unit)? = null): MotoTrack = MotoBuilder().run {
        flat(6f)
        var previous = -1
        var climbing = true
        var tense = 0
        for (i in 0 until PASSAGES) {
            // Un tirage par passage : la piste ne dépend pas du nombre total de passages.
            val r = Random(seed * 1_000_003L + i * 7_919L)
            if (y > HIGH) climbing = false else if (y < 0f) climbing = true
            // Deux ou trois passages qui demandent, puis un qui laisse souffler.
            val rest = i >= 3 && tense >= 2 + (seed + i).mod(2)
            tense = if (rest) 0 else tense + 1
            val index = pick(i, r, previous, trial, if (trial) 0 else if (climbing) 1 else -1, rest)
            previous = index
            val k = intensity(i, r)
            log?.invoke("%s k=%.2f".format(MotoPassages.all[index].id, k))
            MotoPassages.all[index].build(this, k)
            if (trial) { flat(4f + r.nextFloat() * 2f); checkpoint(2f) }
            // Après un grand saut, assez de plat pour se poser avant le drapeau.
            else { flat(8f + r.nextFloat() * 5f); checkpoint(4f) }
        }
        build()
    }

    /** Le niveau le plus dur permis au passage [i] : on apprend à rouler avant de sauter. */
    private fun maxLevel(i: Int, trial: Boolean) =
        if (trial) when { i < 1 -> 1; i < 6 -> 2; else -> 3 }
        else when { i < 3 -> 1; i < 8 -> 2; else -> 3 }

    /**
     * [slope] : 1 pour préférer ce qui monte, -1 ce qui descend, 0 sans préférence.
     * [rest] : un passage de niveau 1, pour souffler.
     */
    private fun pick(i: Int, r: Random, previous: Int, trial: Boolean, slope: Int, rest: Boolean): Int {
        val top = if (rest) 1 else maxLevel(i, trial)
        val all = MotoPassages.all
        // Les passages du niveau le plus haut sortent plus souvent, sans chasser les autres.
        fun weights(avoid: Int) = FloatArray(all.size) { k ->
            val p = all[k]
            if (p.technical != trial || p.level > top || k == avoid) 0f
            else (if (p.level == top) 2f else 1f) * when {
                slope == 0 || kotlin.math.abs(rise[k]) < 1.5f -> 1f
                (rise[k] > 0f) == (slope > 0) -> 3f
                else -> .25f
            }
        }
        var w = weights(previous)
        if (w.sum() == 0f) w = weights(-1)
        var roll = r.nextFloat() * w.sum()
        for (k in w.indices) { roll -= w[k]; if (roll <= 0f && w[k] > 0f) return k }
        return w.indices.last { w[it] > 0f }
    }

    /** L'intensité monte sur les trente premiers passages, avec un peu de hasard autour. */
    private fun intensity(i: Int, r: Random): Float =
        ((i / 30f).coerceAtMost(1f) * .8f + r.nextFloat() * .4f - .1f).coerceIn(0f, 1f)
}
