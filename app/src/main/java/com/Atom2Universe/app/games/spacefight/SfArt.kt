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
            private val voids: (() -> Pair<PxPack, PxPack>?)? = null,
            /** Les vaisseaux voxel et leurs zones (`vaisseaux/voxels.txt`, `voxels_zones.txt`), lus au premier besoin. */
            private val voxels: (() -> Pair<PxPack, PxPack>?)? = null) {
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
    fun packShip(name: String, coat: Int = 0, trim: Int = 0, flip: Boolean = false, detail: Int = 0): PxSprite? {
        val pack = ships ?: return null
        if (!pack.has(name)) return null
        return packCache.getOrPut("$name|$coat|$trim|$flip|$detail") {
            var s = pack.anim(name).frames[0]
            if (coat != 0 || trim != 0 || detail != 0) s = tintZones(s, zonesOf(name), coat, trim, detail = detail)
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
    private fun voidShip(layers: Array<String>, zoned: Set<String>, coat: Int, trim: Int = 0, flip: Boolean = false, paint: Boolean = false,
                         detail: Int = 0): PxSprite? {
        val (pack, zones) = voidPacks ?: return null
        val key = layers.joinToString("+") + "|$coat|$trim|$flip|$paint|$detail"
        voidCache[key]?.let { return it }
        var px: IntArray? = null; var w = 0; var h = 0
        for (n in layers) {
            if (!pack.has(n)) continue
            var s = pack.anim(n).frames[0]
            // Avec une troisième couleur (le joueur) : le moteur la prend, et les panneaux de la coque prennent le liseré.
            val engine = detail != 0 && "_moteur_" in n
            if (n in zoned && (coat != 0 || trim != 0)) s = tintZones(s, zones.takeIf { it.has(n + "_zones") }?.anim(n + "_zones")?.frames?.get(0),
                if (engine) detail else coat, trim, paint, panels = detail != 0 && !engine)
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

    /**
     * [detail] : la troisième couleur de la livrée, posée sur la structure (zone 4) ; ses pixels les plus sombres (le
     * contour, les creux) gardent leur noirceur. [panels] : sur une coque d'une seule couleur (Void), ses pixels déjà
     * colorés au départ (panneaux, hublots peints) prennent le liseré, et ses blancs purs restent des reflets.
     */
    private fun tintZones(s: PxSprite, zones: PxSprite?, coat: Int, trim: Int, paint: Boolean = false, exact: Boolean = false,
                          detail: Int = 0, panels: Boolean = false): PxSprite {
        if (zones == null) return s
        val px = s.px.copyOf()
        val zz = IntArray(px.size) { zones.px[it] and 0xFFFFFF }
        if (panels && trim != 0) for (i in px.indices) if (px[i] != 0 && zz[i] == 1 && satOf(px[i]) > .3f) zz[i] = 5
        val t = FloatArray(3)
        for ((zone, target) in arrayOf(1 to coat, 5 to trim)) {
            if (target == 0) continue
            // La couleur moyenne de la zone : teinte (moyenne circulaire pondérée par la saturation), saturation, clarté.
            var cx = 0.0; var cy = 0.0; var ss = 0f; var vv = 0f; var n = 0
            for (i in px.indices) if (px[i] != 0 && zz[i] == zone) {
                PxColor.hsv(px[i]) { h -> cx += cos(h[0] * 2 * PI) * h[1]; cy += sin(h[0] * 2 * PI) * h[1]; ss += h[1]; vv += h[2] }
                n++
            }
            if (n == 0) continue
            val base = ((atan2(cy, cx) / (2 * PI) + 1.0) % 1.0).toFloat()
            PxColor.hsv(target) { h -> t[0] = h[0]; t[1] = h[1]; t[2] = h[2] }
            val sk = (t[1] / max(.05f, ss / n)).coerceIn(.1f, 1.3f)
            val vk = (t[2] / max(.05f, vv / n)).coerceIn(.6f, 1.25f)
            // [paint] : la couleur est posée telle quelle, seule la clarté du dessin reste (une coque blanche prend la livrée).
            // [exact] : la zone prend la couleur visée, sa clarté moyenne comprise ; chaque pixel garde son écart (ombre, reflet).
            val mv = max(.05f, vv / n)
            for (i in px.indices) if (px[i] != 0 && zz[i] == zone) {
                px[i] = if (exact) PxColor.hsv(px[i]) { h -> h[0] = t[0]; h[1] = t[1]; h[2] = (h[2] / mv * t[2]).coerceAtMost(1f) }
                    else if (paint) PxColor.hsv(px[i]) { h ->
                        val shine = panels && h[2] > .92f && h[1] < .12f
                        h[0] = t[0]; h[1] = t[1] * (if (shine) .3f else .85f); h[2] = (h[2] * vk).coerceAtMost(1f)
                    }
                    else PxColor.hsv(px[i]) { h -> h[0] = h[0] - base + t[0]; h[1] *= sk; h[2] *= vk }
            }
        }
        if (detail != 0) {
            // La structure : sa clarté moyenne (hors pixels sombres) va vers celle de la couleur visée.
            var vv = 0f; var n = 0
            for (i in px.indices) if (px[i] != 0 && zz[i] == 4) { val v = valueOf(px[i]); if (v >= DARK) { vv += v; n++ } }
            PxColor.hsv(detail) { h -> t[0] = h[0]; t[1] = h[1]; t[2] = h[2] }
            val vk = if (n == 0) 1f else (t[2] / max(.05f, vv / n)).coerceIn(.5f, 2.4f)
            for (i in px.indices) if (px[i] != 0 && zz[i] == 4) px[i] = PxColor.hsv(px[i]) { h ->
                h[0] = t[0]
                if (h[2] < DARK) h[1] = t[1] * .35f else { h[1] = t[1]; h[2] = (h[2] * vk).coerceAtMost(1f) }
            }
        }
        return PxSprite(s.w, s.h, px)
    }

    private fun satOf(c: Int): Float { var r = 0f; PxColor.hsv(c) { h -> r = h[1] }; return r }
    private fun valueOf(c: Int): Float { var r = 0f; PxColor.hsv(c) { h -> r = h[2] }; return r }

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

    // ── La collection « Voxel » (tools/spacefight/convertir_voxels.py) : chaque coque est dessinée sous plusieurs
    // angles de roulis, du virage à droite au virage à gauche ; le milieu de chaque image est le point de touche.
    private val voxelPacks: Pair<PxPack, PxPack>? by lazy { voxels?.invoke() }
    private val voxelCache = HashMap<String, Array<PxSprite>>()
    private val voxelFlameCache = HashMap<String, Array<IntArray>>()
    /** Les images de roulis du vaisseau porté, une suite par teinte de la livrée ; null pour une coque sans roulis. */
    private var rolls: Array<Array<PxSprite>>? = null
    /** Pour chaque image de roulis, les réacteurs (x, y à la suite) où s'accrochent les flammes. */
    private var rollFlames: Array<IntArray>? = null

    /** Le vaisseau du plus nu (arme au niveau 1) au plus armé (niveau 5). */
    val ship: Array<PxSprite> get() = frames[0]

    /** L'image du vaisseau pour un niveau d'arme, à l'instant [t] (les livrées animées changent de teinte). */
    fun shipAt(power: Int, t: Float): PxSprite = frames[if (frames.size == 1) 0 else (t * 8f).toInt().mod(frames.size)][power - 1]

    /**
     * Le vaisseau du joueur et ses flammes, centré sur ([x], [y]) : le point de touche. [roll] va de -1 (virage à
     * gauche) à 1 (virage à droite) ; seules les coques voxel s'y penchent.
     */
    fun drawShip(s: PxScreen, x: Float, y: Float, power: Int, t: Float, roll: Float = 0f) {
        val f = flame[(t * 30f).toInt() and 1]
        val r = rolls
        if (r != null) {
            val set = r[if (r.size == 1) 0 else (t * 8f).toInt().mod(r.size)]
            // Les images vont du vaisseau penché d'un côté à l'autre : la première est celle d'un virage à droite.
            val i = ((1f - roll.coerceIn(-1f, 1f)) * .5f * (set.size - 1)).roundToInt()
            val sp = set[i]
            val x0 = (x - sp.w / 2f).roundToInt(); val y0 = (y - sp.h / 2f).roundToInt()
            rollFlames?.getOrNull(i)?.let { a -> var q = 0; while (q + 1 < a.size) { s.blit(f, x0 + a[q] - 1, y0 + a[q + 1]); q += 2 } }
            s.blit(sp, x0, y0)
            return
        }
        val ship = shipAt(power, t)
        val ix = x.roundToInt(); val fy = y.roundToInt() + (ship.h + 1) / 2 - 1
        s.blit(f, ix - 5, fy); s.blit(f, ix + 3, fy)
        s.blitC(ship, x, y)
    }

    /** Les images de roulis de la coque voxel [name] dans la livrée [skin], son liseré de la couleur [accent]. */
    private fun voxelShip(name: String, skin: Int, accent: String): Array<PxSprite>? {
        val (pack, zones) = voxelPacks ?: return null
        if (!pack.has(name)) return null
        return voxelCache.getOrPut("$name|$skin|$accent") {
            // La première livrée garde les couleurs du modèle ; les autres posent leur vraie couleur sur la coque (teinte,
            // vivacité et clarté), les ombres du modèle gardées : une livrée pastel reste pastel sur une coque kaki.
            val coat = skinCoat(skin, accent); val trim = skinTrim(skin, accent)
            val src = pack.anim(name).frames
            val z = zones.takeIf { it.has(name + "_zones") }?.anim(name + "_zones")?.frames
            Array(src.size) { i -> if ((coat != 0 || trim != 0) && z != null) tintZones(src[i], z[i], coat, trim, exact = true) else src[i] }
        }
    }

    /** Les réacteurs de la coque voxel [name] sur chaque image : les pixels de la zone 6. */
    private fun voxelFlames(name: String): Array<IntArray> = voxelFlameCache.getOrPut(name) {
        val z = voxelPacks?.second?.takeIf { it.has(name + "_zones") }?.anim(name + "_zones")?.frames ?: return@getOrPut arrayOf()
        Array(z.size) { i ->
            val s = z[i]; val out = ArrayList<Int>()
            for (p in s.px.indices) if (s.px[p] != 0 && s.px[p] and 0xFFFFFF == 6) { out.add(p % s.w); out.add(p / s.w) }
            out.toIntArray()
        }
    }

    /** Habille le vaisseau : [hullIndex] dans [HULLS], [skinIndex] dans [SKINS]. */
    fun dress(hullIndex: Int, skinIndex: Int) {
        hull = hullIndex.coerceIn(0, HULLS.size - 1)
        val si = skinIndex.coerceIn(0, SKINS.size - 1)
        val k = SKINS[si]
        val pack = HULLS[hull].pack
        rolls = null; rollFlames = null
        if (pack.startsWith(VOXEL_HULL)) {
            val name = pack.removePrefix(VOXEL_HULL)
            val sets = if (k.rainbow) Array(RAINBOW.size) { voxelShip(name, si, RAINBOW[it]) } else arrayOf(voxelShip(name, si, k.accent))
            if (sets.all { it != null }) {
                val r = Array(sets.size) { sets[it]!! }
                rolls = r; rollFlames = voxelFlames(name)
                frames = Array(r.size) { c -> Array(5) { r[c][r[c].size / 2] } }
                flame = arrayOf(flame(5, k.flame), flame(3, k.flame))
                return
            }
        }
        // La livrée teint la coque et le liseré ; la première garde les couleurs du pack.
        val old = HULLS[hull].sprites
        fun level(n: Int, accent: String) = if (old != null) sheet.variant(old[n], k.hull, accent, k.glass) else livery(pack, si, accent)
        frames = if (k.rainbow) Array(RAINBOW.size) { c -> Array(5) { level(it, RAINBOW[c]) } } else arrayOf(Array(5) { level(it, k.accent) })
        flame = arrayOf(flame(5, k.flame), flame(3, k.flame))
    }

    /** Une coque du pack dans la livrée [skin], son liseré de la couleur [accent]. */
    private fun livery(pack: String, skin: Int, accent: String): PxSprite {
        // Les dessins du pack n'ont que quelques pixels de liseré (aucun sur la coque Void) : la livrée arc-en-ciel teint toute la coque.
        val coat = skinCoat(skin, accent); val trim = skinTrim(skin, accent)
        if (pack.startsWith(VOXEL_HULL)) return voxelShip(pack.removePrefix(VOXEL_HULL), skin, accent)?.let { it[it.size / 2] } ?: EMPTY
        if (pack.startsWith(VOID_HULL)) {
            // Une coque Void : le moteur, l'arme sous la coque, puis la coque ; la livrée teint la coque et le moteur.
            val (engine, gun) = pack.removePrefix(VOID_HULL).split(':')
            return voidShip(arrayOf("void_joueur_moteur_$engine", "void_joueur_arme_$gun", "void_joueur"), setOf("void_joueur_moteur_$engine", "void_joueur"),
                coat, trim, paint = true, detail = skinDetail(skin)) ?: EMPTY
        }
        return packShip(pack, coat, trim, detail = skinDetail(skin)) ?: EMPTY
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
        /** La collection de la coque : 0 le pack habituel, 1 la version Void (Void ou ancienne), 2 les voxels. Le hangar ne montre que celle choisie. */
        val style: Int get() = when { pack.startsWith(VOXEL_HULL) -> STYLE_VOXEL; pack.startsWith(VOID_HULL) || sprites != null -> STYLE_VOID; else -> STYLE_CLASSIC }
    }

    /** Une livrée : couleurs de coque, d'accent, de verrière et de flamme, son prix en cristaux, sa condition. */
    class Skin(val name: SfText, val hull: String, val accent: String, val glass: String, val flame: String, val price: Int,
               val lock: Int = 0, val rainbow: Boolean = false,
               /** La vraie couleur de la coque et du liseré (0 : le ton moyen des dégradés [hull] et [accent], pris dans la palette du jeu). */
               val coat: Int = 0, val trim: Int = 0,
               /** La troisième couleur : la structure des coques du pack, le moteur des coques Void (0 : celle du dessin). */
               val detail: Int = 0)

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
            Hull(SfText.VHULL_9, "", 16000, LOCK_CLEAR, sprites = three("saucer")),
            // La collection Voxel : douze vaisseaux MagicaVoxel, qui se penchent dans les virages (26/11).
            Hull(SfText.XHULL_1, "${VOXEL_HULL}vox_microrecon", 0), Hull(SfText.XHULL_2, "${VOXEL_HULL}vox_runner", 2500),
            Hull(SfText.XHULL_3, "${VOXEL_HULL}vox_transtellar", 3500), Hull(SfText.XHULL_4, "${VOXEL_HULL}vox_racer", 4500),
            Hull(SfText.XHULL_5, "${VOXEL_HULL}vox_camo", 5500), Hull(SfText.XHULL_6, "${VOXEL_HULL}vox_furtive", 6500),
            Hull(SfText.XHULL_7, "${VOXEL_HULL}vox_trooper", 7500), Hull(SfText.XHULL_8, "${VOXEL_HULL}vox_intruder", 9000),
            Hull(SfText.XHULL_9, "${VOXEL_HULL}vox_slicer", 10500), Hull(SfText.XHULL_10, "${VOXEL_HULL}vox_warship", 12000),
            Hull(SfText.XHULL_11, "${VOXEL_HULL}vox_striker", 14000), Hull(SfText.XHULL_12, "${VOXEL_HULL}vox_redfighter", 16000, LOCK_CLEAR)
        )
        /** Les trois tailles d'une ancienne coque sur les cinq niveaux d'arme. */
        private fun three(n: String) = arrayOf(n + "1", n + "1", n + "2", n + "2", n + "3")
        /** Le rang de la première coque Void dans [HULLS] (offerte). */
        const val FIRST_VOID = 12
        /** Le rang de la première coque voxel dans [HULLS] (offerte). */
        const val FIRST_VOXEL = 21
        private const val VOID_HULL = "void:"
        private const val VOXEL_HULL = "vox:"
        /** Les collections de vaisseaux, choisies dans les options. */
        const val STYLE_CLASSIC = 0; const val STYLE_VOID = 1; const val STYLE_VOXEL = 2
        /** La première coque (offerte) de chaque collection. */
        val FIRST_OF_STYLE = intArrayOf(0, FIRST_VOID, FIRST_VOXEL)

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
            Skin(SfText.SKIN_2, "red", "gold", "teal", "9ab", 600, detail = rgb(0x6B4A45)),
            Skin(SfText.SKIN_3, "green", "gold", "red", "efg", 600, detail = rgb(0x4F6B5E)),
            Skin(SfText.SKIN_9, "brown", "gold", "teal", "9ab", 600, detail = rgb(0xB8A27A)),
            Skin(SfText.SKIN_4, "purple", "teal", "gold", "nov", 2000, detail = rgb(0x3A3550)),
            Skin(SfText.SKIN_5, "steel", "red", "fire", "89a", 2000, detail = rgb(0x2F3238)),
            Skin(SfText.SKIN_10, "blue", "teal", "gold", "uvk", 2000, detail = rgb(0x2E4A66)),
            Skin(SfText.SKIN_6, "ice", "purple", "white", "jk6", 2000, detail = rgb(0xDDE8F0)),
            Skin(SfText.SKIN_7, "moss", "green", "green", "efg", 2000, detail = rgb(0x55603F)),
            Skin(SfText.SKIN_11, "rose", "purple", "gold", "mno", 2000, detail = rgb(0x7A5C78)),
            Skin(SfText.SKIN_12, "dark", "purple", "fire", "lmn", 10000, detail = rgb(0x24222E)),
            Skin(SfText.SKIN_8, "gold", "white", "blue", "abc", 10000, detail = rgb(0xE8E0C8)),
            Skin(SfText.SKIN_13, "white", "red", "teal", "k6c", 10000, LOCK_RANK, true, detail = rgb(0xE6E6F0)),
            // 26/11 : des couleurs franches, vives et pastel, hors de la palette du jeu (ses dégradés servent aux anciens dessins).
            Skin(SfText.SKIN_19, "red", "sun", "ice", "9ab", 2000, coat = rgb(0xE01E37), trim = rgb(0xFFD23F), detail = rgb(0xF2EDE4)),
            Skin(SfText.SKIN_20, "fire", "blue", "ice", "9ab", 2000, coat = rgb(0xFF7A1A), trim = rgb(0x1E9BFF), detail = rgb(0x2B2F3A)),
            Skin(SfText.SKIN_21, "sun", "dark", "teal", "abc", 2000, coat = rgb(0xFFE14D), trim = rgb(0x2B2B38), detail = rgb(0x4A4A55)),
            Skin(SfText.SKIN_22, "teal", "rose", "white", "uvk", 2000, coat = rgb(0x14C4D8), trim = rgb(0xFF5DA2), detail = rgb(0xF0F4F5)),
            Skin(SfText.SKIN_23, "rose", "mint", "ice", "mno", 2000, coat = rgb(0xE52E9C), trim = rgb(0x7CFFCB), detail = rgb(0x2A2235)),
            Skin(SfText.SKIN_14, "mint", "rose", "teal", "uvk", 2000, coat = rgb(0xA8E6CF), trim = rgb(0xF4A7B9), detail = rgb(0xF5F1E8)),
            Skin(SfText.SKIN_15, "purple", "sun", "ice", "mno", 2000, coat = rgb(0xC3B1E1), trim = rgb(0xFFE9A0), detail = rgb(0xF2EEF8)),
            Skin(SfText.SKIN_16, "sand", "ice", "teal", "9ab", 2000, coat = rgb(0xFFC3A0), trim = rgb(0x8FD3E8), detail = rgb(0xFFF4EA)),
            Skin(SfText.SKIN_17, "candy", "mint", "ice", "mno", 2000, coat = rgb(0xF8B8D4), trim = rgb(0x9EE6E2), detail = rgb(0xFFFFFF)),
            Skin(SfText.SKIN_18, "ice", "sun", "white", "jk6", 2000, coat = rgb(0xAFD8F5), trim = rgb(0xF6D27A), detail = rgb(0xFBFCFF)),
            Skin(SfText.SKIN_24, "steel", "gold", "teal", "hjk", 600, coat = rgb(0x5A6878), trim = rgb(0xD9A441), detail = rgb(0x3A424C)),
            Skin(SfText.SKIN_25, "brown", "bone", "teal", "89a", 600, coat = rgb(0x97452B), trim = rgb(0xD8C8A0), detail = rgb(0x5C4A3E))
        )
        private fun rgb(c: Int) = c or (0xFF shl 24)

        /** L'ordre des livrées au hangar : l'originale, les ternes, les vives, les pastel, puis les précieuses. */
        val SKIN_ORDER = intArrayOf(0, 3, 8, 5, 23, 24, 10, 1, 2, 6, 4, 9, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 7, 11, 12)

        private fun ramp(r: String) = PxPal.of(PxPal.RAMPS.getValue(r)[2])

        /** La couleur de coque de la livrée [skin] (0 : celle du dessin) ; [accent] : la teinte du moment d'une livrée animée. */
        fun skinCoat(skin: Int, accent: String = SKINS[skin].accent): Int {
            val k = SKINS[skin]
            return if (k.rainbow) ramp(accent) else if (skin == 0) 0 else if (k.coat != 0) k.coat else ramp(k.hull)
        }

        /** La couleur du liseré de la livrée [skin] (0 : celle du dessin). */
        fun skinTrim(skin: Int, accent: String = SKINS[skin].accent): Int {
            val k = SKINS[skin]
            return if (skin == 0 && !k.rainbow) 0 else if (k.trim != 0 && !k.rainbow) k.trim else ramp(accent)
        }

        /** La troisième couleur de la livrée [skin] (0 : celle du dessin). */
        fun skinDetail(skin: Int): Int = if (skin == 0) 0 else SKINS[skin].detail

        /** Sous cette clarté, un pixel de structure est un contour ou un creux : il garde sa noirceur. */
        private const val DARK = .23f

        /** Indice (0 à 15) de l'image tournée la plus proche d'une direction de déplacement. */
        fun dir16(vx: Float, vy: Float): Int = (((atan2(vx, -vy) / (PI / 8)).roundToInt() % 16) + 16) % 16

        fun angle(dx: Float, dy: Float) = atan2(dy, dx)
        fun cosf(a: Float) = cos(a)
        fun sinf(a: Float) = sin(a)
    }
}
