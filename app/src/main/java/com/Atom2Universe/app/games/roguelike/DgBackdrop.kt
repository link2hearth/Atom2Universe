package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.sin

/**
 * Le fond d'un combat : en haut le mur de la salle ou le ciel et l'horizon, en bas le sol de la
 * région (le même que sur la carte). L'image est fabriquée une fois par combat ; seuls les
 * torches, les étoiles et quelques poussières bougent ensuite.
 */
internal class DgBackdrop(private val art: DgArt) {
    private var key = ""
    private var image = IntArray(0)
    private var iw = 0; private var ih = 0
    private var scratch: SfScreen? = null
    /** Les flammes à animer : x, y. */
    private val torches = ArrayList<Int>()
    private val stars = ArrayList<Int>()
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
        torches.clear(); stars.clear()
        val theme = themeOf(b)
        val ground = DgGround.of(theme)
        val tile = DgGround.TILE
        s.clear(SfPal.BLACK)
        moteColor = SfPal.GREY

        val wallTheme = when (b) {
            DungeonBackdrop.PIRATE_DECK_DAY, DungeonBackdrop.PIRATE_DECK_NIGHT -> null
            else -> if (ground.indoor) ground else null
        }
        if (wallTheme != null) {
            // Le mur : la paroi de la région, répétée, de plus en plus sombre vers le plafond.
            val rows = tile - DgGround.CAP
            var y = floorY - rows; var band = 0
            while (y > -rows) {
                var x = -((band * 13) % tile)
                while (x < w) {
                    // Les variantes décorées (fenêtre, fissure, mousse) seulement sur la rangée du bas, et rarement ailleurs.
                    val roll = DgGround.hash(x / tile, band, seed)
                    val v = if (band == 0) (if (roll % 3 == 0) roll / 3 % DgGround.VARIANTS else 0) else if (roll % 9 == 0) 1 else 0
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
                while (x < w) { DgGround.blit(s, wood.face[(x / tile) % DgGround.VARIANTS], tile, 0, DgGround.CAP, x, floorY - 14, tile, 14); x += tile }
                s.rect(0, floorY - 16, w, 3, SfPal.of('s')); s.rect(0, floorY - 13, w, 1, SfPal.BLACK)
                // Un mât et ses haubans.
                val mx = w * 2 / 3
                s.rect(mx - 4, 0, 9, floorY - 14, SfPal.of('p')); s.rect(mx - 3, 0, 3, floorY - 14, SfPal.of('q'))
                for (i in 0 until 40) { s.px(mx - 5 - i, floorY - 16 - i * 2, SfPal.of('r')); s.px(mx + 5 + i, floorY - 16 - i * 2, SfPal.of('r')) }
            } else {
                hills(s, w, floorY, b, seed)
                horizonProps(s, w, floorY, theme, b, seed)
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

        if (image.size != w * h) image = IntArray(w * h)
        System.arraycopy(s.buf, 0, image, 0, w * h)
        iw = w; ih = h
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
