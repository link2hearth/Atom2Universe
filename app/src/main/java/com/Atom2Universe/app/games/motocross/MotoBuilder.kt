package com.Atom2Universe.app.games.motocross

import com.Atom2Universe.app.games.motocross.MotoTrack.Look
import kotlin.math.ceil
import kotlin.math.max

/**
 * L'outil qui pose une piste à la main : un curseur avance de gauche à droite et trace le sol,
 * et l'on dépose les obstacles à l'endroit où il se trouve. Toutes les mesures sont en mètres.
 *
 * Repères : une roue fait 0,68 m de diamètre, la moto 2,1 m de long.
 */
internal class MotoBuilder(startY: Float = 0f) {
    private val ground = ArrayList<Float>()
    private val polys = ArrayList<MotoTrack.Poly>()
    private val decks = ArrayList<MotoTrack.Deck>()
    private val discs = ArrayList<MotoTrack.Disc>()
    private val props = ArrayList<MotoTrack.Prop>()
    private val seesaws = ArrayList<MotoTrack.Seesaw>()
    private val loops = ArrayList<MotoTrack.Loop>()
    private val rides = ArrayList<MotoTrack.Ride>()
    private val checkpoints = ArrayList<MotoTrack.Spot>()
    private val pickups = ArrayList<MotoTrack.Spot>()
    private var lowest = startY

    /** Le curseur : là où le sol s'arrête pour l'instant. */
    var x = -30f; private set
    var y = startY; private set

    init {
        point(x, y)
        line(34f, 0f)
        checkpoints.add(MotoTrack.Spot(0f, y))
    }

    private fun point(px: Float, py: Float) {
        ground.add(px); ground.add(py); x = px; y = py
        if (py < lowest) lowest = py
    }

    // ── Le sol ──────────────────────────────────────────────────────────────

    fun flat(length: Float) = line(length, 0f)

    /** Droite jusqu'à (x + dx, y + dy) : arêtes vives aux deux bouts. */
    fun line(dx: Float, dy: Float) = point(x + dx, y + dy)

    /** Pente douce en S, à plat au départ et à l'arrivée. */
    fun ease(dx: Float, dy: Float) = curve(dx, dy, 0f, 0f)

    /**
     * Courbe lisse jusqu'à (x + dx, y + dy). [slopeIn] et [slopeOut] sont les pentes aux deux
     * bouts (0 = à plat, 1 = 45° qui monte).
     */
    fun curve(dx: Float, dy: Float, slopeIn: Float, slopeOut: Float) {
        val x0 = x; val y0 = y
        val n = max(2, ceil(dx / .3f).toInt())
        for (i in 1..n) {
            val t = i.toFloat() / n
            val t2 = t * t; val t3 = t2 * t
            val h = (-2f * t3 + 3f * t2) * dy + (t3 - 2f * t2 + t) * slopeIn * dx + (t3 - t2) * slopeOut * dx
            point(x0 + dx * t, y0 + h)
        }
    }

    /** Bosse ronde. */
    fun bump(length: Float, height: Float) { ease(length / 2f, height); ease(length / 2f, -height) }

    /** Série de bosses serrées : [pitch] est la distance entre deux crêtes. */
    fun whoops(count: Int, pitch: Float, height: Float) = repeat(count) { bump(pitch, height) }

    /** Tremplin : part à plat et finit en montant, pour décoller. */
    fun kicker(length: Float, height: Float, lip: Float = 1.6f) = curve(length, height, 0f, lip * height / length)

    /** Réception : commence raide et finit à plat. */
    fun landing(length: Float, drop: Float, steep: Float = 1.7f) = curve(length, -drop, -steep * drop / length, 0f)

    /**
     * Demi-lune : un arc de cercle de rayon [r] qui part à plat et se relève jusqu'à [exitDeg]
     * degrés (90 = mur vertical). Lancée là-dessus, la moto part vers le ciel en tournant sur
     * elle-même.
     */
    fun quarter(r: Float, exitDeg: Float) {
        val x0 = x; val y0 = y
        val end = Math.toRadians(exitDeg.toDouble()).toFloat()
        val n = max(4, ceil(r * end / .25f).toInt())
        for (i in 1..n) {
            val a = end * i / n
            point(x0 + r * kotlin.math.sin(a), y0 + r - r * kotlin.math.cos(a))
        }
    }

    /** Table : tremplin, plateau, réception. */
    fun table(up: Float, top: Float, down: Float, height: Float) {
        kicker(up, height, 1.3f); flat(top); landing(down, height)
    }

    /** Mur vertical : marche à monter ([height] > 0) ou à descendre. */
    fun step(height: Float) = point(x, y + height)

    /** Fosse à fond plat entre deux murs. */
    fun pit(length: Float, depth: Float) { step(-depth); flat(length); step(depth) }

