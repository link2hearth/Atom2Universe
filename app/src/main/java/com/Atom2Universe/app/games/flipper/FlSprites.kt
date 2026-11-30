package com.Atom2Universe.app.games.flipper

import com.Atom2Universe.app.util.SecureAssets
import android.content.res.AssetManager
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxLibrary
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.spacefight.SfNebula

/**
 * Une animation posée par le centre de ce qu'elle montre (et non par les pieds) : les ennemis du flipper sont des
 * disques, et leur dessin doit tomber dessus quel que soit le vide autour dans l'image d'origine. [dx], [dy] : du point
 * d'ancrage de l'animation au centre du dessin.
 */
class FlLook(val anim: PxAnim, private val dx: Int, private val dy: Int) {
    val frames: Int get() = anim.frames.size

    fun put(s: PxScreen, frame: PxSprite, x: Float, y: Float, flash: Int = 0) =
        anim.put(s, frame, Math.round(x) - dx, Math.round(y) - dy, flash)

    /** La même, tournée vers l'autre côté. */
    fun flipped(): FlLook = FlLook(anim.flipped(), -dx, dy)

    companion object {
        /** Centre du dessin visible dans la première image de [ref], rapporté à son ancrage ; [anim] le reprend. */
        fun of(anim: PxAnim, ref: PxAnim = anim): FlLook {
            val f = ref.frames[0]
            var x0 = f.w; var y0 = f.h; var x1 = -1; var y1 = -1
            val codes = f.codes
            val px = if (codes == null) f.px else null
            for (y in 0 until f.h) for (x in 0 until f.w) {
                val i = y * f.w + x
                val on = if (codes != null) codes[i].toInt() != 0 else (px!![i] ushr 24) != 0
                if (!on) continue
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
            }
            if (x1 < 0) return FlLook(anim, 0, 0)
            return FlLook(anim, (x0 + x1) / 2 - ref.ax, (y0 + y1) / 2 - ref.ay)
        }
    }
}

/**
 * Un ennemi dessiné : au repos, en train de lancer son sort (ou rien), à sa mort (ou rien) ; chacun tourné vers la
 * droite et vers la gauche. [overlay] : posé sous lui et animé (les réacteurs d'un vaisseau) ; [shield] : posé sur le
 * boss tant qu'il est blindé.
 */
class FlMob(
    val idle: Array<FlLook>, val cast: Array<FlLook>?, val death: Array<FlLook>?, val fps: Float,
    val overlay: Array<FlLook>? = null, val shield: Array<FlLook>? = null,
)

/**
 * Les dessins des cinq mondes, tirés de la bibliothèque commune (assets/pixel) :
 * - la Crypte : squelettes, momie, fantôme, chauve-souris, œil, rat, feu follet, nécromancien, crânes enflammés ;
 * - le Sous-bois : champignons, scarabée, oiseau blanc, serpent, moustique, lézard, grenouille, plante, tréant ;
 * - les Abysses : tritons, homme-poisson, méduse, gens-lézards et grenouilles du pack Foozle, roi tortue, pieuvre géante ;
 * - la Forge : diablotins, homme de braise, gobelins, orc, médecin de peste, golem, braseros ;
 * - le Cosmos : les vaisseaux Void (Nairan et Klaed), retournés pour descendre vers les batteurs, avec leurs réacteurs.
 * Le mimic porte les bonus partout sauf dans le Cosmos. Lus une fois, à l'ouverture du jeu ; une image n'est décodée
 * qu'à son premier dessin.
 */
class FlSprites(assets: AssetManager) {
    private val horde = PxLibrary.pack(assets, "personnages/horde")
    private val gandalf = PxLibrary.pack(assets, "personnages/gandalf_ennemis")
    private val monsters = PxLibrary.pack(assets, "personnages/monstres_animes")
    private val mimic = PxLibrary.pack(assets, "personnages/mimic")
    private val foozle = PxLibrary.pack(assets, "personnages/foozle")
    private val mattz = PxLibrary.pack(assets, "personnages/mattz_ennemis")
    private val bosses = PxLibrary.pack(assets, "personnages/flipper_boss")
    private val void = PxLibrary.pack(assets, "vaisseaux/void")
    private val fires = PxLibrary.pack(assets, "objets/feux")
    private val props = PxLibrary.pack(assets, "personnages/academie")
    private val cute = PxLibrary.pack(assets, "personnages/legacy_mignons")
    private val nature = PxLibrary.pack(assets, "decors/craftpix_nature")

