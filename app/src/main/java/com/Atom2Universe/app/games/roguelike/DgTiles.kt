package com.Atom2Universe.app.games.roguelike

import com.Atom2Universe.app.games.spacefight.SfPal
import com.Atom2Universe.app.games.spacefight.SfScreen
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Les sols et les murs du Donjon, fabriqués en code dans la palette du jeu (la même que Space
 * Fight et Survivor). Chaque région a son sol (une grande dalle de 96 px qui se répète sans
 * raccord) et, à l'intérieur, ses murs vus en trois-quarts : une face avant quand on voit le pied
 * du mur, un dessus sombre sinon. En plein air les « murs » sont des obstacles dessinés à la main
 * (arbres, tombes, tentes…) posés sur le sol.
 */
internal class DgGround(val theme: DungeonTheme) {
    private val look = LOOKS.getValue(theme)
    val indoor = look.wall != Wall.NONE
    /** La dalle de sol, [FLOOR] pixels de côté, et sa version dans la pénombre (déjà vue, plus en vue). */
    val floor = IntArray(FLOOR * FLOOR)
    val floorDim: IntArray
    /**
     * Les faces avant de mur ([VARIANTS] variantes de [TILE] px), vides en plein air : les [PLAIN]
     * premières sont nues ou presque, les suivantes portent un objet (torche, bannière, hublot…).
     */
    val face: Array<IntArray>
    val faceDim: Array<IntArray>
    /** Les dessus de mur ([ROOFS] variantes), vides en plein air. */
    val roofs: Array<IntArray>
    val roofsDim: Array<IntArray>
    val roof: Int = SfPal.of(look.roof)
    val roofRim: Int = SfPal.of(look.w[0])
    /** Les noms de sprites des obstacles de plein air. */
    val obstacles: List<String> = look.obstacles

    init {
        val seed = theme.ordinal * 7919 + 13
        paintFloor(seed)
        floorDim = dim(floor)
        roofs = if (indoor) Array(ROOFS) { paintRoof(it, seed + it * 17) } else emptyArray()
        roofsDim = Array(roofs.size) { dim(roofs[it]) }
        face = if (indoor) Array(VARIANTS) { paintFace(it, seed + it * 31) } else emptyArray()
        faceDim = Array(face.size) { dim(face[it]) }
    }

    /** La face d'une case de mur : le plus souvent nue, une fois sur quatre décorée. */
    fun faceIndex(h: Int): Int = if (h % 100 < 76) COMMON[h / 100 % COMMON.size] else PLAIN + h / 100 % (VARIANTS - PLAIN)

    /** Le dessus d'une case de mur : le plus souvent le motif simple. */
    fun roofIndex(h: Int): Int = if (h % 100 < 60) 0 else if (h % 100 < 96) 1 + h / 100 % 3 else 4 + h / 100 % (ROOFS - 4)

    /**
     * La bande de paroi qui se répète sans raccord sur un grand mur (le fond d'un combat) : sa
     * première ligne dans une face, et sa hauteur.
     */
    val bandStart: Int = if (look.wall == Wall.BOOKS) CAP + 1 else CAP
    val bandRows: Int = when (look.wall) { Wall.BOOKS -> 12; Wall.PANELS -> 22; else -> 16 }

    private fun c(ch: Char) = SfPal.of(ch)

    // ── Sols ─────────────────────────────────────────────────────────────────────────────────