    /** Hauteur du sol déjà tracé en [atX]. */
    fun heightAt(atX: Float): Float {
        var best = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 3 < ground.size) {
            val x1 = ground[i]; val x2 = ground[i + 2]
            if (atX in x1..x2) {
                val h = if (x2 - x1 < 1e-4f) max(ground[i + 1], ground[i + 3])
                else ground[i + 1] + (ground[i + 3] - ground[i + 1]) * (atX - x1) / (x2 - x1)
                if (h > best) best = h
            }
            i += 2
        }
        return if (best == Float.NEGATIVE_INFINITY) y else best
    }

    // ── Les obstacles, posés au curseur (ou [back] mètres en arrière) ───────

    /** Rondin couché en travers, enfoncé d'un quart dans le sol. */
    fun log(r: Float, back: Float = 0f, look: Look = Look.LOG) {
        val cx = x - back
        discs.add(MotoTrack.Disc(cx, heightAt(cx) + r * .5f, r, look, if (look == Look.PIPE) .8f else 1f))
    }

    /** Objet rond posé où l'on veut : centre à ([dx], [dy]) du curseur. Pour les empilements. */
    fun disc(r: Float, dx: Float, dy: Float, look: Look) {
        discs.add(MotoTrack.Disc(x + dx, y + dy, r, look, if (look == Look.PIPE) .8f else 1f))
    }

    /** Pneu de tracteur à moitié enterré. */
    fun tyre(r: Float, back: Float = 0f) {
        val cx = x - back
        discs.add(MotoTrack.Disc(cx, heightAt(cx) + r * .1f, r, Look.TYRE))
    }

    /** Rocher rond posé au sol. */
    fun boulder(r: Float, back: Float = 0f) {
        val cx = x - back
        discs.add(MotoTrack.Disc(cx, heightAt(cx) + r * .7f, r, Look.BOULDER))
    }

    /** Bloc rectangulaire dont le coin bas gauche est au curseur ; [up] le surélève. */
    fun block(width: Float, height: Float, look: Look = Look.CRATE, back: Float = 0f, up: Float = 0f) {
        val x0 = x - back; val y0 = heightAt(x0 + width / 2f) + up
        polys.add(MotoTrack.Poly(floatArrayOf(x0, y0, x0, y0 + height, x0 + width, y0 + height, x0 + width, y0), look))
    }

    /** Contour libre, points relatifs au curseur, dans le sens des aiguilles d'une montre. */
    fun shape(look: Look, vararg xy: Float) {
        val points = FloatArray(xy.size) { if (it % 2 == 0) x + xy[it] else y + xy[it] }
        polys.add(MotoTrack.Poly(points, look))
    }

    /** Rampe en coin posée au sol : monte vers la droite ([height] > 0) ou vers la gauche. */
    fun wedge(length: Float, height: Float, look: Look = Look.WOOD, back: Float = 0f) {
        val x0 = x - back; val y0 = heightAt(x0)
        val y1 = heightAt(x0 + length)
        polys.add(if (height > 0f) MotoTrack.Poly(floatArrayOf(x0, y0, x0 + length, y1 + height, x0 + length, y1), look)
        else MotoTrack.Poly(floatArrayOf(x0, y0, x0, y0 - height, x0 + length, y1), look))
    }

    /** Passerelle : points relatifs au curseur, de gauche à droite. On passe aussi dessous. */
    fun deck(look: Look, vararg xy: Float) {
        decks.add(MotoTrack.Deck(FloatArray(xy.size) { if (it % 2 == 0) x + xy[it] else y + xy[it] }, look))
    }

    /** Passerelle courbe : même tracé que [curve], mais en l'air, à partir de (dx, dy). */
    fun deckCurve(look: Look, fromX: Float, fromY: Float, vararg legs: Float) {
        val pts = ArrayList<Float>()
        var cx = x + fromX; var cy = y + fromY
        pts.add(cx); pts.add(cy)
        var i = 0
        while (i + 3 < legs.size) {
            val dx = legs[i]; val dy = legs[i + 1]; val a = legs[i + 2]; val b = legs[i + 3]
            val n = max(2, ceil(dx / .3f).toInt())
            for (k in 1..n) {
                val t = k.toFloat() / n
                val t2 = t * t; val t3 = t2 * t
                pts.add(cx + dx * t)
                pts.add(cy + (-2f * t3 + 3f * t2) * dy + (t3 - 2f * t2 + t) * a * dx + (t3 - t2) * b * dx)
            }
            cx += dx; cy += dy
            i += 4
        }
        decks.add(MotoTrack.Deck(pts.toFloatArray(), look))
    }

    /** Bascule dont le pivot est au curseur, à [height] du sol. Elle repose côté gauche. */
    fun seesaw(half: Float, height: Float, tilt: Float = .22f) {
        seesaws.add(MotoTrack.Seesaw(x, y + height, half, -tilt, tilt, tilt, -half * 14f))
    }

    /** Objet rond libre (tonneau, pneu) posé au sol. */
    fun barrel(r: Float, back: Float = 0f, mass: Float = 18f, look: Look = Look.BARREL) {
        val cx = x - back
        props.add(MotoTrack.Prop(cx, heightAt(cx) + r, r, mass, look))
    }

    /** Looping posé au curseur : le sol continue à plat dessous. */
    fun loop(r: Float) { loops.add(MotoTrack.Loop(x, y + r, r)) }

    /**
     * Looping ouvert, posé au curseur : entrée en quart de cercle de rayon [r1], mur droit de
     * [wall], sommet serré de rayon [r2], redescente à gauche, puis sortie vers la droite à
     * [exitH] du sol sur une passerelle de [run] mètres après le mur, qui redescend au sol en
     * [land] mètres ; avec [kick] > 0, elle finit au contraire par un tremplin de [kick] mètres
     * qui lance vers la suite. Le sol continue dessous : il faut poser du plat jusqu'à la fin,
     * rendue en mètres après le curseur.
     */
    fun openLoop(r1: Float, wall: Float, r2: Float, exitH: Float, r3: Float, run: Float, land: Float,
                 kick: Float = 0f): Float {
        val x0 = x; val y0 = y
        val halfPi = (kotlin.math.PI / 2).toFloat()
        val entry = ArrayList<Float>()
        val n1 = max(8, ceil(r1 * halfPi / .25f).toInt())
        for (i in 0..n1) {
            val a = halfPi * i / n1
            entry.add(x0 + r1 * kotlin.math.sin(a)); entry.add(y0 + r1 - r1 * kotlin.math.cos(a))
        }
        val cx = x0 + r1 - r2; val cy = y0 + r1 + wall
        if (wall > 0f) { entry.add(x0 + r1); entry.add(cy) }
        // Le sommet, jusqu'un peu au-delà de la verticale gauche : il recouvre le début de la sortie.
        val n2 = max(10, ceil(r2 * 3.5f / .2f).toInt())
        var exitFrom = 0f
        val exit = ArrayList<Float>()
        for (i in 1..n2) {
            val deg = 200f * i / n2
            val a = Math.toRadians(deg.toDouble()).toFloat()
            val qx = cx + r2 * kotlin.math.cos(a); val qy = cy + r2 * kotlin.math.sin(a)
            entry.add(qx); entry.add(qy)
            if (deg >= 150f && deg <= 180f) {
                if (exit.isEmpty()) exitFrom = entryLength(entry)
                exit.add(qx); exit.add(qy)
            }
        }
        val leftX = cx - r2
        val bottomY = y0 + exitH + r3
        if (cy > bottomY + .05f) { exit.add(leftX); exit.add(bottomY) }
        val n3 = max(8, ceil(r3 * halfPi / .25f).toInt())
        for (i in 1..n3) {
            val a = kotlin.math.PI.toFloat() + halfPi * i / n3
            exit.add(leftX + r3 + r3 * kotlin.math.cos(a)); exit.add(bottomY + r3 * kotlin.math.sin(a))
        }
        val runEnd = x0 + r1 + run
        exit.add(runEnd); exit.add(y0 + exitH)
        val endX: Float
        if (kick > 0f) {
            // Tremplin au bout de la passerelle : même tracé que [kicker].
            val len = 5f
            val n = max(4, ceil(len / .3f).toInt())
            for (i in 1..n) {
                val t = i.toFloat() / n
                val t2 = t * t; val t3 = t2 * t
                exit.add(runEnd + len * t); exit.add(y0 + exitH + (-2f * t3 + 3f * t2) * kick + (t3 - t2) * 1.5f * kick)
            }
            endX = runEnd + len
        } else {
            val n4 = max(4, ceil(land / .3f).toInt())
            for (i in 1..n4) {
                val t = i.toFloat() / n4
                exit.add(runEnd + land * t); exit.add(y0 + exitH - (-2f * t * t * t + 3f * t * t) * (exitH - .02f))
            }
            endX = runEnd + land
        }
        rides.add(MotoTrack.Ride(entry.toFloatArray(), exit.toFloatArray(), exitFrom, x0, y0, cx, cy, leftX,
            x0 + r1, y0 + exitH, endX))
        return endX - x0
    }

    private fun entryLength(p: ArrayList<Float>): Float {
        var s = 0f
        var i = 2
        while (i + 1 < p.size) {
            val dx = p[i] - p[i - 2]; val dy = p[i + 1] - p[i - 1]
            s += kotlin.math.sqrt(dx * dx + dy * dy); i += 2
        }
        return s
    }

    fun checkpoint(back: Float = 0f) { checkpoints.add(MotoTrack.Spot(x - back, heightAt(x - back))) }
    fun nitro(up: Float = 1.2f, back: Float = 0f) { pickups.add(MotoTrack.Spot(x - back, heightAt(x - back) + up)) }

    /** Termine la piste : l'arrivée est au curseur, suivie d'une zone d'arrêt. */
    fun build(): MotoTrack {
        val finish = MotoTrack.Spot(x, y)
        flat(40f)
        return MotoTrack(ground.toFloatArray(), polys, decks, discs, props, seesaws, loops, rides,
            checkpoints, pickups, finish, lowest - 25f)
    }
}
