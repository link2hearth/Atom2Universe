package com.Atom2Universe.app.games.roguelike

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Garde-fou de la mise en scène des combats : pour chaque type de combat (un à trois ennemis de
 * chaque espèce, zéro à cinq compagnons) et chaque forme d'écran, personne n'en couvre un autre,
 * personne ne se tient dans la zone des jauges, et tout le monde reste dans la scène.
 */
class DgFormationTest {
    private val art = DgArt { path -> File("src/main/assets/$path").takeIf { it.exists() }?.readText() ?: "" }

    private class Box(val name: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun touches(o: Box) = left < o.right && o.left < right && top < o.bottom && o.top < bottom
    }

    private fun box(name: String, spot: DgFormation.Spot, size: DgFormation.Size) =
        Box(name, spot.x - size.half, spot.y - size.height, spot.x + size.half, spot.y + size.below)

    /** Écrans en pixels du jeu : tablette et téléphone, debout et couchés. */
    private val screens = listOf(360 to 575, 360 to 640, 360 to 800, 575 to 360, 640 to 360, 800 to 360)

    private fun stage(w: Int, h: Int): DgFormation.Stage {
        val landscape = w > h
        return DgFormation.Stage(w, 30, h - if (landscape) 80 else 144, landscape)
    }

    @Test fun nobodyCoversAnybodyNorTheGauges() {
        val problems = ArrayList<String>()
        for ((w, h) in screens) {
            val st = stage(w, h)
            val gauge = Box("jauges", st.gaugeLeft, st.gaugeTop, st.gaugeRight, st.gaugeBottom)
            // L'anneau de parade, à son plus grand, tient dans la zone des jauges.
            assertTrue("$w×$h : anneau trop grand", st.ringInner * 3.2f <= minOf(st.gaugeRight - st.gaugeLeft, st.gaugeBottom - st.gaugeTop) / 2f)
            assertTrue("$w×$h : anneau trop petit", st.ringInner >= 18f)
            assertTrue("$w×$h : barre trop courte", minOf(st.barAcross, st.barUpright) >= 110f)
            for (type in MonsterType.entries) for (count in 1..3) {
                val types = List(count) { type }
                val sizes = types.indices.map { i ->
                    val body = art.body(type, if (Encounters.isBoss(types, i)) 3 else 2)
                    DgFormation.Size(maxOf(body.halfWidth + 4f, 25f), maxOf(art.height(body), 30f), 26f)
                }
                val spots = DgFormation.enemies(st, sizes, types.indices.firstOrNull { Encounters.isBoss(types, it) })
                val enemies = spots.indices.map { box("${type.name} $it", spots[it], sizes[it]) }
                check("$w×$h, $count ${type.name}", st, enemies, gauge, problems)
                for (box in enemies) if (box.right > st.allyLeft) problems += "$w×$h : ${box.name} chez le héros"
            }
            for (k in 0..5) for (below in listOf(0f, 8f)) {
                val hero = DgFormation.Size(17f, 54f, 0f)
                val companions = List(k) { DgFormation.Size(15f, 44f, below) }
                val spots = DgFormation.allies(st, hero, companions)
                val allies = spots.indices.map { box(if (it == 0) "héros" else "compagnon $it", spots[it], if (it == 0) hero else companions[it - 1]) }
                check("$w×$h, héros + $k", st, allies, gauge, problems)
                for (box in allies) if (box.left < st.enemyRight) problems += "$w×$h : ${box.name} chez les ennemis"
            }
        }
        assertTrue(problems.distinct().take(40).joinToString("\n", "\n"), problems.isEmpty())
    }

    private fun check(scene: String, st: DgFormation.Stage, boxes: List<Box>, gauge: Box, problems: MutableList<String>) {
        for ((i, a) in boxes.withIndex()) {
            if (a.touches(gauge)) problems += "$scene : ${a.name} dans les jauges"
            if (a.left < 0f || a.right > st.w || a.bottom > st.bottom - DgFormation.STRIP || a.top < st.top)
                problems += "$scene : ${a.name} sort de la scène"
            if (a.bottom - (a.bottom - a.top) < st.top) problems += "$scene : ${a.name} trop haut"
            for (b in boxes.drop(i + 1)) if (a.touches(b)) problems += "$scene : ${a.name} sur ${b.name}"
        }
    }

    /** Les pieds de chacun sont sur le sol, pas sur le mur du fond. */
    @Test fun everybodyStandsOnTheFloor() {
        for ((w, h) in screens) {
            val st = stage(w, h)
            val small = DgFormation.Size(25f, 30f, 26f)
            for (count in 1..3) for (spot in DgFormation.enemies(st, List(count) { small }, 0.takeIf { count == 3 }))
                assertTrue("$w×$h : un ennemi sur le mur", spot.y >= st.floorY + 6f)
            for (k in 0..5) for (spot in DgFormation.allies(st, DgFormation.Size(17f, 54f, 0f), List(k) { DgFormation.Size(15f, 44f, 8f) }))
                assertTrue("$w×$h : un allié sur le mur", spot.y >= st.floorY + 6f)
        }
    }
}
