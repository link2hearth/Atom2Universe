package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.spacefight.SfSprite
import kotlin.math.sin

/**
 * Le fond d'un combat : en haut le mur de la salle ou le ciel et l'horizon, en bas le sol de la
 * région (le même que sur la carte). L'image est fabriquée une fois par combat ; seuls les
 * torches, les étoiles et quelques poussières bougent ensuite.
 */
internal class DgBackdrop(private val art: DgArt) {
    private companion object {
        /** Le foyer de la cheminée, dans son sprite doublé : décalage du milieu, hauteur du bas, largeur. */
        const val HEARTH_DX = 0
        const val HEARTH_UP = 10
        const val HEARTH_W = 22
        /** La corniche est à cette hauteur au-dessus du sol : au-delà, le plafond dans l'ombre. */
        const val CEILING = 124
        /** Les deux lieux du pilote, dessinés avant que les rôles aient un nom commun. */
        val OLD_NAMES = mapOf(
            "inn_center" to "inn_fireplace", "inn_wall_a" to "inn_window", "inn_wall_b" to "inn_shelf", "inn_small_a" to "inn_lantern",
            "inn_small_b" to "inn_lantern", "inn_floor_a" to "inn_counter", "inn_floor_b" to "inn_table", "inn_corner_a" to "inn_kegs",
            "inn_corner_b" to "inn_barrel", "inn_top" to "inn_beam", "inn_crest" to "inn_trophy", "inn_extra" to "inn_painting",
            "mead_tall_a" to "mead_tree", "mead_tall_b" to "mead_tree_b", "mead_low_a" to "mead_bush", "mead_low_b" to "mead_bush_b",
            "mead_low_c" to "mead_rock", "mead_low_d" to "mead_stump", "mead_tuft" to "mead_flowers", "mead_post" to "mead_signpost",
            "mead_alive1" to "mead_rabbit", "mead_alive2" to "mead_bird")
    }

    private var key = ""
    private var image = IntArray(0)
    private var iw = 0; private var ih = 0
    private var scratch: SfScreen? = null
    /** Les flammes à animer : x, y. */
    private val torches = ArrayList<Int>()
    private val stars = ArrayList<Int>()
    /** Les petits vivants du décor : deux poses qui alternent (un lapin remue l'oreille, un oiseau la queue). */
    private class Twitch(val rest: SfSprite, val move: SfSprite, val x: Int, val y: Int)
    private val twitches = ArrayList<Twitch>()
    /** Les feux de cheminée : x, y du bas du foyer, largeur. */
    private val hearths = ArrayList<Int>()
    private var moteColor = 0

    private fun themeOf(b: DungeonBackdrop): DungeonTheme = when (b) {
        DungeonBackdrop.DUNGEON -> DungeonTheme.DUNGEON
        DungeonBackdrop.INN -> DungeonTheme.INN
        DungeonBackdrop.MEADOW_DAY, DungeonBackdrop.MEADOW_NIGHT, DungeonBackdrop.JUNGLE_DAY, DungeonBackdrop.JUNGLE_NIGHT -> DungeonTheme.FOREST
        DungeonBackdrop.WHEAT_DAY, DungeonBackdrop.WHEAT_NIGHT -> DungeonTheme.FIELDS
        DungeonBackdrop.BATTLEFIELD_DAY, DungeonBackdrop.BATTLEFIELD_NIGHT -> DungeonTheme.BATTLEFIELD
        DungeonBackdrop.CEMETERY_DAY, DungeonBackdrop.CEMETERY_NIGHT -> DungeonTheme.CEMETERY
        DungeonBackdrop.CRYPT -> DungeonTheme.CRYPT
        DungeonBackdrop.LIBRARY -> DungeonTheme.LIBRARY
        DungeonBackdrop.MINE -> DungeonTheme.MINE
        DungeonBackdrop.MONASTERY_DAY, DungeonBackdrop.MONASTERY_NIGHT -> DungeonTheme.MONASTERY
        DungeonBackdrop.SPACESHIP -> DungeonTheme.SPACESHIP
        DungeonBackdrop.PIRATE_DECK_DAY, DungeonBackdrop.PIRATE_DECK_NIGHT -> DungeonTheme.PIRATE
        DungeonBackdrop.CAPTAIN_CABIN -> DungeonTheme.PIRATE_CABIN
    }

