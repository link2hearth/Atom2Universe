package com.Atom2Universe.app.games.particules

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * La matière libre du terrain, pixel par pixel (un automate « à la Noita »).
 *
 * La règle de fond : **ce qui chauffe fait monter d'un état, ce qui refroidit fait redescendre**.
 * Solide → liquide → nuage → plasma. La balle, le plasma et la lave chauffent ; la glace refroidit.
 *
 * Chaque matière a son caractère :
 * - [LIQUID] (l'eau, de la couleur de sa brique) tombe, coule et s'étale ; la raquette la récolte ;
 * - [LAVA] coule lentement et fait fondre les pièces qu'elle touche ; au contact de l'eau ou du
 *   froid elle fige en [STONE], et l'eau part en vapeur ;
 * - [ACID] ronge les pièces, la roche et la glace, et s'y consume ; l'eau le dilue ;
 * - [POWDER] tombe en grains et s'entasse ; la moindre flamme la change en plasma, de proche en proche ;
 * - [STONE] : des gravats qui tombent et s'entassent ; en tas, ils renvoient la balle, qui les casse ;
 * - [ICE] : de l'eau gelée par le froid ; elle tient tant qu'elle est portée, renvoie la balle, qui la refait fondre ;
 * - [CLOUD] monte et s'accumule sous ce qui le retient ; le froid le recondense en pluie ;
 * - [PLASMA] crépite un instant : il fait fondre les pièces (même le métal), évapore les liquides,
 *   enflamme le nuage et la poudre.
 *
 * Rien ne se perd. Ce qui tombe tout en bas finit dans la **fournaise** : l'eau et l'acide en
 * remontent en vapeur, la poudre y claque. Ce qui monte tout en haut s'amasse en **nuage
 * d'orage** ([skyCount]), que le jeu décharge en foudre.
 *
 * Les pièces solides sont aussi inscrites dans la grille ([SOLID] + [owner]) : la matière bute
 * dessus, et sait quelle pièce elle touche ([touched], [marks]).
 */
class PaMatter(val w: Int, val h: Int) {
    val kind = ByteArray(w * h)
    /** Couleur de la matière : un indice de [PaArt.TINTS]. */
    val tint = ByteArray(w * h)
    /** Plasma : passes restantes. Nuage : passes avant de pouvoir s'enflammer. Eau : passes avant de pouvoir geler. */
    val life = ByteArray(w * h)
    /** Pour les cases solides : numéro de la pièce + 1. */
    val owner = ShortArray(w * h)
    private val stamp = ByteArray(w * h)
    /** Nombre de cases de matière par ligne : une ligne vide ne coûte rien. */
    val rows = IntArray(h)
    val count = IntArray(KINDS)
    /** Cases de matière libre : à zéro, l'automate dort. */
    var moving = 0; private set
    private var pass: Byte = 1
    private var tickNo = 0
    private var rng = 0x2545F491

    // La raquette, vue par ce qui tombe dessus.
    var padLeft = 0
    var padCols = 0
    var padTops = FloatArray(0)

    /** Ce que la raquette a reçu, par matière, depuis la dernière lecture. */
    val got = IntArray(KINDS)
    /** L'eau reçue par la raquette, comptée par couleur. */
    val gotTint = IntArray(32)
    var steamMade = 0
    var plasmaMade = 0
    var stoneMade = 0
    /** Où il y a eu du plasma depuis la dernière lecture (somme des positions), pour y poser les effets. */
    var plasmaSeen = 0
    var plasmaSumX = 0
    var plasmaSumY = 0
    /** La dernière case de gravats formée, ou -1. */
    var stoneAt = -1
    /** Ce qui est tombé dans la fournaise depuis la dernière lecture, et les dernières colonnes touchées. */
    var sunk = 0
    var sunkLava = 0
    val sinkX = IntArray(16)
    var sinkN = 0; private set
    /** Cases de nuage amassées tout en haut du terrain, et une colonne où il y en a. */
    var skyCount = 0; private set
    var skyX = 0; private set

    /** Pièces touchées par une matière active pendant le dernier [tick], et par quoi ([M_PLASMA], [M_LAVA], [M_ACID]). */
    val touched = IntArray(MAX_TOUCHED)
    var touchedCount = 0; private set
    val marks = ByteArray(MAX_OWNERS)
    /** Pièces froides : elles gèlent l'eau, figent la lave et condensent le nuage. */
    val cold = BooleanArray(MAX_OWNERS)
    /** Pièces que ni la lave ni l'acide n'entament (le métal). */
    val proof = BooleanArray(MAX_OWNERS)

    private fun rnd(): Int { rng = rng xor (rng shl 13); rng = rng xor (rng ushr 17); rng = rng xor (rng shl 5); return rng and 0x7fffffff }

    fun reseed(seed: Int) { rng = seed * 747796405 + 1; if (rng == 0) rng = 1 }

    private fun put(i: Int, k: Byte, t: Byte, l: Byte) {
        val old = kind[i].toInt()
        if (old >= ICE) { rows[i / w]--; count[old]--; moving-- }
        kind[i] = k; tint[i] = t; life[i] = l
        if (k >= ICE) { rows[i / w]++; count[k.toInt()]++; moving++ }
        if (k == PLASMA) { plasmaSeen++; plasmaSumX += i % w; plasmaSumY += i / w }
        else if (k == STONE && old != STONE.toInt()) stoneAt = i
    }

    private fun clear(i: Int) = put(i, EMPTY, 0, 0)

    private fun move(from: Int, to: Int) {
        put(to, kind[from], tint[from], life[from])
        clear(from)
        stamp[to] = pass
    }

    private fun swap(a: Int, b: Int) {
        val k = kind[a]; val t = tint[a]; val l = life[a]
        put(a, kind[b], tint[b], life[b]); put(b, k, t, l)
        stamp[a] = pass; stamp[b] = pass
    }

    private fun mark(id: Int, bit: Int) {
        if (id < 0 || id >= MAX_OWNERS) return
        if (marks[id].toInt() == 0) { if (touchedCount >= MAX_TOUCHED) return; touched[touchedCount++] = id }
        marks[id] = (marks[id].toInt() or bit).toByte()
    }

    /** À appeler une fois [touched] lu. */
    fun clearTouched() {
        for (k in 0 until touchedCount) marks[touched[k]] = 0
        touchedCount = 0
    }

    private fun isCold(j: Int): Boolean {
        val k = kind[j]
        return k == ICE || (k == SOLID && cold[(owner[j] - 1).coerceIn(0, MAX_OWNERS - 1)])
    }

    // ═══ Pièces solides ═══════════════════════════════════════════════════════════════════════

    /** Inscrit une pièce dans la grille. */
    fun solid(shape: PaShape, id: Int, isCold: Boolean = false, isProof: Boolean = false) {
        forEachCell(shape) { i -> put(i, SOLID, 0, 0); owner[i] = (id + 1).toShort() }
        if (id in 0 until MAX_OWNERS) { cold[id] = isCold; proof[id] = isProof }
    }

    /** La pièce fond : une case sur deux devient une goutte (ou un grain) de matière [into], le reste s'efface. */
    fun melt(shape: PaShape, id: Int, into: Byte, color: Int) {
        val mine = (id + 1).toShort()
        // Un peu plus large que la forme : une pièce qui bouge a pu avancer depuis sa dernière inscription.
        val x0 = max(0, floor(shape.minX).toInt() - 2); val x1 = min(w - 1, ceil(shape.maxX).toInt() + 2)
        val y0 = max(0, floor(shape.minY).toInt() - 2); val y1 = min(h - 1, ceil(shape.maxY).toInt() + 2)
        for (y in y0..y1) for (x in x0..x1) {
            val i = y * w + x
            if (kind[i] != SOLID || owner[i] != mine) continue
            owner[i] = 0
            // L'eau d'une pièce qui vient de fondre est tiède : elle ne regèle pas tout de suite.
            if ((x + y) and 1 == 0) put(i, into, color.toByte(), if (into == LIQUID) WARM else if (into == PLASMA) plasmaLife() else 0) else clear(i)
        }
        if (id in 0 until MAX_OWNERS) { cold[id] = false; proof[id] = false }
    }

    /** Range dans [box] (gauche, haut, droite, bas) les cases que couvre la forme. */
    fun boxOf(shape: PaShape, box: IntArray) {
        box[0] = max(0, floor(shape.minX).toInt()); box[2] = min(w - 1, ceil(shape.maxX).toInt())
        box[1] = max(0, floor(shape.minY).toInt()); box[3] = min(h - 1, ceil(shape.maxY).toInt())
    }

    /**
     * Une pièce a bougé : ses cases quittent [box] (là où elle était inscrite) pour sa forme
     * d'aujourd'hui, et [box] est mis à jour. La matière qu'elle recouvre n'est pas perdue : elle
     * passe dans les cases que la pièce vient de libérer, comme si la pièce la traversait.
     */
    fun shift(shape: PaShape, id: Int, box: IntArray) {
        val mine = (id + 1).toShort()
        var freed = 0
        for (y in box[1]..box[3]) for (x in box[0]..box[2]) {
            val i = y * w + x
            if (kind[i] != SOLID || owner[i] != mine) continue
            owner[i] = 0; clear(i)
            if (freed < SHIFT_MAX) shiftFreed[freed++] = i
        }
        boxOf(shape, box)
        var moved = 0
        for (y in box[1]..box[3]) for (x in box[0]..box[2]) {
            if (!shape.contains(x + .5f, y + .5f)) continue
            val i = y * w + x
            val k = kind[i]
            if (k == SOLID) continue
            if (k != EMPTY && moved < SHIFT_MAX) { shiftKind[moved] = k; shiftTint[moved] = tint[i]; shiftLife[moved] = life[i]; moved++ }
            put(i, SOLID, 0, 0); owner[i] = mine
        }
        var f = 0
        for (m in 0 until moved) {
            while (f < freed && kind[shiftFreed[f]] != EMPTY) f++
            if (f >= freed) break
            put(shiftFreed[f], shiftKind[m], shiftTint[m], shiftLife[m]); stamp[shiftFreed[f]] = pass
            f++
        }
    }

    /** Retire de la grille une pièce qui s'en va sans fondre (elle sort du terrain). */
    fun erase(id: Int, box: IntArray) {
        val mine = (id + 1).toShort()
        for (y in box[1]..box[3]) for (x in box[0]..box[2]) {
            val i = y * w + x
            if (kind[i] == SOLID && owner[i] == mine) { owner[i] = 0; clear(i) }
        }
    }

    private val shiftFreed = IntArray(SHIFT_MAX)
    private val shiftKind = ByteArray(SHIFT_MAX); private val shiftTint = ByteArray(SHIFT_MAX); private val shiftLife = ByteArray(SHIFT_MAX)

    /** Remplit une forme de matière libre (réservoirs et poches des niveaux). */
    fun fill(shape: PaShape, k: Byte, color: Int) {
        forEachCell(shape) { i -> if (kind[i] == EMPTY) put(i, k, color.toByte(), 0) }
    }

    private inline fun forEachCell(shape: PaShape, action: (Int) -> Unit) {
        val x0 = max(0, floor(shape.minX).toInt()); val x1 = min(w - 1, ceil(shape.maxX).toInt())
        val y0 = max(0, floor(shape.minY).toInt()); val y1 = min(h - 1, ceil(shape.maxY).toInt())
        for (y in y0..y1) for (x in x0..x1) if (shape.contains(x + .5f, y + .5f)) action(y * w + x)
    }

    // ═══ La balle ═════════════════════════════════════════════════════════════════════════════

    /**
     * La balle passe et chauffe : dans son disque, les liquides deviennent nuage, la poudre
     * s'enflamme et le nuage prêt devient plasma. Une balle chargée laisse en plus une traînée
     * dans le vide derrière elle : [trail] vaut [PLASMA] ou [LAVA] ([EMPTY] : rien).
     */
    fun stir(cx: Float, cy: Float, radius: Float, trail: Byte = EMPTY) {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, ceil(cx + radius).toInt())
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        for (y in y0..y1) {
            if (rows[y] == 0 && trail == EMPTY) continue
            for (x in x0..x1) {
                val ddx = x + .5f - cx; val ddy = y + .5f - cy
                if (ddx * ddx + ddy * ddy > r2) continue
                val i = y * w + x
                when (kind[i]) {
                    LIQUID, ACID -> { put(i, CLOUD, tint[i], STEAM_WAIT); steamMade++ }
                    // Une balle de lave n'évapore pas sa propre traînée.
                    LAVA -> if (trail != LAVA) { put(i, CLOUD, tint[i], STEAM_WAIT); steamMade++ }
                    POWDER -> { put(i, PLASMA, FIRE_TINT, plasmaLife()); plasmaMade++ }
                    CLOUD -> if (life[i].toInt() == 0) { put(i, PLASMA, tint[i], plasmaLife()); plasmaMade++ }
                    EMPTY -> if (trail == PLASMA) { if ((rnd() and 3) == 0) put(i, PLASMA, FIRE_TINT, (8 + rnd() % 10).toByte()) }
                             else if (trail == LAVA && (rnd() and 7) == 0) put(i, LAVA, LAVA_TINT, 0)
                    else -> Unit
                }
            }
        }
    }

    /** Une balle givrante passe : autour d'elle l'eau et l'acide gèlent, la lave fige, le nuage retombe en pluie. */
    fun chill(cx: Float, cy: Float, radius: Float) {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, ceil(cx + radius).toInt())
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        for (y in y0..y1) {
            if (rows[y] == 0) continue
            for (x in x0..x1) {
                val ddx = x + .5f - cx; val ddy = y + .5f - cy
                if (ddx * ddx + ddy * ddy > r2) continue
                val i = y * w + x
                when (kind[i]) {
                    LIQUID, ACID -> put(i, ICE, ICE_TINT, 0)
                    LAVA -> { put(i, STONE, STONE_TINT, 0); stoneMade++ }
                    CLOUD -> put(i, LIQUID, tint[i], WARM)
                    else -> Unit
                }
            }
        }
    }

    /** Une giclée de matière [k] dans le vide autour d'un point (balle acide, balle explosive). */
    fun splash(cx: Float, cy: Float, radius: Float, k: Byte, color: Int) {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, ceil(cx + radius).toInt())
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        for (y in y0..y1) for (x in x0..x1) {
            val ddx = x + .5f - cx; val ddy = y + .5f - cy
            if (ddx * ddx + ddy * ddy > r2 || (x + y) and 1 != 0) continue
            val i = y * w + x
            if (kind[i] != EMPTY) continue
            put(i, k, color.toByte(), if (k == PLASMA) plasmaLife() else 0)
            if (k == PLASMA) plasmaMade++
        }
    }

    /**
     * La balle rencontre-t-elle de la matière dure (glace, gravats) ? Rend le nombre de cases dures
     * dans son disque et range dans [out] la normale qui l'en écarte (du tas vers la balle).
     */
    fun bump(cx: Float, cy: Float, radius: Float, out: PaHit): Int {
        if (count[ICE.toInt()] + count[STONE.toInt()] == 0) return 0
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, ceil(cx + radius).toInt())
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        var n = 0; var sx = 0f; var sy = 0f
        for (y in y0..y1) {
            if (rows[y] == 0) continue
            for (x in x0..x1) {
                val ddx = x + .5f - cx; val ddy = y + .5f - cy
                if (ddx * ddx + ddy * ddy > r2) continue
                val k = kind[y * w + x]
                if (k == ICE || k == STONE) { n++; sx += ddx; sy += ddy }
            }
        }
        if (n > 0) {
            val len = sqrt(sx * sx + sy * sy)
            if (len > 1e-4f) { out.nx = -sx / len; out.ny = -sy / len } else { out.nx = 0f; out.ny = -1f }
        }
        return n
    }

    /** La balle casse la matière dure qu'elle touche : la glace refond en eau, les gravats s'effritent. Rend le nombre de cases cassées. */
    fun carve(cx: Float, cy: Float, radius: Float): Int {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, ceil(cx + radius).toInt())
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, ceil(cy + radius).toInt())
        val r2 = radius * radius
        var n = 0
        for (y in y0..y1) {
            if (rows[y] == 0) continue
            for (x in x0..x1) {
                val ddx = x + .5f - cx; val ddy = y + .5f - cy
                if (ddx * ddx + ddy * ddy > r2) continue
                val i = y * w + x
                if (kind[i] == ICE) { put(i, LIQUID, tint[i], WARM); n++ } else if (kind[i] == STONE) { clear(i); n++ }
            }
        }
        return n
    }

    private fun plasmaLife(): Byte = (26 + rnd() % 30).toByte()

    // ═══ Un battement (60 par seconde) ════════════════════════════════════════════════════════

    fun tick() {
        clearTouched()
        tickNo++
        if (moving == 0) return
        // Ce qui tombe avance de deux cases par battement (la lave, d'une seule) ; le plasma se propage de deux.
        repeat(2) { nextPass(); fallPass(it == 0) }
        if (tickNo and 1 == 0) { nextPass(); cloudPass() }
        repeat(2) { nextPass(); plasmaPass() }
        collectOnPaddle()
    }

    private fun nextPass() { pass = if (pass.toInt() == 100) 1 else (pass + 1).toByte() }

    /** Hauteur du dessus de la raquette dans la colonne [x], ou une valeur immense hors de la raquette. */
    private fun padTop(x: Int): Float {
        val i = x - padLeft
        return if (i < 0 || i >= padCols) 1e9f else padTops[i]
    }

    /** La case voisine numéro [n] (gauche, droite, dessus, dessous), ou -1 hors du terrain. */
    private fun near(i: Int, x: Int, y: Int, n: Int): Int = when (n) {
        0 -> if (x > 0) i - 1 else -1
        1 -> if (x < w - 1) i + 1 else -1
        2 -> if (y > 0) i - w else -1
        else -> if (y < h - 1) i + w else -1
    }

    /** Tout ce qui tombe : glace qui n'est plus portée, gravats, poudre, eau, lave, acide. */
    private fun fallPass(first: Boolean) {
        for (y in h - 1 downTo 0) {
            if (rows[y] == 0) continue
            val ltr = (pass + y) and 1 == 0
            val row = y * w
            for (k in 0 until w) {
                val x = if (ltr) k else w - 1 - k
                val i = row + x
                val kd = kind[i]
                if (kd < ICE || kd > ACID || stamp[i] == pass) continue
                if (kd == LAVA) { if (reactLava(i, x, y)) continue; if (!first) continue }
                else if (kd == ACID) { if (reactAcid(i, x, y)) continue }
                if (y == h - 1) { sink(i, x, kd); continue }
                if (y + 1 >= PAD_ROW && y + 1.5f >= padTop(x) && y < PAD_BOTTOM) { got[kd.toInt()]++; if (kd == LIQUID) gotTint[tint[i].toInt() and 31]++; clear(i); continue }
                val d = i + w
                val below = kind[d]
                if (below == EMPTY) { move(i, d); continue }
                if (below >= CLOUD) { swap(i, d); continue }
                // La glace ne coule pas : posée, elle reste où elle est.
                if (kd == ICE) continue
                val grain = kd <= POWDER
                // Un grain coule au fond d'un liquide.
                if (grain && below >= LIQUID) { swap(i, d); continue }
                val dir = if (rnd() and 1 == 0) -1 else 1
                if (slide(i, x, dir, w) || slide(i, x, -dir, w)) continue
                if (grain) continue
                if (kd == LIQUID) { if (life[i] > 0) life[i]--; if (freeze(i, x, y)) continue }
                // La lave est visqueuse : elle s'étale deux fois moins vite.
                if (kd == LAVA && rnd() and 1 == 0) continue
                if (spread(i, x, dir) || spread(i, x, -dir)) continue
            }
        }
    }

    /** Tout en bas, la fournaise : l'eau, l'acide et la glace y repartent à moitié en vapeur, la poudre y claque. */
    private fun sink(i: Int, x: Int, kd: Byte) {
        sunk++
        sinkX[sinkN and 15] = x; sinkN++
        when (kd) {
            LIQUID, ACID, ICE -> if (rnd() and 1 == 0) { put(i, CLOUD, if (kd == ICE) ICE_TINT else tint[i], STEAM_WAIT); stamp[i] = pass; steamMade++ } else clear(i)
            POWDER -> { put(i, PLASMA, FIRE_TINT, plasmaLife()); stamp[i] = pass; plasmaMade++ }
            LAVA -> { sunkLava++; clear(i) }
            else -> clear(i)
        }
    }

    /** La première case de pièce solide sous ([x], [y0]), ou -1. */
    fun firstSolidBelow(x: Int, y0: Int): Int {
        if (x < 0 || x >= w) return -1
        for (y in max(0, y0) until h) if (kind[y * w + x] == SOLID) return y * w + x
        return -1
    }

    /** L'orage se décharge : retire [n] cases du nuage amassé en haut, en commençant autour de la colonne [x]. */
    fun drainSky(n: Int, x: Int) {
        var left = n
        for (d in 0 until w) {
            for (side in 0..1) {
                if (d == 0 && side == 1) continue
                val xx = if (side == 0) x - d else x + d
                if (xx < 0 || xx >= w) continue
                for (y in 0 until SKY_BAND) {
                    val i = y * w + xx
                    if (kind[i] == CLOUD) { clear(i); if (--left <= 0) { skyCount = 0; return } }
                }
            }
        }
        skyCount = 0
    }

    /** Trace un trait de plasma (la foudre) dans le vide et le nuage. */
    fun bolt(x0: Float, y0: Float, x1: Float, y1: Float) {
        val steps = max(1, max(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0)).toInt())
        for (k in 0..steps) {
            val x = (x0 + (x1 - x0) * k / steps).toInt(); val y = (y0 + (y1 - y0) * k / steps).toInt()
            if (x < 0 || x >= w || y < 0 || y >= h) continue
            val i = y * w + x
            if (kind[i] == EMPTY || kind[i] == CLOUD) put(i, PLASMA, FIRE_TINT, (12 + rnd() % 12).toByte())
        }
    }

    /** De l'eau posée contre du froid gèle. */
    private fun freeze(i: Int, x: Int, y: Int): Boolean {
        if (life[i] > 0) return false
        for (n in 0..3) {
            val j = near(i, x, y, n)
            if (j < 0 || !isCold(j)) continue
            if (rnd() % 10 != 0) return false
            put(i, ICE, ICE_TINT, 0)
            return true
        }
        return false
    }

    /** La lave et ses voisines. Rend vrai si cette case n'est plus de la lave. */
    private fun reactLava(i: Int, x: Int, y: Int): Boolean {
        for (n in 0..3) {
            val j = near(i, x, y, n)
            if (j < 0) continue
            when (kind[j]) {
                SOLID -> {
                    val id = owner[j] - 1
                    if (id < 0 || id >= MAX_OWNERS) continue
                    if (cold[id]) { put(i, STONE, STONE_TINT, 0); stamp[i] = pass; stoneMade++; return true }
                    if (!proof[id]) mark(id, M_LAVA)
                }
                ICE -> { put(i, STONE, STONE_TINT, 0); stamp[i] = pass; stoneMade++; return true }
                LIQUID -> {
                    put(j, CLOUD, tint[j], STEAM_WAIT); stamp[j] = pass; steamMade++
                    put(i, STONE, STONE_TINT, 0); stamp[i] = pass; stoneMade++
                    return true
                }
                ACID -> { put(j, CLOUD, tint[j], STEAM_WAIT); stamp[j] = pass; steamMade++ }
                POWDER -> { put(j, PLASMA, FIRE_TINT, plasmaLife()); stamp[j] = pass; plasmaMade++ }
                else -> Unit
            }
        }
        return false
    }

    /** L'acide et ses voisines. Rend vrai si cette case n'est plus de l'acide. */
    private fun reactAcid(i: Int, x: Int, y: Int): Boolean {
        for (n in 0..3) {
            val j = near(i, x, y, n)
            if (j < 0) continue
            when (kind[j]) {
                SOLID -> {
                    val id = owner[j] - 1
                    if (id < 0 || id >= MAX_OWNERS || proof[id]) continue
                    mark(id, M_ACID)
                    if (rnd() % 6 == 0) { clear(i); return true }
                }
                STONE, ICE -> { clear(j); clear(i); return true }
                LIQUID -> if (rnd() and 3 == 0) { put(i, LIQUID, tint[j], 0); stamp[i] = pass; return true }
                else -> Unit
            }
        }
        return false
    }

    /** Glisse en biais vers la ligne [step] (w : dessous, -w : dessus), si le passage n'est pas un coin fermé. */
    private fun slide(i: Int, x: Int, dir: Int, step: Int): Boolean {
        val nx = x + dir
        if (nx < 0 || nx >= w) return false
        if (kind[i + dir] == SOLID) return false
        val to = i + step + dir
        if (kind[to] != EMPTY) return false
        move(i, to)
        return true
    }

    private fun spread(i: Int, x: Int, dir: Int): Boolean {
        val nx = x + dir
        if (nx < 0 || nx >= w || kind[i + dir] != EMPTY) return false
        move(i, i + dir)
        return true
    }

    private fun cloudPass() {
        var sky = 0
        for (y in 0 until h) {
            if (rows[y] == 0) continue
            val ltr = (pass + y) and 1 == 0
            val row = y * w
            for (k in 0 until w) {
                val x = if (ltr) k else w - 1 - k
                val i = row + x
                if (kind[i] != CLOUD || stamp[i] == pass) continue
                if (life[i] > 0) life[i]--
                // Tout en haut du terrain, le nuage s'amasse : c'est l'orage qui se prépare.
                if (y < SKY_BAND) { sky++; if (rnd() % sky == 0) skyX = x }
                if (y > 0) {
                    val u = i - w
                    val above = kind[u]
                    if (above == EMPTY) { move(i, u); continue }
                    if (above >= ICE && above <= ACID) { swap(i, u); continue }
                    // Contre du froid, il retombe en pluie.
                    if (isCold(u) && rnd() and 3 == 0) { put(i, LIQUID, tint[i], WARM); stamp[i] = pass; continue }
                    val dir = if (rnd() and 1 == 0) -1 else 1
                    if (slide(i, x, dir, -w) || slide(i, x, -dir, -w)) continue
                }
                // Retenu : il flâne.
                if (rnd() and 3 == 0) { val dir = if (rnd() and 1 == 0) -1 else 1; spread(i, x, dir) }
            }
        }
        skyCount = sky
    }

    private fun plasmaPass() {
        for (y in 0 until h) {
            if (rows[y] == 0) continue
            val row = y * w
            for (x in 0 until w) {
                val i = row + x
                if (kind[i] != PLASMA || stamp[i] == pass) continue
                val left = life[i] - 1
                if (left <= 0) { clear(i); continue }
                life[i] = left.toByte()
                for (n in 0..3) { val j = near(i, x, y, n); if (j >= 0) burn(j) }
                // Il danse sur place, avec une préférence pour le haut.
                val roll = rnd() and 7
                val to = when (roll) { 0 -> if (x > 0) i - 1 else -1; 1 -> if (x < w - 1) i + 1 else -1; 2, 3 -> if (y > 0) i - w else -1; 4 -> if (y < h - 1) i + w else -1; else -> -1 }
                if (to >= 0 && kind[to] == EMPTY) move(i, to)
            }
        }
    }

    /** Ce que le plasma fait à la case [j] qu'il touche. */
    private fun burn(j: Int) {
        when (kind[j]) {
            SOLID -> mark(owner[j] - 1, M_PLASMA)
            LIQUID, ACID -> { put(j, CLOUD, tint[j], STEAM_WAIT); stamp[j] = pass; steamMade++ }
            POWDER -> { put(j, PLASMA, FIRE_TINT, plasmaLife()); stamp[j] = pass; plasmaMade++ }
            ICE -> { put(j, LIQUID, tint[j], WARM); stamp[j] = pass }
            CLOUD -> if (life[j].toInt() == 0) { put(j, PLASMA, tint[j], plasmaLife()); stamp[j] = pass; plasmaMade++ }
            else -> Unit
        }
    }

    /** La raquette qui se déplace ramasse aussi ce qu'elle rencontre. */
    private fun collectOnPaddle() {
        for (x in max(0, padLeft)..min(w - 1, padLeft + padCols - 1)) {
            val top = padTop(x)
            if (top > 1e8f) continue
            for (y in max(0, top.toInt())..min(h - 1, PAD_BOTTOM)) {
                val i = y * w + x
                val k = kind[i]
                if (k >= ICE && k <= ACID) { got[k.toInt()]++; if (k == LIQUID) gotTint[tint[i].toInt() and 31]++; clear(i) }
            }
        }
    }

    companion object {
        const val EMPTY: Byte = 0
        const val SOLID: Byte = 1
        const val ICE: Byte = 2
        const val STONE: Byte = 3
        const val POWDER: Byte = 4
        const val LIQUID: Byte = 5
        const val LAVA: Byte = 6
        const val ACID: Byte = 7
        const val CLOUD: Byte = 8
        const val PLASMA: Byte = 9
        const val KINDS = 10
        /** Passes de nuage (30 par seconde) pendant lesquelles une vapeur toute neuve ne peut pas s'enflammer. */
        const val STEAM_WAIT: Byte = 26
        /** Passes de chute (120 par seconde) pendant lesquelles une eau tiède, au repos, ne peut pas geler. */
        const val WARM: Byte = 100
        /** Hauteur de la bande, en haut du terrain, où le nuage compte pour l'orage. */
        const val SKY_BAND = 14
        const val FIRE_TINT: Byte = 1
        const val ICE_TINT: Byte = 11
        const val STONE_TINT: Byte = 16
        const val LAVA_TINT: Byte = 14
        const val M_PLASMA = 1
        const val M_LAVA = 2
        const val M_ACID = 4
        const val MAX_OWNERS = 2048
        const val MAX_TOUCHED = 256
        /** Cases qu'une pièce peut libérer ou recouvrir en un déplacement. */
        const val SHIFT_MAX = 4096
        private val PAD_ROW = (Pa.PAD_Y - 2f).toInt()
        private val PAD_BOTTOM = (Pa.PAD_Y + 16f).toInt()
    }
}
