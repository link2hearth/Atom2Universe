package com.Atom2Universe.app.games.motocross

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Banc de mesure (exclu par défaut) : le robot doit finir chaque piste, et repartir de chacun
 * de ses points de passage. À relancer après tout réglage de la moto ou d'une piste :
 * `./gradlew testDebugUnitTest -PbancsMesure --tests "*MotoRobotBench*"`
 * Rapport dans `app/build/outputs/motocross/robot.txt` : il sert aussi à caler les médailles.
 */
class MotoRobotBench {

    @Test
    fun leRobotFinitChaquePisteEtRepartDeChaquePoint() {
        val report = StringBuilder()
        var failures = 0
        for ((index, entry) in MotoCatalog.tracks.withIndex()) {
            val track = MotoTracks.all[index]()
            val robot = MotoRobot(track)
            val full = robot.run(0, track.finish.x, 240f)
            report.append("%s : %.0f m, robot %s en %.1f s (or %.0f s, argent %.0f s)\n".format(
                entry.id, track.finish.x, if (full.finished) "arrive" else "ÉCHOUE à %.0f m".format(full.reached),
                full.seconds, entry.gold, entry.silver))
            if (!full.finished) failures++
            for (c in 1 until track.checkpoints.size) {
                val goal = if (c + 1 < track.checkpoints.size) track.checkpoints[c + 1].x else track.finish.x
                val leg = robot.run(c, goal, 90f)
                report.append("   point %d (%.0f m) : %s en %.1f s\n".format(c, track.checkpoints[c].x,
                    if (leg.finished) "ok" else "ÉCHEC à %.0f m".format(leg.reached), leg.seconds))
                if (!leg.finished) failures++
            }
        }
        File("build/outputs/motocross").apply { mkdirs() }.resolve("robot.txt").writeText(report.toString())
        println(report)
        assertTrue("$failures passage(s) infaisable(s) :\n$report", failures == 0)
    }
}
