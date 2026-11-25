package com.Atom2Universe.app.games.spacefight

import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxPack
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSheet
import com.Atom2Universe.app.games.pixel.PxSprite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Toutes les images du jeu, prêtes à l'emploi : celles de la planche et celles qui se calculent. */
class SfArt(val sheet: PxSheet, private val nebulaData: (String) -> ByteArray? = { null },
            private val ships: PxPack? = null, private val shipZones: PxPack? = null,
            /** Les dessins Void et leurs zones (`vaisseaux/void.txt`, `void_zones.txt`), lus au premier besoin. */
            private val voids: (() -> Pair<PxPack, PxPack>?)? = null) {
    // ── Les vaisseaux du pack « Pixel Spaceships for SHMUP » (dylestorm) : vraies couleurs, teints zone par zone ──
    // Les zones viennent de tools/spacefight/convertir_shmup.py : 1 coque, 2 verrière, 3 feux, 4 structure, 5 liseré.
    private val packCache = HashMap<String, PxSprite>()
    private val packSprites = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<PxSprite, Boolean>())
    private val turrets = HashMap<String, Turret>()

    /** Vrai pour un dessin du pack : plus grand que les nôtres, sa zone de touche est prise plus serrée. */
    fun isPack(s: PxSprite) = s in packSprites

    /**
     * Un vaisseau du pack, teint zone par zone : [coat] pour la coque, [trim] pour le liseré (0 : la couleur du pack).
     * Chaque pixel garde son écart à la couleur moyenne de sa zone : les ombres et les reflets restent ceux du dessin.
     * [flip] : la pointe en bas, pour un ennemi. Null si le pack n'est pas chargé (certains tests).
     */
    fun packShip(name: String, coat: Int = 0, trim: Int = 0, flip: Boolean = false): PxSprite? {
        val pack = ships ?: return null
        if (!pack.has(name)) return null
        return packCache.getOrPut("$name|$coat|$trim|$flip") {
            var s = pack.anim(name).frames[0]
            if (coat != 0 || trim != 0) s = tintZones(s, zonesOf(name), coat, trim)
            if (flip) s = PxSprite(s.w, s.h, IntArray(s.px.size) { i -> s.px[(s.h - 1 - i / s.w) * s.w + i % s.w] })
            s.also { packSprites.add(it) }
        }
    }

    // ── La version « Void » (packs Foozle, CC0), choisie dans les options : d'autres dessins pour les mêmes rôles ──
    // Faits par tools/spacefight/convertir_void.py, mêmes zones que le pack habituel. Les chars, tourelles, mines et
    // drones n'ont pas d'équivalent dans ces packs : ce sont ceux du pack habituel, teints au peuple.
    private val voidPacks: Pair<PxPack, PxPack>? by lazy { voids?.invoke() }
    private val voidCache = HashMap<String, PxSprite>()

    /** Vrai : les ennemis, les boss et le hangar prennent les dessins Void. */
    var void = false
        set(v) { if (field != v) { field = v; voidCache.clear(); previews.clear() } }

    /**
     * Un dessin Void : les calques [layers] (même cadre) posés l'un sur l'autre, ceux de [zoned] teints zone par zone
     * de [coat] et [trim] ([paint] : la coque prend franchement la couleur, même blanche), recadré, [flip] la pointe en bas.
     */
    private fun voidShip(layers: Array<String>, zoned: Set<String>, coat: Int, trim: Int = 0, flip: Boolean = false, paint: Boolean = false): PxSprite? {
        val (pack, zones) = voidPacks ?: return null
        val key = layers.joinToString("+") + "|$coat|$trim|$flip|$paint"
        voidCache[key]?.let { return it }
        var px: IntArray? = null; var w = 0; var h = 0
        for (n in layers) {
            if (!pack.has(n)) continue
            var s = pack.anim(n).frames[0]
            if (n in zoned && (coat != 0 || trim != 0)) s = tintZones(s, zones.takeIf { it.has(n + "_zones") }?.anim(n + "_zones")?.frames?.get(0), coat, trim, paint)
            val out = px
            if (out == null) { w = s.w; h = s.h; px = s.px.copyOf() }
            else if (s.w == w && s.h == h) for (i in out.indices) if (s.px[i] != 0) out[i] = s.px[i]
        }
        var sp = crop(PxSprite(w, h, px ?: return null))
        if (flip) { val f = sp; sp = PxSprite(f.w, f.h, IntArray(f.px.size) { i -> f.px[(f.h - 1 - i / f.w) * f.w + i % f.w] }) }
        packSprites.add(sp)
        voidCache[key] = sp
        return sp
    }

    /** Le dessin sans ses bords vides. */
    private fun crop(s: PxSprite): PxSprite {
        var x0 = s.w; var y0 = s.h; var x1 = -1; var y1 = -1
        for (y in 0 until s.h) for (x in 0 until s.w) if (s.px[y * s.w + x] != 0) {
            if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
        }
        if (x1 < 0) return s
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        return PxSprite(w, h, IntArray(w * h) { i -> s.px[(y0 + i / w) * s.w + x0 + i % w] })
    }

    /** Un vaisseau Void du peuple [people] ([kind] : chasseur, croiseur…), ses réacteurs sous lui, la pointe en bas. */
    private fun voidFoeShip(people: String, kind: String, coat: Int): PxSprite? =
        voidShip(arrayOf("void_${people}_${kind}_engine", "void_${people}_$kind"), setOf("void_${people}_$kind"), coat, flip = true)

    /** Le boss Void [index] : les six grands vaisseaux du plus petit au plus grand, puis les mêmes repeints ([VOID_BOSS_COATS]). */
    private fun voidBoss(index: Int, coat: Int = -1): PxSprite? {
        val i = index.mod(VOID_BOSSES.size * 2)
        val (people, kind) = VOID_BOSSES[i % VOID_BOSSES.size]
        return voidFoeShip(people, kind, if (coat >= 0) coat else if (i < VOID_BOSSES.size) 0 else VOID_BOSS_COATS[i - VOID_BOSSES.size])
    }

    /** Les ennemis Void : trois peuples dessinés, trois autres repeints ; null pour ce qui reste au pack habituel. */
    private fun voidFoe(name: String, f: String): PxSprite? {
        val people = VOID_PEOPLES[f] ?: return null
        val coat = VOID_COATS[f] ?: 0
        val role = ROLE_NAMES.indexOf(name)
        if (role >= 0) return voidFoeShip(people, VOID_ROLES[role], coat)
        return when {
            name == "midboss" -> voidBoss(mission + 6, VOID_MARKS[f] ?: 0)
            name.startsWith("boss") -> voidBoss((name.removePrefix("boss").toIntOrNull() ?: 1) - 1)
            name == "spinner" -> voidFoeShip(people, VOID_ROLES[1], SPINNER_COAT)
            name == "carrier" -> voidFoeShip(people, VOID_ROLES[3], CARRIER_COAT)
            name == "shielder" -> voidFoeShip(people, VOID_ROLES[4], SHIELDER_COAT)
            name == "freighter" -> voidBoss(mission + 3, FREIGHTER_COAT)
            else -> null
        }
    }

    private fun zonesOf(name: String): PxSprite? = shipZones?.takeIf { it.has(name + "_zones") }?.anim(name + "_zones")?.frames?.get(0)

    private fun tintZones(s: PxSprite, zones: PxSprite?, coat: Int, trim: Int, paint: Boolean = false): PxSprite {
        if (zones == null) return s
        val px = s.px.copyOf()
        val t = FloatArray(3)
        for ((zone, target) in arrayOf(1 to coat, 5 to trim)) {
            if (target == 0) continue
            // La couleur moyenne de la zone : teinte (moyenne circulaire pondérée par la saturation), saturation, clarté.
            var cx = 0.0; var cy = 0.0; var ss = 0f; var vv = 0f; var n = 0
            for (i in px.indices) if (px[i] != 0 && zones.px[i] and 0xFFFFFF == zone) {
                PxColor.hsv(px[i]) { h -> cx += cos(h[0] * 2 * PI) * h[1]; cy += sin(h[0] * 2 * PI) * h[1]; ss += h[1]; vv += h[2] }
                n++
            }
            if (n == 0) continue
            val base = ((atan2(cy, cx) / (2 * PI) + 1.0) % 1.0).toFloat()
            PxColor.hsv(target) { h -> t[0] = h[0]; t[1] = h[1]; t[2] = h[2] }
            val sk = (t[1] / max(.05f, ss / n)).coerceIn(.1f, 1.3f)
            val vk = (t[2] / max(.05f, vv / n)).coerceIn(.6f, 1.25f)
            // [paint] : la couleur est posée telle quelle, seule la clarté du dessin reste (une coque blanche prend la livrée).
            for (i in px.indices) if (px[i] != 0 && zones.px[i] and 0xFFFFFF == zone) {
                px[i] = if (paint) PxColor.hsv(px[i]) { h -> h[0] = t[0]; h[1] = t[1] * .85f; h[2] = (h[2] * vk).coerceAtMost(1f) }
                    else PxColor.hsv(px[i]) { h -> h[0] = h[0] - base + t[0]; h[1] *= sk; h[2] *= vk }
            }
        }
        return PxSprite(s.w, s.h, px)
    }

    /** Une tourelle du pack dans huit directions (0 = vers la droite, puis dans le sens des aiguilles), posée par son pivot. */
    class Turret(private val frames: Array<PxSprite>, private val ax: IntArray, private val ay: IntArray) {
        /** Le canon tourné vers [angle] (radians, y vers le bas), son pivot en ([x], [y]). */
        fun draw(s: PxScreen, x: Int, y: Int, angle: Float, flash: Int = 0) {
            val k = (((angle / (PI.toFloat() / 4)).roundToInt() % 8) + 8) % 8
            s.blit(frames[k], x - ax[k], y - ay[k], flash)
        }
    }

    /**
     * La tourelle n° [index] (1 à 3) du pack, teinte de [coat]. Le pack la dessine droite (vers le haut) et en
     * diagonale (vers le haut à gauche) : des quarts de tour donnent les huit directions sans abîmer le dessin.
     */
    fun turret(index: Int, coat: Int): Turret? {
        val pack = ships ?: return null
        return turrets.getOrPut("$index|$coat") {
            fun load(n: String): Triple<PxSprite, Int, Int> {
                val a = pack.anim(n)
                val sp = if (coat != 0) tintZones(a.frames[0], zonesOf(n), coat, 0) else a.frames[0]
                return Triple(sp, a.ax, a.ay)
            }
            fun turn(src: Triple<PxSprite, Int, Int>, quarters: Int): Triple<PxSprite, Int, Int> {
                var (s, ax, ay) = src
                repeat(quarters) { s = quarter(s); val nax = s.w - 1 - ay; ay = ax; ax = nax }
                return Triple(s, ax, ay)
            }
            val up = load("tankcannon_0${index}A"); val upLeft = load("tankcannon_0${index}B")
            // Directions : 0 droite, 1 bas-droite, 2 bas, 3 bas-gauche, 4 gauche, 5 haut-gauche, 6 haut, 7 haut-droite.
            val parts = arrayOf(turn(up, 1), turn(upLeft, 2), turn(up, 2), turn(upLeft, 3), turn(up, 3), upLeft, up, turn(upLeft, 1))
            Turret(Array(8) { parts[it].first.also { s -> packSprites.add(s) } }, IntArray(8) { parts[it].second }, IntArray(8) { parts[it].third })
        }
    }

    /** Un quart de tour dans le sens des aiguilles : (x, y) va en (h - 1 - y, x). */
    private fun quarter(s: PxSprite): PxSprite {
        val o = IntArray(s.px.size)
        for (y in 0 until s.h) for (x in 0 until s.w) o[x * s.h + (s.h - 1 - y)] = s.px[y * s.w + x]
        return PxSprite(s.h, s.w, o)
    }

    private val mines = HashMap<String, Array<PxSprite>>()

    /** Une mine (la shuriken du pack, à la couleur du peuple) : ses quatre quarts de tour, pour qu'elle tourne sur elle-même. */
    fun mine(salt: Int): Array<PxSprite>? {
        val family = FAMILIES[peopleOf(salt)] ?: return null
        val base = packShip("projectile06_${MINE_COLOR[family] ?: 5}") ?: return null
        return mines.getOrPut(family) { Array(4) { q -> var s = base; repeat(q) { s = quarter(s) }; s.also { packSprites.add(it) } } }
    }

    /** La couleur du peuple d'un appareil (0 : celle du pack, pour les rouges). */
    fun familyColor(salt: Int): Int = FAMILIES[peopleOf(salt)]?.let { FAMILY_COLOR[it] } ?: 0

    private fun peopleOf(salt: Int) = if (faction == "*") FACTIONS[salt % FACTIONS.size] else faction

    /** La mission en cours : le mi-boss y prend son allure. */
    var mission = 0

    /** Le fond choisi dans les options : vrai pour les nébuleuses peintes, là où un décor en a une. */
    var painted = false
    private val nebulae = HashMap<String, SfNebula?>()

    /** La nébuleuse peinte [name], lue une seule fois ; null si les nébuleuses sont écartées ou la donnée absente. */
    fun nebula(name: String): SfNebula? = if (!painted) null else nebulae.getOrPut(name) { nebulaData(name)?.let(SfNebula::read) }?.fresh()

    // Le vaisseau du joueur : une coque (sa forme) et une livrée (ses couleurs), choisies au hangar.
    // Une livrée animée a plusieurs jeux d'images qui se relaient.
    private var frames: Array<Array<PxSprite>> = arrayOf(Array(5) { EMPTY })
    private var hull = 0
    private val previews = HashMap<Int, PxSprite>()

    /** Le vaisseau du plus nu (arme au niveau 1) au plus armé (niveau 5). */
    val ship: Array<PxSprite> get() = frames[0]

    /** L'image du vaisseau pour un niveau d'arme, à l'instant [t] (les livrées animées changent de teinte). */
    fun shipAt(power: Int, t: Float): PxSprite = frames[if (frames.size == 1) 0 else (t * 8f).toInt().mod(frames.size)][power - 1]

    /** Habille le vaisseau : [hullIndex] dans [HULLS], [skinIndex] dans [SKINS]. */
    fun dress(hullIndex: Int, skinIndex: Int) {
        hull = hullIndex.coerceIn(0, HULLS.size - 1)
        val si = skinIndex.coerceIn(0, SKINS.size - 1)
        val k = SKINS[si]
        val pack = HULLS[hull].pack
        // La livrée teint la coque et le liseré ; la première garde les couleurs du pack.
        val old = HULLS[hull].sprites
        fun level(n: Int, accent: String) = if (old != null) sheet.variant(old[n], k.hull, accent, k.glass) else livery(pack, si, accent)
        frames = if (k.rainbow) Array(RAINBOW.size) { c -> Array(5) { level(it, RAINBOW[c]) } } else arrayOf(Array(5) { level(it, k.accent) })
        flame = arrayOf(flame(5, k.flame), flame(3, k.flame))
    }

    /** Une coque du pack dans la livrée [skin], son liseré de la couleur [accent]. */
    private fun livery(pack: String, skin: Int, accent: String): PxSprite {
        val k = SKINS[skin]
        fun tone(ramp: String) = PxPal.of(PxPal.RAMPS.getValue(ramp)[2])
        // Les dessins du pack n'ont que quelques pixels de liseré (aucun sur la coque Void) : la livrée arc-en-ciel teint toute la coque.
        val coat = if (k.rainbow) tone(accent) else if (skin == 0) 0 else tone(k.hull)
        val trim = if (skin == 0 && !k.rainbow) 0 else tone(accent)
        if (pack.startsWith(VOID_HULL)) {
            // Une coque Void : le moteur, l'arme sous la coque, puis la coque ; la livrée teint la coque et le moteur.
            val (engine, gun) = pack.removePrefix(VOID_HULL).split(':')
            return voidShip(arrayOf("void_joueur_moteur_$engine", "void_joueur_arme_$gun", "void_joueur"), setOf("void_joueur_moteur_$engine", "void_joueur"),
                coat, trim, paint = true) ?: EMPTY
        }
        return packShip(pack, coat, trim) ?: EMPTY
    }

    /** Une coque dans une livrée, à sa plus belle taille, pour la vitrine du hangar. */
    fun preview(hullIndex: Int, skinIndex: Int, t: Float): PxSprite {
        val k = SKINS[skinIndex]
        val c = if (k.rainbow) (t * 8f).toInt().mod(RAINBOW.size) else 0
        return previews.getOrPut(hullIndex * 1000 + skinIndex * 10 + c) {
            val accent = if (k.rainbow) RAINBOW[c] else k.accent
            HULLS[hullIndex].sprites?.let { sheet.variant(it[4], k.hull, accent, k.glass) } ?: livery(HULLS[hullIndex].pack, skinIndex, accent)
        }
    }

    val player: PxSprite get() = ship[2]
    /** Le peuple de la mission en cours : suffixe des sprites d'ennemis (« _steam »…), « * » pour un mélange. */
    var faction = ""

    fun foe(name: String, salt: Int): PxSprite? {
        val f = peopleOf(salt)
        if (void) voidFoe(name, f)?.let { return it }
        packFoe(name, f, salt)?.let { return it }
        return sheet.find(name + f) ?: sheet.find(name)
    }

    /**
     * Les ennemis tirés du pack : chaque peuple est une famille de couleur, et dans chaque famille un dessin par rôle.
     * Les douze grands vaisseaux sont les douze boss ; le mi-boss en emprunte un autre, aux couleurs du peuple.
     */
    private fun packFoe(name: String, f: String, salt: Int): PxSprite? {
        val family = FAMILIES[f] ?: return null
        val role = ROLE_NAMES.indexOf(name)
        if (role >= 0) return packShip("${family}_0${ROLES.getValue(family)[role]}", flip = true)
        val coat = FAMILY_COLOR[family] ?: 0
        return when {
            name == "midboss" -> packShip(BOSS_SHIPS[(mission + 6) % BOSS_SHIPS.size], coat = coat, flip = true)
            name.startsWith("boss") -> packShip(BOSS_SHIPS[((name.removePrefix("boss").toIntOrNull() ?: 1) - 1).coerceIn(0, BOSS_SHIPS.size - 1)], flip = true)
            name == "tank" -> packShip("tankbase_0${1 + salt % 5}", coat = coat, flip = true)
            // La tourelle se dessine par son canon (voir turret) ; cette image ne sert qu'à sa zone de touche.
            name == "turret" -> packShip("tankcannon_0${1 + salt % 3}A", coat = coat)
            // Les autres appareils empruntent un dessin de leur famille, sous une couleur qui les distingue.
            name == "spinner" -> packShip("${family}_0${ROLES.getValue(family)[1]}", coat = SPINNER_COAT, flip = true)
            name == "carrier" -> packShip("${family}_0${ROLES.getValue(family)[3]}", coat = CARRIER_COAT, flip = true)
            name == "shielder" -> packShip("${family}_0${ROLES.getValue(family)[4]}", coat = SHIELDER_COAT, flip = true)
            name == "freighter" -> packShip(BOSS_SHIPS[(mission + 3) % BOSS_SHIPS.size], coat = FREIGHTER_COAT, flip = true)
            name == "mine" -> mine(salt)?.get(0)
            else -> null
        }
    }
    /** Les drones qui accompagnent le joueur : le mini-chasseur bleu du pack. */
    val option: PxSprite = packShip("projectile05_1") ?: EMPTY
    val shotVulcan = sheet["shot_v"]
    val shotLaser = sheet["shot_l"]
    val missile = sheet.rotations("missile")
    val needle = sheet.rotations("needle")
    val medal = arrayOf(sheet["medal1"], sheet["medal2"])
    val pow = arrayOf(sheet["pow_r"], sheet.tinted("pow_r", "fire", "blue"), sheet.tinted("pow_r", "fire", "green"))
    val itemBomb = sheet["item_bomb"]
    val itemLife = sheet["item_life"]
    val itemOption = sheet["item_option"]
    val pod = sheet["pod"]
    val iconLife = sheet["icon_life"]
    val iconBomb = sheet["icon_bomb"]

    /** Les petites icônes des huit armes (5 × 5), blanches sur rien : affichage et gemmes. */
    val weaponIcons: Array<PxSprite> = Array(SfWorld.WEAPONS) { icon(ICONS[it], PxPal.WHITE, PxPal.BLACK) }

    /** Les gemmes d'escadrille : un losange taillé dans la couleur de l'arme, son icône au centre. */
    val gems: Array<PxSprite> = Array(SfWorld.WEAPONS) { gem(GEM_RAMPS[it], ICONS[it]) }

    /** Le cœur du prisme : un losange blanc cerclé de violet, qui scintille. */
    val prismCore = arrayOf(diamond(3, "lmn6"), diamond(3, "mno6"))

    /** L'étoile de nova : une croix dorée qui tourne d'un huitième de tour à chaque image. */
    val novaStar = arrayOf(star(false), star(true))

    private val rims = java.util.IdentityHashMap<PxSprite, Array<PxSprite?>>()

    /** Le même dessin, son liseré noir repeint de la couleur de l'arme [weapon]. */
    fun rim(s: PxSprite, weapon: Int): PxSprite {
        val set = rims.getOrPut(s) { arrayOfNulls(SfWorld.WEAPONS) }
        return set[weapon] ?: run {
            val c = SfWorld.POW_COLORS[weapon]
            val px = IntArray(s.px.size) { i ->
                val v = s.px[i]
                if (v != PxPal.BLACK) v else {
                    val x = i % s.w; val y = i / s.w
                    val edge = x == 0 || y == 0 || x == s.w - 1 || y == s.h - 1 || s.px[i - 1] == 0 || s.px[i + 1] == 0 || s.px[i - s.w] == 0 || s.px[i + s.w] == 0
                    if (edge) c else v
                }
            }
            // Un second liseré, dehors, pour que la couleur se voie même sur un petit appareil.
            val w = s.w + 2; val h = s.h + 2
            val out = IntArray(w * h)
            for (y in 0 until s.h) for (x in 0 until s.w) out[(y + 1) * w + x + 1] = px[y * s.w + x]
            for (y in 0 until h) for (x in 0 until w) if (out[y * w + x] == 0) {
                fun at(xx: Int, yy: Int) = xx in 1..s.w && yy in 1..s.h && px[(yy - 1) * s.w + xx - 1] != 0
                if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) out[y * w + x] = PxPal.BLACK
            }
            PxSprite(w, h, out).also { set[weapon] = it }
        }
    }

    private fun icon(rows: Array<String>, c: Int, shadow: Int): PxSprite {
        val px = IntArray(7 * 7)
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') {
            px[(y + 2) * 7 + x + 2] = shadow; px[(y + 1) * 7 + x + 1] = c
        }
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') px[(y + 1) * 7 + x + 1] = c
        return PxSprite(7, 7, px)
    }

    private fun gem(ramp: String, rows: Array<String>): PxSprite {
        val r = PxPal.RAMPS.getValue(ramp)
        val size = 15; val c = 7
        val px = IntArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            val d = abs(x - c) + abs(y - c)
            px[y * size + x] = when {
                d > 7 -> 0
                d == 7 -> PxPal.BLACK
                d == 6 -> PxPal.of(r[if (y < c) 3 else 0])
                // Les facettes : la moitié haute-gauche prend la lumière.
                else -> PxPal.of(r[if (x + y < 2 * c - 1) 2 else 1])
            }
        }
        px[3 * size + 6] = PxPal.WHITE; px[4 * size + 5] = PxPal.WHITE
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') {
            px[(y + 6) * size + x + 6] = PxPal.of(r[0]); px[(y + 5) * size + x + 5] = PxPal.WHITE
        }
        for (y in 0 until 5) for (x in 0 until 5) if (rows[y][x] == '#') px[(y + 5) * size + x + 5] = PxPal.WHITE
        return PxSprite(size, size, px)
    }

    private fun diamond(r: Int, ramp: String): PxSprite {
        val w = r * 2 + 1; val h = r * 2 + 3
        val px = IntArray(w * h)
        val cy = h / 2
        for (y in 0 until h) for (x in 0 until w) {
            val d = abs(x - r) * (h - 1) / 2f / r + abs(y - cy)
            px[y * w + x] = when { d > cy + .5f -> 0; d > cy - .6f -> PxPal.of(ramp[0]); d > cy - 1.6f -> PxPal.of(ramp[1]); d > cy - 2.8f -> PxPal.of(ramp[2]); else -> PxPal.of(ramp[3]) }
        }
        return PxSprite(w, h, px)
    }

    private fun star(diagonal: Boolean): PxSprite {
        val n = 9; val c = 4
        val px = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val dx = x - c; val dy = y - c
            val arm = if (diagonal) abs(dx) == abs(dy) else dx == 0 || dy == 0
            val d = maxOf(abs(dx), abs(dy))
            px[y * n + x] = when {
                d <= 1 && abs(dx) + abs(dy) <= 1 -> PxPal.WHITE
                arm && d <= 2 -> PxPal.CREAM
                arm && d <= 3 -> PxPal.YELLOW
                arm && d == 4 && !diagonal -> PxPal.ORANGE
                d == 1 -> PxPal.YELLOW
                else -> 0
            }
        }
        return PxSprite(n, n, px)
    }

    /**
     * Les balles ennemies : un disque à liseré sombre, couronne vive et cœur blanc, en deux images
     * qui pulsent. Rangées par famille [SfWorld.B_PINK]… ; la lisibilité prime sur tout le reste.
     * Elles sont toutes de couleur chaude (rose, orange, rouge, jaune, violet) : ce qui est froid
     * (bleu, vert, sarcelle) appartient au joueur ou se ramasse.
     */
    val orbs: Array<Array<PxSprite>> = arrayOf(
        orbPair(7, "7", "o", "6"), orbPair(9, "8", "a", "c"), orbPair(13, "7", "9", "c"),
        orbPair(7, "9", "b", "6"), orbPair(9, "l", "n", "6")
    )

    /** Astéroïdes : trois tailles, deux formes chacune. */
    val rocks: Array<Array<PxSprite>> = Array(3) { size -> Array(2) { v -> rock(intArrayOf(23, 14, 8)[size], 900 + size * 10 + v) } }

    /** Flamme de réacteur du joueur (deux images) : la seule animation dessinée à la main dans le code. */
    var flame = arrayOf(flame(5, "hjk"), flame(3, "hjk")); private set

    private fun orbPair(size: Int, dark: String, mid: String, core: String) =
        arrayOf(orb(size, dark, mid, core, 0f), orb(size, dark, mid, core, .8f))

    private fun orb(size: Int, dark: String, mid: String, core: String, pulse: Float): PxSprite {
        val px = IntArray(size * size)
        val c = (size - 1) / 2f; val r = size / 2f
        for (y in 0 until size) for (x in 0 until size) {
            val d = sqrt((x - c) * (x - c) + (y - c) * (y - c))
            px[y * size + x] = when {
                d > r - .2f -> 0
                d > r - 1.3f -> PxPal.of(dark[0])
                d > r - 2.4f - pulse -> PxPal.of(mid[0])
                else -> PxPal.of(core[0])
            }
        }
        return PxSprite(size, size, px)
    }

    private fun rock(radius: Int, seed: Int): PxSprite {
        val rnd = Random(seed)
        val lobes = FloatArray(12) { .78f + rnd.nextFloat() * .3f }
        val size = radius * 2 + 3
        val px = IntArray(size * size)
        val c = size / 2f
        fun edge(a: Float): Float {
            val u = (a / (2 * PI.toFloat()) + 1f) % 1f * lobes.size
            val i = u.toInt() % lobes.size; val f = u - u.toInt()
            return radius * (lobes[i] * (1 - f) + lobes[(i + 1) % lobes.size] * f)
        }
        val craters = List(2 + radius / 6) { Triple((rnd.nextFloat() - .5f) * radius, (rnd.nextFloat() - .5f) * radius, 1.5f + rnd.nextFloat() * radius * .18f) }
        val ramp = "pqrs"
        for (y in 0 until size) for (x in 0 until size) {
            val dx = x - c; val dy = y - c
            val d = sqrt(dx * dx + dy * dy); val e = edge(atan2(dy, dx))
            if (d > e) continue
            // Lumière en haut à gauche : le ton suit la position dans le disque, tramé aux transitions.
            var light = .55f - (dx + dy) / (2.2f * radius) - if (d > e - 1.6f && dx + dy > 0) .3f else 0f
            for ((cx, cy, cr) in craters) {
                val q = sqrt((dx - cx) * (dx - cx) + (dy - cy) * (dy - cy))
                if (q < cr) light -= .3f else if (q < cr + 1f && dx - cx + dy - cy > 0) light += .22f
            }
            val t = (light * 4f + (if ((x + y) and 1 == 0) .25f else -.25f)).toInt().coerceIn(0, 3)
            px[y * size + x] = if (d > e - 1f) PxPal.BLACK else PxPal.of(ramp[t])
        }
        return PxSprite(size, size, px)
    }

    private fun flame(length: Int, ramp: String): PxSprite {
        val px = IntArray(3 * 6)
        val edge = PxPal.of(ramp[1])
        for (y in 0 until length) {
            val c = when { y < length / 2 -> PxPal.WHITE; y < length - 1 -> PxPal.of(ramp[2]); else -> edge }
            if (y < length - 1) { px[y * 3] = edge; px[y * 3 + 2] = edge }
            px[y * 3 + 1] = c
        }
        return PxSprite(3, 6, px)
    }

    /** Une forme de vaisseau : ses cinq images par niveau d'arme, ses nacelles, son prix, sa condition. */
    class Hull(val name: SfText, val pack: String, val price: Int, val lock: Int = 0,
               /** Nos anciens dessins de la planche, un par niveau d'arme (la coque grandit avec l'arme) ; null : un dessin de pack. */
               val sprites: Array<String>? = null) {
        /** Une coque de la version Void (Void ou ancienne) : le hangar ne la montre que dans ce style. */
        val void: Boolean get() = pack.startsWith(VOID_HULL) || sprites != null
    }

    /** Une livrée : couleurs de coque, d'accent, de verrière et de flamme, son prix en cristaux, sa condition. */
    class Skin(val name: SfText, val hull: String, val accent: String, val glass: String, val flame: String, val price: Int,
               val lock: Int = 0, val rainbow: Boolean = false)

    companion object {
        val FACTIONS = arrayOf("", "_steam", "_flora", "_bio", "_hell", "_cyber")
        /** Le peuple de chaque mission, dans l'ordre. */
        val MISSION_FACTIONS = arrayOf("", "_steam", "*", "_flora", "_bio", "_hell", "_cyber", "*", "_cyber", "_bio", "_steam", "*", "*", "*")

        /** Les couleurs des éclats du prisme, du rouge au violet. */
        val RAINBOW_COLORS = intArrayOf(PxPal.RED, PxPal.ORANGE, PxPal.YELLOW, PxPal.LIME, PxPal.CYAN, PxPal.SKY, PxPal.VIOLET)
        /** Le dégradé de chaque gemme, dans l'ordre des armes. */
        private val GEM_RAMPS = arrayOf("fire", "blue", "green", "teal", "ice", "purple", "sun", "white")
        /** Les icônes des armes : mitraille, laser, missiles, onde, foudre, prisme, nova, lames. */
        private val ICONS = arrayOf(
            arrayOf("#.#.#", "#.#.#", ".###.", "..#..", "..#.."),
            arrayOf("..#..", ".###.", ".###.", ".###.", "..#.."),
            arrayOf("..###", "...##", "..#.#", ".#...", "#...."),
            arrayOf(".###.", "#...#", ".###.", "#...#", "....."),
            arrayOf("...##", "..##.", ".###.", ".##..", "##..."),
            arrayOf("..#..", ".#.#.", ".#.#.", "#...#", "#####"),
            arrayOf("..#..", "#.#.#", ".###.", "#.#.#", "..#.."),
            arrayOf(".##..", "#...#", "#...#", "#...#", "..##.")
        )

        /** Ce qui reste caché au hangar tant que toutes les missions ne sont pas finies, ou toutes au rang A. */
        const val LOCK_CLEAR = 1; const val LOCK_RANK = 2
        private val RAINBOW = arrayOf("red", "fire", "gold", "green", "teal", "blue", "purple", "rose")
        /** L'image vide, en attendant que le vaisseau soit habillé (ou quand le pack n'est pas chargé, dans certains tests). */
        private val EMPTY = PxSprite(1, 1, IntArray(1))

        /** Les coques du hangar, toutes tirées du pack : les chasseurs gris-bleu (le premier est offert), puis les argentés. */
        val HULLS = arrayOf(
            Hull(SfText.HULL_1, "greyblue_01", 0), Hull(SfText.HULL_2, "greyblue_02", 2500), Hull(SfText.HULL_3, "greyblue_03", 4000),
            Hull(SfText.HULL_4, "greyblue_04", 6000), Hull(SfText.HULL_5, "greyblue_05", 8000), Hull(SfText.HULL_6, "greyblue_06", 11000),
            Hull(SfText.HULL_7, "metalic_01", 3000), Hull(SfText.HULL_8, "metalic_02", 5000), Hull(SfText.HULL_9, "metalic_03", 7000),
            Hull(SfText.HULL_10, "metalic_04", 9000), Hull(SfText.HULL_11, "metalic_05", 12000), Hull(SfText.HULL_12, "metalic_06", 15000, LOCK_CLEAR),
            // La version Void : quatre coques Void bien distinctes (moteur et arme différents) mêlées à nos anciennes
            // coques, qui grandissent avec l'arme (sa demande du 23/11 : « retrouver nos anciens designs, et mixer les deux »).
            Hull(SfText.VHULL_1, "${VOID_HULL}base:canon", 0), Hull(SfText.VHULL_2, "", 2500, sprites = Array(5) { "player${it + 1}" }),
            Hull(SfText.VHULL_3, "${VOID_HULL}pulse:zappeur", 4000),
            Hull(SfText.VHULL_4, "", 5000, sprites = three("raptor")), Hull(SfText.VHULL_5, "${VOID_HULL}rafale:roquettes", 7000),
            Hull(SfText.VHULL_6, "", 8000, sprites = three("lance")),
            Hull(SfText.VHULL_7, "${VOID_HULL}turbo:gros", 11000), Hull(SfText.VHULL_8, "", 13000, sprites = three("bastion")),
            Hull(SfText.VHULL_9, "", 16000, LOCK_CLEAR, sprites = three("saucer"))
        )
        /** Les trois tailles d'une ancienne coque sur les cinq niveaux d'arme. */
        private fun three(n: String) = arrayOf(n + "1", n + "1", n + "2", n + "2", n + "3")
        /** Le rang de la première coque Void dans [HULLS] (offerte). */
        const val FIRST_VOID = 12
        private const val VOID_HULL = "void:"

        /** Les peuples dans la version Void : trois peuples des packs, trois autres repeints ([VOID_COATS]). */
        private val VOID_PEOPLES = mapOf("" to "klaed", "_steam" to "nautolan", "_flora" to "nairan", "_bio" to "nairan", "_hell" to "klaed", "_cyber" to "nautolan")
        private val VOID_COATS = mapOf("_bio" to 0xFFB55088.toInt(), "_hell" to 0xFF5A6988.toInt(), "_cyber" to 0xFF0099DB.toInt())
        /** La couleur du mi-boss de chaque peuple (un grand vaisseau d'une autre mission, à ses couleurs). */
        private val VOID_MARKS = mapOf("" to 0xFFD04040.toInt(), "_steam" to 0xFFF69508.toInt(), "_flora" to 0xFF63C74D.toInt(),
            "_bio" to 0xFFB55088.toInt(), "_hell" to 0xFF5A6988.toInt(), "_cyber" to 0xFF0099DB.toInt())
        /** Le dessin de chaque rôle, dans l'ordre de [ROLE_NAMES] : chasseur, torpilleur (le plus large), éclaireur (le plus fin)… */
        private val VOID_ROLES = arrayOf("chasseur", "torpilleur", "eclaireur", "fregate", "bombardier", "soutien")
        /** Les grands vaisseaux, du plus petit au plus grand : les boss 1 à 6, puis 7 à 12 repeints. */
        private val VOID_BOSSES = arrayOf("klaed" to "croiseur", "nairan" to "croiseur", "nautolan" to "croiseur",
            "nairan" to "cuirasse", "nautolan" to "cuirasse", "klaed" to "cuirasse")
        private val VOID_BOSS_COATS = intArrayOf(0xFFE8B030.toInt(), 0xFF20B0A0.toInt(), 0xFFB02040.toInt(), 0xFF80C8F0.toInt(),
            0xFF8050D0.toInt(), 0xFF404858.toInt())

        /** La couleur des mines de chaque famille : 1 bleu, 2 rose, 3 vert, 4 orange, 5 rouge (les cinq tirs du pack). */
        private val MINE_COLOR = mapOf("red" to 5, "orange" to 4, "green" to 3, "purple" to 2, "darkgrey" to 5, "blue" to 1)
        // Les couleurs qui distinguent les appareils sans dessin à eux dans le pack.
        private const val SPINNER_COAT = 0xFFFFD75E.toInt()
        private const val CARRIER_COAT = 0xFFE8C898.toInt()
        private const val SHIELDER_COAT = 0xFF1FA8A0.toInt()
        private const val FREIGHTER_COAT = 0xFF8A5A34.toInt()

        /** Les peuples des missions et leur famille de couleur dans le pack. */
        private val FAMILIES = mapOf("" to "red", "_steam" to "orange", "_flora" to "green", "_bio" to "purple", "_hell" to "darkgrey", "_cyber" to "blue")
        /** La couleur dont on teint les chars et le mi-boss d'un peuple (rien pour les rouges : celle du pack). */
        private val FAMILY_COLOR = mapOf("orange" to 0xFFF69508.toInt(), "green" to 0xFF63C74D.toInt(), "purple" to 0xFFB55088.toInt(),
            "darkgrey" to 0xFF5A6988.toInt(), "blue" to 0xFF0099DB.toInt())
        /** Les rôles tenus par les dessins du pack, dans l'ordre de [ROLES]. */
        private val ROLE_NAMES = listOf("grunt", "swoop", "diver", "gunner", "sniper", "sower")
        /**
         * Le dessin (1 à 6) de chaque rôle dans chaque famille, choisi d'après la silhouette : la plus massive pour le
         * canonnier, la plus large pour le rapide, la plus fine pour le plongeur. À changer ici pour un autre choix.
         */
        private val ROLES = mapOf(
            "red" to intArrayOf(5, 1, 4, 6, 2, 3), "orange" to intArrayOf(6, 1, 3, 4, 2, 5), "green" to intArrayOf(3, 4, 6, 1, 5, 2),
            "purple" to intArrayOf(2, 5, 6, 1, 4, 3), "darkgrey" to intArrayOf(4, 3, 1, 6, 2, 5), "blue" to intArrayOf(3, 5, 6, 2, 1, 4)
        )
        /** Les boss des missions 1 à 12 : les grands vaisseaux du pack, du plus petit au plus grand. */
        private val BOSS_SHIPS = arrayOf(
            "large_blue_01", "large_red_01", "large_blue_02", "large_seagreen_02", "large_seagreen_04", "large_grey_01",
            "large_grey_02", "large_purple_01", "large_seagreen_03", "large_seagreen_05", "large_green_01", "large_seagreen_01"
        )

        val SKINS = arrayOf(
            Skin(SfText.SKIN_1, "white", "blue", "teal", "hjk", 0),
            Skin(SfText.SKIN_2, "red", "gold", "teal", "9ab", 600),
            Skin(SfText.SKIN_3, "green", "gold", "red", "efg", 600),
            Skin(SfText.SKIN_9, "brown", "gold", "teal", "9ab", 600),
            Skin(SfText.SKIN_4, "purple", "teal", "gold", "nov", 2000),
            Skin(SfText.SKIN_5, "steel", "red", "fire", "89a", 2000),
            Skin(SfText.SKIN_10, "blue", "teal", "gold", "uvk", 2000),
            Skin(SfText.SKIN_6, "ice", "purple", "white", "jk6", 2000),
            Skin(SfText.SKIN_7, "moss", "green", "green", "efg", 2000),
            Skin(SfText.SKIN_11, "rose", "purple", "gold", "mno", 2000),
            Skin(SfText.SKIN_12, "dark", "purple", "fire", "lmn", 10000),
            Skin(SfText.SKIN_8, "gold", "white", "blue", "abc", 10000),
            Skin(SfText.SKIN_13, "white", "red", "teal", "k6c", 10000, LOCK_RANK, true)
        )

        /** Indice (0 à 15) de l'image tournée la plus proche d'une direction de déplacement. */
        fun dir16(vx: Float, vy: Float): Int = (((atan2(vx, -vy) / (PI / 8)).roundToInt() % 16) + 16) % 16

        fun angle(dx: Float, dy: Float) = atan2(dy, dx)
        fun cosf(a: Float) = cos(a)
        fun sinf(a: Float) = sin(a)
    }
}
