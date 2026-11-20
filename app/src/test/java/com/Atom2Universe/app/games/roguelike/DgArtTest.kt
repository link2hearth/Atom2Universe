package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.survivor.SvPose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Garde-fou des images du Donjon : une lettre inconnue dans une planche, un sprite manquant ou un
 * rang de morceau faux dans une animation feraient planter le jeu à l'ouverture ou en plein combat.
 */
class DgArtTest {
    private val art = DgArt { path -> File("src/main/assets/$path").takeIf { it.exists() }?.readText() ?: "" }
    private val screen = PxScreen(360, 480)

    @Test fun everyMonsterHasItsOwnAnimatedBody() {
        val pose = SvPose()
        for (id in MonsterType.entries.map { it.name.lowercase() } + "puppet") for (scale in 1..3) {
            val body = art.body(id, scale)
            assertEquals("$id n'a pas son apparence", id, body.look.id)
            assertTrue("$id : trop petit", art.height(body) >= 6f * scale)
            // Toutes les poses : repos, marche, élan, coup, blessure, à plusieurs instants.
            for (step in 0 until 40) {
                pose.t = step * .13f; pose.seed = step * 7; pose.stride = step * 9f
                pose.windup = if (step % 4 == 1) step / 40f else 0f
                pose.strike = if (step % 4 == 2) 1f - step / 40f else 0f
                pose.hurt = if (step % 4 == 3) 1f - step / 40f else 0f
                pose.hp = 1f - step / 40f
                art.creature(screen, body, 180f, 300f, pose, step % 2 == 0)
            }
            assertTrue(art.tint(body).all { it != 0 })
        }
    }

    @Test fun heroWearsEveryPiece() {
        fun item(base: ItemBase, weight: ArmorWeight? = null, set: Boolean = false) = Equipment(base, 1, Rarity.COMMON, 0, 0, 0,
            emptyList(), emptyList(), 0, weight, if (set) 1 else null)
        for (base in ItemBase.entries) {
            val weights = if (base in ArmorWeight.WEIGHTED) ArmorWeight.entries else listOf(null)
            for (weight in weights) for (set in listOf(false, true)) {
                val sprite = art.itemSprite(item(base, weight, set))
                assertTrue("$base $weight : pas d'image", sprite.px.toSet().size > 3)
            }
        }
        val weapons = ItemBase.entries.filter { it.slot == EquipSlot.WEAPON }
        val offhands = ItemBase.entries.filter { it.slot == EquipSlot.OFFHAND }
        for ((i, weight) in (ArmorWeight.entries + null).withIndex()) for (scale in 1..2) {
            val hero = Hero.starter()
            if (weight != null) for (base in ArmorWeight.WEIGHTED) hero.equipped[base.slot] = item(base, weight, i % 2 == 0)
            hero.equipped[EquipSlot.WEAPON] = item(weapons[i % weapons.size])
            hero.equipped[EquipSlot.OFFHAND] = item(offhands[i % offhands.size])
            val look = art.HeroLook(hero, scale)
            assertTrue(look.matches(hero))
            assertTrue("arme sans image", look.weapon != null)
            for (pose in DgArt.HeroPose.entries) for (step in 0..8)
                art.hero(screen, look, 180f, 300f, pose, step * .2f, step * 5f, step % 2 == 0, step / 8f, step / 8f)
        }
        for (relic in Relic.entries) assertEquals(32, art.relicBig(relic).w)
    }

    @Test fun everyMapSpriteExists() {
        val names = mutableListOf("sc_stairs", "sc_forge", "sc_gold", "sc_relic", "sc_mausoleum", "sc_bridge_ns", "sc_bridge_ew",
            "sc_bonfire_a", "sc_bonfire_b", "sc_campfire_a", "sc_campfire_b", "sc_marsh_0", "sc_marsh_1", "sc_cliff_0", "sc_cliff_1",
            "ob_rock_0", "ob_rock_1", "icon_back", "icon_music_on", "icon_music_off", "icon_map", "icon_bag", "icon_close", "icon_star", "icon_lock")
        for (way in listOf("ns", "ew")) for (kind in listOf("door", "gate", "portcullis", "fence")) names += "sc_${kind}_$way"
        for (rail in listOf("ns", "ew", "ne", "nw", "se", "sw", "x")) names += "sc_rail_$rail"
        for (kind in SceneryKind.entries) if (kind !in listOf(SceneryKind.BONFIRE, SceneryKind.CAMPFIRE, SceneryKind.RAIL, SceneryKind.MARSH, SceneryKind.CLIFF))
            names += "sc_${kind.name.lowercase()}"
        for (state in listOf("burn", "poison", "frozen", "paralyzed", "breached", "fractured", "weakened", "blinded", "marked", "bleeding",
            "charmed", "enraged", "frightened", "fragile", "slowed", "rune", "guard", "images", "roll", "puppets", "empowered", "blades",
            "ambush", "barrier", "stoneskin", "haste", "hourglass", "meteor", "mark_fire", "mark_ice", "mark_lightning")) names += "st_$state"
        for (theme in DungeonTheme.entries) names += DgGround.of(theme).obstacles
        names += "ob_forest_3"
        val missing = names.filterNot { art.has(it) }
        assertTrue("Sprites absents des planches : $missing", missing.isEmpty())
        for (kind in SceneryKind.entries.filter { it.span == 2 })
            assertTrue("$kind : un grand décor couvre deux cases", art.sprite("sc_${kind.name.lowercase()}").w in 60..68)
    }

    @Test fun groundsAndBackdropsAreBuiltForEveryRegion() {
        for (theme in DungeonTheme.entries) {
            val ground = DgGround.of(theme)
            assertTrue(ground.floor.all { it != 0 })
            assertEquals("$theme : murs dedans, obstacles dehors", !theme.outdoor, ground.indoor)
            if (!ground.indoor) assertTrue("$theme : pas d'obstacle", ground.obstacles.isNotEmpty())
        }
        val backdrop = DgBackdrop(art)
        for (place in DungeonBackdrop.entries) for ((w, h) in listOf(360 to 420, 640 to 250)) {
            val wide = PxScreen(w, 480)
            backdrop.draw(wide, place, 30, h, h * 2 / 5, 7, 1.5f)
            assertTrue("$place : fond vide", (0 until w).any { wide.buf[(30 + h - 1) * w + it] != 0 })
        }
    }

    @Test fun pixelFontWritesTheDungeonTexts() {
        assertEquals("ÉTAGE 3 • CRYPTE", art.font.prepare(art.clean("Étage 3 · Crypte")))
        assertTrue(art.width("−12") > 0)
        assertEquals(DgArt.snap(0xFFFFFFFF.toInt()), com.Atom2Universe.app.games.pixel.PxPal.WHITE)
    }
}
