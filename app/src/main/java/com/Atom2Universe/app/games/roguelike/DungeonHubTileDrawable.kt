package com.Atom2Universe.app.games.roguelike

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.Atom2Universe.app.games.spacefight.SfScreen
import com.Atom2Universe.app.games.survivor.SvPose
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable

/**
 * La tuile du Donjon dans le hub : une salle du cachot, à gauche un squelette, à droite le héros
 * en armure lourde, face à face, dessinés comme en jeu.
 */
class DungeonHubTileDrawable(context: Context) : CachedHubArtworkDrawable() {
    private val app = context.applicationContext
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dst = RectF()

    override fun render(canvas: Canvas, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        // Les planches de sprites se lisent ici, hors du fil d'interface : la tuile se cuit à part.
        val art = DgArt.get(app)
        val tile = DgGround.TILE
        val sh = 116
        val sw = (sh * w / h).toInt().coerceIn(tile, 600)
        val s = SfScreen(sw, sh)
        val ground = DgGround.of(DungeonTheme.DUNGEON)
        var x = 0
        while (x < sw) {
            // Un mur nu, une torche de chaque côté de l'escalier.
            val column = x / tile; val middle = sw / 2 / tile
            val face = if (column == middle - 1 || column == middle + 1) DgGround.PLAIN else if (column % 3 == 0) 1 else 0
            DgGround.blit(s, ground.face[face], tile, 0, 0, x, 0, tile, tile)
            for (row in 1..3) DgGround.blit(s, ground.floor, DgGround.FLOOR, x % DgGround.FLOOR, row * tile % DgGround.FLOOR, x, row * tile, minOf(tile, sw - x), minOf(tile, sh - row * tile))
            x += tile
        }
        DgGround.darken(s, 0, tile, sw, 5, .68f)
        val cx = sw / 2f
        val stairs = art.sprite("sc_stairs")
        s.blit(stairs, (cx - stairs.w / 2f).toInt(), tile + 2)
        // Les pieds au-dessus de la bande du titre, qui assombrit le bas de la tuile.
        val foot = sh * .70f
        val gap = minOf(sw * .26f, 46f)
        val pose = SvPose().apply { t = .4f; windup = .5f; aimX = 1f }
        art.shadow(s, cx - gap, foot, 10f)
        art.creature(s, art.body(MonsterType.SKELETON, 2), cx - gap, foot, pose, false)
        art.shadow(s, cx + gap, foot, 12f)
        art.hero(s, art.HeroLook(champion(), 2), cx + gap, foot, DgArt.HeroPose.IDLE, 0f, 0f, true)
        val bitmap = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(s.buf, 0, sw, 0, 0, sw, sh)
        dst.set(0f, 0f, w, h)
        canvas.drawBitmap(bitmap, null, dst, paint)
        bitmap.recycle()
        // Assombrit la bande de titre comme les autres tuiles illustrées du hub.
        shade.shader = android.graphics.LinearGradient(0f, h * .6f, 0f, h,
            0x00101820, 0xD9101820.toInt(), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, h * .6f, w, h, shade)
        shade.shader = null
    }

    /** Le héros de la vitrine : l'armure la plus lourde, garnie d'or, l'épée et le bouclier. */
    private fun champion(): Hero {
        fun item(base: ItemBase, weight: ArmorWeight? = null) =
            Equipment(base, 1, Rarity.entries.last(), 0, 0, 0, emptyList(), emptyList(), 0, weight, 1)
        val hero = Hero.starter()
        for (base in ArmorWeight.WEIGHTED) hero.equipped[base.slot] = item(base, ArmorWeight.entries.last())
        hero.equipped[EquipSlot.WEAPON] = item(ItemBase.SWORD)
        hero.equipped[EquipSlot.OFFHAND] = item(ItemBase.SHIELD)
        return hero
    }
}
