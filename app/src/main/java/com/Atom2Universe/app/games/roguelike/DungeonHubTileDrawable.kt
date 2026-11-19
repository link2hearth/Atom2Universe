package com.Atom2Universe.app.games.roguelike

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.survivor.SvPose
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/** La tuile du Donjon dans le hub : une salle, l'escalier, le héros entre un squelette et un gobelin, dessinés comme en jeu. */
class DungeonHubTileDrawable(context: Context) : CachedHubArtworkDrawable() {
    private val art = DgArt.get(context)
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dst = RectF()

    override fun render(canvas: Canvas, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val tile = DgGround.TILE
        val sh = tile * 3
        val sw = (sh * w / h).toInt().coerceIn(tile, 600)
        val s = SfScreen(sw, sh)
        val ground = DgGround.of(DungeonTheme.DUNGEON)
        var x = 0
        while (x < sw) {
            DgGround.blit(s, ground.face[(x / tile) % DgGround.VARIANTS], tile, 0, 0, x, 0, tile, tile)
            for (row in 1..2) DgGround.blit(s, ground.floor, DgGround.FLOOR, x % DgGround.FLOOR, row * tile, x, row * tile, minOf(tile, sw - x), tile)
            x += tile
        }
        DgGround.darken(s, 0, tile, sw, 5, .68f)
        val cx = sw / 2f
        val stairs = art.sprite("sc_stairs")
        s.blit(stairs, (cx - stairs.w / 2f).toInt(), tile + 4)
        val pose = SvPose()
        val foot = sh - 10f
        art.shadow(s, cx - sw * .26f, foot, 10f)
        art.creature(s, art.body(MonsterType.SKELETON, 2), cx - sw * .26f, foot, pose, false)
        art.shadow(s, cx + sw * .26f, foot, 10f)
        art.creature(s, art.body(MonsterType.GOBLIN, 2), cx + sw * .26f, foot, pose, true)
        art.shadow(s, cx, foot + 2f, 12f)
        art.hero(s, art.HeroLook(Hero.starter(), 2), cx, foot + 2f, DgArt.HeroPose.IDLE, 0f, 0f, false)
        val bitmap = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(s.buf, 0, sw, 0, 0, sw, sh)
        dst.set(0f, 0f, w, h)
        canvas.drawBitmap(bitmap, null, dst, paint)
        // Assombrit la bande de titre comme les autres tuiles illustrées du hub.
        shade.shader = android.graphics.LinearGradient(0f, h * .6f, 0f, h,
            0x00101820, 0xD9101820.toInt(), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .6f, w, h, shade)
        shade.shader = null
    }
}
