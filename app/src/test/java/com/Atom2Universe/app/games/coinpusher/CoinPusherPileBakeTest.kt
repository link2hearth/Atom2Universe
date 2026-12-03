package com.Atom2Universe.app.games.coinpusher

import org.junit.Test
import java.io.DataOutputStream
import java.io.File

/**
 * Banc (exclu par défaut) : emballe un tas calculé sur le PC (coinpusher_bench ... bake) dans l'asset de l'appli.
 *   1. ./gradlew testDebugUnitTest -PbancsMesure --tests "*CoinPusherLevelDumpTest"      (écrit app/build/coinpusher/level_game_*.txt)
 *   2. coinpusher_bench.exe level_game_<machine>.txt bake tas_<machine>.txt 900            (construction : en-tête du banc, version PC)
 *   3. mettre tas_<machine>.txt dans app/build/coinpusher/, puis
 *      ./gradlew testDebugUnitTest -PbancsMesure --tests "*CoinPusherPileBakeTest"        (écrit assets/coinpusher/tas_<machine>.bin)
 * À refaire dès que la machine ou son tas de départ change : l'appli ignore un tas dont l'empreinte ne correspond plus
 * et le recalcule alors sur la tablette.
 */
class CoinPusherPileBakeTest {
    @Test fun pack() {
        val dir = File("build/coinpusher")
        for (m in CpMachine.entries.filter { it.casino }) {
            val src = File(dir, "tas_${m.id}.txt").takeIf { it.isFile } ?: continue
            val level = CpLevels.build(m, seed = CpLevels.CASINO_SEED)
            val rows = src.readLines().filter { it.isNotBlank() }.map { l -> l.trim().split(' ').map { it.toFloat() } }
            val out = File("src/main/assets/coinpusher/tas_${m.id}.bin")
            out.parentFile.mkdirs()
            DataOutputStream(out.outputStream().buffered()).use { o ->
                o.writeInt(CoinPusherSim.PILE_VERSION); o.writeInt(CoinPusherSim.pileKeyOf(level))
                o.writeInt(rows.size)
                rows.forEach { r -> r.forEach { o.writeFloat(it) } }
                o.writeInt(0)
            }
            println("tas emballé : ${m.id}, ${rows.size} pièces -> ${out.path}")
        }
    }
}
