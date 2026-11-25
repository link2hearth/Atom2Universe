package com.Atom2Universe.app.games.motocross

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * La moto et tout ce qui bouge sur une piste.
 *
 * Quatre corps : le châssis, deux vraies roues rondes qui tournent, et le pilote, une masse
 * que les bras et les jambes déplacent d'avant en arrière. Rien n'est scripté : un wheelie
 * vient du couple moteur et du poids reculé, un rebord se grimpe parce que le pneu y mord.
 *
 * Résolution par impulsions séquentielles à petits pas fixes (1/480 s). Aucune allocation
 * pendant un pas, aucun hasard : la même suite de commandes donne toujours la même course.
 */
internal class MotoSim(val track: MotoTrack) {

    class Input {
        var throttle = false
        var brake = false
        /** -1 : en arrière, 0, +1 : en avant. */
        var lean = 0
        var nitro = false
    }

    private val propCount = track.props.size
    private val seesawCount = track.seesaws.size
    private val seesawBase = FIRST_PROP + propCount
    val bodies = seesawBase + seesawCount
    val px = FloatArray(bodies); val py = FloatArray(bodies); val pa = FloatArray(bodies)
    val vx = FloatArray(bodies); val vy = FloatArray(bodies); val vw = FloatArray(bodies)
    private val im = FloatArray(bodies); private val ii = FloatArray(bodies)

    // Formes rondes portées par les corps : roues, sabot moteur, pilote éjecté, objets.
    private val shapes = SHAPE_PROP + propCount
    private val shBody = IntArray(shapes)
    private val shX = FloatArray(shapes); private val shY = FloatArray(shapes)
    private val shR = FloatArray(shapes); private val shGrip = FloatArray(shapes)

    // Suspensions : 0 = arrière, 1 = avant.
    private val susCos = FloatArray(2); private val susSin = FloatArray(2)
    private val susRcx = FloatArray(2); private val susRcy = FloatArray(2)
    private val susPerp = FloatArray(2); private val susAxial = FloatArray(2)
    private val accPerp = FloatArray(2); private val accSpring = FloatArray(2)
    private val accLow = FloatArray(2); private val accHigh = FloatArray(2)
    private val accBrake = FloatArray(2)

    // Pilote.
    var lean = 0f; private set
    private var leanHeld = 0f
    private var leanSide = 0
    private var targetX = RIDER_X; private var targetY = RIDER_Y
    private var targetVx = 0f; private var targetVy = 0f
    private var riderRx = 0f; private var riderRy = 0f
    private var riderCx = 0f; private var riderCy = 0f
    private var accRiderX = 0f; private var accRiderY = 0f

    // Contacts.
    private val cShape = IntArray(MAX_CONTACTS); private val cA = IntArray(MAX_CONTACTS)
    private val cB = IntArray(MAX_CONTACTS); private val cKey = IntArray(MAX_CONTACTS)
    private val cPx = FloatArray(MAX_CONTACTS); private val cPy = FloatArray(MAX_CONTACTS)
    private val cNx = FloatArray(MAX_CONTACTS); private val cNy = FloatArray(MAX_CONTACTS)
    private val cSep = FloatArray(MAX_CONTACTS); private val cGrip = FloatArray(MAX_CONTACTS)
    private val cLn = FloatArray(MAX_CONTACTS); private val cLt = FloatArray(MAX_CONTACTS)
    private val cMn = FloatArray(MAX_CONTACTS); private val cMt = FloatArray(MAX_CONTACTS)
    private var contacts = 0
    private val oldKey = IntArray(MAX_CONTACTS)
    private val oldLn = FloatArray(MAX_CONTACTS); private val oldLt = FloatArray(MAX_CONTACTS)
    private var oldContacts = 0
    private val stamp = IntArray(track.segs.size)
    private var query = 0
    private val hit = MotoSegments.Hit()
    private var probing = false
    private var probeMin = 0f

    /** Phase de chaque looping : les ronds d'abord, puis les loopings ouverts ([MotoTrack.rides]). */
    val loopPhase = IntArray(track.loops.size + track.rides.size)
    var loopsDone = 0; private set
    var ridesDone = 0; private set
    val picked = BooleanArray(track.pickups.size)
    var nitroStock = 0; private set
    var nitroTime = 0f; private set
    private var nitroHeld = false
    var crashed = false; private set
    var time = 0f; private set
    var rearGrounded = false; private set
    var frontGrounded = false; private set
    /** Vitesse de glissement du pneu arrière sur le sol (pour la poussière). */
    var rearSlip = 0f; private set
    private var rearNx = 0f; private var rearNy = 1f
    // Figures : la rotation accumulée pendant un vol. Un tour complet rapporte une nitro.
    private var airTurn = 0f
    private var flipPending = 0f
    /** Nombre de saltos réussis depuis le départ. */
    var flips = 0; private set
    /** Compte les réceptions, et la vitesse de chute de la dernière (pour la poussière). */
    var landings = 0; private set
    var landingSpeed = 0f; private set
    private var wasAirborne = false
    private var stillTime = 0f
    private var reversing = false

