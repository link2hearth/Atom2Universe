package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Un joueur automatique, qui joue comme on joue à ce genre de jeu : il tourne dans l'arène en traînant
 * la meute derrière lui, s'écarte de ce qui approche, ramasse ce qui traîne, rue quand on le touche presque.
 */
class SvBot(private val period: Float = 0f) {
    private var wait = 0f; private var mx = 0f; private var my = 0f
    private var turn = 1f; private var flipWait = 0f

    fun act(w: SvWorld, dt: Float) {
        wait -= dt; flipWait -= dt
        if (wait <= 0f) { wait = period; decide(w) }
        w.moveX = mx; w.moveY = my; w.stickAim = false
    }

    private fun decide(w: SvWorld) {
        var fx = 0f; var fy = 0f; var crowd = 0; var closest = 1e9f
        for (f in w.foes) {
            if (f.dead) continue
            val dx = w.px - f.x; val dy = w.py - f.y; val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(.1f)
            val gap = dist - f.body.radius
            if (gap < 120f) { val k = (if (f.windup > 0f || f.boss) 3f else 1f) / (max(gap, 4f) * max(gap, 4f)); fx += dx / dist * k; fy += dy / dist * k }
            if (gap < 70f) crowd++
            if (gap < closest) closest = gap
        }
        for (o in w.orbs) {
            val dx = w.px - o.x; val dy = w.py - o.y; val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(.1f)
            if (dist < 60f) { val k = 3f / (dist * dist); fx += dx / dist * k; fy += dy / dist * k }
            if (dist < closest) closest = dist
        }
        // Le tour de piste : le long d'un cercle, à mi-chemin du centre et des murs.
        val r = sqrt(w.px * w.px + w.py * w.py).coerceAtLeast(1f)
        val tx = -w.py / r * turn; val ty = w.px / r * turn
        // Si la meute barre la route, demi-tour.
        if (fx * tx + fy * ty < -.004f && flipWait <= 0f) { turn = -turn; flipWait = 1.2f }
        val pull = (RING - r) / RING
        fx += (tx + w.px / r * pull * 1.5f) * .0035f; fy += (ty + w.py / r * pull * 1.5f) * .0035f
        if (closest > 40f) {
            var best = 110f * 110f; var bx = 0f; var by = 0f
            for (p in w.picks) { val dx = p.x - w.px; val dy = p.y - w.py; val d = dx * dx + dy * dy; if (d < best) { best = d; bx = dx; by = dy } }
            if (bx != 0f || by != 0f) { val d = sqrt(best).coerceAtLeast(.1f); fx += bx / d * .003f; fy += by / d * .003f }
        }
        // Les murs repoussent aussi : un coin est un piège.
        val a = SvWorld.ARENA
        fun wall(gap: Float) = 2f / (max(gap, 4f) * max(gap, 4f))
        fx += wall(w.px + a) - wall(a - w.px); fy += wall(w.py + a) - wall(a - w.py)
        val m = sqrt(fx * fx + fy * fy)
        if (m > 1e-6f) { mx = fx / m; my = fy / m } else { mx = 0f; my = 0f }
        if (closest < 9f && w.dashWait <= 0f) w.dashAsked = true
        if (w.charge >= 1f && crowd >= 6) w.specialAsked = true
    }

    private companion object { const val RING = 170f }
}

/** Garde-fous de Survivor : bestiaire et textes complets, animations sans faute, progression qui tient debout. */
class SurvivorTest {