    private val chest = mob(mimic, "mimic_idle", null, "mimic_death", 12f)

    /**
     * Les ennemis de chaque monde, dans l'ordre de [FlFoe] : petit, costaud, porteur, givreur, rétrécisseur, écarteur,
     * foreur, soigneur, protecteur, boss, orbe. Dans les packs, les bêtes regardent vers la gauche (elles viennent de
     * la droite dans l'Aventure).
     */
    val mobs: Array<Array<FlMob>> = arrayOf(
        arrayOf(
            mob(horde, "hd_squelette_idle", null, "hd_squelette_death", 9f),
            mob(gandalf, "ge_mummy_idle", null, "ge_mummy_death", 7f),
            chest,
            mob(monsters, "ghost_walk", "ghost_attack", "ghost_death", 7f),
            mob(gandalf, "ge_bat_idle", "ge_bat_attack", "ge_bat_death", 9f),
            mob(gandalf, "ge_eye_idle", "ge_eye_attack", "ge_eye_death", 8f),
            mob(gandalf, "ge_rat_idle", "ge_rat_attack", "ge_rat_death", 8f),
            mob(monsters, "wisp_attack", null, "wisp_death", 8f),
            mob(horde, "hd_squelette_arme_idle", "hd_squelette_arme_attack", "hd_squelette_arme_death", 9f),
            mob(gandalf, "ge_necro_idle", "ge_necro_attack", "ge_necro_death", 8f),
            mob(gandalf, "ge_burnskull_idle", null, "ge_burnskull_death", 10f),
        ),
        arrayOf(
            mob(gandalf, "ge_mushroom_idle", null, "ge_mushroom_death", 7f),
            mob(monsters, "bug_idle", null, "bug_death", 7f),
            chest,
            mob(monsters, "bird_white_attack", null, "bird_white_death", 8f),
            mob(monsters, "snake_idle", "snake_attack", "snake_death", 7f),
            mob(gandalf, "ge_mosquito_idle", "ge_mosquito_attack", "ge_mosquito_death", 9f),
            mob(monsters, "lizard_idle", "lizard_attack", "lizard_death", 8f),
            mob(monsters, "froggy_attack", null, "froggy_death", 6f),
            mob(gandalf, "ge_plant_idle", "ge_plant_attack", "ge_plant_death", 7f),
            mob(monsters, "treant_walk", "treant_attack", "treant_death", 6f),
            mob(monsters, "shroom_attack", null, "shroom_death", 8f),
        ),
        arrayOf(
            mob(foozle, "fz_triton_idle", null, "fz_triton_death", 8f),
            mob(monsters, "merman_walk", null, "merman_death", 6f),
            chest,
            mob(gandalf, "ge_slime_idle", "ge_slime_attack", "ge_slime_death", 7f),
            mob(foozle, "fz_commandant_idle", "fz_commandant_attack", "fz_commandant_death", 8f),
            mob(foozle, "fz_gardien_idle", "fz_gardien_attack", "fz_gardien_death", 8f),
            mob(foozle, "fz_ratcher_idle", "fz_ratcher_attack", "fz_ratcher_death", 9f),
            mob(foozle, "fz_potions_idle", null, "fz_potions_death", 8f),
            mob(foozle, "fz_grognard_idle", "fz_grognard_attack", "fz_grognard_death", 8f),
            mob(bosses, "fl_squid_idle", "fl_squid_attack", "fl_squid_death", 10f),
            mob(foozle, "fz_roitortue_idle", null, "fz_roitortue_death", 9f),
        ),
        arrayOf(
            mob(monsters, "imp_attack", null, "imp_death", 8f),
            mob(gandalf, "ge_burning_idle", null, "ge_burning_death", 8f),
            chest,
            mob(horde, "hd_gob_chaman_idle", "hd_gob_chaman_attack", "hd_gob_chaman_death", 8f),
            mob(horde, "hd_lezard_idle", "hd_lezard_attack", "hd_lezard_death", 8f),
            mob(gandalf, "ge_imp_idle", "ge_imp_attack", "ge_imp_death", 8f),
            mob(gandalf, "ge_orc_idle", "ge_orc_attack", "ge_orc_death", 7f),
            mob(gandalf, "ge_plague_idle", null, "ge_plague_death", 7f),
            mob(horde, "hd_gob_guerrier_idle", "hd_gob_guerrier_attack", "hd_gob_guerrier_death", 8f),
            mob(mattz, "ge_mz_golem_idle", "ge_mz_golem_attack", "ge_mz_golem_death", 9f),
            mob(fires, "camp_fire", null, null, 10f),
        ),
        arrayOf(
            ship("nairan", "chasseur"), ship("nairan", "fregate"), ship("nairan", "soutien"), ship("nairan", "eclaireur"),
            ship("klaed", "eclaireur"), ship("nairan", "torpilleur"), ship("nairan", "bombardier"), ship("klaed", "soutien"),
            ship("klaed", "bombardier"), ship("klaed", "croiseur", shield = true), ship("klaed", "chasseur"),
        ),
    )

