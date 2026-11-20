package com.Atom2Universe.app.games.flipper

import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : trois cibles sous les étoiles, deux batteurs et une bille, agrandis sans lissage. */
class FlipperHubTileDrawable(@Suppress("UNUSED_PARAMETER") context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = PxScreen(sw, sh)
        s.clear(PxPal.NAVY)
        s.rect(0, 0, sw, sh / 3, PxPal.of('l'))
        for (i in 0 until 40) { val k = i * 7919 + 13; s.px((k * 31) % sw, (k * 17) % sh, if (i % 4 == 0) PxPal.PALE else PxPal.STEEL) }
        val mid = sh * .34f
        s.blitC(FlArt.smalls[0], 30f, mid - 8f); s.blitC(FlArt.bigs[0], 60f, mid - 8f); s.blitC(FlArt.freezers[0], 90f, mid - 8f); s.blitC(FlArt.smalls[1], 45f, mid + 18f); s.blitC(FlArt.smalls[0], 75f, mid + 18f)
        val fy = sh * .62f
        for (side in 0..1) {
            val px = if (side == 0) 26f else 94f; val tx = if (side == 0) 54f else 66f
            val ty = if (side == 0) fy + 12f else fy - 10f
            FlArt.capsule(s, px, fy, tx, ty, 6f, 4f, PxPal.BLACK)
            FlArt.capsule(s, px, fy, tx, ty, 5f, 3f, PxPal.ORANGE)
            FlArt.capsule(s, px, fy - 1f, tx, ty - 1f, 3f, 1f, PxPal.YELLOW)
        }
        s.blitC(FlArt.ball, 74f, fy - 24f)
        PxTile.draw(canvas, s, w, h)
        PxTile.labelBand(canvas, w, h, .55f)
    }
}
