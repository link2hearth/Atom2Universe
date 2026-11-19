package com.Atom2Universe.app.games.spacefight

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** La tuile du hub : une scène du jeu, dessinée par le jeu lui-même puis agrandie sans lissage. */
class SpaceFightHubTileDrawable(private val context: Context) : com.Atom2Universe.app.hub.CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val art = SfArt(SfSprites(context.assets.open("spacefight/sprites.txt").bufferedReader().use { it.readText() }))
        // Une image de 120 pixels de large, comme si l'on regardait un coin de l'écran du jeu.
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        // Un ciel léger, fait pour la tuile : une planète et quelques étoiles, sans calculer tout un décor de mission.
        val s = SfScreen(SfWorld.W, 300)
        s.clear(SfPal.BLACK)
        for (i in 0 until 60) s.px(120 + (i * 73) % 120, 40 + (i * 151) % 240, if (i % 4 == 0) SfPal.WHITE else SfPal.STEEL)
        s.blitC(SfSky(11).planet(SfSky.GAS, 34), 120f + 96f, 40f + sh * .72f)
        val ox = 120; val oy = 40
        s.blitC(art.sheet["grunt"], ox + 22f, oy + sh * .20f)
        s.blitC(art.sheet["swoop"], ox + 92f, oy + sh * .16f)
        s.blitC(art.sheet["diver"], ox + 106f, oy + sh * .40f)
        for (i in 0 until 5) s.blitC(art.orbs[i % 2][0], ox + 30f + i * 13f, oy + sh * (.34f + .03f * (i % 3)))
        s.blitC(art.shotVulcan, ox + 52f, oy + sh * .30f); s.blitC(art.shotVulcan, ox + 60f, oy + sh * .30f)
        s.blit(art.flame[0], ox + 51, oy + (sh * .48f).toInt() + 12); s.blit(art.flame[0], ox + 59, oy + (sh * .48f).toInt() + 12)
        s.blitC(art.player, ox + 56f, oy + sh * .48f)
        val bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bmp.setPixels(s.buf, oy * s.w + ox, s.w, 0, 0, sw, sh)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
        bmp.recycle()
        // Bande douce derrière le libellé : aucun texte n'est intégré à l'image.
        paint.shader = LinearGradient(0f, h * .4f, 0f, h, intArrayOf(Color.TRANSPARENT, 0xC00B0B14.toInt(), 0xE60B0B14.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .4f, w, h, paint)
    }
}
