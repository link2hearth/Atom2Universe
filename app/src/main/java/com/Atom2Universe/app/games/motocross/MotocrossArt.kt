package com.Atom2Universe.app.games.motocross

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.*

/** La pose de la moto et du pilote à un instant : ce que le dessin a besoin de connaître. */
internal class MotoPose {
    var x = 0f; var y = 0f; var angle = 0f
    var rearX = 0f; var rearY = 0f; var rearSpin = 0f
    var frontX = 0f; var frontY = 0f; var frontSpin = 0f
    var riderX = 0f; var riderY = 0f; var riderAngle = 0f
    var lean = 0f
    /** Le pilote a lâché la moto. */
    var loose = false

    fun read(sim: MotoSim) {
        x = sim.x; y = sim.y; angle = sim.angle
        rearX = sim.px[MotoSim.REAR]; rearY = sim.py[MotoSim.REAR]; rearSpin = sim.pa[MotoSim.REAR]
        frontX = sim.px[MotoSim.FRONT]; frontY = sim.py[MotoSim.FRONT]; frontSpin = sim.pa[MotoSim.FRONT]
        riderX = sim.px[MotoSim.RIDER]; riderY = sim.py[MotoSim.RIDER]; riderAngle = sim.pa[MotoSim.RIDER]
        lean = sim.lean; loose = sim.crashed
    }

    /** Moto posée à l'origine, pour une illustration fixe. */
    fun rest() {
        x = 0f; y = 0f; angle = 0f
        rearX = MotoSim.REAR_X; rearY = -MotoSim.REAR_REST + .05f
        frontX = MotoSim.FORK_X + MotoSim.FORK_DX * (MotoSim.FORK_REST - .06f)
        frontY = MotoSim.FORK_Y + MotoSim.FORK_DY * (MotoSim.FORK_REST - .06f)
        riderX = MotoSim.RIDER_X; riderY = MotoSim.RIDER_Y
        lean = 0f; loose = false
    }
}

/**
 * La moto de cross et son pilote, dessinés en formes pleines : plastiques, selle, moteur,
 * pot, pneus à crampons, casque à visière. Partagé entre le jeu et l'illustration du hub.
 */