    /** Dessine le fond dans la bande [top, top + height) de l'écran ; [floorY] : la ligne d'horizon, comptée depuis [top]. */
    fun draw(s: SfScreen, b: DungeonBackdrop, top: Int, height: Int, floorY: Int, seed: Int, t: Float) {
        val k = "$b#${s.w}#$height#$floorY#$seed"
        if (k != key) { build(b, s.w, height, floorY, seed); key = k }
        DgGround.blit(s, image, iw, 0, 0, 0, top, iw, ih)
        // Les torches : une flamme de trois tons qui danse.
        var i = 0
        while (i < torches.size) {
            val x = torches[i]; val y = top + torches[i + 1]
            val f = ((t * 9f).toInt() + i) % 3
            s.rect(x - 2, y - 5 - f, 5, 6 + f, SfPal.FLAME); s.rect(x - 1, y - 4 - f, 3, 5 + f, SfPal.ORANGE)
            s.rect(x, y - 2, 1, 3, SfPal.CREAM); s.px(x + if (f == 1) 1 else -1, y - 7 - f, SfPal.ORANGE)
            i += 2
        }
        // Les feux de cheminée : des langues de flamme qui montent et retombent, des braises dessous.
        i = 0
        while (i < hearths.size) {
            val x = hearths[i]; val y = top + hearths[i + 1]; val width = hearths[i + 2]
            s.rect(x - width / 2, y - 3, width, 3, SfPal.RED)
            var n = 0; var fx = x - width / 2 + 1
            while (fx < x + width / 2 - 1) {
                val lick = 6 + ((t * 8f).toInt() * 7 + n * 5) % 9 + if (n % 2 == 0) 3 else 0
                s.rect(fx, y - 2 - lick, 3, lick, SfPal.FLAME); s.rect(fx + 1, y - 2 - lick * 2 / 3, 2, lick * 2 / 3, SfPal.ORANGE)
                if (n % 2 == 0) s.rect(fx + 1, y - 2 - lick / 3, 1, lick / 3, SfPal.CREAM)
                fx += 3; n++
            }
            i += 3
        }
        for ((n, twitch) in twitches.withIndex()) {
            val beat = (t * 2.2f).toInt() + n * 3
            s.blit(if (beat % 7 == 0 || beat % 7 == 2) twitch.move else twitch.rest, twitch.x, top + twitch.y)
        }
        // Les étoiles : une sur trois s'éteint un instant.
        i = 0
        while (i < stars.size) {
            if (((t * 2f).toInt() + i) % 5 != 0) s.px(stars[i], top + stars[i + 1], if (i % 6 == 0) SfPal.CREAM else SfPal.PALE)
            i += 2
        }
        // Poussières, braises, lucioles.
        if (moteColor != 0) for (m in 0 until 9) {
            val phase = (t * (.05f + m * .011f) + m * .37f) % 1f
            val x = ((m * 97 + seed * 13) % s.w + sin(t * .8f + m) * 6f).toInt()
            val y = top + (height * (1f - phase)).toInt()
            if (((t * 3f).toInt() + m) % 4 != 0) s.px(x, y, moteColor)
        }
    }

