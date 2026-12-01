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
            // level_<machine> : sans tours, pour fabriquer le tas ; level_game_<machine> : départ réel du jeu (tas + tours).
            dump(m, CpLevels.build(m, seed = 1, withTowers = false), "level_${m.id}")
            val pile = m.pileAsset?.let { File("src/main/assets/$it") }?.takeIf { it.exists() }?.readText()?.let(CpLevels::parsePile)
            dump(m, CpLevels.build(m, seed = 1, pile = pile), "level_game_${m.id}")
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
        line("drop", floatArrayOf(level.dropY, level.dropZ, level.halfWidth))
        level.board?.let { b -> line("board", level.boardArray() + floatArrayOf(b.entryY, b.zMid)) }
        val f = File("build/coinpusher/$name.txt")
        f.parentFile.mkdirs()
        f.writeText(out.toString())
        println("level -> ${f.absolutePath}")
    }
}
