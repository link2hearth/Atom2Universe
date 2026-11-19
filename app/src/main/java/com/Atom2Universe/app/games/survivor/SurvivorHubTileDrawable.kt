package com.Atom2Universe.app.games.survivor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : une scène du jeu, dessinée par le jeu lui-même puis agrandie sans lissage. */
class SurvivorHubTileDrawable(private val context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val art = SvArt.load { name -> context.assets.open(name).bufferedReader().use { it.readText() } }
        val theme = SvThemes.ALL[0]
        // Une image de 120 pixels de large : le héros au milieu de la prairie, cerné.
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = SfScreen(sw, sh)
        val tile = art.ground(theme)
        for (y in 0 until sh) for (x in 0 until sw) s.buf[y * sw + x] = tile[(y % SvArt.TILE) * SvArt.TILE + x % SvArt.TILE]
        val pen = SvPen(); val pose = SvPose()
        fun put(id: String, x: Float, y: Float, mirror: Boolean, stride: Float) {
            val body = art.body(id)
            pose.t = stride; pose.stride = stride; pose.seed = stride.toInt()
            pen.reset(); body.look.anim(pen, pose)
            SvArt.shadow(s, x, y + body.foot - 1f, body.halfWidth, 0xFF254A2E.toInt())
            pen.paint(s, body, x, y, mirror, 0)
        }
        val hy = sh * .3f
        put("jelly", 22f, hy - 8f, false, 3f); put("ladybug", 14f, hy + 14f, false, 9f)
        put("jellybig", 98f, hy - 6f, true, 5f); put("hornet", 104f, hy + 18f, true, 2f)
        put("boar", 30f, hy + 30f, false, 7f); put("jelly", 84f, hy + 30f, true, 12f)
        SvArt.shadow(s, 60f, hy + art.hero.foot - 1f, 6f, 0xFF254A2E.toInt())
        pose.t = 0f; pose.stride = 4f; pose.mode = 1
        pen.reset(); art.hero.look.anim(pen, pose); pen.paint(s, art.hero, 60f, hy, false, 0)
        s.blitC(art.weapons[0][4], 68f, hy + 1f)
        for (i in 0 until 3) { s.rect(76 + i * 7, hy.toInt(), 3, 1, SfPal.CREAM); s.px(79 + i * 7, hy.toInt(), SfPal.WHITE) }
        val bmp = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bmp.setPixels(s.buf, 0, sw, 0, 0, sw, sh)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(bmp, null, RectF(0f, 0f, w, h), paint)
        bmp.recycle()
        // Bande douce derrière le libellé : aucun texte n'est intégré à l'image.
        paint.shader = LinearGradient(0f, h * .4f, 0f, h, intArrayOf(Color.TRANSPARENT, 0xC00B0B14.toInt(), 0xE60B0B14.toInt()),
            floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .4f, w, h, paint)
    }
}
