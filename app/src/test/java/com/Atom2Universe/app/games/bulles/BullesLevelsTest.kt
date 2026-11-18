package com.Atom2Universe.app.games.bulles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Garde-fous des bulles : la géométrie du tir, l'éclatement et la chute, les niveaux faits main
 * joués par le robot (rapport dans `app/build/outputs/bulles/feasibility.txt`), et les niveaux
 * sans fin fabriqués (`generated.txt`, avec leur dessin).
 */
class BullesLevelsTest {

    @Test
    fun unTirDroitMonteAuPlafond() {
        val board = BullesBoard()
        val shot = board.trace(0f)
        assertNotNull(shot)
        assertEquals(0, shot!!.row)
        assertTrue("au milieu : colonne ${shot.col}", shot.col == 4 || shot.col == 5)
    }

    @Test
    fun unTirPencheRebonditEtResteDansLePlateau() {
        val board = BullesBoard()
        for (i in -40..40) {
            val shot = board.trace(i * BullesBoard.MAX_ANGLE / 40f)
            assertNotNull("angle $i", shot)
            assertTrue(board.valid(shot!!.row, shot.col))
            for (k in shot.points.indices step 2) {
                assertTrue("x hors plateau", shot.points[k] in 0.49f..BullesBoard.WIDTH - 0.49f)
            }
        }
        assertTrue("un tir très penché rebondit", board.trace(1.2f)!!.points.size > 6)
    }

    @Test
    fun troisDeLaMemeCouleurEclatentEtLeResteTombe() {
        val board = BullesBoard()
        board.load(listOf(
            "....aa....",
            "....b....",
            "....*.....",
        ))
        // Une troisième « a » à côté des deux autres : elles éclatent, « b » et le losange tombent.
        val result = board.place(0, 6, 0)
        assertEquals(3, result.popped.size)
        assertEquals(2, result.dropped.size)
        assertEquals(0, board.count())
    }

    @Test
    fun deuxNeSuffisentPas() {
        val board = BullesBoard()
        board.load(listOf("....a....."))
        val result = board.place(0, 5, 0)
        assertTrue(result.popped.isEmpty())
        assertEquals(2, board.count())
    }

