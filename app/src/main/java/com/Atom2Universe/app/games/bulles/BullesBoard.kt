package com.Atom2Universe.app.games.bulles

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Le plateau des bulles : une grille en quinconce accrochée au plafond, et la géométrie du tir.
 *
 * Tout se mesure en **diamètres de bulle**. Une rangée « large » porte [COLS] bulles, la suivante,
 * décalée d'un demi-diamètre, en porte une de moins : le plateau reste symétrique. Aucune classe
 * Android ici : le robot et les tests jouent avec le même moteur que l'écran.
 */
class BullesBoard {

    /** Une bulle qui quitte le plateau, à l'endroit où elle était ; [order] = rang dans l'éclatement. */
    class Piece(val x: Float, val y: Float, val kind: Int, val order: Int)

    /** Ce qu'un tir a fait : les bulles éclatées (trois ou plus de la même couleur) et celles qui tombent. */
    class Result(val popped: List<Piece>, val dropped: List<Piece>)

    /**
     * Le trajet d'un tir : [points] = sommets (x, y) du départ à la case d'arrivée, rebonds compris ;
     * l'avant-dernier sommet est l'endroit du contact, le dernier le centre de la case ([row], [col]).
     */
    class Shot(val points: FloatArray, val row: Int, val col: Int) {
        val length: Float = run {
            var sum = 0f
            for (i in 2 until points.size step 2) {
                val dx = points[i] - points[i - 2]
                val dy = points[i + 1] - points[i - 1]
                sum += sqrt(dx * dx + dy * dy)
            }
            sum
        }
    }

    val cells = IntArray(ROWS * COLS) { EMPTY }

    /** 0 : la rangée du haut est large ; 1 : elle est étroite. Bascule quand une rangée arrive par le haut. */
    var parity = 0
        private set

    /** De combien de rangées le plafond est descendu. */
    var drop = 0

    fun copy(): BullesBoard = BullesBoard().also {
        cells.copyInto(it.cells)
        it.parity = parity
        it.drop = drop
    }

    fun wide(row: Int) = (row + parity) % 2 == 0
    fun width(row: Int) = if (wide(row)) COLS else COLS - 1
    fun valid(row: Int, col: Int) = row in 0 until ROWS && col in 0 until width(row)
    operator fun get(row: Int, col: Int) = cells[row * COLS + col]
    operator fun set(row: Int, col: Int, kind: Int) { cells[row * COLS + col] = kind }

    fun x(row: Int, col: Int) = (if (wide(row)) 0.5f else 1f) + col
    fun y(row: Int) = 0.5f + (row + drop) * ROW_H

    /** Le bas du plafond : une bulle qui monte jusque-là s'y accroche. */
    val ceilingY get() = drop * ROW_H

    /** Les six voisines d'une case (celles qui existent). */
    inline fun neighbours(row: Int, col: Int, visit: (Int, Int) -> Unit) {
        if (col > 0) visit(row, col - 1)
        if (col + 1 < width(row)) visit(row, col + 1)
        // Une rangée large touche les colonnes col - 1 et col de ses voisines étroites ; une étroite, col et col + 1.
        val first = if (wide(row)) col - 1 else col
        for (r in intArrayOf(row - 1, row + 1)) {
            if (r !in 0 until ROWS) continue
            if (first in 0 until width(r)) visit(r, first)
            if (first + 1 in 0 until width(r)) visit(r, first + 1)
        }
    }

    // ── Comptes ──────────────────────────────────────────────────────────────

    fun count(): Int = cells.count { it != EMPTY }
    fun colored(): Int = cells.count { it in 0 until COLORS }
    fun gems(): Int = cells.count { it == GEM }

    /** Quelles couleurs restent au plateau. */
    fun present(): BooleanArray {
        val out = BooleanArray(COLORS)
        for (kind in cells) if (kind in 0 until COLORS) out[kind] = true
        return out
    }

    /** La rangée occupée la plus basse, plafond compris (-1 si le plateau est vide). */
    fun lowest(): Int {
        for (i in cells.indices.reversed()) if (cells[i] != EMPTY) return i / COLS + drop
        return -1
    }

