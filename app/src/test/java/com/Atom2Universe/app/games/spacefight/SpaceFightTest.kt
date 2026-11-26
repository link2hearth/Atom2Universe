package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Garde-fous de Space Fight : images et textes complets, missions finissables, son sans saturation. */
class SpaceFightTest {

    companion object {
        fun asset(name: String) = File("src/main/assets/pixel/$name").readText()
        val sheet by lazy { PxSheet(asset("vaisseaux/spacefight_dessins.txt")) }
        val ships by lazy { PxPack(asset("vaisseaux/vaisseaux.txt")) }
        val zones by lazy { PxPack(asset("vaisseaux/vaisseaux_zones.txt")) }
        /** Les images du jeu telles que la tablette les a : planche et vaisseaux du pack. */
        fun art() = SfArt(sheet, ships = ships, shipZones = zones, voids = { voidShips to voidZones }, voxels = { voxelShips to voxelZones })
        private val voxelShips by lazy { com.Atom2Universe.app.games.pixel.PxPack(File("src/main/assets/pixel/vaisseaux/voxels.txt").readText()) }
        private val voxelZones by lazy { com.Atom2Universe.app.games.pixel.PxPack(File("src/main/assets/pixel/vaisseaux/voxels_zones.txt").readText()) }
        private val voidShips by lazy { com.Atom2Universe.app.games.pixel.PxPack(File("src/main/assets/pixel/vaisseaux/void.txt").readText()) }
        private val voidZones by lazy { com.Atom2Universe.app.games.pixel.PxPack(File("src/main/assets/pixel/vaisseaux/void_zones.txt").readText()) }
        val font by lazy { PxFont(File("src/main/assets/" + PxFont.ASSET).readText()) }
        val out = object : SfOut {
            override fun sfx(s: Sfx) {}
            override fun text(t: SfText, vararg args: Any) = t.name + args.joinToString(" ", " ")
        }

        fun world(mission: Int, level: SfLevel = SfLevel.NORMAL, lives: Int = 99, seed: Int = 1) =
            SfWorld(art(), font, out, level, SfMissions.ALL[mission], 600, seed, SfCarry(lives = lives))

        /** Joue une mission au robot ; rend le monde à la fin (ou au bout de [limit] secondes). */
        var bossAt = 0f; var peak = 0
        fun play(w: SfWorld, limit: Float = 600f, period: Float = 0f): SfWorld {
            val bot = SfBot(period)
            val dt = 1f / 60f
            bossAt = 0f; peak = 0
            while (w.status == SfWorld.Status.PLAYING && w.time < limit) {
                bot.act(w, dt); w.step(dt)
                if (bossAt == 0f && w.script.bossFight) bossAt = w.time
                if (w.bn > peak) peak = w.bn
            }
            return w
        }
    }

    @Test fun everyEnemyHasItsSprite() {
        val a = art()
        for (k in EKind.entries) if (k.sprite.isNotEmpty()) assertTrue("Sprite manquant : ${k.sprite}", a.foe(k.sprite, 1) != null)
    }