    companion object {
        val art by lazy { SvArt.load { File("src/main/assets/$it").readText() } }
        val font by lazy { PxFont(File("src/main/assets/" + PxFont.ASSET).readText()) }
        val out = object : SvOut {
            override fun sfx(s: SvSfx) {}
            override fun text(t: SvText, vararg args: Any) = t.name + args.joinToString(" ", " ")
        }

        fun play(loop: Int, rank: Int, p: SvProgress, period: Float = .2f, seed: Int = 1): SvWorld {
            val w = SvWorld(art, font, out, loop, rank, SvStats(p), seed, 360, 600)
            val bot = SvBot(period)
            val dt = 1f / 60f
            while (w.status == SvWorld.Status.PLAYING) { bot.act(w, dt); w.step(dt) }
            return w
        }

        /** L'arme à emporter dans une boucle : celle qu'elle craint si on l'a, sinon la meilleure qu'elle n'ignore pas. */
        fun bestWeapon(p: SvProgress, loop: Int): Int {
            val theme = SvThemes.of(loop)
            return SvWeapon.ALL.filter { p.owns(it.index) && it.element !in theme.immune }
                .maxByOrNull { it.power(p.weaponLevel[it.index]) * theme.factor(it.element) }?.index ?: 0
        }

        /**
         * Joue une partie comme le jeu la compte : éclats, bonus de la boucle, rang ouvert, arme offerte, puis achats.
         * [only] : le joueur ne jure que par cette arme (toute la partie avec la même) ; -1 : il prend celle que la boucle craint.
         */
        fun session(p: SvProgress, loop: Int, rank: Int, seed: Int, only: Int = -1): SvWorld {
            p.weapon = if (only >= 0) only else bestWeapon(p, loop)
            val w = play(loop, rank, p, seed = seed)
            p.shards += w.shardsGot
            val cleared = w.status == SvWorld.Status.CLEARED
            if (cleared && rank == p.ranks[loop]) {
                p.ranks[loop]++
                if (rank == 0 && loop + 1 < SvWeapon.ALL.size && !p.owns(loop + 1)) p.weaponLevel[loop + 1] = 1
            }
            p.addBonus(loop, SvBonus.points(w.time, cleared, rank))
            // Les éclats vont à l'arme qui servira à la prochaine boucle à vaincre
            // (celle que cette boucle craint, dès qu'on l'a : c'est ce que montre l'étoile de l'accueil).
            val front = SvThemes.of(p.open - 1)
            val target = if (only >= 0) only else SvWeapon.ALL.firstOrNull { it.element == front.weak && p.owns(it.index) }?.index ?: bestWeapon(p, p.open - 1)
            while (p.shards >= SvWeapon.cost(p.weaponLevel[target])) { p.shards -= SvWeapon.cost(p.weaponLevel[target]); p.weaponLevel[target]++ }
            return w
        }

        /**
         * La carrière d'un joueur : il s'attaque toujours à la boucle la plus avancée ; après trois échecs de suite,
         * il retourne entraîner son bonus le plus bas, au rang le plus haut ouvert. Rend le journal des boucles vaincues.
         */
        fun career(only: Int, limit: Int): Pair<SvProgress, String> {
            val p = SvProgress()
            var runs = 0; var fails = 0
            val log = StringBuilder()
            while (runs < limit && p.ranks[SvThemes.COUNT - 1] == 0) {
                val front = p.open - 1
                var loop = front; var rank = 0
                if (fails >= 3) {
                    loop = (0 until front).minByOrNull { p.bonus[it] } ?: front
                    rank = if (loop == front) 0 else p.ranks[loop]
                    fails = 0
                }
                val was = p.ranks[front]
                val w = session(p, loop, rank, 500 + runs, only); runs++
                if (loop == front && rank == 0) { if (w.status == SvWorld.Status.CLEARED) fails = 0 else fails++ }
                if (p.ranks[front] > was && loop == front) log.append("  boucle ${front + 1} vaincue à la partie $runs ; armes ${p.weaponLevel.joinToString("/")} ; bonus ${p.bonus.joinToString("/")} ; rangs ${p.ranks.joinToString("/")}\n")
            }
            log.append("  après $runs parties : ${p.ranks.count { it > 0 }} boucles vaincues, armes ${p.weaponLevel.joinToString("/")}, bonus ${p.bonus.joinToString("/")}, rangs ${p.ranks.joinToString("/")}\n")
            return p to log.toString()
        }
    }

    @Test fun everySpeciesHasItsLook() {
        for (theme in SvThemes.ALL) for (kind in theme.kinds) assertTrue("${theme.id} : espèce « ${kind.look} » absente du bestiaire", art.has(kind.look))
        for (theme in SvThemes.ALL) assertTrue("${theme.id} : pas de décor", art.props(theme).size >= 3)
        assertEquals(SvThemes.COUNT, SvBonus.entries.size)
    }