    private fun paintFloor(seed: Int) {
        val base = c(look.f[0]); val dark = c(look.f[1]); val light = c(look.f[2]); val detail = c(look.f[3])
        val t = floor
        fun put(x: Int, y: Int, col: Int) { t[Math.floorMod(y, FLOOR) * FLOOR + Math.floorMod(x, FLOOR)] = col }
        for (y in 0 until FLOOR) for (x in 0 until FLOOR) {
            val n = noise(x, y, 12, seed); val m = noise(x, y, 24, seed + 77)
            t[y * FLOOR + x] = when (look.floor) {
                // Dalles en quinconce : joints sombres, arête haute claire, quelques dalles usées.
                Floor.SLABS -> {
                    val row = y / 16; val sx = x + if (row % 2 == 0) 0 else 12
                    val slab = hash(Math.floorMod(sx, FLOOR) / 24, row, seed)
                    when {
                        y % 16 == 0 || Math.floorMod(sx, 24) == 0 -> dark
                        y % 16 == 1 && slab % 3 != 0 -> light
                        slab % 7 == 0 -> light
                        else -> base
                    }
                }
                // Planches horizontales : rainures, abouts décalés, veines.
                Floor.PLANKS -> {
                    val row = y / 8; val shift = (row * 37) % 48
                    val bx = Math.floorMod(x + shift, 48)
                    val board = hash(Math.floorMod(x + shift, FLOOR) / 48, row, seed)
                    when {
                        y % 8 == 0 -> dark
                        bx == 0 -> dark
                        y % 8 == 1 -> light
                        (bx == 3 || bx == 44) && y % 8 == 4 -> dark
                        board % 4 == 0 && y % 8 == 5 && bx in 10..30 -> dark
                        board % 5 == 0 -> light
                        else -> base
                    }
                }
                // Plaques de métal rivetées, une case par plaque.
                Floor.PLATES -> {
                    val px = x % 32; val py = y % 32
                    val plate = hash(x / 32, y / 32, seed)
                    when {
                        px == 0 || py == 0 -> dark
                        px == 1 || py == 1 -> light
                        (px == 4 || px == 28) && (py == 4 || py == 28) -> dark
                        plate % 3 == 0 && py in 14..17 && px in 8..24 -> if (py == 14 || py == 17) dark else detail
                        plate % 3 == 1 && (px + py) % 8 == 0 && px in 6..26 && py in 6..26 -> dark
                        else -> base
                    }
                }
                // Carrelage en damier de 16 px.
                Floor.CHECKER -> {
                    val px = x % 16; val py = y % 16
                    val odd = ((x / 16) + (y / 16)) % 2 == 0
                    when {
                        px == 0 || py == 0 -> dark
                        odd -> if (px == 1 || py == 1) c('6') else light
                        else -> base
                    }
                }
                // Herbe : trois tons en nappes.
                Floor.GRASS -> if (n < .3f) dark else if (m > .7f) light else base
                // Terre battue : nappes sombres, zones tassées plus claires.
                Floor.DIRT -> if (m < .28f) dark else if (n > .72f) light else base
            }
        }
        // Détails clairsemés : touffes, cailloux, brins.
        for (i in 0 until 54) {
            val x = hash(i, 1, seed) % FLOOR; val y = hash(i, 2, seed) % FLOOR; val k = hash(i, 3, seed) % 6
            when (look.floor) {
                Floor.GRASS -> if (k < 4) { put(x, y, light); put(x + 1, y - 1, light); put(x - 1, y - 1, light) }
                    else if (k == 4) { put(x, y, detail); put(x + 1, y, detail) } else put(x, y, dark)
                Floor.DIRT -> if (k < 3) { put(x, y, dark); put(x + 1, y, dark); put(x, y - 1, light) } else if (k == 3) { put(x, y, detail); put(x + 1, y, detail) }
                Floor.SLABS -> if (k < 2) { put(x, y, dark); put(x + 1, y + 1, dark); put(x + 2, y + 1, dark) } else if (k == 2) put(x, y, detail)
                Floor.PLANKS -> if (k == 0) put(x, y, dark)
                else -> Unit
            }
        }
    }

    // ── Murs ─────────────────────────────────────────────────────────────────────────────────