    private fun build(b: DungeonBackdrop, w: Int, h: Int, floorY: Int, seed: Int) {
        val s = scratch?.takeIf { it.w == w } ?: SfScreen(w, h).also { scratch = it }
        s.resize(h)
        torches.clear(); stars.clear(); twitches.clear(); hearths.clear()
        val theme = themeOf(b)
        val ground = DgGround.of(theme)
        val tile = DgGround.TILE
        s.clear(SfPal.BLACK)
        moteColor = SfPal.GREY

        val wallTheme = when (b) {
            DungeonBackdrop.PIRATE_DECK_DAY, DungeonBackdrop.PIRATE_DECK_NIGHT -> null
            else -> if (ground.indoor) ground else null
        }
        val prefix = prefixOf(b)
        val furnished = art.has(role(prefix, "center")) || art.has(role(prefix, "tall_a"))
        if (wallTheme != null && furnished) {
            if (b == DungeonBackdrop.INN) innWall(s, w, floorY) else plainWall(s, w, floorY, wallTheme, b, seed)
            roomScene(s, w, floorY, prefix, b)
            moteColor = when (b) { DungeonBackdrop.INN -> SfPal.ORANGE; DungeonBackdrop.SPACESHIP -> SfPal.TEAL; DungeonBackdrop.MINE -> SfPal.of('r'); else -> SfPal.GREY }
        } else if (wallTheme != null) {
            // Le mur : la paroi de la région, répétée, de plus en plus sombre vers le plafond.
            val rows = tile - DgGround.CAP
            var y = floorY - rows; var band = 0
            while (y > -rows) {
                var x = -((band * 13) % tile)
                while (x < w) {
                    // Les variantes décorées (fenêtre, fissure, mousse) seulement sur la rangée du bas, et rarement ailleurs.
                    val roll = DgGround.hash(x / tile, band, seed)
                    val v = if (band == 0) (if (roll % 3 == 0) roll / 3 % DgGround.PLAIN else 0) else if (roll % 9 == 0) 1 else 0
                    DgGround.blit(s, wallTheme.face[v], tile, 0, DgGround.CAP, x, y, tile, rows); x += tile
                }
                y -= rows; band++
            }
            for (yy in 0 until floorY) DgGround.darken(s, 0, yy, w, 1, .38f + .62f * yy / floorY.coerceAtLeast(1))
            when (b) {
                DungeonBackdrop.MONASTERY_DAY, DungeonBackdrop.MONASTERY_NIGHT -> {
                    // De hautes fenêtres en arc qui laissent voir le ciel.
                    var x = 34
                    while (x < w - 30) { window(s, x, floorY - 26, 26, (floorY - 40).coerceIn(24, 90), b.night, seed + x); x += 92 }
                }
                DungeonBackdrop.SPACESHIP -> {
                    val wy = (floorY - 70).coerceAtLeast(6); val wh = (floorY - wy - 26).coerceIn(14, 40)
                    s.rect(18, wy - 2, w - 36, wh + 4, SfPal.BLACK); s.rect(20, wy, w - 40, wh, SfPal.of('0'))
                    for (i in 0 until 40) stars.add(22 + DgGround.hash(i, 1, seed) % (w - 44)).also { stars.add(wy + 1 + DgGround.hash(i, 2, seed) % (wh - 2)) }
                    var x = 20 + 60
                    while (x < w - 30) { s.rect(x, wy - 2, 4, wh + 4, SfPal.STEEL); x += 64 }
                    moteColor = SfPal.TEAL
                }
                DungeonBackdrop.CAPTAIN_CABIN -> {
                    var x = 50
                    while (x < w - 30) {
                        val cy = (floorY - 44).coerceAtLeast(16).toFloat()
                        s.disc(x.toFloat(), cy, 13f, SfPal.BLACK); s.disc(x.toFloat(), cy, 11f, SfPal.YELLOW); s.disc(x.toFloat(), cy, 9f, SfPal.of('i'))
                        s.rect(x - 9, cy.toInt() + 3, 19, 1, SfPal.of('j')); s.rect(x - 6, cy.toInt() - 4, 4, 1, SfPal.WHITE)
                        x += 110
                    }
                }
                DungeonBackdrop.LIBRARY -> Unit
                else -> {
                    // Des torches accrochées au mur.
                    var x = 46
                    while (x < w - 20) {
                        val ty = (floorY - 38).coerceAtLeast(12)
                        s.rect(x - 1, ty, 3, 9, SfPal.of('p')); s.rect(x - 3, ty, 7, 2, SfPal.STEEL)
                        torches.add(x); torches.add(ty - 1)
                        x += 128
                    }
                    if (b == DungeonBackdrop.MINE) moteColor = SfPal.of('r')
                }
            }
        } else {
            sky(s, w, floorY, b.night, seed)
            if (b == DungeonBackdrop.PIRATE_DECK_DAY || b == DungeonBackdrop.PIRATE_DECK_NIGHT) {
                // La mer jusqu'à l'horizon, puis le bastingage.
                val sea = (floorY - 46).coerceAtLeast(floorY / 2)
                val deep = if (b.night) SfPal.of('h') else SfPal.of('i'); val light = if (b.night) SfPal.of('i') else SfPal.of('j')
                s.rect(0, sea, w, floorY - sea, deep)
                for (i in 0 until 60) { val x = DgGround.hash(i, 3, seed) % w; val y = sea + 2 + DgGround.hash(i, 4, seed) % (floorY - sea - 16).coerceAtLeast(1); s.rect(x, y, 5 + i % 6, 1, light) }
                val wood = DgGround.of(DungeonTheme.PIRATE)
                var x = 0
                while (x < w) { DgGround.blit(s, wood.face[(x / tile) % DgGround.PLAIN], tile, 0, DgGround.CAP, x, floorY - 14, tile, 14); x += tile }
                s.rect(0, floorY - 16, w, 3, SfPal.of('s')); s.rect(0, floorY - 13, w, 1, SfPal.BLACK)
                // Un mât et ses haubans.
                val mx = w * 2 / 3
                s.rect(mx - 4, 0, 9, floorY - 14, SfPal.of('p')); s.rect(mx - 3, 0, 3, floorY - 14, SfPal.of('q'))
                for (i in 0 until 40) { s.px(mx - 5 - i, floorY - 16 - i * 2, SfPal.of('r')); s.px(mx + 5 + i, floorY - 16 - i * 2, SfPal.of('r')) }
                if (furnished) fieldScene(s, w, floorY, prefix, b.night, seed, deck = true)
            } else {
                hills(s, w, floorY, b, seed)
                if (furnished) fieldScene(s, w, floorY, prefix, b.night, seed, deck = false) else horizonProps(s, w, floorY, theme, b, seed)
            }
            moteColor = when {
                theme == DungeonTheme.BATTLEFIELD -> SfPal.ORANGE
                b.night -> SfPal.LIME
                else -> SfPal.CREAM
            }
        }

        // Le sol de la région, plus sombre vers l'horizon.
        val f = DgGround.FLOOR
        var y = floorY
        while (y < h) {
            var x = 0
            while (x < w) { DgGround.blit(s, ground.floor, f, x % f, (y - floorY) % f, x, y, minOf(tile, w - x), minOf(tile, h - y)); x += tile }
            y += tile
        }
        if (b.night) DgGround.darken(s, 0, floorY, w, h - floorY, .7f)
        for (yy in 0 until 26) if (floorY + yy < h) DgGround.darken(s, 0, floorY + yy, w, 1, .5f + .5f * yy / 26f)
        s.rect(0, floorY, w, 2, SfPal.BLACK)
        // Ce qui est posé au sol contre le fond passe devant la ligne d'horizon.
        for (prop in standing) prop()
        standing.clear()

        if (image.size != w * h) image = IntArray(w * h)
        System.arraycopy(s.buf, 0, image, 0, w * h)
        iw = w; ih = h
    }