    init {
        im[CHASSIS] = 1f / M_CHASSIS; ii[CHASSIS] = 1f / I_CHASSIS
        im[REAR] = 1f / M_REAR; ii[REAR] = 1f / (.8f * M_REAR * WHEEL_R * WHEEL_R)
        im[FRONT] = 1f / M_FRONT; ii[FRONT] = 1f / (.8f * M_FRONT * WHEEL_R * WHEEL_R)
        im[RIDER] = 1f / M_RIDER
        shape(0, REAR, 0f, 0f, WHEEL_R, TYRE_GRIP)
        shape(1, FRONT, 0f, 0f, WHEEL_R, TYRE_GRIP)
        shape(SHAPE_SKID, CHASSIS, SKID_X, SKID_Y, SKID_R, .25f)
        shape(SHAPE_RIDER, RIDER, 0f, 0f, .24f, .7f)
        for ((i, p) in track.props.withIndex()) {
            val b = FIRST_PROP + i
            im[b] = 1f / p.mass; ii[b] = 1f / (.5f * p.mass * p.r * p.r)
            shape(SHAPE_PROP + i, b, 0f, 0f, p.r, .8f)
        }
        for ((i, s) in track.seesaws.withIndex()) {
            // Une bascule ne se déplace pas : elle tourne seulement autour de son pivot.
            ii[seesawBase + i] = 1f / (SEESAW_DENSITY * s.half * s.half * s.half)
        }
        spawn(track.checkpoints[0])
    }

    private fun shape(s: Int, body: Int, x: Float, y: Float, r: Float, grip: Float) {
        shBody[s] = body; shX[s] = x; shY[s] = y; shR[s] = r; shGrip[s] = grip
    }

    /** Pose la moto à l'arrêt sur un point de passage. Les objets retrouvent leur place. */
    fun spawn(spot: MotoTrack.Spot) {
        vx.fill(0f); vy.fill(0f); vw.fill(0f); pa.fill(0f)
        // Posée déjà tassée sur ses suspensions, les deux roues au sol.
        val seat = REAR_REST - .06f
        val fork = (FORK_Y + seat) / -FORK_DY
        px[CHASSIS] = spot.x; py[CHASSIS] = spot.y + WHEEL_R + seat
        px[REAR] = px[CHASSIS] + REAR_X; py[REAR] = spot.y + WHEEL_R
        px[FRONT] = px[CHASSIS] + FORK_X + FORK_DX * fork; py[FRONT] = spot.y + WHEEL_R
        px[RIDER] = px[CHASSIS] + RIDER_X; py[RIDER] = py[CHASSIS] + RIDER_Y
        ii[RIDER] = 0f
        for ((i, p) in track.props.withIndex()) { px[FIRST_PROP + i] = p.x; py[FIRST_PROP + i] = p.y }
        for ((i, s) in track.seesaws.withIndex()) {
            px[seesawBase + i] = s.x; py[seesawBase + i] = s.y; pa[seesawBase + i] = s.startAngle
        }
        lean = 0f; leanHeld = 0f; leanSide = 0
        targetX = RIDER_X; targetY = RIDER_Y; targetVx = 0f; targetVy = 0f
        accPerp.fill(0f); accSpring.fill(0f); accLow.fill(0f); accHigh.fill(0f); accBrake.fill(0f)
        accRiderX = 0f; accRiderY = 0f
        contacts = 0; oldContacts = 0
        loopPhase.fill(0)
        // Les loopings déjà derrière le drapeau comptent comme faits : [progress] suit le suivant.
        loopsDone = track.loops.count { it.cx < spot.x }
        ridesDone = track.rides.count { it.endX < spot.x }
        crashed = false; nitroTime = 0f; nitroHeld = false
        rearGrounded = false; frontGrounded = false; rearSlip = 0f
        stillTime = 0f; reversing = false
        airTurn = 0f; flipPending = 0f; wasAirborne = false
    }

    /** Remet aussi le chrono, les bonus et les loopings comptés : un nouveau départ. */
    fun restart() {
        picked.fill(false); nitroStock = 0; loopsDone = 0; ridesDone = 0; time = 0f; flips = 0; landings = 0
        spawn(track.checkpoints[0])
    }

    fun copyFrom(o: MotoSim) {
        o.px.copyInto(px); o.py.copyInto(py); o.pa.copyInto(pa)
        o.vx.copyInto(vx); o.vy.copyInto(vy); o.vw.copyInto(vw)
        ii[RIDER] = o.ii[RIDER]
        o.accPerp.copyInto(accPerp); o.accSpring.copyInto(accSpring)
        o.accLow.copyInto(accLow); o.accHigh.copyInto(accHigh); o.accBrake.copyInto(accBrake)
        lean = o.lean; leanHeld = o.leanHeld; leanSide = o.leanSide
        targetX = o.targetX; targetY = o.targetY; targetVx = o.targetVx; targetVy = o.targetVy
        accRiderX = o.accRiderX; accRiderY = o.accRiderY
        contacts = o.contacts
        for (i in 0 until contacts) { cKey[i] = o.cKey[i]; cLn[i] = o.cLn[i]; cLt[i] = o.cLt[i] }
        o.loopPhase.copyInto(loopPhase); loopsDone = o.loopsDone; ridesDone = o.ridesDone
        o.picked.copyInto(picked); nitroStock = o.nitroStock; nitroTime = o.nitroTime; nitroHeld = o.nitroHeld
        crashed = o.crashed; time = o.time
        rearGrounded = o.rearGrounded; frontGrounded = o.frontGrounded; rearSlip = o.rearSlip
        stillTime = o.stillTime; reversing = o.reversing
        rearNx = o.rearNx; rearNy = o.rearNy
        airTurn = o.airTurn; flipPending = o.flipPending; flips = o.flips
        landings = o.landings; landingSpeed = o.landingSpeed; wasAirborne = o.wasAirborne
    }

    // ── Lecture pour le dessin et les règles ────────────────────────────────

