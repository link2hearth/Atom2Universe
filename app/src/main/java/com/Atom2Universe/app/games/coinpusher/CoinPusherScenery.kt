package com.Atom2Universe.app.games.coinpusher

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Matières des surfaces : numéros lus par CoinPusherShaders.SCENE_FS (motifs calculés, sans image). */
object CpMat {
    const val PAINT = 0f       // laque brillante
    const val CHROME = 1f
    const val GOLD = 2f
    const val WOOD = 3f        // planches
    const val FELT = 4f        // feutre
    const val MARBLE = 5f
    const val STONE = 6f       // pierres maçonnées
    const val VELVET = 7f      // rideau plissé
    const val CARPET = 8f      // moquette de casino
    const val BRUSHED = 9f     // acier brossé
    const val SUNBURST = 10f   // rayons qui tournent (fronton)
    const val MATTE = 11f
    const val CLOCK = 12f      // cadran d'horloge (aiguilles à l'heure)
    const val DOTS = 13f       // panneau de petites lampes
    const val WALLPAPER = 14f  // papier peint à rayures dorées
    const val HEX = 15f        // plaques hexagonales bombées, joints sombres
}

/** Style de salle et de caisson. */
enum class CpStyle { WOOD, CASINO, STONE, ROYAL, NEON }

/** Couleurs (ARGB) et matières d'une machine et de sa salle. */
data class CpTheme(
    val style: CpStyle,
    val field: Int, val fieldMat: Float,
    val shelf: Int, val shelfMat: Float,
    val cabinet: Int, val cabinetMat: Float,
    val railTop: Int, val railTopMat: Float,
    val trim: Int, val trimMat: Float,
    val pusher: Int,
    val board: Int, val boardMat: Float,
    val art: Int, val artMat: Float,
    val lampA: Int, val lampB: Int, val strip: Int,
    val wall: Int, val wallMat: Float, val roomFloor: Int, val roomFloorMat: Float,
    val ambTop: Int, val ambBottom: Int, val key: Int, val spot: Int, val gutter: Int,
    val rivets: Boolean = false,
) {
    companion object {
        /** Salon de bois : caisson jaune riveté, plateau en planches, projecteurs. */
        val WOOD = CpTheme(CpStyle.WOOD,
            field = 0xFF9A6638.toInt(), fieldMat = CpMat.WOOD,
            shelf = 0xFF2E3136.toInt(), shelfMat = CpMat.PAINT,
            cabinet = 0xFFE2A91C.toInt(), cabinetMat = CpMat.PAINT,
            railTop = 0xFFEDB72A.toInt(), railTopMat = CpMat.PAINT,
            trim = 0xFFC8CED6.toInt(), trimMat = CpMat.CHROME,
            pusher = 0xFFA7AEB8.toInt(),
            board = 0xFF7A4A28.toInt(), boardMat = CpMat.WOOD,
            art = 0xFF6A3A10.toInt(), artMat = CpMat.SUNBURST,
            lampA = 0xFFFFC45C.toInt(), lampB = 0xFFFF8A3A.toInt(), strip = 0xFFFFB648.toInt(),
            wall = 0xFF6A4026.toInt(), wallMat = CpMat.WOOD, roomFloor = 0xFF4A2C18.toInt(), roomFloorMat = CpMat.WOOD,
            ambTop = 0xFF3A2C20.toInt(), ambBottom = 0xFF0E0A07.toInt(), key = 0xFFFFE6C4.toInt(), spot = 0xFFFFD8A0.toInt(),
            gutter = 0xFFFF3A22.toInt(), rivets = true)

        /** Casino : feutre rouge, rebords de marbre, lampes vertes et violettes, rideaux de velours. */
        val CASINO = CpTheme(CpStyle.CASINO,
            field = 0xFFA21C26.toInt(), fieldMat = CpMat.FELT,
            shelf = 0xFFE6E2DC.toInt(), shelfMat = CpMat.MARBLE,
            cabinet = 0xFFE9E5DF.toInt(), cabinetMat = CpMat.MARBLE,
            railTop = 0xFFF2EFEA.toInt(), railTopMat = CpMat.MARBLE,
            trim = 0xFFD8DEE6.toInt(), trimMat = CpMat.CHROME,
            pusher = 0xFFCDD2DA.toInt(),
            board = 0xFF2A070C.toInt(), boardMat = CpMat.DOTS,
            art = 0xFF8A1018.toInt(), artMat = CpMat.SUNBURST,
            lampA = 0xFF5CFF7A.toInt(), lampB = 0xFFC060FF.toInt(), strip = 0xFF6CFF8A.toInt(),
            wall = 0xFF8A0E18.toInt(), wallMat = CpMat.VELVET, roomFloor = 0xFF3E0A12.toInt(), roomFloorMat = CpMat.CARPET,
            ambTop = 0xFF2C2426.toInt(), ambBottom = 0xFF0C0506.toInt(), key = 0xFFFFF4EA.toInt(), spot = 0xFFFFE6CC.toInt(),
            gutter = 0xFFB050FF.toInt())

        /** Cave de pierre : caisson turquoise, liserés bleus, engrenages et horloge. */
        val STONE = CpTheme(CpStyle.STONE,
            field = 0xFF22397E.toInt(), fieldMat = CpMat.BRUSHED,
            shelf = 0xFF1F3C96.toInt(), shelfMat = CpMat.PAINT,
            cabinet = 0xFF12A4AA.toInt(), cabinetMat = CpMat.PAINT,
            railTop = 0xFF19B9BE.toInt(), railTopMat = CpMat.PAINT,
            trim = 0xFF2347C0.toInt(), trimMat = CpMat.PAINT,
            pusher = 0xFFB8C0CA.toInt(),
            board = 0xFF0E1A3A.toInt(), boardMat = CpMat.DOTS,
            art = 0xFF2A3A4E.toInt(), artMat = CpMat.CLOCK,
            lampA = 0xFFF4F9FF.toInt(), lampB = 0xFFB8E8FF.toInt(), strip = 0xFFDDF4FF.toInt(),
            wall = 0xFF8E8B86.toInt(), wallMat = CpMat.STONE, roomFloor = 0xFF55524E.toInt(), roomFloorMat = CpMat.STONE,
            ambTop = 0xFF262A30.toInt(), ambBottom = 0xFF08090B.toInt(), key = 0xFFF6F2EA.toInt(), spot = 0xFFFFE9C8.toInt(),
            gutter = 0xFFFF2A20.toInt())

        /** Néon bleu et rose (niveau 1 de Coin Pusher Casino) : parois bleues à plaques hexagonales, plateau rose, liserés néon. */
        val NEON = CpTheme(CpStyle.NEON,
            field = 0xFFC8149C.toInt(), fieldMat = CpMat.PAINT,
            shelf = 0xFF16256E.toInt(), shelfMat = CpMat.PAINT,
            cabinet = 0xFF1B3FC4.toInt(), cabinetMat = CpMat.HEX,
            railTop = 0xFF2A56E8.toInt(), railTopMat = CpMat.PAINT,
            trim = 0xFF2B2F3A.toInt(), trimMat = CpMat.BRUSHED,
            pusher = 0xFFC8149C.toInt(),
            board = 0xFF1A3AB8.toInt(), boardMat = CpMat.HEX,
            art = 0xFFC8149C.toInt(), artMat = CpMat.PAINT,
            lampA = 0xFF8AB4FF.toInt(), lampB = 0xFFFF58DC.toInt(), strip = 0xFF3C74FF.toInt(),
            wall = 0xFF1A3DBE.toInt(), wallMat = CpMat.HEX, roomFloor = 0xFF12267E.toInt(), roomFloorMat = CpMat.HEX,
            ambTop = 0xFF2C3E8E.toInt(), ambBottom = 0xFF070B2A.toInt(), key = 0xFFEAF0FF.toInt(), spot = 0xFFC4D8FF.toInt(),
            gutter = 0xFFFF2AC8.toInt())

        /** Salle royale : laque rouge et or, arches d'ampoules, soleil doré au fronton. */
        val ROYAL = CpTheme(CpStyle.ROYAL,
            field = 0xFF135033.toInt(), fieldMat = CpMat.FELT,
            shelf = 0xFFB0141E.toInt(), shelfMat = CpMat.PAINT,
            cabinet = 0xFFB3121C.toInt(), cabinetMat = CpMat.PAINT,
            railTop = 0xFFFFC94A.toInt(), railTopMat = CpMat.GOLD,
            trim = 0xFFFFC94A.toInt(), trimMat = CpMat.GOLD,
            pusher = 0xFFD9BC6A.toInt(),
            board = 0xFF3A0608.toInt(), boardMat = CpMat.DOTS,
            art = 0xFF9A1016.toInt(), artMat = CpMat.SUNBURST,
            lampA = 0xFFFFD86A.toInt(), lampB = 0xFFFF6A3A.toInt(), strip = 0xFFFFC85A.toInt(),
            wall = 0xFF52090F.toInt(), wallMat = CpMat.WALLPAPER, roomFloor = 0xFF2E070A.toInt(), roomFloorMat = CpMat.CARPET,
            ambTop = 0xFF341416.toInt(), ambBottom = 0xFF0A0303.toInt(), key = 0xFFFFEAD4.toInt(), spot = 0xFFFFD8A0.toInt(),
            gutter = 0xFFFFB02A.toInt())
    }
}