    /** Les meubles et objets posés au sol, dessinés après le sol. */
    private val standing = ArrayList<() -> Unit>()

    /** Pose un sprite doublé, centré sur [cx], le pied en [footY] ; rend son bord haut. */
    private fun put(s: SfScreen, name: String, cx: Int, footY: Int, night: Boolean = false): Int {
        if (!art.has(name)) return footY
        val sp = art.sprite(name, 2)
        s.blit(if (night) art.dim(sp) else sp, cx - sp.w / 2, footY - sp.h)
        return footY - sp.h
    }

    private fun prefixOf(b: DungeonBackdrop): String = when (b) {
        DungeonBackdrop.DUNGEON -> "dun"; DungeonBackdrop.INN -> "inn"; DungeonBackdrop.CRYPT -> "cry"
        DungeonBackdrop.LIBRARY -> "lib"; DungeonBackdrop.MINE -> "mine"; DungeonBackdrop.SPACESHIP -> "ship"
        DungeonBackdrop.CAPTAIN_CABIN -> "cab"
        DungeonBackdrop.MONASTERY_DAY, DungeonBackdrop.MONASTERY_NIGHT -> "mon"
        DungeonBackdrop.PIRATE_DECK_DAY, DungeonBackdrop.PIRATE_DECK_NIGHT -> "deck"
        DungeonBackdrop.MEADOW_DAY, DungeonBackdrop.MEADOW_NIGHT -> "mead"
        DungeonBackdrop.JUNGLE_DAY, DungeonBackdrop.JUNGLE_NIGHT -> "jun"
        DungeonBackdrop.WHEAT_DAY, DungeonBackdrop.WHEAT_NIGHT -> "wheat"
        DungeonBackdrop.BATTLEFIELD_DAY, DungeonBackdrop.BATTLEFIELD_NIGHT -> "bat"
        DungeonBackdrop.CEMETERY_DAY, DungeonBackdrop.CEMETERY_NIGHT -> "cem"
    }