    /** La face avant d'un mur : 8 px de dessus, puis la paroi, plus sombre au pied. */
    private fun paintFace(variant: Int, seed: Int): IntArray {
        val dark = c(look.w[0]); val mid = c(look.w[1]); val light = c(look.w[2]); val cap = c(look.w[3])
        val t = IntArray(TILE * TILE)
        fun put(x: Int, y: Int, col: Int) { if (x in 0 until TILE && y in 0 until TILE) t[y * TILE + x] = col }
        fun box(x: Int, y: Int, w: Int, h: Int, col: Int) { for (yy in y until y + h) for (xx in x until x + w) put(xx, yy, col) }
        // Le dessus du mur (la suite du toit), bordé d'un trait clair.
        System.arraycopy(roofs[0], (TILE - CAP) * TILE, t, 0, CAP * TILE)
        box(0, CAP - 2, TILE, 1, cap); box(0, CAP - 1, TILE, 1, SfPal.BLACK)
        val top = CAP; val h = TILE - CAP
        when (look.wall) {
            Wall.BRICKS -> for (y in 0 until h) for (x in 0 until TILE) {
                val row = y / 8; val sx = x + if (row % 2 == 0) 0 else 8
                val brick = hash(sx / 16, row, seed)
                put(x, top + y, when {
                    y % 8 == 7 || sx % 16 == 0 -> dark
                    y % 8 == 0 -> light
                    brick % 5 == 0 -> light
                    brick % 7 == 0 -> dark
                    else -> mid
                })
            }
            Wall.ROCK -> for (y in 0 until h) for (x in 0 until TILE) {
                val n = noise32(x, y, 8, seed); val m = noise32(x, y, 16, seed + 5)
                put(x, top + y, if (abs(m - .5f) < .04f) dark else if (n > .64f) light else if (n < .3f) dark else mid)
            }
            Wall.BOOKS -> {
                box(0, top, TILE, h, dark)
                for (shelf in 0 until 2) {
                    val sy = top + 1 + shelf * 12
                    var x = 1
                    while (x < TILE - 1) {
                        val k = hash(x, shelf, seed)
                        val w = 2 + k % 2; val bh = 7 + (k / 3) % 4
                        val col = c(BOOKS[(k / 7) % BOOKS.length])
                        box(x, sy + 10 - bh, w, bh, col); put(x, sy + 10 - bh, c('6')); if (bh > 8) put(x, sy + 5, c('b'))
                        x += w + if (k % 5 == 0) 2 else 1
                    }
                    box(0, sy + 10, TILE, 2, mid); box(0, sy + 10, TILE, 1, light)
                }
            }
            Wall.PANELS -> {
                box(0, top, TILE, h, mid)
                box(0, top, TILE, 1, light); box(0, top, 1, h, dark); box(TILE - 1, top, 1, h, dark)
                box(3, top + 3, TILE - 6, h - 8, dark); box(4, top + 4, TILE - 8, h - 10, mid); box(4, top + 4, TILE - 8, 1, light)
                when (variant) {
                    0 -> { box(8, top + 9, 16, 2, c('u')); box(8, top + 9, 16, 1, c('v')) }
                    1 -> for (i in 0 until 4) box(8, top + 7 + i * 3, 16, 1, dark)
                    2 -> { box(13, top + 7, 6, 6, dark); box(14, top + 8, 4, 4, c('j')); put(14, top + 8, c('k')) }
                    else -> { put(7, top + 7, light); put(24, top + 7, light); put(7, top + 14, light); put(24, top + 14, light) }
                }
            }
            Wall.TIMBER -> {
                box(0, top, TILE, h, mid)
                for (i in 0 until 24) put(hash(i, 1, seed) % TILE, top + hash(i, 2, seed) % h, light)
                box(0, top, 3, h, dark); box(TILE - 3, top, 3, h, dark); box(0, top, TILE, 3, dark); box(0, top + h - 4, TILE, 2, dark)
                box(1, top, 1, h, cap); box(TILE - 2, top, 1, h, cap); box(0, top + 1, TILE, 1, cap)
                if (variant < PLAIN && variant % 2 == 1) for (i in 0 until 16) { box(4 + i, top + 4 + i, 3, 1, dark) }
                if (variant == 2) { box(11, top + 7, 10, 9, dark); box(12, top + 8, 8, 7, c('b')); box(15, top + 8, 1, 7, dark); box(12, top + 11, 8, 1, dark) }
            }
            Wall.WOOD -> for (y in 0 until h) for (x in 0 until TILE) {
                val board = hash(x / 8, 0, seed)
                put(x, top + y, when {
                    x % 8 == 0 -> dark
                    x % 8 == 1 -> light
                    y == 4 || y == h - 6 -> dark
                    (y == 5 || y == h - 5) && x % 8 == 4 -> c('4')
                    board % 3 == 0 && (y + x / 8 * 5) % 11 == 0 -> dark
                    else -> mid
                })
            }
            Wall.NONE -> Unit
        }
        // Variantes : mousse, fissure, anneau.
        if (look.wall == Wall.BRICKS || look.wall == Wall.ROCK) when (variant) {
            1 -> { var x = 10 + seed % 8; for (y in top + 3 until top + h - 4) { put(x, y, SfPal.BLACK); if (hash(y, 3, seed) % 3 == 0) x += if (hash(y, 4, seed) % 2 == 0) 1 else -1 } }
            2 -> if (look.moss != '.') for (i in 0 until 14) { val x = hash(i, 5, seed) % TILE; val y = top + hash(i, 6, seed) % 9; put(x, y, c(look.moss)); put(x + 1, y, c(look.moss)); put(x, y + 1, c(look.moss)) }
            3 -> if (look.wall == Wall.ROCK) { box(5, top, 4, h, c('p')); box(6, top, 1, h, c('q')); box(23, top, 4, h, c('p')); box(24, top, 1, h, c('q')); box(3, top + 2, 26, 4, c('p')); box(3, top + 2, 26, 1, c('q')) }
            else -> Unit
        }
        // Les faces décorées, plus rares : un objet accroché au mur, propre à la région.
        if (variant >= PLAIN) {
            val k = variant - PLAIN
            fun lantern() {
                box(15, top + 2, 2, 4, c('4')); box(13, top + 6, 6, 9, c('p')); box(14, top + 7, 4, 7, c('b'))
                box(15, top + 9, 2, 3, c('c')); box(13, top + 6, 6, 1, c('4')); box(13, top + 14, 6, 1, c('4'))
            }
            fun round(cx: Int, cy: Int, r: Int, paint: (Int, Int, Int) -> Int) {
                for (dy in -r..r) for (dx in -r..r) { val d = dx * dx + dy * dy; if (d <= r * r) put(cx + dx, cy + dy, paint(dx, dy, d)) }
            }
            when (look.wall) {
                Wall.BRICKS -> when (k) {
                    // Une torche dans son anneau.
                    0 -> {
                        box(15, top + 9, 2, 8, c('p')); box(13, top + 8, 6, 2, c('4')); box(13, top + 8, 6, 1, c('5'))
                        box(14, top + 3, 4, 5, c('9')); box(15, top + 4, 2, 4, c('a')); box(15, top + 6, 2, 1, c('b')); put(15, top + 2, c('9'))
                    }
                    // Un soupirail à barreaux.
                    1 -> {
                        box(9, top + 4, 14, 15, dark); box(10, top + 5, 12, 13, SfPal.BLACK)
                        for (x in intArrayOf(12, 15, 18)) box(x, top + 5, 1, 13, c('4'))
                        box(10, top + 11, 12, 1, c('3')); box(9, top + 19, 14, 1, light)
                    }
                    // Une bannière sur sa tringle.
                    2 -> {
                        val cloth = c(look.banner); val fold = scale(cloth, .68f)
                        box(8, top + 2, 16, 2, c('4')); box(8, top + 2, 16, 1, c('5'))
                        box(10, top + 4, 12, 12, cloth); box(10, top + 16, 4, 3, cloth); box(18, top + 16, 4, 3, cloth)
                        box(10, top + 4, 2, 15, fold); box(18, top + 16, 1, 3, fold)
                        box(15, top + 7, 2, 6, c('b')); box(13, top + 9, 6, 2, c('b'))
                    }
                    // Des chaînes ; dans la crypte, une niche et son crâne.
                    else -> if (theme == DungeonTheme.CRYPT) {
                        box(10, top + 4, 12, 13, dark); box(11, top + 5, 10, 12, SfPal.BLACK)
                        box(13, top + 9, 6, 5, c('6')); box(14, top + 14, 4, 2, c('5'))
                        put(14, top + 11, SfPal.BLACK); put(17, top + 11, SfPal.BLACK); put(15, top + 15, SfPal.BLACK)
                        box(20, top + 13, 1, 4, c('c')); put(20, top + 12, c('a'))
                    } else for (x in intArrayOf(10, 21)) {
                        for (y in top + 1 until top + 15) put(x, y, if (y % 3 == 0) c('3') else c('5'))
                        box(x - 1, top + 15, 3, 3, c('4')); put(x, top + 16, SfPal.BLACK)
                    }
                }
                Wall.ROCK -> when (k) {
                    // Un filon d'or.
                    0 -> for (i in 0 until 9) {
                        val x = 6 + hash(i, 7, seed) % 20; val y = top + 4 + hash(i, 8, seed) % 14
                        put(x, y, c('b')); put(x + 1, y, c('a')); put(x, y + 1, c('a'))
                    }
                    // Des cristaux.
                    1 -> for ((x, hgt) in listOf(9 to 8, 14 to 13, 20 to 6)) {
                        box(x, top + 20 - hgt, 3, hgt, c('j')); box(x, top + 20 - hgt, 1, hgt, c('k')); put(x + 1, top + 19 - hgt, c('k'))
                    }
                    2 -> lantern()
                    // Des étais en croix.
                    else -> for (i in 0 until 18) { box(6 + i, top + 3 + i, 3, 2, c('q')); box(23 - i, top + 3 + i, 3, 2, c('p')) }
                }
                Wall.BOOKS -> when (k) {
                    // Un crâne et une chandelle entre les livres.
                    0 -> {
                        box(10, top + 1, 12, 10, dark)
                        box(12, top + 6, 5, 4, c('6')); put(13, top + 8, SfPal.BLACK); put(15, top + 8, SfPal.BLACK); box(13, top + 10, 3, 1, c('5'))
                        box(19, top + 6, 1, 5, c('c')); put(19, top + 5, c('a'))
                    }
                    // Des rouleaux dans leurs casiers.
                    1 -> {
                        box(3, top + 13, 26, 10, dark)
                        for (row in 0 until 2) for (i in 0 until 4) {
                            val x = 5 + i * 6 + row * 2; val y = top + 14 + row * 5
                            box(x, y, 4, 3, c('s')); put(x + 1, y + 1, c('q')); put(x + 2, y + 1, c('8'))
                        }
                    }
                    // Un globe.
                    2 -> {
                        box(9, top + 1, 14, 10, dark); box(15, top + 9, 2, 2, c('q'))
                        round(16, top + 5, 4) { dx, dy, _ -> if (dx + dy < -3) c('k') else if ((dx * 3 + dy * 5 + 40) % 7 < 2) c('e') else c('i') }
                    }
                    // Un rayon vide, sa toile d'araignée, un livre couché.
                    else -> {
                        box(1, top + 1, 30, 10, dark)
                        for (i in 0 until 9) { put(1 + i, top + 1 + i, c('4')); put(1 + i, top + 1, c('4')); put(1, top + 1 + i, c('4')) }
                        for (i in 0 until 5) { put(2 + i, top + 6 - i, c('3')); put(3 + i, top + 9 - i, c('3')) }
                        box(17, top + 9, 9, 2, c('8')); box(17, top + 9, 9, 1, c('9')); box(25, top + 9, 1, 2, c('c'))
                    }
                }
                Wall.PANELS -> when (k) {
                    // Un écran et sa courbe.
                    0 -> {
                        box(7, top + 5, 18, 12, SfPal.BLACK); box(8, top + 6, 16, 10, c('t')); box(8, top + 15, 16, 1, c('u'))
                        val curve = intArrayOf(0, 1, 1, 3, 2, 4, 3, 5, 6, 4, 5, 7, 6, 7)
                        for (i in curve.indices) put(9 + i, top + 13 - curve[i], c('v'))
                    }
                    // Des tuyaux.
                    1 -> for (x in intArrayOf(7, 14, 21)) {
                        box(x, top, 4, h, c('3')); box(x, top, 1, h, c('5')); box(x + 3, top, 1, h, c('2')); box(x - 1, top + 8, 6, 2, c('4'))
                    }
                    // Un hublot sur l'espace.
                    2 -> {
                        round(16, top + 11, 8) { dx, dy, d -> if (d > 40) (if (dx + dy < 0) c('5') else c('3')) else SfPal.BLACK }
                        put(13, top + 9, c('6')); put(18, top + 13, c('5')); put(17, top + 7, c('k')); put(12, top + 14, c('5'))
                    }
                    // Un voyant d'alerte et sa bande jaune et noire.
                    else -> {
                        box(12, top + 4, 8, 1, c('4')); box(13, top + 5, 6, 5, c('8')); box(14, top + 6, 2, 2, c('9'))
                        for (y in 0 until 4) for (x in 6 until 26) put(x, top + 15 + y, if ((x + y) % 6 < 3) SfPal.BLACK else c('b'))
                    }
                }
                Wall.TIMBER -> when (k) {
                    // Une étagère de bouteilles.
                    0 -> {
                        box(6, top + 13, 20, 2, c('p')); box(6, top + 13, 20, 1, c('q'))
                        for ((i, ch) in "8eibm".withIndex()) { val x = 7 + i * 4; box(x, top + 8, 2, 5, c(ch)); put(x, top + 7, c(ch)); put(x, top + 9, c('6')) }
                    }
                    // Un écu.
                    1 -> {
                        box(11, top + 5, 10, 9, c('8')); box(12, top + 14, 8, 2, c('8')); box(14, top + 16, 4, 1, c('8')); box(11, top + 5, 1, 9, c('7'))
                        box(15, top + 5, 2, 12, c('c')); box(11, top + 9, 10, 2, c('c'))
                    }
                    2 -> lantern()
                    // Le fond d'un tonneau.
                    else -> {
                        round(16, top + 11, 8) { dx, dy, d -> if (d > 46) c('4') else if (d > 34) c('p') else if (Math.floorMod(dx, 4) == 0) c('p') else if (dy < -2) c('r') else c('q') }
                        box(15, top + 15, 2, 4, c('5')); box(14, top + 18, 4, 1, c('4'))
                    }
                }
                Wall.WOOD -> when (k) {
                    // Un hublot de laiton.
                    0 -> {
                        round(16, top + 11, 8) { dx, dy, d -> if (d > 40) (if (dx + dy < 0) c('b') else c('a')) else if (dy < 1) c('j') else c('i') }
                        put(13, top + 8, c('6')); put(14, top + 8, c('k')); box(12, top + 12, 3, 1, c('j')); box(17, top + 14, 3, 1, c('j'))
                    }
                    // Un cordage lové sur sa cheville.
                    1 -> {
                        round(16, top + 12, 7) { dx, dy, d -> if (d in 14..49) (if (Math.floorMod(dx + dy, 3) == 0) c('q') else c('s')) else t[(top + 12 + dy) * TILE + 16 + dx] }
                        box(15, top + 3, 2, 3, c('4'))
                    }
                    2 -> lantern()
                    // Une carte clouée.
                    else -> {
                        box(8, top + 5, 16, 12, c('s')); box(8, top + 5, 16, 1, c('c')); box(8, top + 16, 16, 1, c('r'))
                        for (i in 0 until 5) put(10 + i * 2, top + 13 - i, c('8'))
                        put(20, top + 8, c('8')); put(21, top + 9, c('8')); put(21, top + 8, c('7')); put(20, top + 9, c('7'))
                        box(11, top + 8, 3, 2, c('e')); put(8, top + 5, c('4')); put(23, top + 5, c('4'))
                    }
                }
                Wall.NONE -> Unit
            }
        }
        // Le pied du mur dans l'ombre.
        for (x in 0 until TILE) { t[(TILE - 1) * TILE + x] = SfPal.BLACK; val i = (TILE - 2) * TILE + x; t[i] = shadeOf(t[i]) }
        return t
    }

