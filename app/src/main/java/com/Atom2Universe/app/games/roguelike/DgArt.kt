package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.util.SecureAssets
import android.content.Context
import android.graphics.Bitmap
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.survivor.SvBody
import com.Atom2Universe.app.games.survivor.SvLook
import com.Atom2Universe.app.games.survivor.SvPen
import com.Atom2Universe.app.games.survivor.SvPose
import com.Atom2Universe.app.games.survivor.look
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Toutes les images du Donjon depuis la refonte du 19/11/2026 : même moteur que Space Fight et
 * Survivor ([PxScreen], [PxSheet], [PxPal]). Les planches sont écrites en texte dans
 * `assets/pixel/` (fichiers `donjon_…`) ; le bestiaire est animé en code ([DgFoesA], [DgFoesB]) avec le kit de Survivor.
 *
 * Trois échelles : 1 sur la carte, 2 en combat, 3 pour un chef. L'agrandissement se fait sur le
 * dessin en lettres, avant le liseré et l'ombrage, qui restent donc en pixels fins.
 */
internal class DgArt(read: (String) -> String) {
    val font = PxFont(read(PxFont.ASSET) + "\n" + read("pixel/polices/donjon.txt"))
    val sheet = PxSheet(SHEETS.joinToString("\n\n") { read("pixel/$it") })

    private val looks: Map<String, SvLook> = (DgFoesA.looks + DgFoesB.looks).associateBy { it.id }
    private val bodies = HashMap<String, SvBody>()
    private val sprites = HashMap<String, PxSprite>()
    private val dimmed = HashMap<PxSprite, PxSprite>()
    private val tints = HashMap<SvBody, IntArray>()
    private val pen = SvPen()

    // ── Sprites ──────────────────────────────────────────────────────────────────────────────

    /** Un sprite de la planche à l'échelle voulue ; une case grise s'il manque, pour ne jamais planter. */
    fun sprite(name: String, scale: Int = 1, hull: String? = null, accent: String? = null, glass: String? = null): PxSprite =
        sprites.getOrPut("$name#$scale#$hull#$accent#$glass") {
            if (sheet.has(name)) sheet.custom(name, scale, hull, accent, glass) else placeholder(8 * scale)
        }

    fun has(name: String) = sheet.has(name)

    private fun placeholder(size: Int) = PxSprite(size, size, IntArray(size * size) { i ->
        val x = i % size; val y = i / size
        if (x == 0 || y == 0 || x == size - 1 || y == size - 1) PxPal.BLACK else PxPal.GREY
    })

    /** Le même sprite dans la pénombre des cases déjà vues. */
    fun dim(s: PxSprite): PxSprite = dimmed.getOrPut(s) { PxSprite(s.w, s.h, DgGround.dim(s.px)) }