    /** Le sprite qui tient un rôle dans la scène d'un lieu (les deux lieux du pilote ont gardé leurs noms). */
    private fun role(prefix: String, role: String): String = OLD_NAMES["${prefix}_$role"] ?: "${prefix}_$role"

    /** Deux poses qui alternent, le coin haut gauche en ([x], [y]) calculé d'après la première. */
    private fun alive(name: String, cx: Int, footY: Int, night: Boolean, hung: Boolean = false) {
        if (!art.has("${name}_a") || !art.has("${name}_b")) return
        var a = art.sprite("${name}_a", 2); var b = art.sprite("${name}_b", 2)
        if (night) { a = art.dim(a); b = art.dim(b) }
        twitches += Twitch(a, b, cx - a.w / 2, if (hung) footY else footY - a.h)
    }

    /** Le mur de l'auberge : torchis à colombages, soubassement de planches, poutre et plafond dans l'ombre. */
    private fun innWall(s: SfScreen, w: Int, floorY: Int) {
        val plaster = SfPal.of('s'); val grain = SfPal.of('r'); val wood = SfPal.of('q'); val deep = SfPal.of('p')
        s.rect(0, 0, w, floorY, plaster)
        for (i in 0 until w * floorY / 90) { val x = DgGround.hash(i, 31, 5) % w; val y = DgGround.hash(i, 32, 5) % floorY.coerceAtLeast(1); s.rect(x, y, 2, 1, grain) }
        var post = w / 2 - 36 * ((w / 2) / 72 + 1) - 36
        while (post < w) { s.rect(post, 0, 7, floorY, deep); s.rect(post + 1, 0, 2, floorY, wood); post += 72 }
        val beam = floorY - CEILING
        if (beam > 6) {
            s.rect(0, 0, w, beam, deep)
            var x = 0
            while (x < w) { s.rect(x, 0, 1, beam, SfPal.BLACK); x += 18 }
            s.rect(0, beam, w, 10, deep); s.rect(0, beam, w, 2, wood); s.rect(0, beam + 10, w, 1, SfPal.BLACK)
        }
        val base = floorY - 28
        s.rect(0, base, w, 28, wood)
        var x = 0
        while (x < w) { s.rect(x, base, 1, 28, deep); s.rect(x + 1, base, 1, 28, grain); x += 9 }
        s.rect(0, base - 3, w, 4, deep); s.rect(0, base - 3, w, 1, grain)
        for (yy in 0 until floorY) DgGround.darken(s, 0, yy, w, 1, .48f + .52f * yy / floorY.coerceAtLeast(1))
    }