    val x: Float get() = px[CHASSIS]
    val y: Float get() = py[CHASSIS]
    val angle: Float get() = pa[CHASSIS]
    val speed: Float get() = sqrt(vx[CHASSIS] * vx[CHASSIS] + vy[CHASSIS] * vy[CHASSIS])
    val headX: Float get() = px[RIDER] + cos(pa[CHASSIS]) * headLocalX - sin(pa[CHASSIS]) * HEAD_Y
    val headY: Float get() = py[RIDER] + sin(pa[CHASSIS]) * headLocalX + cos(pa[CHASSIS]) * HEAD_Y
    private val headLocalX: Float get() = HEAD_X + lean * .10f
    fun propX(i: Int) = px[FIRST_PROP + i]
    fun propY(i: Int) = py[FIRST_PROP + i]
    fun propAngle(i: Int) = pa[FIRST_PROP + i]
    fun seesawAngle(i: Int) = pa[seesawBase + i]

    /** Avancée le long de la piste : un looping bouclé compte pour sa circonférence. */
    fun progress(): Float {
        val tau = 2f * PI.toFloat()
        var s = px[CHASSIS]
        // Looping ouvert : on avance le long de son tracé, et un looping fini compte pour sa longueur.
        for (i in 0 until min(ridesDone, track.rides.size)) s += track.rides[i].extra
        if (ridesDone < track.rides.size) {
            val ride = track.rides[ridesDone]
            if (px[CHASSIS] > ride.entryX && px[CHASSIS] < ride.endX)
                s += ride.entryX + ride.along(loopPhase[track.loops.size + ridesDone], px[CHASSIS], py[CHASSIS]) - px[CHASSIS]
        }
        for (i in 0 until min(loopsDone, track.loops.size)) s += tau * track.loops[i].r
        if (loopsDone >= track.loops.size) return s
        val loop = track.loops[loopsDone]
        val phase = loopPhase[loopsDone]
        val dx = px[CHASSIS] - loop.cx; val dy = py[CHASSIS] - loop.cy
        if (dx * dx + dy * dy > loop.r * loop.r) return if (phase == 1) s + tau * loop.r else s
        // Angle parcouru depuis le bas, dans le sens de la boucle.
        var turn = kotlin.math.atan2(dy, dx) + PI.toFloat() / 2f
        if (turn < 0f) turn += tau
        if (phase == 0 && turn > .75f * tau) return s
        if (phase == 1 && turn < .25f * tau) return s + tau * loop.r
        return loop.cx + loop.r * turn + (s - px[CHASSIS])
    }

    fun energy(): Float {
        var e = 0f
        for (b in 0 until seesawBase) {
            if (im[b] > 0f) e += .5f * (vx[b] * vx[b] + vy[b] * vy[b]) / im[b] + G * py[b] / im[b]
            if (ii[b] > 0f) e += .5f * vw[b] * vw[b] / ii[b]
        }
        e += .5f * REAR_K * susAxial[0] * susAxial[0] + .5f * FORK_K * susAxial[1] * susAxial[1]
        return e
    }

    // ── Un pas ──────────────────────────────────────────────────────────────