    @Test fun everyTextExistsInBothLanguages() {
        val key = Regex("<string name=\"(sf_[a-z0-9_]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        val en = key.findAll(File("src/main/res/values/strings_space_fight.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val fr = key.findAll(File("src/main/res/values-fr/strings_space_fight.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val arg = Regex("%\\d\\$")
        for (t in SfText.entries) {
            val name = "sf_" + t.name.lowercase()
            assertTrue("$name manque en anglais", name in en); assertTrue("$name manque en français", name in fr)
            assertEquals("$name : arguments différents", arg.findAll(en.getValue(name)).map { it.value }.toSet(), arg.findAll(fr.getValue(name)).map { it.value }.toSet())
            // Tout ce qui s'affiche doit exister dans la police du jeu.
            for (text in listOf(en.getValue(name), fr.getValue(name))) for (c in font.prepare(text.replace("\\'", "'").replace(Regex("%\\d\\$,?0?\\d?d"), "0").replace("%%", "%")))
                assertTrue("$name : caractère « $c » absent de la police", font.has(c))
        }
        assertEquals(SfText.entries.size, en.size)
    }

    @Test fun everyMissionCanBeFinished() {
        for (m in SfMissions.ALL.indices) {
            val w = play(world(m))
            println("Mission ${m + 1} : ${w.status} en ${w.time.toInt()} s (boss à ${bossAt.toInt()} s), touché ${w.deaths} fois, bombes ${w.bombsUsed}, score ${w.score}, " +
                "détruits ${w.kills}/${w.spawned}, chaîne ${w.bestChain}, points ${w.rankPoints().toInt()} rang ${" CBAS"[w.rank()]}, frôlements ${w.grazes}, balles max $peak, arme ${w.weapon} niveau ${w.power}, objectif ${w.objectiveDone}/${w.mission.quota} (perdus ${w.objectiveLost})")
            // Le même vol avec un quart de seconde de temps de réaction : la mesure de la difficulté ressentie.
            for (level in SfLevel.entries) {
                val h = play(world(m, level, seed = 5), period = .25f)
                println("    Mission ${m + 1} humain $level : ${h.status} en ${h.time.toInt()} s, touché ${h.deaths} fois, bombes ${h.bombsUsed}, frôlements ${h.grazes}, balles max $peak, " +
                    "détruits ${h.kills}/${h.spawned}, chaîne ${h.bestChain}, points ${h.rankPoints().toInt()} rang ${" CBAS"[h.rank()]}, objectif ${h.objectiveDone}/${h.mission.quota}, ${h.failReason}")
            }
            assertEquals("Mission ${m + 1} (${if (w.status == SfWorld.Status.FAILED) w.failReason else "trop longue"})", SfWorld.Status.CLEARED, w.status)
        }
    }

    @Test fun challengesCanBeFinished() {
        for (m in SfMissions.MODES) {
            val w = play(SfWorld(art(), font, out, SfLevel.NORMAL, m, 600, 3, SfCarry(lives = 99, power = if (m === SfMissions.RUSH) 3 else 1)), limit = 1500f)
            println("${m.title} : ${w.status} en ${w.time.toInt()} s, boss ${w.bossesDown}, touché ${w.deaths} fois, score ${w.score}, escadrilles ${w.squads}, arme ${w.weapon} niveau ${w.power}, balles max $peak")
            assertEquals("${m.title}", SfWorld.Status.CLEARED, w.status)
        }
    }

    /** Chaque arme, seule et au niveau 5, doit venir à bout de la première mission. */
    @Test fun everyWeaponCanWin() {
        for (weapon in 0 until SfWorld.WEAPONS) {
            val w = SfWorld(art(), font, out, SfLevel.NORMAL, SfMissions.ALL[0], 600, 2, SfCarry(lives = 99, weapon = weapon, power = 5))
            val bot = SfBot(); val dt = 1f / 60f
            while (w.status == SfWorld.Status.PLAYING && w.time < 400f) {
                bot.act(w, dt)
                // On retire les gemmes et capsules : l'arme reste celle qu'on mesure.
                w.pickups.removeAll { it.type == SfWorld.P_GEM || it.type == SfWorld.P_POW }
                w.step(dt)
            }
            println("Arme $weapon : ${w.status} en ${w.time.toInt()} s, détruits ${w.kills}/${w.spawned}, escadrilles ${w.squads}")
            assertEquals("Arme $weapon", SfWorld.Status.CLEARED, w.status)
        }
    }

    @Test fun musicNeverClips() {
        val chip = SfChip(48000)
        val block = ShortArray(480)
        for (track in 0..8) for (level in 0..3) {
            // Les bruitages de la piste précédente doivent s'être tus avant de mesurer la musique seule.
            chip.music(-1); repeat(300) { chip.render(block, block.size) }
            chip.intensity(level); chip.music(track)
            var peak = 0; var sum = 0.0
            // Trois minutes : le morceau fait plusieurs tours, jusqu'au changement de ton.
            val blocks = 48000 * 180 / block.size
            repeat(blocks) { chip.render(block, block.size); for (v in block) { peak = maxOf(peak, kotlin.math.abs(v.toInt())); sum += v.toDouble() * v } }
            println("Piste $track intensité $level : crête ${peak * 100 / 30000} %, niveau moyen ${(Math.sqrt(sum / (blocks * 480.0)) * 100 / 30000).toInt()} %")
            assertTrue("Piste $track intensité $level : la musique seule passe dans le limiteur", peak <= 30000 * 85 / 100)
            // Avec les bruitages par-dessus, le limiteur doit tenir la sortie sous le plafond.
            chip.music(track)
            repeat(400) { if (it % 10 == 0) { chip.sfx(Sfx.SHOT); chip.sfx(Sfx.BOOM_L); chip.sfx(Sfx.BOMB) }; chip.render(block, block.size); for (v in block) peak = maxOf(peak, kotlin.math.abs(v.toInt())) }
            assertTrue("Piste $track sature", peak <= 30000)
            assertTrue("Piste $track muette", peak > 2000)
        }
    }

    /** La musique suit le combat : chaque mission a ses moments calmes et ses moments chargés. */
    @Test fun musicFollowsTheFight() {
        for (m in SfMissions.ALL.indices) {
            val w = world(m); val bot = SfBot(); val dt = 1f / 60f
            val time = FloatArray(4)
            while (w.status == SfWorld.Status.PLAYING && w.time < 600f) { bot.act(w, dt); w.step(dt); time[w.musicLevel] += dt }
            val total = time.sum()
            println("Mission ${m + 1} : " + time.indices.joinToString("  ") { "$it : ${(time[it] * 100 / total).toInt()} %" })
            assertTrue("Mission ${m + 1} toujours chargée", time[0] + time[1] > total * .1f)
            assertTrue("Mission ${m + 1} toujours calme", time[2] + time[3] > total * .1f)
        }
    }
}