    /**
     * Le mur d'un lieu fermé : la paroi de la région, d'un seul tenant (la bande qui se répète
     * sans raccord), une plinthe sombre au pied, une corniche et le plafond dans l'ombre en haut.
     */
    private fun plainWall(s: SfScreen, w: Int, floorY: Int, ground: DgGround, b: DungeonBackdrop, seed: Int) {
        val tile = DgGround.TILE; val rows = ground.bandRows
        var y = floorY - rows
        while (y > -rows) {
            var x = 0
            while (x < w) { DgGround.blit(s, ground.face[0], tile, 0, ground.bandStart, x, y, tile, rows); x += tile }
            y -= rows
        }
        // Quelques pierres, planches ou plaques différentes, pour casser la répétition.
        for (i in 0 until w * floorY / 2600) {
            val x = DgGround.hash(i, 51, seed) % w / tile * tile; val band = DgGround.hash(i, 52, seed) % (floorY / rows + 1)
            DgGround.blit(s, ground.face[1 + i % 2], tile, 0, ground.bandStart, x, floorY - (band + 1) * rows, tile, rows)
        }
        val ceiling = floorY - CEILING
        if (ceiling > 6) {
            DgGround.darken(s, 0, 0, w, ceiling, .45f)
            s.rect(0, ceiling, w, 6, ground.roofRim); s.rect(0, ceiling, w, 1, SfPal.of('5')); s.rect(0, ceiling + 6, w, 1, SfPal.BLACK)
        }
        s.rect(0, floorY - 7, w, 7, ground.roofRim); s.rect(0, floorY - 8, w, 1, SfPal.BLACK)
        for (yy in 0 until floorY) DgGround.darken(s, 0, yy, w, 1, .5f + .5f * yy / floorY.coerceAtLeast(1))
        if (b.night) DgGround.darken(s, 0, 0, w, floorY, .8f)
    }

    /**
     * Un lieu fermé : la pièce maîtresse au milieu, un grand élément accroché de chaque côté et
     * son meuble dessous, de petits éléments entre eux, des objets dans les coins ; sur un mur
     * haut, des consoles sous la corniche et quelque chose qui pend du plafond.
     */
    private fun roomScene(s: SfScreen, w: Int, floorY: Int, prefix: String, b: DungeonBackdrop) {
        fun r(name: String) = role(prefix, name)
        val mid = w / 2
        val side = (w * .29f).toInt().coerceIn(104, 190)
        val wide = w >= 520
        val ceiling = floorY - CEILING
        if (ceiling > 6) {
            var cx = mid - 72 * (mid / 72)
            while (cx < w) { put(s, r("top"), cx, ceiling + 10 + 22); cx += 72 }
        }
        val top = put(s, r("center"), mid, floorY + 3)
        if (prefix == "inn") { hearths.add(mid + HEARTH_DX); hearths.add(floorY + 3 - HEARTH_UP); hearths.add(HEARTH_W) }
        if (top > 44) put(s, r("crest"), mid, top - 4)
        put(s, r("wall_a"), mid - side, floorY - 30)
        put(s, r("wall_b"), mid + side, floorY - 38)
        put(s, r("small_a"), mid - side / 2 - 8, floorY - 58); put(s, r("small_b"), mid + side / 2 + 8, floorY - 58)
        if (wide) { put(s, r("extra"), mid - side - 78, floorY - 44); put(s, r("extra"), mid + side + 80, floorY - 46) }
        // Ce qui pend du plafond, quand le mur est assez haut pour ne pas toucher la pièce maîtresse.
        if (top > 70 && art.has(r("hang") + "_a")) {
            val drop = (ceiling + 7).coerceAtLeast(0)
            if (top - drop > art.sprite(r("hang") + "_a", 2).h + 4) alive(r("hang"), mid, drop, false, hung = true)
        }
        standing += { put(s, r("floor_b"), mid - side, floorY + 9) }
        standing += { put(s, r("floor_a"), mid + side, floorY + 7) }
        standing += { put(s, r("corner_a"), if (wide) mid - side - 84 else 22, floorY + 6) }
        standing += { put(s, r("corner_b"), w - 16, floorY + 8) }
        if (wide) standing += { put(s, r("corner_b"), mid + side + 86, floorY + 8); put(s, r("corner_b"), 18, floorY + 8) }
        standing += { alive(r("alive"), mid + side / 2 + 6, floorY + 12, false) }
    }