    fun step(input: Input) {
        val h = H
        time += h
        val ca = cos(pa[CHASSIS]); val sa = sin(pa[CHASSIS])
        val airborne = !rearGrounded && !frontGrounded

        // Le pilote : sa cible glisse sur la selle, bras et jambes la suivent.
        val wanted = if (crashed) 0 else input.lean
        if (wanted != leanSide) { leanSide = wanted; leanHeld = 0f } else leanHeld += h
        val oldTx = targetX; val oldTy = targetY
        lean += (wanted - lean).coerceIn(-LEAN_RATE * h, LEAN_RATE * h)
        if (lean < 0f) { targetX = RIDER_X + (RIDER_X - BACK_X) * lean; targetY = RIDER_Y + (RIDER_Y - BACK_Y) * lean }
        else { targetX = RIDER_X + (FRONT_X - RIDER_X) * lean; targetY = RIDER_Y + (FRONT_Y - RIDER_Y) * lean }
        targetVx = (targetX - oldTx) / h; targetVy = (targetY - oldTy) / h

        // Poids, et un peu de résistance de l'air sur le châssis.
        for (b in 0 until seesawBase) if (im[b] > 0f) vy[b] -= G * h
        val v = speed
        if (v > 1f) {
            val drag = min(DRAG * v * v * im[CHASSIS] * h, v * .5f) / v
            vx[CHASSIS] -= vx[CHASSIS] * drag; vy[CHASSIS] -= vy[CHASSIS] * drag
        }
        for ((i, s) in track.seesaws.withIndex()) {
            val b = seesawBase + i
            vw[b] += (-s.bias * cos(pa[b]) * G * ii[b] - vw[b] * 1.2f) * h
        }

        if (!crashed) {
            // Se pencher : un coup de reins franc, puis un effort tenu. L'effort s'éteint
            // quand la moto tourne déjà vite dans ce sens : la rotation se borne seule.
            if (wanted != 0) {
                val dir = -wanted.toFloat()
                var torque = if (airborne) LEAN_AIR else LEAN_GROUND
                if (wanted < 0) torque *= LEAN_BACK_BONUS
                torque *= 1f + LEAN_KICK * exp(-leanHeld / .09f)
                val fade = (1f - vw[CHASSIS] * dir / LEAN_MAX_SPIN).coerceIn(0f, 1f)
                vw[CHASSIS] += dir * torque * fade * h * ii[CHASSIS]
            } else if (airborne) vw[CHASSIS] -= vw[CHASSIS] * AIR_DAMPING * h

            // Moteur : le couple pousse la roue arrière et, par réaction, cabre le châssis.
            val roll = -(vw[REAR] - vw[CHASSIS]) * WHEEL_R
            val forward = vx[CHASSIS] * ca + vy[CHASSIS] * sa
            if (input.brake && !input.throttle && abs(forward) < .8f && abs(roll) < 1.5f) stillTime += h
            else if (!input.brake) { stillTime = 0f; reversing = false }
            if (stillTime > .35f) reversing = true
            var torque = 0f
            val boost = nitroTime > 0f
            if (input.throttle) {
                val top = if (boost) TOP_SPEED * 1.2f else TOP_SPEED
                val ratio = (roll / top).coerceIn(0f, 1f)
                torque = (if (boost) ENGINE_TORQUE * 1.3f else ENGINE_TORQUE) * (1f - ratio * ratio * ratio)
                // Garde-fou : sans ordre du pilote, le moteur se retient quand l'avant monte
                // trop par rapport au sol. Se pencher en arrière le coupe : le wheelie reste libre.
                if (wanted >= 0 && rearGrounded && !frontGrounded) {
                    var rise = pa[CHASSIS] - kotlin.math.atan2(-rearNx, rearNy)
                    rise -= 2f * PI.toFloat() * Math.round(rise / (2f * PI.toFloat()))
                    torque *= (1f - (rise - WHEELIE_FROM) / WHEELIE_SPAN).coerceIn(0f, 1f)
                }
            } else if (reversing && roll > -REVERSE_SPEED) torque = -REVERSE_TORQUE
            vw[REAR] -= torque * h * ii[REAR]
            vw[CHASSIS] += torque * h * ii[CHASSIS]

            if (input.nitro && !nitroHeld && nitroStock > 0 && nitroTime <= 0f) { nitroStock--; nitroTime = NITRO_TIME }
            nitroHeld = input.nitro
            if (boost) {
                nitroTime -= h
                vx[CHASSIS] += ca * NITRO_FORCE * im[CHASSIS] * h
                vy[CHASSIS] += sa * NITRO_FORCE * im[CHASSIS] * h
            }
        }

        collide()
        prepare(h)
        val brakeRear = when { crashed -> 60f; input.brake && !reversing -> BRAKE_REAR; input.throttle || reversing || !rearGrounded -> 0f; else -> ENGINE_BRAKE } * h
        val brakeFront = (if (input.brake && !reversing && !crashed) BRAKE_FRONT else 0f) * h
        accBrake[0] = 0f; accBrake[1] = 0f
        for (iteration in 0 until ITERATIONS) {
            if (!crashed) solveRider(h)
            solveSuspension(0, REAR, h); solveSuspension(1, FRONT, h)
            solveBrake(0, REAR, brakeRear); solveBrake(1, FRONT, brakeFront)
            solveContacts(h)
        }

        for (b in 0 until bodies) {
            px[b] += vx[b] * h; py[b] += vy[b] * h; pa[b] += vw[b] * h
        }
        for ((i, s) in track.seesaws.withIndex()) {
            val b = seesawBase + i
            if (pa[b] < s.minAngle) { pa[b] = s.minAngle; if (vw[b] < 0f) vw[b] = 0f }
            if (pa[b] > s.maxAngle) { pa[b] = s.maxAngle; if (vw[b] > 0f) vw[b] = 0f }
        }
        after()
    }

    private fun after() {
        rearSlip = 0f
        for (i in 0 until contacts) if (cShape[i] == 0 && cB[i] < 0 && cLn[i] > 0f) {
            val rx = cPx[i] - px[REAR]; val ry = cPy[i] - py[REAR]
            rearSlip = (vx[REAR] - vw[REAR] * ry) * -cNy[i] + (vy[REAR] + vw[REAR] * rx) * cNx[i]
            rearNx = cNx[i]; rearNy = cNy[i]
        }
        for ((i, loop) in track.loops.withIndex()) {
            val dx = px[CHASSIS] - loop.cx; val dy = py[CHASSIS] - loop.cy
            if (loopPhase[i] == 0) {
                if (dx < 0f && dy > loop.r * .2f && dx * dx + dy * dy < loop.r * loop.r) loopPhase[i] = 1
            } else if (abs(dx) > loop.r + 2f) {
                loopPhase[i] = 0
                if (dx > 0f && loopsDone == i) loopsDone++
            }
        }
        for ((j, ride) in track.rides.withIndex()) {
            val id = track.loops.size + j
            val x = px[CHASSIS]; val y = py[CHASSIS]
            if (loopPhase[id] == 0) {
                // Passé le sommet, en redescendant à gauche : on suit la sortie.
                if (x < ride.topX && x > ride.leftX - 2f && y < ride.topY && y > ride.exitY + .5f) loopPhase[id] = 1
            } else if (x > ride.endX + 1f) {
                loopPhase[id] = 0
                if (ridesDone == j) ridesDone++
            } else if ((y < ride.exitY - 2f && x < ride.wallX + 1.5f) || x < ride.leftX - 3f) loopPhase[id] = 0
        }
        for ((i, p) in track.pickups.withIndex()) {
            if (picked[i]) continue
            val dx = px[RIDER] - p.x; val dy = py[RIDER] - .3f - p.y
            if (dx * dx + dy * dy < 1.1f * 1.1f) { picked[i] = true; nitroStock = min(nitroStock + 1, MAX_NITRO) }
        }
        // Saltos : hors des loopings, un tour presque complet en l'air puis une réception sur
        // les deux roues rapporte une nitro. Tomber avant d'avoir posé les deux roues l'annule.
        val airborne = !rearGrounded && !frontGrounded
        var inLoop = false
        for (loop in track.loops) if (abs(px[CHASSIS] - loop.cx) < loop.r + 1f) inLoop = true
        for (ride in track.rides) if (px[CHASSIS] > ride.leftX - 1f && px[CHASSIS] < ride.wallX + 1f) inLoop = true
        if (airborne) {
            if (!inLoop) airTurn += vw[CHASSIS] * H
        } else {
            if (wasAirborne) {
                landings++; landingSpeed = -vy[CHASSIS]
                if (abs(airTurn) > FLIP_TURN && !crashed) flipPending = .6f
            }
            airTurn = 0f
        }
        wasAirborne = airborne
        if (flipPending > 0f) {
            flipPending -= H
            if (crashed) flipPending = 0f
            else if (rearGrounded && frontGrounded) { flipPending = 0f; flips++; nitroStock = min(nitroStock + 1, MAX_NITRO) }
        }
        if (!crashed) {
            if (py[CHASSIS] < track.killY || !px[CHASSIS].isFinite() || !py[CHASSIS].isFinite()) { crash(); return }
            if (probe(headX, headY, HEAD_R) < -.03f || probe(px[RIDER], py[RIDER], TORSO_R) < -.03f) crash()
        }
    }