    /** Combien de bulles tiennent au plafond, de proche en proche. */
    private fun held(board: BullesBoard): Int {
        val held = HashSet<Int>()
        val queue = ArrayDeque<Int>()
        for (c in 0 until board.width(0)) if (board[0, c] != BullesBoard.EMPTY) { held += c; queue += c }
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            board.neighbours(cell / BullesBoard.COLS, cell % BullesBoard.COLS) { r, c ->
                if (board[r, c] != BullesBoard.EMPTY && held.add(r * BullesBoard.COLS + c)) queue += r * BullesBoard.COLS + c
            }
        }
        return held.size
    }

    @Test
    fun enArcadeToutTientToujoursAuPlafond() {
        val game = BullesGame.arcade(7)
        repeat(150) {
            if (game.status != BullesStatus.PLAYING) return@repeat
            val move = BullesRobot.best(game)
            if (move.swap) game.swap()
            game.fire(move.angle)
            val board = game.board
            assertEquals("tir ${game.shots} : une bulle flotte", board.count(), held(board))
            assertTrue("case hors largeur dans une rangée étroite",
                (0 until BullesBoard.ROWS).all { r -> (board.width(r) until BullesBoard.COLS).all { board[r, it] == BullesBoard.EMPTY } })
        }
    }

    /** Ce qu'un dessin doit respecter, fait main ou fabriqué. */
    private fun problems(level: BullesLevel): List<String> {
        val name = "niveau ${level.number}"
        val out = ArrayList<String>()
        val board = try {
            BullesBoard().apply { load(level.rows) }
        } catch (e: IllegalArgumentException) {
            return listOf("$name : ${e.message}")
        }
        if (level.rows.size > BullesBoard.LIMIT - 3) out += "$name : trop de rangées (${level.rows.size})"
        if (held(board) != board.count()) out += "$name : des bulles ne tiennent à rien"
        if ((0 until BullesBoard.COLS).any { board[0, it] == BullesBoard.GEM }) out += "$name : losange au plafond"
        if (level.goal == BullesGoal.GEMS && board.gems() == 0) out += "$name : pas de losange"
        if (level.goal == BullesGoal.DROP && (level.target <= 0 || level.rowEvery <= 0)) out += "$name : il faut une cible et des rangées qui arrivent"
        if (board.colored() < 6) out += "$name : presque vide"
        return out
    }

    @Test
    fun chaqueNiveauFaitMainSeGagne() {
        val report = StringBuilder()
        val problems = ArrayList<String>()
        BullesLevels.all.forEachIndexed { index, level ->
            val name = "niveau ${level.number}"
            if (level.number != index + 1) problems += "$name : numéro hors de l'ordre"
            problems += problems(level)
            // Le robot sans limite de stock : combien de tirs lui faut-il ?
            val open = level.withPar(250)
            val needed = ArrayList<Int>()
            for (seed in 1L..SEEDS) {
                val game = BullesGame.adventure(open, seed)
                BullesRobot.play(game)
                if (game.status == BullesStatus.WON) needed += game.shots
            }
            needed.sort()
            if (needed.size < SEEDS * 3 / 4) {
                problems += "$name : le robot ne gagne presque jamais (${SEEDS - needed.size} échecs sur $SEEDS)"
                report.append("$name ${level.goal} : ${SEEDS - needed.size} échecs sur $SEEDS, tirs des réussites $needed\n")
                return@forEachIndexed
            }
            val median = needed[needed.size / 2]
            val most = needed[needed.size * 4 / 5]
            val par = maxOf(median, (most - 3) / 2)
            val wins = needed.count { it <= level.stock }
            report.append("$name ${level.goal} par=$par : médiane $median, de ${needed.first()} à ${needed.last()}, " +
                "${SEEDS - needed.size} échecs ; écrit par ${level.par}, stock ${level.stock} → $wins/$SEEDS gagnés\n")
            if (wins < SEEDS * 3 / 4) problems += "$name : stock trop court pour le robot ($wins/$SEEDS)"
            if (abs(level.par - par) > maxOf(1, par / 5)) problems += "$name : par ${level.par} écrit, le robot dit $par"
        }
        File("build/outputs/bulles").mkdirs()
        File("build/outputs/bulles/feasibility.txt").writeText(report.toString())
        assertTrue(problems.joinToString(" ; "), problems.isEmpty())
    }

    @Test
    fun lesNiveauxSansFinSeFabriquentEtSeGagnent() {
        val report = StringBuilder()
        val problems = ArrayList<String>()
        val goals = HashSet<BullesGoal>()
        val drawings = HashSet<List<String>>()
        val first = BullesLevels.all.size + 1
        for (number in first until first + GENERATED) {
            val made = BullesGenerator.make(number)
            val level = made.level
            problems += problems(level)
            goals += level.goal
            drawings += level.rows
            // Le même numéro redonne le même niveau, et l'écran sait le refaire sans le robot.
            val again = BullesGenerator.rebuild(number, made.variant, level.par)
            if (again.rows != level.rows || again.goal != level.goal) problems += "niveau $number : pas refait à l'identique"
            val extra = listOfNotNull(
                if (level.target > 0) "cible ${level.target}" else null,
                if (level.dropEvery > 0) "plafond tous les ${level.dropEvery}" else null,
                if (level.rowEvery > 0) "rangée tous les ${level.rowEvery}" else null,
                if (made.variant > 0) "variante ${made.variant}" else null,
            ).joinToString(", ")
            report.append("niveau $number ${level.goal} par=${level.par} $extra\n")
            level.rows.forEachIndexed { r, line -> report.append(if (r % 2 == 0) "  " else "   ").append(line.toCharArray().joinToString(" ")).append('\n') }
        }
        File("build/outputs/bulles").mkdirs()
        File("build/outputs/bulles/generated.txt").writeText(report.toString())
        if (goals.size < 3) problems += "les buts ne tournent pas : $goals"
        if (drawings.size < GENERATED * 9 / 10) problems += "trop de plateaux identiques : ${drawings.size} sur $GENERATED"
        assertTrue(problems.joinToString(" ; "), problems.isEmpty())
    }

    private fun abs(value: Int) = if (value < 0) -value else value

    private companion object {
        const val SEEDS = 40
        const val GENERATED = 60
    }
}
