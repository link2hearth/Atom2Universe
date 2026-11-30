package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.util.SecureAssets
import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : une scène du jeu, dessinée par le jeu lui-même puis agrandie sans lissage. */
class SpaceFightHubTileDrawable(private val context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        fun text(path: String) = SecureAssets.text(context.assets, path)
        val art = SfArt(PxSheet(text("pixel/vaisseaux/spacefight_dessins.txt")), ships = PxPack(text("pixel/vaisseaux/vaisseaux.txt")),
            shipZones = PxPack(text("pixel/vaisseaux/vaisseaux_zones.txt"))).apply { dress(0, 0) }
        // Une image de 120 pixels de large, comme si l'on regardait un coin de l'écran du jeu.
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        // Un ciel léger, fait pour la tuile : une planète et quelques étoiles, sans calculer tout un décor de mission.
        val s = PxScreen(SfWorld.W, 300)
        s.clear(PxPal.BLACK)
        for (i in 0 until 60) s.px(120 + (i * 73) % 120, 40 + (i * 151) % 240, if (i % 4 == 0) PxPal.WHITE else PxPal.STEEL)
        s.blitC(SfSky(11).planet(SfSky.GAS, 34), 120f + 96f, 40f + sh * .72f)
        val ox = 120; val oy = 40
        art.foe("grunt", 0)?.let { s.blitC(it, ox + 26f, oy + sh * .18f) }
        art.foe("swoop", 0)?.let { s.blitC(it, ox + 94f, oy + sh * .14f) }
        for (i in 0 until 5) s.blitC(art.orbs[i % 2][0], ox + 30f + i * 13f, oy + sh * (.34f + .03f * (i % 3)))
        s.blitC(art.shotVulcan, ox + 52f, oy + sh * .30f); s.blitC(art.shotVulcan, ox + 60f, oy + sh * .30f)
        val fy = oy + (sh * .58f).toInt() + (art.player.h + 1) / 2 - 1
        s.blit(art.flame[0], ox + 51, fy); s.blit(art.flame[0], ox + 59, fy)
        s.blitC(art.player, ox + 56f, oy + sh * .58f)
        PxTile.draw(canvas, s, w, h, ox, oy, sw, sh)
        PxTile.labelBand(canvas, w, h, .4f)
    }
}