    private fun crash() {
        crashed = true
        // Le pilote lâche la moto : il devient un corps libre qui roule au sol.
        ii[RIDER] = 1f / (M_RIDER * .06f)
        vw[RIDER] = vw[CHASSIS]
        accRiderX = 0f; accRiderY = 0f
    }

    // ── Collisions ──────────────────────────────────────────────────────────

    private fun collide() {
        oldContacts = contacts
        for (i in 0 until contacts) { oldKey[i] = cKey[i]; oldLn[i] = cLn[i]; oldLt[i] = cLt[i] }
        contacts = 0
        probing = false
        rearGrounded = false; frontGrounded = false
        for (s in 0 until shapes) {
            if (s == SHAPE_RIDER && !crashed) continue
            val b = shBody[s]
            val c = cos(pa[b]); val sn = sin(pa[b])
            val cx = px[b] + c * shX[s] - sn * shY[s]
            val cy = py[b] + sn * shX[s] + c * shY[s]
            scan(s, cx, cy, shR[s], MARGIN)
            // Entre formes rondes : les objets contre la moto et entre eux.
            for (t in max(s + 1, SHAPE_PROP) until shapes) {
                val tb = shBody[t]
                val dx = cx - px[tb]; val dy = cy - py[tb]
                val reach = shR[s] + shR[t] + MARGIN
                val d2 = dx * dx + dy * dy
                if (d2 >= reach * reach || d2 < 1e-8f) continue
                val d = sqrt(d2)
                add(s, b, tb, px[tb] + dx / d * shR[t], py[tb] + dy / d * shR[t], dx / d, dy / d,
                    d - shR[s] - shR[t], min(shGrip[s], .8f), s * KEY + 700_000 + t)
            }
        }
        for (i in 0 until contacts) {
            cLn[i] = 0f; cLt[i] = 0f
            for (j in 0 until oldContacts) if (oldKey[j] == cKey[i]) { cLn[i] = oldLn[j]; cLt[i] = oldLt[j]; break }
        }
    }

    /** Distance à l'obstacle le plus proche (négative si le cercle est enfoncé). */
    private fun probe(cx: Float, cy: Float, r: Float): Float {
        probing = true; probeMin = 1f
        scan(-1, cx, cy, r, 0f)
        for (t in SHAPE_PROP until shapes) {
            val tb = shBody[t]
            val dx = cx - px[tb]; val dy = cy - py[tb]
            probeMin = min(probeMin, sqrt(dx * dx + dy * dy) - r - shR[t])
        }
        probing = false
        return probeMin
    }

    private fun scan(s: Int, cx: Float, cy: Float, r: Float, margin: Float) {
        val body = if (s >= 0) shBody[s] else -1
        val grip = if (s >= 0) shGrip[s] else 1f
        val segs = track.segs
        val reach = r + margin
        if (cx + reach >= track.minX && cx - reach <= track.maxX) {
            query++
            for (cell in track.cell(cx - reach)..track.cell(cx + reach)) {
                for (k in track.segFrom(cell) until track.segTo(cell)) {
                    val i = track.segAt(k)
                    if (stamp[i] == query) continue
                    stamp[i] = query
                    val loop = segs.loop[i]
                    if (loop >= 0 && loopPhase[loop] != segs.phase[i]) continue
                    if (!segs.circle(i, cx, cy, r, margin, hit)) continue
                    if (probing) probeMin = min(probeMin, hit.sep)
                    else add(s, body, -1, hit.x, hit.y, hit.nx, hit.ny, hit.sep, grip * segs.grip[i], s * KEY + i)
                }
                for (k in track.discFrom(cell) until track.discTo(cell)) {
                    val i = track.discAt(k)
                    val disc = track.discs[i]
                    val dx = cx - disc.x; val dy = cy - disc.y
                    val d2 = dx * dx + dy * dy
                    val far = reach + disc.r
                    if (d2 >= far * far || d2 < 1e-8f) continue
                    val d = sqrt(d2)
                    if (probing) probeMin = min(probeMin, d - r - disc.r)
                    else if (!has(s * KEY + 500_000 + i)) add(s, body, -1, disc.x + dx / d * disc.r, disc.y + dy / d * disc.r,
                        dx / d, dy / d, d - r - disc.r, grip * disc.grip, s * KEY + 500_000 + i)
                }
            }
        }
        for ((k, seesaw) in track.seesaws.withIndex()) {
            if (abs(cx - seesaw.x) > seesaw.half + reach + .2f) continue
            val b = seesawBase + k
            val c = cos(pa[b]); val sn = sin(pa[b])
            val lx = (cx - px[b]) * c + (cy - py[b]) * sn
            val ly = -(cx - px[b]) * sn + (cy - py[b]) * c
            for (i in 0 until seesaw.segs.size) {
                if (!seesaw.segs.circle(i, lx, ly, r, margin, hit)) continue
                if (probing) { probeMin = min(probeMin, hit.sep); continue }
                add(s, body, b, px[b] + hit.x * c - hit.y * sn, py[b] + hit.x * sn + hit.y * c,
                    hit.nx * c - hit.ny * sn, hit.nx * sn + hit.ny * c, hit.sep,
                    grip * seesaw.segs.grip[i], s * KEY + 600_000 + k * 8 + i)
            }
        }
    }

