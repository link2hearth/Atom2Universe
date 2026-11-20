package com.Atom2Universe.app.games.spacefight

import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : une scène du jeu, dessinée par le jeu lui-même puis agrandie sans lissage. */
class SpaceFightHubTileDrawable(private val context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val art = SfArt(PxSheet(context.assets.open("spacefight/sprites.txt").bufferedReader().use { it.readText() }))
        // Une image de 120 pixels de large, comme si l'on regardait un coin de l'écran du jeu.
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        // Un ciel léger, fait pour la tuile : une planète et quelques étoiles, sans calculer tout un décor de mission.
        val s = PxScreen(SfWorld.W, 300)
        s.clear(PxPal.BLACK)
        for (i in 0 until 60) s.px(120 + (i * 73) % 120, 40 + (i * 151) % 240, if (i % 4 == 0) PxPal.WHITE else PxPal.STEEL)
        s.blitC(SfSky(11).planet(SfSky.GAS, 34), 120f + 96f, 40f + sh * .72f)
        val ox = 120; val oy = 40
        s.blitC(art.sheet["grunt"], ox + 22f, oy + sh * .20f)
        s.blitC(art.sheet["swoop"], ox + 92f, oy + sh * .16f)
        s.blitC(art.sheet["diver"], ox + 106f, oy + sh * .40f)
        for (i in 0 until 5) s.blitC(art.orbs[i % 2][0], ox + 30f + i * 13f, oy + sh * (.34f + .03f * (i % 3)))
        s.blitC(art.shotVulcan, ox + 52f, oy + sh * .30f); s.blitC(art.shotVulcan, ox + 60f, oy + sh * .30f)
        s.blit(art.flame[0], ox + 51, oy + (sh * .48f).toInt() + 12); s.blit(art.flame[0], ox + 59, oy + (sh * .48f).toInt() + 12)
        s.blitC(art.player, ox + 56f, oy + sh * .48f)
        PxTile.draw(canvas, s, w, h, ox, oy, sw, sh)
        PxTile.labelBand(canvas, w, h, .4f)
    }
}
