package com.Atom2Universe.app.games.pixel

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Une image en pixels : couleurs ARGB, 0 pour le vide.
 *
 * Les dessins des planches ([PxPack]) sont gardés en couleurs numérotées : un octet par pixel ([codes], 0 pour le
 * vide) et leur palette ([colors]), quatre fois moins de mémoire, et toutes les variantes de couleur d'un dessin
 * partagent les mêmes numéros. [blit] les lit tels quels. Le premier code qui demande [px] reçoit les couleurs
 * dépliées, que l'image garde ensuite (elle redevient une image ordinaire, comme celles faites à la main).
 */
class PxSprite private constructor(
    val w: Int, val h: Int,
    @Volatile private var argb: IntArray?,
    @Volatile private var indexed: ByteArray?,
    private val pal: IntArray?,
) {
    constructor(w: Int, h: Int, px: IntArray) : this(w, h, px, null, null)

    /** Les numéros de couleur, un par pixel ; null pour une image ordinaire (ou déjà dépliée). */
    val codes: ByteArray? get() = indexed
    /** La palette de [codes] : la couleur du numéro k est `colors[k]`, `colors[0]` est le vide. */
    val colors: IntArray? get() = if (indexed != null) pal else null

    /** Les couleurs ARGB de chaque pixel. */
    val px: IntArray get() {
        argb?.let { return it }
        // Les couleurs sont posées avant que les numéros soient lâchés : sans numéros, elles sont là.
        val c = indexed ?: return argb!!
        val p = pal!!
        val out = IntArray(c.size) { p[c[it].toInt() and 255] }
        argb = out; indexed = null
        return out
    }

    companion object {
        /** Une image en couleurs numérotées ; [codes] peut être partagé par plusieurs images (il n'est jamais modifié). */
        fun indexed(w: Int, h: Int, codes: ByteArray, colors: IntArray) = PxSprite(w, h, null, codes, colors)
    }
}

/**
 * L'écran d'un jeu en pixel art : un tableau de pixels de basse définition. Tout y est dessiné point par
 * point, puis l'image entière est agrandie d'un facteur entier vers l'écran réel.
 */
class PxScreen(val w: Int, h: Int, val maxH: Int = MAX_H) {
    var h: Int = h
        private set
    /** De quoi tenir [maxH] lignes : un écran qui ne change jamais de hauteur ne réserve que la sienne. */
    val buf = IntArray(w * maxH)

    fun resize(height: Int) { h = height.coerceIn(1, maxH) }

    fun clear(color: Int) = java.util.Arrays.fill(buf, 0, w * h, color)