    /** Le dessus d'un mur, vu d'en haut : pierres, roche, planches ou tôles, dans les tons sombres du toit. */
    private fun paintRoof(variant: Int, seed: Int): IntArray {
        val lo = scale(roof, .62f); val hi = mix(roof, SfPal.WHITE, .13f)
        val t = IntArray(TILE * TILE) { roof }
        fun put(x: Int, y: Int, col: Int) { if (x in 0 until TILE && y in 0 until TILE) t[y * TILE + x] = col }
        fun box(x: Int, y: Int, w: Int, h: Int, col: Int) { for (yy in y until y + h) for (xx in x until x + w) put(xx, yy, col) }
        when (look.wall) {
            Wall.BRICKS -> {
                for (y in 0 until TILE) for (x in 0 until TILE) {
                    val sx = x + (y / 16 % 2) * 8
                    if (y % 16 == 0 || sx % 16 == 0) put(x, y, lo) else if (y % 16 == 1 || sx % 16 == 1) put(x, y, hi)
                }
                when (variant) {
                    1 -> { var x = 12; for (y in 3 until 28) { put(x, y, lo); put(x + 1, y, lo); if (hash(y, 21, seed) % 3 == 0) x += if (hash(y, 22, seed) % 2 == 0) 1 else -1 } }
                    2 -> { val moss = if (look.moss != '.') scale(c(look.moss), .7f) else hi
                        for (i in 0 until 12) { val x = hash(i, 23, seed) % 30; val y = hash(i, 24, seed) % 30; put(x, y, moss); put(x + 1, y, moss); put(x, y + 1, moss) } }
                    3 -> { box(18, 19, 9, 8, lo); box(18, 26, 9, 1, hi); box(26, 19, 1, 8, hi) }
                }
            }
            Wall.ROCK -> {
                for (y in 0 until TILE) for (x in 0 until TILE) { val n = noise32(x, y, 8, seed + 40 + variant); if (n > .64f) put(x, y, hi) else if (n < .3f) put(x, y, lo) }
                if (variant >= 2) for (i in 0 until 5) { val x = 3 + hash(i, 25, seed) % 24; val y = 3 + hash(i, 26, seed) % 24; box(x, y, 3, 2, hi); box(x, y + 2, 3, 1, lo) }
            }
            Wall.PANELS -> {
                box(0, 0, TILE, 1, lo); box(0, 0, 1, TILE, lo); box(1, 1, TILE - 1, 1, hi); box(1, 1, 1, TILE - 1, hi)
                for (x in intArrayOf(5, 26)) for (y in intArrayOf(5, 26)) put(x, y, lo)
                when (variant) {
                    1 -> for (i in 0 until 5) { box(9, 9 + i * 3, 14, 1, lo); box(9, 10 + i * 3, 14, 1, hi) }
                    2 -> { box(0, 13, TILE, 5, hi); box(0, 17, TILE, 1, lo); box(0, 13, TILE, 1, lo); box(14, 12, 3, 7, lo) }
                    3 -> { box(14, 14, 4, 4, lo); box(15, 15, 2, 2, scale(c('u'), .8f)) }
                }
            }
            Wall.NONE -> Unit
            // Les murs de bois : des planches en long, debout sur l'image, quand celles du plancher sont couchées.
            else -> {
                for (y in 0 until TILE) for (x in 0 until TILE) {
                    if (x % 8 == 0) put(x, y, lo) else if (x % 8 == 1) put(x, y, hi) else if (y == (x / 8 * 13 + 5) % TILE) put(x, y, lo)
                }
                when (variant) {
                    1 -> { box(19, 11, 3, 3, lo); put(20, 12, hi) }
                    2 -> for (x in intArrayOf(4, 12, 20, 28)) { put(x, 3, hi); put(x, 28, hi) }
                    3 -> box(17, 0, 7, TILE, lo)
                }
            }
        }
        // Les dessus rares : quelque chose d'oublié là-haut.
        when (variant) {
            // Une toile d'araignée dans un angle.
            4 -> {
                for (i in 0 until 14) { put(1 + i, 1 + i, c('4')); put(1 + i, 1, c('4')); put(1, 1 + i, c('4')) }
                for (i in 0 until 6) { put(3 + i, 8 - i, c('3')); put(5 + i, 12 - i, c('3')); put(8 + i, 15 - i, c('3')) }
                put(9, 9, c('0')); put(10, 9, c('0'))
            }
            // Une lanterne encore allumée.
            5 -> {
                box(12, 11, 8, 10, c('0')); box(13, 12, 6, 8, c('p')); box(14, 13, 4, 6, c('b')); box(15, 14, 2, 3, c('c'))
                box(15, 9, 2, 3, c('4')); box(11, 21, 10, 1, lo)
            }
            // Un livre.
            6 -> {
                box(10, 12, 12, 9, c('0')); box(11, 13, 10, 7, c(look.banner)); box(11, 13, 10, 1, c('c')); box(20, 13, 1, 7, c('c'))
                box(13, 15, 5, 1, c('b')); box(13, 17, 4, 1, c('b'))
            }
            // Un objet abandonné, selon le lieu.
            7 -> when (look.wall) {
                Wall.BRICKS -> { box(12, 12, 7, 5, c('6')); box(13, 17, 5, 2, c('5')); put(13, 14, c('0')); put(16, 14, c('0')); for (i in 0 until 8) put(18 + i, 21 - i / 2, c('5')); box(25, 16, 2, 2, c('6')) }
                Wall.ROCK -> { for (i in 0 until 14) { put(9 + i, 22 - i, c('q')); put(10 + i, 22 - i, c('p')) }; box(18, 7, 8, 2, c('4')); box(17, 8, 2, 3, c('5')); box(25, 8, 2, 3, c('3')) }
                Wall.PANELS -> { box(10, 13, 12, 7, c('0')); box(11, 14, 10, 5, c('8')); box(11, 14, 10, 1, c('9')); box(14, 11, 4, 2, c('4')); box(15, 16, 2, 1, c('b')) }
                Wall.BOOKS -> { box(9, 14, 13, 4, c('0')); box(10, 15, 11, 2, c('s')); put(10, 15, c('8')); put(20, 16, c('8')); for (i in 0 until 7) put(22 + i / 2, 9 + i, c('6')) }
                else -> { box(12, 11, 5, 10, c('0')); box(13, 14, 3, 6, c('e')); box(14, 12, 1, 2, c('e')); put(13, 15, c('g')); box(19, 15, 6, 6, c('0')); box(20, 16, 4, 4, c('q')); box(20, 16, 4, 1, c('s')) }
            }
        }
        return t
    }

