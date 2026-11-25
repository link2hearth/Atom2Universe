package com.Atom2Universe.app.games.flipper

import android.content.Context
import android.graphics.Canvas
import com.Atom2Universe.app.games.pixel.PxLibrary
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxTile
import com.Atom2Universe.app.hub.CachedHubArtworkDrawable
import kotlin.math.acos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La tuile du hub : la Crypte, sobre. Une voûte en ogive sur un mur de briques à peine marqué, la lanterne à flamme
 * violette au milieu, deux squelettes de la horde, les batteurs en os et la bille. Agrandie sans lissage.
 */
class FlipperHubTileDrawable(private val context: Context) : CachedHubArtworkDrawable() {

    override fun render(canvas: Canvas, w: Float, h: Float) {
        val sw = 120; val sh = (sw * h / w).toInt().coerceIn(40, 240)
        val s = PxScreen(sw, sh)
        s.clear(WALL)
        // Les briques : des joints à peine plus clairs que le mur.
        for (y in 0 until sh step 8) {
            s.rect(0, y, sw, 1, JOINT)
            val shift = if ((y / 8) % 2 == 0) 0 else 8
            for (x in shift until sw step 16) s.rect(x, y, 1, 8, JOINT)
        }

        // La voûte : deux arcs de cercle qui se rejoignent en pointe ; au-dessus, la pierre pleine.
        val left = 5f; val right = sw - 6f; val mid = sw / 2f
        val wallY = sh * .24f; val apex = 3f
        val r = 80f
        val half = mid - left
        val stop = acos((half - r) / r)
        val rise = r * sin(stop)
        fun arcY(x: Float): Float {
            val dx = if (x < mid) x - left else right - x
            val th = acos(((dx - r) / r).coerceIn(-1f, 1f))
            return wallY - r * sin(th) * (wallY - apex) / rise
        }
        for (x in 0 until sw) {
            val fx = x + .5f
            val top = if (fx < left || fx > right) sh.toFloat() else arcY(fx)
            s.rect(x, 0, 1, top.roundToInt(), PLEIN)
            if (fx in left..right) { s.px(x, top.roundToInt(), STONE_LIGHT); s.px(x, top.roundToInt() + 1, STONE) }
        }
        s.rect(0, wallY.roundToInt(), left.toInt(), sh, PLEIN); s.rect(left.toInt(), wallY.roundToInt(), 1, sh, STONE_LIGHT)
        s.rect(right.toInt() + 1, wallY.roundToInt(), sw, sh, PLEIN); s.rect(right.toInt(), wallY.roundToInt(), 1, sh, STONE_LIGHT)

        // La lanterne : un bol de fer et sa flamme violette, dans une lueur tramée.
        val fires = PxLibrary.pack(context.assets, "objets/feux")
        val lx = mid; val ly = sh * .27f
        s.ring(lx, ly - 4f, 15f, GLOW, dotted = true)
        s.disc(lx, ly, 8f, PxPal.BLACK); s.disc(lx, ly, 7f, IRON); s.disc(lx, ly - 1f, 4.5f, IRON_LIGHT); s.disc(lx, ly - 2f, 3f, EMBER)
        val flame = fires.anim("camp_fire_purple")
        flame.put(s, flame.frames[0], lx.roundToInt(), (ly + 1f).roundToInt())

        // Deux squelettes, tournés l'un vers l'autre.
        val horde = PxLibrary.pack(context.assets, "personnages/horde")
        val skel = FlLook.of(horde.anim("hd_squelette_idle"))
        val sy = sh * .45f
        skel.put(s, skel.anim.frames[0], 30f, sy)
        val back = skel.flipped()
        back.put(s, back.anim.frames[2 % back.frames], sw - 30f, sy)

        // Les pentes et les batteurs en os, le gauche levé ; la bille part.
        val fy = sh * .66f
        for (side in 0..1) {
            val px = if (side == 0) 27f else sw - 27f
            val wx = if (side == 0) left + 1f else right - 1f
            FlArt.capsule(s, wx, fy - 14f, px, fy, 2f, 2f, STONE)
            val tx = if (side == 0) 53f else sw - 53f
            val ty = if (side == 0) fy - 10f else fy + 12f
            FlArt.capsule(s, px, fy, tx, ty, 6f, 4f, PxPal.BLACK)
            FlArt.capsule(s, px, fy, tx, ty, 5f, 3f, FlArt.BONE_BODY)
            FlArt.capsule(s, px, fy - 1f, tx, ty - 1f, 3f, 1f, FlArt.BONE_LIGHT)
        }
        s.blitC(FlArt.ball, 48f, fy - 26f)
        // Sa traînée, trois points qui pâlissent.
        for (k in 1..3) s.px((48f + k * 3f).roundToInt(), (fy - 26f + k * 4f).roundToInt(), if (k == 1) GLOW_LIGHT else GLOW)
        PxTile.draw(canvas, s, w, h)
        PxTile.labelBand(canvas, w, h, .55f)
    }

    private companion object {
        val WALL = 0xFF17121F.toInt()
        val JOINT = 0xFF201A2A.toInt()
        val PLEIN = 0xFF0B090F.toInt()
        val STONE = 0xFF3A3248.toInt()
        val STONE_LIGHT = 0xFF5E5272.toInt()
        val IRON = 0xFF2C2636.toInt()
        val IRON_LIGHT = 0xFF4A4058.toInt()
        val EMBER = 0xFF3B1640.toInt()
        val GLOW = 0xFF4A2A6A.toInt()
        val GLOW_LIGHT = 0xFF8A6AB0.toInt()
    }
}