internal class MotocrossArt {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    private fun fill(color: Int) { ink.style = Paint.Style.FILL; ink.color = color }
    private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, thickness: Float) {
        ink.style = Paint.Style.STROKE; ink.color = color; ink.strokeWidth = thickness
        canvas.drawLine(x1, y1, x2, y2, ink)
    }
    private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        fill(color); canvas.drawCircle(x, y, radius, ink)
    }
    private fun ring(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, thickness: Float) {
        ink.style = Paint.Style.STROKE; ink.color = color; ink.strokeWidth = thickness
        canvas.drawCircle(x, y, radius, ink)
    }
    /** Forme pleine cernée d'un trait sombre, décalée de (dx, dy). */
    private fun shape(canvas: Canvas, points: FloatArray, color: Int, dx: Float = 0f, dy: Float = 0f, edge: Float = .025f) {
        path.rewind()
        var i = 0
        while (i < points.size) {
            if (i == 0) path.moveTo(points[i] + dx, points[i + 1] + dy) else path.lineTo(points[i] + dx, points[i + 1] + dy)
            i += 2
        }
        path.close()
        fill(color); canvas.drawPath(path, ink)
        if (edge > 0f) { ink.style = Paint.Style.STROKE; ink.color = OUTLINE; ink.strokeWidth = edge; canvas.drawPath(path, ink) }
    }

    fun draw(canvas: Canvas, pose: MotoPose) {
        val ca = cos(pose.angle); val sa = sin(pose.angle)
        // Les axes des roues dans le repère du châssis : la fourche et le bras les rejoignent.
        val rx = (pose.rearX - pose.x) * ca + (pose.rearY - pose.y) * sa
        val ry = -(pose.rearX - pose.x) * sa + (pose.rearY - pose.y) * ca
        val fx = (pose.frontX - pose.x) * ca + (pose.frontY - pose.y) * sa
        val fy = -(pose.frontX - pose.x) * sa + (pose.frontY - pose.y) * ca
        val qx = (pose.riderX - pose.x) * ca + (pose.riderY - pose.y) * sa
        val qy = -(pose.riderX - pose.x) * sa + (pose.riderY - pose.y) * ca

        canvas.save(); canvas.translate(pose.x, pose.y)
        canvas.rotate(Math.toDegrees(pose.angle.toDouble()).toFloat())
        // Le bras et la jambe du côté caché passent derrière la moto.
        if (!pose.loose) riderFarSide(canvas, qx, qy, pose.lean)
        // Bras oscillant, chaîne, amortisseur.
        line(canvas, rx, ry, PIVOT_X, PIVOT_Y, OUTLINE, .115f)
        line(canvas, rx, ry, PIVOT_X, PIVOT_Y, ALLOY, .08f)
        line(canvas, rx, ry + .075f, .0f, -.045f, CHAIN, .022f)
        line(canvas, rx, ry - .075f, .0f, -.175f, CHAIN, .022f)
        val mx = (rx + PIVOT_X) * .5f; val my = (ry + PIVOT_Y) * .5f
        line(canvas, mx, my, -.26f, .17f, OUTLINE, .10f)
        line(canvas, mx, my, -.26f, .17f, SPRING, .055f)
        // Fourche : tubes chromés en haut, fourreaux sombres côté roue.
        line(canvas, fx, fy, TRIPLE_X, TRIPLE_Y, CHROME, .055f)
        val kx = fx + (TRIPLE_X - fx) * .52f; val ky = fy + (TRIPLE_Y - fy) * .52f
        line(canvas, fx, fy, kx, ky, OUTLINE, .105f)
        line(canvas, fx, fy, kx, ky, FORK, .075f)
        canvas.restore()

        wheel(canvas, pose.rearX, pose.rearY, pose.rearSpin, .10f)
        wheel(canvas, pose.frontX, pose.frontY, pose.frontSpin, .115f)

        canvas.save(); canvas.translate(pose.x, pose.y)
        canvas.rotate(Math.toDegrees(pose.angle.toDouble()).toFloat())
        // Cadre, pot d'échappement, moteur.
        line(canvas, TRIPLE_X, .40f, .15f, -.25f, FRAME, .07f)
        line(canvas, .15f, -.25f, -.14f, -.23f, FRAME, .07f)
        line(canvas, -.14f, -.23f, -.22f, .14f, FRAME, .07f)
        line(canvas, -.22f, .14f, -.60f, .24f, FRAME, .055f)
        line(canvas, .16f, .04f, .25f, -.08f, CHROME, .05f)
        line(canvas, .25f, -.08f, .08f, -.20f, CHROME, .05f)
        line(canvas, .08f, -.20f, -.26f, .06f, CHROME, .05f)
        shape(canvas, ENGINE, ENGINE_GREY)
        shape(canvas, CYLINDER, ALLOY)
        line(canvas, .03f, .06f, .15f, .09f, OUTLINE, .018f)
        line(canvas, .04f, .11f, .16f, .14f, OUTLINE, .018f)
        circle(canvas, .02f, -.10f, .10f, OUTLINE)
        circle(canvas, .02f, -.10f, .08f, ALLOY)
        circle(canvas, .02f, -.10f, .03f, ENGINE_GREY)
        shape(canvas, SKID, OUTLINE, edge = 0f)
        shape(canvas, SILENCER, CHROME)
        line(canvas, -.74f, .245f, -.70f, .31f, OUTLINE, .05f)
        // Plastiques : garde-boue arrière et plaque latérale, ouïes du réservoir, garde-boue avant.
        shape(canvas, REAR_FENDER, PLASTIC)
        shape(canvas, SIDE_PLATE, WHITE)
        shape(canvas, SEAT, SEAT_BLACK)
        shape(canvas, SHROUD, PLASTIC)
        shape(canvas, SHROUD_STRIPE, ACCENT, edge = 0f)
        shape(canvas, FRONT_FENDER, PLASTIC)
        shape(canvas, FRONT_PLATE, WHITE)
        // Guidon et repose-pieds.
        line(canvas, TRIPLE_X, TRIPLE_Y, BAR_X, BAR_Y, OUTLINE, .06f)
        line(canvas, TRIPLE_X, TRIPLE_Y, BAR_X, BAR_Y, CHROME, .035f)
        line(canvas, -.17f, PEG_Y, -.01f, PEG_Y, OUTLINE, .055f)
        if (!pose.loose) riderNearSide(canvas, qx, qy, pose.lean)
        circle(canvas, BAR_X, BAR_Y, .055f, GLOVE)
        canvas.restore()

        if (pose.loose) {
            canvas.save(); canvas.translate(pose.riderX, pose.riderY)
            canvas.rotate(Math.toDegrees(pose.riderAngle.toDouble()).toFloat())
            fallen(canvas)
            canvas.restore()
        }
    }

    /** Roue à rayons : on voit à travers, les crampons tournent avec elle. */
    private fun wheel(canvas: Canvas, x: Float, y: Float, spin: Float, disc: Float) {
        val r = MotoSim.WHEEL_R
        ring(canvas, x, y, r - .05f, TYRE, .10f)
        ring(canvas, x, y, r - .105f, TYRE_WALL, .02f)
        for (i in 0 until 18) {
            val a = spin + i * PI.toFloat() / 9f
            val c = cos(a); val s = sin(a)
            line(canvas, x + c * (r - .035f), y + s * (r - .035f), x + c * (r - .004f), y + s * (r - .004f), TYRE_KNOB, .038f)
        }
        ring(canvas, x, y, r - .125f, RIM, .028f)
        for (i in 0 until 12) {
            val a = spin + i * PI.toFloat() / 6f
            val b = a + .35f
            line(canvas, x + cos(a) * .045f, y + sin(a) * .045f, x + cos(b) * (r - .13f), y + sin(b) * (r - .13f), SPOKE, .012f)
        }
        ring(canvas, x, y, disc, CHROME, .02f)
        circle(canvas, x, y, .055f, OUTLINE)
        circle(canvas, x, y, .035f, RIM)
    }

    private fun hipX(qx: Float) = qx - .13f
    private fun hipY(qy: Float) = qy - .20f
    private fun shoulderX(qx: Float, lean: Float) = qx + .11f + lean * .05f
    private fun shoulderY(qy: Float) = qy + .17f

    private fun riderFarSide(canvas: Canvas, qx: Float, qy: Float, lean: Float) {
        leg(canvas, hipX(qx) - .02f, hipY(qy), -.02f, PANTS_DARK, BOOT_DARK)
        arm(canvas, shoulderX(qx, lean) - .03f, shoulderY(qy) + .01f, JERSEY_DARK)
    }

    private fun riderNearSide(canvas: Canvas, qx: Float, qy: Float, lean: Float) {
        val hx = hipX(qx); val hy = hipY(qy)
        val sx = shoulderX(qx, lean); val sy = shoulderY(qy)
        // Buste : maillot, bande claire, dossard.
        line(canvas, hx, hy, sx, sy, OUTLINE, .31f)
        line(canvas, hx, hy, sx, sy, JERSEY, .26f)
        line(canvas, hx - .02f, hy + .02f, hx + (sx - hx) * .35f, hy + (sy - hy) * .35f, PANTS, .27f)
        line(canvas, hx + (sx - hx) * .55f - .07f, hy + (sy - hy) * .55f + .03f, sx - .08f, sy - .01f, WHITE, .07f)
        leg(canvas, hx + .03f, hy, .02f, PANTS, BOOT)
        helmet(canvas, sx, sy, qx + MotoSim.HEAD_X + lean * .10f, qy + MotoSim.HEAD_Y, -lean * 14f)
        arm(canvas, sx + .02f, sy - .02f, JERSEY)
    }

    /** Jambe pliée par le genou, pied sur le repose-pied, botte haute. */
    private fun leg(canvas: Canvas, hx: Float, hy: Float, shift: Float, pants: Int, boot: Int) {
        val ax = -.10f + shift; val ay = PEG_Y + .13f
        joint(hx, hy, ax, ay, .44f, .40f, 1f)
        line(canvas, hx, hy, jx, jy, OUTLINE, .185f)
        line(canvas, jx, jy, ax, ay, OUTLINE, .165f)
        line(canvas, hx, hy, jx, jy, pants, .15f)
        line(canvas, jx, jy, ax, ay, pants, .13f)
        circle(canvas, jx, jy, .085f, KNEE)
        // Botte : tige jusqu'à mi-mollet, pied posé sur le repose-pied.
        val bx = ax + (jx - ax) * .5f; val by = ay + (jy - ay) * .5f
        line(canvas, bx, by, ax, ay, OUTLINE, .175f)
        line(canvas, bx, by, ax, ay, boot, .14f)
        line(canvas, ax - .04f, PEG_Y + .055f, ax + .15f, PEG_Y + .05f, OUTLINE, .135f)
        line(canvas, ax - .04f, PEG_Y + .055f, ax + .15f, PEG_Y + .05f, boot, .10f)
        line(canvas, bx - .05f, by - .02f, bx + .05f, by - .05f, BUCKLE, .025f)
    }

    private fun arm(canvas: Canvas, sx: Float, sy: Float, jersey: Int) {
        joint(sx, sy, BAR_X, BAR_Y, .36f, .36f, -1f)
        line(canvas, sx, sy, jx, jy, OUTLINE, .145f)
        line(canvas, jx, jy, BAR_X, BAR_Y, OUTLINE, .13f)
        line(canvas, sx, sy, jx, jy, jersey, .115f)
        line(canvas, jx, jy, BAR_X, BAR_Y, jersey, .10f)
        circle(canvas, jx, jy, .06f, ELBOW)
    }

    /** Casque de cross : coque, mentonnière, visière longue, masque. */
    private fun helmet(canvas: Canvas, sx: Float, sy: Float, hx: Float, hy: Float, tilt: Float) {
        line(canvas, sx, sy, hx - .03f, hy - .09f, OUTLINE, .13f)
        canvas.save(); canvas.translate(hx, hy); canvas.rotate(tilt)
        circle(canvas, 0f, 0f, .185f, OUTLINE)
        shape(canvas, CHIN, HELMET)
        circle(canvas, 0f, 0f, .165f, HELMET)
        line(canvas, -.13f, .07f, .0f, .155f, ACCENT, .045f)
        line(canvas, -.15f, -.02f, -.06f, -.13f, PLASTIC, .04f)
        line(canvas, .03f, .025f, .165f, -.005f, OUTLINE, .115f)
        line(canvas, .09f, .025f, .165f, .0f, LENS, .065f)
        shape(canvas, PEAK, ACCENT)
        canvas.restore()
    }

    /** Pilote éjecté, bras et jambes ouverts : il tourne avec son propre élan. */
    private fun fallen(canvas: Canvas) {
        line(canvas, -.10f, -.16f, -.38f, -.30f, OUTLINE, .175f)
        line(canvas, -.10f, -.16f, -.38f, -.30f, PANTS_DARK, .14f)
        line(canvas, -.38f, -.30f, -.50f, -.56f, BOOT_DARK, .13f)
        line(canvas, .09f, .17f, -.16f, .36f, OUTLINE, .135f)
        line(canvas, .09f, .17f, -.16f, .36f, JERSEY_DARK, .105f)
        line(canvas, -.10f, -.16f, .09f, .17f, OUTLINE, .31f)
        line(canvas, -.10f, -.16f, .09f, .17f, JERSEY, .26f)
        line(canvas, -.10f, -.16f, .22f, -.30f, OUTLINE, .175f)
        line(canvas, -.10f, -.16f, .22f, -.30f, PANTS, .14f)
        line(canvas, .22f, -.30f, .06f, -.56f, BOOT, .13f)
        line(canvas, .09f, .17f, .40f, .06f, OUTLINE, .135f)
        line(canvas, .09f, .17f, .40f, .06f, JERSEY, .105f)
        circle(canvas, .40f, .06f, .055f, GLOVE)
        helmet(canvas, .09f, .17f, .17f, .40f, 0f)
    }

    private var jx = 0f
    private var jy = 0f
    /** Place le coude ou le genou (jx, jy) entre deux points, [bend] choisit le côté du pli. */
    private fun joint(ax: Float, ay: Float, bx: Float, by: Float, upper: Float, lower: Float, bend: Float) {
        val dx = bx - ax; val dy = by - ay
        val distance = hypot(dx, dy).coerceAtLeast(.001f)
        val d = distance.coerceIn(abs(upper - lower) + .001f, upper + lower - .001f)
        val along = (upper * upper - lower * lower + d * d) / (2f * d)
        val side = sqrt(max(0f, upper * upper - along * along)) * bend
        jx = ax + dx / distance * along - dy / distance * side
        jy = ay + dy / distance * along + dx / distance * side
    }

    private companion object {
        const val TRIPLE_X = .385f
        const val TRIPLE_Y = .47f
        const val PIVOT_X = -.14f
        const val PIVOT_Y = -.16f
        const val BAR_X = .33f
        const val BAR_Y = .58f
        const val PEG_Y = -.21f

        val ENGINE = floatArrayOf(-.14f, -.22f, .15f, -.24f, .20f, -.02f, .10f, .05f, -.10f, .06f, -.18f, -.06f)
        val CYLINDER = floatArrayOf(.0f, .04f, .16f, .06f, .19f, .21f, .05f, .20f)
        val SKID = floatArrayOf(-.16f, -.21f, .17f, -.23f, .24f, -.10f, .19f, -.27f, -.14f, -.27f)
        val SILENCER = floatArrayOf(-.30f, .07f, -.72f, .21f, -.74f, .31f, -.32f, .17f)
        val REAR_FENDER = floatArrayOf(-.98f, .42f, -.56f, .33f, -.24f, .30f, -.26f, .22f, -.60f, .25f, -.95f, .37f)
        val SIDE_PLATE = floatArrayOf(-.58f, .31f, -.24f, .29f, -.22f, .12f, -.40f, .10f, -.62f, .22f)
        val SEAT = floatArrayOf(-.66f, .34f, -.30f, .33f, .0f, .37f, .02f, .30f, -.30f, .27f, -.64f, .29f)
        val SHROUD = floatArrayOf(-.04f, .37f, .22f, .45f, .40f, .44f, .44f, .34f, .30f, .08f, .14f, .0f, -.02f, .14f, -.08f, .28f)
        val SHROUD_STRIPE = floatArrayOf(.04f, .30f, .36f, .38f, .32f, .30f, .08f, .22f)
        val FRONT_FENDER = floatArrayOf(.36f, .32f, .62f, .355f, .96f, .21f, .94f, .17f, .62f, .285f, .38f, .26f)
        val FRONT_PLATE = floatArrayOf(.385f, .56f, .50f, .53f, .525f, .36f, .42f, .355f)
        val CHIN = floatArrayOf(.0f, -.05f, .215f, -.085f, .21f, -.185f, .02f, -.185f, -.06f, -.15f)
        val PEAK = floatArrayOf(.0f, .165f, .31f, .135f, .30f, .085f, .06f, .10f)

        val OUTLINE = Color.rgb(17, 27, 39)
        val WHITE = Color.rgb(238, 243, 243)
        val PLASTIC = Color.rgb(101, 225, 194)
        val ACCENT = Color.rgb(246, 147, 88)
        val SEAT_BLACK = Color.rgb(34, 42, 54)
        val FRAME = Color.rgb(58, 74, 92)
        val ENGINE_GREY = Color.rgb(84, 98, 112)
        val ALLOY = Color.rgb(160, 176, 188)
        val CHROME = Color.rgb(205, 216, 224)
        val FORK = Color.rgb(70, 84, 100)
        val SPRING = Color.rgb(242, 195, 108)
        val CHAIN = Color.rgb(46, 54, 64)
        val TYRE = Color.rgb(24, 28, 34)
        val TYRE_WALL = Color.rgb(48, 54, 62)
        val TYRE_KNOB = Color.rgb(24, 28, 34)
        val RIM = Color.rgb(196, 206, 214)
        val SPOKE = Color.rgb(150, 164, 176)
        val JERSEY = Color.rgb(246, 147, 88)
        val JERSEY_DARK = Color.rgb(196, 112, 62)
        val PANTS = Color.rgb(44, 66, 96)
        val PANTS_DARK = Color.rgb(30, 46, 70)
        val KNEE = Color.rgb(238, 243, 243)
        val ELBOW = Color.rgb(196, 112, 62)
        val BOOT = Color.rgb(236, 240, 240)
        val BOOT_DARK = Color.rgb(176, 186, 190)
        val BUCKLE = Color.rgb(246, 147, 88)
        val GLOVE = Color.rgb(34, 42, 54)
        val HELMET = Color.rgb(238, 243, 243)
        val LENS = Color.rgb(120, 205, 235)
    }
}