    fun px(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) buf[y * w + x] = c }

    fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
        val x0 = max(0, x); val x1 = min(w, x + rw); if (x0 >= x1) return
        for (yy in max(0, y) until min(h, y + rh)) java.util.Arrays.fill(buf, yy * w + x0, yy * w + x1, c)
    }

    fun frame(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
        rect(x, y, rw, 1, c); rect(x, y + rh - 1, rw, 1, c); rect(x, y, 1, rh, c); rect(x + rw - 1, y, 1, rh, c)
    }

    /**
     * Assombrit une zone un pixel sur quatre (niveau 1), sur deux (2) ou trois sur quatre (3) : le fondu des vieilles
     * consoles ; 4 : toute la zone. Les pixels touchés sont les mêmes d'une zone à l'autre (ils suivent l'écran).
     */
    fun shade(x: Int, y: Int, rw: Int, rh: Int, c: Int, level: Int = 2) {
        val x0 = max(0, x); val x1 = min(w, x + rw); if (x0 >= x1) return
        // Chaque ligne saute d'un pixel sur deux depuis la bonne parité, au lieu de tester chaque pixel.
        for (yy in max(0, y) until min(h, y + rh)) {
            val row = yy * w
            val even = yy and 1 == 0
            when (level) {
                1 -> if (even) { var xx = x0 + (x0 and 1); while (xx < x1) { buf[row + xx] = c; xx += 2 } }
                2 -> { var xx = x0 + ((x0 + yy) and 1); while (xx < x1) { buf[row + xx] = c; xx += 2 } }
                3 -> if (even) { var xx = x0 + 1 - (x0 and 1); while (xx < x1) { buf[row + xx] = c; xx += 2 } }
                    else java.util.Arrays.fill(buf, row + x0, row + x1, c)
                else -> java.util.Arrays.fill(buf, row + x0, row + x1, c)
            }
        }
    }

    /**
     * La lumière qui tombe sur les dessins posés ensuite par [blit] : 0xRRGGBB, chaque canal gardant sa part sur 255
     * (la nuit, un personnage s'assombrit avec son décor). 0 : rien, le cas de presque tous les jeux.
     */
    var light = 0

    /**
     * Deux lumières côte à côte, quand un décor en remplace un autre : [light] à gauche de la colonne [lightFrom], puis
     * elle glisse sur [lightSpan] colonnes vers [lightAfter], qui tient jusqu'au bord droit. [lightSpan] 0 : [light]
     * partout. 0 dans [light] ou [lightAfter] : la pleine lumière de ce côté.
     */
    var lightAfter = 0
    var lightFrom = 0
    var lightSpan = 0

    /**
     * Les lumières (une lanterne, un feu, un sort) qui rendent leur clarté aux dessins posés par [blit] autour d'elles,
     * malgré [light] : pour chacune son centre, son rayon, sa couleur et son écart de plan (une source un peu en retrait
     * éclaire moins), avec la même force que dans le décor ([PxLight.glow]). Sans [light] elles ne font rien : en plein
     * jour, une source ne change rien.
     */
    private val lampAt = IntArray(LAMPS * 5)
    private var lamps = 0
    /** Les lumières qui touchent le dessin en cours. */
    private val near = IntArray(LAMPS)

    /** Les tables de la pénombre [light] ([blit]) : ce que devient chaque valeur de rouge, de vert, de bleu ; [lutFor] leur lumière. */
    private val lutR = IntArray(256); private val lutG = IntArray(256); private val lutB = IntArray(256)
    private var lutFor = -1

    /** Ce que deviennent les couleurs éclairées par [light] (ramenées à une palette réduite) ; null : telles quelles. */
    var lightMap: ((Int) -> Int)? = null

    /** Une lumière en ([x], [y]), jusqu'à [radius] pixels, de la couleur [color] (0xRRGGBB), [dz] pixels en retrait. */
    fun lamp(x: Int, y: Int, radius: Int, color: Int = PxLight.LANTERN, dz: Int = 0) {
        if (lamps == LAMPS || radius <= dz) return
        val i = lamps++ * 5
        lampAt[i] = x; lampAt[i + 1] = y; lampAt[i + 2] = radius; lampAt[i + 3] = color; lampAt[i + 4] = dz
    }

    /** Éteint les lumières. */
    fun clearLamps() { lamps = 0 }

    /**
     * Reprend la pénombre et les lumières de [src] pour un dessin posé en ([dx], [dy]) de [src] et dessiné ici en (0, 0) :
     * le même éclairage, décalé d'autant.
     */
    fun takeLight(src: PxScreen, dx: Int, dy: Int) {
        light = src.light; lightAfter = src.lightAfter; lightFrom = src.lightFrom - dx; lightSpan = src.lightSpan
        lightMap = src.lightMap
        lamps = 0
        for (n in 0 until src.lamps) {
            val i = n * 5
            lamp(src.lampAt[i] - dx, src.lampAt[i + 1] - dy, src.lampAt[i + 2], src.lampAt[i + 3], src.lampAt[i + 4])
        }
    }

    /** [blit] change les couleurs (pénombre ou jonction de deux lumières). */
    val lit: Boolean get() = light != 0 || lightSpan > 0 && lightAfter != light

    /** Une empreinte de l'éclairage : le même éclairage donne la même. */
    fun lightKey(): Long {
        var h = -3750763034362895579L
        fun mix(v: Int) { h = (h xor v.toLong()) * 1099511628211L }
        mix(light); mix(lightAfter); mix(lightFrom); mix(lightSpan); mix(System.identityHashCode(lightMap))
        for (i in 0 until lamps * 5) mix(lampAt[i])
        return h
    }

    /**
     * Pose [s] en ([x], [y]). [flash] : 0, ses couleurs ; une couleur opaque, le dessin entier de cette couleur ; une
     * teinte faite par [tint], le dessin garde ses détails (sa clarté) dans cette teinte.
     */
    fun blit(s: PxSprite, x: Int, y: Int, flash: Int = 0, flipX: Boolean = false) {
        val x0 = max(0, x); val x1 = min(w, x + s.w); val y0 = max(0, y); val y1 = min(h, y + s.h)
        if (x0 >= x1 || y0 >= y1) return
        val split = lightSpan > 0 && lightAfter != light
        // Une image en couleurs numérotées est lue telle quelle (lus une fois : une autre partie du code peut la déplier).
        val codes = s.codes; val pal = s.colors
        val src = if (codes != null && pal != null) null else s.px
        if (flash == 0 && (light != 0 || split)) {
            val a = if (light == 0) FULL else light
            val lr = a shr 16 and 255; val lg = a shr 8 and 255; val lb = a and 255
            val z = if (lightAfter == 0) FULL else lightAfter
            val zr = z shr 16 and 255; val zg = z shr 8 and 255; val zb = z and 255
            val map = lightMap
            // Seules comptent les lumières qui atteignent le dessin.
            var count = 0
            for (n in 0 until lamps) {
                val i = n * 5; val r = lampAt[i + 2]
                if (lampAt[i] + r > x0 && lampAt[i] - r < x1 && lampAt[i + 1] + r > y0 && lampAt[i + 1] - r < y1) near[count++] = i
            }
            // Le cas courant la nuit (aucune lumière proche, pas de jonction de décors) : chaque canal par une table de
            // 256 valeurs (les mêmes calculs, faits une fois par lumière), sans division par pixel.
            if (!split && count == 0) {
                if (lutFor != a) {
                    for (v in 0 until 256) { lutR[v] = v * lr / 255; lutG[v] = v * lg / 255; lutB[v] = v * lb / 255 }
                    lutFor = a
                }
                val tr = lutR; val tg = lutG; val tb = lutB
                for (yy in y0 until y1) {
                    val row = (yy - y) * s.w; val out = yy * w
                    for (xx in x0 until x1) {
                        val k = row + if (flipX) s.w - 1 - (xx - x) else xx - x
                        val c = if (src != null) src[k] else pal!![codes!![k].toInt() and 255]
                        if (c == 0) continue
                        val lit = (c and (0xFF shl 24)) or (tr[c shr 16 and 255] shl 16) or (tg[c shr 8 and 255] shl 8) or tb[c and 255]
                        buf[out + xx] = if (map == null) lit else map(lit)
                    }
                }
                return
            }
            for (yy in y0 until y1) {
                val row = (yy - y) * s.w; val out = yy * w
                for (xx in x0 until x1) {
                    val k = row + if (flipX) s.w - 1 - (xx - x) else xx - x
                    val c = if (src != null) src[k] else pal!![codes!![k].toInt() and 255]
                    if (c == 0) continue
                    var r = lr; var g = lg; var b = lb
                    // Passé la jonction de deux décors, la lumière du nouveau.
                    if (split && xx >= lightFrom) {
                        val t = if (xx >= lightFrom + lightSpan) 256 else (xx - lightFrom) * 256 / lightSpan
                        r += (zr - r) * t shr 8; g += (zg - g) * t shr 8; b += (zb - b) * t shr 8
                    }
                    // Près d'une lumière, la clarté remonte vers celle de sa couleur.
                    for (n in 0 until count) {
                        val i = near[n]
                        val f = PxLight.glow(xx - lampAt[i], yy - lampAt[i + 1], lampAt[i + 4], lampAt[i + 2])
                        if (f == 0) continue
                        val lc = lampAt[i + 3]
                        val tr = lc shr 16 and 255; val tg = lc shr 8 and 255; val tb = lc and 255
                        if (tr > r) r += (tr - r) * f shr 8
                        if (tg > g) g += (tg - g) * f shr 8
                        if (tb > b) b += (tb - b) * f shr 8
                    }
                    val lit = (c and (0xFF shl 24)) or ((c shr 16 and 255) * r / 255 shl 16) or
                        ((c shr 8 and 255) * g / 255 shl 8) or ((c and 255) * b / 255)
                    buf[out + xx] = if (map == null) lit else map(lit)
                }
            }
            return
        }
        if (flash == 0 && !flipX) {
            // Le cas de presque tous les dessins : une boucle nue, sans test par pixel autre que le vide.
            if (src != null) {
                for (yy in y0 until y1) {
                    var i = (yy - y) * s.w + (x0 - x); var o = yy * w + x0
                    val end = o + (x1 - x0)
                    while (o < end) { val c = src[i++]; if (c != 0) buf[o] = c; o++ }
                }
            } else {
                val p = pal!!; val cs = codes!!
                for (yy in y0 until y1) {
                    var i = (yy - y) * s.w + (x0 - x); var o = yy * w + x0
                    val end = o + (x1 - x0)
                    while (o < end) { val c = p[cs[i++].toInt() and 255]; if (c != 0) buf[o] = c; o++ }
                }
            }
            return
        }
        if (flash == 0) {
            // Retourné : chaque ligne lue à l'envers, sans calcul par pixel.
            for (yy in y0 until y1) {
                var i = (yy - y) * s.w + (s.w - 1 - (x0 - x)); var o = yy * w + x0
                val end = o + (x1 - x0)
                if (src != null) while (o < end) { val c = src[i--]; if (c != 0) buf[o] = c; o++ }
                else { val p = pal!!; val cs = codes!!; while (o < end) { val c = p[cs[i--].toInt() and 255]; if (c != 0) buf[o] = c; o++ } }
            }
            return
        }
        val tinted = flash ushr 24 == TINT
        val tr = flash shr 16 and 255; val tg = flash shr 8 and 255; val tb = flash and 255
        for (yy in y0 until y1) {
            val row = (yy - y) * s.w; val out = yy * w
            for (xx in x0 until x1) {
                val k = row + if (flipX) s.w - 1 - (xx - x) else xx - x
                val c = if (src != null) src[k] else pal!![codes!![k].toInt() and 255]
                if (c == 0) continue
                buf[out + xx] = if (tinted) {
                    // La clarté du pixel, posée dans la teinte : un quart de la teinte pour le plus sombre, toute la teinte pour le plus clair.
                    val l = 64 + ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29 shr 8) * 3 / 4
                    (c and (0xFF shl 24)) or (tr * l / 255 shl 16) or (tg * l / 255 shl 8) or (tb * l / 255)
                } else if (flash != 0) flash else c
            }
        }
    }

    /** Centré sur un point du jeu (coordonnées flottantes, arrondies au pixel). */
    fun blitC(s: PxSprite, cx: Float, cy: Float, flash: Int = 0, flipX: Boolean = false) =
        blit(s, (cx - s.w / 2f).roundToInt(), (cy - s.h / 2f).roundToInt(), flash, flipX)

    fun disc(cx: Float, cy: Float, r: Float, c: Int) {
        val ix = cx.roundToInt(); val iy = cy.roundToInt(); val ir = r.toInt(); val r2 = r * r
        for (dy in -ir..ir) {
            val yy = iy + dy; if (yy < 0 || yy >= h) continue
            var half = 0
            while ((half + 1) * (half + 1) + dy * dy <= r2) half++
            val x0 = max(0, ix - half); val x1 = min(w, ix + half + 1)
            if (x0 < x1) java.util.Arrays.fill(buf, yy * w + x0, yy * w + x1, c)
        }
    }

    /** Un cercle d'un pixel d'épaisseur, de rayon entier [r], autour de ([cx], [cy]) : le tracé de Bresenham, sans trou ni pixel en double. */
    fun circle(cx: Int, cy: Int, r: Int, c: Int) {
        if (r <= 0) { px(cx, cy, c); return }
        var x = r; var y = 0; var err = 1 - r
        while (x >= y) {
            px(cx + x, cy + y, c); px(cx + y, cy + x, c); px(cx - y, cy + x, c); px(cx - x, cy + y, c)
            px(cx - x, cy - y, c); px(cx - y, cy - x, c); px(cx + y, cy - x, c); px(cx + x, cy - y, c)
            y++
            if (err < 0) err += 2 * y + 1 else { x--; err += 2 * (y - x) + 1 }
        }
    }

    /** Une ellipse d'un pixel d'épaisseur, de demi-axes [rx] et [ry] ; [dotted] : un point sur deux. */
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, c: Int, dotted: Boolean = false) {
        // Environ un point par pixel du tour.
        val n = max(8, ((rx + ry) * 3.2f).toInt())
        for (i in 0 until n) {
            if (dotted && i and 1 == 1) continue
            val a = i * 6.2831855f / n
            px((cx + cos(a) * rx).roundToInt(), (cy + sin(a) * ry).roundToInt(), c)
        }
    }

    fun ring(cx: Float, cy: Float, r: Float, c: Int, dotted: Boolean = false) {
        val n = max(8, (r * 6.3f).toInt())
        for (i in 0 until n) {
            if (dotted && i % 2 == 1) continue
            val a = i * 6.2831855f / n
            px((cx + cos(a) * r).roundToInt(), (cy + sin(a) * r).roundToInt(), c)
        }
    }

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
        var x = x0; var y = y0
        val dx = abs(x1 - x0); val dy = -abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
        var err = dx + dy
        while (true) {
            px(x, y, c)
            if (x == x1 && y == y1) break
            val e2 = 2 * err
            if (e2 >= dy) { err += dy; x += sx }
            if (e2 <= dx) { err += dx; y += sy }
        }
    }

    /**
     * Une explosion en pixels : un disque qui gonfle en passant du blanc au rouge, puis se creuse
     * depuis un bord. [t] va de 0 à 1.
     */
    fun explosion(x: Float, y: Float, radius: Float, t: Float) {
        val r = radius * (.35f + .65f * sqrt(t.coerceIn(0f, 1f)))
        val color = when { t < .12f -> PxPal.WHITE; t < .3f -> PxPal.CREAM; t < .48f -> PxPal.YELLOW
            t < .66f -> PxPal.ORANGE; t < .82f -> PxPal.FLAME; else -> PxPal.MAROON }
        val core = when { t < .12f -> PxPal.WHITE; t < .3f -> PxPal.WHITE; t < .6f -> PxPal.CREAM; else -> color }
        // Le trou part d'en bas à droite et mange le disque : la fumée qui se dissipe.
        val k = ((t - .4f) / .6f).coerceIn(0f, 1f)
        val hole = if (t > .4f) r * (.15f + 1.1f * k) else 0f
        val hx = r * .35f * (1 - k); val hy = r * .35f * (1 - k)
        val ix = x.roundToInt(); val iy = y.roundToInt(); val ir = r.toInt() + 1
        for (dy in -ir..ir) for (dx in -ir..ir) {
            val d2 = dx * dx + dy * dy
            if (d2 > r * r) continue
            if (hole > 0f && (dx - hx) * (dx - hx) + (dy - hy) * (dy - hy) < hole * hole) continue
            val inner = (dx + r * .12f) * (dx + r * .12f) + (dy + r * .12f) * (dy + r * .12f) < r * r * .3f
            px(ix + dx, iy + dy, if (inner) core else color)
        }
    }

    // ── Texte ─────────────────────────────────────────────────────────────────────────────────

    /** Écrit en capitales, à l'échelle voulue. [align] : 0 gauche, 1 centré sur [x], 2 droite. */
    fun text(font: PxFont, s: String, x: Int, y: Int, c: Int, align: Int = 0, scale: Int = 1, shadow: Int = 0) {
        val str = font.prepare(s)
        var cx = when (align) { 1 -> x - font.width(str) * scale / 2; 2 -> x - font.width(str) * scale; else -> x }
        for (ch in str) {
            val g = font.glyph(ch)
            if (shadow != 0) glyph(g, cx + scale, y + scale, shadow, scale)
            glyph(g, cx, y, c, scale)
            cx += (g.w + 1) * scale
        }
    }

    /** Un nombre sur [digits] chiffres, sans fabriquer de texte : pour ce qui se redessine à chaque image. */
    fun number(font: PxFont, value: Int, digits: Int, x: Int, y: Int, c: Int, shadow: Int = 0) {
        var div = 1; repeat(digits - 1) { div *= 10 }
        var cx = x
        for (i in 0 until digits) {
            val g = font.digit((value / div) % 10)
            if (shadow != 0) glyph(g, cx + 1, y + 1, shadow, 1)
            glyph(g, cx, y, c, 1)
            cx += g.w + 1; div /= 10
        }
    }

    private fun glyph(g: PxFont.Glyph, x: Int, y: Int, c: Int, scale: Int) {
        for (gy in 0 until g.h) for (gx in 0 until g.w) {
            if (!g.bits[gy * g.w + gx]) continue
            if (scale == 1) px(x + gx, y + gy + g.dy, c) else rect(x + gx * scale, y + (gy + g.dy) * scale, scale, scale, c)
        }
    }

    /** Texte sur plusieurs lignes, coupé aux espaces ; rend la hauteur occupée. */
    fun paragraph(font: PxFont, s: String, x: Int, y: Int, width: Int, c: Int, align: Int = 0, shadow: Int = 0): Int {
        var yy = y
        for (line in font.wrap(s, width)) {
            text(font, line, if (align == 1) x + width / 2 else x, yy, c, align, 1, shadow)
            yy += PxFont.LINE
        }
        return yy - y
    }

    companion object {
        const val MAX_H = 800
        /** La marque d'une teinte dans l'octet du haut de [blit] (flash) : une couleur opaque y met 255. */
        private const val TINT = 1
        /** Une teinte pour [blit] : le dessin garde ses détails, passés dans la couleur [rgb] (ses plus clairs). */
        fun tint(rgb: Int): Int = (rgb and 0xFFFFFF) or (TINT shl 24)
        /** Le plus de lumières à la fois ([lamp]). */
        const val LAMPS = 16
        /** La pleine lumière, pour [light] et [lightAfter]. */
        private const val FULL = 0xFFFFFF
    }
}