    private fun has(key: Int): Boolean {
        for (i in 0 until contacts) if (cKey[i] == key) return true
        return false
    }

    private fun add(s: Int, a: Int, b: Int, x: Float, y: Float, nx: Float, ny: Float,
                    sep: Float, grip: Float, key: Int) {
        if (contacts == MAX_CONTACTS) return
        val i = contacts++
        cShape[i] = s; cA[i] = a; cB[i] = b; cKey[i] = key
        cPx[i] = x; cPy[i] = y; cNx[i] = nx; cNy[i] = ny; cSep[i] = sep; cGrip[i] = grip
        if (sep < .02f) { if (s == 0) rearGrounded = true else if (s == 1) frontGrounded = true }
    }

    // ── Préparation : géométrie du pas, masses effectives, reprise des impulsions ──

    private fun prepare(h: Float) {
        val ca = cos(pa[CHASSIS]); val sa = sin(pa[CHASSIS])
        for (w in 0..1) {
            val body = if (w == 0) REAR else FRONT
            val lx = if (w == 0) REAR_X else FORK_X; val ly = if (w == 0) 0f else FORK_Y
            val dx = if (w == 0) 0f else FORK_DX; val dy = if (w == 0) -1f else FORK_DY
            val axisX = ca * dx - sa * dy; val axisY = sa * dx + ca * dy
            susCos[w] = axisX; susSin[w] = axisY
            val rx = px[body] - px[CHASSIS]; val ry = py[body] - py[CHASSIS]
            susRcx[w] = rx; susRcy[w] = ry
            val ox = rx - (ca * lx - sa * ly); val oy = ry - (sa * lx + ca * ly)
            susPerp[w] = ox * -axisY + oy * axisX
            susAxial[w] = ox * axisX + oy * axisY - (if (w == 0) REAR_REST else FORK_REST)
            accLow[w] = 0f; accHigh[w] = 0f
            // Reprise des impulsions du pas précédent.
            rowApply(body, -axisY, axisX, rx, ry, accPerp[w])
            rowApply(body, axisX, axisY, rx, ry, accSpring[w])
        }
        if (!crashed) {
            riderRx = ca * targetX - sa * targetY; riderRy = sa * targetX + ca * targetY
            riderCx = px[RIDER] - px[CHASSIS] - riderRx; riderCy = py[RIDER] - py[CHASSIS] - riderRy
            rowApply(RIDER, 1f, 0f, riderRx, riderRy, accRiderX)
            rowApply(RIDER, 0f, 1f, riderRx, riderRy, accRiderY)
        }
        for (i in 0 until contacts) {
            val a = cA[i]; val b = cB[i]
            val nx = cNx[i]; val ny = cNy[i]
            val rax = cPx[i] - px[a]; val ray = cPy[i] - py[a]
            val rna = rax * ny - ray * nx; val rta = rax * nx + ray * ny
            var kn = im[a] + ii[a] * rna * rna
            var kt = im[a] + ii[a] * rta * rta
            if (b >= 0) {
                val rbx = cPx[i] - px[b]; val rby = cPy[i] - py[b]
                val rnb = rbx * ny - rby * nx; val rtb = rbx * nx + rby * ny
                kn += im[b] + ii[b] * rnb * rnb
                kt += im[b] + ii[b] * rtb * rtb
            }
            cMn[i] = if (kn > 0f) 1f / kn else 0f
            cMt[i] = if (kt > 0f) 1f / kt else 0f
            impulse(i, nx * cLn[i] - ny * cLt[i], ny * cLn[i] + nx * cLt[i])
        }
    }

    /** Vitesse d'un corps léger par rapport au châssis, le long de (ex, ey), au bras (rx, ry). */
    private fun rowSpeed(b: Int, ex: Float, ey: Float, rx: Float, ry: Float): Float =
        (vx[b] - vx[CHASSIS]) * ex + (vy[b] - vy[CHASSIS]) * ey - vw[CHASSIS] * (rx * ey - ry * ex)

    private fun rowMass(b: Int, ex: Float, ey: Float, rx: Float, ry: Float): Float {
        val arm = rx * ey - ry * ex
        return 1f / (im[b] + im[CHASSIS] + ii[CHASSIS] * arm * arm)
    }