    companion object {
        const val TILE = 32
        const val FLOOR = 96
        const val VARIANTS = 8
        /** Les faces nues, et leur tirage : la toute simple revient le plus souvent. */
        const val PLAIN = 4
        private val COMMON = intArrayOf(0, 0, 0, 1, 0, 2, 3, 0)
        const val ROOFS = 8
        const val CAP = 8
        /** L'assombrissement des cases déjà vues mais plus en vue. */
        const val DIM = .42f
        private const val BOOKS = "8ieb9mju"

        private enum class Floor { SLABS, PLANKS, PLATES, CHECKER, GRASS, DIRT }
        private enum class Wall { NONE, BRICKS, ROCK, BOOKS, PANELS, TIMBER, WOOD }

        /** [f] : sol (base, sombre, clair, détail) ; [w] : mur (sombre, moyen, clair, arête). */
        private class Look(val floor: Floor, val f: String, val wall: Wall = Wall.NONE, val w: String = "1234",
            val roof: Char = '0', val moss: Char = '.', val obstacles: List<String> = emptyList(), val banner: Char = '8')

        private fun obs(theme: String, n: Int) = List(n) { "ob_${theme}_$it" }

        private val LOOKS = mapOf(
            DungeonTheme.CEMETERY to Look(Floor.GRASS, "dted", obstacles = obs("cemetery", 4)),
            DungeonTheme.DUNGEON to Look(Floor.SLABS, "2134", Wall.BRICKS, "2345", '1', 'd'),
            DungeonTheme.FOREST to Look(Floor.GRASS, "edfb", obstacles = obs("forest", 4)),
            DungeonTheme.FIELDS to Look(Floor.DIRT, "rqsb", obstacles = obs("fields", 3)),
            DungeonTheme.BATTLEFIELD to Look(Floor.DIRT, "qpr7", obstacles = obs("battlefield", 3)),
            DungeonTheme.MINE to Look(Floor.DIRT, "qpr4", Wall.ROCK, "pqrs", '1'),
            DungeonTheme.LIBRARY to Look(Floor.PLANKS, "qpr7", Wall.BOOKS, "pqrs", 'p'),
            DungeonTheme.MONASTERY to Look(Floor.CHECKER, "4356", Wall.BRICKS, "3456", '2', 'e', banner = 'i'),
            DungeonTheme.PIRATE to Look(Floor.PLANKS, "rqs4", Wall.WOOD, "pqrs", 'p'),
            DungeonTheme.INN to Look(Floor.PLANKS, "rqs4", Wall.TIMBER, "pscq", 'p'),
            DungeonTheme.SPACESHIP to Look(Floor.PLATES, "213u", Wall.PANELS, "2345", '1'),
            DungeonTheme.PIRATE_CABIN to Look(Floor.PLANKS, "qpr8", Wall.WOOD, "7qrs", 'p'),
            DungeonTheme.CRYPT to Look(Floor.SLABS, "h1i3", Wall.BRICKS, "1h34", '1', 't', banner = 'm'),
            DungeonTheme.VILLAGE to Look(Floor.GRASS, "fegc", obstacles = obs("village", 3)),
            DungeonTheme.CAMP to Look(Floor.DIRT, "rqse", obstacles = obs("camp", 3)),
            DungeonTheme.MINE_DEPOT to Look(Floor.PLANKS, "qpr4", Wall.BRICKS, "2345", '1'),
            DungeonTheme.PORT to Look(Floor.PLANKS, "rqs4", obstacles = obs("port", 3)),
        )

        private val grounds = HashMap<DungeonTheme, DgGround>()
        fun of(theme: DungeonTheme): DgGround = grounds.getOrPut(theme) { DgGround(theme) }

        fun hash(x: Int, y: Int, seed: Int): Int {
            var h = x * 374761393 + y * 668265263 + seed * 1274126177
            h = (h xor (h ushr 13)) * 1274126177
            return (h xor (h ushr 16)) and 0x7fffffff
        }

        private fun smooth(gx: Int, gy: Int, fx: Float, fy: Float, n: Int, seed: Int): Float {
            fun v(i: Int, j: Int) = (hash(Math.floorMod(i, n), Math.floorMod(j, n), seed) % 1000) / 1000f
            val ux = fx * fx * (3 - 2 * fx); val uy = fy * fy * (3 - 2 * fy)
            val a = v(gx, gy) + (v(gx + 1, gy) - v(gx, gy)) * ux
            val b = v(gx, gy + 1) + (v(gx + 1, gy + 1) - v(gx, gy + 1)) * ux
            return a + (b - a) * uy
        }

        /** Bruit doux de 0 à 1, périodique sur la dalle de sol. */
        private fun noise(x: Int, y: Int, cell: Int, seed: Int) =
            smooth(x / cell, y / cell, (x % cell) / cell.toFloat(), (y % cell) / cell.toFloat(), FLOOR / cell, seed)
        /** Le même, périodique sur une case de mur. */
        private fun noise32(x: Int, y: Int, cell: Int, seed: Int) =
            smooth(x / cell, y / cell, (x % cell) / cell.toFloat(), (y % cell) / cell.toFloat(), TILE / cell, seed)

        fun scale(color: Int, k: Float): Int = (0xFF shl 24) or (((color shr 16 and 255) * k).toInt() shl 16) or
            (((color shr 8 and 255) * k).toInt() shl 8) or ((color and 255) * k).toInt()
        private fun shadeOf(color: Int) = scale(color, .6f)
        fun mix(a: Int, b: Int, k: Float): Int {
            val j = 1f - k
            return (0xFF shl 24) or (((a shr 16 and 255) * j + (b shr 16 and 255) * k).toInt() shl 16) or
                (((a shr 8 and 255) * j + (b shr 8 and 255) * k).toInt() shl 8) or ((a and 255) * j + (b and 255) * k).toInt()
        }
        fun dim(tile: IntArray, k: Float = DIM): IntArray = IntArray(tile.size) { if (tile[it] == 0) 0 else scale(tile[it], k) }

        /** Recopie un rectangle d'une texture opaque vers l'écran. */
        fun blit(s: SfScreen, tex: IntArray, texW: Int, sx: Int, sy: Int, dx: Int, dy: Int, w: Int, h: Int) {
            val x0 = max(0, dx); val x1 = min(s.w, dx + w); if (x0 >= x1) return
            for (yy in max(0, dy) until min(s.h, dy + h))
                System.arraycopy(tex, (sy + yy - dy) * texW + sx + (x0 - dx), s.buf, yy * s.w + x0, x1 - x0)
        }

        /** Assombrit une zone de l'écran (ombre portée, voile) : couleurs multipliées par [k]. */
        fun darken(s: SfScreen, x: Int, y: Int, w: Int, h: Int, k: Float) {
            val x0 = max(0, x); val x1 = min(s.w, x + w)
            for (yy in max(0, y) until min(s.h, y + h)) for (i in yy * s.w + x0 until yy * s.w + x1) s.buf[i] = scale(s.buf[i], k)
        }

        /** L'eau d'un ruisseau : deux tons et des vaguelettes qui glissent avec [phase]. */
        fun water(s: SfScreen, dx: Int, dy: Int, wx: Int, wy: Int, phase: Float, horizontal: Boolean, dimmed: Boolean) {
            val deep = SfPal.of('i'); val mid = SfPal.of('j'); val foam = SfPal.of('k')
            for (y in 0 until TILE) {
                val sy = dy + y; if (sy < 0 || sy >= s.h) continue
                for (x in 0 until TILE) {
                    val sx = dx + x; if (sx < 0 || sx >= s.w) continue
                    val u = wx * TILE + x; val v = wy * TILE + y
                    val along = if (horizontal) u else v; val across = if (horizontal) v else u
                    val wave = sin((along + phase * 22f) * .26f + sin(across * .21f) * 1.6f)
                    val col = if (wave > .86f && across % 5 < 2) foam else if (sin(across * .39f + along * .05f) > .35f) mid else deep
                    s.buf[sy * s.w + sx] = if (dimmed) scale(col, DIM) else col
                }
            }
        }
    }
}
