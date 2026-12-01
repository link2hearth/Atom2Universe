package com.Atom2Universe.app.games.pixel

import org.junit.Assert.assertArrayEquals
import org.junit.Test
import kotlin.random.Random

/**
 * La lumière accélérée (sans division ni appel par pixel) rend exactement la même image que le calcul d'origine,
 * gardé ici tel quel comme référence.
 */
class PxLightTest {
    @Test
    fun sameImageAsReference() {
        val rnd = Random(7)
        repeat(40) { case ->
            val w = 40 + rnd.nextInt(200); val h = 20 + rnd.nextInt(120)
            val pixels = IntArray(w * h) { if (rnd.nextInt(6) == 0) 0 else (0xFF shl 24) or rnd.nextInt(0x1000000) }
            val depth = ByteArray(w * h) { rnd.nextInt(256).toByte() }
            val n = rnd.nextInt(PxLight.MAX + 1)
            val src = Array(n) {
                val r = 1 + rnd.nextInt(if (case % 5 == 0) 3000 else 400)
                intArrayOf(rnd.nextInt(-50, w + 50), rnd.nextInt(-50, h + 50), r, rnd.nextInt(0x1000000),
                    if (rnd.nextBoolean()) -1 else rnd.nextInt(256), 1 + rnd.nextInt(r + 40), if (rnd.nextBoolean()) 1 else 0)
            }
            val amb = FloatArray(6) { .2f + rnd.nextFloat() }
            val horizon = 1 + rnd.nextInt(h)
            val boost = if (rnd.nextBoolean()) 0f else rnd.nextFloat()
            val dz = 1 + rnd.nextInt(3)
            val useDepth = rnd.nextBoolean()

            val light = PxLight()
            light.boost = boost
            for (s in src) light.add(s[0], s[1], s[2], s[3], s[4], s[5], s[6] == 1)
            light.ambient(amb[0], amb[1], amb[2], amb[3], amb[4], amb[5], horizon)
            val screen = PxScreen(w, h, h)
            pixels.copyInto(screen.buf)
            light.apply(screen, w, h, null, if (useDepth) depth else null, 255, dz, 200)

            val expected = pixels.copyOf()
            reference(expected, w, h, src, amb, horizon, boost, if (useDepth) depth else null, dz, 200)
            assertArrayEquals("cas $case", expected, screen.buf.copyOf(w * h))
        }
    }

    /** Le calcul d'origine de [PxLight.apply], sans palette ni trame. */
    private fun reference(buf: IntArray, w: Int, h: Int, src: Array<IntArray>, amb: FloatArray, horizonIn: Int, boost: Float,
                          depth: ByteArray?, dzScale: Int, emissive: Int) {
        val count = src.size
        val sx = IntArray(count) { src[it][0] }; val sy = IntArray(count) { src[it][1] }; val sr = IntArray(count) { src[it][2] }
        val sd = IntArray(count) { src[it][4] }
        val sq = IntArray(count) { val s = src[it]; if (s[6] == 1) s[5].coerceAtLeast(1) else s[5].coerceIn(1, s[2]) }
        val horizon = horizonIn.coerceAtLeast(1)
        val top = 256 + (boost * 256f).toInt()
        val tr = IntArray(count); val tg = IntArray(count); val tb = IntArray(count)
        for (k in 0 until count) {
            val col = src[k][3]
            tr[k] = top * (col shr 16 and 255) / 255; tg[k] = top * (col shr 8 and 255) / 255; tb[k] = top * (col and 255) / 255
        }
        val row = IntArray(count)
        for (y in 0 until h) {
            val t = (y.toFloat() / horizon).coerceAtMost(1f)
            val r = ((amb[0] + (amb[3] - amb[0]) * t) * 256f).toInt()
            val g = ((amb[1] + (amb[4] - amb[1]) * t) * 256f).toInt()
            val b = ((amb[2] + (amb[5] - amb[2]) * t) * 256f).toInt()
            var from = w; var to = -1; var n = 0
            for (k in 0 until count) {
                val dy = y - sy[k]
                if (dy < -sr[k] || dy > sr[k]) continue
                row[n++] = k
                if (sx[k] - sr[k] < from) from = sx[k] - sr[k]
                if (sx[k] + sr[k] > to) to = sx[k] + sr[k]
            }
            val plain = r >= 256 && g >= 256 && b >= 256
            if (plain && n == 0) continue
            var i = y * w - 1
            for (x in 0 until w) {
                i++
                val c = buf[i]
                if (c == 0) continue
                val inside = x in from..to
                if (plain && !inside) continue
                var pr = r; var pg = g; var pb = b
                val dp = if (depth == null) 255 else depth[i].toInt() and 255
                if (dp >= emissive && PxLight.emits(c)) { if (pr < 256) pr = 256; if (pg < 256) pg = 256; if (pb < 256) pb = 256 }
                if (inside) for (m in 0 until n) {
                    val k = row[m]
                    val rad = sr[k]
                    val dx = x - sx[k]
                    if (dx >= rad || dx <= -rad) continue
                    val dz = if (sd[k] < 0) 0 else if (sq[k] == rad) (dp - sd[k]) * dzScale else (dp - sd[k]) * dzScale * rad / sq[k]
                    if (dz >= rad || dz <= -rad) continue
                    val f = PxLight.glow(dx, y - sy[k], dz, rad)
                    if (f == 0) continue
                    if (tr[k] > pr) pr += (tr[k] - pr) * f shr 8
                    if (tg[k] > pg) pg += (tg[k] - pg) * f shr 8
                    if (tb[k] > pb) pb += (tb[k] - pb) * f shr 8
                }
                val lr = minOf(255, (c shr 16 and 255) * pr shr 8)
                val lg = minOf(255, (c shr 8 and 255) * pg shr 8)
                val lb = minOf(255, (c and 255) * pb shr 8)
                buf[i] = (0xFF shl 24) or (lr shl 16) or (lg shl 8) or lb
            }
        }
    }
}