    private fun rowApply(b: Int, ex: Float, ey: Float, rx: Float, ry: Float, l: Float) {
        vx[b] += l * im[b] * ex; vy[b] += l * im[b] * ey
        vx[CHASSIS] -= l * im[CHASSIS] * ex; vy[CHASSIS] -= l * im[CHASSIS] * ey
        vw[CHASSIS] -= l * ii[CHASSIS] * (rx * ey - ry * ex)
    }

    private fun solveSuspension(w: Int, body: Int, h: Float) {
        val ax = susCos[w]; val ay = susSin[w]
        val rx = susRcx[w]; val ry = susRcy[w]
        // La roue reste sur l'axe de sa suspension.
        var mass = rowMass(body, -ay, ax, rx, ry)
        var l = -mass * JOINT_MASS * (rowSpeed(body, -ay, ax, rx, ry) + JOINT_RATE * susPerp[w]) - JOINT_KEEP * accPerp[w]
        accPerp[w] += l
        rowApply(body, -ay, ax, rx, ry, l)
        // Le ressort et son amortisseur, résolus de façon implicite : stables à tout réglage.
        val k = if (w == 0) REAR_K else FORK_K
        val c = if (w == 0) REAR_C else FORK_C
        val gamma = 1f / (h * (c + h * k))
        val bias = k / (c + h * k) * susAxial[w]
        mass = rowMass(body, ax, ay, rx, ry)
        l = -(rowSpeed(body, ax, ay, rx, ry) + bias + gamma * accSpring[w]) / (1f / mass + gamma)
        accSpring[w] += l
        rowApply(body, ax, ay, rx, ry, l)
        // Butées de fin de course.
        val low = susAxial[w] + (if (w == 0) REAR_UP else FORK_UP)
        if (low < .01f) {
            val speed = rowSpeed(body, ax, ay, rx, ry)
            l = if (low > 0f) -mass * (speed + low / h)
                else -mass * STOP_MASS * (speed + max(STOP_RATE * low, -MAX_PUSH)) - STOP_KEEP * accLow[w]
            val total = max(0f, accLow[w] + l)
            l = total - accLow[w]; accLow[w] = total
            rowApply(body, ax, ay, rx, ry, l)
        }
        val high = SUS_DOWN - susAxial[w]
        if (high < .01f) {
            val speed = -rowSpeed(body, ax, ay, rx, ry)
            l = if (high > 0f) -mass * (speed + high / h)
                else -mass * STOP_MASS * (speed + max(STOP_RATE * high, -MAX_PUSH)) - STOP_KEEP * accHigh[w]
            val total = max(0f, accHigh[w] + l)
            l = total - accHigh[w]; accHigh[w] = total
            rowApply(body, ax, ay, rx, ry, -l)
        }
    }

    private fun solveRider(h: Float) {
        val ca = cos(pa[CHASSIS]); val sa = sin(pa[CHASSIS])
        val tvx = ca * targetVx - sa * targetVy; val tvy = sa * targetVx + ca * targetVy
        var mass = rowMass(RIDER, 1f, 0f, riderRx, riderRy)
        var l = -mass * RIDER_MASS * (rowSpeed(RIDER, 1f, 0f, riderRx, riderRy) - tvx + RIDER_RATE * riderCx) - RIDER_KEEP * accRiderX
        accRiderX += l
        rowApply(RIDER, 1f, 0f, riderRx, riderRy, l)
        mass = rowMass(RIDER, 0f, 1f, riderRx, riderRy)
        l = -mass * RIDER_MASS * (rowSpeed(RIDER, 0f, 1f, riderRx, riderRy) - tvy + RIDER_RATE * riderCy) - RIDER_KEEP * accRiderY
        accRiderY += l
        rowApply(RIDER, 0f, 1f, riderRx, riderRy, l)
    }

    /** Le frein serre la roue contre le châssis : en l'air, sa rotation passe à la moto. */
    private fun solveBrake(w: Int, body: Int, limit: Float) {
        if (limit <= 0f) return
        val l = -(vw[body] - vw[CHASSIS]) / (ii[body] + ii[CHASSIS])
        val total = (accBrake[w] + l).coerceIn(-limit, limit)
        val d = total - accBrake[w]; accBrake[w] = total
        vw[body] += d * ii[body]; vw[CHASSIS] -= d * ii[CHASSIS]
    }

    private fun solveContacts(h: Float) {
        for (i in 0 until contacts) {
            val a = cA[i]; val b = cB[i]
            val nx = cNx[i]; val ny = cNy[i]
            val rax = cPx[i] - px[a]; val ray = cPy[i] - py[a]
            var rvx = vx[a] - vw[a] * ray; var rvy = vy[a] + vw[a] * rax
            if (b >= 0) {
                val rbx = cPx[i] - px[b]; val rby = cPy[i] - py[b]
                rvx -= vx[b] - vw[b] * rby; rvy -= vy[b] + vw[b] * rbx
            }
            // Frottement d'abord, puis l'appui : la non-pénétration a le dernier mot.
            val vt = -rvx * ny + rvy * nx
            val maxT = cGrip[i] * cLn[i]
            val newT = (cLt[i] - cMt[i] * vt).coerceIn(-maxT, maxT)
            val dt = newT - cLt[i]; cLt[i] = newT
            impulse(i, -ny * dt, nx * dt)
            rvx = vx[a] - vw[a] * ray; rvy = vy[a] + vw[a] * rax
            if (b >= 0) {
                val rbx = cPx[i] - px[b]; val rby = cPy[i] - py[b]
                rvx -= vx[b] - vw[b] * rby; rvy -= vy[b] + vw[b] * rbx
            }
            val vn = rvx * nx + rvy * ny
            val sep = cSep[i] + SLOP
            val ln = if (sep > 0f) -cMn[i] * (vn + sep / h)
                else -cMn[i] * CONTACT_MASS * (vn + max(CONTACT_RATE * sep, -MAX_PUSH)) - CONTACT_KEEP * cLn[i]
            val newN = max(0f, cLn[i] + ln)
            val dn = newN - cLn[i]; cLn[i] = newN
            impulse(i, nx * dn, ny * dn)
        }
    }

