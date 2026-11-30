package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.util.SecureAssets
import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du hub : une scène du jeu, dessinée par le jeu lui-même puis agrandie sans lissage. */
class SurvivorHubTileDrawable(private val context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val art = SvArt.load { name -> SecureAssets.text(context.assets, name) }
        val theme = SvThemes.ALL[0]
        // Une image de 120 pixels de large : le héros au milieu de la prairie, cerné.
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = PxScreen(sw, sh)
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
        for (i in 0 until 3) { s.rect(76 + i * 7, hy.toInt(), 3, 1, PxPal.CREAM); s.px(79 + i * 7, hy.toInt(), PxPal.WHITE) }
        PxTile.draw(canvas, s, w, h)
        PxTile.labelBand(canvas, w, h, .4f)
    }
}