    // Les bumpers : la flamme des lanternes (Crypte) et des braseros (Forge), violette ou orange au repos, blanche ou
    // jaune quand elle va tirer ; les champignons du Sous-bois et leur bouffée.
    val flame: PxAnim = fires.anim("camp_fire_purple")
    val flameHot: PxAnim = fires.anim("camp_fire_white")
    val forgeFlame: PxAnim = fires.anim("camp_fire")
    val forgeHot: PxAnim = fires.anim("camp_fire_yellow")
    val mushroom: PxAnim = cute.anim("sunny_mushroom_breath_no_gas")
    val gas: PxAnim = cute.anim("sunny_mushroom_gas_alone")
    /** Les stèles de la Crypte (deux formes, qui alternent), les cristaux des murs de la Forge, les bougies du plein. */
    val tombs: Array<PxSprite> = arrayOf(props.anim("g_tomb1").frames[0], props.anim("g_tomb2").frames[0])
    val crystal: PxSprite = nature.anim("cp_crystal_orange_5").frames[0]
    val candle: PxAnim = props.anim("fl_candle")
    /** La nébuleuse du Cosmos (celle de Space Fight), ou rien si elle ne se lit pas. */
    val nebula: SfNebula? = runCatching { SecureAssets.bytes(assets, "pixel/decors/nebuleuses/purple_08.bin") }
        .getOrNull()?.let { SfNebula.read(it) }?.also { it.colors("01hi", "01lm") }

    private fun mob(pack: PxPack, idle: String, cast: String?, death: String?, fps: Float): FlMob {
        val rest = pack.anim(idle)
        fun both(a: PxAnim): Array<FlLook> { val l = FlLook.of(a, rest); return arrayOf(l, l.flipped()) }
        return FlMob(both(rest), cast?.let { both(pack.anim(it)) }, death?.let { both(pack.anim(it)) }, fps)
    }

    /** Un vaisseau Void, pointe en bas : sa coque, ses réacteurs animés dessous, son explosion ; et son bouclier pour le boss. */
    private fun ship(people: String, kind: String, shield: Boolean = false): FlMob {
        val base = "void_${people}_$kind"
        val rest = upsideDown(void.anim(base))
        fun one(a: PxAnim): Array<FlLook> { val l = FlLook.of(a, rest); return arrayOf(l, l) }
        return FlMob(
            one(rest), null, one(upsideDown(void.anim("${base}_death"))), 10f,
            overlay = one(upsideDown(void.anim("${base}_engine"))),
            shield = if (shield) one(upsideDown(void.anim("${base}_shield"))) else null,
        )
    }

    /** La même animation, la tête en bas. */
    private fun upsideDown(a: PxAnim): PxAnim = PxAnim(Array(a.frames.size) { i ->
        val f = a.frames[i]
        val src = f.px
        val px = IntArray(src.size)
        for (y in 0 until f.h) System.arraycopy(src, (f.h - 1 - y) * f.w, px, y * f.w, f.w)
        PxSprite(f.w, f.h, px)
    }, a.ax, a.h - 1 - a.ay, a.restW, a.restH, a.base)
}
