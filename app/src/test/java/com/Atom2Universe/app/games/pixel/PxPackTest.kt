package com.Atom2Universe.app.games.pixel

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Les dessins en couleurs numérotées ([PxSprite.indexed]) doivent donner exactement les pixels de l'ancienne lecture
 * en couleurs dépliées, pour toutes les planches de `assets/pixel`, leurs variantes, leurs miroirs et leurs zones.
 */
class PxPackTest {
    private val root = File("src/main/assets/pixel")

    /** Une planche au format de [PxPack] (et non de [PxSheet]) : un `@` suivi d'une ligne de palette `~`. */
    private fun isPack(text: String): Boolean {
        val at = if (text.startsWith("@")) 0 else text.indexOf("\n@").let { if (it < 0) return false else it + 1 }
        val next = text.indexOf('\n', at)
        return next > 0 && text.startsWith("~", next + 1)
    }

    /** L'ancienne lecture, en couleurs ARGB, gardée ici comme référence. */
    private fun reference(source: String, name: String, recolor: ((Int) -> Int)? = null): Array<IntArray> {
        val at = if (source.startsWith("@$name ")) 0 else source.indexOf("\n@$name ") + 1
        var end = source.indexOf('\n', at)
        val head = source.substring(at, end).trim().split(' ')
        val count = head[1].toInt(); val w = head[2].toInt(); val h = head[3].toInt()
        var pos = end + 1
        end = source.indexOf('\n', pos).let { if (it < 0) source.length else it }
        // « ~~ » : deux lettres par pixel ; la table est indexée par le rang de la couleur.
        val pairs = source.startsWith("~~", pos)
        val n = PxPack.ALPHABET.length
        val table = IntArray(n * n)
        var k = 0
        for (hex in source.substring(pos + (if (pairs) 2 else 1), end).trim().split(' ')) {
            if (hex.isEmpty()) continue
            var c = hex.toInt(16) or (0xFF shl 24)
            if (recolor != null) c = recolor(c)
            table[k++] = c
        }
        pos = end + 1
        return Array(count) {
            val px = IntArray(w * h)
            for (y in 0 until h) {
                var o = y * w; var run = 0
                while (pos < source.length) {
                    val ch = source[pos++]
                    if (ch == '\n') break
                    if (ch == '\r') continue
                    if (ch in '0'..'9') { run = run * 10 + (ch - '0'); continue }
                    val run1 = if (run == 0) 1 else run
                    run = 0
                    if (ch != '.') {
                        val rank = if (pairs) PxPack.ALPHABET.indexOf(ch) * PxPack.ALPHABET.length + PxPack.ALPHABET.indexOf(source[pos++])
                        else PxPack.ALPHABET.indexOf(ch)
                        java.util.Arrays.fill(px, o, o + run1, table[rank])
                    }
                    o += run1
                }
            }
            px
        }
    }

    private fun names(text: String) = Regex("(?m)^@(\\S+) ").findAll(text).map { it.groupValues[1] }.toList()

    @Test
    fun memesPixelsQueLaLectureDepliee() {
        val tint: (Int) -> Int = { PxColor.hsv(it) { t -> t[0] += .3f } }
        var drawings = 0
        root.walk().filter { it.extension == "txt" }.forEach { file ->
            val text = file.readText()
            if (!isPack(text)) return@forEach
            val pack = PxPack(file.readBytes())
            for (name in names(text)) {
                val ref = reference(text, name)
                val anim = pack.anim(name)
                for (i in ref.indices) {
                    val f = anim.frames[i]
                    assertTrue("${file.name} $name : couleurs numérotées", f.codes != null)
                    val mirror = anim.flipped().frames[i]
                    assertArrayEquals("${file.name} $name image $i", ref[i], f.px)
                    val flip = IntArray(ref[i].size) { p -> ref[i][(p / f.w) * f.w + f.w - 1 - p % f.w] }
                    assertArrayEquals("${file.name} $name miroir $i", flip, mirror.px)
                }
                val tinted = reference(text, name, tint)
                val variant = pack.anim(name, "teinte", tint)
                for (i in tinted.indices) assertArrayEquals("${file.name} $name teinte $i", tinted[i], variant.frames[i].px)
                drawings++
            }
        }
        assertTrue(drawings > 1000)
    }

    @Test
    fun zonesIdentiques() {
        val paint: (Int, Int) -> Int = { zone, c -> if (zone == 0) c else PxColor.hsv(c) { t -> t[0] += zone * .07f } }
        var checked = 0
        root.walk().filter { it.name.endsWith("_zones.txt") }.forEach { zf ->
            val base = File(zf.parentFile, zf.name.removeSuffix("_zones.txt") + ".txt")
            val text = if (base.exists()) base.readText() + "\n" + zf.readText() else zf.readText()
            if (!isPack(text)) return@forEach
            val pack = PxPack(text)
            for (zname in names(zf.readText()).filter { it.endsWith("_zones") }) {
                val name = zname.removeSuffix("_zones")
                if (!pack.has(name)) continue
                val raw = reference(text, name); val zones = reference(text, zname)
                val got = pack.zoned(name, "essai", paint)
                for (i in raw.indices) {
                    val want = IntArray(raw[i].size) { p -> if (raw[i][p] == 0) 0 else paint(zones[i][p] and 0xFFFFFF, raw[i][p]) }
                    assertArrayEquals("$name zones $i", want, got.frames[i].px)
                }
                checked++
            }
        }
        assertTrue(checked > 0)
    }

    @Test
    fun blitIdentique() {
        val text = File(root, "personnages/chevalier.txt").readText()
        val pack = PxPack(text)
        for (name in names(text).take(6)) {
            val s = pack.anim(name).frames[0]
            val plain = PxSprite(s.w, s.h, reference(text, name)[0])
            for (mode in 0 until 4) {
                val a = PxScreen(64, 64); val b = PxScreen(64, 64)
                for (scr in listOf(a, b)) {
                    scr.clear(0xFF112233.toInt())
                    if (mode == 3) { scr.light = 0x806040; scr.lamp(20, 20, 15) }
                }
                val flash = if (mode == 1) PxPal.WHITE else 0
                a.blit(s, -3, 5, flash, flipX = mode == 2); b.blit(plain, -3, 5, flash, flipX = mode == 2)
                assertArrayEquals("$name mode $mode", b.buf, a.buf)
                assertTrue(s.codes != null)
            }
        }
    }
}