/** Géométrie d'un étage, pour le décor (mêmes valeurs que la physique). */
class CpTierGeo(val floorY: Float, val edgeZ: Float, val pusherFront: Float, val wallFace: Float, val hw: Float, val pusherTop: Float)

/** Ce que le décor doit savoir de la machine. [towerTop] : haut des tours qui encadrent la planche. */
class CpLayout(val tiers: List<CpTierGeo>, val sideOpenZ: Float, val wallTop: Float, val towerTop: Float, val theme: CpTheme,
               val slopes: CpSlopes? = null,
               /** Obstacles fixes du plateau du bas (séparateurs, plots, bosses), mêmes que dans la physique. */
               val props: List<CpBox> = emptyList())

/**
 * Maillage du décor : sommets (x, y, z, nx, ny, nz, r, g, b, lueur, matière).
 * Les faces s'orientent seules d'après la normale donnée (pas de souci de sens).
 */
class CpMesh {
    private var data = FloatArray(1 shl 14)
    var size = 0; private set
    val verts get() = size / STRIDE
    fun array(): FloatArray = data.copyOf(size)

    private fun put(f: Float) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = f }

    private fun vert(p: FloatArray, n: FloatArray, col: Int, glow: Float, mat: Float) {
        put(p[0]); put(p[1]); put(p[2]); put(n[0]); put(n[1]); put(n[2])
        put(((col shr 16) and 255) / 255f); put(((col shr 8) and 255) / 255f); put((col and 255) / 255f)
        put(glow); put(mat)
    }

    /** Triangle avec une normale par sommet ; retourné si sa face ne regarde pas du côté des normales. */
    fun triN(a: FloatArray, na: FloatArray, b: FloatArray, nb: FloatArray, c: FloatArray, nc: FloatArray,
             col: Int, mat: Float, glow: Float = 0f) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val wx = c[0] - a[0]; val wy = c[1] - a[1]; val wz = c[2] - a[2]
        val cx = uy * wz - uz * wy; val cy = uz * wx - ux * wz; val cz = ux * wy - uy * wx
        val s = cx * (na[0] + nb[0] + nc[0]) + cy * (na[1] + nb[1] + nc[1]) + cz * (na[2] + nb[2] + nc[2])
        if (s >= 0) { vert(a, na, col, glow, mat); vert(b, nb, col, glow, mat); vert(c, nc, col, glow, mat) }
        else { vert(a, na, col, glow, mat); vert(c, nc, col, glow, mat); vert(b, nb, col, glow, mat) }
    }

    /** Parallélogramme a → b (largeur), a → d (hauteur), découpé en carrés d'environ [cell]. */
    fun grid(a: FloatArray, b: FloatArray, d: FloatArray, n: FloatArray, cell: Float, col: Int, mat: Float) {
        fun len(q: FloatArray) = sqrt((q[0] - a[0]) * (q[0] - a[0]) + (q[1] - a[1]) * (q[1] - a[1]) + (q[2] - a[2]) * (q[2] - a[2]))
        val nu = max(1, (len(b) / cell).toInt()); val nv = max(1, (len(d) / cell).toInt())
        fun p(i: Int, j: Int) = FloatArray(3) { k -> a[k] + (b[k] - a[k]) * i / nu + (d[k] - a[k]) * j / nv }
        for (j in 0 until nv) for (i in 0 until nu) quad(p(i, j), p(i + 1, j), p(i + 1, j + 1), p(i, j + 1), n, col, mat)
    }

    fun quad(a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray, n: FloatArray, col: Int, mat: Float, glow: Float = 0f) {
        val nn = norm(n)
        triN(a, nn, b, nn, c, nn, col, mat, glow); triN(a, nn, c, nn, d, nn, col, mat, glow)
    }

    /** Boîte, tournée autour de X ([rotX]) ou de Z ([rotZ]) autour de son centre. */
    fun box(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float, col: Int, mat: Float,
            glow: Float = 0f, rotX: Float = 0f, rotZ: Float = 0f) {
        val cX = cos(rotX); val sX = sin(rotX); val cZ = cos(rotZ); val sZ = sin(rotZ)
        fun tf(x: Float, y: Float, z: Float, off: Boolean): FloatArray {
            val x1 = x * cZ - y * sZ; val y1 = x * sZ + y * cZ
            val y2 = y1 * cX - z * sX; val z2 = y1 * sX + z * cX
            return if (off) floatArrayOf(cx + x1, cy + y2, cz + z2) else floatArrayOf(x1, y2, z2)
        }
        fun p(x: Int, y: Int, z: Int) = tf(x * hx, y * hy, z * hz, true)
        quad(p(1, -1, -1), p(1, 1, -1), p(1, 1, 1), p(1, -1, 1), tf(1f, 0f, 0f, false), col, mat, glow)
        quad(p(-1, -1, 1), p(-1, 1, 1), p(-1, 1, -1), p(-1, -1, -1), tf(-1f, 0f, 0f, false), col, mat, glow)
        quad(p(-1, 1, -1), p(-1, 1, 1), p(1, 1, 1), p(1, 1, -1), tf(0f, 1f, 0f, false), col, mat, glow)
        quad(p(-1, -1, 1), p(-1, -1, -1), p(1, -1, -1), p(1, -1, 1), tf(0f, -1f, 0f, false), col, mat, glow)
        quad(p(-1, -1, 1), p(1, -1, 1), p(1, 1, 1), p(-1, 1, 1), tf(0f, 0f, 1f, false), col, mat, glow)
        quad(p(1, -1, -1), p(-1, -1, -1), p(-1, 1, -1), p(1, 1, -1), tf(0f, 0f, -1f, false), col, mat, glow)
    }

    /**
     * Profil en hauteur extrudé en largeur (de [x0] à [x1]) : points ([zs], [tops]) de l'avant vers l'arrière,
     * fond à [yBottom]. Dessus en [topCol]/[topMat], flancs en [col]/[mat].
     */
    fun extrudeX(zs: FloatArray, tops: FloatArray, yBottom: Float, x0: Float, x1: Float,
                 col: Int, mat: Float, topCol: Int, topMat: Float) {
        val n = zs.size
        for (k in 0 until n - 1) {
            val dz = zs[k + 1] - zs[k]; val dy = tops[k + 1] - tops[k]
            val nrm = floatArrayOf(0f, -dz, dy)
            if (nrm[1] < 0) { nrm[1] = -nrm[1]; nrm[2] = -nrm[2] }
            quad(floatArrayOf(x0, tops[k], zs[k]), floatArrayOf(x1, tops[k], zs[k]),
                floatArrayOf(x1, tops[k + 1], zs[k + 1]), floatArrayOf(x0, tops[k + 1], zs[k + 1]), nrm, topCol, topMat)
            for (x in floatArrayOf(x0, x1)) {
                val sx = if (x == max(x0, x1)) 1f else -1f
                quad(floatArrayOf(x, yBottom, zs[k]), floatArrayOf(x, yBottom, zs[k + 1]),
                    floatArrayOf(x, tops[k + 1], zs[k + 1]), floatArrayOf(x, tops[k], zs[k]), floatArrayOf(sx, 0f, 0f), col, mat)
            }
        }
        val zf = zs[0]; val zb = zs[n - 1]
        quad(floatArrayOf(x0, yBottom, zf), floatArrayOf(x1, yBottom, zf), floatArrayOf(x1, tops[0], zf),
            floatArrayOf(x0, tops[0], zf), floatArrayOf(0f, 0f, if (zf > zb) 1f else -1f), col, mat)
        quad(floatArrayOf(x0, yBottom, zb), floatArrayOf(x1, yBottom, zb), floatArrayOf(x1, tops[n - 1], zb),
            floatArrayOf(x0, tops[n - 1], zb), floatArrayOf(0f, 0f, if (zf > zb) -1f else 1f), col, mat)
    }

    /**
     * Profil en hauteur sur la largeur ([xs] de gauche à droite, [tops]), extrudé en profondeur de [z0] (arrière)
     * à [z1] (avant). Face avant en [capCol]/[capMat], dessus en [topCol]/[topMat].
     */
    fun extrudeZ(xs: FloatArray, tops: FloatArray, yBottom: Float, z0: Float, z1: Float,
                 col: Int, mat: Float, capCol: Int, capMat: Float, topCol: Int, topMat: Float) {
        val n = xs.size
        for (k in 0 until n - 1) {
            val dx = xs[k + 1] - xs[k]; val dy = tops[k + 1] - tops[k]
            quad(floatArrayOf(xs[k], tops[k], z0), floatArrayOf(xs[k], tops[k], z1),
                floatArrayOf(xs[k + 1], tops[k + 1], z1), floatArrayOf(xs[k + 1], tops[k + 1], z0),
                floatArrayOf(-dy, dx, 0f), topCol, topMat)
            quad(floatArrayOf(xs[k], yBottom, z1), floatArrayOf(xs[k + 1], yBottom, z1),
                floatArrayOf(xs[k + 1], tops[k + 1], z1), floatArrayOf(xs[k], tops[k], z1), floatArrayOf(0f, 0f, 1f), capCol, capMat)
        }
        quad(floatArrayOf(xs[0], yBottom, z0), floatArrayOf(xs[0], yBottom, z1), floatArrayOf(xs[0], tops[0], z1),
            floatArrayOf(xs[0], tops[0], z0), floatArrayOf(-1f, 0f, 0f), col, mat)
        quad(floatArrayOf(xs[n - 1], yBottom, z0), floatArrayOf(xs[n - 1], yBottom, z1), floatArrayOf(xs[n - 1], tops[n - 1], z1),
            floatArrayOf(xs[n - 1], tops[n - 1], z0), floatArrayOf(1f, 0f, 0f), col, mat)
    }

    /** Cylindre debout (normales lissées), couvercle en [topCol]/[topMat]. */
    fun cylinderY(cx: Float, y0: Float, y1: Float, cz: Float, r: Float, seg: Int, col: Int, mat: Float,
                  topCol: Int = col, topMat: Float = mat, r1: Float = r) {
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            val n0 = floatArrayOf(cos(a0), 0f, sin(a0)); val n1 = floatArrayOf(cos(a1), 0f, sin(a1))
            val b0 = floatArrayOf(cx + r * n0[0], y0, cz + r * n0[2]); val b1 = floatArrayOf(cx + r * n1[0], y0, cz + r * n1[2])
            val t0 = floatArrayOf(cx + r1 * n0[0], y1, cz + r1 * n0[2]); val t1 = floatArrayOf(cx + r1 * n1[0], y1, cz + r1 * n1[2])
            triN(b0, n0, b1, n1, t1, n1, col, mat); triN(b0, n0, t1, n1, t0, n0, col, mat)
            val up = floatArrayOf(0f, 1f, 0f)
            triN(floatArrayOf(cx, y1, cz), up, t0, up, t1, up, topCol, topMat)
        }
    }

    /** Cylindre couché le long de Z (de [z0] à [z1]), face avant fermée. */
    fun cylinderZ(cx: Float, cy: Float, z0: Float, z1: Float, r: Float, seg: Int, col: Int, mat: Float, capCol: Int = col, capMat: Float = mat) {
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            val n0 = floatArrayOf(cos(a0), sin(a0), 0f); val n1 = floatArrayOf(cos(a1), sin(a1), 0f)
            val b0 = floatArrayOf(cx + r * n0[0], cy + r * n0[1], z0); val b1 = floatArrayOf(cx + r * n1[0], cy + r * n1[1], z0)
            val t0 = floatArrayOf(cx + r * n0[0], cy + r * n0[1], z1); val t1 = floatArrayOf(cx + r * n1[0], cy + r * n1[1], z1)
            triN(b0, n0, b1, n1, t1, n1, col, mat); triN(b0, n0, t1, n1, t0, n0, col, mat)
            val f = floatArrayOf(0f, 0f, 1f)
            triN(floatArrayOf(cx, cy, z1), f, t0, f, t1, f, capCol, capMat)
        }
    }

    /** Faisceau de lumière : cône du projecteur [apex] jusqu'au disque [base] ; la lueur porte la distance (0 → 1). */
    fun beam(apex: FloatArray, base: FloatArray, r0: Float, r: Float, seg: Int, col: Int) {
        val ax = base[0] - apex[0]; val ay = base[1] - apex[1]; val az = base[2] - apex[2]
        val d = norm(floatArrayOf(ax, ay, az))
        // Deux axes perpendiculaires au faisceau.
        val ref = if (kotlin.math.abs(d[1]) < .9f) floatArrayOf(0f, 1f, 0f) else floatArrayOf(1f, 0f, 0f)
        val u = norm(cross(d, ref)); val v = cross(d, u)
        for (i in 0 until seg) {
            val a0 = (i * 2 * PI / seg).toFloat(); val a1 = ((i + 1) * 2 * PI / seg).toFloat()
            fun dir(a: Float) = floatArrayOf(u[0] * cos(a) + v[0] * sin(a), u[1] * cos(a) + v[1] * sin(a), u[2] * cos(a) + v[2] * sin(a))
            val e0 = dir(a0); val e1 = dir(a1)
            fun at(c: FloatArray, e: FloatArray, rr: Float) = floatArrayOf(c[0] + e[0] * rr, c[1] + e[1] * rr, c[2] + e[2] * rr)
            val p0 = at(apex, e0, r0); val p1 = at(apex, e1, r0); val q0 = at(base, e0, r); val q1 = at(base, e1, r)
            vert(p0, e0, col, 0f, 0f); vert(q0, e0, col, 1f, 0f); vert(q1, e1, col, 1f, 0f)
            vert(p0, e0, col, 0f, 0f); vert(q1, e1, col, 1f, 0f); vert(p1, e1, col, 0f, 0f)
        }
    }

    /**
     * Engrenage centré sur l'origine, dans le plan XY, épais de 2 × [t] : couronne dentée de [rIn] à [rOut],
     * rayons et moyeu.
     */
    fun gear(rOut: Float, rRoot: Float, rIn: Float, teeth: Int, t: Float, col: Int, mat: Float, hubCol: Int, hubMat: Float) {
        val n = teeth * 4
        val radii = floatArrayOf(rRoot, rOut, rOut, rRoot)
        fun pt(k: Int, r: Float, z: Float): FloatArray {
            val a = (k * 2 * PI / n).toFloat()
            return floatArrayOf(r * cos(a), r * sin(a), z)
        }
        for (k in 0 until n) {
            val r0 = radii[k % 4]; val r1 = radii[(k + 1) % 4]
            for (z in floatArrayOf(t, -t)) {
                quad(pt(k, rIn, z), pt(k, r0, z), pt(k + 1, r1, z), pt(k + 1, rIn, z), floatArrayOf(0f, 0f, if (z > 0) 1f else -1f), col, mat)
            }
            // Pourtour denté et bord intérieur de la couronne.
            val a = pt(k, r0, t); val b = pt(k + 1, r1, t)
            val ex = b[0] - a[0]; val ey = b[1] - a[1]
            var nx = ey; var ny = -ex
            if (nx * (a[0] + b[0]) + ny * (a[1] + b[1]) < 0) { nx = -nx; ny = -ny }
            quad(pt(k, r0, -t), pt(k + 1, r1, -t), b, a, floatArrayOf(nx, ny, 0f), col, mat)
            val mid = ((k + .5f) * 2 * PI / n).toFloat()
            quad(pt(k, rIn, -t), pt(k + 1, rIn, -t), pt(k + 1, rIn, t), pt(k, rIn, t),
                floatArrayOf(-cos(mid), -sin(mid), 0f), col, mat)
        }
        val spokes = 5
        for (s in 0 until spokes) {
            val a = (s * 2 * PI / spokes).toFloat()
            val len = rIn * .5f
            box(cos(a) * (rIn * .5f), sin(a) * (rIn * .5f), 0f, len + .1f, rIn * .09f, t * .7f, col, mat, rotZ = a)
        }
        cylinderZ(0f, 0f, -t * 1.5f, t * 1.5f, rIn * .26f, 20, hubCol, hubMat)
    }

    companion object {
        const val STRIDE = 11
        fun norm(v: FloatArray): FloatArray {
            val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-6f)
            return floatArrayOf(v[0] / l, v[1] / l, v[2] / l)
        }
        fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    }
}