    /** Une image Android d'un sprite, pour les panneaux (inventaire, forge). */
    fun bitmap(s: PxSprite): Bitmap = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888).apply { setPixels(s.px, 0, s.w, 0, 0, s.w, s.h) }

    // ── Bestiaire ────────────────────────────────────────────────────────────────────────────

    fun body(id: String, scale: Int): SvBody = bodies.getOrPut("$id#$scale") {
        val look = looks[id]?.takeIf { l -> l.parts.all { sheet.has(it.sprite) } } ?: FALLBACK
        SvBody(look, Array(look.parts.size) { i -> sprite(look.parts[i].sprite, scale) }, scale)
    }

    fun body(type: MonsterType, scale: Int): SvBody = body(type.name.lowercase(), scale)

    /** Dessine une créature, les pieds posés en ([footX], [footY]). */
    fun creature(s: PxScreen, body: SvBody, footX: Float, footY: Float, pose: SvPose, mirror: Boolean, flash: Int = 0) {
        pen.reset()
        body.look.anim(pen, pose)
        pen.paint(s, body, footX, footY - body.foot, mirror, flash)
    }

    /** Hauteur d'une créature au repos, des pieds au sommet. */
    fun height(body: SvBody): Float = body.foot - body.top

    /** Trois couleurs prises sur le corps : celles des éclats qui volent quand la créature est touchée. */
    fun tint(body: SvBody): IntArray = tints.getOrPut(body) {
        val count = HashMap<Int, Int>()
        for (sp in body.sprites) for (c in sp.px) if (c != 0 && c != PxPal.BLACK) count[c] = (count[c] ?: 0) + 1
        val top = count.entries.sortedByDescending { it.value }.map { it.key }
        IntArray(3) { top.getOrElse(it) { top.firstOrNull() ?: PxPal.WHITE } }
    }

    /** Une ombre pleine posée au sol (pas de trame : elle clignoterait quand la carte défile). */
    fun shadow(s: PxScreen, cx: Float, cy: Float, halfW: Float) {
        val hw = halfW.roundToInt().coerceAtLeast(2); val hh = (hw / 3f).roundToInt().coerceAtLeast(1)
        val ix = cx.roundToInt(); val iy = cy.roundToInt()
        for (dy in -hh..hh) {
            val span = (hw * kotlin.math.sqrt(1f - (dy * dy).toFloat() / (hh * hh + .5f))).toInt()
            DgGround.darken(s, ix - span, iy + dy, span * 2 + 1, 1, .55f)
        }
    }

    // ── Héros ────────────────────────────────────────────────────────────────────────────────

    enum class HeroPose { IDLE, WALK, WINDUP, SWING, CAST, BLOCK }

    /** Ce que le héros porte, traduit en sprites à une échelle donnée. Refait quand l'équipement change. */
    inner class HeroLook(hero: Hero, val scale: Int) {
        private val pieces = SLOTS.map { hero.equipped[it] }
        private val archetype = hero.archetype
        fun matches(hero: Hero) = hero.archetype == archetype && SLOTS.indices.all { hero.equipped[SLOTS[it]] === pieces[it] }

        private val weightOf = { slot: EquipSlot -> hero.equipped[slot]?.weight?.name?.lowercase() }
        private val gold = { slot: EquipSlot -> if (hero.equipped[slot]?.isotopeZ != null) "sun" else null }
        private val chestWeight = weightOf(EquipSlot.CHEST)
        private val helmWeight = weightOf(EquipSlot.HELMET)
        private val bootsRamp = BOOT_RAMPS[weightOf(EquipSlot.BOOTS)] ?: "dark"
        val legs = arrayOf("hero_legs_a", "hero_legs_b", "hero_legs_c").map { sprite(it, scale, accent = bootsRamp) }
        val chest = sprite("hero_chest_${chestWeight ?: "none"}", scale, accent = gold(EquipSlot.CHEST))
        val skirt = if (chestWeight == "cloth" || chestWeight == "ultralight") sprite("hero_skirt_$chestWeight", scale) else null
        val head = sprite("hero_head", scale)
        val helm = helmWeight?.let { sprite("hero_helm_$it", scale, accent = gold(EquipSlot.HELMET)) }
        val hand = sprite("hero_hand", scale)
        val weapon: Array<PxSprite>? = hero.equipped[EquipSlot.WEAPON]?.let { item ->
            val name = "w_${item.base.name.lowercase()}"
            if (sheet.has(name)) sheet.rotations16(sheet.custom(name, scale, accent = gold(EquipSlot.WEAPON))) else null
        }
        val offhandBase = hero.equipped[EquipSlot.OFFHAND]?.base
        val offhand = offhandBase?.let { sprite("o_${it.name.lowercase()}", scale, accent = gold(EquipSlot.OFFHAND)) }
    }

    /**
     * Dessine le héros, les pieds en ([footX], [footY]). Le dessin regarde à droite ; [mirror] le
     * retourne. [t] en secondes, [stride] en pixels parcourus, [k] l'avancement de la pose (0 à 1).
     */
    fun hero(s: PxScreen, look: HeroLook, footX: Float, footY: Float, pose: HeroPose, t: Float, stride: Float,
        mirror: Boolean, k: Float = 0f, hurt: Float = 0f, flash: Int = 0) {
        val sc = look.scale; val sign = if (mirror) -1f else 1f
        val bob = if (pose == HeroPose.IDLE && sin(t * 3.2f) > .35f) 1f else 0f
        val step = if (pose == HeroPose.WALK) sin(stride / 16f * 6.2831855f) else 0f
        val lift = if (pose == HeroPose.WALK && abs(step) > .4f) 1f else 0f
        val lean = when (pose) { HeroPose.SWING -> 2f; HeroPose.WINDUP -> -1f; else -> 0f } - hurt * 2f
        val cx = footX + lean * sign * sc; val cy = footY - 13f * sc
        fun put(sp: PxSprite, x: Float, y: Float, flip: Boolean = false) =
            s.blitC(sp, cx + x * sign * sc, cy + y * sc, flash, mirror != flip)
        val blocking = pose == HeroPose.BLOCK
        // La main gauche derrière le corps ; le bouclier, lui, se porte devant, au bras.
        val off = look.offhand
        val shield = look.offhandBase == ItemBase.SHIELD
        val offY = if (look.offhandBase == ItemBase.ORB) -4f + sin(t * 2.4f) * 1.5f else 2f
        if (off != null && !blocking && !shield) put(off, -6f, offY - bob)
        val legs = if (pose != HeroPose.WALK || abs(step) <= .4f) look.legs[0] else if (step > 0) look.legs[1] else look.legs[2]
        put(legs, 0f, 9f)
        look.skirt?.let { put(it, 0f, 7f - lift) }
        put(look.chest, 0f, 0f - bob - lift)
        put(look.head, 1f, -8f - bob - lift)
        look.helm?.let { put(it, 1f, -9f - bob - lift) }
        if (off != null && !blocking && shield) put(off, -1f, 4.5f - bob)
        // L'arme : son angle et la place de la main dépendent de la pose.
        var dir = 1; var hx = 6f; var hy = 3f
        when (pose) {
            HeroPose.IDLE -> { dir = 1; hy = 3f - bob }
            HeroPose.WALK -> { dir = 1; hy = 3f - lift; hx = 6f + step }
            HeroPose.WINDUP -> { dir = 15 - (k * 2f).toInt().coerceIn(0, 2); hx = 3f; hy = -5f - k }
            HeroPose.SWING -> { dir = (2 + (k * 4f).toInt()).coerceAtMost(5); hx = 8f; hy = -2f + k * 5f }
            HeroPose.CAST -> { dir = 0; hx = 6f; hy = -6f - sin(t * 9f) }
            HeroPose.BLOCK -> { dir = 15; hx = 1f; hy = 3f }
        }
        val w = look.weapon
        if (w != null) {
            val a = dir * (Math.PI / 8).toFloat()
            val index = if (mirror) (16 - dir) % 16 else dir
            s.blitC(w[index], cx + (hx + sin(a) * GRIP) * sign * sc, cy + (hy - cos(a) * GRIP) * sc, flash)
        }
        put(look.hand, hx, hy)
        if (off != null && blocking) put(off, 7f, 1f)
    }

    // ── Icônes d'objets et de reliques ───────────────────────────────────────────────────────

    /** Le nom du sprite d'un objet : son morceau de héros, ou son icône quand il ne se voit pas porté. */
    fun itemSprite(item: Equipment, scale: Int = 2): PxSprite {
        val weight = item.weight?.name?.lowercase() ?: "light"
        val accent = if (item.isotopeZ != null) "sun" else null
        return when (item.base) {
            ItemBase.HELMET -> sprite("hero_helm_$weight", scale, accent = accent)
            ItemBase.ARMOR -> sprite("hero_chest_$weight", scale, accent = accent)
            ItemBase.BOOTS -> sprite("icon_boots_$weight", scale, accent = accent)
            ItemBase.RING -> sprite("icon_ring", scale, glass = if (accent != null) "sun" else null)
            ItemBase.AMULET -> sprite("icon_amulet", scale, glass = if (accent != null) "sun" else null)
            else -> sprite((if (item.base.slot == EquipSlot.WEAPON) "w_" else "o_") + item.base.name.lowercase(), scale, accent = accent)
        }
    }

    private val relics = HashMap<Relic, PxSprite>()
    fun relic(relic: Relic): PxSprite = relics.getOrPut(relic) { PxSprite(RelicArt.SIZE, RelicArt.SIZE, RelicArt.pixels(relic)) }
    private val relicsBig = HashMap<Relic, PxSprite>()
    /** L'icône doublée (32 px), pour les boutons de combat. */
    fun relicBig(relic: Relic): PxSprite = relicsBig.getOrPut(relic) { double(this.relic(relic)) }

    // ── Texte et interface ───────────────────────────────────────────────────────────────────

    private val cleaned = HashMap<String, String>()
    /** Ramène un texte de l'appli à ce que la police pixel sait écrire. */
    fun clean(text: String): String = cleaned.getOrPut(text) {
        if (cleaned.size > 600) cleaned.clear()
        buildString(text.length) {
            for (c in text) when (c) {
                '·' -> append('•'); '−' -> append('-'); '→' -> append('▶'); '←' -> append('◀'); '↓' -> append('▼')
                '✦' -> append('★'); '|' -> append('/'); '&' -> append('+'); '[' -> append('('); ']' -> append(')'); '_' -> append('-')
                '\\' -> Unit
                else -> if (c == '\n' || c == ' ' || font.has(c.uppercaseChar()) || c in "’‘“”–—  ") append(c)
            }
        }
    }

    fun text(s: PxScreen, text: String, x: Int, y: Int, color: Int, align: Int = 0, scale: Int = 1, shadow: Int = PxPal.BLACK) =
        s.text(font, clean(text), x, y, color, align, scale, shadow)

    fun width(text: String, scale: Int = 1): Int = font.width(font.prepare(clean(text))) * scale

    /** Écrit [text] en le coupant sur plusieurs lignes ; rend la hauteur occupée. */
    fun paragraph(s: PxScreen, text: String, x: Int, y: Int, width: Int, color: Int, align: Int = 0): Int =
        s.paragraph(font, clean(text), x, y, width, color, align, PxPal.BLACK)

    /** Écrit [text] sur une ligne, à l'échelle 2 s'il tient dans [room], sinon à l'échelle 1. */
    fun fit(s: PxScreen, text: String, cx: Int, y: Int, room: Int, color: Int, big: Int = 2) {
        val scale = if (width(text, big) <= room) big else 1
        text(s, text, cx, y, color, 1, scale)
    }

    /** Un panneau : fond sombre, bord clair, coins coupés. */
    fun panel(s: PxScreen, x: Int, y: Int, w: Int, h: Int, border: Int = PxPal.STEEL, fill: Int = PxPal.NAVY) {
        s.rect(x + 1, y, w - 2, h, PxPal.BLACK); s.rect(x, y + 1, w, h - 2, PxPal.BLACK)
        s.rect(x + 2, y + 1, w - 4, h - 2, border); s.rect(x + 1, y + 2, w - 2, h - 4, border)
        s.rect(x + 2, y + 2, w - 4, h - 4, fill)
    }

    /** Un bouton en relief ; [face] : sa couleur (éteinte s'il est inactif), [pressed] l'enfonce d'un pixel. */
    fun button(s: PxScreen, x: Int, y: Int, w: Int, h: Int, face: Int, enabled: Boolean = true, pressed: Boolean = false) {
        val body = if (enabled) face else PxPal.SLATE
        val o = if (pressed) 1 else 0
        s.rect(x + 1, y + o, w - 2, h - o, PxPal.BLACK); s.rect(x, y + 1 + o, w, h - 2 - o, PxPal.BLACK)
        s.rect(x + 1, y + 1 + o, w - 2, h - 2 - o, DgGround.scale(body, .62f))
        s.rect(x + 1, y + 1 + o, w - 2, h - 4, body)
        s.rect(x + 2, y + 1 + o, w - 4, 1, if (enabled) lighten(body) else PxPal.STEEL)
    }

    /** Une jauge : cadre noir, fond sombre, remplissage avec son reflet. */
    fun bar(s: PxScreen, x: Int, y: Int, w: Int, h: Int, ratio: Float, color: Int, frame: Int = PxPal.BLACK) {
        s.rect(x, y, w, h, frame); s.rect(x + 1, y + 1, w - 2, h - 2, PxPal.NAVY)
        val fill = ((w - 2) * ratio.coerceIn(0f, 1f)).roundToInt().let { if (ratio > 0f) it.coerceAtLeast(1) else 0 }
        s.rect(x + 1, y + 1, fill, h - 2, color)
        if (h > 3) s.rect(x + 1, y + 1, fill, 1, lighten(color))
    }

    companion object {
        private val SHEETS = listOf("personnages/donjon_heros.txt", "personnages/donjon_ennemis_a.txt", "personnages/donjon_ennemis_b.txt", "objets/donjon_objets.txt", "decors/donjon_decor.txt", "interface/donjon_interface.txt", "decors/donjon_scenes_a.txt", "decors/donjon_scenes_b.txt", "decors/donjon_scenes_c.txt", "decors/donjon_scenes_d.txt", "decors/donjon_decor_grand.txt")
        private val SLOTS = EquipSlot.entries
        /** Distance du centre d'une arme à sa poignée, le long de la lame. */
        private const val GRIP = 6.5f
        private val BOOT_RAMPS = mapOf("cloth" to "purple", "light" to "sand", "heavy" to "steel", "medium" to "moss", "ultralight" to "void", "fur" to "bone")

        /** Corps de secours d'une espèce que les planches ne connaissent pas : une case qui respire. */
        private val FALLBACK = look("fallback", 8f, "?@0,0") { p, a -> p.lift(abs(sin(a.t * 3f)) * 2f) }

        fun lighten(color: Int): Int = (0xFF shl 24) or ((((color shr 16 and 255) + 255) / 2) shl 16) or
            ((((color shr 8 and 255) + 255) / 2) shl 8) or (((color and 255) + 255) / 2)

        /** La couleur d'une rareté dans la palette du jeu ; l'or pour une pièce de set d'isotope. */
        fun rarity(item: Equipment): Int = if (item.isotopeZ != null) PxPal.YELLOW else when (item.rarity) {
            Rarity.COMMON -> PxPal.PALE; Rarity.RARE -> PxPal.SKY; Rarity.EPIC -> PxPal.VIOLET
        }

        private val snapped = HashMap<Int, Int>()
        private const val PALETTE = "0123456789abcdefghijklmnopqrstuv"
        /** La couleur de la palette la plus proche d'une couleur quelconque (celles des reliques, des textes du combat). */
        fun snap(color: Int): Int = snapped.getOrPut(color) {
            val r = color shr 16 and 255; val g = color shr 8 and 255; val b = color and 255
            PALETTE.map { PxPal.of(it) }.minBy { p ->
                val dr = (p shr 16 and 255) - r; val dg = (p shr 8 and 255) - g; val db = (p and 255) - b
                dr * dr * 3 + dg * dg * 4 + db * db * 2
            }
        }

        /** La couleur d'un élément dans la palette du jeu. */
        fun element(e: Element): Int = when (e) {
            Element.FIRE -> PxPal.ORANGE; Element.ICE -> PxPal.CYAN; Element.LIGHTNING -> PxPal.YELLOW
            Element.POISON -> PxPal.LIME; Element.PHYSICAL -> PxPal.PALE; Element.HOLY -> PxPal.CREAM
        }

        fun elementRamp(e: Element): String = when (e) {
            Element.FIRE -> "fire"; Element.ICE -> "ice"; Element.LIGHTNING -> "sun"
            Element.POISON -> "lime"; Element.PHYSICAL -> "white"; Element.HOLY -> "gold"
        }

        fun double(s: PxSprite): PxSprite {
            val w = s.w; val h = s.h
            val out = IntArray(w * 2 * h * 2)
            for (y in 0 until h) for (x in 0 until w) {
                val c = s.px[y * w + x]; val o = y * 2 * w * 2 + x * 2
                out[o] = c; out[o + 1] = c; out[o + w * 2] = c; out[o + w * 2 + 1] = c
            }
            return PxSprite(w * 2, h * 2, out)
        }

        @Volatile private var instance: DgArt? = null
        /** Les images déjà chargées : les panneaux Android naissent après les vues du jeu. */
        val current: DgArt get() = instance ?: error("DgArt pas encore chargé")
        fun get(context: Context): DgArt = instance ?: synchronized(this) {
            instance ?: DgArt { path ->
                try { SecureAssets.text(context.applicationContext.assets, path) } catch (_: java.io.IOException) { "" }
            }.also { instance = it }
        }
    }
}
