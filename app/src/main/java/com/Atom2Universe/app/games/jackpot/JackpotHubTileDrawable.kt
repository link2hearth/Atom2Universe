package com.Atom2Universe.app.games.jackpot

import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : des clous, quelques billes, et une ligne de rouleaux, agrandis sans lissage. */
class JackpotHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = PxScreen(sw, sh)
        s.clear(PxPal.NAVY)
        val split = (sh * .42f).toInt()
        for (r in 0 until split / 12) for (k in 0 until 9) s.blit(JpArt.peg, 4 + k * 14 + (r and 1) * 7, 6 + r * 12)
        val spots = intArrayOf(20, 9, 47, 22, 66, 12, 88, 27, 104, 15, 35, 33)
        for (i in 0 until spots.size / 2) if (spots[i * 2 + 1] < split - 6) s.blit(JpArt.ball, spots[i * 2], spots[i * 2 + 1])
        // Les rouleaux : un bandeau doré, trois symboles identiques.
        s.rect(0, split, sw, 34, PxPal.ORANGE); s.rect(0, split, sw, 1, PxPal.CREAM); s.rect(2, split + 2, sw - 4, 30, PxPal.of('q'))
        for (i in 0 until 3) {
            val x = 6 + i * 37
            s.rect(x, split + 4, 34, 26, PxPal.WHITE)
            s.blit(JpArt.symbols[6], x + 6, split + 6)
        }
        PxTile.draw(canvas, s, w, h)
        PxTile.labelBand(canvas, w, h, .55f)
    }
}