/** Petites lampes (halos dessinés face à la caméra) : x, y, z, r, g, b, taille, phase (−1 = fixe, −2 = lueur sans ampoule). */
class CpLamps {
    var data = FloatArray(8 * 256); private set
    var count = 0; private set
    fun add(x: Float, y: Float, z: Float, col: Int, size: Float, phase: Float) {
        if ((count + 1) * 8 > data.size) data = data.copyOf(data.size * 2)
        val o = count * 8
        data[o] = x; data[o + 1] = y; data[o + 2] = z
        data[o + 3] = ((col shr 16) and 255) / 255f; data[o + 4] = ((col shr 8) and 255) / 255f; data[o + 5] = (col and 255) / 255f
        data[o + 6] = size; data[o + 7] = phase
        count++
    }
}

/** Engrenage qui tourne : maillage centré, position, orientation (lacet) et vitesse (rad/s). */
class CpGear(val mesh: CpMesh, val x: Float, val y: Float, val z: Float, val yaw: Float, val speed: Float)

/**
 * Tout ce qui se dessine autour des pièces : caisson, salle, vitres, faisceaux, lampes, engrenages,
 * projecteurs (4 : position, direction + cosinus du cône, couleur).
 */
class CpScenery(
    val machine: CpMesh, val room: CpMesh, val glass: CpMesh, val beams: CpMesh, val lamps: CpLamps,
    val gears: List<CpGear>,
    val spotPos: FloatArray, val spotDir: FloatArray, val spotCol: FloatArray,
    /** Centre du motif du fronton (soleil ou horloge) et rayon de l'horloge. */
    val artCenter: FloatArray, val artRadius: Float,
    /** Zone éclairée par la lumière principale : demi-largeur, avant, arrière, fondu. */
    val pool: FloatArray,
    val theme: CpTheme,
) {
    companion object {
        /** Sol de la salle (le caisson y repose). */
        const val ROOM_FLOOR = -6.5f
        private const val RAIL_H = 2f

        fun build(level: CpLevel): CpScenery {
            val lay = level.layout; val th = lay.theme
            val tiers = lay.tiers; val top = tiers.last()
            val hw = level.halfWidth; val front = level.frontZ; val back = level.backZ
            val board = level.board; val slot = level.slot
            val wallTop = lay.wallTop; val towerTop = lay.towerTop
            val floorY = ROOM_FLOOR
            val m = CpMesh(); val room = CpMesh(); val glass = CpMesh(); val beams = CpMesh(); val lamps = CpLamps()
            val gears = mutableListOf<CpGear>()
            val gz = board?.let { it.zFace + it.gap } ?: top.wallFace
            val outer0 = hw + 2.2f
            // Côtés en pente : plateau évasé vers l'avant (bord avant plus large), caisson élargi devant.
            val sl = lay.slopes
            val hwF = sl?.frontHalfWidth ?: hw
            val outerF = if (sl != null) max(outer0, sl.halfWidthAt(sl.sideOpenZ) + sl.run(sl.height) + SLOPE_RAIL) else outer0
            val dark = 0xFF0C0C0E.toInt()
            val gutterDark = scale(th.gutter, .22f)

            // ---------- Plateaux ----------
            m.box(0f, -.5f, (front + back) / 2, hwF + .6f, .5f, (front - back) / 2, th.field, th.fieldMat)
            m.box(0f, (floorY - 1f) / 2, (front + back) / 2 - .01f, hwF + .6f, (-1f - floorY) / 2, (front - back) / 2, dark, CpMat.MATTE)
            // Bord avant chromé (sous le niveau du plateau : il ne gêne pas les pièces qui tombent) et bande lumineuse.
            m.box(0f, -.14f, front + .06f, hwF + .6f, .13f, .06f, th.trim, th.trimMat)
            m.box(0f, -.44f, front + .03f, hwF + .6f, .06f, .03f, th.strip, CpMat.PAINT, glow = 1f)

            // Obstacles du plateau : séparateurs et plots dans la matière des garnitures (liseré lumineux),
            // bosses comme le plateau qui se soulève.
            for (b in lay.props) when (b.shape) {
                CpBox.POST -> {
                    m.cylinderY(b.cx, b.cy - b.hy, b.cy + b.hy, b.cz, b.hx, 24, th.trim, th.trimMat, topCol = th.strip, topMat = CpMat.PAINT)
                    m.cylinderY(b.cx, b.cy + b.hy, b.cy + b.hy + .03f, b.cz, b.hx * .55f, 16, th.strip, CpMat.PAINT)
                }
                CpBox.BUMP -> {
                    val rad = b.hy; val lift = b.cy + rad          // hauteur du sommet au-dessus du plateau
                    val half = sqrt(maxOf(0f, rad * rad - b.cy * b.cy))
                    val n = 14
                    val zs = FloatArray(n + 1) { k -> b.cz + half - 2 * half * k / n }
                    val tops = FloatArray(n + 1) { k -> val dz = zs[k] - b.cz; maxOf(.002f, b.cy + sqrt(maxOf(0f, rad * rad - dz * dz))) }
                    m.extrudeX(zs, tops, 0f, -b.hx, b.hx, th.shelf, th.shelfMat, th.field, th.fieldMat)
                    if (lift > 0f) m.box(0f, lift + .005f, b.cz, b.hx, .006f, .035f, th.strip, CpMat.PAINT, glow = 1f)
                }
                else -> {
                    m.box(b.cx, b.cy, b.cz, b.hx, b.hy, b.hz, th.trim, th.trimMat)
                    m.box(b.cx, b.cy + b.hy + .008f, b.cz, b.hx * .6f, .01f, b.hz - .05f, th.strip, CpMat.PAINT, glow = 1f)
                }
            }

            // Marches des étages : corps peint, dessus comme le plateau, arête et lampes sur le devant.
            for (i in 1 until tiers.size) {
                val t = tiers[i]; val below = tiers[i - 1]
                val y0 = below.pusherTop - .03f
                val zc = (t.edgeZ + back) / 2; val hz = (t.edgeZ - back) / 2
                m.box(0f, (y0 + t.floorY - .04f) / 2, zc, below.hw, (t.floorY - .04f - y0) / 2, hz, th.shelf, th.shelfMat)
                m.box(0f, t.floorY - .02f, zc, below.hw, .02f, hz, th.field, th.fieldMat)
                m.box(0f, t.floorY - .06f, t.edgeZ + .04f, below.hw, .07f, .05f, th.trim, th.trimMat)
                m.box(0f, y0 + .3f, t.edgeZ + .02f, below.hw, .05f, .02f, th.strip, CpMat.PAINT, glow = 1f)
                val nl = ((2 * below.hw - 1f) / 1.1f).toInt()
                for (k in 0..nl) {
                    val x = -below.hw + .5f + k * (2 * below.hw - 1f) / nl
                    lamps.add(x, (y0 + t.floorY) / 2 + .15f, t.edgeZ + .05f, if (k % 2 == 0) th.lampA else th.lampB, .4f, k * .55f + i)
                }
            }

            // ---------- Planche du haut (fond où glissent les pièces), vitre, cadre ----------
            val gapTop = top.pusherTop - .03f
            m.box(0f, (gapTop + wallTop) / 2, (top.wallFace + back) / 2, top.hw, (wallTop - gapTop) / 2,
                (top.wallFace - back) / 2, th.board, th.boardMat)
            if (board != null) {
                val bw = board.halfWidth
                glass.quad(floatArrayOf(-bw, board.yBottom, gz + .02f), floatArrayOf(bw, board.yBottom, gz + .02f),
                    floatArrayOf(bw, wallTop, gz + .02f), floatArrayOf(-bw, wallTop, gz + .02f), floatArrayOf(0f, 0f, 1f), 0xFFCFE8FF.toInt(), 0f)
                m.box(0f, board.yBottom - .06f, gz + .1f, bw, .06f, .06f, th.trim, th.trimMat)
                for (s in intArrayOf(-1, 1)) m.box(s * (bw - .06f), (board.yBottom + wallTop) / 2, gz + .1f, .06f,
                    (wallTop - board.yBottom) / 2, .06f, th.trim, th.trimMat)
                m.box(0f, wallTop + .1f, board.zFace + board.gap / 2 + .05f, bw, .1f, board.gap / 2 + .1f, th.trim, th.trimMat)
                for (k in 0 until 11) {
                    val x = -bw + 1f + k * (2 * bw - 2f) / 10f
                    lamps.add(x, wallTop - .35f, board.zFace + .08f, if (k % 2 == 0) th.lampB else th.lampA, .5f, k * .7f)
                }
            } else {
                m.box(0f, wallTop - .15f, top.wallFace + .02f, top.hw, .06f, .02f, th.strip, CpMat.PAINT, glow = 1f)
            }

            // ---------- Flancs galbés, vitres de côté ----------
            var curveBack = 0f
            tiers.forEachIndexed { i, t ->
                val last = i == tiers.lastIndex
                // Côtés en pente : ici, seulement les tours (la pente est dessinée plus bas).
                val sloped = sl != null && i == 0
                val railY = if (sl != null && sloped) sl.height else t.floorY + RAIL_H
                val zStart = if (sl != null && sloped) sl.zTower else if (i == 0) lay.sideOpenZ else t.edgeZ - .02f
                val zBack = back - .6f
                val yb = if (i == 0) floorY else tiers[i - 1].floorY + RAIL_H - .01f
                val xIn = t.hw + .03f
                val xOut = outer0 - .3f * i
                val zs = ArrayList<Float>(); val ys = ArrayList<Float>()
                fun pt(z: Float, y: Float) { zs += z; ys += y }
                if (!sloped) { pt(zStart, railY - .3f); pt(zStart - .35f, railY) }
                val zc0 = t.wallFace + 3.4f; val zc1 = t.wallFace + .5f
                if (last) {
                    curveBack = zc1
                    pt(zc0, railY)
                    for (k in 1..16) {
                        val u = k / 16f
                        pt(zc0 - (zc0 - zc1) * u, railY + (towerTop - railY) * (1f - sqrt(1f - u * u)))
                    }
                    pt(zBack, towerTop)
                } else { if (sloped) pt(zStart, railY); pt(zBack, railY) }
                val zArr = zs.toFloatArray(); val yArr = ys.toFloatArray()
                for (s in intArrayOf(-1, 1)) {
                    m.extrudeX(zArr, yArr, yb, s * xIn, s * xOut, th.cabinet, th.cabinetMat, th.railTop, th.railTopMat)
                    val xm = s * (xIn + xOut) / 2
                    // Filets en relief le long des deux arêtes du rebord (partie droite).
                    val zStraight = if (last) zc0 else zBack
                    if (!sloped) for (x in floatArrayOf(s * (xIn + .06f), s * (xOut - .06f)))
                        m.box(x, railY + .025f, (zStart - .35f + zStraight) / 2, .06f, .03f, (zStart - .35f - zStraight) / 2,
                            th.trim, th.trimMat)
                    // Lampes le long du rebord, puis le long de la courbe de la tour.
                    val zEnd = if (last) zc0 else tiers[i + 1].edgeZ + .5f
                    val nl = ((zStart - .7f - zEnd) / .95f).toInt().coerceAtLeast(1)
                    for (k in 0..nl) {
                        val z = zStart - .7f - k * (zStart - .7f - zEnd) / nl
                        lamps.add(xm, railY + .04f, z, th.lampA, .42f, k * .6f + (if (s > 0) 0f else 3.14f))
                    }
                    if (last) for (k in 1..7) {
                        val u = k / 7.5f
                        val z = zc0 - (zc0 - zc1) * u
                        val y = railY + (towerTop - railY) * (1f - sqrt(1f - u * u))
                        lamps.add(xm, y + .06f, z + .06f, th.lampB, .46f, (nl + k) * .6f)
                    }
                    if (th.rivets) {
                        val nr = ((zStart - .6f - zEnd) / .8f).toInt()
                        for (k in 0..nr) {
                            val z = zStart - .6f - k * (zStart - .6f - zEnd) / nr.coerceAtLeast(1)
                            for (x in floatArrayOf(s * (xIn + .3f), s * (xOut - .3f)))
                                m.cylinderY(x, railY - .01f, railY + .05f, z, .08f, 6, th.trim, th.trimMat, r1 = .05f)
                        }
                    }
                    // Vitre au-dessus du rebord, de plus en plus haute vers la planche, et son liseré.
                    val gStart = zStart - .35f
                    val gEnd = if (last) zc1 else tiers[i + 1].edgeZ
                    val yEnd = if (last) wallTop else tiers[i + 1].floorY + 1.2f
                    if (yEnd > railY + .2f && gStart > gEnd) {
                        val gx = s * (t.hw + .015f)
                        glass.quad(floatArrayOf(gx, railY, gStart), floatArrayOf(gx, railY + .6f, gStart),
                            floatArrayOf(gx, yEnd, gEnd), floatArrayOf(gx, railY, gEnd), floatArrayOf(s * -1f, 0f, 0f), 0xFFCFE8FF.toInt(), 0f)
                        val dz = gEnd - gStart; val dy = yEnd - railY - .6f
                        val len = sqrt(dz * dz + dy * dy)
                        m.box(s * (t.hw + .04f), (railY + .6f + yEnd) / 2, (gStart + gEnd) / 2, .04f, .04f, len / 2,
                            th.trim, th.trimMat, rotX = atan2(dy, -dz))
                    }
                }
            }

            // Côtés en pente : muret et pente le long de la course du pousseur, pente évasée jusqu'au bout des côtés.
            if (sl != null) for (s in intArrayOf(-1, 1)) {
                slopeRun(m, lamps, th, s, s * hw, sl.zTower, s * hw, sl.zReach, sl.lowWall, sl, floorY,
                    outer0 - hw - sl.run(sl.height - sl.lowWall))
                slopeRun(m, lamps, th, s, s * hw, sl.zReach, s * sl.halfWidthAt(sl.sideOpenZ), sl.sideOpenZ, 0f, sl, floorY,
                    SLOPE_RAIL)
            }

            // ---------- Goulottes de côté et bac de devant (pièces perdues et gagnées) ----------
            val sideOpen = lay.sideOpenZ
            val wellFront = front + 2.6f
            for (s in intArrayOf(-1, 1)) {
                // Garde extérieure qui descend vers l'avant (son bout se cache dans la façade).
                m.extrudeX(floatArrayOf(wellFront + .1f, sideOpen + .02f), floatArrayOf(-.5f, (sl?.height ?: RAIL_H) - .3f), floorY,
                    s * (hwF + 1.75f), s * outerF, th.cabinet, th.cabinetMat, th.railTop, th.railTopMat)
                // Lueur au fond de la goulotte.
                for (k in 0 until 3) lamps.add(s * (hwF + 1.2f), -3.4f, sideOpen + .5f + k * 1.1f, th.gutter, 1.5f, -2f)
            }
            m.box(0f, -5.3f, (sideOpen + wellFront) / 2, hwF + 1.8f, .15f, (wellFront - sideOpen) / 2, gutterDark, CpMat.PAINT, glow = .25f)
            for (k in 0 until 5) lamps.add(-hwF + 1.5f + k * (2 * hwF - 3f) / 4f, -3.6f, front + 1.2f, th.gutter, 1.7f, -2f)
            // Façade avant : panneau, chapeau, lampes, bande lumineuse, bac à pièces.
            m.box(0f, (floorY - .6f) / 2, wellFront + .2f, outerF, (-.6f - floorY) / 2, .2f, th.cabinet, th.cabinetMat)
            m.box(0f, -.55f, wellFront + .2f, outerF + .05f, .07f, .27f, th.railTop, th.railTopMat)
            m.box(0f, -1.5f, wellFront + .42f, outerF - .4f, .05f, .03f, th.strip, CpMat.PAINT, glow = 1f)
            m.box(0f, -3.4f, wellFront + .7f, 3.6f, .9f, .5f, dark, CpMat.MATTE)
            m.box(0f, -2.48f, wellFront + 1.15f, 3.7f, .06f, .07f, th.trim, th.trimMat)
            run {
                val nl = 22
                for (k in 0..nl) lamps.add(-outerF + .6f + k * (2 * outerF - 1.2f) / nl, -.46f, wellFront + .25f,
                    if (k % 2 == 0) th.lampA else th.lampB, .42f, k * .5f)
            }
            // Dos du caisson.
            m.box(0f, (floorY + towerTop) / 2, back - .9f, outer0, (towerTop - floorY) / 2, .3f, th.cabinet, th.cabinetMat)

            // ---------- Fronton ----------
            val artCenter = FloatArray(3); var artRadius = 1f
            val towerX = top.hw + .03f
            if (slot != null && board != null) {
                val frontTop = slot.panelY + slot.panelHalfH + .45f
                val zf = gz + .12f
                m.box(0f, (wallTop + .2f + frontTop) / 2, (back - .6f + zf) / 2, towerX, (frontTop - wallTop - .2f) / 2,
                    (zf - back + .6f) / 2, th.cabinet, th.cabinetMat)
                m.box(0f, slot.panelY, zf + .02f, slot.panelHalfW + 1.1f, slot.panelHalfH + .55f, .02f, th.board, CpMat.PAINT)
                val fw = slot.panelHalfW + .18f; val fh = slot.panelHalfH + .18f; val fz = slot.panelZ - .05f
                m.box(0f, slot.panelY + fh - .08f, fz, fw, .08f, .08f, th.trim, th.trimMat)
                m.box(0f, slot.panelY - fh + .08f, fz, fw, .08f, .08f, th.trim, th.trimMat)
                for (s in intArrayOf(-1, 1)) {
                    m.box(s * (fw - .08f), slot.panelY, fz, .08f, fh, .08f, th.trim, th.trimMat)
                    for (k in 0 until 6) {
                        val y = slot.panelY - slot.panelHalfH + .2f + k * (2 * slot.panelHalfH - .4f) / 5f
                        lamps.add(s * (fw + .5f), y, zf + .1f, if (k % 2 == 0) th.lampA else th.lampB, .5f, k * .8f)
                    }
                }
                // Couronne en arc au-dessus de l'écran, soleil qui tourne et ampoules.
                val w = slot.panelHalfW + 1.4f
                arch(m, lamps, -w, w, frontTop, frontTop + .35f, frontTop + 1.9f, back - .6f, zf, th, 24)
                artCenter[0] = 0f; artCenter[1] = frontTop + .1f; artCenter[2] = zf
                m.box(0f, frontTop + .06f, zf + .03f, w, .06f, .03f, th.trim, th.trimMat)
            } else {
                val yb = wallTop + .2f
                val w = towerX
                arch(m, lamps, -w, w, yb, towerTop, wallTop + 3.6f, back - .6f, gz + .15f, th, 32)
                m.box(0f, yb + .08f, gz + .18f, w, .08f, .03f, th.trim, th.trimMat)
                if (th.artMat == CpMat.CLOCK) {
                    artCenter[0] = 0f; artCenter[1] = wallTop + 1.95f; artCenter[2] = gz + .15f
                    artRadius = min(w * .5f, 1.35f)
                } else { artCenter[0] = 0f; artCenter[1] = yb + .2f; artCenter[2] = gz + .15f }
            }
            // Pommeaux au sommet des tours.
            for (s in intArrayOf(-1, 1)) {
                val x = s * (towerX + outer0 - .3f * tiers.lastIndex) / 2
                val z = curveBack - .6f
                m.cylinderY(x, towerTop, towerTop + .35f, z, .5f, 20, th.trim, th.trimMat)
                m.cylinderY(x, towerTop + .35f, towerTop + .7f, z, .32f, 20, th.trim, th.trimMat)
                lamps.add(x, towerTop + .95f, z, th.lampA, 1.1f, -1f)
            }

            // ---------- Salle ----------
            val rx = hw + 20f; val rzb = back - 8f; val rzf = front + 46f; val ry = floorY + 52f
            // Sol et murs en grille : les flaques des projecteurs sont calculées aux sommets.
            room.grid(floatArrayOf(-rx, floorY, rzb), floatArrayOf(rx, floorY, rzb), floatArrayOf(-rx, floorY, rzf),
                floatArrayOf(0f, 1f, 0f), 2f, th.roomFloor, th.roomFloorMat)
            room.grid(floatArrayOf(-rx, floorY, rzb), floatArrayOf(rx, floorY, rzb), floatArrayOf(-rx, ry, rzb),
                floatArrayOf(0f, 0f, 1f), 1.4f, th.wall, th.wallMat)
            room.quad(floatArrayOf(-rx, floorY, rzf), floatArrayOf(rx, floorY, rzf), floatArrayOf(rx, ry, rzf),
                floatArrayOf(-rx, ry, rzf), floatArrayOf(0f, 0f, -1f), th.wall, th.wallMat)
            for (s in intArrayOf(-1, 1)) room.grid(floatArrayOf(s * rx, floorY, rzb), floatArrayOf(s * rx, floorY, rzf),
                floatArrayOf(s * rx, ry, rzb), floatArrayOf(-s.toFloat(), 0f, 0f), 1.6f, th.wall, th.wallMat)
            room.quad(floatArrayOf(-rx, ry, rzb), floatArrayOf(rx, ry, rzb), floatArrayOf(rx, ry, rzf),
                floatArrayOf(-rx, ry, rzf), floatArrayOf(0f, -1f, 0f), dark, CpMat.MATTE)
            // Plinthes.
            room.box(0f, floorY + .4f, rzb + .1f, rx, .4f, .1f, scale(th.wall, .45f), CpMat.PAINT)
            for (s in intArrayOf(-1, 1)) room.box(s * (rx - .1f), floorY + .4f, (rzb + rzf) / 2, .1f, .4f, (rzf - rzb) / 2,
                scale(th.wall, .45f), CpMat.PAINT)
            // Socle du caisson.
            room.box(0f, floorY + .25f, (back + wellFront) / 2, outer0 + .4f, .25f, (wellFront - back) / 2 + 1.2f, dark, CpMat.MATTE)

            // Projecteurs (salle seulement) : 0 et 1 font des flaques sur le mur du fond, 2 et 3 sur les murs de côté.
            val spotPos = FloatArray(12); val spotDir = FloatArray(16); val spotCol = FloatArray(12)
            fun spot(i: Int, p: FloatArray, target: FloatArray, cosOuter: Float, power: Float) {
                p.copyInto(spotPos, i * 3)
                val d = CpMesh.norm(floatArrayOf(target[0] - p[0], target[1] - p[1], target[2] - p[2]))
                spotDir[i * 4] = d[0]; spotDir[i * 4 + 1] = d[1]; spotDir[i * 4 + 2] = d[2]; spotDir[i * 4 + 3] = cosOuter
                spotCol[i * 3] = ((th.spot shr 16) and 255) / 255f * power
                spotCol[i * 3 + 1] = ((th.spot shr 8) and 255) / 255f * power
                spotCol[i * 3 + 2] = (th.spot and 255) / 255f * power
            }
            for ((i, s) in intArrayOf(-1, 1).withIndex()) {
                val x = s * (hw + 10f)
                spot(i, floatArrayOf(x, floorY + 36f, rzb + 2.2f), floatArrayOf(x, floorY + 6f, rzb + .2f), .955f, 2.6f)
                room.cylinderY(x, floorY + 36f, floorY + 37.2f, rzb + 2.2f, .55f, 16, dark, CpMat.PAINT)
            }
            for ((i, s) in intArrayOf(-1, 1).withIndex()) {
                val x = s * (rx - 2.2f); val z = back + 4f
                spot(2 + i, floatArrayOf(x, floorY + 36f, z), floatArrayOf(s * (rx - .2f), floorY + 6f, z), .955f, 2.6f)
                room.cylinderY(x, floorY + 36f, floorY + 37.2f, z, .55f, 16, dark, CpMat.PAINT)
            }
            val fieldMid = floatArrayOf(0f, 0f, (front + top.wallFace) / 2)

            when (th.style) {
                CpStyle.WOOD, CpStyle.NEON -> {
                    // Deux projecteurs suspendus qui éclairent la planche, faisceaux visibles.
                    for ((i, s) in intArrayOf(-1, 1).withIndex()) {
                        val p = floatArrayOf(s * (top.hw - 3f), towerTop + 4.2f, gz + 3.4f)
                        val target = floatArrayOf(s * (top.hw - 4f), (board?.yBottom ?: wallTop) + .4f, top.wallFace + .1f)
                        val d = CpMesh.norm(floatArrayOf(target[0] - p[0], target[1] - p[1], target[2] - p[2]))
                        m.cylinderY(p[0], p[1] - .1f, p[1] + .9f, p[2], .42f, 18, dark, CpMat.PAINT, r1 = .5f)
                        m.cylinderY(p[0], p[1] - .2f, p[1] - .1f, p[2], .45f, 18, th.trim, th.trimMat)
                        room.box(p[0], (p[1] + ry) / 2, p[2], .03f, (ry - p[1]) / 2, .03f, dark, CpMat.MATTE)
                        lamps.add(p[0] + d[0] * .3f, p[1] - .25f, p[2] + d[2] * .3f, 0xFFFFF2D8.toInt(), .9f, -1f)
                        beams.beam(floatArrayOf(p[0], p[1] - .25f, p[2]), target, .35f, 3.2f, 24, th.spot)
                    }
                }
                CpStyle.CASINO -> {
                    // Colonnes dorées entre les rideaux ; deux faisceaux du plafond sur le plateau.
                    for (x in floatArrayOf(hw + 6f, hw + 14f)) for (s in intArrayOf(-1, 1)) {
                        room.cylinderY(s * x, floorY, ry, rzb + 1.2f, .8f, 24, 0xFFE0B24A.toInt(), CpMat.GOLD)
                        room.box(s * x, floorY + .6f, rzb + 1.2f, 1.2f, .6f, 1.1f, 0xFFE0B24A.toInt(), CpMat.GOLD)
                    }
                    for ((i, s) in intArrayOf(-1, 1).withIndex()) {
                        val p = floatArrayOf(s * 7f, floorY + 34f, front - 2f)
                        val target = floatArrayOf(s * 3.5f, 0f, fieldMid[2])
                        beams.beam(p, target, .5f, 4.2f, 24, th.spot)
                    }
                }
                CpStyle.STONE -> {
                    // Engrenages au mur du fond et sur les côtés ; l'horloge du fronton est éclairée.
                    fun g(x: Float, y: Float, z: Float, r: Float, teeth: Int, yaw: Float, speed: Float) {
                        val gm = CpMesh()
                        gm.gear(r, r - .55f, r * .72f, teeth, .35f, 0xFF6E727A.toInt(), CpMat.BRUSHED, 0xFFD4A840.toInt(), CpMat.GOLD)
                        gears += CpGear(gm, x, y, z, yaw, speed)
                    }
                    // Le petit engrène le grand (centres à r1 + r2 − dent, à 50°).
                    val g1x = -(hw + 8f); val g1y = floorY + 18f
                    val reach = 6.5f + 3.6f - .55f
                    g(g1x, g1y, rzb + .6f, 6.5f, 18, 0f, .12f)
                    g(g1x + reach * .643f, g1y + reach * .766f, rzb + 1.1f, 3.6f, 10, 0f, -.12f * 6.5f / 3.6f)
                    g(hw + 7.5f, floorY + 22f, rzb + .6f, 5.2f, 14, 0f, -.15f)
                    for (s in intArrayOf(-1, 1)) g(s * (rx - .5f), floorY + 15f, -2f, 5.5f, 16, -s * (PI / 2).toFloat(), .1f * s)
                }
                CpStyle.ROYAL -> {
                    // Arches d'ampoules dorées au mur du fond.
                    for ((cx, r) in listOf(0f to hw + 5f, -(hw + 12f) to 4.5f, (hw + 12f) to 4.5f)) {
                        val baseY = floorY + (if (cx == 0f) 14f else 8f)
                        bulbArch(room, lamps, cx, baseY, rzb + .25f, r, th)
                    }
                }
            }

            val pool = floatArrayOf(outerF + 1f, wellFront + 1.5f, back - 1.5f, 6f)
            return CpScenery(m, room, glass, beams, lamps, gears, spotPos, spotDir, spotCol, artCenter, artRadius, pool, th)
        }

        /**
         * Fronton en arc : de [x0] à [x1], bas à [yb], épaules à [yS], sommet à [yP], de [z0] (arrière) à [z1] (avant).
         * Face avant = motif du thème, dessus = liseré ; ampoules le long de l'arc.
         */
        private fun arch(m: CpMesh, lamps: CpLamps, x0: Float, x1: Float, yb: Float, yS: Float, yP: Float, z0: Float, z1: Float,
                         th: CpTheme, n: Int) {
            val w = (x1 - x0) / 2; val cx = (x0 + x1) / 2
            val xs = FloatArray(n + 1); val ts = FloatArray(n + 1)
            for (k in 0..n) {
                val u = -1f + 2f * k / n
                xs[k] = cx + u * w
                ts[k] = yS + (yP - yS) * sqrt(max(0f, 1f - u * u))
            }
            m.extrudeZ(xs, ts, yb, z0, z1 - .2f, th.cabinet, th.cabinetMat, th.cabinet, th.cabinetMat, th.cabinet, th.cabinetMat)
            // Avant : bandeau un peu plus haut, face = motif du thème, tranche = liseré.
            val rim = FloatArray(n + 1) { ts[it] + .12f }
            m.extrudeZ(xs, rim, yb, z1 - .2f, z1, th.cabinet, th.cabinetMat, th.art, th.artMat, th.trim, th.trimMat)
            val nl = 17
            for (k in 0..nl) {
                val u = -.94f + 1.88f * k / nl
                val y = yS + (yP - yS) * sqrt(max(0f, 1f - u * u))
                lamps.add(cx + u * w, y - .28f, z1 + .06f, if (k % 2 == 0) th.lampA else th.lampB, .5f, k * .45f)
            }
        }

        /** Rebord plat au sommet d'une pente de côté. */
        private const val SLOPE_RAIL = .6f

        /**
         * Côté en pente [s] (-1 gauche, 1 droite) le long de la ligne ([ax], [az]) → ([bx], [bz]) : muret droit jusqu'à
         * [hv] (0 = pas de muret), pente penchée vers l'extérieur jusqu'au rebord (hauteur des pentes), rebord large de
         * [railW], face extérieure jusqu'à [yb], bouts fermés, lampes sur le rebord (mêmes mesures que la physique).
         */
        private fun slopeRun(m: CpMesh, lamps: CpLamps, th: CpTheme, s: Int, ax: Float, az: Float, bx: Float, bz: Float,
                             hv: Float, sl: CpSlopes, yb: Float, railW: Float) {
            val dx = bx - ax; val dz = bz - az
            val len = sqrt(dx * dx + dz * dz)
            val px = s * dz / len; val pz = -s * dx / len          // vers l'extérieur, à plat
            val h = sl.height; val run = sl.run(h - hv)
            fun at(x: Float, z: Float, off: Float, y: Float) = floatArrayOf(x + px * off, y, z + pz * off)
            val a0 = at(ax, az, 0f, hv); val b0 = at(bx, bz, 0f, hv)
            val a1 = at(ax, az, run, h); val b1 = at(bx, bz, run, h)
            val a2 = at(ax, az, run + railW, h); val b2 = at(bx, bz, run + railW, h)
            if (hv > 0f) m.quad(at(ax, az, 0f, 0f), at(bx, bz, 0f, 0f), b0, a0, floatArrayOf(-px, 0f, -pz), th.cabinet, th.cabinetMat)
            val cL = cos(sl.lean); val sLn = sin(sl.lean)
            m.quad(a0, b0, b1, a1, floatArrayOf(-px * cL, sLn, -pz * cL), th.cabinet, th.cabinetMat)
            m.quad(a1, b1, b2, a2, floatArrayOf(0f, 1f, 0f), th.railTop, th.railTopMat)
            m.quad(a2, b2, at(bx, bz, run + railW, yb), at(ax, az, run + railW, yb), floatArrayOf(px, 0f, pz), th.cabinet, th.cabinetMat)
            for ((ex, ez, sign) in listOf(Triple(ax, az, -1f), Triple(bx, bz, 1f))) {
                val n = floatArrayOf(sign * dx / len, 0f, sign * dz / len)
                m.quad(at(ex, ez, 0f, yb), at(ex, ez, 0f, hv), at(ex, ez, run, h), at(ex, ez, run, yb), n, th.cabinet, th.cabinetMat)
                m.quad(at(ex, ez, run, yb), at(ex, ez, run, h), at(ex, ez, run + railW, h), at(ex, ez, run + railW, yb), n,
                    th.cabinet, th.cabinetMat)
            }
            val nl = (len / .95f).toInt().coerceAtLeast(1)
            for (k in 0..nl) {
                val u = k / nl.toFloat()
                val q = at(ax + dx * u, az + dz * u, run + railW / 2, h + .04f)
                lamps.add(q[0], q[1], q[2], if (k % 2 == 0) th.lampA else th.lampB, .42f, k * .6f + (if (s > 0) 0f else 3.14f))
            }
        }

        /** Arche d'ampoules au mur : piliers et demi-cercle dorés, ampoules qui courent. */
        private fun bulbArch(room: CpMesh, lamps: CpLamps, cx: Float, baseY: Float, z: Float, r: Float, th: CpTheme) {
            val gold = 0xFFE8B850.toInt()
            for (s in intArrayOf(-1, 1)) room.box(cx + s * r, (ROOM_FLOOR + baseY) / 2, z, .35f, (baseY - ROOM_FLOOR) / 2, .2f, gold, CpMat.GOLD)
            val seg = 18
            for (k in 0 until seg) {
                val a0 = (k * PI / seg).toFloat(); val a1 = ((k + 1) * PI / seg).toFloat()
                val am = (a0 + a1) / 2
                val len = 2 * r * sin((a1 - a0) / 2)
                room.box(cx + r * cos(am), baseY + r * sin(am), z, len / 2 + .02f, .35f, .2f, gold, CpMat.GOLD, rotZ = am + (PI / 2).toFloat())
            }
            val nb = 26
            for (k in 0..nb) {
                val a = (k * PI / nb).toFloat()
                lamps.add(cx + r * cos(a), baseY + r * sin(a), z + .3f, if (k % 2 == 0) th.lampA else th.lampB, .7f, k * .4f)
            }
            for (s in intArrayOf(-1, 1)) for (k in 0 until 8) {
                lamps.add(cx + s * r, baseY - 1f - k * ((baseY - ROOM_FLOOR - 1.5f) / 8f), z + .3f, th.lampA, .6f, (nb + k) * .4f)
            }
        }

        private fun scale(c: Int, k: Float): Int {
            val r = (((c shr 16) and 255) * k).toInt().coerceIn(0, 255)
            val g = (((c shr 8) and 255) * k).toInt().coerceIn(0, 255)
            val b = ((c and 255) * k).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
