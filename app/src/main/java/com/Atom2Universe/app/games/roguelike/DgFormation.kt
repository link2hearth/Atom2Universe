package com.Atom2Universe.app.games.roguelike

import kotlin.math.max
import kotlin.math.min

/**
 * La mise en scène d'un combat : où se tient chacun selon le nombre d'ennemis (un, deux, trois avec
 * leur chef) et de compagnons du héros (doubles du mage, pantins du nécromancien), et la zone
 * réservée aux jauges (barre de frappe, anneau de parade), où personne ne se tient.
 *
 * Écran debout : les jauges dans un bandeau en haut de la scène, les deux camps dessous. Écran
 * couché : les jauges dans une colonne au milieu, un camp de chaque côté. Dans un camp, les
 * combattants sont rangés en colonnes, de la plus proche de l'adversaire à la plus lointaine ;
 * deux combattants d'une même colonne sont écartés pour que la vie de celui du haut ne tombe pas
 * sur la tête de celui du bas.
 */
internal object DgFormation {
    /** Le bandeau des états du héros, au pied de la scène : personne ne s'écrit dessus. */
    const val STRIP = 14
    /** L'anneau de parade part à 3,2 fois son rayon de repos : son diamètre de départ, en rayons. */
    private const val RING_SPAN = 6.4f

    /** Ce qu'un combattant occupe : demi-largeur, hauteur du corps, et la place de ce qui s'écrit sous ses pieds. */
    class Size(val half: Float, val height: Float, val below: Float)

    /** Les pieds d'un combattant. */
    class Spot(val x: Float, val y: Float)

    private class Slot(val who: Int, val v: Float)

    /** Les zones d'une scène de [w] de large, entre [top] et [bottom]. */
    class Stage(val w: Int, val top: Int, val bottom: Int, val landscape: Boolean) {
        /** La ligne d'horizon : le sol commence là. */
        val floorY: Int
        val gaugeLeft: Float
        val gaugeTop: Float
        val gaugeRight: Float
        val gaugeBottom: Float
        val gaugeX get() = (gaugeLeft + gaugeRight) / 2f
        val gaugeY get() = (gaugeTop + gaugeBottom) / 2f
        /** Le rayon de repos de l'anneau de parade : il tient en entier dans la zone des jauges. */
        val ringInner: Float
        /** La longueur de la barre de frappe, en travers puis en hauteur. */
        val barAcross: Float
        val barUpright: Float
        /** Aucun corps ne monte plus haut, rien ne s'écrit plus bas. */
        val areaTop: Float
        val areaBottom: Float
        /** Deux grands dans une colonne peuvent monter jusque-là : sous les jauges, sans marge. */
        val hardTop: Float
        val enemyLeft: Float
        val enemyRight: Float
        val enemyCenter: Float
        val allyLeft: Float
        val allyRight: Float
        val allyCenter: Float
        /** La ligne des pieds de qui est seul dans sa colonne, et l'écart de ceux qui sont deux. */
        val mid: Float
        val spread: Float

        init {
            val h = (bottom - top).toFloat()
            if (landscape) {
                val column = (w * .24f).coerceIn(132f, 160f)
                gaugeLeft = w / 2f - column / 2f; gaugeRight = w / 2f + column / 2f
                gaugeTop = top + 4f; gaugeBottom = bottom - STRIP - 2f
                ringInner = min(24f, (column - 6f) / RING_SPAN)
                barAcross = column - 8f; barUpright = min(h * .8f, 200f)
                areaTop = top + 16f; hardTop = top + 4f
                enemyLeft = 6f; enemyRight = gaugeLeft - 2f; enemyCenter = enemyRight - 72f
                allyLeft = gaugeRight + 2f; allyRight = w - 6f; allyCenter = allyLeft + 72f
                floorY = top + (h * .34f).toInt()
            } else {
                val band = (h * .30f).coerceIn(128f, 156f)
                gaugeLeft = 6f; gaugeRight = w - 6f
                gaugeTop = top + 22f; gaugeBottom = gaugeTop + band
                ringInner = min(24f, (band - 6f) / RING_SPAN)
                barAcross = min(w * .66f, 240f); barUpright = band - 6f
                areaTop = gaugeBottom + 12f; hardTop = gaugeBottom + 2f
                enemyLeft = 4f; enemyRight = w / 2f - 8f; enemyCenter = w * .27f
                allyLeft = w / 2f + 8f; allyRight = w - 4f; allyCenter = w * .73f
                floorY = top + (h * .40f).toInt()
            }
            areaBottom = bottom - STRIP - 3f
            mid = floorY + (areaBottom - 26f - floorY) * .55f
            spread = ((areaBottom - areaTop) * .2f).coerceIn(46f, 84f)
        }
    }

