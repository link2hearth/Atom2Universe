package com.Atom2Universe.app.games.motocross

import kotlin.math.sqrt

/**
 * Un lot de segments orientés. Le vide est à gauche du sens a → b : la normale d'un segment
 * pointe donc à gauche, et un sol parcouru vers la droite a sa normale vers le haut.
 *
 * Les segments d'une même ligne brisée connaissent leurs voisins. C'est ce qui évite les
 * « bosses fantômes » : une roue qui roule sur la jointure de deux segments alignés ne touche
 * que celui sous son centre, jamais le coin du suivant.
 */
internal class MotoSegments {
    var size = 0
        private set
    var ax = FloatArray(64); var ay = FloatArray(64)
    var bx = FloatArray(64); var by = FloatArray(64)
    var tx = FloatArray(64); var ty = FloatArray(64)
    var length = FloatArray(64)
    var grip = FloatArray(64)
    var oneWay = BooleanArray(64)
    /** Boucle à laquelle le segment appartient (-1 : aucune) et moitié de la boucle. */
    var loop = IntArray(64); var phase = IntArray(64)
    var prev = IntArray(64); var next = IntArray(64)

    class Hit { var x = 0f; var y = 0f; var nx = 0f; var ny = 1f; var sep = 0f }

    private fun grow() {
        val n = size * 2
        ax = ax.copyOf(n); ay = ay.copyOf(n); bx = bx.copyOf(n); by = by.copyOf(n)
        tx = tx.copyOf(n); ty = ty.copyOf(n); length = length.copyOf(n); grip = grip.copyOf(n)
        oneWay = oneWay.copyOf(n); loop = loop.copyOf(n); phase = phase.copyOf(n)
        prev = prev.copyOf(n); next = next.copyOf(n)
    }

    /**
     * Ajoute une ligne brisée ([points] = x, y, x, y…). [closed] referme le contour : il doit
     * alors tourner dans le sens des aiguilles d'une montre pour que le vide soit dehors.
     */
    fun chain(points: FloatArray, closed: Boolean, grip: Float = 1f, oneWay: Boolean = false,
              loop: Int = -1, phase: Int = 0) {
        val first = size
        val count = points.size / 2
        val last = if (closed) count else count - 1
        for (i in 0 until last) {
            val j = (i + 1) % count
            val x1 = points[i * 2]; val y1 = points[i * 2 + 1]
            val x2 = points[j * 2]; val y2 = points[j * 2 + 1]
            val dx = x2 - x1; val dy = y2 - y1
            val len = sqrt(dx * dx + dy * dy)
            if (len < 1e-4f) continue
            if (size == ax.size) grow()
            val k = size++
            ax[k] = x1; ay[k] = y1; bx[k] = x2; by[k] = y2
            tx[k] = dx / len; ty[k] = dy / len; length[k] = len
            this.grip[k] = grip; this.oneWay[k] = oneWay; this.loop[k] = loop; this.phase[k] = phase
            prev[k] = if (k > first) k - 1 else -1
            next[k] = -1
            if (k > first) next[k - 1] = k
        }
        if (closed && size - first >= 3) { prev[first] = size - 1; next[size - 1] = first }
    }

    /** Contact du cercle (cx, cy, r) avec le segment [i] ; false s'il est hors de portée. */
    fun circle(i: Int, cx: Float, cy: Float, r: Float, margin: Float, hit: Hit): Boolean {
        val dx = cx - ax[i]; val dy = cy - ay[i]
        val along = dx * tx[i] + dy * ty[i]
        val nx = -ty[i]; val ny = tx[i]
        if (along <= 0f) {
            // Un sommet partagé est toujours traité par le segment qui s'y termine.
            if (prev[i] >= 0) return false
            return vertex(ax[i], ay[i], cx, cy, r, margin, nx, ny, oneWay[i], hit)
        }
        if (along >= length[i]) {
            val ex = cx - bx[i]; val ey = cy - by[i]
            val n = next[i]
            // Le centre est au-dessus du segment suivant : c'est lui qui porte le contact.
            if (n >= 0 && ex * tx[n] + ey * ty[n] > 0f) return false
            return vertex(bx[i], by[i], cx, cy, r, margin, nx, ny, oneWay[i], hit)
        }
        val side = dx * nx + dy * ny
        // Un segment n'est solide que vu de face : passé derrière, le centre l'ignore. Sinon
        // le dessous d'une caisse posée au sol retiendrait la roue qui s'en approche.
        if (side < 0f) return false
        if (side - r > margin) return false
        hit.x = ax[i] + tx[i] * along; hit.y = ay[i] + ty[i] * along
        hit.nx = nx; hit.ny = ny; hit.sep = side - r
        return true
    }

    private fun vertex(vx: Float, vy: Float, cx: Float, cy: Float, r: Float, margin: Float,
                       nx: Float, ny: Float, oneWay: Boolean, hit: Hit): Boolean {
        val dx = cx - vx; val dy = cy - vy
        val d2 = dx * dx + dy * dy
        val reach = r + margin
        if (d2 >= reach * reach) return false
        val d = sqrt(d2)
        if (d < 1e-5f) { hit.nx = nx; hit.ny = ny } else { hit.nx = dx / d; hit.ny = dy / d }
        if (oneWay && hit.nx * nx + hit.ny * ny <= .05f) return false
        hit.x = vx; hit.y = vy; hit.sep = d - r
        return true
    }
}
