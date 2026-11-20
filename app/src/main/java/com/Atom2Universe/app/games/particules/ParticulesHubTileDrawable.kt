package com.Atom2Universe.app.games.particules

import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : un coin de niveau, dessiné par le jeu lui-même puis agrandi sans lissage. */
class ParticulesHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = PxScreen(sw, sh)
        System.arraycopy(PaArt.tiles(sw, sh), 0, s.buf, 0, sw * sh)
        // Trois rangées de briques, dont une entamée.
        val rows = intArrayOf(0, 2, 5)
        var id = 0
        for ((r, tint) in rows.withIndex()) for (c in 0 until 5) {
            if (r == 2 && c in 1..2) continue
            PaArt.paint(s.buf, sw, sh, PaPiece(id++, PaShape.box(c * 24f, 6f + r * 12f, 24f, 12f), if (r == 0 && c == 3) PaCode.HARD else PaCode.NORMAL, tint))
        }
        // La brique fondue : sa pluie, un peu de vapeur, une flammèche de plasma.
        val drop = PaArt.RAMP[5]
        for (k in 0 until 26) s.rect(26 + (k * 11) % 44, 32 + (k * 7) % (sh / 3), 1, 2, drop[3])
        s.disc(46f, 27f, 4f, PxPal.WHITE); s.disc(52f, 25f, 3f, PxPal.PALE); s.disc(41f, 26f, 3f, PxPal.PALE)
        for (k in 0 until 14) s.px(60 + (k * 5) % 9, 24 + (k * 3) % 7, PaArt.PLASMA[k % PaArt.PLASMA.size])
        // La balle et la raquette.
        val by = sh * .5f
        s.disc(78f, by, 4f, PxPal.BLACK); s.disc(78f, by, 3f, PxPal.PALE); s.disc(77f, by - 1f, 1.2f, PxPal.WHITE)
        val py = (sh * .62f).toInt()
        s.rect(40, py, 40, 6, PxPal.BLACK); s.rect(41, py + 1, 38, 4, PxPal.GREY); s.rect(43, py, 34, 1, PxPal.WHITE); s.rect(41, py + 3, 22, 2, PxPal.ORANGE)
        PxTile.draw(canvas, s, w, h)
        PxTile.labelBand(canvas, w, h, .4f)
    }
}