    /**
     * Les ennemis. Seul : au milieu. À deux : en biais, le premier devant. À trois : le chef
     * ([lead]) derrière, au milieu, ses deux gardes devant lui, en haut et en bas ; s'ils sont trop
     * grands pour tenir l'un sous l'autre, tous les trois en biais.
     */
    fun enemies(stage: Stage, sizes: List<Size>, lead: Int?): List<Spot> {
        val columns: List<List<Slot>> = when (sizes.size) {
            0 -> return emptyList()
            1 -> listOf(listOf(Slot(0, 0f)))
            2 -> listOf(listOf(Slot(0, .45f)), listOf(Slot(1, -.45f)))
            3 -> {
                val chief = lead ?: 0
                val (a, b) = sizes.indices.filter { it != chief }
                val room = (stage.areaBottom - sizes[b].below) - max(stage.hardTop + sizes[a].height, stage.floorY + 6f)
                if (room >= sizes[b].height + sizes[a].below + 2f) listOf(listOf(Slot(a, -1f), Slot(b, 1f)), listOf(Slot(chief, 0f)))
                else listOf(listOf(Slot(a, .6f)), listOf(Slot(b, -.6f)), listOf(Slot(chief, 0f)))
            }
            else -> sizes.indices.chunked(2).map { pair -> if (pair.size == 2) listOf(Slot(pair[0], -1f), Slot(pair[1], 1f)) else listOf(Slot(pair[0], 0f)) }
        }
        return arrange(stage, sizes, columns, true, stage.spread)
    }

    /**
     * Le héros (rang 0 du résultat) et ses compagnons. Un compagnon : devant lui. Deux : devant, en
     * haut et en bas. Trois : le troisième derrière. Quatre : deux devant, deux derrière, le héros
     * au milieu. Cinq : le cinquième en pointe. Perdre le dernier compagnon ne déplace presque
     * personne.
     */
    fun allies(stage: Stage, hero: Size, companions: List<Size>): List<Spot> {
        val k = companions.size
        val columns = buildList {
            if (k >= 5) add(listOf(Slot(5, 0f)))
            if (k == 1) add(listOf(Slot(1, 0f))) else if (k >= 2) add(listOf(Slot(1, -1f), Slot(2, 1f)))
            add(listOf(Slot(0, 0f)))
            if (k == 3) add(listOf(Slot(3, 0f))) else if (k >= 4) add(listOf(Slot(3, -1f), Slot(4, 1f)))
            var next = 6
            while (next <= k) {
                add(if (next < k) listOf(Slot(next, -1f), Slot(next + 1, 1f)) else listOf(Slot(next, 0f)))
                next += 2
            }
        }
        return arrange(stage, listOf(hero) + companions, columns, false, min(stage.spread, 50f))
    }

    /** Pose les colonnes côte à côte dans leur camp, puis écarte ceux d'une même colonne. */
    private fun arrange(stage: Stage, sizes: List<Size>, columns: List<List<Slot>>, enemySide: Boolean, spread: Float): List<Spot> {
        val left = if (enemySide) stage.enemyLeft else stage.allyLeft
        val right = if (enemySide) stage.enemyRight else stage.allyRight
        val widths = columns.map { column -> column.maxOf { sizes[it.who].half } * 2f }
        var gap = 10f
        // Un camp trop plein se resserre plutôt que de déborder chez l'adversaire.
        if (columns.size > 1) gap = min(gap, (right - left - widths.sum()) / (columns.size - 1))
        val total = widths.sum() + gap * (columns.size - 1)
        val centre = if (enemySide) stage.enemyCenter else stage.allyCenter
        val start = (centre - total / 2f).coerceIn(left, max(left, right - total))
        val xs = FloatArray(sizes.size); val ys = FloatArray(sizes.size)
        // La première colonne est celle qui fait face à l'adversaire.
        var edge = if (enemySide) start + total else start
        for ((i, column) in columns.withIndex()) {
            val x = if (enemySide) edge - widths[i] / 2f else edge + widths[i] / 2f
            edge += (widths[i] + gap) * if (enemySide) -1f else 1f
            val order = column.sortedBy { it.v }
            val feet = FloatArray(order.size) { stage.mid + order[it].v * spread }
            fun need(j: Int) = sizes[order[j].who].height + sizes[order[j - 1].who].below + 2f
            for (j in 1 until order.size) {
                val missing = need(j) - (feet[j] - feet[j - 1])
                if (missing > 0f) { feet[j - 1] -= missing / 2f; feet[j] += missing / 2f }
            }
            // Dans la zone : d'abord rien sous le bas, puis rien au-dessus du haut ni sur le mur.
            for (j in order.indices.reversed()) {
                val limit = if (j == order.lastIndex) stage.areaBottom - sizes[order[j].who].below else feet[j + 1] - need(j + 1)
                feet[j] = min(feet[j], limit)
            }
            for (j in order.indices) {
                val limit = if (j == 0) max(stage.areaTop + sizes[order[j].who].height, stage.floorY + 6f) else feet[j - 1] + need(j)
                feet[j] = max(feet[j], limit)
            }
            // Trop serrés : la colonne remonte dans la marge laissée sous les jauges.
            val over = feet[order.lastIndex] - (stage.areaBottom - sizes[order.last().who].below)
            if (over > 0f) {
                val lift = min(over, min(stage.areaTop - stage.hardTop, feet[0] - (stage.floorY + 6f)))
                if (lift > 0f) for (j in order.indices) feet[j] -= lift
            }
            for (j in order.indices) { xs[order[j].who] = x; ys[order[j].who] = feet[j] }
        }
        return List(sizes.size) { Spot(xs[it], ys[it]) }
    }
}
