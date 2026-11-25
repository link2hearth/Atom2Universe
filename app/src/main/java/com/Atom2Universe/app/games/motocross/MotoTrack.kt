package com.Atom2Universe.app.games.motocross

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Une piste : mètres, Y vers le haut, départ à gauche. Tout ce qui est solide est fait de
 * segments et de cercles ; le dessin et les collisions lisent les mêmes formes.
 */
internal class MotoTrack(
    /** Le sol principal, de gauche à droite (x, y, x, y…). Les murs verticaux sont permis. */
    val ground: FloatArray,
    val polys: List<Poly>,
    val decks: List<Deck>,
    val discs: List<Disc>,
    val props: List<Prop>,
    val seesaws: List<Seesaw>,
    val loops: List<Loop>,
    val rides: List<Ride>,
    /** Le premier est le départ. */
    val checkpoints: List<Spot>,
    val pickups: List<Spot>,
    val finish: Spot,
    val killY: Float,
) {
    enum class Look { CRATE, ROCK, CONCRETE, CONTAINER, WOOD, STEEL, LOG, PIPE, TYRE, BOULDER, BARREL }

    /** Contour fermé, dans le sens des aiguilles d'une montre. */
    class Poly(val points: FloatArray, val look: Look, val grip: Float = 1f)
    /** Passerelle : solide par-dessus seulement, on passe dessous sans la toucher. */
    class Deck(val points: FloatArray, val look: Look)
    class Disc(val x: Float, val y: Float, val r: Float, val look: Look, val grip: Float = 1f)
    /** Objet rond qui roule quand on le pousse. */
    class Prop(val x: Float, val y: Float, val r: Float, val mass: Float, val look: Look)
    /** Planche sur pivot ; [bias] > 0 la fait retomber du côté droit. */
    class Seesaw(val x: Float, val y: Float, val half: Float, val minAngle: Float,
                 val maxAngle: Float, val startAngle: Float, val bias: Float) {
        val segs = MotoSegments().apply {
            chain(floatArrayOf(-half, 0f, half, 0f, half, -THICK, -half, -THICK), closed = true, grip = .9f)
        }
        companion object { const val THICK = .14f }
    }
    class Loop(val cx: Float, val cy: Float, val r: Float)

    /**
     * Looping ouvert, en goutte : on monte le mur d'entrée, on passe la tête en bas sous le
     * sommet, on redescend de l'autre côté et l'on ressort plus haut, sur une passerelle qui
     * repasse au-dessus de l'entrée puis redescend au sol. [entry] (phase 0) et [exit] (phase 1)
     * se recouvrent en haut à gauche ; la moitié qu'on ne suit pas n'existe pas pour la moto.
     * [exitFrom] : longueur de [entry] au premier point de [exit] (pour mesurer l'avancée).
     */
    class Ride(val entry: FloatArray, val exit: FloatArray, val exitFrom: Float,
               val entryX: Float, val groundY: Float, val topX: Float, val topY: Float, val leftX: Float,
               val wallX: Float, val exitY: Float, val endX: Float) {
        private val entryCum = cumulate(entry)
        private val exitCum = cumulate(exit)
        /** Ce que le tracé ajoute à la simple distance en x. */
        val extra = exitFrom + exitCum.last() - (endX - entryX)
        /** Cadre de la caméra : centre et demi-hauteur du looping. */
        val frameX = (leftX + wallX) / 2f
        val frameY = (groundY + topY + (wallX - topX)) / 2f
        val frameR = (topY + (wallX - topX) - groundY) / 2f + 1f

        /** Longueur parcourue le long du tracé jusqu'au point le plus proche de (x, y). */
        fun along(phase: Int, x: Float, y: Float): Float {
            val pts = if (phase == 0) entry else exit
            val cum = if (phase == 0) entryCum else exitCum
            var best = Float.MAX_VALUE; var at = 0
            for (i in cum.indices) {
                val dx = pts[i * 2] - x; val dy = pts[i * 2 + 1] - y
                val d = dx * dx + dy * dy
                if (d < best) { best = d; at = i }
            }
            return if (phase == 0) cum[at] else exitFrom + cum[at]
        }

        private companion object {
            fun cumulate(p: FloatArray): FloatArray {
                val out = FloatArray(p.size / 2)
                for (i in 1 until out.size) {
                    val dx = p[i * 2] - p[i * 2 - 2]; val dy = p[i * 2 + 1] - p[i * 2 - 1]
                    out[i] = out[i - 1] + kotlin.math.sqrt(dx * dx + dy * dy)
                }
                return out
            }
        }
    }
    class Spot(val x: Float, val y: Float)

    val segs = MotoSegments()
    val minX: Float
    val maxX: Float
    private val cells: Int
    private val segStart: IntArray
    private val segItems: IntArray
    private val discStart: IntArray
    private val discItems: IntArray

    init {
        segs.chain(ground, closed = false)
        for (p in polys) segs.chain(p.points, closed = true, grip = p.grip)
        for (d in decks) segs.chain(d.points, closed = false, grip = .95f, oneWay = true)
        for ((id, loop) in loops.withIndex()) {
            // Deux moitiés qui se recouvrent au sommet : on entre par la droite, on sort par
            // la gauche, et la moitié qu'on ne suit pas n'existe pas pour la moto.
            segs.chain(arc(loop, -80f, 135f), closed = false, loop = id, phase = 0)
            segs.chain(arc(loop, 45f, 260f), closed = false, loop = id, phase = 1)
        }
        // Les loopings ouverts suivent les ronds dans la numérotation des phases.
        for ((i, ride) in rides.withIndex()) {
            segs.chain(ride.entry, closed = false, loop = loops.size + i, phase = 0)
            segs.chain(ride.exit, closed = false, grip = .95f, loop = loops.size + i, phase = 1)
        }
        minX = ground[0]
        maxX = ground[ground.size - 2]
        cells = max(1, floor((maxX - minX) / CELL).toInt() + 1)
        val segCount = IntArray(cells + 1)
        for (i in 0 until segs.size) for (c in cell(min(segs.ax[i], segs.bx[i]))..cell(max(segs.ax[i], segs.bx[i]))) segCount[c + 1]++
        for (c in 0 until cells) segCount[c + 1] += segCount[c]
        segStart = segCount.copyOf()
        segItems = IntArray(segCount[cells])
        val fill = segCount.copyOf()
        for (i in 0 until segs.size) for (c in cell(min(segs.ax[i], segs.bx[i]))..cell(max(segs.ax[i], segs.bx[i]))) segItems[fill[c]++] = i
        val discCount = IntArray(cells + 1)
        for (d in discs) for (c in cell(d.x - d.r)..cell(d.x + d.r)) discCount[c + 1]++
        for (c in 0 until cells) discCount[c + 1] += discCount[c]
        discStart = discCount.copyOf()
        discItems = IntArray(discCount[cells])
        val fillDisc = discCount.copyOf()
        for ((i, d) in discs.withIndex()) for (c in cell(d.x - d.r)..cell(d.x + d.r)) discItems[fillDisc[c]++] = i
    }

    fun cell(x: Float): Int = floor((x - minX) / CELL).toInt().coerceIn(0, cells - 1)
    fun segFrom(cell: Int) = segStart[cell]
    fun segTo(cell: Int) = segStart[cell + 1]
    fun segAt(k: Int) = segItems[k]
    fun discFrom(cell: Int) = discStart[cell]
    fun discTo(cell: Int) = discStart[cell + 1]
    fun discAt(k: Int) = discItems[k]

    /** Hauteur du sol principal en [x] (le point le plus haut s'il y a un mur). */
    fun groundY(x: Float): Float {
        var best = Float.NEGATIVE_INFINITY
        // Recherche par moitiés du premier point à gauche de x : la piste sans fin compte des
        // dizaines de milliers de points, et le décor interroge le sol des centaines de fois par image.
        var lo = 0
        var hi = ground.size / 2 - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (ground[mid * 2] < x) lo = mid else hi = mid - 1
        }
        var i = lo * 2
        while (i + 3 < ground.size) {
            val x1 = ground[i]; val x2 = ground[i + 2]
            if (x in x1..x2) {
                val y = if (x2 - x1 < 1e-4f) max(ground[i + 1], ground[i + 3])
                else ground[i + 1] + (ground[i + 3] - ground[i + 1]) * (x - x1) / (x2 - x1)
                if (y > best) best = y
            } else if (x1 > x) break
            i += 2
        }
        return if (best == Float.NEGATIVE_INFINITY) 0f else best
    }

    companion object {
        const val CELL = 2f

        fun arc(loop: Loop, fromDeg: Float, toDeg: Float): FloatArray {
            val steps = max(8, ((toDeg - fromDeg) / 360f * 2f * PI.toFloat() * loop.r / .3f).toInt())
            val out = FloatArray((steps + 1) * 2)
            for (i in 0..steps) {
                val a = Math.toRadians((fromDeg + (toDeg - fromDeg) * i / steps).toDouble()).toFloat()
                out[i * 2] = loop.cx + cos(a) * loop.r
                out[i * 2 + 1] = loop.cy + sin(a) * loop.r
            }
            return out
        }
    }
}