    @Test fun everyAnimationDraws() {
        val s = PxScreen(200, 200)
        val pen = SvPen(); val pose = SvPose()
        for (theme in SvThemes.ALL) for (kind in theme.kinds) for (scale in 1..2) {
            val body = art.body(kind.look, scale)
            for (step in 0 until 240) {
                pose.t = step * .05f; pose.stride = step * 1.7f; pose.seed = step * 31
                pose.windup = if (step % 40 < 20) (step % 20) / 19f else 0f
                pose.strike = if (step % 40 >= 20) 1f - (step % 20) / 19f else 0f
                pose.hurt = if (step % 7 == 0) 1f else 0f
                pose.hp = 1f - step / 240f; pose.mode = step / 60
                pose.aimX = if (step % 3 == 0) -1f else 1f; pose.aimY = (step % 5 - 2) / 2f
                pen.reset(); body.look.anim(pen, pose)
                pen.paint(s, body, 100f, 100f, step % 2 == 0, 0)
            }
            assertTrue("${kind.look} : trop large", body.sprites.maxOf { it.w } <= 96 * scale)
        }
    }

    @Test fun everyTextExistsInBothLanguages() {
        val key = Regex("<string name=\"(sv_[a-z0-9_]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        val en = key.findAll(File("src/main/res/values/strings_survivor.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val fr = key.findAll(File("src/main/res/values-fr/strings_survivor.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val arg = Regex("%\\d\\$")
        for (t in SvText.entries) {
            val name = "sv_" + t.name.lowercase()
            assertTrue("$name manque en anglais", name in en); assertTrue("$name manque en français", name in fr)
            assertEquals("$name : arguments différents", arg.findAll(en.getValue(name)).map { it.value }.toSet(), arg.findAll(fr.getValue(name)).map { it.value }.toSet())
            for (text in listOf(en.getValue(name), fr.getValue(name))) for (c in font.prepare(text.replace("\\'", "'").replace(Regex("%\\d\\$,?0?\\d?d"), "0").replace("%%", "%")))
                assertTrue("$name : caractère « $c » absent de la police", font.has(c))
        }
        assertEquals(SvText.entries.size, en.size); assertEquals(SvText.entries.size, fr.size)
    }

    @Test fun musicNeverClips() {
        val chip = SvChip(48000)
        val block = ShortArray(480)
        for (track in 0 until SvChip.TRACKS) for (level in 0..3) {
            chip.music(-1); repeat(300) { chip.render(block, block.size) }
            chip.intensity(level); chip.music(track)
            var peak = 0; var sum = 0.0
            val blocks = 48000 * 120 / block.size
            repeat(blocks) { chip.render(block, block.size); for (v in block) { peak = maxOf(peak, kotlin.math.abs(v.toInt())); sum += v.toDouble() * v } }
            println("Piste $track intensité $level : crête ${peak * 100 / 30000} %, niveau moyen ${(Math.sqrt(sum / (blocks * 480.0)) * 100 / 30000).toInt()} %")
            assertTrue("Piste $track intensité $level : la musique seule passe dans le limiteur", peak <= 30000 * 85 / 100)
            chip.music(track)
            repeat(400) { if (it % 10 == 0) { chip.sfx(SvSfx.SHOT); chip.sfx(SvSfx.KILL_BIG); chip.sfx(SvSfx.SPECIAL) }; chip.render(block, block.size); for (v in block) peak = maxOf(peak, kotlin.math.abs(v.toInt())) }
            assertTrue("Piste $track sature", peak <= 30000)
            assertTrue("Piste $track muette", peak > 2000)
        }
    }

    /** La musique suit la partie : chaque boucle tenue plus d'une minute et demie a ses moments calmes et ses moments chargés. */
    @Test fun musicFollowsTheFight() {
        val p = SvProgress()
        var long = 0
        for (loop in 0 until SvThemes.ALL.size) {
            val w = SvWorld(art, font, out, loop, 0, SvStats(p), 3, 360, 600)
            val bot = SvBot(.2f); val dt = 1f / 60f
            val time = FloatArray(4)
            while (w.status == SvWorld.Status.PLAYING) { bot.act(w, dt); w.step(dt); time[w.musicLevel] += dt }
            val total = time.sum()
            println("Boucle ${loop + 1} (${w.time.toInt()} s) : " + time.indices.joinToString("  ") { "$it : ${(time[it] * 100 / total).toInt()} %" })
            if (w.time < 90f) continue
            long++
            assertTrue("Boucle ${loop + 1} toujours chargée", time[0] + time[1] > total * .1f)
            assertTrue("Boucle ${loop + 1} toujours calme", time[2] + time[3] > total * .1f)
        }
        assertTrue("$long boucles tenues plus d'une minute et demie", long >= 3)
    }

    /** Le cœur du jeu : neuf, on ne tient pas cinq minutes ; quelques parties plus tard, si. */
    @Test fun firstLoopIsTooHardThenBeatable() {
        val fresh = (1..8).map { play(0, 0, SvProgress(), seed = it) }
        for (w in fresh) println("Boucle 1, joueur neuf : ${w.status} à ${w.time.toInt()} s, ${w.kills} ennemis, ${w.shardsGot} éclats, touché ${w.hits} fois")
        assertTrue("Un joueur neuf ne doit pas finir la première boucle", fresh.none { it.status == SvWorld.Status.CLEARED })
        assertTrue("Un joueur neuf doit tenir plus de trois quarts de minute", fresh.all { it.time > 45f })
        val p = SvProgress()
        var runs = 0
        while (p.ranks[0] == 0 && runs < 30) {
            val w = session(p, 0, 0, 100 + runs); runs++
            println("  partie $runs : ${w.status} à ${w.time.toInt()} s, ${w.shardsGot} éclats, blaster niveau ${p.weaponLevel[0]}, vitalité ${p.bonus[0]}")
        }
        println("Première boucle vaincue en $runs parties")
        assertTrue("La première boucle doit se finir en moins de 30 parties", p.ranks[0] > 0)
        assertTrue("La première boucle ne doit pas tomber avant la quatrième partie", runs >= 4)
    }

    /** Chaque arme fait son travail dans la première boucle. */
    @Test fun everyWeaponWorks() {
        for (wp in SvWeapon.ALL) {
            val p = SvProgress().also { it.weapon = wp.index; it.weaponLevel[wp.index] = 8; it.bonus[0] = 6 }
            val w = play(0, 0, p)
            println("Boucle 1, ${wp.element} niveau 8 : ${w.status} à ${w.time.toInt()} s, ${w.kills} ennemis, ${w.shardsGot} éclats")
            assertTrue("${wp.element} ne tue presque rien", w.kills > 150)
        }
    }

    /** Diagnostic : ce qu'il faut pour finir les boucles 4, 5 et 6, et ce qui tue le héros. */
    @Test fun wall() {
        fun who(w: SvWorld) = (SvAi.entries.map { it.name } + "TIRS").zip(w.hurtBy.toList()).filter { it.second > 0f }
            .sortedByDescending { it.second }.joinToString(" ") { "${it.first}=${it.second.toInt()}" }
        for (loop in 1..6) {
            val theme = SvThemes.of(loop)
            val weak = SvWeapon.ALL.first { it.element == theme.weak }.index
            for (level in listOf(10, 14, 18, 22)) for (bonus in listOf(4, 8)) {
                var time = 0f; var won = 0; var last: SvWorld? = null
                for (seed in 1..3) {
                    val p = SvProgress().also { it.weapon = weak; it.weaponLevel[weak] = level; for (i in 0 until loop) it.bonus[i] = bonus }
                    val w = play(loop, 0, p, seed = seed); time += w.time; if (w.status == SvWorld.Status.CLEARED) won++; last = w
                }
                println("${theme.id} arme forte niv $level, bonus $bonus : ${(time / 3).toInt()} s, $won/3 gagnées ; tué par ${who(last!!)}")
            }
        }
        // La même boucle avec les armes qu'elle n'ignore ni ne craint, au même niveau : celle qu'elle craint (2,5 fois plus forte) doit faire mieux.
        for (loop in 1..6) for (wp in SvWeapon.ALL) {
            val theme = SvThemes.of(loop)
            if (wp.element in theme.immune) continue
            var time = 0f; var won = 0
            for (seed in 1..3) {
                val p = SvProgress().also { it.weapon = wp.index; it.weaponLevel[wp.index] = 18; for (i in 0 until loop) it.bonus[i] = 6 }
                val w = play(loop, 0, p, seed = seed); time += w.time; if (w.status == SvWorld.Status.CLEARED) won++
            }
            println("${theme.id} avec ${wp.element}${if (wp.element == theme.weak) " (crainte)" else ""} niv 18 : ${(time / 3).toInt()} s, $won/3")
        }
    }

    /** La carrière, pour régler : avec l'arme que chaque boucle craint, puis avec le seul blaster du début à la fin. */
    @Test fun careers() {
        val (smart, a) = career(-1, 150)
        println("Carrière en changeant d'arme :"); print(a)
        val (mono, b) = career(0, 150)
        println("Carrière au seul blaster :"); print(b)
        assertTrue("La carrière doit avancer", smart.open >= 4)
        assertTrue("On doit pouvoir tout jouer avec la même arme", mono.open >= 4)
    }
}
