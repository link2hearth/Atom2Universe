package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgCatalog
import com.Atom2Universe.app.crypto.rpg.engine.RpgItem
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgState
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxLight
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxMaterial
import com.Atom2Universe.app.games.pixel.PxBand
import com.Atom2Universe.app.games.pixel.PxHills
import com.Atom2Universe.app.games.pixel.PxMountains
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxVfx

/**
 * Les images de l'idle RPG. Rien d'Android ici : le banc d'essai s'en sert aussi.
 *
 * Deux sources : [sheet], les icônes dessinées à la main (`assets/pixel/objets/aventure_icones.txt`), et [pack], tout le reste :
 * personnages, monstres, effets et décors du pack « Legacy Collection » (`personnages/aventure_heros_et_monstres.txt`, `decors/aventure_mondes.txt`),
 * pièces d'équipement du « basic asset pack » (`objets/equipement.txt`). Dans le pack rien n'est retourné ni repeint :
 * c'est ici que chaque rôle reçoit son sens (l'équipe regarde à droite, les monstres à gauche) et ses couleurs.
 */
class RpgArt(source: String, packSource: String, zombieSource: (() -> String)? = null,
             piecesSource: String,
             /** Le texte de `decors/skins/<clé>.txt`, un décor à débloquer ; null : la bande ne montre que les décors de base. */
             private val skinSource: ((String) -> String?)? = null,
             /** Les critters de la forêt mystérieuse ([CRITTER_PACK]), lus au premier étage des critters ; sans lui, cherchés dans [pack]. */
             critterSource: (() -> String)? = null,
             /** La horde du camp de guerre ([HORDE_PACK]), lue au premier étage de la horde ; sans elle, cherchée dans [pack]. */
             hordeSource: (() -> String)? = null,
             /**
              * Les planches d'un habit aux dessins intacts ([ZonedHero.packs] : Shaia, le bandit, la chevalière…), lues la
              * première fois qu'il se montre ; sans elles, cherchées dans [pack].
              */
             private val fineSource: ((List<String>) -> String)? = null) {
    val sheet = PxSheet(source)
    val pack = PxPack(packSource)
    /**
     * Les planches du pack GandalfHardcore ([NEW_PACKS]) : les héros en pièces de personnage empilées ([heroPieces])
     * et les ennemis.
     */
    val pieces: PxPack = PxPack(piecesSource)
    /**
     * Les zombies (`personnages/zombies.txt`, toutes leurs animations) : une grosse planche, lue seulement au premier étage
     * de zombies ou à l'ouverture de leur page du bestiaire. Sans [zombieSource], ils sont cherchés dans [pack].
     */
    private val undeadPack: PxPack by lazy {
        zombieSource?.let { read -> PxPack(read()) } ?: pack
    }
    private val critterPack: PxPack by lazy {
        critterSource?.let { read -> PxPack(read()) } ?: pack
    }
    private val hordePack: PxPack by lazy {
        hordeSource?.let { read -> PxPack(read()) } ?: pack
    }
    /** Les planches des habits aux dessins intacts déjà lues, par habit ([finePack]). */
    private val finePacks = HashMap<String, PxPack>()
    private fun finePack(hero: ZonedHero): PxPack = synchronized(finePacks) {
        finePacks.getOrPut(hero.key) { fineSource?.let { read -> PxPack(read(hero.packs)) } ?: pack }
    }
    private val shaiaPack: PxPack get() = finePack(SHAIA)
    private val icons = Lru<String, PxSprite>(ICONS_KEPT)
    /** Les images de la planche déjà agrandies, par échelle puis par nom : les demander à chaque image ne fabrique rien. */
    private val plain = Array(4) { HashMap<String, PxSprite>() }

    /** Une image de la planche, à l'échelle 1 (icônes) ou 2 (décor). */
    fun sprite(name: String, scale: Int = 1): PxSprite = plain[scale].getOrPut(name) { sheet.custom(name, scale) }

    /** Le début du nom des dessins d'un emplacement dans `objets/equipement.txt` (`item_<pièce>_<modèle>_<numéro>`). */
    private fun pieceName(slot: RpgSlot, book: Boolean): String = when (slot) {
        RpgSlot.WEAPON -> "weapon"; RpgSlot.HELMET -> "hat"
        RpgSlot.ARMOR -> "body"; RpgSlot.BOOTS -> "boots"
        RpgSlot.SHIELD -> "shield"; RpgSlot.GLOVES -> "gloves"
        RpgSlot.RING -> "ring"; RpgSlot.AMULET -> if (book) "book" else "amulet"
    }

    private val designLists = HashMap<RpgSlot, Array<String>>()

    /**
     * Tous les dessins d'un emplacement, du plus modeste au plus riche (modèle après modèle ; l'emplacement de
     * l'amulette reçoit aussi les livres). Ils sont rangés en six parts égales, une par ancien monde ([zoneStart]) :
     * une pièce tire sa part au hasard ([RpgRules.designWorld]), si bien que tous tombent dès l'étage 1.
     */
    private fun designs(slot: RpgSlot): Array<String> = designLists.getOrPut(slot) {
        val out = ArrayList<String>()
        for (model in 0 until RpgRules.MODELS)
            for (book in if (slot == RpgSlot.AMULET) booleanArrayOf(false, true) else booleanArrayOf(false)) {
                val base = "item_" + pieceName(slot, book) + "_" + model + "_"
                var k = 0
                while (pack.has(base + k)) { out += base + k; k++ }
            }
        out.toTypedArray()
    }

    /** Où commencent, dans la liste de l'emplacement, les dessins de la part [world] du catalogue. */
    private fun zoneStart(slot: RpgSlot, world: Int): Int = designs(slot).size * world / RpgWorld.ALL.size

    /** Ce que le moteur a besoin de savoir des dessins : combien chaque part du catalogue en a par emplacement, et lequel porte une pièce. */
    val catalog = object : RpgCatalog {
        override fun size(slot: RpgSlot, world: Int): Int = zoneStart(slot, world + 1) - zoneStart(slot, world)
        // L'identifiant est brassé pour que deux pièces tombées à la suite n'aient pas deux dessins voisins.
        override fun skin(item: RpgItem): Int = (((item.id * 2654435761L) ushr 13) % size(item.slot, item.world)).toInt()
        // Ce qu'évoque le nom du dessin, pour ses sorts (table écrite par tools/rpg/ecrire_elements.py).
        override fun element(item: RpgItem): Int =
            RpgItemElements.CODES[item.slot.ordinal].getOrElse(zoneStart(item.slot, item.world) + skin(item)) { '0' } - '0'
        override fun power(item: RpgItem): Int =
            RpgItemElements.POWERS[item.slot.ordinal].getOrElse(zoneStart(item.slot, item.world) + skin(item)) { '-' }.let { if (it == '-') -1 else it - 'A' }
        // Son set, d'après le tableau des noms (table écrite par tools/rpg/ecrire_sets.py).
        override fun set(item: RpgItem): Int = designSet(item.slot, item.world, skin(item))
        override fun designSet(slot: RpgSlot, world: Int, skin: Int): Int =
            RpgSetLooks.OF[slot.ordinal].getOrElse(zoneStart(slot, world) + skin) { -1 }
    }


    /** Le rang du dessin de cette pièce parmi tous ceux de son emplacement : c'est aussi le rang de son nom (`rpg_item_names_<emplacement>`). */
    fun designIndex(item: RpgItem): Int = zoneStart(item.slot, item.world) + catalog.skin(item)

    private fun designName(item: RpgItem): String = designs(item.slot)[designIndex(item)]

    /**
     * Décodée sans passer par le cache de la planche : seules les [ICONS_KEPT] dernières sont gardées (un sac plein et
     * l'équipement du héros y tiennent), les mille autres dessins ne restent pas en mémoire.
     */
    private fun icon(name: String): PxSprite = icons.getOrPut(name) { pack.fresh(name, null).frames[0] }

    /** Une icône de l'interface de la bande (`objets/interface_bande`) : bag, map (les décors), mug, chest, skull, coin, ore, dust. */
    fun ui(name: String): PxSprite = icon("ui_$name")

    /** Les images de tous les dessins de l'emplacement [slot] dans la part [world] du catalogue, dans l'ordre de leurs numéros. */
    fun zone(slot: RpgSlot, world: Int): Array<PxSprite> = zoneStart(slot, world).let { from -> Array(catalog.size(slot, world)) { icon(designs(slot)[from + it]) } }

    /**
     * L'icône d'une pièce (sac, fiches). Chaque part du catalogue a ses dessins pour chaque emplacement (une vingtaine, tirés du
     * « basic asset pack ») : la pièce en reçoit un pour de bon, tiré de son identifiant, si bien que deux épées
     * tombées au même endroit ne se ressemblent pas. La rareté se lit sur le cadre de la case, pas sur l'icône.
     */
    fun icon(item: RpgItem): PxSprite = icon(designName(item))

    /** Un des dessins de l'emplacement [slot] dans la part [world] du catalogue, le [pick]-ième (en boucle) : les leurres de la roulette de l'antre. */
    fun designIcon(slot: RpgSlot, world: Int, pick: Int): PxSprite =
        icon(designs(slot)[zoneStart(slot, world) + Math.floorMod(pick, catalog.size(slot, world).coerceAtLeast(1))])

    /** Un dessin du pack tel quel (effets, décors). */
    fun anim(name: String): PxAnim = pack.anim(name)

    /** Le mimic, qui regarde à gauche : une de ses animations (walk, idle, reveal, bite, tongue, death, hide). */
    fun mimic(name: String): PxAnim = mimics.getOrPut(name) { pack.anim("mimic_$name") }
    /** Le portail d'un étage bonus de la sorte [kind] ([RpgTally.YARD], [RpgTally.WOODS], [RpgTally.CAMP]) : [PORTALS_PACK]. */
    fun portal(kind: Int): PxAnim = pieces.anim("portal_" + PORTAL_KEYS[kind.coerceIn(0, PORTAL_KEYS.size - 1)])
    private val mimics = HashMap<String, PxAnim>()

    /** Le mimic au combat, à la place du monstre. */
    val mimicLook: FoeLook by lazy { FoeLook(mimic("idle"), 0, 10f) }

    /** Un élément de décor, dans les couleurs que lui donne son monde. L'heure du jour, c'est [RpgBackdrop] qui l'éclaire. */
    fun prop(p: Prop, k: Int): PxAnim {
        val name = p.names[k % p.names.size]
        if (p.tints.isNotEmpty()) {
            // Une couleur par emplacement : le même dessin, repeint (les bougies).
            val n = k % p.tints.size
            val tint = p.tints[n] ?: return pack.anim(name)
            val made = tintedEach.getOrPut(p) { arrayOfNulls(p.at.size) }
            // Avec des zones, seule la zone 1 change (la cire, pas la flamme).
            return made[k] ?: (if (pack.has(name + "_zones")) pack.zoned(name, "${p.key}$n") { zone, c -> if (zone == 1) tint(c) else c }
                               else pack.anim(name, "${p.key}$n", tint)).also { made[k] = it }
        }
        val tint = p.tint ?: return pack.anim(name)
        return tinted.getOrPut(p) { HashMap() }.getOrPut(name) { pack.anim(name, p.key, tint) }
    }
    private val tintedEach = java.util.IdentityHashMap<Prop, Array<PxAnim?>>()

    /** Une bande du décor [look] : dans son fichier à lui si c'est un décor à débloquer. */
    fun layer(look: WorldLook, name: String): PxAnim = look.skin?.let { skinPack(it)?.anim(name) } ?: pack.anim(name)

    /** Un élément du décor [look] (les décors à débloquer ne sont jamais repeints). */
    fun prop(look: WorldLook, p: Prop, k: Int): PxAnim =
        look.skin?.let { s -> p.names[k % p.names.size].let { n -> skinPack(s)?.takeIf { it.has(n) }?.anim(n) } } ?: prop(p, k)

    /** Les fichiers des décors déjà lus : les quatre derniers montrés (celui de la bande, le précédent, le caveau du mimic, l'antre). */
    private val skinPacks = LinkedHashMap<String, PxPack>(4, .75f, true)

    private fun skinPack(key: String): PxPack? {
        skinPacks[key]?.let { return it }
        val text = skinSource?.invoke(key) ?: return null
        val made = PxPack(text)
        skinPacks[key] = made
        if (!loose) while (skinPacks.size > 4) skinPacks.remove(skinPacks.keys.first())
        return made
    }

    /** Pendant [loosely] : les décors lus en plus ne chassent pas ceux de la bande, et sont oubliés juste après. */
    private var loose = false

    /**
     * Dessine en passant (les aperçus des décors) : les fichiers lus pendant [block] ne restent pas en mémoire et ne
     * chassent pas ceux que la bande montre.
     */
    fun <T> loosely(block: () -> T): T {
        val before = HashSet(skinPacks.keys)
        loose = true
        try { return block() } finally {
            loose = false
            skinPacks.keys.retainAll(before)
        }
    }

    /**
     * Le décor [key] (une clé de [RpgSkins.KEYS]) ; null sans fichiers de décors (bancs d'essai) ou s'il n'existe pas.
     * Le décor de base d'un autre monde ([RpgSkins.WORLD_KEYS]) est celui de [WORLDS].
     */
    fun skinLookOf(key: String): WorldLook? {
        if (skinSource == null) return null
        RpgSkins.worldOf(key).let { if (it >= 0) return WORLDS[it] }
        return skinLooks[key] ?: skinTable(key)?.also { skinLooks[key] = it }
    }

    /**
     * Le décor [key] tel que l'écrit l'outil des décors ([RpgSkinTables]), plus son feu de camp ([SKIN_FIRES]) : un
     * groupe de plus au premier plan, qui passe tiré au sort comme les autres. L'ancien feu du campement s'en va.
     */
    private fun skinTable(key: String): WorldLook? {
        val table = RpgSkinTables.look(key)?.let { withMountains(key, it) } ?: return null
        // Les décors au ciel vivant qui ont leur journée, comme la Prairie (le soir, la nuit, l'aube ; leurs nuages en prennent les couleurs).
        val look = if (LIVE_SKIES[key]?.cycle == true) WorldLook(table.layers, table.props, table.path, table.weather, true, table.skin,
            table.sky, table.planes, table.dusk) else table
        val fire = SKIN_FIRES[key] ?: return look
        val name = if (fire.isEmpty()) "camp_fire" else "camp_fire_$fire"
        // Au même plan que les éléments du premier plan à la finesse de la bande, devant les bandes, derrière le chemin.
        val near = look.props.firstOrNull { it.grain == 1 && it.speed >= 1f && it.fly == 0f }
        val prop = Prop(arrayOf(name), 876, intArrayOf(), 1f, near?.before ?: (look.layers.size - 1), 24, fps = 10f,
            lift = near?.lift ?: 14, light = CAMP_FIRE_LIGHT, lightColor = FIRE_LIGHTS[fire] ?: 0)
        val at = look.props.size
        val dropped = look.props.indices.filter { look.props[it].names[0] in OLD_FIRES }.toSet()
        val planes = look.planes.map { pl -> Plane(pl.speed, pl.keep, pl.groups.filter { g -> g.props.none { it in dropped } }.toTypedArray()) }.toMutableList()
        val first = planes.indexOfFirst { it.speed >= 1f }
        val group = Group(26, intArrayOf(at), intArrayOf(0))
        if (first >= 0) planes[first] = Plane(planes[first].speed, planes[first].keep, planes[first].groups + group)
        else planes += Plane(1f, 1, arrayOf(group))
        return WorldLook(look.layers, look.props + prop, look.path, look.weather, look.cycle, look.skin, look.sky,
            planes.toTypedArray(), look.dusk)
    }

    /**
     * Le décor [table] dont la bande peinte de montagnes laisse la place à des montagnes calculées ([MOUNTAINS]) ; les
     * éléments posés avant les bandes suivantes suivent leur bande.
     */
    private fun withMountains(key: String, table: WorldLook): WorldLook {
        val replaces: Int
        val planes: List<Pair<Float, PxBand.Spec>>
        val m = MOUNTAINS[key]
        val hills = HILLS[key]
        if (hills != null) { replaces = hills.replaces; planes = hills.planes }
        else if (m != null) { replaces = m.replaces; planes = m.planes }
        else return table
        val made = planes.mapIndexed { j, (speed, plane) -> Layer("${key}_monts_$j", speed, 0f, plane.grain, ridge = plane) }
        val layers = table.layers.toMutableList().apply { removeAt(replaces); addAll(replaces, made) }
        // Les éléments posés avant les bandes suivantes restent devant les mêmes bandes.
        val more = made.size - 1
        val props = table.props.map { if (it.before > replaces) it.movedBefore(it.before + more) else it }
        return WorldLook(layers.toTypedArray(), props.toTypedArray(), table.path, table.weather, table.cycle, table.skin,
            table.sky, table.planes, table.dusk)
    }

    private fun Prop.movedBefore(b: Int) = Prop(names, period, at, speed, b, margin, fps, lift, glow, tint, key, tints,
        light, lightColor, fly, bob, grain, deep)

    /** Les bandes calculées, une par plan ([PxMountains], [PxHills]) : faites au premier passage, gardées ensuite. */
    private val ranges = HashMap<PxBand.Spec, PxBand>()

    @Synchronized
    fun mountains(plane: PxBand.Spec): PxBand = ranges.getOrPut(plane) { plane.build() }

    /** La boule à paysage (`objets/boules`), avec sa neige qui tombe : dessinée deux fois plus fin que la bande. */
    fun globe(): PxAnim = pack.anim("globe")


    private val skinLooks = HashMap<String, WorldLook>()

    /** Le décor que la bande montre (voir [RpgRules.skinShown]) ; null : celui de base, la Prairie ([WORLDS]). */
    fun skinLook(s: RpgState): WorldLook? {
        if (skinSource == null) return null
        val key = RpgRules.skinShown(s) ?: return null
        return skinLookOf(key)
    }

    /** Le dragon endormi de l'antre, où s'ouvrent les coffres ([RpgSkins.LAIR]) ; null sans fichiers de décors (bancs d'essai). */
    fun lairDragon(): PxAnim? = if (skinSource == null) null else skinPack(RpgSkins.LAIR)?.anim(RpgSkins.LAIR + "_dragon")

    /**
     * Un objet du décor de l'antre, à côté du dragon : `window` (le vitrail), `sack` ; null s'il manque.
     */
    fun lairProp(key: String): PxAnim? =
        if (skinSource == null) null else runCatching { skinPack(RpgSkins.LAIR)?.anim(RpgSkins.LAIR + "_" + key) }.getOrNull()

    /** La salle au trésor où l'on se bat contre le mimic ([RpgSkins.VAULT]) ; null sans fichiers de décors (bancs d'essai). */
    fun vaultLook(): WorldLook? {
        if (skinSource == null) return null
        val key = RpgSkins.VAULT
        return skinLooks[key] ?: skinTable(key)?.also { skinLooks[key] = it }
    }

    /** Les éléments déjà repeints : la bande les redemande à chaque image. */
    private val tinted = java.util.IdentityHashMap<Prop, HashMap<String, PxAnim>>()

    /**
     * Un monstre à l'écran : son animation (il regarde à gauche), la hauteur où il vole, sa cadence. [second] : le
     * dessin qui prend sa place sous la moitié de sa vie (le chevalier à l'épée enchantée), décodé seulement ce jour-là.
     */
    class FoeLook(val anim: PxAnim, val lift: Int, val fps: Float, val fine: Int = 1, val acts: Acts? = null,
                  secondOf: (() -> FoeLook)? = null) {
        val hasSecond = secondOf != null
        val second: FoeLook? by lazy { secondOf?.invoke() }
        /** Sa taille au repos, en pixels de la bande ([fine] > 1 : son dessin est [fine] fois plus fin qu'elle). */
        val restW: Int get() = anim.restW / fine
        val restH: Int get() = anim.restH / fine
        /**
         * Le vide à gauche de son dessin au repos, en pixels de la bande : posé à sa place de combat, son dessin
         * commence là. La bande le rapproche d'autant du héros (les dessins de la horde ont de grandes marges).
         */
        val pad: Int by lazy {
            val f = anim.frames[0]
            val codes = f.codes
            val px = if (codes == null) f.px else null
            var minX = f.w
            for (y in 0 until f.h) for (x in 0 until minX) {
                val i = y * f.w + x
                if (if (codes != null) codes[i].toInt() != 0 else (px!![i] ushr 24) != 0) { minX = x; break }
            }
            if (minX >= f.w) 0 else maxOf(0, (anim.restW / 2 - anim.ax + minX) / fine)
        }
    }

    /**
     * Tout ce que sait faire un monstre qui a plus d'une animation (les zombies) : son repos ([FoeLook.anim], parfois
     * un second, [idle2]), sa marche et sa course d'arrivée, ses coups (ils alternent ; [hits] : la part de chacun
     * où le coup porte) et ses morts (elles alternent aussi). Toutes regardent à gauche et partagent le même point des pieds.
     * [wait] : son repos pendant la marche, à la place de [walk] (le loup-garou attend en homme) ; [intro] : jouée une
     * fois au début du combat (sa transformation), ou quand ce dessin prend la place du premier ([FoeLook.second]).
     */
    class Acts(val idle2: PxAnim?, val walk: PxAnim, val run: PxAnim?, val attacks: Array<PxAnim>, val hits: FloatArray,
               val deaths: Array<PxAnim>, val walkFps: Float, val hurt: PxAnim? = null, val intro: PxAnim? = null,
               val wait: PxAnim? = null)

    /**
     * Le zombie de la vague [wave] d'un étage de zombies : neuf zombies différents, qui changent d'un étage à
     * l'autre, puis leur chef au marteau. Chacun a la finesse de son dessin ([ZombieCast.fine]).
     * Il vient avec toutes ses animations ; seules celles du zombie en cours sont gardées décodées.
     */
    fun zombie(foe: RpgFoe, floor: Int, wave: Int): FoeLook {
        val kind = if (foe.boss) RpgRules.ZOMBIE_KINDS else RpgRules.zombieKind(floor, wave)
        acting?.let { if (actingKind == kind) return it }
        val z = undeadCast(kind)
        fun get(name: String): PxAnim = undeadPack.fresh("z_${z.name}_$name", null).flipped()
        val walk = get("walk")
        val attacks = Array(z.attacks.size) { get(z.attacks[it]) }
        val acts = Acts(if (z.idle2) get("idle2") else null, walk, if (z.run) get("run") else null,
            attacks, FloatArray(attacks.size) { (z.hits[it] + .5f) / attacks[it].frames.size },
            Array(z.deaths.size) { get(z.deaths[it]) }, if (kind >= ZOMBIES.size) 6f else 9f)
        return FoeLook(undeadLook(kind).anim, 0, ZOMBIE_IDLE_FPS, z.fine, acts).also { acting = it; actingKind = kind }
    }

    private var acting: FoeLook? = null
    private var actingKind = -1

    private fun undeadCast(kind: Int): ZombieCast = if (kind >= ZOMBIES.size) ZOMBIE_CHIEF else ZOMBIES[kind]

    /** Le zombie de la sorte [kind] au repos ; au-delà de la dernière : leur chef. */
    private fun undeadLook(kind: Int): FoeLook = undead.getOrPut(undeadCast(kind).name) { undeadIdle(kind) }

    private fun undeadIdle(kind: Int): FoeLook {
        val z = undeadCast(kind)
        // Le chien n'a pas de repos dans le pack : il se tient debout et respire, d'après une image de sa marche.
        val raw = if (z.idle) undeadPack.fresh("z_${z.name}_idle", null).flipped() else breathing(undeadPack.fresh("z_${z.name}_walk", null).flipped(), 0)
        return FoeLook(raw, 0, ZOMBIE_IDLE_FPS, z.fine)
    }

    /**
     * Le critter de la vague [wave] d'un étage des critters (pack Foozle) : douze bêtes qui tournent d'une vague et
     * d'un étage à l'autre, un quart plus grands que leur dessin (couche quatre fois plus fine, chaque pixel en fait
     * cinq : sa demande du 23/11, « un peu petits »), puis leur chef, le roi tortue, une fois et demie plus grand
     * (couche deux fois plus fine, chaque pixel en fait trois). Ils regardent à droite dans le pack : tout est retourné. Seul le critter en cours reste décodé.
     */
    fun critter(foe: RpgFoe, floor: Int, wave: Int): FoeLook {
        val kind = if (foe.boss) RpgRules.CRITTER_KINDS else RpgRules.critterKind(floor, wave)
        critterActing?.let { if (critterKind == kind) return it }
        val c = critterCast(kind)
        val chief = kind >= CRITTERS.size
        val k = if (chief) 3 else 5
        fun get(name: String): PxAnim = critterPack.fresh("fz_${c.key}_$name", null).flipped().enlarged(k)
        val attacks = Array(c.attacks.size) { get(c.attacks[it]) }
        // L'image où porte le coup (mesurée par l'outil), jamais avant le premier tiers : l'élan se voit.
        val hits = FloatArray(attacks.size) {
            val n = attacks[it].frames.size
            (maxOf(RpgCritterTables.HITS["${c.key}_${c.attacks[it]}"] ?: (n / 2), n / 3) + .5f) / n
        }
        val acts = Acts(null, get(c.walk), null, attacks, hits, arrayOf(get("death")), 10f, get("hurt"))
        return FoeLook(get("idle"), 0, CRITTER_IDLE_FPS, if (chief) 2 else 4, acts).also { critterActing = it; critterKind = kind }
    }

    private var critterActing: FoeLook? = null
    private var critterKind = -1

    private fun critterCast(kind: Int): CritterCast = if (kind >= CRITTERS.size) CRITTER_CHIEF else CRITTERS[kind]


    /**
     * Le monstre de la vague [wave] d'un étage de la horde (giga pack MutterPixel) : dix gobelins, squelettes et bêtes
     * de guerre qui tournent d'une vague et d'un étage à l'autre, puis leur chef, le warg. Les gobelins et les bêtes
     * sont dessinés à la finesse de la bande ; les squelettes, deux fois plus petits dans le pack, sont grandis une fois
     * et demie sur une couche deux fois plus fine (chaque pixel en fait trois) ; le warg, un quart plus grand (couche
     * quatre fois plus fine, chaque pixel en fait cinq). Ils regardent à droite dans le pack : tout est retourné.
     */
    fun horde(foe: RpgFoe, floor: Int, wave: Int): FoeLook {
        val kind = if (foe.boss) RpgRules.HORDE_KINDS else RpgRules.hordeKind(floor, wave)
        hordeActing?.let { if (hordeKind == kind) return it }
        val c = hordeCast(kind)
        val chief = kind >= HORDE.size
        val (k, fine) = when { chief -> 5 to 4; c.small -> 3 to 2; else -> 1 to 1 }
        fun get(name: String): PxAnim = hordePack.fresh("hd_${c.key}_$name", null).flipped().let { if (k > 1) it.enlarged(k) else it }
        val attack = get("attack")
        val n = attack.frames.size
        // L'image où porte le coup (mesurée par l'outil), jamais avant le premier tiers : l'élan se voit.
        val hit = (maxOf(RpgHordeTables.HITS[c.key] ?: (n / 2), n / 3) + .5f) / n
        val acts = Acts(null, get("walk"), null, arrayOf(attack), floatArrayOf(hit), arrayOf(get("death")), 9f,
            if (c.small) get("hurt") else null)
        return FoeLook(get("idle"), 0, HORDE_IDLE_FPS, fine, acts).also { hordeActing = it; hordeKind = kind }
    }

    private var hordeActing: FoeLook? = null
    private var hordeKind = -1

    private fun hordeCast(kind: Int): HordeCast = if (kind >= HORDE.size) HORDE_CHIEF else HORDE[kind]


    /** Le camp de guerre de la horde ([RpgSkins.HORDE]) ; null sans fichiers de décors (bancs d'essai) : le cimetière. */
    fun hordeLook(): WorldLook? {
        if (skinSource == null) return null
        val key = RpgSkins.HORDE
        return skinLooks[key] ?: skinTable(key)?.also { skinLooks[key] = it }
    }

    /** La forêt mystérieuse des critters ([RpgSkins.CRITTERS]) ; null sans fichiers de décors (bancs d'essai) : le cimetière. */
    fun critterLook(): WorldLook? {
        if (skinSource == null) return null
        val key = RpgSkins.CRITTERS
        return skinLooks[key] ?: skinTable(key)?.also { skinLooks[key] = it }
    }

    /** Les flammes des coffres déjà faites, par rareté et taille : la scène des coffres en montre trois à la fois. */
    private val flames = Lru<Int, PxAnim>(12)

    /**
     * La flamme de `effets/auras.txt` (pack Legacy) aux couleurs de la rareté [rarity], étirée pour envelopper un
     * coffre de [w] × [h] pixels ; le point des pieds de l'effet est le milieu de son bas.
     */
    fun flame(rarity: Int, w: Int, h: Int): PxAnim = flames.getOrPut((rarity shl 22) or (w shl 11) or h) {
        val ramp = PxPal.RAMPS.getValue(RARITY[rarity])
        val src = pack.anim(FLAME, "glow$rarity") { c -> FLAME_MARKS.indexOf(c).let { if (it < 0) c else PxPal.of(ramp[it + 1]) } }
        val tw = (w * 3 / 2 + 12).coerceAtLeast(16)
        val th = (h * 3 / 2 + 14).coerceAtLeast(16)
        PxAnim(Array(src.frames.size) { i ->
            val f = src.frames[i]
            PxSprite(tw, th, IntArray(tw * th) { f.px[(it / tw) * f.h / th * f.w + (it % tw) * f.w / tw] })
        }, tw / 2, th, tw, th)
    }

    /**
     * Le monstre [beast] dans son dessin [drawing] ([RpgRules.drawings]), pour le bestiaire : toute son animation de
     * repos, dans les couleurs de son dessin et à sa taille dans le pack (la case l'agrandit). Rien n'est gardé ici :
     * le bestiaire garde ses images tant qu'il les montre.
     */
    fun beastIdle(beast: Int, drawing: Int): FoeLook {
        if (beast == RpgRules.MIMIC) return mimicLook
        if (beast >= RpgRules.NEWCOMERS) return GH_FOES[RpgRules.NEWCOMER_WORLD][RpgRules.beastPlace(beast)].castAt(drawing)
            .let { c -> FoeLook(pieces.fresh("ge_${c.key}_idle", null), c.lift, c.fps) }
        if (beast >= RpgRules.HORDE) return FoeLook(hordePack.fresh("hd_${hordeCast(beast - RpgRules.HORDE).key}_idle", null).flipped(), 0, HORDE_IDLE_FPS)
        if (beast >= RpgRules.CRITTER) return FoeLook(critterPack.fresh("fz_${critterCast(beast - RpgRules.CRITTER).key}_idle", null).flipped(), 0, CRITTER_IDLE_FPS)
        val world = RpgRules.beastWorld(beast)
        if (world < 0) return undeadIdle(beast - RpgWorld.ALL.size * RpgRules.WORLD_BEASTS)
        val c = GH_FOES[world][RpgRules.beastPlace(beast)].castAt(drawing)
        if (c.key == WARRIOR) return warrior(0)
        return FoeLook(pieces.fresh("ge_${c.key}_idle", null), c.lift, c.fps)
    }

    /**
     * Le rang du dessin [drawing] (1 et plus) du monstre [beast] dans `rpg_beasts_alt` : les autres dessins de chaque
     * place ([GhCast.alts]), dans l'ordre de [GH_FOES] ; -1 s'il n'en a pas.
     */
    fun altName(beast: Int, drawing: Int): Int {
        val world = RpgRules.beastWorld(beast); val place = RpgRules.beastPlace(beast)
        var k = 0
        for (w in GH_FOES.indices) for (p in GH_FOES[w].indices) {
            if (w == world && p == place) return if (drawing in 1..GH_FOES[w][p].alts.size) k + drawing - 1 else -1
            k += GH_FOES[w][p].alts.size
        }
        return -1
    }

    /**
     * Le rang du monstre [beast] dans `rpg_beasts_gh` (huit noms par monde, dans l'ordre de [GH_FOES]) ; -1 s'il garde
     * son nom de `rpg_beasts` (zombies, critters, horde, mimic).
     */
    fun ghBeast(beast: Int): Int {
        val worlds = RpgWorld.ALL.size * RpgRules.WORLD_BEASTS
        val world: Int; val slot: Int
        when {
            beast >= RpgRules.NEWCOMERS -> { world = RpgRules.NEWCOMER_WORLD; slot = RpgRules.beastPlace(beast) }
            beast >= RpgRules.CRITTER -> return -1
            beast >= RpgRules.EXTRA -> (beast - RpgRules.EXTRA).let { world = it / 2; slot = 6 + it % 2 }
            beast < worlds -> { world = beast / RpgRules.WORLD_BEASTS; slot = beast % RpgRules.WORLD_BEASTS }
            else -> return -1
        }
        if (world !in GH_FOES.indices) return -1
        return world * 8 + slot
    }

    /**
     * Les ennemis déjà habillés, par monde, place, palier de couleurs et dessin : les
     * derniers seulement (les grands boss pèsent plusieurs Mo une fois décodés), le plus ancien part le premier.
     */
    private val ghFoes = object : LinkedHashMap<Int, FoeLook>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, FoeLook>?): Boolean = size > GH_KEPT
    }

    /**
     * Un ennemi ([ENEMIES_PACK], fait par tools/pixel/convertir_gandalf_ennemis.py), à la
     * place [slot] du monde [world], dans le dessin du combat [pick] ([GhCast.keyAt]) : son repos, sa marche, ses coups
     * (un ou deux ; l'image où chacun porte : [RpgFoeTables.HITS], [RpgFoeTables.HITS2]), sa mort, et « touché » s'il
     * l'a. Ses couleurs changent tous les dix étages ([tier]) quand le pack lui en donne ([RpgFoeTables.COLORS]). Il
     * regarde déjà à gauche. Décodé sans passer par le cache de la planche : seul [ghFoes] le garde.
     */
    private fun ghFoe(world: Int, slot: Int, drawn: Int, slotCast: GhCast, gh: PxPack, pick: Int): FoeLook {
        val c = slotCast.castAt(pick)
        val name = c.key
        val alt = if (c === slotCast) 0 else slotCast.alts.indexOf(c) + 1
        // Le palier ramené à ceux que le dessin a vraiment : un boss d'une seule palette garde une seule entrée.
        val tier = RpgFoeTables.COLORS[name]?.let { drawn % it.size } ?: 0
        val key = ((world * 8 + slot) * 16 + tier) * 8 + alt
        return ghFoes[key] ?: ghLook(c, gh, ghColors(name, tier)).also { ghFoes[key] = it }
    }

    /** Toutes les animations du dessin [c], dans les couleurs [recolor] ; son second dessin ([GhCast.second]) attend qu'on le demande. */
    private fun ghLook(c: GhCast, gh: PxPack, recolor: ((Int) -> Int)?): FoeLook {
        val name = c.key
        fun get(a: String): PxAnim = gh.fresh("ge_${name}_$a", recolor).let { if (c.big > 1) it.enlarged(c.big) else it }
        fun opt(a: String): PxAnim? = if (gh.has("ge_${name}_$a")) get(a) else null
        val two = gh.has("ge_${name}_attack2")
        val attacks = if (two) arrayOf(get("attack"), get("attack2")) else arrayOf(get("attack"))
        val hits = FloatArray(attacks.size) {
            ((if (it == 0) HITS.getValue(name) else HITS2.getValue(name)) + .5f) / attacks[it].frames.size
        }
        val acts = Acts(null, get("walk"), null, attacks, hits, arrayOf(get("death")), c.fps,
            if (name in HURT) get("hurt") else null, intro = opt("intro"), wait = opt("wait"))
        val next = c.second
        return FoeLook(get("idle"), c.lift, c.fps, c.fine, acts, next?.let { n -> { ghLook(n, gh, null) } })
    }

    /** L'habillage [tier] d'un ennemi du pack : chaque couleur de ses dessins remplacée par celle du même rang ; ses
     *  couleurs du pack reviennent tour à tour (deux couleurs : l'une, l'autre, l'une…). */
    private fun ghColors(key: String, tier: Int): ((Int) -> Int)? {
        val rows = RpgFoeTables.COLORS[key] ?: return null
        val to = rows[tier % rows.size].takeIf { tier % rows.size > 0 } ?: return null
        val from = rows[0].split(' ')
        val dst = to.split(' ')
        val map = HashMap<Int, Int>(from.size * 2)
        for (i in from.indices) map[from[i].toInt(16) or OPAQUE] = dst[i].toInt(16) or OPAQUE
        return { color -> map[color or OPAQUE] ?: color }
    }

    /** Les zombies au repos : celui du combat et le suivant (le bestiaire fait les siens, [beastIdle]). */
    private val undead = Lru<String, FoeLook>(3)

    /**
     * Le monstre [foe] du monde [world]. Sa couleur change tous les dix étages (un boss : au hasard de [pick]) ; les deux boss du monde se
     * relaient tous les dix étages ([RpgRules.secondBoss]). [dress] : la
     * tenue de la guerrière, quand c'est elle (0 : celle du dessin ; voir [nextDress]). [pick] : le tirage du
     * combat, pour les places à plusieurs dessins ([GhCast.alts]).
     */
    fun foe(world: Int, foe: RpgFoe, floor: Int, dress: Int = 0, pick: Int = 0): FoeLook {
        // Les places d'un monde : ses quatre premiers ordinaires, ses deux boss, puis ses deux autres ordinaires.
        val slot = when {
            foe.boss -> if (RpgRules.secondBoss(floor)) 5 else 4
            foe.common < 4 -> foe.common
            else -> foe.common + 2
        }
        // Un boss tire ses couleurs au hasard à chaque combat ([pick]), parmi celles qu'il a ; les autres en changent tous les dix étages.
        val tier = if (foe.boss) pick ushr 8 else (floor - 1) / 10
        val c = GH_FOES[world][slot]
        return when {
            c.key == WARRIOR || c.castAt(pick).key == WARRIOR -> bigWarrior(dress)
            else -> ghFoe(world, slot, tier, c, pieces, pick)
        }
    }

    /**
     * Le monstre des mondes au rang [beast] du bestiaire, dans son dessin [drawing] (27/11/2026 : les découvertes
     * choisissent ce dessin, [RpgEngine.comingLook]). Un monstre ordinaire change de couleurs tous les dix étages, un
     * boss au hasard de [pick] ; [dress] : la tenue de la guerrière, quand c'est elle.
     */
    fun foeLook(beast: Int, drawing: Int, floor: Int, dress: Int = 0, pick: Int = 0): FoeLook {
        val world = RpgRules.beastWorld(beast).coerceIn(0, GH_FOES.size - 1)
        val slot = RpgRules.beastPlace(beast).coerceIn(0, GH_FOES[world].size - 1)
        val c = GH_FOES[world][slot]
        val tier = if (slot == 4 || slot == 5) pick ushr 8 else (floor - 1) / 10
        return if (c.castAt(drawing).key == WARRIOR) bigWarrior(dress) else ghFoe(world, slot, tier, c, pieces, drawing)
    }

    /** Une table qui ne garde que ses [keep] entrées les plus récemment demandées. */
    private class Lru<K, V>(private val keep: Int) : LinkedHashMap<K, V>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > keep
    }

    /** Les tenues de la guerrière déjà habillées : celle du dessin (le bestiaire) et celle du combat en cours. */
    private val warriors = HashMap<Int, FoeLook>()

    /**
     * La guerrière (`personnages/guerriere.txt`, pack « Warrior » de Clembod), boss des premiers étages de la Prairie,
     * dans la tenue [dress] : elle arrive en ruée puis en courant, attend en garde, frappe de deux façons (le grand
     * coup d'épée, l'attaque en ruée), plie sous un coup critique et joue toute sa chute. Dans le pack elle regarde à
     * droite : tout est retourné.
     */
    private fun warrior(dress: Int): FoeLook = warriors[dress] ?: run {
        if (warriors.size > 1) warriors.keys.retainAll(setOf(0))
        fun get(name: String) = dressed("warrior_$name", dress)
        val attacks = arrayOf(get("attack"), get("dash_attack"))
        val acts = Acts(null, get("run"), get("dash_dust"), attacks, floatArrayOf((5 + .5f) / attacks[0].frames.size, (3 + .5f) / attacks[1].frames.size),
            arrayOf(get("death")), 11f, get("hurt"))
        FoeLook(get("idle"), 0, 8f, 1, acts).also { warriors[dress] = it }
    }

    /** La guerrière du style « Nouveaux dessins », par tenue (seule la dernière est gardée, avec celle du dessin). */
    private val bigWarriors = HashMap<Int, FoeLook>()

    /**
     * La guerrière dans le style « Nouveaux dessins » : les héros du pack sont plus grands que ceux d'avant, elle y
     * paraîtrait petite pour un boss. Elle passe sur la couche fine ([FoeLook.fine] = 2), chaque pixel de son dessin
     * en faisant trois : une fois et demie sa taille, sans rien épaissir d'autre.
     */
    private fun bigWarrior(dress: Int): FoeLook = bigWarriors[dress] ?: run {
        if (bigWarriors.size > 1) bigWarriors.keys.retainAll(setOf(0))
        val w = warrior(dress)
        val a = w.acts!!
        val acts = Acts(a.idle2?.enlarged(3), a.walk.enlarged(3), a.run?.enlarged(3), Array(a.attacks.size) { a.attacks[it].enlarged(3) },
            a.hits, Array(a.deaths.size) { a.deaths[it].enlarged(3) }, a.walkFps, a.hurt?.enlarged(3))
        FoeLook(w.anim.enlarged(3), w.lift * 2, w.fps, 2, acts).also { bigWarriors[dress] = it }
    }

    /**
     * Un compagnon ([RpgPals]) dans une apparence : repos, marche, geste (son repos s'il n'en a pas) ; [fine] : sa taille
     * en quarts de son dessin ; [lift] : à combien de pixels du sol il vole (0 : il marche).
     */
    class PalLook(val idle: PxAnim, val run: PxAnim, val act: PxAnim, val fine: Int, val lift: Int)
    private val palLooks = HashMap<String, PalLook>()

    /** L'apparence [skin] d'un compagnon, à la taille de son dessin, qui regarde à droite. */
    /**
     * Le dessin [id] du chat qui vit dans son coin ([RpgCat.NAMES]), dans la robe [coat] ([CAT_COATS]) : le demander à
     * chaque image ne fabrique rien.
     */
    fun cat(id: Int, coat: Int = 0): PxAnim {
        val c = coat.coerceIn(0, CAT_COATS.size - 1)
        val row = catAnims[c] ?: arrayOfNulls<PxAnim>(RpgCat.NAMES.size).also { catAnims[c] = it }
        return row[id] ?: (if (c == 0) pieces.anim("cat_" + RpgCat.NAMES[id]) else pieces.anim("cat_" + RpgCat.NAMES[id], "coat$c", CAT_RECOLOR[c]))
            .also { row[id] = it }
    }
    private val catAnims = arrayOfNulls<Array<PxAnim?>>(CAT_COATS.size)

    /** La robe du chat d'origine que porte l'apparence [skin] (`cat`, `cat_coat1`…), ou -1 : un autre chat, une autre bête. */
    fun catCoat(skin: String): Int = when {
        skin == "cat" -> 0
        skin.startsWith("cat_coat") -> skin.removePrefix("cat_coat").toIntOrNull()?.takeIf { it in 1 until CAT_COATS.size } ?: -1
        else -> -1
    }

    fun palLook(skin: String): PalLook = palLooks.getOrPut(skin) {
        val p = pieces
        fun get(vararg names: String): PxAnim? = names.firstOrNull { p.has(it) }?.let { p.anim(it) }
        // Les anciens dessins du pack Legacy (`lg_` : le feu follet, le fantôme) sont dans [pack], sans marche.
        if (skin.startsWith("lg_")) return@getOrPut pack.anim(skin.removePrefix("lg_")).let { PalLook(it, it, it, palFine(skin), palLift(skin)) }
        // Une robe du renard ou du chien (« dessin~robe ») : le dessin d'origine repeint ([coatRecolor]).
        if ('~' in skin) {
            val look = skin.substringBefore('~'); val k = skin.substringAfter('~').toIntOrNull() ?: 0
            val fn = coatRecolor(look, k)
            fun painted(vararg names: String): PxAnim? = names.firstOrNull { p.has(it) }?.let { if (fn == null) p.anim(it) else p.anim(it, "coat$k", fn) }
            val idle = painted(look + "_idle") ?: mimic("idle")
            val run = painted(look + "_run", look + "_walk") ?: idle
            return@getOrPut PalLook(idle, run, painted(look + "_act") ?: idle, palFine(look), palLift(look))
        }
        // Une couleur du feu follet : son dessin repeint ([WISP_COATS]).
        if (skin.startsWith("wisp_coat")) {
            val k = skin.removePrefix("wisp_coat").toIntOrNull()?.coerceIn(1, WISP_COATS.size - 1) ?: 1
            val a = p.anim("gc_wisp_idle", "wisp$k", WISP_RECOLOR[k])
            return@getOrPut PalLook(a, a, a, palFine(skin), palLift(skin))
        }
        val coat = catCoat(skin)
        if (coat >= 0) return@getOrPut PalLook(cat(RpgCat.SIT_POSE, coat), cat(RpgCat.WALK_ANIM + RpgCat.R, coat),
            cat(RpgCat.SIT_POSE, coat), palFine(skin), palLift(skin))
        val idle = get(skin + "_idle") ?: mimic("idle")
        val run = get(skin + "_run", skin + "_walk") ?: idle
        PalLook(idle, run, get(skin + "_act") ?: idle, palFine(skin), palLift(skin))
    }

    /**
     * Sa taille en quarts de son dessin ([TEAM_FINE] : telle quelle). Les cowboys, les cultistes et le krampus sont d'un
     * quart plus petits (à la taille de l'archer), les fantômes de moitié : comme avant la refonte.
     */
    fun palFine(skin: String): Int = when {
        skin.startsWith("gc_cowboy") || skin.startsWith("gc_cult") || skin == "gc_krampus" -> 3
        skin.startsWith("gc_ghost") || skin == "nw_wizard" -> 2
        else -> TEAM_FINE
    }

    /** Ceux qui volent : la chauve-souris, les fées, les feux follets. */
    fun palLift(skin: String): Int = when {
        skin == "nw_bat" -> 16
        skin.startsWith("nw_fairy") -> 10
        skin.endsWith("wisp") || skin.startsWith("wisp_coat") -> 6
        else -> 0
    }

    private val eggs = arrayOfNulls<PxSprite>(3)

    /**
     * L'œuf d'un compagnon, dessiné ici (aucun pack n'en a) : une coquille crème tachetée, ombrée à droite, qui se
     * fendille en [stage] (0 : intacte, 1 et 2 : de plus en plus).
     */
    fun palEgg(stage: Int): PxSprite = eggs[stage.coerceIn(0, 2)] ?: run {
        val w = 11; val h = 14
        val px = IntArray(w * h)
        val shell = 0xFFF1E6C8.toInt(); val shade = 0xFFC9B48A.toInt(); val line = 0xFF5A4630.toInt()
        val spot = 0xFF8FA86A.toInt(); val crack = 0xFF3A2A1A.toInt()
        for (y in 0 until h) for (x in 0 until w) {
            // Plus large en bas qu'en haut, comme un œuf.
            val fy = (y + .5f - h * .58f) / (if (y < h * .58f) h * .58f else h * .42f)
            val fx = (x + .5f - w / 2f) / (w / 2f)
            val d = fx * fx + fy * fy
            if (d > 1f) continue
            px[y * w + x] = when { d > .78f -> line; fx + fy * .4f > .35f -> shade; else -> shell }
        }
        for ((x, y) in listOf(3 to 5, 6 to 3, 7 to 8, 4 to 10, 2 to 8)) if (px[y * w + x] != 0) px[y * w + x] = spot
        val cracks = listOf(listOf(4 to 3, 5 to 4, 4 to 5, 5 to 6), listOf(6 to 7, 7 to 8, 6 to 9, 7 to 10, 3 to 7, 2 to 8))
        for (k in 0 until stage.coerceIn(0, 2)) for ((x, y) in cracks[k]) px[y * w + x] = crack
        PxSprite(w, h, px).also { eggs[stage.coerceIn(0, 2)] = it }
    }

    /** La même animation, chaque pixel en faisant [k] × [k] (pour la couche fine), les pieds au même endroit. */
    private fun PxAnim.enlarged(k: Int): PxAnim = PxAnim(Array(frames.size) { i ->
        val f = frames[i]
        val w = f.w * k
        PxSprite(w, f.h * k, IntArray(w * f.h * k) { f.px[(it / w / k) * f.w + (it % w) / k] })
    }, ax * k + k / 2, ay * k, restW * k, restH * k, base * k)

    /**
     * Un dessin de la guerrière repeint zone par zone ([WarriorDress.paint], d'après `personnages/guerriere_zones.txt`)
     * et retourné. Rien n'est gardé d'une tenue à l'autre que les dessins du fichier.
     */
    private fun dressed(name: String, dress: Int): PxAnim {
        val raw = pack.raw(name)
        val zones = pack.raw(name + "_zones")
        val look = DRESSES.getOrNull(dress - 1)
        val filter = pack.filter
        val w = raw.w
        return PxAnim(Array(raw.frames.size) { i ->
            val src = raw.frames[i].px
            val zone = zones.frames[i].px
            val px = IntArray(src.size)
            for (p in src.indices) {
                val c = src[p]
                if (c == 0) continue
                var out = look?.paint(zone[p] and 0xFFFFFF, c) ?: c
                if (filter != null) out = filter(out)
                px[p - p % w + w - 1 - p % w] = out
            }
            PxSprite(w, raw.h, px)
        }, w - 1 - raw.ax, raw.ay, raw.restW, raw.restH, raw.base)
    }

    /** Les ressources : les mêmes icônes des packs sur la bande et dans les fiches (`objets/interface_bande`). */
    fun coin(): PxSprite = ui("coin")
    fun ore(): PxSprite = ui("ore")
    fun dust(): PxSprite = ui("dust")

    /**
     * Une pierre runique (0 : +5 niveaux … 3 : +50), toujours en taille réelle : sur la bande et dans la scène des
     * coffres, elle se pose sur une couche [ZOMBIE_FINE] fois plus fine, comme les zombies.
     */
    fun rune(rank: Int): PxSprite = icon("rune_$rank")

    /** Un parchemin, qui monte le tirage d'un affixe (le n° 96 de la planche des parchemins, étoilé), en taille réelle. */
    fun scroll(): PxSprite = icon("scroll_star")

    /**
     * Une pose de repos tirée d'une seule image d'une marche : debout, puis le haut du corps un pixel plus bas
     * (il respire). Le pack ne donne que la marche de ces personnages, et une marche ralentie ne fait pas un repos.
     */
    private fun breathing(a: PxAnim, frame: Int): PxAnim {
        val f = a.frames[frame]
        var top = f.h; var bottom = -1
        for (y in 0 until f.h) for (x in 0 until f.w) if (f.px[y * f.w + x] != 0) { if (y < top) top = y; if (y > bottom) bottom = y }
        if (bottom - top < 4) return a.pick(frame)
        // La rangée qui disparaît, un peu sous le milieu du corps : tout ce qui est au-dessus descend d'un pixel.
        val cut = top + (bottom - top) * 6 / 10
        val px = f.px.copyOf()
        for (y in cut downTo top + 1) System.arraycopy(f.px, (y - 1) * f.w, px, y * f.w, f.w)
        java.util.Arrays.fill(px, top * f.w, (top + 1) * f.w, 0)
        return PxAnim(arrayOf(f, PxSprite(f.w, f.h, px)), a.ax, a.ay, a.restW, a.restH, a.base)
    }

    private val lastHero = arrayOfNulls<HeroLook>(2)
    private val helmColors = HashMap<String, Int>()

    /** Le héros tel qu'il est habillé : le même tant que sa tenue ne change pas ([HeroLook.matches]). */
    fun hero(state: RpgState, who: Int = 0): HeroLook =
        lastHero[who]?.takeIf { it.matches(state) } ?: HeroLook(this, state, who).also { lastHero[who] = it }

    /**
     * La couleur du casque porté, ou 0 sans casque : celle qui revient le plus dans son icône, traits sombres
     * mis à part.
     */
    private fun helmColor(state: RpgState): Int {
        val helmet = state.equippedIn(RpgSlot.HELMET) ?: return 0
        return helmColors.getOrPut(designName(helmet)) {
            val count = HashMap<Int, Int>()
            var best = 0; var bestN = 0
            for (c in icon(helmet).px) {
                if (c ushr 24 < 128 || maxOf(c shr 16 and 255, c shr 8 and 255, c and 255) < 90) continue
                val n = (count[c] ?: 0) + 1
                count[c] = n
                if (n > bestN) { bestN = n; best = c }
            }
            best
        }
    }

    /**
     * L'animation [anim] du chevalier, recoiffé. Dans le pack sa chevelure monte en une haute mèche pointée vers
     * l'avant ; ici elle est ramenée à une coiffe basse et ronde : [HAIR_ROWS] rangées au-dessus du visage, la
     * plus haute rognée d'un pixel de chaque côté. [raw] est la même animation dans les couleurs du fichier : on
     * y retrouve, image par image, les cheveux (la touffe claire la plus haute) et le visage qui les touche.
     * Une image où le visage ne se voit pas (tête baissée) reste telle quelle.
     */
    private fun trimmed(anim: PxAnim, raw: PxAnim, back: Int = 0, plain: PxAnim? = null, sword: IntArray? = null,
                        zones: PxAnim? = null, wear: IntArray? = null, pauldron: IntArray? = null): PxAnim {
        val w = anim.w; val h = anim.h
        val frames = Array(anim.frames.size) { f ->
            val mask = raw.frames[f].px
            // Les cheveux : les pixels de leur couleur reliés au plus haut d'entre eux (le reste, de la même
            // couleur, est la traînée de l'épée).
            val start = mask.indexOfFirst { it in HAIR }
            if (start < 0) return@Array anim.frames[f]
            val hair = BooleanArray(w * h); hair[start] = true
            val todo = ArrayDeque<Int>(); todo.add(start)
            var x0 = w; var x1 = -1; var y1 = -1
            var sumX = 0; var sumY = 0; var count = 0
            while (todo.isNotEmpty()) {
                val p = todo.removeLast(); val x = p % w; val y = p / w
                sumX += x; sumY += y; count++
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y > y1) y1 = y
                for (d in 0 until 4) {
                    val nx = x + NEAR_X[d]; val ny = y + NEAR_Y[d]
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val q = ny * w + nx
                    if (!hair[q] && mask[q] in HAIR) { hair[q] = true; todo.add(q) }
                }
            }
            // Le haut du visage : la première rangée de peau sous les cheveux ou juste devant.
            var face = -1
            scan@ for (y in start / w..minOf(h - 1, y1 + 4)) for (x in maxOf(0, x0 - 2)..minOf(w - 1, x1 + 3)) if (mask[y * w + x] in SKIN) { face = y; break@scan }
            val top = face - HAIR_ROWS
            val px = anim.frames[f].px.copyOf()
            val kind = mask.copyOf()
            // L'œil : dans le dessin, un pixel du rouge de la cape, seul contre la peau. Il ne suit pas
            // l'équipement : il reste bleu.
            for (p in px.indices) {
                if (mask[p] != TRIM) continue
                val x = p % w; val y = p / w
                var skin = false; var cloth = false
                for (d in 0 until 4) {
                    val nx = x + NEAR_X[d]; val ny = y + NEAR_Y[d]
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val c = mask[ny * w + nx]
                    if (c in SKIN) skin = true
                    if (c == TRIM || c == CAPE_DARK || c == CAPE_DEEP) cloth = true
                }
                if (skin && !cloth) { px[p] = pack.filter?.invoke(EYE) ?: EYE; kind[p] = EYE }
            }
            // Les gants et les bottes : [zones] dit, pixel par pixel, lesquels ce sont (`personnages/aventure_chevalier_zones.txt`) ; ils
            // prennent les tons de [wear]. Ils quittent du même coup le cuir et l'or du reste : ni l'épaulière
            // ni l'épée, cherchées plus bas parmi les taches d'or, ne peuvent plus les prendre pour elles.
            if (zones != null && wear != null) {
                val zone = zones.frames[f].px
                for (p in px.indices) {
                    val z = zone[p] and 0xFF
                    if (z == 0) continue
                    if (mask[p] == 0) continue
                    // Le noir pris dans un pied (semelle, pli) compte pour le ton le plus sombre de la botte.
                    val tone = LEATHER.indexOf(mask[p]).let { if (it < 0) LEATHER.size - 1 else it }
                    px[p] = wear[(z - 1) * LEATHER.size + tone]; kind[p] = zone[p]
                }
            }
            // Le rouge vif du dessin : [anim] l'a peint à la couleur de la rareté, [plain] à celle de l'armure.
            // La rareté ne garde que le bord de la cape (un pixel) et l'écharpe, sous le menton.
            if (plain != null) {
                val hx = sumX / count; val hy = sumY / count
                val other = plain.frames[f].px
                for (p in px.indices) {
                    if (mask[p] != TRIM || kind[p] == EYE) continue
                    val x = p % w; val y = p / w
                    if (x - hx in -5..8 && y - hy in 3..12) continue
                    if (x > 0 && x < w - 1 && y > 0 && y < h - 1 && mask[p - 1] != 0 && mask[p + 1] != 0 && mask[p - w] != 0 && mask[p + w] != 0) px[p] = other[p]
                }
            }
            if (face >= 0 && top > start / w) for (p in px.indices) {
                if (!hair[p]) continue
                val x = p % w; val y = p / w
                // Au-dessus de la coiffe : rien. Sa rangée du haut : seulement au-dessus de trois pixels de cheveux.
                if (y < top || y == top && !(x > 0 && x < w - 1 && hair[p + w - 1] && hair[p + w] && hair[p + w + 1])) { px[p] = 0; kind[p] = 0 }
            }
            lowerPauldron(px, kind, w, h, sumX / count, sumY / count, back, pauldron)
            if (pauldron != null) paintSmallPauldron(px, kind, w, h, sumX / count, sumY / count, pauldron)
            // Un point de liseré resté seul contre les cheveux, là où passait l'épaulière : il devient cheveu.
            for (p in px.indices) if (kind[p] == TRIM && p % w < w - 1 && kind[p + 1] in HAIR && (p < w || px[p - w] == 0)) { px[p] = px[p + 1]; kind[p] = kind[p + 1] }
            if (sword != null) {
                // La traînée du coup d'épée : ce qui a la couleur des cheveux sans en être.
                for (p in px.indices) if (!hair[p] && kind[p] == mask[p]) {
                    if (mask[p] == HAIR_LIGHT) px[p] = sword[2] else if (mask[p] == HAIR_DARK) px[p] = sword[3]
                }
                paintSword(px, kind, w, h, sword)
            }
            PxSprite(w, h, px)
        }
        return PxAnim(frames, anim.ax, anim.ay, anim.restW, anim.restH, anim.base)
    }

    /**
     * L'épaulière du chevalier, dans le pack aussi grosse que sa tête et posée à sa hauteur : elle descend de
     * [PAULDRON_DOWN] pixels et perd [PAULDRON_CUT] rangée. [px] est l'image à retoucher, [kind] la même dans les
     * couleurs du fichier (retouchée de pair) ; ([headX], [headY]) est le milieu de la chevelure. L'épaulière est
     * la tache d'or clair la plus proche de la tête, avec son ombre ; chacune de ses colonnes glisse vers le bas
     * avec le liseré de cape qui la coiffe. [back] > 0 (la course, où elle mordait sur la tête) : elle recule en
     * plus jusqu'à laisser [back] pixels entre elle et le visage, et l'arrière de la tête reparaît.
     */
    private fun lowerPauldron(px: IntArray, kind: IntArray, w: Int, h: Int, headX: Int, headY: Int, back: Int, tones: IntArray? = null) {
        // La tache d'or la plus proche de la tête (les autres sont les gants, l'épée, les bottes).
        val seen = BooleanArray(w * h)
        var best: IntArray? = null; var bestD = PAULDRON_NEAR + 1
        val todo = ArrayDeque<Int>()
        for (s in kind.indices) {
            if (kind[s] != GOLD || seen[s]) continue
            val blob = ArrayList<Int>(); seen[s] = true; todo.add(s)
            var sx = 0; var sy = 0
            while (todo.isNotEmpty()) {
                val p = todo.removeLast(); blob.add(p); sx += p % w; sy += p / w
                for (d in 0 until 4) {
                    val nx = p % w + NEAR_X[d]; val ny = p / w + NEAR_Y[d]
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val q = ny * w + nx
                    if (!seen[q] && kind[q] == GOLD) { seen[q] = true; todo.add(q) }
                }
            }
            if (blob.size < 6) continue
            val d = kotlin.math.abs(sx / blob.size - headX) + kotlin.math.abs(sy / blob.size - headY)
            if (d < bestD) { bestD = d; best = blob.toIntArray() }
        }
        val gold = best ?: return
        // Avec son ombre, sans s'éloigner de la tache : plus bas, le même or sombre est le bras.
        var bx0 = w; var bx1 = -1; var by0 = h; var by1 = -1
        for (p in gold) { val x = p % w; val y = p / w; if (x < bx0) bx0 = x; if (x > bx1) bx1 = x; if (y < by0) by0 = y; if (y > by1) by1 = y }
        bx0 -= 1; bx1 += 2; by0 -= 2; by1 += 2
        val part = BooleanArray(w * h)
        part[gold[0]] = true; todo.add(gold[0])
        var x0 = w; var x1 = -1
        while (todo.isNotEmpty()) {
            val p = todo.removeLast(); val x = p % w; val y = p / w
            if (x < x0) x0 = x; if (x > x1) x1 = x
            for (d in 0 until 4) {
                val nx = x + NEAR_X[d]; val ny = y + NEAR_Y[d]
                if (nx !in maxOf(0, bx0)..minOf(w - 1, bx1) || ny !in maxOf(0, by0)..minOf(h - 1, by1)) continue
                val q = ny * w + nx
                if (!part[q] && (kind[q] == GOLD || kind[q] == SHADE)) { part[q] = true; todo.add(q) }
            }
        }
        // Elle prend la couleur de l'armure ([tones] : clair, ombre) plutôt que le métal du modèle, qui pouvait
        // la laisser toute blanche sur une armure sombre.
        if (tones != null) for (p in part.indices) if (part[p]) px[p] = if (kind[p] == GOLD) tones[0] else tones[1]
        val oldPx = px.copyOf(); val oldKind = kind.copyOf()
        var edge = false
        val now = BooleanArray(w * h)
        for (x in x0..x1) {
            var t = -1; var b = -1
            for (y in 0 until h) if (part[y * w + x]) { if (t < 0) t = y; b = y }
            if (t < 0) continue
            // Le liseré de cape posé sur la colonne descend avec elle.
            var t0 = t
            while (t0 > 0 && oldKind[(t0 - 1) * w + x] == TRIM) t0--
            val above = if (t0 > 0) (t0 - 1) * w + x else -1
            val open = above < 0 || oldPx[above] == 0
            if (x == x0) edge = open
            val lead = t - t0
            val cut = minOf(PAULDRON_CUT, maxOf(0, b - t))
            for (y in t0..minOf(h - 1, b + PAULDRON_DOWN)) {
                var k = y - t0 - PAULDRON_DOWN - cut
                // La rangée retirée est la première de l'épaulière, juste sous le liseré.
                val from = when {
                    k >= lead -> t0 + k + cut
                    k >= 0 -> t0 + k
                    else -> -1
                }
                val p = y * w + x
                now[p] = false
                if (from >= 0) { px[p] = oldPx[from * w + x]; kind[p] = oldKind[from * w + x]; now[p] = lead <= 2 || part[from * w + x]; continue }
                // La place libérée : ce qu'il y avait au-dessus, sinon la cape si elle passe là, sinon le vide.
                k = when {
                    !open -> above
                    x0 > 0 && y > 0 && oldPx[y * w + x0 - 1] != 0 && oldPx[(y - 1) * w + x0 - 1] != 0 && x1 < w - 1 && oldPx[y * w + x1 + 1] != 0 -> y * w + x0 - 1
                    else -> -1
                }
                px[p] = if (k < 0) 0 else oldPx[k]; kind[p] = if (k < 0) 0 else oldKind[k]
            }
        }
        if (back > 0) {
            // Le visage, autour de la tête, et le bord droit de l'épaulière.
            var faceLeft = w; var faceTop = h; var right = -1
            for (y in maxOf(0, headY - 6)..minOf(h - 1, headY + 8)) for (x in maxOf(0, headX - 7)..minOf(w - 1, headX + 7)) if (kind[y * w + x] in SKIN) {
                if (x < faceLeft) faceLeft = x; if (y < faceTop) faceTop = y
            }
            for (p in now.indices) if (now[p] && p % w > right) right = p % w
            val shift = if (faceLeft == w) 0 else (back - (faceLeft - right)).coerceIn(0, 4)
            val hairAt = kind.indexOf(HAIR_LIGHT); val shadeAt = kind.indexOf(HAIR_DARK); val capeAt = kind.indexOf(CAPE_DARK)
            val hairPx = intArrayOf(if (hairAt < 0) 0 else px[hairAt], if (shadeAt < 0) 0 else px[shadeAt])
            if (shift > 0) {
                val rowPx = IntArray(w); val rowKind = IntArray(w)
                for (y in 0 until h) {
                    var a = -1; var b = -1
                    for (x in 0 until w) if (now[y * w + x]) { if (a < 0) a = x; b = x }
                    if (a < 0) continue
                    // Un pixel de liseré la suit, pour qu'elle garde son bord.
                    if (a > 0 && kind[y * w + a - 1] == TRIM) a--
                    System.arraycopy(px, y * w, rowPx, 0, w); System.arraycopy(kind, y * w, rowKind, 0, w)
                    // Derrière elle : les cheveux à hauteur du crâne, sinon ce qui la touchait à droite (cou, écharpe, cape).
                    val next = if (b + 1 < w) b + 1 else -1
                    // L'arrière du crâne : trois pixels de cheveux à hauteur du front, puis deux, puis un à la nuque.
                    val skull = if (hairAt < 0 || next < 0 || rowPx[next] == 0) 0 else when (y - faceTop) { -1, 0 -> 3; 1 -> 2; 2 -> 1; else -> 0 }
                    // Le reste est de la cape, dans son ton sombre : celle que l'épaulière recouvrait.
                    val cape = when {
                        capeAt >= 0 -> capeAt
                        a > 0 && rowPx[a - 1] != 0 -> y * w + a - 1
                        next >= 0 -> y * w + next
                        else -> -1
                    }
                    val capePx = if (cape < 0) 0 else if (cape == capeAt) px[cape] else rowPx[cape - y * w]
                    val capeKind = if (cape < 0) 0 else if (cape == capeAt) kind[cape] else rowKind[cape - y * w]
                    for (x in maxOf(0, a - shift)..b) {
                        val p = y * w + x
                        when {
                            x + shift <= b -> { px[p] = rowPx[x + shift]; kind[p] = rowKind[x + shift] }
                            b - x < skull -> { val from = if (b - x == skull - 1 && skull > 1 && shadeAt >= 0) shadeAt else hairAt; px[p] = hairPx[if (from == shadeAt) 1 else 0]; kind[p] = if (from == shadeAt) HAIR_DARK else HAIR_LIGHT }
                            else -> { px[p] = capePx; kind[p] = capeKind }
                        }
                    }
                }
                x0 = maxOf(0, x0 - shift)
            }
        }
        if (!edge) return
        // L'épaulière faisait le bord de la silhouette : à sa gauche, le liseré qui montait vers elle redescend
        // lui aussi, sinon il reste en bourrelet.
        var top0 = 0
        while (top0 < h && px[top0 * w + x0] == 0) top0++
        for (k in 1..3) {
            val x = x0 - k
            if (x < 0) break
            var y = 0
            while (y < h && px[y * w + x] == 0) y++
            while (y < minOf(h, top0 + k - 1) && kind[y * w + x] == TRIM) { px[y * w + x] = 0; kind[y * w + x] = 0; y++ }
        }
    }

    /**
     * L'autre épaulière, la petite, de l'autre côté du visage : elle prend les mêmes tons que la grande ([tones] :
     * clair, ombre). Ce sont les petites taches d'or ou d'or sombre proches de la tête ; l'épée, plus longue, n'en
     * est pas, ni le fourreau, plus bas.
     */
    private fun paintSmallPauldron(px: IntArray, kind: IntArray, w: Int, h: Int, headX: Int, headY: Int, tones: IntArray) {
        val seen = BooleanArray(w * h)
        val todo = ArrayDeque<Int>()
        for (s in kind.indices) {
            if (seen[s] || kind[s] != GOLD && kind[s] != SHADE) continue
            val blob = ArrayList<Int>(); seen[s] = true; todo.add(s)
            var sx = 0; var sy = 0
            var x0 = w; var x1 = -1; var y0 = h; var y1 = -1
            while (todo.isNotEmpty()) {
                val p = todo.removeLast(); blob.add(p)
                val x = p % w; val y = p / w
                sx += x; sy += y
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                for (d in 0 until 4) {
                    val nx = x + NEAR_X[d]; val ny = y + NEAR_Y[d]
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val q = ny * w + nx
                    if (!seen[q] && (kind[q] == GOLD || kind[q] == SHADE)) { seen[q] = true; todo.add(q) }
                }
            }
            if (maxOf(x1 - x0, y1 - y0) >= SWORD_MIN) continue
            if (kotlin.math.abs(sx / blob.size - headX) + kotlin.math.abs(sy / blob.size - headY) > SMALL_PAULDRON_NEAR) continue
            for (p in blob) px[p] = if (kind[p] == GOLD) tones[0] else tones[1]
        }
    }

    /**
     * L'épée du chevalier prend les couleurs de [sword] : lame claire, lame sombre, (traînée claire, traînée sombre,)
     * garde. Dans le dessin elle a l'or de l'armure ; on la reconnaît à sa forme : de toutes les taches d'or, la
     * plus longue. Sa garde est l'endroit où elle s'épaissit.
     */
    private fun paintSword(px: IntArray, kind: IntArray, w: Int, h: Int, sword: IntArray) {
        val seen = BooleanArray(w * h)
        var best: IntArray? = null; var bestLen = SWORD_MIN - 1
        val todo = ArrayDeque<Int>()
        for (s in kind.indices) {
            if (seen[s] || kind[s] != GOLD && kind[s] != SHADE) continue
            val blob = ArrayList<Int>(); seen[s] = true; todo.add(s)
            var x0 = w; var x1 = -1; var y0 = h; var y1 = -1
            while (todo.isNotEmpty()) {
                val p = todo.removeLast(); blob.add(p)
                val x = p % w; val y = p / w
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val q = ny * w + nx
                    if (!seen[q] && (kind[q] == GOLD || kind[q] == SHADE)) { seen[q] = true; todo.add(q) }
                }
            }
            val len = maxOf(x1 - x0, y1 - y0)
            if (len > bestLen) { bestLen = len; best = blob.toIntArray() }
        }
        val blade = best ?: return
        val part = BooleanArray(w * h)
        for (p in blade) { part[p] = true; px[p] = if (kind[p] == GOLD) sword[0] else sword[1] }
        fun has(x: Int, y: Int) = x in 0 until w && y in 0 until h && part[y * w + x]
        // La garde : l'endroit le plus épais de l'épée (le plus de pixels d'épée à deux cases à la ronde), soit
        // un pixel et ses voisins : une petite croix à la couleur de la rareté.
        var guard = -1; var thick = 0
        for (p in blade) {
            val x = p % w; val y = p / w
            var n = 0
            for (dy in -2..2) for (dx in -2..2) if (has(x + dx, y + dy)) n++
            if (n > thick) { thick = n; guard = p }
        }
        if (guard < 0) return
        px[guard] = sword[4]
        for (d in 0 until 4) { val x = guard % w + NEAR_X[d]; val y = guard / w + NEAR_Y[d]; if (has(x, y)) px[y * w + x] = sword[4] }
    }

    private val blades = HashMap<String, Int>()

    /**
     * La couleur d'une arme : dans son icône, la famille de couleurs la plus présente (les gris de l'acier ou une
     * teinte franche), en moyenne, traits sombres mis à part.
     */
    fun blade(item: RpgItem): Int = blades.getOrPut(designName(item)) {
        val n = IntArray(13); val r = IntArray(13); val g = IntArray(13); val b = IntArray(13)
        for (c in icon(item).px) {
            if (c ushr 24 < 128) continue
            var k = -1
            PxColor.hsv(c) { if (it[2] >= .35f) k = if (it[1] < .25f) 12 else (it[0] * 12f).toInt().coerceIn(0, 11) }
            if (k < 0) continue
            n[k]++; r[k] += c shr 16 and 255; g[k] += c shr 8 and 255; b[k] += c and 255
        }
        val k = n.indices.maxByOrNull { n[it] } ?: 12
        if (n[k] == 0) 0xFFB0B4C0.toInt() else (0xFF shl 24) or (r[k] / n[k] shl 16) or (g[k] / n[k] shl 8) or (b[k] / n[k])
    }

    /**
     * Les couleurs de l'effet et des chiffres des coups de l'arme [item] (l'impact, le chiffre, le toucher « couleur de
     * l'arme ») : celles de sa table ([RpgBladeColors]), sinon tirées de [blade].
     */
    fun bladeRamp(item: RpgItem): IntArray =
        (if (item.slot == RpgSlot.WEAPON) RpgBladeColors.ramp(designIndex(item)) else null) ?: PxVfx.tint(blade(item))

    /** Les couleurs de l'épée portée, pour [paintSword] ; rien sans arme : l'épée garde l'or du dessin. */
    private fun swordColors(state: RpgState): IntArray? {
        val weapon = state.equippedIn(RpgSlot.WEAPON) ?: return null
        val c = blade(weapon)
        val out = intArrayOf(
            PxColor.hsv(c) { it[2] = maxOf(it[2] * 1.15f, .8f) },
            PxColor.hsv(c) { it[2] = maxOf(it[2] * 1.15f, .8f) * .6f },
            PxColor.hsv(c) { it[1] *= .45f; it[2] = 1f },
            PxColor.hsv(c) { it[1] *= .8f; it[2] = maxOf(it[2], .8f) * .85f },
            rarityColor(weapon.rarity.ordinal))
        pack.filter?.let { f -> for (i in out.indices) out[i] = f(out[i]) }
        return out
    }

    /** Un effet de coup d'épée ([name] : `fx_slash`, `fx_slash_up`, l'éclat d'impact `fx_hit`) à la couleur de l'arme portée. */
    fun slashFx(name: String, state: RpgState): PxAnim {
        val weapon = state.equippedIn(RpgSlot.WEAPON) ?: return pack.anim(name)
        val c = blade(weapon)
        // Gardés pour les armes portées seulement : chaque nouvelle couleur d'arme n'empile plus trois effets pour toujours.
        return slashes.getOrPut(name + '|' + (c and 0xFFFFFF)) {
            var hue = 0f; var sat = 0f
            PxColor.hsv(c) { hue = it[0]; sat = it[1] }
            pack.fresh(name) { color -> PxColor.hsv(color) { it[0] = hue; it[1] = (it[1] * sat / .6f).coerceAtMost(1f) } }
        }
    }
    private val slashes = Lru<String, PxAnim>(12)

    private val dyes = HashMap<String, Int>()

    /**
     * La couleur d'étoffe d'une pièce, pour la cape : dans son icône, la teinte franche la plus présente (un
     * tabard, un liseré, des dorures) plutôt que le gris de l'acier. Une icône sans vraie couleur donne sa
     * couleur la plus fréquente.
     */
    private fun dye(item: RpgItem): Int = dyes.getOrPut(designName(item)) {
        val count = HashMap<Int, Int>()
        val hues = IntArray(12)
        var total = 0
        for (c in icon(item).px) {
            if (c ushr 24 < 128) continue
            total++
            count[c] = (count[c] ?: 0) + 1
            PxColor.hsv(c) { if (it[1] > .4f && it[2] > .3f) hues[(it[0] * 12f).toInt().coerceIn(0, 11)]++ }
        }
        val hue = hues.indices.maxByOrNull { hues[it] } ?: 0
        val vivid = hues[hue] * 12 >= total
        var best = 0; var bestN = 0
        for ((c, n) in count) {
            var ok = maxOf(c shr 16 and 255, c shr 8 and 255, c and 255) >= 90
            if (ok && vivid) PxColor.hsv(c) { ok = it[1] > .4f && it[2] > .3f && (it[0] * 12f).toInt().coerceIn(0, 11) == hue }
            if (ok && n > bestN) { bestN = n; best = c }
        }
        best
    }

    /**
     * Les deux tons de l'épaulière (clair, ombre) : la couleur franche de l'armure portée ([dye] : ses dorures,
     * son tabard), un peu plus foncée que le ton sombre de la cape, qui a la même teinte, pour s'en détacher.
     * Rien sans armure : elle garde l'or du dessin.
     */
    private fun pauldronColors(state: RpgState): IntArray? {
        val armor = state.equippedIn(RpgSlot.ARMOR) ?: return null
        val c = dye(armor)
        val out = intArrayOf(
            PxColor.hsv(c) { it[2] = it[2].coerceIn(.3f, .7f) * .78f },
            PxColor.hsv(c) { it[2] = it[2].coerceIn(.3f, .7f) * .5f })
        pack.filter?.let { f -> for (i in out.indices) out[i] = f(out[i]) }
        return out
    }

    /**
     * Les tons des gants puis des bottes, pour [trimmed] : cinq chacun, dans l'ordre de [LEATHER] (or clair, or
     * sombre, puis les trois bruns). Une pièce portée donne la couleur de son icône, du clair au sombre ; sans
     * elle, le cuir et l'or du dessin restent tels quels, quelle que soit l'armure.
     */
    private fun wearColors(state: RpgState): IntArray {
        val out = IntArray(2 * LEATHER.size)
        for ((k, slot) in arrayOf(RpgSlot.GLOVES, RpgSlot.BOOTS).withIndex()) {
            val item = state.equippedIn(slot)
            val c = if (item == null) 0 else blade(item)
            for (t in LEATHER.indices) {
                val tone = if (item == null) LEATHER[t] else PxColor.hsv(c) { it[2] = maxOf(it[2] * 1.15f, .7f).coerceAtMost(1f) * WEAR_TONES[t] }
                out[k * LEATHER.size + t] = pack.filter?.invoke(tone) ?: tone
            }
        }
        return out
    }

    /**
     * La couleur que chaque zone de l'héroïne reçoit de son équipement, dans l'ordre de [HER_SLOTS] (cheveux,
     * tunique, gants, bottes, traînée du coup, corps), ou 0 : la zone garde les couleurs du dessin. Elle ne porte
     * pas de casque sur la tête : c'est sa chevelure qui en prend la couleur, la plus franche de l'icône, comme sa
     * tunique prend celle de l'armure. Gants, bottes et arme donnent leur couleur la plus présente. Le corps
     * (manches et pantalon sombres) prend la couleur la plus présente de l'armure, en sombre : comme pour le héros,
     * deux nuances d'une même pièce, la franche sur la tunique, la principale sur le corps.
     */
    private fun herColors(state: RpgState): IntArray = IntArray(HER_SLOTS.size) { z ->
        val item = state.equippedIn(HER_SLOTS[z])
        if (item == null) 0 else if (z < 2) dye(item) else blade(item)
    }

    private fun herOutfit(state: RpgState): Long {
        var key = 1L
        for (c in herColors(state)) key = key * 16777259L + (c and 0xFFFFFF) + (if (c == 0) 0 else 1)
        return key
    }

    private fun herTints(state: RpgState): Array<FloatArray?> {
        val colors = herColors(state)
        return Array(colors.size) { z ->
            var t: FloatArray? = null
            if (colors[z] != 0) PxColor.hsv(colors[z]) { t = it.copyOf() }
            t
        }
    }

    /**
     * L'animation [name] de l'héroïne, teinte par [tints] (teinte, saturation, valeur par zone ; null : inchangée).
     * `personnages/heroine_zones.txt` dit pour chaque pixel sa zone ; les ombres et les lumières du dessin restent : seule
     * la couleur change. Le crème qui éclaire gants et bottes garde un reflet pâle. Sans équipement, seuls les pixels ajoutés sont posés.
     */
    private fun heroine(name: String, tints: Array<FloatArray?>): PxAnim {
        val shown = pack.anim(name)
        // Des pixels dessinés en plus sur certaines images (`<animation>_plus` : sa tresse, reliée à la tête en course).
        val plus = if (pack.has(name + "_plus")) pack.raw(name + "_plus") else null
        if (plus == null && tints.all { it == null } || !pack.has(name + "_zones")) return shown
        val raw = pack.raw(name); val zones = pack.raw(name + "_zones")
        val frames = Array(shown.frames.size) { f ->
            val px = shown.frames[f].px.copyOf()
            val from = raw.frames[f].px; val zone = zones.frames[f].px
            val more = plus?.frames?.get(f)?.px
            for (p in px.indices) {
                var base = from[p]
                if (more != null && more[p] != 0) { base = more[p]; px[p] = pack.filter?.invoke(base) ?: base }
                val z = (zone[p] and 0xFF) - 1
                if (z !in tints.indices || base == 0) continue
                val t = tints[z] ?: continue
                val c = PxColor.hsv(base) {
                    val s = it[1]; val v = it[2]
                    it[0] = t[0]
                    when (z) {
                        // Cheveux : trois tons du clair au sombre, la saturation du dessin modulée par celle de la pièce.
                        0 -> { it[1] = (s * t[1] / .7f).coerceAtMost(1f); it[2] = v * (.45f + .55f * t[2]) }
                        // Tunique : deux rouges, le clair et l'ombre.
                        1 -> { it[1] = t[1]; it[2] = v / .93f * t[2].coerceIn(.35f, .9f) }
                        // Gants : la main est presque toute en crème dans le dessin ; elle prend franchement la couleur
                        // de la pièce, en clair, sinon le gant ne se verrait pas. Le sombre du poing reste une ombre.
                        2 -> { it[1] = if (v > .8f) t[1] * .85f else t[1]; it[2] = if (v > .8f) (maxOf(t[2], .5f) * 1.35f).coerceAtMost(1f) else (v / .62f * maxOf(t[2], .5f)).coerceAtMost(1f) }
                        // Bottes : des gris, et le crème de leurs reflets, plus pâle.
                        3 -> { it[1] = if (v > .8f) t[1] * .45f else t[1]; it[2] = (v / .62f * maxOf(t[2], .5f)).coerceAtMost(1f) }
                        // Traînée du coup : blanc et bleu, comme les effets du héros.
                        4 -> it[1] = (s * t[1] / .6f).coerceAtMost(1f)
                        // Corps : le noir et son reflet violet restent sombres, mais prennent la teinte de l'armure.
                        else -> { it[1] = (t[1] * 1.1f).coerceIn(.12f, .8f); it[2] = (v * (1f + .9f * t[2]) + .07f * t[2]).coerceAtMost(.6f) }
                    }
                }
                px[p] = pack.filter?.invoke(c) ?: c
            }
            PxSprite(shown.w, shown.h, px)
        }
        return PxAnim(frames, shown.ax, shown.ay, shown.restW, shown.restH, shown.base)
    }

    /**
     * La couleur que chaque zone du second habit du héros reçoit de son équipement, dans l'ordre de [FK_SLOTS], ou 0 :
     * la zone garde les couleurs du dessin. L'écharpe prend la teinte franche de l'armure ([dye]), le reste la
     * couleur la plus présente de la pièce ([blade]).
     */
    private fun fkColors(state: RpgState): IntArray = IntArray(FK_SLOTS.size + 1) { z ->
        val item = (if (z == FK_CREST) RpgSlot.HELMET else FK_SLOTS[z])?.let { state.equippedIn(it) }
        if (item == null) 0 else when (z) { FK_SCARF -> dye(item); FK_HELM -> helmParts(item)[0]; FK_CREST -> helmParts(item)[1]; else -> blade(item) }
    }

    private val helmSplit = HashMap<String, IntArray>()

    /**
     * Le corps d'un casque et son cimier : (couleur du corps, couleur du plumet ou 0). Un plumet, une crête, des
     * plumes, des cornes dorées : une famille de teinte vive, différente du corps, posée en haut de l'icône. Sans
     * cela le rouge d'un panache passait pour la couleur de tout le casque, et le héros avait la tête rouge.
     * La même règle est dans `tools/rpg/convertir_freeknight.py` (casque), qui en tire une planche de revue des 96 casques.
     */
    private fun helmParts(item: RpgItem): IntArray = helmSplit.getOrPut(designName(item)) {
        val ic = icon(item)
        val n = IntArray(13); val sum = Array(13) { IntArray(3) }
        val vn = IntArray(13); val vsum = Array(13) { IntArray(3) }; val vy = IntArray(13); val vtop = IntArray(13)
        var top = ic.h; var bottom = -1; var total = 0
        val family = IntArray(ic.px.size) { -1 }; val vivid = BooleanArray(ic.px.size)
        for (p in ic.px.indices) {
            val c = ic.px[p]
            if (c ushr 24 < 128 || maxOf(c shr 16 and 255, c shr 8 and 255, c and 255) < 26) continue
            val y = p / ic.w
            if (y < top) top = y
            if (y > bottom) bottom = y
            total++
            PxColor.hsv(c) {
                family[p] = if (it[1] < .25f || it[2] < .25f) 12 else (it[0] * 12f).toInt().coerceIn(0, 11)
                vivid[p] = it[1] > .45f && it[2] > .35f
            }
        }
        if (total == 0) return@getOrPut intArrayOf(0xFFB0B4C0.toInt(), 0)
        val span = maxOf(1, bottom - top)
        val first = IntArray(13) { Int.MAX_VALUE }
        for (p in ic.px.indices) {
            val k = family[p]
            if (k < 0) continue
            val c = ic.px[p]; val y = p / ic.w
            n[k]++; sum[k][0] += c shr 16 and 255; sum[k][1] += c shr 8 and 255; sum[k][2] += c and 255
            if (vivid[p] && k != 12) {
                vn[k]++; vsum[k][0] += c shr 16 and 255; vsum[k][1] += c shr 8 and 255; vsum[k][2] += c and 255
                vy[k] += y
                if ((y - top) * 2 <= span) vtop[k]++
                if (y < first[k]) first[k] = y
            }
        }
        var crest = -1
        for (k in 0..11) {
            if (vn[k] * 100 < total * CREST_MIN || n[k] * 100 > total * CREST_MAX) continue
            if (vy[k].toFloat() / vn[k] - top > span * CREST_HIGH || vtop[k] * 100 < vn[k] * 55 || first[k] - top > span * .15f) continue
            if (crest < 0 || vn[k] > vn[crest]) crest = k
        }
        fun largest(skip: Int): Int {
            var best = -1
            for (k in 0..12) {
                if (n[k] == 0) continue
                if (skip >= 0 && k != 12 && minOf((k - skip + 12) % 12, (skip - k + 12) % 12) <= 1) continue
                if (best < 0 || n[k] > n[best]) best = k
            }
            return best
        }
        var body = largest(crest)
        // Trop peu de casque sous le « plumet » : c'est le casque lui-même qui est de cette couleur.
        if (body < 0 || crest >= 0 && n[body] * 100 < total * 20) { crest = -1; body = largest(-1) }
        fun mean(s: IntArray, count: Int) = (0xFF shl 24) or (s[0] / count shl 16) or (s[1] / count shl 8) or (s[2] / count)
        intArrayOf(mean(sum[body], n[body]), if (crest < 0) 0 else mean(vsum[crest], vn[crest]))
    }

    private fun fkOutfit(state: RpgState): Long {
        var key = 7L
        for (c in fkColors(state)) key = key * 16777259L + (c and 0xFFFFFF) + (if (c == 0) 0 else 1)
        return key
    }

    /**
     * L'animation [name] du second habit du héros (le chevalier du pack FreeKnight, `personnages/chevalier.txt`), teinte
     * zone par zone : `personnages/chevalier_zones.txt` dit pour chaque pixel sa zone (casque, armure, gantelets, bottes,
     * lame, écharpe, ceinture, cuisses). Chaque pièce garde ses tons du clair au sombre ; même le noir du dessin prend
     * le ton le plus sombre de la pièce, sauf la fente de la visière. `tools/rpg/convertir_freeknight.py` fabrique
     * les deux planches et montre la même teinte sur une planche de contrôle.
     */
    private fun freeKnight(name: String, tints: Array<FloatArray?>, crest: Int): PxAnim {
        val shown = pack.anim(name)
        if (crest == 0 && tints.all { it == null }) return shown
        val raw = pack.raw(name); val zones = pack.raw(name + "_zones")
        val crestShade = if (crest == 0) 0 else PxColor.hsv(crest) { it[2] *= .62f }
        val frames = Array(shown.frames.size) { f ->
            val px = shown.frames[f].px.copyOf()
            val from = raw.frames[f].px; val zone = zones.frames[f].px
            for (p in px.indices) {
                val base = from[p]
                val z = (zone[p] and 0xFF) - 1
                if (base == 0) {
                    // Le cimier : des pixels vides du dessin, au-dessus du casque, peints seulement si le casque porté a un plumet.
                    if (crest != 0 && (z == FK_CREST || z == FK_CREST + 1)) { val c = if (z == FK_CREST) crest else crestShade; px[p] = pack.filter?.invoke(c) ?: c }
                    continue
                }
                if (z !in FK_SLOTS.indices) continue
                val t = tints[z] ?: continue
                if (base == FK_BLACK && z == FK_HELM) continue
                val metal = base == FK_STEEL || base == FK_LIGHT || base == FK_SHADE || base == FK_BLACK
                // Un casque sombre reste sombre : son ton descend plus bas que celui des autres pièces.
                val ton = t[2].coerceIn(if (z == FK_HELM) .3f else .55f, .8f)
                val c = PxColor.hsv(base) {
                    val hue = it[0]; val v = it[2]
                    it[0] = t[0]
                    when {
                        // Casque, armure, gantelets, bottes : le reflet, la couleur, son ombre, le creux.
                        z <= FK_BOOTS && metal -> when (base) {
                            FK_LIGHT -> if (z == FK_HELM) { it[1] = t[1] * .75f; it[2] = (ton * 1.18f).coerceAtMost(1f) }
                                        else { it[1] = t[1] * .5f; it[2] = (ton * 1.4f).coerceAtMost(1f) }
                            FK_STEEL -> { it[1] = (t[1] * .9f).coerceAtMost(1f); it[2] = ton }
                            FK_SHADE -> { it[1] = (t[1] * .95f).coerceAtMost(1f); it[2] = ton * .55f }
                            else -> { it[1] = (t[1] * .9f).coerceAtMost(1f); it[2] = ton * .34f }
                        }
                        // Le cuir resté dans l'armure.
                        z == FK_ARMOR -> { it[1] = (t[1] * .9f).coerceAtMost(1f); it[2] = ton * (if (base == FK_HIDE_LIGHT) 1f else if (base == FK_HIDE) .7f else .45f) }
                        // Les cuisses : la couleur de l'armure, plus sombre et moins colorée que le torse.
                        z == FK_LEGS -> { it[1] = t[1] * .6f; it[2] = ton * (when (base) { FK_LIGHT -> .95f; FK_STEEL -> .72f; FK_SHADE -> .46f; else -> .3f }) }
                        // Le cuir des gantelets : ses trois tons.
                        z == FK_GLOVES -> { it[1] = t[1].coerceAtMost(1f); it[2] = (v / .62f * maxOf(t[2], .6f)).coerceAtMost(1f) }
                        z == FK_SCARF -> { it[1] = t[1]; it[2] = (v / .51f * t[2].coerceIn(.45f, .85f)).coerceAtMost(1f) }
                        // La lame et la traînée du coup.
                        z == FK_BLADE -> if (base == FK_GLINT) { it[1] = t[1] * .35f; it[2] = 1f } else { it[1] = t[1] * .75f; it[2] = .88f }
                        else -> it[0] = hue
                    }
                }
                px[p] = pack.filter?.invoke(c) ?: c
            }
            PxSprite(shown.w, shown.h, px)
        }
        return PxAnim(frames, shown.ax, shown.ay, shown.restW, shown.restH, shown.base)
    }

    /**
     * La couleur que chaque zone de Shaia reçoit de son équipement, dans l'ordre de [SHAIA_SLOTS] (cheveux, maillot,
     * brassard, lanières, bouclier, épée), ou 0 : la zone garde les couleurs du dessin. Chaque pièce donne la couleur
     * la plus présente de son icône ([blade]). Les cheveux prennent celle du casque, son plumet s'il en a un ; un
     * casque d'acier gris lui laisse son blond.
     */
    private fun shaiaColors(state: RpgState): IntArray = IntArray(SHAIA_SLOTS.size) { z ->
        val item = state.equippedIn(SHAIA_SLOTS[z]) ?: return@IntArray 0
        if (z != SH_HAIR) return@IntArray blade(item)
        val parts = helmParts(item)
        val c = if (parts[1] != 0) parts[1] else parts[0]
        var grey = false
        PxColor.hsv(c) { grey = it[1] < SH_GREY }
        if (grey) 0 else c
    }

    private fun shaiaOutfit(state: RpgState): Long {
        var key = 13L
        for (c in shaiaColors(state)) key = key * 16777259L + (c and 0xFFFFFF) + (if (c == 0) 0 else 1)
        return key
    }

    /**
     * L'animation [name] de Shaia (`personnages/shaia.txt`, dessins intacts), teinte par [tints] (teinte, saturation,
     * valeur par zone ; null : inchangée) : `personnages/shaia_zones.txt` dit pour chaque pixel sa zone. Chaque ton
     * garde sa place du clair au sombre ; l'acier (lame, cordons, rivets, cerclage) reste un métal à peine teinté, sauf
     * la lame qui prend franchement la couleur de l'arme. La peau, les yeux et les traits noirs ne changent jamais.
     * Rien n'est gardé ici : [HeroLook] garde les animations qu'il a demandées.
     * Les mêmes calculs sont dans `tools/rpg/convertir_shaia.py` (teindre), qui en tire la planche des tenues.
     */
    private fun shaia(name: String, tints: Array<FloatArray?>, dots: HashMap<PxSprite, IntArray>? = null): PxAnim {
        val pk = shaiaPack
        val shown = pk.fresh(name, null)
        if (tints.all { it == null }) return shown
        val zones = pk.fresh(name + "_zones", null)
        if (dots != null) bladeDots(shown, zones, dots)
        val filter = pack.filter
        for (f in shown.frames.indices) {
            val px = shown.frames[f].px; val zone = zones.frames[f].px
            for (p in px.indices) {
                val base = px[p]
                if (base == 0) continue
                val z = (zone[p] and 0xFF) - 1
                // L'effet (le tourbillon du coup circulaire) prend la teinte de l'arme.
                val t = (if (z == SH_EFFECT) tints.getOrNull(SH_BLADE) else tints.getOrNull(z)) ?: continue
                val c = PxColor.hsv(base) {
                    val h = it[0]; val sat = it[1]; val v = it[2]
                    val metal = sat < .3f || h in .5f..0.72f && sat < .5f
                    it[0] = t[0]
                    when {
                        // Il garde sa lumière : seule sa teinte change, avec un peu de la saturation de l'arme.
                        z == SH_EFFECT -> it[1] = (t[1] * (if (v > .9f) .6f else .9f)).coerceAtMost(1f)
                        z == SH_HAIR -> { it[1] = (sat * t[1] / .7f).coerceAtMost(1f); it[2] = v * (.45f + .55f * t[2]) }
                        z == SH_BLADE && metal -> { it[1] = t[1] * (if (v > .9f) .25f else .5f); it[2] = (v * (.75f + .3f * t[2])).coerceAtMost(1f) }
                        z == SH_BLADE -> { it[1] = (t[1] * 1.05f).coerceAtMost(1f); it[2] = (v / .7f * t[2].coerceIn(.45f, .9f)).coerceAtMost(1f) }
                        metal -> { it[1] = (t[1] * .45f).coerceAtMost(1f); it[2] = (v * (.8f + .3f * t[2])).coerceAtMost(1f) }
                        else -> {
                            val ref = SH_REF[z]
                            it[1] = (t[1] * (if (v < ref * 1.5f) .95f else .55f)).coerceAtMost(1f)
                            it[2] = (v / ref * t[2].coerceIn(.35f, .9f)).coerceAtMost(1f)
                        }
                    }
                }
                px[p] = filter?.invoke(c) ?: c
            }
        }
        return shown
    }

    /**
     * Le bord de la lame dans chaque image de [shown] (avant sa teinture : seuls les vides comptent) : les pixels de la
     * zone épée qui touchent le vide, comptés depuis les pieds ([RpgBladeSparks.dot]). C'est là que naissent ses étincelles.
     */
    private fun bladeDots(shown: PxAnim, zones: PxAnim, out: HashMap<PxSprite, IntArray>) {
        for (f in shown.frames.indices) {
            val sp = shown.frames[f]
            val px = sp.px; val zone = zones.frames[f].px
            val w = sp.w; val h = sp.h
            fun empty(x: Int, y: Int) = x < 0 || y < 0 || x >= w || y >= h || px[y * w + x] ushr 24 == 0
            var dots = IntArray(32); var n = 0
            for (y in 0 until h) for (x in 0 until w) {
                val p = y * w + x
                if (px[p] ushr 24 == 0 || (zone[p] and 0xFF) - 1 != SH_BLADE) continue
                val top = empty(x, y - 1)
                if (!top && !empty(x - 1, y) && !empty(x + 1, y) && !empty(x, y + 1)) continue
                if (n == dots.size) dots = dots.copyOf(n * 2)
                dots[n++] = RpgBladeSparks.dot(x - shown.ax, y - shown.ay, top)
            }
            out[sp] = dots.copyOf(n)
        }
    }

    /**
     * La couleur que chaque zone d'un habit aux dessins intacts ([ZonedHero], sauf Shaia) reçoit de son équipement,
     * dans l'ordre des lettres de ses zones (a casque, b armure, c gants, d bottes, e bouclier, f arme, g effet,
     * h étoffe), ou 0 : la zone garde les couleurs du dessin. Chaque pièce donne la couleur la plus présente de son
     * icône ([blade]) ; l'effet prend celle de l'arme, l'étoffe celle du tissu de l'armure ([dye]). Le casque donne
     * son plumet s'il en a un ; un casque d'acier gris laisse leur couleur à ceux qui ont des cheveux ([ZonedHero.hair]).
     */
    private fun zonedColors(state: RpgState, hero: ZonedHero): IntArray {
        val out = IntArray(ZONED_SLOTS.size + 2)
        for (z in ZONED_SLOTS.indices) {
            val item = state.equippedIn(ZONED_SLOTS[z]) ?: continue
            out[z] = if (z != SH_HAIR) blade(item) else {
                val parts = helmParts(item)
                val c = if (parts[1] != 0) parts[1] else parts[0]
                var grey = false
                PxColor.hsv(c) { grey = it[1] < SH_GREY }
                if (grey && hero.hair) 0 else c
            }
        }
        out[ZONE_EFFECT] = out[SH_BLADE]
        out[ZONE_CLOTH] = state.equippedIn(RpgSlot.ARMOR)?.let { dye(it) } ?: 0
        return out
    }

    private fun zonedOutfit(state: RpgState, hero: ZonedHero): Long {
        var key = 17L + hero.key.hashCode()
        for (c in zonedColors(state, hero)) key = key * 16777259L + (c and 0xFFFFFF) + (if (c == 0) 0 else 1)
        return key
    }

    /** La valeur moyenne de chaque zone dans le repos de [hero] : son ton moyen, qui prendra la valeur de la pièce portée. */
    private val zonedRefs = HashMap<String, FloatArray>()
    private fun zonedRef(hero: ZonedHero): FloatArray = synchronized(zonedRefs) {
        zonedRefs.getOrPut(hero.key) {
            val pk = finePack(hero)
            val idle = pk.raw(hero.idle); val zones = pk.raw(hero.idle + "_zones")
            val sum = FloatArray(ZONED_SLOTS.size + 2); val n = IntArray(sum.size)
            for (f in idle.frames.indices) {
                val px = idle.frames[f].px; val zone = zones.frames[f].px
                for (p in px.indices) {
                    if (px[p] == 0) continue
                    val z = (zone[p] and 0xFF) - 1
                    if (z !in sum.indices) continue
                    PxColor.hsv(px[p]) { sum[z] += it[2] }
                    n[z]++
                }
            }
            FloatArray(sum.size) { if (n[it] > 0) sum[it] / n[it] else .5f }
        }
    }

    /**
     * L'animation [name] d'un habit aux dessins intacts ([hero], sauf Shaia : [shaia]), teinte par [tints] (teinte,
     * saturation, valeur par zone ; null : inchangée), d'après `<fichier>_zones.txt`. Chaque ton garde sa place du clair
     * au sombre autour du ton moyen de sa zone ([zonedRef]) ; le métal (lame, rivets, cerclages) reste un métal à peine
     * teinté, sauf la lame qui prend la couleur de l'arme ; l'effet garde sa lumière. La peau, les yeux et les traits
     * ne changent jamais. Les mêmes calculs sont dans `tools/rpg/convertir_nouveaux_heros.py` (teindre).
     */
    private fun zonedAnim(hero: ZonedHero, name: String, tints: Array<FloatArray?>, dots: HashMap<PxSprite, IntArray>? = null): PxAnim {
        val pk = finePack(hero)
        val shown = pk.fresh(name, null)
        if (tints.all { it == null }) return shown
        val ref = zonedRef(hero)
        val zones = pk.fresh(name + "_zones", null)
        if (dots != null) bladeDots(shown, zones, dots)
        val filter = pack.filter
        for (f in shown.frames.indices) {
            val px = shown.frames[f].px; val zone = zones.frames[f].px
            for (p in px.indices) {
                val base = px[p]
                if (base == 0) continue
                val z = (zone[p] and 0xFF) - 1
                val t = tints.getOrNull(z) ?: continue
                val c = PxColor.hsv(base) {
                    val h = it[0]; val sat = it[1]; val v = it[2]
                    val metal = sat < .3f || h in .5f..0.72f && sat < .5f
                    it[0] = t[0]
                    when {
                        z == SH_HAIR -> { it[1] = (maxOf(sat, .35f) * t[1] / .7f).coerceAtMost(1f); it[2] = v * (.45f + .55f * t[2]) }
                        z == ZONE_EFFECT -> it[1] = (t[1] * (if (v > .9f) .6f else .9f)).coerceAtMost(1f)
                        z == SH_BLADE && metal -> { it[1] = t[1] * (if (v > .9f) .25f else .5f); it[2] = (v * (.75f + .3f * t[2])).coerceAtMost(1f) }
                        z == SH_BLADE -> { it[1] = (t[1] * 1.05f).coerceAtMost(1f); it[2] = (v / .7f * t[2].coerceIn(.45f, .9f)).coerceAtMost(1f) }
                        metal && z != ZONE_CLOTH -> { it[1] = (t[1] * .45f).coerceAtMost(1f); it[2] = (v * (.8f + .3f * t[2])).coerceAtMost(1f) }
                        else -> {
                            val r = maxOf(.12f, ref[z])
                            it[1] = (t[1] * (if (v < r * 1.5f) .95f else .55f)).coerceAtMost(1f)
                            it[2] = (v / r * t[2].coerceIn(.35f, .9f)).coerceAtMost(1f)
                        }
                    }
                }
                px[p] = filter?.invoke(c) ?: c
            }
        }
        return shown
    }

    /** Ce qui habille le héros, en un seul nombre : son armure (dessin, modèle, rareté), la couleur de son casque, son arme (couleur, rareté), ses gants, ses bottes. */
    private fun outfit(state: RpgState): Long {
        val armor = state.equippedIn(RpgSlot.ARMOR)?.let { (1L + (dye(it) and 0xFFFFFF) * 64L + it.model * 8 + it.rarity.ordinal) * 16777259L + (blade(it) and 0xFFFFFF) } ?: 0L
        val weapon = state.equippedIn(RpgSlot.WEAPON)?.let { 1L + (blade(it) and 0xFFFFFF) * 8L + it.rarity.ordinal } ?: 0L
        val gloves = state.equippedIn(RpgSlot.GLOVES)?.let { 1L + (blade(it) and 0xFFFFFF) } ?: 0L
        val boots = state.equippedIn(RpgSlot.BOOTS)?.let { 1L + (blade(it) and 0xFFFFFF) } ?: 0L
        return (((armor * 1000003L + (helmColor(state).toLong() and 0xFFFFFFFFL)) * 1000003L + weapon) * 1000003L + gloves) * 1000003L + boots
    }

    /**
     * Un calque du style « Nouveaux dessins » : son nom (`gh_<layer>_<animation>`), sa couleur (0 : celle du dessin),
     * et si un gris reste gris (métal). Les cheveux ont leur teinte à part, [hair] (rang de [RpgPieceTables.HAIR_RAMPS]).
     */
    private class Piece(val layer: String, val color: Int, val metal: Boolean, val hair: Int = -1)

    /**
     * Ce que porte un héros dans le style « Nouveaux dessins », du fond vers l'avant : chaque pièce équipée choisit
     * son calque (le casque et l'armure d'après le nom de leur dessin, [RpgPieceTables]) et prend la couleur de son
     * icône : le métal ([blade]) pour l'arme, le casque, le bouclier, les gants, les bottes et les armures de mailles,
     * l'étoffe ([dye]) pour la cape, les chemises, corsets et robes. Le bas reste un cuir sombre, pour que le haut
     * et la cape se détachent. Sans casque, ou casque caché ([RpgState.helmShown]), on voit ses cheveux. Elle porte au
     * choix ([RpgState.legs]) sa jupe longue, des cuissardes à la couleur des bottes ou sa jupe courte et bouffante.
     */
    private fun heroPieces(state: RpgState, who: Int, bare: Boolean = false, style: Int = state.hair[who], tint: Int = state.hairColor[who]): List<Piece> {
        val g = if (who == 1) "f_" else "m_"
        fun item(slot: RpgSlot) = state.equippedIn(slot)
        val out = ArrayList<Piece>(11)
        val armor = item(RpgSlot.ARMOR)
        val cloth = armor?.let { dye(it) } ?: 0
        if (armor != null && state.capeShown[who]) out += Piece("cape", cloth, false)
        item(RpgSlot.SHIELD)?.let { out += Piece(g + "shield", blade(it), true) }
        out += Piece(g + "skin", 0, false)
        val boots = item(RpgSlot.BOOTS)
        // Elle, en cuissardes ([RpgState.legs] 1) : à la couleur des bottes, comme un pantalon, à la place de la jupe ;
        // sinon sa jupe longue ou courte (2), avec les bottes courtes dessous.
        val legs = if (who == 1) state.legs else 0
        if (who == 1 && boots != null && legs == 1) out += Piece("f_thigh", blade(boots), true)
        else {
            if (boots != null) out += Piece(g + "boots", blade(boots), true)
            out += Piece(if (who == 0) "m_pants" else skirtLayer(legs), legsColor(boots), false)
        }
        val kind = armor?.let { RpgPieceTables.ARMORS.getOrElse(designIndex(it)) { 'a' } } ?: 'l'
        val top = when {
            who == 1 -> when (kind) { 'r' -> "f_bodice"; 'l' -> "f_corset"; else -> "f_armor" }
            else -> if (kind == 'a') "m_mail" else "m_shirt"
        }
        if (armor == null) out += Piece(top, 0, false)
        else out += Piece(top, if (top == "m_mail" || top == "f_armor") blade(armor) else cloth, top == "m_mail" || top == "f_armor")
        item(RpgSlot.GLOVES)?.let { out += Piece(g + "gloves", blade(it), true) }
        // La coiffe du casque porté ([RpgPieceTables.HELMS] : casque, chapeau ou masque du pack, d'après son nom).
        // Les cheveux disparaissent sous un vrai casque ; sous un chapeau ou un masque, ils restent. Leur coupe et leur
        // teinte sont celles choisies sur la fiche ([RpgState.hair]) ; [bare] : tête nue, pour ce choix.
        val helm = item(RpgSlot.HELMET)?.takeIf { state.helmShown[who] && !bare }
        val k = helm?.let { RpgPieceTables.HELMS.getOrElse(designIndex(it)) { 'v' } }
        if (k == null || k in RpgPieceTables.KEEP_HAIR) out += Piece(g + "hair" + style.coerceIn(0, hairCount(who) - 1), 0, false, tint.coerceIn(0, hairColors - 1))
        if (helm != null && k != null) out += Piece(g + "helm_" + k, helmParts(helm)[0], true)
        out += Piece(g + "sword", item(RpgSlot.WEAPON)?.let { blade(it) } ?: 0, true)
        return out
    }

    /** Le calque de sa jupe : la courte et bouffante pour [RpgState.legs] 2, la longue sinon. */
    private fun skirtLayer(legs: Int) = if (legs == 2) "f_short" else "f_skirt"

    private val skirtIcons = HashMap<Long, PxSprite>()

    /** Le bouton du bas d'elle (page Héros) : sa jupe ([RpgState.legs] 0 ou 2) à sa couleur, de profil, recadrée. */
    fun skirtIcon(state: RpgState): PxSprite {
        val boots = state.equippedIn(RpgSlot.BOOTS)
        val part = Piece(skirtLayer(state.legs), legsColor(boots), false)
        return skirtIcons.getOrPut((part.color.toLong() and 0xFFFFFFFFL) * 3 + state.legs) {
            val f = pieces.fresh("gh_${part.layer}_idle", tintOf(part)).frames[0]
            var x0 = f.w; var y0 = f.h; var x1 = -1; var y1 = -1
            for (y in 0 until f.h) for (x in 0 until f.w) if (f.px[y * f.w + x] != 0) {
                x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
            }
            val w = x1 - x0 + 1; val h = y1 - y0 + 1
            // Retournée comme le héros (le pack regarde à gauche).
            PxSprite(w, h, IntArray(w * h) { f.px[(y0 + it / w) * f.w + x1 - it % w] })
        }
    }

    /** Le cuir sombre du bas (pantalon, jupe), à peine teinté par les bottes. */
    private fun legsColor(boots: RpgItem?): Int {
        val c = boots?.let { blade(it) } ?: 0x8A6A50
        val r = (70 + (c shr 16 and 255) / 3) / 2; val g = (52 + (c shr 8 and 255) / 3) / 2; val b = (40 + (c and 255) / 3) / 2
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /** La tenue d'un héros en pièces, en un seul nombre : quand il change, on rhabille le héros. */
    private fun piecesOutfit(state: RpgState, who: Int): Long =
        heroPieces(state, who).fold(17L) { key, p -> ((key * 1000003L + p.layer.hashCode()) * 1000003L + (p.color.toLong() and 0xFFFFFFFFL)) * 31L + p.hair }

    /** Le nombre de coupes de cheveux de lui (0) ou d'elle (1). */
    fun hairCount(who: Int): Int = RpgPieceTables.HAIR_STYLES[who]

    /** Le nombre de teintes de cheveux. */
    val hairColors: Int get() = RpgPieceTables.HAIR_RAMPS.size

    /** Les quatre tons de la teinte [tint], du plus sombre au plus clair. */
    fun hairRamp(tint: Int): IntArray = hairRamps.getOrPut(tint) {
        RpgPieceTables.HAIR_RAMPS[tint].split(' ').map { it.toInt(16) or (0xFF shl 24) }.toIntArray()
    }
    private val hairRamps = HashMap<Int, IntArray>()

    /**
     * Le repeint d'une coupe ([layer]) dans la teinte [tint] : chacune de ses couleurs de cheveux prend celle que
     * l'outil a relevée pour cette teinte ([RpgPieceTables.HAIR_PAINTS]) ; les autres (couronne, broche) restent.
     */
    private fun hairPaint(layer: String, tint: Int): (Int) -> Int {
        val from = RpgPieceTables.HAIR_TONES[layer]?.split(' ')?.map { it.toInt(16) or (0xFF shl 24) } ?: return { it }
        val to = RpgPieceTables.HAIR_PAINTS.getValue(layer).split('|')[tint].split(' ').map { it.toInt(16) }
        val map = HashMap<Int, Int>(from.size * 2)
        for (i in from.indices) map[from[i]] = to[i]
        return { c -> map[c or (0xFF shl 24)]?.let { (c and (0xFF shl 24)) or it } ?: c }
    }

    /** Le héros [who] tête nue, au repos, avec la coupe [style] dans la teinte [tint] : pour le choix de la coiffure. */
    fun hairLook(state: RpgState, who: Int, style: Int, tint: Int): PxAnim =
        piecesAnim(heroPieces(state, who, bare = true, style = style, tint = tint), "idle")

    /**
     * Le buste du héros [who], tête nue, coiffé de [style] dans la teinte [tint] : une case de la liste des
     * coiffures. Toutes ses coupes sont cadrées pareil (la case qui les contient toutes), de face sur la même taille.
     */
    fun hairBust(state: RpgState, who: Int, style: Int, tint: Int): PxSprite {
        val f = hairLook(state, who, style, tint).frames[0]
        val box = bustBox(who)
        val side = box[2]
        return PxSprite(side, side, IntArray(side * side) {
            val x = box[0] + it % side; val y = box[1] + it / side
            if (x in 0 until f.w && y in 0 until f.h) f.px[y * f.w + x] else 0
        })
    }

    private val bustBoxes = arrayOfNulls<IntArray>(2)

    /** Le cadre des bustes de [who] : le carré qui contient toutes ses coupes au repos (gauche, haut, côté). */
    private fun bustBox(who: Int): IntArray = bustBoxes[who] ?: run {
        val pk = pieces
        val g = if (who == 1) "f_" else "m_"
        var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = -1; var y1 = -1
        for (s in 0 until hairCount(who)) {
            // Retournée comme le héros (le pack regarde à gauche).
            val f = pk.anim("gh_${g}hair${s}_idle").flipped().frames[0]
            for (y in 0 until f.h) for (x in 0 until f.w) if (f.px[y * f.w + x] != 0) {
                x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
            }
        }
        // Un carré, d'un pixel de marge, centré sur les cheveux ; la tête en haut.
        val side = maxOf(x1 - x0, y1 - y0) + 3
        intArrayOf((x0 + x1) / 2 - side / 2, y0 - 1, side).also { bustBoxes[who] = it }
    }

    /**
     * Recolore un calque vers [target] : sa teinte et sa saturation, en gardant les ombres et les lumières du dessin
     * (la valeur de chaque pixel, ramenée à la moyenne du calque, [mean]). Les traits noirs (valeur sous [floor])
     * restent noirs ; un métal gris (acier) reste gris, juste plus ou moins clair.
     */
    private fun pieceTint(target: Int, metal: Boolean, mean: Float, floor: Float): (Int) -> Int {
        var th = 0f; var ts = 0f; var tv = 0f
        PxColor.hsv(target) { th = it[0]; ts = it[1]; tv = it[2] }
        val grey = metal && ts < .25f
        val gain = maxOf(tv, .35f) / mean
        return { c ->
            PxColor.hsv(c) {
                if (it[2] > floor) {
                    val s = it[1]
                    it[0] = th
                    it[1] = if (grey) .06f else minOf(1f, ts * (.75f + .5f * minOf(1f, s / .5f)))
                    it[2] = minOf(1f, it[2] * gain)
                }
            }
        }
    }

    /** Le recoloriage d'un calque, avec la valeur moyenne et le seuil des traits que l'outil a mesurés pour lui. */
    private fun tintOf(part: Piece): (Int) -> Int =
        pieceTint(part.color, part.metal, RpgPieceTables.MEANS[part.layer] ?: .6f, RpgPieceTables.FLOORS[part.layer] ?: RpgPieceTables.FLOOR)

    private val capeIcons = HashMap<Int, PxSprite>()

    /**
     * Le bouton de la cape (page Héros) : la cape du héros de profil, à sa couleur ([dye] de l'armure), recadrée ;
     * null sans armure (pas de cape) ou dans le style actuel.
     */
    fun capeIcon(state: RpgState, who: Int): PxSprite? {
        val pk = pieces
        val armor = state.equippedIn(RpgSlot.ARMOR) ?: return null
        val cloth = dye(armor)
        return capeIcons.getOrPut(cloth) {
            val f = pk.fresh("gh_cape_idle", tintOf(Piece("cape", cloth, false))).frames[0]
            var x0 = f.w; var y0 = f.h; var x1 = -1; var y1 = -1
            for (y in 0 until f.h) for (x in 0 until f.w) if (f.px[y * f.w + x] != 0) {
                x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y)
            }
            val w = x1 - x0 + 1; val h = y1 - y0 + 1
            // Retournée comme le héros (le pack regarde à gauche).
            PxSprite(w, h, IntArray(w * h) { f.px[(y0 + it / w) * f.w + x1 - it % w] })
        }
    }

    /** Une animation du héros en pièces : ses calques empilés dans l'ordre, puis retournée (le pack regarde à gauche). */
    private fun piecesAnim(parts: List<Piece>, anim: String): PxAnim {
        val pk = pieces
        var frames: Array<IntArray>? = null
        var model: PxAnim? = null
        for (part in parts) {
            val name = "gh_${part.layer}_$anim"
            if (!pk.has(name)) continue
            val a = pk.fresh(name, when { part.hair >= 0 -> hairPaint(part.layer, part.hair); part.color == 0 -> null; else -> tintOf(part) })
            val into = frames ?: Array(a.frames.size) { IntArray(a.w * a.h) }.also { frames = it; model = a }
            for (f in a.frames.indices) {
                val src = a.frames[f].px; val dst = into[f]
                for (i in src.indices) if (src[i] != 0) dst[i] = src[i]
            }
        }
        val m = model ?: error("aucun calque pour $anim")
        val out = frames!!
        return PxAnim(Array(out.size) { PxSprite(m.w, m.h, out[it]) }, m.ax, m.ay, m.restW, m.restH).flipped()
    }

    /**
     * Le chevalier. Le pack n'en a qu'un : ce qu'il porte lui donne ses couleurs. L'armure fait le métal (selon
     * son modèle) et la cape : l'étoffe sombre à la couleur de son icône ([dye]), le ton vif (liseré, écharpe,
     * dessus de la cape au vent) à celle de sa rareté. Le casque recouvre sa chevelure, de sa propre couleur.
     * Sans armure il garde l'or et le rouge du dessin, sans casque ses cheveux clairs. Dans tous les cas sa
     * coiffure est celle de [trimmed], basse et ronde.
     */
    class HeroLook(private val art: RpgArt, state: RpgState, private val who: Int = 0,
                   /** Un habit à montrer plutôt que celui qu'il porte (les cases du coiffeur) ; -1 : le sien. */
                   pick: Int = -1) {
        /**
         * Son habit ([RpgState.heroSkin]) : 0, en pièces de personnage ; [RpgArt.SKIN_KNIGHT], le dessin du pack Legacy
         * (lui : le chevalier à cape ; elle : la bretteuse) ; [RpgArt.SKIN_FREE_KNIGHT], lui seulement, le chevalier du
         * pack FreeKnight.
         */
        private val skin = if (pick >= 0) pick else skinOf(state, who)
        /** L'habit aux dessins intacts qu'il porte (Shaia, le bandit, la chevalière…), ou null. */
        private val fine: ZonedHero? = fineOf(who, skin)
        private val signature = sign(state)
        /** Un second coup d'épée, quand l'habit en a un : il alterne avec le premier ([slashOf]). */
        private var slash2: PxAnim? = null
        /** Un troisième, pour les héros en pièces (le coup sauté). */
        private var slash3: PxAnim? = null
        /** Sa chute, quand l'habit en a une : jouée une fois quand il tombe, avant l'image à terre (la dernière de [hurt]). */
        var fall: PxAnim? = null
            private set
        /**
         * Sur quelle finesse de couche il se dessine : 1, la bande ; [SHAIA_GRAIN], Shaia, dont les dessins restent
         * intacts (trois fois plus fins que la bande, elle y a la taille du héros).
         */
        var grain = 1f
            private set
        /** Les images de [hurt] qui servent quand il encaisse un coup, à tour de rôle. */
        var hits = intArrayOf(1)
            private set
        /** Les teintes d'un habit aux dessins intacts, et ses animations déjà demandées : chacune n'est décodée qu'à son premier usage. */
        private var fineTints: Array<FloatArray?>? = null
        private val fineAnims = HashMap<String, PxAnim>()
        /**
         * La rareté de son arme (1, commune … 5, mythique) quand son habit a une zone d'épée : ses étincelles
         * ([RpgBladeSparks]) ; 0 sans arme, avec une arme usée ou un habit sans zones.
         */
        val sparkLevel: Int = if (fine == null) 0 else state.equippedIn(RpgSlot.WEAPON)?.rarity?.ordinal ?: 0
        /** Les couleurs de ses étincelles : celles de l'effet de son arme ; null : pas d'étincelles. */
        val sparkRamp: IntArray? = if (sparkLevel < 1) null else state.equippedIn(RpgSlot.WEAPON)?.let { w ->
            val f = art.pack.filter
            art.bladeRamp(w).let { r -> if (f == null) r else IntArray(r.size) { f(r[it]) } }
        }
        /** Le bord de la lame dans chaque image déjà demandée ([bladeDots]), quand il a des étincelles. */
        private val fineDots = HashMap<PxSprite, IntArray>()
        /** Le bord de la lame dans l'image [sp] d'une de ses animations, ou null. */
        fun dots(sp: PxSprite): IntArray? = fineDots[sp]
        private fun fineAnim(name: String): PxAnim = fineAnims.getOrPut(name) {
            val f = fine!!
            val dots = if (sparkRamp != null) fineDots else null
            if (f === SHAIA) art.shaia(name, fineTints!!, dots) else art.zonedAnim(f, name, fineTints!!, dots)
        }
        /** Vrai pour un habit aux dessins intacts : ses coups vont à la cadence de leurs images, il tire les siens au sort. */
        val paced: Boolean get() = fine != null
        /** Sa parade (au bouclier, à l'épée), quand il encaisse. */
        val guard: PxAnim? get() = fine?.guard?.let { fineAnim(it) }
        /** Il se relève à la fin d'une défaite, au lieu de clignoter. */
        val rise: PxAnim? get() = fine?.rise?.let { fineAnim(it) }
        /** Ce qu'il fait de temps en temps dans sa fiche (le charme de Shaia, la potion de la chevalière…). */
        val charms: List<PxAnim> get() = fine?.charms?.map { fineAnim(it) } ?: emptyList()
        val idle: PxAnim
        val run: PxAnim
        val slash: PxAnim
        val hurt: PxAnim

        init {
            if (skin == 0) {
                // Lui et elle en pièces de personnage. La dernière animation du pack
                // fait d'abord le héros touché (trois images), puis sa chute jusqu'à terre.
                val parts = art.heroPieces(state, who)
                idle = art.piecesAnim(parts, "idle"); run = art.piecesAnim(parts, "run"); slash = art.piecesAnim(parts, "slash")
                // Deux coups de plus, fabriqués par l'outil avec les poses du pack : le retour (l'épée remonte
                // devant lui) et le coup sauté. Les trois tournent, un à chaque coup ([slashOf]).
                slash2 = art.piecesAnim(parts, "slash2"); slash3 = art.piecesAnim(parts, "jump")
                val down = art.piecesAnim(parts, "hurt")
                hurt = down.pick(0, 1, 2, down.frames.size - 1)
                fall = down.pick(*IntArray(down.frames.size - 3) { it + 3 })
            } else if (fine != null) {
                // Shaia, le bandit, la chevalière… : leurs dessins intacts, teints zone par zone selon ce qu'ils portent.
                grain = fine.grain
                hits = fine.hits
                val colors = if (fine === SHAIA) art.shaiaColors(state) else art.zonedColors(state, fine)
                fineTints = Array(colors.size) { z ->
                    var t: FloatArray? = null
                    if (colors[z] != 0) PxColor.hsv(colors[z]) { t = it.copyOf() }
                    t
                }
                idle = fineAnim(fine.idle); run = fineAnim(fine.key + "_run"); slash = fineAnim(fine.slashes[0])
                hurt = fineAnim(fine.key + "_hurt"); fall = fineAnim(fine.key + "_fall")
            } else if (who == 1) {
                // Elle : la bretteuse du pack, teinte zone par zone selon ce qu'elle porte ([heroine]). Le pack ne la
                // montre ni touchée ni à terre : ces images-là sont dessinées à la main (personnages/heroine.txt).
                val tints = art.herTints(state)
                idle = art.heroine("sword_idle", tints); run = art.heroine("sword_run", tints)
                slash = art.heroine("sword_act", tints); hurt = art.heroine("sword_hurt", tints)
            } else if (skin == SKIN_FREE_KNIGHT) {
                val colors = art.fkColors(state)
                val tints = Array(colors.size) { z ->
                    var t: FloatArray? = null
                    if (colors[z] != 0) PxColor.hsv(colors[z]) { t = it.copyOf() }
                    t
                }
                val crest = colors[FK_CREST]
                idle = art.freeKnight("fknight_idle", tints, crest); run = art.freeKnight("fknight_run", tints, crest)
                slash = art.freeKnight("fknight_slash", tints, crest); hurt = art.freeKnight("fknight_hurt", tints, crest)
                slash2 = art.freeKnight("fknight_slash2", tints, crest)
                fall = art.freeKnight("fknight_fall", tints, crest)
            } else {
            val armor = state.equippedIn(RpgSlot.ARMOR)
            val metal = armor?.let { METALS[it.model] }
            val cape = armor?.let { CAPES[it.rarity.ordinal] }
            var cloth: FloatArray? = null
            if (armor != null) PxColor.hsv(art.dye(armor)) { cloth = it.copyOf() }
            // Le corps (le noir du dessin et ses deux reflets violets) : la couleur la plus présente de l'armure,
            // en sombre. La cape, elle, prend sa teinte franche : deux nuances d'une même pièce.
            var body: FloatArray? = null
            if (armor != null) PxColor.hsv(art.blade(armor)) { body = it.copyOf() }
            var helm: FloatArray? = null
            val helmColor = art.helmColor(state)
            if (helmColor != 0) PxColor.hsv(helmColor) { helm = it.copyOf() }
            fun paint(plain: Boolean): ((Int) -> Int)? = if (signature == 0L) null else { color ->
                // Le visage ne change jamais : sa peau a la teinte de l'or, l'armure la repeignait avec le métal.
                if (color in SKIN) color else PxColor.hsv(color) {
                    val h = it[0]; val s = it[1]; val v = it[2]
                    val top = helm
                    val dyed = cloth
                    val suit = body
                    if (suit != null && (color == BODY_DARK || color == BODY_MID || color == BODY_LIGHT)) {
                        it[0] = suit[0]
                        when (color) {
                            BODY_DARK -> { it[1] = suit[1] * .85f; it[2] = .15f + .17f * suit[2] }
                            BODY_MID -> { it[1] = suit[1] * .75f; it[2] = .2f + .35f * suit[2] }
                            else -> { it[1] = suit[1] * .65f; it[2] = .3f + .5f * suit[2] }
                        }
                    } else
                    // La cape et l'écharpe : leurs trois rouges, et eux seuls (les bruns du cuir ont presque la même teinte).
                    if (cape != null && (color == TRIM || color == CAPE_DARK || color == CAPE_DEEP)) {
                        // Les tons sombres de la cape prennent la couleur de l'armure ; son ton vif celle de la
                        // rareté, ou, dans la variante [plain], la couleur de l'armure en plus clair.
                        if (dyed == null || v > .6f && !plain) { it[0] = cape[0]; it[1] = s * cape[1]; it[2] *= cape[2] }
                        else if (v > .6f) { it[0] = dyed[0]; it[1] = dyed[1] * .9f; it[2] = minOf(1f, dyed[2].coerceIn(.3f, .7f) * 1.4f) }
                        else { it[0] = dyed[0]; it[1] = dyed[1]; it[2] = v / .43f * dyed[2].coerceIn(.3f, .7f) }
                    }
                    else if (metal != null && h in .035f..0.17f && s > .5f) { it[0] = metal[0]; it[1] = s * metal[1]; it[2] *= metal[2] }
                    // Les cheveux : deux tons clairs et peu colorés, que rien d'autre ne porte.
                    else if (top != null && s < .3f && v > .5f && h in .04f..0.14f) { it[0] = top[0]; it[1] = top[1]; it[2] = maxOf(top[2], .55f) * v / .96f }
                }
            }
            val recolor = paint(false)
            val sword = art.swordColors(state)
            val wear = art.wearColors(state)
            val pauldron = art.pauldronColors(state)
            val recolorPlain = if (armor == null) null else paint(true)
            fun anim(name: String, back: Int = 0): PxAnim =
                art.trimmed(if (recolor == null) art.pack.anim(name) else art.pack.fresh(name, recolor), art.pack.raw(name), back,
                    recolorPlain?.let { art.pack.fresh(name, it) }, sword, art.pack.raw(name + "_zones"), wear, pauldron)
            idle = anim("knight_idle")
            run = anim("knight_run", PAULDRON_BACK)
            slash = anim("knight_slash")
            hurt = anim("knight_hurt")
            }
        }

        private fun sign(state: RpgState): Long =
            if (skin == 0) art.piecesOutfit(state, who) else if (fine === SHAIA) art.shaiaOutfit(state) * 7L + sparkOf(state)
            else if (fine != null) art.zonedOutfit(state, fine) * 7L + sparkOf(state) else if (who == 1) art.herOutfit(state) else if (skin == SKIN_FREE_KNIGHT) art.fkOutfit(state) else art.outfit(state)

        /** La rareté de l'arme portée (ses étincelles en dépendent), 0 sans arme. */
        private fun sparkOf(state: RpgState): Int = state.equippedIn(RpgSlot.WEAPON)?.rarity?.ordinal ?: 0

        fun matches(state: RpgState): Boolean = skin == skinOf(state, who) && signature == sign(state)

        /** Ses coups d'épée, dans l'ordre où ils tournent. */
        private val slashes: Array<PxAnim> by lazy { listOfNotNull(slash, slash2, slash3).toTypedArray() }

        /**
         * Le dessin de son [n]-ième coup : ils tournent, pour qui en a plusieurs. Un habit aux dessins intacts tire le
         * sien : un de ses coups spéciaux avec la chance [special] (s'il en a), sinon un de ses coups classiques, à parts égales.
         */
        fun slashOf(n: Int, special: Float = 0f): PxAnim {
            val f = fine ?: return slashes[Math.floorMod(n, slashes.size)]
            val sp = f.specials; val cl = f.slashes
            val r = mix(n, 1)
            if (sp.isEmpty()) return fineAnim(cl[(r * cl.size).toInt().coerceIn(0, cl.size - 1)])
            return if (r < special) fineAnim(sp[(mix(n, 2) * sp.size).toInt().coerceAtMost(sp.size - 1)])
            else fineAnim(cl[((r - special) / (1f - special) * cl.size).toInt().coerceIn(0, cl.size - 1)])
        }

        /** Vrai si le coup d'épée est déjà dessiné avec sa traînée : la bande n'en ajoute pas une seconde. */
        val ownTrail: Boolean get() = skin == 0 || who == 0 && skin == SKIN_FREE_KNIGHT || fine != null

        companion object {
            /** L'habit de [who] : 0, en pièces ; puis ses habits d'avant et ses habits aux dessins intacts ([FINE_SKINS]). */
            private fun skinOf(state: RpgState, who: Int): Int = state.heroSkin[who].coerceIn(0, FINE_SKINS[who].size - 1)
            /** Un nombre entre 0 et 1 tiré de [n] et [salt], toujours le même. */
            fun mix(n: Int, salt: Int): Float {
                var x = n * 374761393 + salt * 668265263
                x = (x xor (x ushr 13)) * 1274126177
                return ((x xor (x ushr 16)) and 0xFFFF) / 65536f
            }
            /** Le métal de chaque modèle d'armure (teinte, saturation ×, valeur ×) : cuir, fer, acier, acier poli, écaille. */
            private val METALS = arrayOf(floatArrayOf(.07f, .75f, .75f), floatArrayOf(.6f, .12f, .85f), floatArrayOf(.6f, .4f, .95f),
                floatArrayOf(.13f, .12f, 1.25f), floatArrayOf(.78f, .6f, .7f))
            /** La cape de chaque rareté, de Commune à Mythique : grise, verte, bleue, violette, orange, rubis. */
            private val CAPES = arrayOf(floatArrayOf(0f, 0f, 1.25f), floatArrayOf(.36f, 1f, .9f), floatArrayOf(.6f, 1f, 1.05f),
                floatArrayOf(.78f, 1f, 1.05f), floatArrayOf(.08f, 1f, 1.25f), floatArrayOf(.97f, 1.1f, 1.2f))
        }
    }

    /**
     * Une tenue de la guerrière : une matière de [PxRamps] pour son armure (les jambières et les mains suivent), sa
     * jupe, ses dorures et sa lame (l'épée rangée dans le dos aussi, en plus sombre). Ses cheveux, sa peau, ses yeux
     * ne changent pas : c'est toujours elle.
     */
    class WarriorDress(private val armor: PxMaterial, private val skirt: PxMaterial, private val trim: PxMaterial,
                       private val blade: PxMaterial) {
        private val legs = PxMaterial(armor.ramp, armor.picks[1], armor.picks[2])
        private val hands = PxMaterial(armor.ramp, (armor.picks[0] - 1).coerceAtLeast(0))
        private val sheathed = PxMaterial(blade.ramp, 0, 1, 1, 2, 2, 3)

        /** La couleur [c] du dessin, dans la zone [zone] de `personnages/guerriere_zones.txt`, dans cette tenue. */
        fun paint(zone: Int, c: Int): Int = when (zone) {
            W_ARMOR -> armor.paint(c, W_ARMOR_TONES)
            W_LEGS -> legs.paint(c, W_LEGS_TONES)
            W_HANDS -> hands.paint(c, W_HANDS_TONES)
            W_SKIRT -> skirt.paint(c, W_SKIRT_TONES)
            W_TRIM -> trim.paint(c, W_TRIM_TONES)
            W_BLADE -> blade.paint(c, W_BLADE_TONES)
            W_BACK -> sheathed.paint(c, W_BACK_TONES)
            else -> c
        }
    }

    /** Une bande de décor : elle se répète et défile à [speed] fois la vitesse du chemin, plus [drift] pixels par seconde. */
    class Layer(val name: String, val speed: Float, val drift: Float = 0f,
                /** Sa finesse, comme celle d'un élément ([Prop.grain]) : son dessin tel quel, [grain] pixels par pixel de la bande. */
                val grain: Int = 1,
                /**
                 * Son dessin a plusieurs variantes : les [rest] premières, courantes, au hasard sur chaque tuile ; les
                 * suivantes, rares (le soleil à travers les arbres), jamais plus d'une à l'écran. 0 : la première seule.
                 */
                val rest: Int = 0,
                /** Une bande calculée, qui ne se répète jamais ([MOUNTAINS]) : [name] n'est alors qu'une étiquette. */
                val ridge: PxBand.Spec? = null)

    /**
     * Un élément de décor posé de loin en loin : tous les [period] pixels, aux abscisses [at], dessiné avant la bande
     * [before]. [fps] > 0 : il s'anime (feu de camp, bougie). [lift] : de combien de pixels il est relevé au-dessus du bas de la bande.
     * [glow] : la couleur de sa lumière (0 : aucune), un halo tramé autour du haut du dessin, la flamme.
     * [before] = nombre de bandes : devant toutes les bandes ; un de plus : devant le chemin aussi (le tout premier plan).
     * [tint] : ses couleurs dans ce monde (la touffe d'herbe devient givre ou braise), [key] nomme cette variante.
     * [tints] : à la place, une couleur par emplacement, tour à tour (null : celles du dessin) ; un seul dessin suffit
     * alors pour toutes ses couleurs (les bougies).
     * [light] : jusqu'à combien de pixels il éclaire quand il fait sombre (la nuit, l'orage) ; 0 : il n'éclaire pas.
     * [lightColor] : la couleur de cette lumière ; 0 : celle d'une flamme.
     */
    class Prop(val names: Array<String>, val period: Int, val at: IntArray, val speed: Float, val before: Int, val margin: Int,
               val fps: Float = 0f, val lift: Int = 0, val glow: Int = 0, val tint: ((Int) -> Int)? = null, val key: String = "",
               val tints: Array<((Int) -> Int)?> = emptyArray(), val light: Int = 0, val lightColor: Int = 0,
               /**
                * Une bête qui vole : elle traverse la bande à environ [fly] pixels par seconde (un papillon flâne, un
                * oiseau file), en montant et descendant de [bob] pixels au plus. 0 : posée.
                */
               val fly: Float = 0f, val bob: Float = 0f,
               /**
                * Sa finesse : [grain] pixels de sa couche par pixel de la bande. Son dessin y est posé tel quel, jamais
                * agrandi ni réduit : il paraît [grain] fois plus petit qu'à la finesse de la bande. Il garde sa place en
                * profondeur parmi les autres éléments et les bandes ; ceux qui se suivent à la même finesse partagent une
                * couche ([RpgDeck]). Ses positions, sa hauteur et sa marge restent en pixels de la bande.
                */
               val grain: Int = 1,
               /**
                * Jusqu'où porte sa lumière ([light]) en profondeur, en pixels de la bande, quand c'est plus loin que son
                * rayon : le feu de camp, au plan des arbres, éclaire aussi le chemin, le héros et les monstres. 0 : son rayon.
                */
               val deep: Int = 0)

    /**
     * Ce qui fait un monde à l'écran (ses monstres sont dans [GH_FOES]). [path] : la couleur du chemin, son ombre et
     * son liseré, quand le décor du pack n'a pas de sol.
     */
    class WorldLook(val layers: Array<Layer>, val props: Array<Prop> = emptyArray(),
                    val path: IntArray? = null, val weather: Int = NONE, val cycle: Boolean = false,
                    /** Un décor à débloquer ([RpgSkinTables]) : ses dessins sont dans `decors/skins/<skin>.txt`, lu à la demande. */
                    val skin: String? = null,
                    /** La couleur du ciel au-dessus des bandes (0 : celle du premier pixel de la première). */
                    val sky: Int = 0,
                    /** Les plans dont les groupes d'éléments passent tirés au sort ([RpgBackdrop]) ; leurs éléments n'ont pas de place à eux. */
                    val planes: Array<Plane> = emptyArray(),
                    /** Sa pénombre, de 0 (plein jour) à 1 (nuit noire) : voir [RpgArt.dusk] ; celle d'un décor à débloquer est dans [SKIN_DUSK]. */
                    val dusk: Float = 0f)

    /**
     * Un plan du décor : ses [groups] passent l'un après l'autre à [speed] fois la vitesse du chemin, tirés au sort au fil
     * du défilement, jamais plus de [keep] à la fois sur la bande ni deux fois le même à l'écran.
     */
    class Plane(val speed: Float, val keep: Int, val groups: Array<Group>)

    /**
     * Des éléments qui vont ensemble (une table, sa lampe et ses tabourets ; une rangée de figurants), [width] pixels de
     * large : [props] (leurs rangs dans [WorldLook.props]), le bord gauche de chacun à [dx] pixels de celui du groupe.
     */
    class Group(val width: Int, val props: IntArray, val dx: IntArray)

    companion object {
        /** La planche d'icônes dessinée à la main et celles des packs, dans `assets/pixel/` : chaque groupe se lit comme une seule. */
        val SHEETS = listOf("objets/aventure_icones")
        /** La planche des zombies, lue à part et seulement au besoin. */
        const val ZOMBIE_PACK = "personnages/zombies"
        /** Les critters de la forêt mystérieuse (pack Foozle), lus à part et seulement au besoin. */
        const val CRITTER_PACK = "personnages/foozle"
        /** La horde du camp de guerre (giga pack MutterPixel), lue à part et seulement au besoin. */
        const val HORDE_PACK = "personnages/horde"
        /** Les décors à débloquer : un fichier par décor (`<clé>.txt`, tools/pixel/convertir_gandalf_decors.py), lu à la demande. */
        const val SKINS_DIR = "decors/skins"
        /** Les héros en pièces de personnage du style « Nouveaux dessins » (`tools/pixel/convertir_gandalf_heros.py`). */
        const val PIECES_PACK = "personnages/gandalf_heros"
        /** Les ennemis du pack GandalfHardcore du style « Nouveaux dessins » (`tools/pixel/convertir_gandalf_ennemis.py --jeu`). */
        const val ENEMIES_PACK = "personnages/gandalf_ennemis"
        /** Les ennemis du pack Mattz, la Prairie (`tools/pixel/convertir_mattz.py`), lus comme ceux de [ENEMIES_PACK]. */
        const val MATTZ_PACK = "personnages/mattz_ennemis"
        /**
         * Ce que lit le style « Nouveaux dessins », en une seule planche ([pieces]). Les planches des compagnons et des
         * familiers (`personnages/gandalf_compagnons`, `chat`, `apparences`, `chiens`) restent dans les fichiers, mises
         * de côté avec eux le 27/11/2026 : elles ne se lisent plus.
         */
        /** Les dessins des compagnons ([RpgPals]) : ceux d'avant la refonte, repris (lots 3 et 4 des découvertes). */
        private val PAL_PACKS = listOf("personnages/gandalf_compagnons", "personnages/apparences", "personnages/chiens", "personnages/chat",
            "personnages/compagnons_nouveaux")
        val NEW_PACKS = listOf(PIECES_PACK, ENEMIES_PACK, MATTZ_PACK, NEWCOMERS_PACK, PORTALS_PACK) + PAL_PACKS
        /** La couche de l'équipe est quatre fois plus fine que la bande : un compagnon y prend ses quarts ([palFine]). */
        const val TEAM_FINE = 4
        /** Les portails des étages bonus (`tools/pixel/convertir_portails.py`) : le sombre, celui de la nature, celui de feu. */
        const val PORTALS_PACK = "objets/portails"
        /** Une robe du chat d'origine : son pelage, son ombre, son clair, l'intérieur de ses oreilles. */
        class CatCoat(val main: Int, val shade: Int, val light: Int, val ear: Int)
        /** Les robes du chat d'origine (d'avant la refonte) : gris, roux, blanc, noir, crème, chocolat, bleu, doré, rose, menthe, lilas. */
        val CAT_COATS = arrayOf(
            CatCoat(0x626773, 0x414752, 0x868d9b, 0x9a877e),
            CatCoat(0xab572c, 0x8f3622, 0xcc7f3f, 0xc2b1a9),
            CatCoat(0xe1dee7, 0xbdb5c8, 0xe1dee7, 0x9a877e),
            CatCoat(0x2f2b38, 0x231f2b, 0x4a4558, 0x6b4a57),
            CatCoat(0xd9bf96, 0xb8956c, 0xefdcb9, 0xd1949c),
            CatCoat(0x6f4b3c, 0x52352b, 0x8e6752, 0xa87d7b),
            CatCoat(0x6d7c99, 0x4f5b77, 0x909dba, 0x9a877e),
            CatCoat(0xd6a23f, 0xad7a2a, 0xefc867, 0xe09b98),
            CatCoat(0xe59ac0, 0xc2739d, 0xf5c6dc, 0xca719f),
            CatCoat(0x7fc9a9, 0x5a9f84, 0xb2e5cc, 0xd1949c),
            CatCoat(0xa58fcf, 0x7f6aab, 0xc8b8ea, 0xd1949c))
        /**
         * Les couleurs du feu follet (d'avant la refonte) : son cœur blanc puis sa flamme du plus clair au plus sombre.
         * Bleu (celui du pack), vert, rose, violet, or, feu, turquoise, spectral, ombre, acide.
         */
        private val WISP_KEYS = intArrayOf(0xffffff, 0x00f7ff, 0x00d6ff, 0x009aff, 0x0055bc)
        private val WISP_COATS = arrayOf(
            WISP_KEYS,
            intArrayOf(0xffffff, 0xa0ff80, 0x60f040, 0x30c030, 0x108020),
            intArrayOf(0xffffff, 0xffb0f0, 0xff70d8, 0xe040b0, 0x902080),
            intArrayOf(0xffffff, 0xe0b0ff, 0xb878ff, 0x8840e8, 0x5020a0),
            intArrayOf(0xffffff, 0xfff080, 0xffd030, 0xf0a010, 0xa06008),
            intArrayOf(0xffffff, 0xffd060, 0xff8020, 0xe83010, 0x901008),
            intArrayOf(0xffffff, 0xa0fff0, 0x40f0d0, 0x10c0a8, 0x087068),
            intArrayOf(0xffffff, 0xf0f4ff, 0xd0dcf0, 0xa8b8d8, 0x7080a8),
            intArrayOf(0xe0d0ff, 0x9a80d0, 0x6a50a8, 0x402a78, 0x201040),
            intArrayOf(0xffffff, 0xf0ff90, 0xd0ff40, 0x98e010, 0x509008))
        private val WISP_RECOLOR: Array<(Int) -> Int> = Array(WISP_COATS.size) { k ->
            val to = WISP_COATS[k]
            val fn: (Int) -> Int = { color -> WISP_KEYS.indexOf(color and 0xFFFFFF).let { if (it < 0) color else to[it] or (0xFF shl 24) } }
            fn
        }

        /** Une robe : ce qu'elle fait des couleurs du dessin [from] → [to] (même rang), le reste ne change pas. */
        private fun repaint(from: IntArray, to: IntArray): (Int) -> Int =
            { color -> from.indexOf(color and 0xFFFFFF).let { if (it < 0) color else to[it] or (0xFF shl 24) } }

        /** La robe [k] du dessin [look] (`gc_fox`, `gc_dog`, `dg_golden`…), ou null : la sienne. */
        fun coatRecolor(look: String, k: Int): ((Int) -> Int)? {
            if (k <= 0) return null
            return when {
                look == "gc_fox" -> FOX_PAINT.getOrNull(k)
                look == "gc_dog" -> DOG_PAINT.getOrNull(k)
                look.startsWith("dg_") -> DOG_BREEDS.indexOfFirst { "dg_" + it.key == look }.takeIf { it >= 0 }?.let { BREED_PAINT[it].getOrNull(k) }
                else -> null
            }
        }

        /**
         * Le renard (d'avant la refonte) : l'orangé de son pelage du plus clair au plus sombre (quatre), puis le crème de
         * sa gorge et du bout de sa queue (quatre). Celui du pack, cinq nuances de vrais renards (rouge sang, argenté,
         * polaire, fennec, charbon), puis six fantaisie (bleu nuit, rose, violet, menthe, feu, givre).
         */
        private val FOX_KEYS = intArrayOf(0xfc6a22, 0xc74812, 0x9c3208, 0x6b1801, 0xfff6b1, 0xd9c69a, 0xb7ac7f, 0x90856e)
        private val FOX_COATS = arrayOf(
            FOX_KEYS,
            intArrayOf(0xe0403a, 0xb02a2a, 0x801c22, 0x4e1018, 0xfff6b1, 0xd9c69a, 0xb7ac7f, 0x90856e),
            intArrayOf(0x9a9aa8, 0x6e6e7e, 0x4a4a58, 0x2a2a36, 0xe8e8f0, 0xc8c8d4, 0xa4a4b4, 0x7c7c8c),
            intArrayOf(0xf4f6fa, 0xd8dde8, 0xb4bccc, 0x8a94a8, 0xffffff, 0xf0f2f6, 0xd8dde8, 0xb4bccc),
            intArrayOf(0xf0c070, 0xd4a050, 0xb07a38, 0x7a5024, 0xfff6b1, 0xd9c69a, 0xb7ac7f, 0x90856e),
            intArrayOf(0x4a4450, 0x34303a, 0x24202a, 0x141218, 0xece6dc, 0xc8c0b4, 0xa49a8c, 0x7c7468),
            intArrayOf(0x4a8cf0, 0x2e64c8, 0x1e4296, 0x102660, 0xd8ecff, 0xb0d0f4, 0x88acd8, 0x6484b0),
            intArrayOf(0xff8ec8, 0xe0609e, 0xb04078, 0x7a2652, 0xfff0f8, 0xf8d0e4, 0xdcacc4, 0xb088a0),
            intArrayOf(0xb070f0, 0x8a48d0, 0x6430a0, 0x3e1a6a, 0xf4e8ff, 0xdcc8f4, 0xbca4dc, 0x9480b8),
            intArrayOf(0x60e0a8, 0x38b880, 0x248a5c, 0x145a3c, 0xeefff4, 0xcff0dc, 0xa8d4bc, 0x84ac98),
            intArrayOf(0xffd040, 0xff8a20, 0xd84a10, 0x8a1c08, 0xfff6b1, 0xffe070, 0xf0b040, 0xc08030),
            intArrayOf(0x70e8f0, 0x40c0d8, 0x2890a8, 0x145c70, 0xf0ffff, 0xd0f4f8, 0xa8dce4, 0x80b4c0))
        private val FOX_PAINT = Array(FOX_COATS.size) { repaint(FOX_KEYS, FOX_COATS[it]) }

        /**
         * Le chien d'origine (d'avant la refonte) : son pelage du plus clair au plus sombre (six), ses oreilles et taches
         * (trois), sa truffe. Fauve, gris bleu, crème, sable, noir, roux, chocolat, blanc, doré, rose, menthe, lilas.
         */
        private val DOG_KEYS = intArrayOf(0xd9c69a, 0xbd9d66, 0xa98454, 0x966544, 0x804932, 0x5c2d1e,
            0x645759, 0x514347, 0x2f2e30, 0x2b2520)
        private val DOG_COATS = arrayOf(
            DOG_KEYS,
            intArrayOf(0x898996, 0x767794, 0x585867, 0x616280, 0x43434f, 0x2a2c39, 0x767794, 0x585867, 0x2a2c39, 0x0f0c0b),
            intArrayOf(0xd9c69a, 0xd4c4a9, 0xb09b82, 0x8c7762, 0x7a6651, 0x4d3d2f, 0x645759, 0x514347, 0x2f2e30, 0x2b2520),
            intArrayOf(0xf0dca0, 0xe2c27e, 0xd0a862, 0xb88c4a, 0x9a7038, 0x6a4a24, 0xe2c27e, 0xc4a06a, 0x2f2e30, 0x2b2520),
            intArrayOf(0x78686b, 0x645759, 0x514347, 0x2f2e30, 0x2f2e30, 0x232220, 0x645759, 0x514347, 0x2f2e30, 0x0f0c0b),
            intArrayOf(0xf0b070, 0xd98a45, 0xc47538, 0xb0602c, 0x8f4422, 0x5f2a18, 0xa0522a, 0x7d3a1e, 0x4a2214, 0x2b2520),
            intArrayOf(0xb08a70, 0x8e6550, 0x7c5543, 0x6a4535, 0x553328, 0x3a2018, 0x4a3028, 0x3a2420, 0x241612, 0x1c1412),
            intArrayOf(0xffffff, 0xeceaf0, 0xdcd8e2, 0xccc6d4, 0xada6ba, 0x857e94, 0xc9c2d2, 0xa9a1b8, 0x6e6780, 0x2b2520),
            intArrayOf(0xf5dc8a, 0xe8c060, 0xd9ac4c, 0xc9963c, 0xa8772c, 0x7a521e, 0xc9963c, 0xa8772c, 0x6b4a1c, 0x2b2520),
            intArrayOf(0xf8d4e4, 0xeeaccb, 0xe59ac0, 0xd88ab3, 0xc2739d, 0x8f4f73, 0xca719f, 0xa85a85, 0x6e3a58, 0x2b2520),
            intArrayOf(0xd4f2e2, 0xb2e5cc, 0x99d8bb, 0x7fc9a9, 0x5a9f84, 0x3d705c, 0x5a9f84, 0x4a8670, 0x2f5a4a, 0x2b2520),
            intArrayOf(0xe2d8f6, 0xc8b8ea, 0xb6a3dd, 0xa58fcf, 0x7f6aab, 0x5a4a80, 0x7f6aab, 0x6a5794, 0x453a63, 0x2b2520))
        private val DOG_PAINT = Array(DOG_COATS.size) { repaint(DOG_KEYS, DOG_COATS[it]) }

        /** Une race du chien (Pet Dogs Pack) : [fur], les couleurs de son pelage que les robes repeignent. */
        private class DogBreed(val key: String, val fur: IntArray)
        private val DOG_BREEDS = arrayOf(
            DogBreed("golden", intArrayOf(0xb27231, 0xa46627, 0x945d25, 0x845321, 0x704518)),
            DogBreed("akita", intArrayOf(0xce9254, 0x986838)),
            DogBreed("dane", intArrayOf(0xb7bdc0, 0xa9adae, 0x6b7476, 0x626b6b, 0x494f4f)),
            DogBreed("schnauzer", intArrayOf(0x7c8094, 0x676a7c, 0x53576a, 0x515362)),
            DogBreed("bernard", intArrayOf(0xcd6a41, 0xb6603c, 0x9f5434, 0x904728, 0x7a3e25)),
            DogBreed("husky", intArrayOf(0x6d7474, 0x4a5454, 0x2a2b2b, 0x191a1a)))

        private fun luma(c: Int): Float = .299f * (c shr 16 and 255) + .587f * (c shr 8 and 255) + .114f * (c and 255)

        private fun mix(a: Int, b: Int, t: Float): Int {
            fun ch(s: Int) = ((a shr s and 255) * (1 - t) + (b shr s and 255) * t).toInt().coerceIn(0, 255) shl s
            return ch(16) or ch(8) or ch(0)
        }

        /**
         * Ce que la robe k du chien fait du pelage de chaque race : chaque ton du pelage prend la couleur de la robe qui a
         * la même clarté relative (du deuxième au cinquième ton) ; les reliefs de la race restent.
         */
        private val BREED_PAINT: Array<Array<(Int) -> Int>> = Array(DOG_BREEDS.size) { b ->
            val fur = DOG_BREEDS[b].fur
            val lum = FloatArray(fur.size) { luma(fur[it]) }
            val hi = lum.max(); val lo = lum.min()
            Array(DOG_COATS.size) { k ->
                val ramp = DOG_COATS[k]
                val to = IntArray(fur.size) { i ->
                    val pos = if (hi - lo < 1f) 2.5f else 1f + 3f * (hi - lum[i]) / (hi - lo)
                    val a = pos.toInt().coerceIn(0, 4)
                    mix(ramp[a], ramp[a + 1], pos - a)
                }
                repaint(fur, to)
            }
        }

        /** Ce que chaque robe fait des couleurs du chat gris. */
        private val CAT_RECOLOR: Array<(Int) -> Int> = Array(CAT_COATS.size) { k ->
            val c = CAT_COATS[k]
            val opaque = 0xFF shl 24
            val fn: (Int) -> Int = { color ->
                when (color and 0xFFFFFF) {
                    0x626773 -> c.main or opaque
                    0x414752 -> c.shade or opaque
                    0x868d9b -> c.light or opaque
                    0x9a877e -> c.ear or opaque
                    else -> color
                }
            }
            fn
        }
        private val PORTAL_KEYS = arrayOf("yard", "woods", "camp")
        /** Les nouveaux venus de son tri du 27/11/2026 (`tools/pixel/convertir_nouveaux_ennemis.py`), lus comme ceux de [ENEMIES_PACK]. */
        const val NEWCOMERS_PACK = "personnages/nouveaux_ennemis"
        /** L'image où porte chaque coup et qui a « touché » : ennemis de GandalfHardcore et de Mattz ensemble. */
        private val HITS = RpgFoeTables.HITS + RpgMattzTables.HITS + RpgNewFoeTables.HITS
        private val HITS2 = RpgFoeTables.HITS2 + RpgMattzTables.HITS2 + RpgNewFoeTables.HITS2
        private val HURT = RpgFoeTables.HURT + RpgMattzTables.HURT + RpgNewFoeTables.HURT
        private const val OPAQUE = 0xFF shl 24
        /**
         * Combien d'ennemis décodés [ghFoes] garde : un étage en fait passer sept (six ordinaires et son boss), il faut
         * les tenir tous pour que le boss ne soit pas redécodé à chaque combat.
         */
        private const val GH_KEPT = 8
        /** Les icônes de pièces gardées ([icons]) : un sac plein (250), l'équipement du héros, un album. */
        private const val ICONS_KEPT = 320

        /**
         * Un ennemi du style « Nouveaux dessins » : ses dessins `ge_<key>_<animation>` ; [WARRIOR] : la guerrière
         * ([bigWarrior]). [fine] = 2 : dessin deux fois plus fin que la bande (les grands). [big] : chaque pixel du
         * dessin en fait [big] × [big] sur sa couche : 3 sur la couche deux fois plus fine, une fois et demie sa taille
         * (comme la guerrière) ; 3 sur une couche quatre fois plus fine, les trois quarts (le crâne dans ses flammes,
         * le cauchemar : trop hauts pour la bande, trop petits à moitié). [alts] : d'autres dessins qui prennent sa place d'un combat à l'autre (les quatre zombies, la
         * succube debout ou en vol). [lift] : la hauteur où il vole, en pixels de la bande. [second] : le dessin qui
         * prend sa place sous la moitié de sa vie (FoeLook.second).
         */
        /** Un dessin du pack Mattz aux trois quarts, la taille de ses ordinaires (convertir_mattz.py). */
        private fun mz(name: String, lift: Int = 0) = GhCast("mz_$name", lift, fine = 4, big = 3)

        /** Combien de dessins a la place [place] du monde [world] (le garde-fou de RpgRules.drawings). */
        internal fun casts(world: Int, place: Int): Int = GH_FOES[world][place].alts.size + 1

        class GhCast(val key: String, val lift: Int = 0, val fps: Float = 10f, val fine: Int = 1, val big: Int = 1,
                     val alts: Array<GhCast> = emptyArray(), val second: GhCast? = null) {
            /** Le dessin du combat [pick] (un tirage par combat) : le sien ou l'un de ses [alts], chacun avec sa taille et son vol. */
            fun castAt(pick: Int): GhCast = if (alts.isEmpty()) this else Math.floorMod(pick, alts.size + 1).let { if (it == 0) this else alts[it - 1] }
        }

        /**
         * Les six mondes du style « Nouveaux dessins » (sa répartition du 22/11) : leurs huit places ([foe]) : quatre
         * ordinaires (équilibré, rapide, costaud, fragile), le premier boss, le second (ils se relaient), puis les deux
         * autres ordinaires ([RpgFoe.BRAWLER], [RpgFoe.SKIRMISHER]). Prairie, Forêt sombre, Crypte, Désert, Forteresse,
         * Enfers ; leurs décors restent ceux des mondes d'avant. Les boss repris de l'ancienne version (crapaud, ogre,
         * crâne de feu, nécromancien, momie géante, dragon bleu, cauchemar, démon, dragon) sont dans le même fichier.
         */
        private val GH_FOES: Array<Array<GhCast>> = arrayOf(
            // La Prairie du pack Mattz (25/11) : les ordinaires aux trois quarts (couche quatre fois plus fine), à la
            // taille des autres ; le minotaure, le cyclope et le golem aussi : à leur taille, leur tête sortait du haut
            // de la bande. Tout le reste du pack en alternance (sa demande du 25/11 au soir) : chaque place tire un de
            // ses dessins à chaque combat. Les plus grands à moitié (l'œil volant, le chevalier
            // géant), le démon (en vol), la gargouille et le cavalier sans tête aux deux tiers, le pyromancien et le magicien (petits dans le pack) à leur taille ; le chevalier, petit dans le pack, une fois et demie (comme
            // la guerrière), et son épée s'enchante sous la moitié de sa vie ; le loup-garou attend en homme.
            arrayOf(GhCast("mz_goblin", fine = 4, big = 3, alts = arrayOf(mz("kobold"), mz("dwarf"), mz("skeleton"))),
                GhCast("mz_satyr", fine = 4, big = 3, alts = arrayOf(mz("imp", lift = 8), mz("cerberus"), GhCast("mz_eye", fine = 2))),
                GhCast("mz_harpy", lift = 8, fine = 4, big = 3, alts = arrayOf(GhCast("mz_gargoyle", fine = 3, big = 2), mz("babydragon"))),
                GhCast("mz_lizard", fine = 4, big = 3, alts = arrayOf(mz("poisonskull"), mz("witch"))),
                GhCast("mz_minotaur", fine = 4, big = 3, alts = arrayOf(GhCast("mz_gryphon"),
                    GhCast("mz_knight", fine = 2, big = 3, second = GhCast("mz_knight2", fine = 2, big = 3)), mz("werewolf"))),
                GhCast("mz_cyclops", fine = 4, big = 3, alts = arrayOf(mz("golem"), GhCast("mz_hugeknight", fine = 2), mz("dragon"),
                    GhCast("mz_demon", fine = 3, big = 2))),
                GhCast("mz_centaur", fine = 4, big = 3, alts = arrayOf(GhCast("mz_horseman", fine = 3, big = 2), mz("medusa"), mz("mimic"))),
                GhCast("mz_orc", fine = 4, big = 3, alts = arrayOf(GhCast("mz_wizard"), GhCast("mz_pyro"), mz("skelmage")))),
            // La Forêt sombre accueille les monstres de l'ancienne Prairie : un dessin ou l'autre, d'un combat à l'autre.
            arrayOf(GhCast("lamia", alts = arrayOf(GhCast("slime"))), GhCast("bat", lift = 20, alts = arrayOf(GhCast("rat"))),
                GhCast("orc", alts = arrayOf(GhCast("plant"))), GhCast("pumpkin", alts = arrayOf(GhCast("mushroom"))),
                GhCast("spider", alts = arrayOf(GhCast(WARRIOR))),
                GhCast("ogre", fps = 6f, alts = arrayOf(GhCast("toad", fps = 6f, fine = 2, big = 3))),
                GhCast("plague", alts = arrayOf(GhCast("brigand"))), GhCast("mosquito", lift = 20, alts = arrayOf(GhCast("goblin")))),
            arrayOf(GhCast("skeleton"), GhCast("eye", lift = 20), GhCast("bloated"), GhCast("flies", lift = 20),
                GhCast("fireskull", fps = 8f, fine = 4, big = 3), GhCast("necro", fps = 8f),
                GhCast("zombie1", alts = arrayOf(GhCast("zombie2"), GhCast("zombie3"), GhCast("zombie4"))), GhCast("head", lift = 20)),
            arrayOf(GhCast("mummy"), GhCast("scarab"), GhCast("mimic"), GhCast("mine", lift = 10), GhCast("bigmummy", fps = 6f),
                GhCast("bluedragon", fps = 8f, fine = 2), GhCast("wingsuccubus"), GhCast("burnskull", lift = 10)),
            arrayOf(GhCast("knight"), GhCast("samurai"), GhCast("heavy"), GhCast("human"), GhCast("mounted", fine = 2),
                GhCast("nightmare", fps = 6f, fine = 4, big = 3), GhCast("human_bare"), GhCast("pale", alts = arrayOf(GhCast("pale_fly")))),
            arrayOf(GhCast("damnee"), GhCast("imp", lift = 10), GhCast("burning"), GhCast("demoneye", lift = 10),
                GhCast("demon", fps = 8f, fine = 2), GhCast("dragon", fps = 8f, fine = 2, big = 3), GhCast("twisted"),
                GhCast("succubus", alts = arrayOf(GhCast("succubus_fly")))),
            // Les nouveaux venus de son tri du 27/11 : le squelette (à sa taille), les cinq Elementals (premier boss : un
            // tiers plus grands, leur dessin est petit), le roi liche en quatre couleurs (second boss, deux fois plus fin).
            // Les places sans personne ne servent jamais (RpgRules.NEWCOMER_PLACES).
            arrayOf(GhCast("nx_skeleton"), GhCast("nx_skeleton"), GhCast("nx_skeleton"), GhCast("nx_skeleton"),
                GhCast("nx_fire", fine = 3, big = 4, alts = arrayOf(GhCast("nx_monk", fine = 3, big = 4), GhCast("nx_metal", fine = 3, big = 4),
                    GhCast("nx_water", fine = 3, big = 4), GhCast("nx_wind", fine = 3, big = 4))),
                GhCast("nx_lich_soul", fps = 8f, fine = 2, alts = arrayOf(GhCast("nx_lich_blood", fps = 8f, fine = 2),
                    GhCast("nx_lich_ember", fps = 8f, fine = 2), GhCast("nx_lich_frost", fps = 8f, fine = 2))),
                GhCast("nx_skeleton"), GhCast("nx_skeleton")))
        val PACKS = listOf("personnages/aventure_heros_et_monstres", "decors/aventure_mondes", "objets/equipement", "personnages/academie", "personnages/aventure_chevalier_zones", "personnages/heroine", "personnages/heroine_zones", "decors/village", "decors/prairie_giga", "decors/prairie_craftpix", "effets/auras", "personnages/mimic", "objets/runes", "objets/parchemin", "objets/boules", "objets/feux", "objets/elements", "objets/interface_bande",
            "personnages/chevalier", "personnages/chevalier_zones", "personnages/guerriere", "personnages/guerriere_zones")

        /** Les habits d'avant des héros ([RpgState.heroSkin]) : le dessin du pack Legacy (chevalier à cape, bretteuse), puis pour lui celui du pack FreeKnight. */
        const val SKIN_KNIGHT = 1
        const val SKIN_FREE_KNIGHT = 2
        /** Le second habit d'avant de l'héroïne : Shaia (pack « Ruin Runners » de picopico256, planches `personnages/shaia` et `shaia_zones`). */
        const val SKIN_SHAIA = 2
        /**
         * Ses dessins sont 2,4 fois plus fins que la bande (pas forcément un nombre entier) : elle y est un peu plus
         * grande que le héros (1,25 fois la taille qu'elle aurait à la finesse 3), sans être réduite.
         */
        const val SHAIA_GRAIN = 2.4f
        /** Ses quatre coups classiques, puis ses coups spéciaux. */
        val SHAIA_SLASHES = arrayOf("shaia_slash", "shaia_slash2", "shaia_slash3", "shaia_slash4")
        val SHAIA_SPECIALS = arrayOf("shaia_sp_knee", "shaia_sp_kick", "shaia_sp_low", "shaia_sp_low2", "shaia_sp_jump",
            "shaia_sp_circle", "shaia_sp_dash", "shaia_sp_rising")
        /** Ce qui colore chaque zone de Shaia (`personnages/shaia_zones.txt`, lettres a à f). */
        private val SHAIA_SLOTS = arrayOf(RpgSlot.HELMET, RpgSlot.ARMOR, RpgSlot.GLOVES, RpgSlot.BOOTS, RpgSlot.SHIELD, RpgSlot.WEAPON)
        private const val SH_HAIR = 0
        private const val SH_BLADE = 5
        /** La zone g de `personnages/shaia_zones.txt` : les effets peints du pack (le tourbillon), teints comme l'arme. */
        private const val SH_EFFECT = 6
        /** Sous cette saturation, le casque est gris : les cheveux de Shaia ne changent pas. */
        private const val SH_GREY = .2f
        /** La valeur du ton moyen de chaque zone dans le dessin : un ton plus clair ou plus sombre le reste dans la tenue. */
        private val SH_REF = floatArrayOf(.85f, .69f, .4f, .4f, .35f, .8f)

        /** Shaia, première des habits aux dessins intacts ; ses teintes restent les siennes ([shaia]). */
        val SHAIA = ZonedHero("shaia", "shaia", SHAIA_GRAIN, SHAIA_SLASHES, SHAIA_SPECIALS, guard = "shaia_guard",
            rise = "shaia_rise", charms = arrayOf("shaia_charm"), hits = intArrayOf(0, 1), hair = true)
        /** Le bandit lourd (pack « Bandits » de Sven Thole) : à la taille de la bande, il y est posé tel quel. */
        val BANDIT = ZonedHero("bandit", "bandit", 1f, arrayOf("bandit_slash"), guard = "bandit_guard", rise = "bandit_rise")
        /** Hero Knight (Sven Thole) : trois coups, la parade au bouclier. */
        val HERO_KNIGHT = ZonedHero("hknight", "hero_knight", 1f, arrayOf("hknight_slash", "hknight_slash2", "hknight_slash3"),
            guard = "hknight_guard", hits = intArrayOf(0, 1), hair = true)
        /**
         * La chevalière (« Knight player » de Jump_Button) : quatre coups, le coup de bouclier et la charge en spéciales,
         * et dans sa fiche elle lève l'épée, boit une potion ou fête sa victoire.
         */
        val KNIGHT_GIRL = ZonedHero("kgirl", "chevaliere", 1.2f, arrayOf("kgirl_slash", "kgirl_slash2", "kgirl_slash3", "kgirl_slash4"),
            arrayOf("kgirl_sp_bash", "kgirl_sp_dash"), guard = "kgirl_guard", rise = "kgirl_rise",
            charms = arrayOf("kgirl_charm", "kgirl_charm2", "kgirl_charm3"), hits = intArrayOf(0, 1), hair = true)

        /**
         * Le chevalier d'acier (pack « knight-character-sprites » de craftpix, peint trois fois : un seul suffit) : ses
         * coups lisibles, l'estoc et le coup en courant, le coup sauté en spéciale. Son bouclier est du même métal que
         * son armure : il en prend la couleur.
         */
        val KNIGHT_PACK = ZonedHero("kpack", "chevalier_acier", 1.25f, arrayOf("kpack_slash", "kpack_slash2"),
            arrayOf("kpack_sp_jump"), guard = "kpack_guard", hits = intArrayOf(0, 1))

        /** Les habits nouveaux de chacun ([RpgState.heroSkin]), après ses habits d'avant. */
        const val SKIN_BANDIT = 3
        const val SKIN_HERO_KNIGHT = 4
        const val SKIN_KNIGHT_PACK = 5
        const val SKIN_KNIGHT_GIRL = 3
        /** Par héros (lui, elle), l'habit aux dessins intacts de chaque numéro d'habit ; null : en pièces ou habit d'avant. */
        val FINE_SKINS: Array<Array<ZonedHero?>> = arrayOf(
            arrayOf(null, null, null, BANDIT, HERO_KNIGHT, KNIGHT_PACK),
            arrayOf(null, null, SHAIA, KNIGHT_GIRL))
        fun fineOf(who: Int, skin: Int): ZonedHero? = FINE_SKINS.getOrNull(who)?.getOrNull(skin)
        /** Ce qui colore les zones a à f d'un habit aux dessins intacts ; puis g, l'effet (l'arme), et h, l'étoffe (l'armure). */
        private val ZONED_SLOTS = SHAIA_SLOTS
        private const val ZONE_EFFECT = 6
        private const val ZONE_CLOTH = 7
        /** La guerrière, premier boss de la Prairie : ses dessins sont `warrior_*` ([warrior]). */
        const val WARRIOR = "warrior"
        /** Les zones de `personnages/guerriere_zones.txt` que ses tenues repeignent (a = 1 : cheveux… k = 11 : épée au dos). */
        private const val W_ARMOR = 4
        private const val W_LEGS = 5
        private const val W_HANDS = 6
        private const val W_SKIRT = 7
        private const val W_TRIM = 8
        private const val W_BLADE = 9
        private const val W_BACK = 11
        /** Les tons du dessin dans chacune, du plus sombre au plus clair. */
        private val W_ARMOR_TONES = tones(0x2c2c2c, 0x3f4b4e, 0x7e8e93)
        private val W_LEGS_TONES = tones(0x3f4b4e, 0x7e8e93)
        private val W_HANDS_TONES = tones(0x120022)
        private val W_SKIRT_TONES = tones(0x120022, 0x320632, 0x560b28)
        private val W_TRIM_TONES = tones(0xb05f28, 0xf2bf57, 0xfbffe2)
        private val W_BLADE_TONES = tones(0x176f72, 0x8173a8, 0xc3cbdb, 0xfcfcfc)
        /** L'épée rangée : le pommeau sombre, la fusée dorée et le bout de lame, mêlés. */
        private val W_BACK_TONES = tones(0x2c2c2c, 0xb05f28, 0x8173a8, 0xf2bf57, 0xc3cbdb, 0xfcfcfc)

        private fun tones(vararg rgb: Int): IntArray = IntArray(rgb.size) { rgb[it] or (0xFF shl 24) }

        /** Les matières de ses tenues : armures (trois tons), tissus de la jupe (trois), dorures (trois), lames (quatre). */
        private val STEEL_PLATE = PxMaterial(PxRamps.SLATE, 0, 1, 3)
        private val DARK_IRON = PxMaterial(PxRamps.INK, 1, 3, 5)
        private val BLUE_STEEL = PxMaterial(PxRamps.NAVY, 0, 1, 3)
        private val LEATHER_ARMOR = PxMaterial(PxRamps.TAN, 0, 1, 2)
        private val BRONZE = PxMaterial(PxRamps.AMBER, 0, 2, 3)
        private val SILVER_PLATE = PxMaterial(PxRamps.SLATE, 1, 3, 5)
        private val JADE_SCALE = PxMaterial(PxRamps.GREEN, 0, 1, 3)
        private val WINE = PxMaterial(PxRamps.RED, 0, 1, 2)
        private val CRIMSON = PxMaterial(PxRamps.RED, 1, 2, 3)
        private val NAVY_CLOTH = PxMaterial(PxRamps.NAVY, 0, 1, 2)
        private val FOREST = PxMaterial(PxRamps.GREEN, 0, 1, 2)
        private val ROYAL = PxMaterial(PxRamps.VIOLET, 0, 1, 2)
        private val BLACK_CLOTH = PxMaterial(PxRamps.INK, 0, 2, 4)
        private val BROWN_CLOTH = PxMaterial(PxRamps.TAN, 0, 1, 2)
        private val GOLD_TRIM = PxMaterial(PxRamps.AMBER, 2, 4, 5)
        private val SILVER_TRIM = PxMaterial(PxRamps.SILVER, 1, 3, 5)
        private val COPPER_TRIM = PxMaterial(PxRamps.COPPER, 1, 3, 5)
        private val STEEL_BLADE = PxMaterial(PxRamps.STEEL, 1, 2, 4, 5)
        private val ICE_BLADE = PxMaterial(PxRamps.ICE, 1, 3, 4, 5)
        private val FIRE_BLADE = PxMaterial(PxRamps.FIRE, 1, 2, 4, 5)
        private val BLOOD_BLADE = PxMaterial(PxRamps.RED, 2, 3, 4, 5)
        private val JADE_BLADE = PxMaterial(PxRamps.JADE, 1, 2, 3, 4)
        private val ARCANE_BLADE = PxMaterial(PxRamps.ARCANE, 1, 2, 4, 5)
        private val GOLD_BLADE = PxMaterial(PxRamps.AMBER, 2, 3, 4, 5)

        /** Ses tenues, en plus de celle du dessin (la tenue 0) : chacune assortie, toutes tirées des mêmes palettes. */
        private val DRESSES = arrayOf(
            WarriorDress(BLUE_STEEL, NAVY_CLOTH, SILVER_TRIM, ICE_BLADE),      // givre
            WarriorDress(DARK_IRON, CRIMSON, GOLD_TRIM, FIRE_BLADE),           // braise
            WarriorDress(LEATHER_ARMOR, FOREST, COPPER_TRIM, JADE_BLADE),            // rôdeuse
            WarriorDress(SILVER_PLATE, ROYAL, SILVER_TRIM, ARCANE_BLADE),      // arcane
            WarriorDress(BRONZE, BROWN_CLOTH, GOLD_TRIM, GOLD_BLADE),          // sable
            WarriorDress(DARK_IRON, BLACK_CLOTH, SILVER_TRIM, BLOOD_BLADE),    // nuit
            WarriorDress(SILVER_PLATE, CRIMSON, GOLD_TRIM, STEEL_BLADE),       // paladine
            WarriorDress(JADE_SCALE, BLACK_CLOTH, GOLD_TRIM, JADE_BLADE),      // jade
            WarriorDress(STEEL_PLATE, NAVY_CLOTH, COPPER_TRIM, BLOOD_BLADE),   // sentinelle
            WarriorDress(LEATHER_ARMOR, WINE, GOLD_TRIM, ICE_BLADE))                 // mercenaire

        /** La tenue de son prochain combat : une autre que [previous], tirée par [roll] (un nombre au hasard). */
        fun nextDress(previous: Int, roll: Int): Int {
            val n = DRESSES.size + 1
            return (previous + 1 + Math.floorMod(roll, n - 1)) % n
        }

        /** Les zones du second habit du héros (`personnages/chevalier_zones.txt`, lettres a à h) et la pièce qui colore chacune ; la ceinture ne change pas. */
        private val FK_SLOTS = arrayOf(RpgSlot.HELMET, RpgSlot.ARMOR, RpgSlot.GLOVES, RpgSlot.BOOTS, RpgSlot.WEAPON, RpgSlot.ARMOR, null, RpgSlot.ARMOR)
        private const val FK_HELM = 0
        private const val FK_ARMOR = 1
        private const val FK_GLOVES = 2
        private const val FK_BOOTS = 3
        private const val FK_BLADE = 4
        private const val FK_SCARF = 5
        private const val FK_LEGS = 7
        /** Le cimier (lettre i, et j pour son ombre) : après les zones teintes. */
        private const val FK_CREST = 8
        /** Un cimier : au moins tant de pour cent de l'icône en pixels vifs, au plus tant pour sa famille de teinte, et leur milieu dans cette part haute de l'icône. */
        private const val CREST_MIN = 5
        private const val CREST_MAX = 45
        private const val CREST_HIGH = .5f
        /** Dans `personnages/chevalier.txt` : l'acier, son reflet, son ombre, le noir ; les trois tons du cuir ; l'éclat de la lame. */
        private const val FK_STEEL = 0xFF868273.toInt()
        private const val FK_LIGHT = 0xFFC7C7B0.toInt()
        private const val FK_SHADE = 0xFF3A3836.toInt()
        private const val FK_BLACK = 0xFF1A0E13.toInt()
        private const val FK_HIDE_LIGHT = 0xFF9F803F.toInt()
        private const val FK_HIDE = 0xFF69552A.toInt()
        private const val FK_GLINT = 0xFFE6E6D4.toInt()
        /** La hauteur de la coiffe du héros : tant de rangées de cheveux au-dessus de son visage. */
        private const val HAIR_ROWS = 3
        /** Les zones de l'héroïne (`personnages/heroine_zones.txt`, lettres a à f) et la pièce qui colore chacune : l'armure fait la tunique, puis le corps. */
        private val HER_SLOTS = arrayOf(RpgSlot.HELMET, RpgSlot.ARMOR, RpgSlot.GLOVES, RpgSlot.BOOTS, RpgSlot.WEAPON, RpgSlot.ARMOR)
        /** L'épaulière du héros : de combien elle descend, combien de rangées elle perd, à quelle distance de la tête on la cherche. */
        private const val PAULDRON_DOWN = 2
        private const val PAULDRON_CUT = 1
        private const val PAULDRON_NEAR = 16
        /** La petite épaulière, de l'autre côté du visage : à quelle distance de la tête on la cherche. */
        private const val SMALL_PAULDRON_NEAR = 12
        /** Dans `personnages/aventure_heros_et_monstres.txt`, l'or clair et l'or sombre de l'armure du chevalier, et le rouge vif de sa cape. */
        private const val GOLD = 0xFFFFCB68.toInt()
        private const val SHADE = 0xFFA96C25.toInt()
        private const val TRIM = 0xFFCB0D3F.toInt()
        /** Le ton clair de ses cheveux. */
        private const val HAIR_LIGHT = 0xFFF5D8B9.toInt()
        /** La longueur au-dessous de laquelle une tache d'or n'est pas l'épée (elle est cachée, ou vue de bout). */
        private const val SWORD_MIN = 10
        private const val HAIR_DARK = 0xFFA79685.toInt()
        /** Le ton sombre de sa cape. */
        private const val CAPE_DARK = 0xFF6E1138.toInt()
        private const val CAPE_DEEP = 0xFF6D1037.toInt()
        /** L'œil du héros. */
        private const val EYE = 0xFF3D8BFF.toInt()
        /** Le corps du chevalier : son noir, et les deux violets de ses reflets (manche, pantalon). */
        private const val BODY_DARK = 0xFF181220.toInt()
        private const val BODY_MID = 0xFF513D5F.toInt()
        private const val BODY_LIGHT = 0xFF896492.toInt()
        /** Les cinq couleurs du cuir et de l'or du chevalier : or clair, or sombre, brun, et les deux bruns foncés. */
        private val LEATHER = intArrayOf(0xFFFFCB68.toInt(), 0xFFA96C25.toInt(), 0xFF854024.toInt(), 0xFF591F1C.toInt(), 0xFF5B201D.toInt())
        /** La part de lumière de chacune, quand un gant ou une botte prend la couleur de sa pièce. */
        private val WEAR_TONES = floatArrayOf(1f, .74f, .58f, .42f, .42f)
        /** En course, l'écart gardé entre l'épaulière et le visage. */
        private const val PAULDRON_BACK = 5
        /** Dans `personnages/aventure_heros_et_monstres.txt`, les deux tons des cheveux du chevalier et les deux de sa peau. */
        private val HAIR = setOf(0xFFF5D8B9.toInt(), 0xFFA79685.toInt())
        private val SKIN = setOf(0xFFCD9152.toInt(), 0xFFFFC88D.toInt())
        private val NEAR_X = intArrayOf(1, -1, 0, 0)
        private val NEAR_Y = intArrayOf(0, 0, 1, -1)

        /** Les trois tons de chaque aura (sombre, franc, clair), dans l'ordre de RpgAura : aucune, rouge braise, bleue, dorée. */
        val AURA = intArrayOf(0, 0, 0,
            0xFFB3261E.toInt(), 0xFFFF5A2A.toInt(), 0xFFFFC27A.toInt(),
            0xFF1F4FC4.toInt(), 0xFF3F9BFF.toInt(), 0xFFBFE6FF.toInt(),
            0xFFC47A10.toInt(), 0xFFFFC62E.toInt(), 0xFFFFF6B8.toInt())
        /** La flamme de `effets/auras.txt` autour des coffres de la boutique ([flame]). */
        private const val FLAME = "aura_flame"
        /** Dans `effets/auras.txt`, les couleurs repères du sombre, du franc et du clair de la flamme. */
        private val FLAME_MARKS = intArrayOf(0xFF800000.toInt(), 0xFFFF0000.toInt(), 0xFFFFFF00.toInt())

        const val NONE = 0
        const val SNOW = 1
        const val EMBERS = 2
        const val MIST = 3
        /** La forêt des critters : des lucioles qui éclairent autour d'elles, une brume bleue au ras du sol. */
        const val FIREFLIES = 4

        /**
         * Un zombie de `personnages/zombies.txt` (dessins `z_<name>_<animation>`, faits par tools/rpg/convertir_zombies.py) :
         * ses coups et, pour chacun, l'image où il porte ; ses morts ; s'il a une course, un second repos, un repos ;
         * [fine] : la finesse de sa couche, celle que l'outil a donnée à son dessin (2 à 4 : la planche d'origine est
         * gardée intacte quand une finesse tombe à peu près juste, sa demande du 30/11/2026 « plus de détails »).
         * Le pack a aussi `z_belly_turn` et `z_belly_human` (l'homme qui devient zombie), que rien ne joue encore.
         */
        class ZombieCast(val name: String, val attacks: Array<String>, val hits: IntArray, val deaths: Array<String>,
                         val run: Boolean = false, val idle2: Boolean = false, val idle: Boolean = true,
                         val fine: Int = ZOMBIE_FINE)

        private val ONE = arrayOf("attack")
        private val TWO = arrayOf("attack", "attack2")
        private val BURN = arrayOf("burn")
        private val FALL = arrayOf("death")
        private val BOTH = arrayOf("death", "burn")

        /** Les zombies d'un étage de zombies, du plus petit au plus gros, et leur chef. Les finesses sont celles de tools/rpg/convertir_zombies.py. */
        private val ZOMBIES = arrayOf(
            ZombieCast("mouse", ONE, intArrayOf(5), FALL, fine = 4),
            ZombieCast("dog", ONE, intArrayOf(4), BOTH, run = true, idle = false, fine = 3),
            ZombieCast("grey", ONE, intArrayOf(5), BOTH),
            ZombieCast("spider", ONE, intArrayOf(3), BURN),
            // Il crache ; sa seconde mort est l'explosion de ses champignons.
            ZombieCast("mushroom", ONE, intArrayOf(8), arrayOf("burn", "boom")),
            ZombieCast("purple", ONE, intArrayOf(3), BURN),
            ZombieCast("warrior", ONE, intArrayOf(7), FALL),
            // Un coup de griffe, puis un sort.
            ZombieCast("redhair", arrayOf("attack", "cast"), intArrayOf(5, 5), FALL, fine = 4),
            ZombieCast("hooded", ONE, intArrayOf(4), BURN),
            ZombieCast("twohead", TWO, intArrayOf(8, 4), BURN, idle2 = true),
            ZombieCast("belly", ONE, intArrayOf(8), BOTH),
            ZombieCast("big", TWO, intArrayOf(5, 4), BURN),
            ZombieCast("fat", ONE, intArrayOf(6), BURN))
        private val ZOMBIE_CHIEF = ZombieCast("hammer", ONE, intArrayOf(5), FALL, fine = 3)

        /** Un critter de `personnages/foozle.txt` (`fz_<key>_<animation>`) : sa marche (sa course, pour la plupart) et ses coups, qui alternent. */
        class CritterCast(val key: String, val walk: String, val attacks: Array<String>)

        /** Les douze critters d'un étage des critters, du plus petit au plus gros, et leur chef. */
        private val CRITTERS = arrayOf(
            CritterCast("souris", "run", arrayOf("attack", "attack3", "heavy")),
            CritterCast("triton", "run", ONE), CritterCast("ratcher", "run", ONE), CritterCast("garde", "run", ONE),
            CritterCast("elite", "run", ONE), CritterCast("grognard", "run", ONE),
            CritterCast("potions", "run", TWO), CritterCast("belette", "run", ONE),
            CritterCast("chef", "run", arrayOf("attack", "attack3")), CritterCast("commandant", "run", TWO),
            CritterCast("gardien", "walk", ONE), CritterCast("poissonchat", "run", TWO))
        private val CRITTER_CHIEF = CritterCast("roitortue", "walk", arrayOf("attack", "attack2", "attack3"))
        private const val CRITTER_IDLE_FPS = 8f

        /** Un monstre de la horde (`personnages/horde.txt`, `hd_<key>_<animation>`) ; [small] : un squelette, dessiné deux fois plus petit, qui a aussi un « touché ». */
        class HordeCast(val key: String, val small: Boolean = false)

        /** Les dix monstres d'un étage de la horde, du plus petit au plus gros, et leur chef. */
        private val HORDE = arrayOf(
            HordeCast("squelette", true), HordeCast("archer_os", true), HordeCast("squelette_arme", true),
            HordeCast("gob_archer"), HordeCast("gob_guerrier"), HordeCast("gob_chaman"), HordeCast("gob_berserker"),
            HordeCast("lezard"), HordeCast("sanglier"), HordeCast("ravageur"))
        private val HORDE_CHIEF = HordeCast("warg")
        private const val HORDE_IDLE_FPS = 9f
        const val ZOMBIE_FINE = 2
        private const val ZOMBIE_IDLE_FPS = 7f

        private fun shift(h: Float = 0f, s: Float = 1f, v: Float = 1f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] += h; it[1] *= s; it[2] *= v } }

        /**
         * La cire d'une bougie (ses rouges francs) dans une autre couleur. La flamme a les mêmes rouges : c'est le
         * dessin `<bougie>_zones` qui la met à part, elle et la mèche ne changent pas ([prop]).
         */
        private fun wax(h: Float, s: Float = 1f, v: Float = 1f): (Int) -> Int = PxColor.only(.98f, .08f, .35f, h, s, v)
        private val WAX_BLUE = wax(.6f); private val WAX_GREEN = wax(.36f, 1f, .95f)
        private val WAX_VIOLET = wax(.78f); private val WAX_CREAM = wax(.12f, .3f, 1.5f)

        /** Tout dans une seule teinte : les ombres et les lumières du dessin restent. */
        private fun paint(h: Float, s: Float = 1f, v: Float = 1f, add: Float = 0f): (Int) -> Int =
            { color -> PxColor.hsv(color) { it[0] = h; it[1] *= s; it[2] = it[2] * v + add } }

        private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

        /** De combien une touffe, une barrière et un buisson du premier plan dépassent sous le bas de l'image (leur pied est caché). */
        private const val TUFT = -3
        private const val FENCE = -4
        private const val BUSH = -8

        /** Un élément du tout premier plan, au bas de l'image : il défile avec le chemin, devant lui. */
        private fun front(names: Array<String>, period: Int, at: IntArray, lift: Int, layer: Int, tint: ((Int) -> Int)? = null, key: String = "") =
            Prop(names, period, at, 1f, layer, 40, lift = lift, tint = tint, key = key)

        /** Des barrières de plusieurs longueurs : pour chaque paire (abscisse, nombre de pans), les pans mis bout à bout. */
        private fun fences(vararg runs: Int): IntArray = ArrayList<Int>().also {
            var i = 0
            while (i < runs.size) { for (k in 0 until runs[i + 1]) it += runs[i] + k * 16; i += 2 }
        }.toIntArray()

        /** Les mondes, dans l'ordre de RpgWorld : Prairie, Forêt, Grotte, Désert, Glace, Volcan. */
        val WORLDS = arrayOf(
            WorldLook(
                // Le ciel uni, ses nuages blancs qui dérivent d'eux-mêmes en plus de défiler, derrière les collines
                // (28/11/2026, à la place des nuages peints dans le fond : `tools/rpg/convertir_prairie_craftpix.py`).
                arrayOf(Layer("w0_sky", .04f), Layer("w0_clouds", .03f, 1.2f, grain = 2, rest = 4), Layer("w0_hills", .04f),
                    Layer("w0_forest", .18f), Layer("w0_path", 1f)),
                // Du plus loin au plus près : un village à la place de la forêt du fond, de loin en loin
                // (ils défilent avec elle) ; des montgolfières qui se soulèvent à peine, plus loin que les arbres ; puis les
                // arbres, les pins et le feu de camp ; enfin des buissons et des barrières devant l'herbe.
                arrayOf(
                    // Un seul à la fois : l'écart entre deux villages dépasse la plus large des bandes (environ dix étages de marche).
                    Prop(arrayOf("w0_village"), 2000, intArrayOf(170), .18f, 4, 150, lift = 21, grain = 2),
                    // Les sept montgolfières, une par une, chacune à son rythme (25/11/2026, à la place des maisons), sur une
                    // couche deux fois plus fine. Assez haut (26/11) pour que le panier, au plus bas de son animation, reste
                    // au-dessus de l'herbe du chemin (pleine sur 23 pixels) ; au plus haut, le ballon touche le haut de la
                    // bande de la tablette (76 pixels).
                    Prop(Array(7) { "w0_balloon_${it + 1}" }, 3500, intArrayOf(400, 900, 1400, 1900, 2400, 2900, 3400), .35f, 4, 150,
                        fps = 7f, lift = 29, grain = 2),
                    // Le bouleau et le sapin du pack craftpix (28/11/2026, à la place de l'arbre rond et du petit pin), intacts
                    // sur une couche trois fois plus fine que la bande.
                    Prop(arrayOf("w0_birch"), 740, intArrayOf(250, 580), .6f, 4, 150, grain = 3),
                    Prop(arrayOf("w0_fir"), 1480, intArrayOf(1160, 400), .6f, 4, 150, lift = 8, grain = 3),
                    // Les gros buissons ne sont plus sur le chemin : ils reculent dans le décor, au pied des arbres.
                    Prop(arrayOf("prop_bush", "prop_bushflower"), 740, intArrayOf(60, 420), .6f, 4, 150),
                    // Le feu de camp : sur le même plan que les arbres (même vitesse, il ne glisse donc pas par rapport à eux),
                    // dans une clairière loin des buissons (arbres en 250, 580, 990, 1320 ; pins en 400, 1160 ; buissons en 60,
                    // 420, 800, 1160), dessiné après eux et un peu plus haut : vu d'un peu au-dessus, sa tache de cendres se voit.
                    // Ses flammes sont celles du pack de devkidd sur nos bûches (`objets/feux`). La nuit, il éclaire jusqu'au
                    // chemin, au héros et aux monstres à portée (28/11/2026) : sa lumière porte loin en profondeur.
                    Prop(arrayOf("camp_fire"), 1480, intArrayOf(680), .6f, 4, 150, fps = 10f, lift = 18, light = CAMP_FIRE_LIGHT, deep = 300),
                    // Tout devant, au bas de l'image (plus rien n'est posé sur le chemin) : des touffes, des bouts de
                    // barrière d'un, trois ou cinq pans, un buisson de loin en loin.
                    front(arrayOf("prop_tuft"), 1310, intArrayOf(40, 300, 372, 720, 1010, 1180), TUFT, 5),
                    front(arrayOf("prop_fence"), 1900, fences(500, 3, 1150, 5, 1700, 1), FENCE, 5),
                    front(arrayOf("prop_bushflower", "prop_bush"), 2300, intArrayOf(860, 2000), BUSH, 5)),
                cycle = true),
            WorldLook(
                arrayOf(Layer("w1_back", .12f), Layer("w1_middle", .35f), Layer("w1_front", 1f)),
                // Le sous-bois, tout devant : fougères sombres, buissons, une vieille barrière.
                arrayOf(front(arrayOf("prop_tuft"), 1100, intArrayOf(60, 410, 470, 800), TUFT, 3, shift(.08f, .8f, .55f), "f"),
                    front(arrayOf("prop_bush", "prop_bushflower"), 1700, intArrayOf(250, 1200), BUSH, 3, shift(.08f, .8f, .5f), "f"),
                    front(arrayOf("prop_fence"), 2100, fences(900, 4, 1800, 2), FENCE, 3, shift(0f, .7f, .5f), "f"),
                    // Un feu de camp aux flammes vertes, de loin en loin (`objets/feux`).
                    Prop(arrayOf("camp_fire_green"), 1900, intArrayOf(650), 1f, 4, 40, fps = 10f, lift = -9, light = 40, lightColor = rgb(120, 255, 150))),
                dusk = .3f),
            WorldLook(
                arrayOf(Layer("w2_back", .1f), Layer("w2_arch", .22f), Layer("w2_walls", .4f), Layer("w2_floor", 1f)),
                // Les cristaux luisent de leur couleur quand la grotte s'assombrit.
                arrayOf(Prop(arrayOf("w2_crystal1", "w2_crystal2"), 1140, intArrayOf(60, 440, 820), 1f, 4, 40, light = 22, lightColor = rgb(255, 110, 120)),
                    // Les mêmes cristaux en bleu et en vert, entre les rouges.
                    Prop(arrayOf("w2_crystal2", "w2_crystal1"), 1140, intArrayOf(250, 1010), 1f, 4, 40, tint = shift(.58f), key = "blue",
                        light = 22, lightColor = rgb(110, 170, 255)),
                    Prop(arrayOf("w2_crystal1"), 1140, intArrayOf(630), 1f, 4, 40, tint = shift(.38f, .9f, .9f), key = "green",
                        light = 22, lightColor = rgb(120, 255, 150)),
                    // Des bougies de toutes les couleurs, posées au sol : elles éclairent autour d'elles.
                    Prop(arrayOf("prop_candle"), 880, intArrayOf(150, 330, 520, 640, 790), 1f, 4, 20, grain = 2, fps = 7f, lift = 10, glow = rgb(255, 170, 60),
                        key = "wax", tints = arrayOf(null, WAX_BLUE, WAX_GREEN, WAX_VIOLET, WAX_CREAM), light = 26, lightColor = PxLight.CANDLE),
                    // Un feu de camp aux flammes bleues, entre deux bougies (`objets/feux`).
                    Prop(arrayOf("camp_fire_blue"), 2280, intArrayOf(1100), 1f, 4, 40, fps = 10f, lift = 8, light = 40, lightColor = rgb(110, 170, 255))),
                dusk = .6f),
            WorldLook(
                arrayOf(Layer("w3_back", 0f), Layer("w3_clouds", .03f, 2f), Layer("w3_far", .08f), Layer("w3_canyon", .2f), Layer("w3_front", .6f)),
                // Devant le chemin : des herbes sèches, une barrière blanchie par le soleil.
                arrayOf(front(arrayOf("prop_tuft"), 1250, intArrayOf(90, 330, 760, 820, 1100), TUFT, 6, paint(.1f, .9f, 1.1f), "d"),
                    front(arrayOf("prop_fence"), 2000, fences(450, 2, 1300, 4), FENCE, 6, shift(0f, .5f, 1.15f), "d")),
                path = intArrayOf(rgb(214, 150, 96), rgb(150, 86, 70), rgb(244, 196, 130))),
            WorldLook(
                arrayOf(Layer("w4_back", 0f), Layer("w4_far", .05f), Layer("w4_mid", .1f), Layer("w4_firs", .3f), Layer("w4_near", .6f)),
                // Devant le chemin : des herbes givrées, une barrière grise de froid, un buisson sous la neige.
                arrayOf(front(arrayOf("prop_tuft"), 1200, intArrayOf(70, 380, 440, 900), TUFT, 6, paint(.58f, .35f, 1.5f), "i"),
                    front(arrayOf("prop_fence"), 2200, fences(600, 5, 1500, 1, 1900, 3), FENCE, 6, paint(.6f, .35f, .8f), "i"),
                    front(arrayOf("prop_bush"), 1900, intArrayOf(1050), BUSH, 6, paint(.58f, .25f, 1.6f, .1f), "i")),
                path = intArrayOf(rgb(214, 228, 244), rgb(150, 176, 214), rgb(244, 248, 255)), weather = SNOW),
            WorldLook(
                arrayOf(Layer("w5_back", .15f), Layer("w5_rocks", .45f), Layer("w5_lava", .8f, 6f)),
                // Devant le chemin : des herbes calcinées, une barrière brûlée, de petits feux.
                arrayOf(front(arrayOf("prop_tuft"), 1150, intArrayOf(50, 300, 700, 760), TUFT, 4, paint(.02f, .8f, .5f), "v"),
                    front(arrayOf("prop_fence"), 2100, fences(520, 3, 1600, 2), FENCE, 4, paint(.03f, .5f, .35f), "v"),
                    Prop(arrayOf("camp_fire"), 1700, intArrayOf(980, 1420), 1f, 4, 40, fps = 10f, lift = -9, light = 40)),
                path = intArrayOf(rgb(58, 34, 48), rgb(30, 18, 30), rgb(120, 60, 50)), weather = EMBERS, dusk = .3f),
        )

        /**
         * La pénombre de chaque décor à débloquer, d'après ses planches, de 0 (plein jour : la lanterne ne se voit pas)
         * à 1 (nuit noire). Elle assombrit tout le décor et les personnages (un bleu devient bleu nuit) ; la lanterne leur
         * rend leur clarté autour d'elle. Les décors absents sont en plein jour.
         */
        private val SKIN_DUSK = mapOf(
            "cabaret" to .5f, "cour_succubes" to .7f, "foret_sombre" to .8f, "foret_brume" to .35f, "sous_bois" to .4f,
            "vieux_chateau" to .7f, "chateau_gothique" to .85f, "foret_hantee" to .85f, "fonds_marins" to .5f,
            "campement" to .1f, "col_rocheux" to .25f, "epaves" to .6f, "montagne_couchant" to .35f,
            "montagnes_violettes" to .45f, "chaudron" to .3f, "trone_lilith" to .7f, "ville_neon" to .55f, "caveau" to .7f, "foret_critters" to .72f)

        /** La pénombre du décor [look], de 0 (plein jour) à 1 (nuit noire). */
        fun dusk(look: WorldLook): Float = look.skin?.let { SKIN_DUSK[it] } ?: look.dusk

        /** Une lumière dans un dessin du décor : sa flamme en ([x], [y]) du dessin, jusqu'à [radius] pixels de la bande, de la couleur [color]. */
        class Glow(val x: Int, val y: Int, val radius: Int, val color: Int)

        /**
         * Le ciel vivant d'un décor à débloquer (29/11/2026, le grand chêne d'abord ; les autres au cas par cas, sur sa
         * demande) : [clouds] ses nuages calculés ([com.Atom2Universe.app.games.pixel.PxClouds]), posés juste après sa
         * bande [after] (0 : le ciel) ; [cycle] sa journée comme la Prairie (soir, nuit, aube), avec, si son ciel est une
         * couche fine, étoiles, lune et étoiles filantes ([RpgNightSky]) ; [moon] (un décor sans journée, toujours de
         * nuit ou de crépuscule, au ciel en couche fine) : la lune du grand chêne seule, qui fait sa course sur toute la
         * journée du jeu, avec ses phases.
         * Brancher un décor : une ligne dans [LIVE_SKIES] ; s'il a des nuages peints, ne plus poser leur couche (outil
         * des décors, `RETOUCHES[clé]["skip"]` dans tools/pixel/decors_fonds.py) puis relancer l'outil.
         */
        class LiveSky(val clouds: Boolean = true, val cycle: Boolean = true, val after: Int = 0, val moon: Boolean = false)

        /** Les montagnes calculées d'un décor ([MOUNTAINS]) : elles prennent la place de sa bande [replaces], plan après plan (vitesse, plan). */
        class Mountains(val replaces: Int, val planes: List<Pair<Float, PxMountains.Plane>>)

        /**
         * Les décors dont la montagne peinte, unique, revenait trop vite (29/11/2026, sa demande sur la Montagne verte :
         * « ça se répète très vite et en miroir ») : une chaîne lointaine bleutée, puis les montagnes vertes à roche et
         * forêts, calculées sans fin. Finesse 4, celle des fonds peints (sa demande : plus fin) ; 88 lignes du jeu, comme les fonds ; le pied passe sous le pré du pack.
         * 01/12/2026 : la Montagne verte passe aux montagnes de sable enneigées ([HILLS], plus légères), qui l'emportent ;
         * ces réglages restent le temps qu'il compare, puis partent s'il garde le sable.
         */
        val MOUNTAINS = mapOf(
            "montagne_verte" to Mountains(1, listOf(
                .012f to PxMountains.Plane(13, 4, 176, 120, 800.0, 1400.0, 500.0, 20.0, 60.0, 140.0, 120.0, 260.0, 160.0,
                    pal = intArrayOf(0xFFB4D6E4.toInt(), 0xFFA0C6DC.toInt(), 0xFF8DB6D2.toInt(), 0xFF7EA8C8.toInt()),
                    spurs = .5, grit = 0.0, light = doubleArrayOf(.78, .58, .3)),
                .03f to PxMountains.Plane(7, 4, 176, 120, 250.0, 650.0, 450.0, 28.0, 36.0, 124.0, 90.0, 240.0, 180.0,
                    grit = .1, pal = intArrayOf(0xFF89C07D.toInt(), 0xFF589D66.toInt(), 0xFF438F6C.toInt(), 0xFF345948.toInt()),
                    rock = intArrayOf(0xFFAAA2A8.toInt(), 0xFF8D8D8D.toInt(), 0xFF8A8087.toInt(), 0xFF6A6270.toInt()),
                    forest = intArrayOf(0xFF4A7A54.toInt(), 0xFF345948.toInt())))))

        /** Les collines de sable d'un décor ([HILLS]) : elles prennent la place de sa bande [replaces], du fond vers l'avant. */
        class Hills(val replaces: Int, val planes: List<Pair<Float, PxHills.Plane>>) {
            // Le bas de chaque couche, sous le socle le plus bas des couches de devant, est toujours caché : pas dessiné.
            init {
                for ((j, pl) in planes.withIndex())
                    pl.second.hidden = planes.drop(j + 1).minOfOrNull { it.second.base } ?: 0
            }
        }

        /**
         * Les décors dont les collines peintes laissent la place à des collines de sable versé ([PxHills], 30/11/2026, sa
         * demande sur le grand chêne) : du fond vers l'avant, de plus en plus basses et claires, de plus en plus rapides ;
         * toutes derrière les arbres (0,14) et le pré.
         */
        val HILLS = mapOf(
            "grand_chene" to Hills(1, listOf(
                .05f to PxHills.Plane(4, 0xFF3F968C.toInt(), 76, 30.0, 2.0, 4500, .8, shade = .2, ridge = 8),
                .07f to PxHills.Plane(3, 0xFF4F9B6A.toInt(), 72, 20.0, 1.8, 2400, .7, forest = 25),
                // Devant la forêt, une petite rangée de buissons (01/12/2026, sa demande ; le rang de collines entre deux est retiré).
                .11f to PxHills.Plane(1, 0xFF68B064.toInt(), 64, 5.0, .8, 500, .5, forest = 16))),
            // 01/12/2026, sa demande : des montagnes de sable « plus raide » sur trois plans très proches ; seules les
            // grandes du fond sont grises à sommet blanc, rares et groupées, les basses et proches en nuances de vert ;
            // puis deux rangs de collines vertes devant, juste derrière le pré du pack (0,11). En 2D : bien plus léger
            // que PxMountains.
            "montagne_verte" to Hills(1, listOf(
                // Les grandes, tout au fond : grises à sommet blanc, rares, en quelques massifs.
                .010f to PxHills.Plane(23, 0xFF8EBFB4.toInt(), 92, 22.0, 3.2, 9000, .2, peak = 175, rows = 280, groups = 5, groupWidth = 420, shade = .28, ridge = 14,
                    caps = listOf(PxHills.Cap(80, 0xFFADB9C8.toInt(), 8.0, -10.0), PxHills.Cap(130, 0xFFEEF5F8.toInt(), 8.0, 10.0))),
                // Les plus basses et proches : en nuances de vert, le haut plus clair (au soleil).
                .014f to PxHills.Plane(22, 0xFF79B39C.toInt(), 102, 36.0, 3.0, 6000, .5, peak = 95, rows = 220, shade = .22, ridge = 10,
                    caps = listOf(PxHills.Cap(48, 0xFF8CC2A8.toInt(), 7.0, -6.0))),
                .019f to PxHills.Plane(21, 0xFF5E9E70.toInt(), 98, 26.0, 2.8, 4000, .5, peak = 72, rows = 200, shade = .2, ridge = 8,
                    caps = listOf(PxHills.Cap(36, 0xFF70AF7C.toInt(), 6.0, -5.0))),
                .045f to PxHills.Plane(2, 0xFF4E9460.toInt(), 96, 14.0, 1.6, 2400, .7, shade = .16, ridge = 5),
                .07f to PxHills.Plane(1, 0xFF5FA65E.toInt(), 90, 10.0, 1.4, 1200, .6, shade = .14, ridge = 4))))

        val LIVE_SKIES = mapOf(
            // Ses nuages passent devant ses collines les plus lointaines et s'accrochent à leurs sommets (30/11/2026, sa demande).
            "grand_chene" to LiveSky(after = 1),
            // Sa journée et ses nuages, comme le grand chêne (29/11/2026, sa demande) ; son ciel n'a pas de nuages peints.
            "montagnes_grises" to LiveSky(),
            // Sa lune peinte reste ; la seconde fait sa course (29/11/2026, sa demande : « il n'y en a qu'une, de lune »).
            "deux_lunes" to LiveSky(clouds = false, cycle = false, moon = true))

        /**
         * Le feu de camp de chaque décor à débloquer (24/11, sa demande : partout où il va) : la couleur de ses flammes
         * (`objets/feux` : "" l'orange, puis blue, green, purple, white, yellow). Pas de feu dans les villes, les
         * intérieurs, sous l'eau, ni là où le décor a déjà le sien (le chaudron, la forge du camp militaire), ni au grand
         * chêne (sa demande du 29/11).
         */
        /** La portée de la lumière d'un feu de camp, en pixels de la bande (30/11/2026, sa demande : qu'il éclaire très loin ; avant 40 à 48). */
        const val CAMP_FIRE_LIGHT = 130

        private val SKIN_FIRES = mapOf(
            // Orange : les prairies, les collines, les montagnes, les bords de mer, les camps.
            "prairie_ete" to "", "prairie_b" to "", "fete" to "", "ferme" to "", "sous_bois" to "", "campement" to "",
            "col_rocheux" to "", "montagne_couchant" to "", "noel" to "", "plage" to "", "collines" to "",
            "bosquets" to "", "rochers_dresses" to "", "falaises" to "", "colline_fleurie" to "", "prairie_ciel" to "",
            "montagne_verte" to "", "allee_bouleaux" to "", "plaine" to "", "lac_montagne" to "", "cascades" to "",
            "apres_midi" to "", "falaise_mer" to "", "mont_vert" to "", "aube_rouge" to "",
            "monts_nuages" to "", "foret_automne" to "", "pied_du_chateau" to "", "bord_de_mer" to "",
            "champ_de_mais" to "", "village_japonais" to "", "village_foret" to "", "grotte_rouge" to "",
            RpgSkins.HORDE to "",
            // Jaune : le désert et le plein soleil.
            "jour" to "yellow", "dunes" to "yellow", "dunes_roses" to "yellow", "canyon" to "yellow", "oasis" to "yellow",
            "grands_nuages" to "yellow", "cumulus" to "yellow",
            // Bleu : le froid, la nuit, les cryptes et les grottes.
            "hiver" to "blue", "pic_enneige" to "blue", "montagne_nuit" to "blue", "sapins_bleus" to "blue",
            "foret_lune" to "blue", "deux_lunes" to "blue", "orage_lointain" to "blue", "grotte_bleue" to "blue",
            "grotte_grise" to "blue", "village_gele" to "blue", "cachot" to "blue",
            // Vert : les bois sombres et hantés, les cimetières.
            "foret_sombre" to "green", "foret_hantee" to "green", "foret_profonde" to "green", "bois_vivant" to "green",
            "foret_noire" to "green", "arbres_geants" to "green", "cimetiere_automne" to "green", "tetes_de_pierre" to "green",
            "ecole_abandonnee" to "green", RpgSkins.CRITTERS to "green",
            // Violet : la magie et les démons.
            "cour_succubes" to "purple", "trone_lilith" to "purple", "montagnes_violettes" to "purple",
            "grotte_violette" to "purple", "antre_sorciere" to "purple", "quartier_des_mages" to "purple",
            "rue_halloween" to "purple", "chateau_gothique" to "purple",
            // Blanc : la brume et les fantômes.
            "foret_brume" to "white", "ville_fantome" to "white")
        /** La lumière de chaque couleur de feu (l'orange : celle d'une flamme). */
        private val FIRE_LIGHTS = mapOf("blue" to rgb(110, 170, 255), "green" to rgb(120, 255, 150), "purple" to rgb(200, 120, 255),
            "white" to rgb(220, 235, 255), "yellow" to rgb(255, 220, 110))
        /** Les anciens feux de camp des décors, que le nouveau remplace. */
        private val OLD_FIRES = setOf("sk_campement_8")
        private val SKULL_CANDLE = Glow(13, 4, 34, PxLight.FIRE)
        private val TORCH = Glow(4, 14, 34, PxLight.FIRE)

        /**
         * Les lumières des décors à débloquer, par dessin (repérées sur leurs planches : la flamme, la lampe, le foyer).
         * Les noms viennent de tools/pixel/convertir_gandalf_decors.py : à revoir quand un décor est refait.
         */
        private val SKIN_GLOWS = mapOf(
            "sk_cabaret_8" to Glow(26, 10, 44, PxLight.CANDLE),         // le lustre
            "sk_cabaret_10" to Glow(7, 7, 28, PxLight.CANDLE),          // la lampe des tables
            "sk_camp_militaire_7" to Glow(21, 44, 40, PxLight.FIRE),    // la forge
            "sk_campement_7" to Glow(15, 23, 38, PxLight.FIRE),         // la marmite sur son feu
            "sk_campement_8" to Glow(15, 20, 44, PxLight.FIRE),         // le feu de camp
            "sk_chateau_gothique_4" to TORCH, "sk_chateau_gothique_5" to TORCH,
            "sk_chaudron_7" to Glow(34, 60, 54, PxLight.FIRE),          // le chaudron du Diable
            "sk_chaudron_9" to Glow(6, 14, 32, PxLight.FIRE),           // la torche du démon
            "sk_epaves_3" to Glow(80, 22, 30, PxLight.CANDLE),          // la lanterne du passeur
            "sk_trone_lilith_6" to SKULL_CANDLE, "sk_trone_lilith_7" to SKULL_CANDLE,
            "sk_vieux_chateau_6" to SKULL_CANDLE, "sk_vieux_chateau_7" to SKULL_CANDLE)

        /** La lumière d'un élément d'un décor à débloquer, s'il en a une. */
        fun glow(p: Prop): Glow? = SKIN_GLOWS[p.names[0]] ?: RpgSkinTables.GLOWS[p.names[0]]

        /**
         * Le cimetière d'un étage de zombies, quel que soit le monde. Du plus loin au plus près : le ciel de nuit et sa
         * lune, les nuages, les montagnes, la forêt ; puis la ville endormie et ses poteaux, une tour en ruine, une
         * crypte, deux arbres morts ; enfin, au bord du chemin, les tombes, des têtes de pierre et des bougies.
         */
        val GRAVEYARD = WorldLook(
            arrayOf(Layer("g_sky", 0f), Layer("g_clouds", .02f, 1.5f), Layer("g_mountains", .05f), Layer("g_forest", .12f)),
            arrayOf(Prop(arrayOf("g_moon"), 4000, intArrayOf(150), 0f, 1, 0, lift = 52),
                Prop(arrayOf("g_poles"), 1300, intArrayOf(200), .2f, 4, 300, lift = 14),
                Prop(arrayOf("g_town"), 1300, intArrayOf(760), .2f, 4, 450, lift = 10),
                Prop(arrayOf("g_tower"), 900, intArrayOf(160), .45f, 4, 110, lift = 6, grain = 3),
                Prop(arrayOf("g_crypt"), 900, intArrayOf(560), .45f, 4, 110, lift = 10, grain = 3),
                Prop(arrayOf("g_tree1", "g_tree2"), 900, intArrayOf(380, 800), .45f, 4, 110, lift = 10, grain = 3),
                Prop(arrayOf("g_tomb0", "g_tomb7", "g_tomb2", "g_tomb1", "g_tomb6", "g_tomb3", "g_tomb4", "g_tomb5"), 640,
                    intArrayOf(30, 52, 104, 160, 186, 240, 300, 326, 392, 414, 480, 546, 600), .8f, 4, 24, lift = 12),
                Prop(arrayOf("g_head1", "g_head2"), 640, intArrayOf(78, 440), .8f, 4, 24, lift = 12, grain = 2),
                Prop(arrayOf("prop_candle"), 640, intArrayOf(126, 270, 520), .8f, 4, 30, grain = 4,
                    fps = 7f, lift = 12, glow = rgb(255, 170, 60), key = "wax", tints = arrayOf(null, WAX_CREAM, WAX_VIOLET),
                    light = 40, lightColor = PxLight.CANDLE)),
            path = intArrayOf(rgb(40, 38, 50), rgb(28, 26, 38), rgb(84, 92, 96)), weather = MIST, dusk = .8f)

        /** La couleur de chaque rareté, de Commune à Mythique. */
        val RARITY = arrayOf("white", "green", "blue", "purple", "fire", "ruby")
        /** La couleur d'une rareté pour les cadres et les textes. */
        fun rarityColor(rarity: Int): Int = PxPal.of(PxPal.RAMPS.getValue(RARITY[rarity])[2])

        private val shards = arrayOfNulls<PxSprite>(RARITY.size)
        /**
         * L'éclat d'une rareté (ce que rend une pièce démontée, pour la forge de l'antre) : un petit losange dessiné en
         * code dans la rampe de la rareté, éclairé en haut à gauche, sombre en bas à droite, cerné du plus sombre.
         */
        fun shard(rarity: Int): PxSprite = shards[rarity] ?: run {
            val ramp = PxPal.RAMPS.getValue(RARITY[rarity])
            val n = 9; val c = n / 2
            val px = IntArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                val d = kotlin.math.abs(x - c) + kotlin.math.abs(y - c)
                if (d > c) continue
                px[y * n + x] = PxPal.of(ramp[when {
                    d == c -> 0
                    x == c - 1 && y == c - 2 -> 3
                    x + y < 2 * c -> 2
                    x + y > 2 * c -> 1
                    else -> 2
                }])
            }
            PxSprite(n, n, px).also { shards[rarity] = it }
        }
    }
}

/**
 * Un habit de héros aux dessins intacts (Shaia, le bandit, la chevalière…) : ses planches `personnages/<file>.txt` et
 * `<file>_zones.txt` (`tools/rpg/convertir_nouveaux_heros.py`), ses animations `<key>_idle`, `_run`, `_hurt` (les
 * images où il encaisse, [hits], puis la dernière, à terre), `_fall`, et la finesse de sa couche ([grain] : 1, la
 * bande ; plus, une couche plus fine, jamais réduit). Ses coups classiques tournent, ses coups spéciaux viennent plus
 * souvent sur un boss ou quand le joueur aide ; [guard], [rise] et [charms] s'il en a. [hair] : sa zone a est une
 * chevelure, qu'un casque d'acier gris ne change pas.
 */
class ZonedHero(val key: String, file: String, val grain: Float, val slashes: Array<String>,
                val specials: Array<String> = emptyArray(), val guard: String? = null, val rise: String? = null,
                val charms: Array<String> = emptyArray(), val hits: IntArray = intArrayOf(0), val hair: Boolean = false) {
    val packs = listOf("personnages/$file", "personnages/${file}_zones")
    val idle: String get() = key + "_idle"
}