    /** Une bulle a passé la ligne du bas. */
    fun overflow(): Boolean = lowest() >= LIMIT

    // ── Le tir ───────────────────────────────────────────────────────────────

    /**
     * Le trajet d'une bulle tirée avec l'[angle] donné (radians depuis la verticale, positif à
     * droite) : elle rebondit sur les côtés et s'arrête au plafond ou contre une autre bulle.
     * `null` si aucune case ne peut la recevoir (plateau plein).
     */
    fun trace(angle: Float): Shot? {
        val a = angle.coerceIn(-MAX_ANGLE, MAX_ANGLE)
        var dx = sin(a) * STEP
        val dy = -cos(a) * STEP
        var px = LAUNCH_X
        var py = LAUNCH_Y
        val points = ArrayList<Float>(10)
        points += px; points += py
        val top = ceilingY + 0.5f
        // Sous la bulle la plus basse, rien à toucher : on saute le test.
        val reach = y(lowest().coerceAtLeast(0) - drop) + 1f
        var guard = 0
        while (guard++ < 6000) {
            px += dx
            py += dy
            if (px < 0.5f) {
                px = 1f - px; dx = -dx
                points += 0.5f; points += py
            } else if (px > WIDTH - 0.5f) {
                px = 2f * (WIDTH - 0.5f) - px; dx = -dx
                points += WIDTH - 0.5f; points += py
            }
            if (py <= top || (py < reach && touches(px, py))) {
                val cell = landing(px, py.coerceAtLeast(top))
                if (cell < 0) return null
                points += px; points += py.coerceAtLeast(top)
                points += x(cell / COLS, cell % COLS); points += y(cell / COLS)
                return Shot(points.toFloatArray(), cell / COLS, cell % COLS)
            }
        }
        return null
    }

    private fun nearestRow(py: Float) = floor((py - 0.5f) / ROW_H - drop + 0.5f).toInt()

    private fun touches(px: Float, py: Float): Boolean {
        val r0 = nearestRow(py)
        for (r in r0 - 1..r0 + 1) {
            if (r !in 0 until ROWS) continue
            val off = if (wide(r)) 0.5f else 1f
            val c0 = floor(px - off + 0.5f).toInt()
            val cy = y(r)
            for (c in c0 - 1..c0 + 1) {
                if (c !in 0 until width(r) || cells[r * COLS + c] == EMPTY) continue
                val ex = px - (off + c)
                val ey = py - cy
                if (ex * ex + ey * ey < HIT * HIT) return true
            }
        }
        return false
    }

    /** La case libre la plus proche du point de contact, parmi celles qui tiennent (plafond ou voisine). */
    private fun landing(px: Float, py: Float): Int {
        val r0 = nearestRow(py).coerceIn(0, ROWS - 1)
        var best = -1
        var bestDistance = Float.MAX_VALUE
        fun consider(r: Int, c: Int) {
            if (!valid(r, c) || cells[r * COLS + c] != EMPTY || !holds(r, c)) return
            val ex = px - x(r, c)
            val ey = py - y(r)
            val d = ex * ex + ey * ey
            if (d < bestDistance) { bestDistance = d; best = r * COLS + c }
        }
        val c0 = floor(px - 0.5f).toInt()
        for (r in r0 - 1..r0 + 1) for (c in c0 - 2..c0 + 2) consider(r, c)
        if (best < 0) for (r in 0 until ROWS) for (c in 0 until width(r)) consider(r, c)
        return best
    }

    private fun holds(row: Int, col: Int): Boolean {
        if (row == 0) return true
        var held = false
        neighbours(row, col) { r, c -> if (cells[r * COLS + c] != EMPTY) held = true }
        return held
    }

