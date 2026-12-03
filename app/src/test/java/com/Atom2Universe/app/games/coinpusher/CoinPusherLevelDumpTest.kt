package com.Atom2Universe.app.games.coinpusher

import org.junit.Test
import java.io.File

/**
 * Banc (exclu par défaut) : écrit les vrais niveaux dans app/build/coinpusher/level_<machine>.txt
 * pour le banc natif coinpusher_bench lancé sur la tablette.
 * ./gradlew testDebugUnitTest -PbancsMesure --tests "*CoinPusherLevelDumpTest"
 */
class CoinPusherLevelDumpTest {
    @Test fun dump() {
        CpMachine.entries.forEach { m ->
            // level_game_<machine> : départ réel du jeu.
            dump(m, CpLevels.build(m, seed = 1), "level_game_${m.id}")
        }
    }

    private fun dump(machine: CpMachine, level: CpLevel, name: String) {
        val out = StringBuilder()
        fun line(tag: String, a: FloatArray) { out.append(tag).append(' ').append(a.size); a.forEach { out.append(' ').append(it) }; out.append('\n') }
        line("params", level.paramsArray())
        line("boxes", level.boxesArray())
        line("pushers", level.pushersArray())
        line("coins", FloatArray(level.coins.size * 8).also { a ->
            level.coins.forEachIndexed { i, c ->
                val o = i * 8
                a[o] = c.x; a[o + 1] = c.y; a[o + 2] = c.z; a[o + 3] = c.qx; a[o + 4] = c.qy; a[o + 5] = c.qz; a[o + 6] = c.qw; a[o + 7] = c.type.toFloat()
            }
        })
        // Tours de pièces empilées : x, pied, z, nombre de pièces, type.
        line("towers", FloatArray(level.towers.size * 5).also { a ->
            level.towers.forEachIndexed { i, t -> a[i * 5] = t.x; a[i * 5 + 1] = t.y0; a[i * 5 + 2] = t.z; a[i * 5 + 3] = t.n.toFloat(); a[i * 5 + 4] = t.type.toFloat() }
        })
        line("drop", floatArrayOf(level.dropY, level.dropZ, level.halfWidth))
        level.board?.let { b -> line("board", level.boardArray() + floatArrayOf(b.entryY, b.zMid)) }
        line("settle", floatArrayOf(if (level.settled) 0f else 1f))
        val f = File("build/coinpusher/$name.txt")
        f.parentFile.mkdirs()
        f.writeText(out.toString())
        println("level -> ${f.absolutePath}")
    }
}