    /**
     * Un lieu de plein air : un repère au loin, deux grands éléments sur les bords, une clôture
     * le long de l'horizon avec son passage au milieu, des objets bas, et deux petits vivants.
     * Sur le pont du navire ([deck]), pas de clôture : le bastingage en tient lieu.
     */
    private fun fieldScene(s: SfScreen, w: Int, floorY: Int, prefix: String, night: Boolean, seed: Int, deck: Boolean) {
        fun r(name: String) = role(prefix, name)
        val mid = w / 2
        put(s, r("center"), if (deck) (w * .40f).toInt() else mid, floorY + 2, night)
        put(s, r("tall_b"), (w * .82f).toInt(), floorY + 2, night)
        put(s, r("tall_a"), (w * .13f).toInt(), floorY + 5, night)
        if (w >= 520 && !deck) put(s, r("tall_b"), (w * .30f).toInt(), floorY + 1, night)
        standing += {
            var perch = floorY - 14
            var perchX = (w * .56f).toInt()
            if (!deck && art.has(r("fence"))) {
                val fence = art.sprite(r("fence"), 2).let { if (night) art.dim(it) else it }
                val step = fence.w - 2
                var x = mid - 34 - step
                while (x > -step) { s.blit(fence, x, floorY + 7 - fence.h); x -= step }
                x = mid + 34
                while (x < w) { s.blit(fence, x, floorY + 7 - fence.h); x += step }
                perch = floorY + 7 - fence.h + 3; perchX = mid - 34 - step / 2
            }
            put(s, r("post"), mid + 44, floorY + 9, night)
            put(s, r("low_a"), (w * .27f).toInt(), floorY + 10, night)
            put(s, r("low_b"), (w * .66f).toInt(), floorY + 9, night)
            put(s, r("low_c"), (w * .93f).toInt(), floorY + 11, night)
            put(s, r("low_d"), (w * .40f).toInt() - 20, floorY + 11, night)
            for (i in 0 until w / 90) put(s, r("tuft"), 20 + DgGround.hash(i, 41, seed) % (w - 40), floorY + 12 + DgGround.hash(i, 42, seed) % 6, night)
            alive(r("alive1"), mid - 6, floorY + 13, night)
            alive(r("alive2"), perchX, perch, night)
        }
    }

    private fun sky(s: SfScreen, w: Int, floorY: Int, night: Boolean, seed: Int) {
        val bands = if (night) "001hh" else "ijjkk"
        val bh = (floorY / bands.length).coerceAtLeast(1)
        for (i in bands.indices) s.rect(0, i * bh, w, if (i == bands.lastIndex) floorY - i * bh else bh, SfPal.of(bands[i]))
        if (night) {
            for (i in 0 until 46) { stars.add(DgGround.hash(i, 5, seed) % w); stars.add(DgGround.hash(i, 6, seed) % (floorY * 2 / 3).coerceAtLeast(1)) }
            val mx = w * 3 / 4f; val my = floorY * .26f
            s.disc(mx, my, 13f, SfPal.PALE); s.disc(mx - 3f, my - 2f, 11f, SfPal.WHITE); s.disc(mx + 4f, my + 3f, 3f, SfPal.PALE)
        } else {
            // Quelques nuages plats.
            for (i in 0 until 4) {
                val cx = DgGround.hash(i, 7, seed) % w; val cy = 10 + DgGround.hash(i, 8, seed) % (floorY / 2).coerceAtLeast(1)
                s.rect(cx - 16, cy, 34, 6, SfPal.WHITE); s.rect(cx - 8, cy - 4, 20, 5, SfPal.WHITE); s.rect(cx - 12, cy + 6, 24, 2, SfPal.PALE)
            }
        }
    }