    private fun impulse(i: Int, ix: Float, iy: Float) {
        val a = cA[i]; val b = cB[i]
        val rax = cPx[i] - px[a]; val ray = cPy[i] - py[a]
        vx[a] += ix * im[a]; vy[a] += iy * im[a]; vw[a] += (rax * iy - ray * ix) * ii[a]
        if (b >= 0) {
            val rbx = cPx[i] - px[b]; val rby = cPy[i] - py[b]
            vx[b] -= ix * im[b]; vy[b] -= iy * im[b]; vw[b] -= (rbx * iy - rby * ix) * ii[b]
        }
    }

    companion object {
        const val H = 1f / 480f
        const val CHASSIS = 0
        const val REAR = 1
        const val FRONT = 2
        const val RIDER = 3
        const val FIRST_PROP = 4
        private const val SHAPE_SKID = 2
        private const val SHAPE_RIDER = 3
        private const val SHAPE_PROP = 4
        private const val MAX_CONTACTS = 48
        private const val KEY = 1_000_000
        private const val ITERATIONS = 4
        private const val MARGIN = .02f
        private const val SLOP = .004f
        private const val MAX_PUSH = 3f

        const val G = 11f

        // Gabarit (repère du châssis, origine à son centre de masse).
        const val WHEEL_R = .34f
        const val REAR_X = -.70f
        const val REAR_REST = .26f
        const val REAR_UP = .20f
        const val FORK_X = .40f
        const val FORK_Y = .36f
        const val FORK_DX = .481f
        const val FORK_DY = -.877f
        const val FORK_REST = .707f
        const val FORK_UP = .24f
        const val SUS_DOWN = .05f
        const val SKID_X = .04f
        const val SKID_Y = -.10f
        const val SKID_R = .19f
        const val RIDER_X = -.10f
        const val RIDER_Y = .62f
        private const val BACK_X = -.42f
        private const val BACK_Y = .50f
        private const val FRONT_X = .24f
        private const val FRONT_Y = .66f
        const val HEAD_X = .14f
        const val HEAD_Y = .40f
        const val HEAD_R = .16f
        const val TORSO_R = .17f

        private const val M_CHASSIS = 55f
        private const val I_CHASSIS = 8f
        private const val M_REAR = 9f
        private const val M_FRONT = 8f
        private const val M_RIDER = 45f
        private const val SEESAW_DENSITY = 14f

        // Suspensions : environ 1,8 Hz vues du châssis, amorties à moitié.
        private const val REAR_K = 6900f
        private const val REAR_C = 530f
        private const val FORK_K = 6200f
        private const val FORK_C = 480f

        private const val TYRE_GRIP = 3f
        private const val ENGINE_TORQUE = 330f
        private const val TOP_SPEED = 23f
        private const val ENGINE_BRAKE = 18f
        private const val BRAKE_REAR = 300f
        private const val BRAKE_FRONT = 230f
        private const val REVERSE_TORQUE = 130f
        private const val REVERSE_SPEED = 3.5f
        private const val DRAG = .22f
        const val MAX_NITRO = 3
        private const val FLIP_TURN = 5.2f
        private const val NITRO_TIME = .8f
        private const val NITRO_FORCE = 950f

        private const val WHEELIE_FROM = .14f
        private const val WHEELIE_SPAN = .26f
        private const val LEAN_RATE = 5f
        private const val LEAN_AIR = 460f
        private const val LEAN_GROUND = 90f
        private const val LEAN_BACK_BONUS = 1.15f
        private const val LEAN_KICK = .8f
        private const val LEAN_MAX_SPIN = 7f
        private const val AIR_DAMPING = 5f

        // Contraintes souples (amortissement, pulsation) → coefficients d'un pas.
        private fun soft(hertz: Float, zeta: Float): FloatArray {
            val omega = 2f * PI.toFloat() * hertz
            val a1 = 2f * zeta + H * omega
            val a2 = H * omega * a1
            val a3 = 1f / (1f + a2)
            return floatArrayOf(omega / a1, a2 * a3, a3)
        }
        private val CONTACT = soft(30f, 10f)
        private val CONTACT_RATE = CONTACT[0]; private val CONTACT_MASS = CONTACT[1]; private val CONTACT_KEEP = CONTACT[2]
        private val JOINT = soft(60f, 2f)
        private val JOINT_RATE = JOINT[0]; private val JOINT_MASS = JOINT[1]; private val JOINT_KEEP = JOINT[2]
        private val STOP = soft(40f, 5f)
        private val STOP_RATE = STOP[0]; private val STOP_MASS = STOP[1]; private val STOP_KEEP = STOP[2]
        private val RIDER_SOFT = soft(9f, 1f)
        private val RIDER_RATE = RIDER_SOFT[0]; private val RIDER_MASS = RIDER_SOFT[1]; private val RIDER_KEEP = RIDER_SOFT[2]
    }
}
