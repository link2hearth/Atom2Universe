package com.Atom2Universe.app.games.survivor

import com.Atom2Universe.app.games.spacefight.SfFont
import com.Atom2Universe.app.games.spacefight.SfScreen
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
        val font by lazy { SfFont(File("src/main/assets/spacefight/font.txt").readText()) }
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

        /** Joue une partie comme le jeu la compte : éclats, bonus de la boucle, rang ouvert, arme offerte, puis achats. */
        fun session(p: SvProgress, loop: Int, rank: Int, seed: Int): SvWorld {
            p.weapon = bestWeapon(p, loop)
            val w = play(loop, rank, p, seed = seed)
            p.shards += w.shardsGot
            val cleared = w.status == SvWorld.Status.CLEARED
            if (cleared && rank == p.ranks[loop]) {
                p.ranks[loop]++
                if (rank == 0 && loop + 1 < SvWeapon.ALL.size && !p.owns(loop + 1)) p.weaponLevel[loop + 1] = 1
            }
            p.addBonus(loop, SvBonus.points(w.time, cleared, rank))
            // Les éclats vont à l'arme qui servira à la prochaine boucle à vaincre.
            // (celle que cette boucle craint, dès qu'on l'a : c'est ce que montre l'étoile de l'accueil).
            val front = SvThemes.of(p.open - 1)
            val target = SvWeapon.ALL.firstOrNull { it.element == front.weak && p.owns(it.index) }?.index ?: bestWeapon(p, p.open - 1)
            while (p.shards >= SvWeapon.cost(p.weaponLevel[target])) { p.shards -= SvWeapon.cost(p.weaponLevel[target]); p.weaponLevel[target]++ }
            return w
        }
    }

    @Test fun everySpeciesHasItsLook() {
        for (theme in SvThemes.ALL) for (kind in theme.kinds) assertTrue("${theme.id} : espèce « ${kind.look} » absente du bestiaire", art.has(kind.look))
        for (theme in SvThemes.ALL) assertTrue("${theme.id} : pas de décor", art.props(theme).size >= 3)
        assertEquals(SvThemes.COUNT, SvBonus.entries.size)
    }

    @Test fun everyAnimationDraws() {
        val s = SfScreen(200, 200)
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
        for (track in 0 until SvChip.TRACKS) {
            chip.music(-1); repeat(300) { chip.render(block, block.size) }
            chip.music(track)
            var peak = 0
            repeat(1500) { chip.render(block, block.size); for (v in block) peak = maxOf(peak, kotlin.math.abs(v.toInt())) }
            chip.music(track)
            repeat(400) { if (it % 10 == 0) { chip.sfx(SvSfx.SHOT); chip.sfx(SvSfx.KILL_BIG); chip.sfx(SvSfx.SPECIAL) }; chip.render(block, block.size); for (v in block) peak = maxOf(peak, kotlin.math.abs(v.toInt())) }
            assertTrue("Piste $track sature", peak <= 30000)
            assertTrue("Piste $track muette", peak > 2000)
        }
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

    /** Chaque arme fait son travail, et celle que la boucle ignore ne sert à rien. */
    @Test fun everyWeaponWorksAndImmunityBites() {
        for (wp in SvWeapon.ALL) {
            val p = SvProgress().also { it.weapon = wp.index; it.weaponLevel[wp.index] = 8; it.bonus[0] = 6 }
            val w = play(0, 0, p)
            println("Boucle 1, ${wp.element} niveau 8 : ${w.status} à ${w.time.toInt()} s, ${w.kills} ennemis, ${w.shardsGot} éclats")
            assertTrue("${wp.element} ne tue presque rien", w.kills > 150)
        }
        val p = SvProgress().also { it.weaponLevel[0] = 12; it.bonus[0] = 10 }
        val blocked = play(1, 0, p)
        println("Boucle 2 au blaster (ignoré) : ${blocked.status} à ${blocked.time.toInt()} s, ${blocked.kills} ennemis")
        assertTrue("Une arme ignorée ne doit pas suffire", blocked.status != SvWorld.Status.CLEARED)
    }

    /**
     * La carrière d'un joueur, pour régler : il s'attaque toujours à la boucle la plus avancée ; après trois
     * échecs de suite, il retourne entraîner un bonus là où c'est le plus payant, en montant les rangs.
     */
    @Test fun career() {
        val p = SvProgress()
        var runs = 0; var fails = 0
        val log = StringBuilder()
        while (runs < 150 && p.ranks[SvThemes.COUNT - 1] == 0) {
            val front = p.open - 1
            var loop = front; var rank = 0
            if (fails >= 3) {
                // L'entraînement : le rang le plus haut déjà vaincu de la boucle dont le bonus est le plus bas.
                loop = (0 until front).minByOrNull { p.bonus[it] } ?: front
                rank = if (loop == front) 0 else p.ranks[loop]
                fails = 0
            }
            val was = p.open
            val w = session(p, loop, rank, 500 + runs); runs++
            if (loop == front && rank == 0) { if (w.status == SvWorld.Status.CLEARED) fails = 0 else fails++ }
            if (p.open > was) log.append("Boucle ${front + 1} vaincue à la partie $runs ; armes ${p.weaponLevel.joinToString("/")} ; bonus ${p.bonus.joinToString("/")} ; rangs ${p.ranks.joinToString("/")}\n")
        }
        print(log)
        println("Après $runs parties : ${p.open} boucles ouvertes, armes ${p.weaponLevel.joinToString("/")}, bonus ${p.bonus.joinToString("/")}, rangs ${p.ranks.joinToString("/")}")
        assertTrue("La carrière doit avancer", p.open >= 3)
    }
}