    /** Deux lignes de collines au loin. */
    private fun hills(s: SfScreen, w: Int, floorY: Int, b: DungeonBackdrop, seed: Int) {
        val far = SfPal.of(if (b.night) '1' else if (b == DungeonBackdrop.WHEAT_DAY) 'a' else 'u')
        val near = SfPal.of(if (b.night) 'd' else if (b == DungeonBackdrop.WHEAT_DAY) 'b' else if (b == DungeonBackdrop.BATTLEFIELD_DAY) 'q' else 'e')
        for (x in 0 until w) {
            val a = (sin(x * .021f + seed) * 14f + sin(x * .05f + seed * 2f) * 6f + 34f).toInt()
            s.rect(x, floorY - a, 1, a, far)
            val c = (sin(x * .033f + seed * 3f) * 8f + sin(x * .09f + seed) * 3f + 16f).toInt()
            s.rect(x, floorY - c, 1, c, near)
        }
    }

    /** Des arbres, des tombes, des gerbes : les obstacles de la région, en grand, plantés sur l'horizon. */
    private fun horizonProps(s: SfScreen, w: Int, floorY: Int, theme: DungeonTheme, b: DungeonBackdrop, seed: Int) {
        val names = when {
            b.jungle -> listOf("ob_forest_3", "ob_forest_3", "ob_forest_2")
            theme == DungeonTheme.FOREST -> listOf("ob_forest_0", "ob_forest_1", "ob_forest_2")
            else -> DgGround.of(theme).obstacles
        }
        if (names.isEmpty()) return
        val dense = theme == DungeonTheme.FOREST
        var x = -10 + DgGround.hash(1, 9, seed) % 30
        var i = 0
        while (x < w + 20) {
            val sp = art.sprite(names[DgGround.hash(i, 10, seed) % names.size], 2)
            val dimmed = if (b.night) art.dim(sp) else sp
            s.blit(dimmed, x - sp.w / 2, floorY + 3 - sp.h)
            x += (if (dense) 44 else 78) + DgGround.hash(i, 11, seed) % 40
            i++
        }
    }

    /** Une fenêtre en arc : le ciel du jour ou de la nuit, un montant au milieu. */
    private fun window(s: SfScreen, cx: Int, bottom: Int, width: Int, height: Int, night: Boolean, seed: Int) {
        val x = cx - width / 2; val top = bottom - height
        val glass = SfPal.of(if (night) 'h' else 'k')
        s.rect(x - 2, top + width / 2, width + 4, height - width / 2 + 2, SfPal.BLACK)
        s.disc(cx.toFloat(), (top + width / 2).toFloat(), width / 2f + 2f, SfPal.BLACK)
        s.rect(x, top + width / 2, width, height - width / 2, glass)
        s.disc(cx.toFloat(), (top + width / 2).toFloat(), width / 2f, glass)
        s.rect(cx, top, 1, height, SfPal.BLACK); s.rect(x, top + height / 2, width, 1, SfPal.BLACK)
        if (night) for (i in 0 until 4) { stars.add(x + 2 + DgGround.hash(i, 12, seed) % (width - 4)); stars.add(top + width / 2 + DgGround.hash(i, 13, seed) % (height - width / 2 - 2).coerceAtLeast(1)) }
    }
}
