package com.Atom2Universe.app.games.motocross

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Garde-fous rapides de la moto : elle tient debout, elle roule, chaque départ est sain. */
class MotoSimTest {

    private fun plat(): MotoTrack = MotoBuilder().run { flat(300f); build() }

    @Test
    fun auReposLaMotoNeBougePasEtNeGagnePasDEnergie() {
        val sim = MotoSim(plat())
        val input = MotoSim.Input()
        repeat(480) { sim.step(input) }
        val settled = sim.energy()
        repeat(480 * 3) { sim.step(input) }
        assertFalse(sim.crashed)
        assertTrue("glisse de ${sim.x} m", abs(sim.x) < .05f)
        assertTrue("énergie ${sim.energy()} après $settled", sim.energy() <= settled + 1f)
    }

    @Test
    fun pleinGazSurLePlatLaMotoAccelereSansSeRetourner() {
        val sim = MotoSim(plat())
        val input = MotoSim.Input().apply { throttle = true }
        repeat(480 * 7) { sim.step(input); assertFalse("chute à ${sim.x} m", sim.crashed) }
        assertTrue("vitesse ${sim.speed}", sim.speed in 18f..26f)
        assertTrue("assiette ${sim.angle}", abs(sim.angle) < .3f)
    }

    @Test
    fun gazEtPencheEnArriereFontUnWheelie() {
        val sim = MotoSim(plat())
        val input = MotoSim.Input().apply { throttle = true; lean = -1 }
        repeat(240) { sim.step(input) }
        assertTrue("avant encore au sol", !sim.frontGrounded && sim.angle > .3f)
    }

    @Test
    fun leFreinArreteLaMotoSansLaRetourner() {
        val sim = MotoSim(plat())
        val input = MotoSim.Input().apply { throttle = true }
        repeat(480 * 4) { sim.step(input) }
        input.throttle = false; input.brake = true
        repeat(480 * 3) { sim.step(input) }
        assertFalse(sim.crashed)
        assertTrue("roule encore à ${sim.speed}", sim.speed < 4f)
    }

    @Test
    fun chaquePointDePassageEstUnDepartSain() {
        for (make in MotoTracks.all) {
            val track = make()
            val sim = MotoSim(track)
            val input = MotoSim.Input()
            for ((index, spot) in track.checkpoints.withIndex()) {
                sim.spawn(spot)
                repeat(480) { sim.step(input) }
                assertFalse("point $index : chute au départ", sim.crashed)
                assertTrue("point $index : la moto part seule (${sim.x - spot.x} m)", abs(sim.x - spot.x) < .6f)
                assertTrue("point $index : pas posée au sol", sim.rearGrounded && sim.frontGrounded)
            }
        }
    }

    @Test
    fun lesPointsDePassageAvancentJusquALArrivee() {
        for (make in MotoTracks.all) {
            val track = make()
            var last = Float.NEGATIVE_INFINITY
            for (spot in track.checkpoints) { assertTrue(spot.x > last); last = spot.x }
            assertTrue(track.finish.x > last + 5f)
        }
    }
}