    /**
     * Pose une bulle : si elle forme un groupe de trois de sa couleur ou plus, le groupe éclate,
     * puis tout ce qui ne tient plus au plafond tombe.
     */
    fun place(row: Int, col: Int, kind: Int): Result {
        cells[row * COLS + col] = kind
        if (kind !in 0 until COLORS) return Result(emptyList(), emptyList())
        val seen = BooleanArray(cells.size)
        val queue = IntArray(cells.size)
        val depth = IntArray(cells.size)
        var head = 0
        var tail = 0
        queue[tail++] = row * COLS + col
        seen[row * COLS + col] = true
        while (head < tail) {
            val cell = queue[head++]
            neighbours(cell / COLS, cell % COLS) { r, c ->
                val n = r * COLS + c
                if (!seen[n] && cells[n] == kind) {
                    seen[n] = true
                    depth[n] = depth[cell] + 1
                    queue[tail++] = n
                }
            }
        }
        if (tail < 3) return Result(emptyList(), emptyList())
        val popped = ArrayList<Piece>(tail)
        for (i in 0 until tail) {
            val cell = queue[i]
            popped += Piece(x(cell / COLS, cell % COLS), y(cell / COLS), kind, depth[cell])
            cells[cell] = EMPTY
        }
        return Result(popped, fall())
    }

    /** Retire ce qui ne tient plus au plafond, de proche en proche, et le rend. */
    private fun fall(): List<Piece> {
        val held = BooleanArray(cells.size)
        val queue = IntArray(cells.size)
        var head = 0
        var tail = 0
        for (c in 0 until width(0)) if (cells[c] != EMPTY) { held[c] = true; queue[tail++] = c }
        while (head < tail) {
            val cell = queue[head++]
            neighbours(cell / COLS, cell % COLS) { r, c ->
                val n = r * COLS + c
                if (!held[n] && cells[n] != EMPTY) { held[n] = true; queue[tail++] = n }
            }
        }
        val dropped = ArrayList<Piece>()
        for (cell in cells.indices) {
            if (cells[cell] == EMPTY || held[cell]) continue
            dropped += Piece(x(cell / COLS, cell % COLS), y(cell / COLS), cells[cell], dropped.size)
            cells[cell] = EMPTY
        }
        return dropped
    }

    /** Une rangée neuve arrive par le haut et pousse tout d'un cran ([kinds] : au moins [COLS] cases). */
    fun pushRow(kinds: IntArray) {
        for (r in ROWS - 1 downTo 1) for (c in 0 until COLS) cells[r * COLS + c] = cells[(r - 1) * COLS + c]
        parity = parity xor 1
        for (c in 0 until COLS) cells[c] = if (c < width(0)) kinds[c] else EMPTY
    }

    /** Remplit le plateau d'après un dessin : une ligne par rangée, `a`…`f` couleurs, `*` losange, `.` vide. */
    fun load(rows: List<String>) {
        cells.fill(EMPTY)
        parity = 0
        drop = 0
        for ((r, line) in rows.withIndex()) {
            require(line.length == width(r)) { "rangée $r : ${line.length} cases au lieu de ${width(r)}" }
            for ((c, ch) in line.withIndex()) cells[r * COLS + c] = when (ch) {
                '.' -> EMPTY
                '*' -> GEM
                else -> (ch - 'a').also { require(it in 0 until COLORS) { "rangée $r : case « $ch » inconnue" } }
            }
        }
    }

    companion object {
        const val COLS = 10
        /** Nombre de rangées permises : une bulle au-delà, et la partie est perdue. */
        const val LIMIT = 13
        const val ROWS = LIMIT + 1
        const val COLORS = 6
        const val EMPTY = -1
        /** Le losange : sans couleur, il ne part qu'en tombant. */
        const val GEM = 6

        const val WIDTH = 10f
        val ROW_H = sqrt(3f) / 2f
        /** La ligne du bas, juste sous la dernière rangée permise. */
        val LIMIT_Y = 1f + (LIMIT - 1) * ROW_H + 0.1f
        const val LAUNCH_X = WIDTH / 2f
        val LAUNCH_Y = LIMIT_Y + 1.2f
        val HEIGHT = LAUNCH_Y + 0.9f

        /** On ne tire pas à plat : 80° de part et d'autre de la verticale. */
        const val MAX_ANGLE = 1.3963f
        private const val STEP = 0.05f
        /** Un peu moins d'un diamètre : la bulle se faufile dans un passage juste assez large. */
        private const val HIT = 0.9f
    }
}
