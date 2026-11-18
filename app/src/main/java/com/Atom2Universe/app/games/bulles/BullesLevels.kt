package com.Atom2Universe.app.games.bulles

/**
 * Un niveau, fait main ou fabriqué.
 *
 * [rows] dessine le plateau, une ligne par rangée en partant du plafond : dix cases pour une rangée
 * large, neuf pour la suivante (décalée d'une demi-bulle), et ainsi de suite. `a`…`f` = couleurs,
 * `*` = losange, `.` = vide.
 *
 * [par] = le nombre de tirs qu'il faut au robot ([BullesRobot]) ; tout le réglage en découle :
 * trois étoiles en [par] tirs au plus, deux étoiles en [par] × 1,5, et un [stock] large de
 * [par] × 2 + 4 bulles. La difficulté est dans les étoiles, pas dans le stock.
 *
 * [target] ne sert qu'au but « faire tomber ». [dropEvery] = le plafond descend d'un cran tous les
 * tant de tirs (0 : jamais). [rowEvery] = une rangée neuve arrive par le haut tous les tant de
 * tirs (0 : jamais) : le plateau ne s'épuise pas, ce qu'il faut au but « faire tomber » (une bulle
 * éclatée n'y compte pas).
 */
class BullesLevel(
    val number: Int,
    val goal: BullesGoal,
    val par: Int,
    val rows: List<String>,
    val target: Int = 0,
    val dropEvery: Int = 0,
    val rowEvery: Int = 0,
) {
    val three: Int get() = par
    val two: Int get() = (par * 3 + 1) / 2
    val stock: Int get() = par * 2 + 4

    fun withPar(par: Int) = BullesLevel(number, goal, par, rows, target, dropEvery, rowEvery)
}

/**
 * Les niveaux faits main de l'Aventure ; après le dernier, [BullesGenerator] en fabrique sans fin.
 * Après avoir touché un dessin, relancer `--tests "*BullesLevelsTest*"` et lire
 * `app/build/outputs/bulles/feasibility.txt` : le test donne le [BullesLevel.par] à écrire.
 */
object BullesLevels {

    val all: List<BullesLevel> = listOf(
        // 1. Trois bandes : on apprend à viser et à éclater.
        BullesLevel(1, BullesGoal.CLEAR, par = 3, rows = listOf(
            "aaabbbbccc",
            "aaabbbccc",
            ".aabbbbcc.",
            "..abbbc..",
        )),
        // 2. Chevrons : viser le haut fait tomber le bas.
        BullesLevel(2, BullesGoal.CLEAR, par = 5, rows = listOf(
            "aabbccbbaa",
            "abbcccbba",
            ".bbccccbb.",
            "..cc.cc..",
        )),
        // 3. Deux grappes suspendues.
        BullesLevel(3, BullesGoal.CLEAR, par = 5, rows = listOf(
            "aaab..baaa",
            "aabb.bbaa",
            ".cbb..bbc.",
            ".cc...cc.",
            "..c....c..",
        )),
        // 4. Cinq pendentifs : couper le fil qui tient chaque losange.
        BullesLevel(4, BullesGoal.GEMS, par = 5, rows = listOf(
            "aabbccbbaa",
            "c.a.b.a.c",
            "c.a.bb.a.c",
            "*.*.*.*.*",
        )),
        // 5. Bandes couchées, de bas en haut.
        BullesLevel(5, BullesGoal.CLEAR, par = 5, rows = listOf(
            "aaaaaaaaaa",
            "bbbbbbbbb",
            "cccccccccc",
            ".aaaaaaa.",
            "..bbbbbb..",
        )),
        // 6. Pavés, et le plafond descend pour la première fois.
        BullesLevel(6, BullesGoal.CLEAR, par = 8, dropEvery = 5, rows = listOf(
            "aabbccbbaa",
            "aabbcbbaa",
            "bccaaaaccb",
            "bccaaaccb",
            "..bb..bb..",
        )),
        // 7. Le portique : trois piliers sous un fronton.
        BullesLevel(7, BullesGoal.CLEAR, par = 5, rows = listOf(
            "aabbccbbaa",
            "abbcccbba",
            "aab....baa",
            "ab.....ba",
            "aab....baa",
            "ab.....ba",
            "aab....baa",
        )),
        // 8. L'entonnoir rayé.
        BullesLevel(8, BullesGoal.CLEAR, par = 10, rows = listOf(
            "aabbccaabb",
            "caabbccaa",
            ".bccaabbc.",
            ".bbccaab.",
            "...abbc...",
            "...aab...",
            "....cc....",
        )),
        // 9. Trois grappes tenues par un fil : couper le fil plutôt que grignoter. Des rangées arrivent.
        BullesLevel(9, BullesGoal.DROP, par = 12, target = 14, rowEvery = 5, rows = listOf(
            ".aa.bb.aa.",
            ".a..b..a.",
            ".cd.dc.dc.",
            "dcd.c.dcd",
            ".dc.cd.cd.",
        )),
        // 10. Anneaux : quatre couleurs.
        BullesLevel(10, BullesGoal.CLEAR, par = 6, rows = listOf(
            "ddccaaccdd",
            "dccaaaccd",
            "bbccaaccbb",
            "bbbcacbbb",
            ".bbb..bbb.",
            "..b...b..",
        )),
        // 11. Six losanges suspendus, qui se retiennent entre eux.
        BullesLevel(11, BullesGoal.GEMS, par = 6, rows = listOf(
            "aabbccddaa",
            "abbccddaa",
            "c.a.bb.d.c",
            "c.a.c.d.c",
            "*..****..*",
        )),
        // 12. La lanterne : tout tient par deux bulles.
        BullesLevel(12, BullesGoal.CLEAR, par = 6, rows = listOf(
            "....aa....",
            "...bbb...",
            "..cbbbbc..",
            ".dcccccd.",
            "adddccddda",
            ".addddda.",
            "..aaaaaa..",
            "...aaa...",
            "....bb....",
        )),
        // 13. Paires décalées sous un plafond qui descend.
        BullesLevel(13, BullesGoal.CLEAR, par = 12, dropEvery = 8, rows = listOf(
            "aabbccddaa",
            "daabbccdd",
            "ccddaabbcc",
            "bccddaabb",
            "aabbccddaa",
        )),
        // 14. Le lustre et ses losanges.
        BullesLevel(14, BullesGoal.GEMS, par = 6, rows = listOf(
            "....aa....",
            "..bccdd..",
            "ccddaabbcc",
            "*.bccdd.*",
            "...*aa.*..",
            "....*....",
        )),
        // 15. La coupe.
        BullesLevel(15, BullesGoal.CLEAR, par = 10, rows = listOf(
            "abccddccba",
            ".bcccccb.",
            "..bccccb..",
            "..bbbbb..",
            "...abba...",
            "...aaa...",
        )),
        // 16. Stalactites : trois masses, quatre fils.
        BullesLevel(16, BullesGoal.DROP, par = 9, target = 16, rowEvery = 5, rows = listOf(
            "aa.bbbb.aa",
            "a..b.b..a",
            "cd.dccd.dc",
            "dc.cdc.cd",
            ".c.dddd.c.",
        )),
        // 17. Le treillis.
        BullesLevel(17, BullesGoal.CLEAR, par = 17, rows = listOf(
            "abccddccba",
            "a.c.c.c.a",
            "aabccccbaa",
            "a.b.b.b.a",
            "daaabbaaad",
            "d.a.a.a.d",
            "cddddddddc",
            "c.c.d.c.c",
            "bbccccccbb",
        )),
        // 18. Deux grands pendentifs, trois losanges chacun.
        BullesLevel(18, BullesGoal.GEMS, par = 4, rows = listOf(
            "aabb..bbaa",
            ".ab...ba.",
            ".cc....cc.",
            "dcd...dcd",
            "*d*....*d*",
            ".*.....*.",
        )),
        // 19. L'arche.
        BullesLevel(19, BullesGoal.CLEAR, par = 11, rows = listOf(
            "abbccccbba",
            "dbdcccdbd",
            "ddb....bdd",
            "aa.....aa",
            "aad....daa",
            "aa.....aa",
            "ddd....ddd",
        )),
        // 20. Treillis sous un plafond qui descend.
        BullesLevel(20, BullesGoal.CLEAR, par = 15, dropEvery = 8, rows = listOf(
            "aabbccddaa",
            "d.a.b.c.d",
            "ccddaabbcc",
            "b.c.d.a.b",
            "aabbccddaa",
        )),
        // 21. Le diamant : cinq couleurs.
        BullesLevel(21, BullesGoal.CLEAR, par = 8, rows = listOf(
            "....aa....",
            "...bbb...",
            "..cbbbbc..",
            ".dcccccd.",
            "edddccddde",
            ".eddddde.",
            "..eeeeee..",
            "...eee...",
            "....aa....",
        )),
        // 22. Losanges dans la dentelle.
        BullesLevel(22, BullesGoal.GEMS, par = 9, rows = listOf(
            "aabbccddee",
            "deeaabbcc",
            "bb.*dd*.aa",
            "e...b...d",
            "cc..ee..bb",
            "a...c...e",
            ".*..*...*.",
        )),
        // 23. La couronne.
        BullesLevel(23, BullesGoal.CLEAR, par = 9, rows = listOf(
            "abccddccba",
            ".bc...cb.",
            ".abc..cba.",
            "aabb.bbaa",
            "eaaabbaaae",
        )),
        // 24. Rideaux à faire tomber.
        BullesLevel(24, BullesGoal.DROP, par = 9, target = 18, rowEvery = 5, rows = listOf(
            "aaaaaaaaaa",
            "bbbbbbbbb",
            "cc..cc..cc",
            "d...d...d",
            "ee..ee..ee",
            "a...a...a",
        )),
        // 25. Dentelle de paires.
        BullesLevel(25, BullesGoal.CLEAR, par = 14, rows = listOf(
            "aabbccddee",
            "cddeeaabb",
            "ee..bb..dd",
            "b...d...a",
            "dd..aa..cc",
        )),
        // 26. L'entonnoir, plafond qui descend.
        BullesLevel(26, BullesGoal.CLEAR, par = 13, dropEvery = 7, rows = listOf(
            "aabbccddee",
            ".ddeeaab.",
            "..aabbcc..",
            "..cddee..",
            "....aa....",
        )),
        // 27. Le cœur de losanges.
        BullesLevel(27, BullesGoal.GEMS, par = 12, rows = listOf(
            "....aa....",
            "..bccdd..",
            ".daaeebbc.",
            ".ccddaae.",
            ".*.ebbc*..",
            "...*a*...",
            "....*.....",
        )),
        // 28. Le grand losange rayé.
        BullesLevel(28, BullesGoal.CLEAR, par = 14, rows = listOf(
            "....aa....",
            "..bccdd..",
            "..aaeebb..",
            "bccddaaee",
            "..eebbcc..",
            "..daaee..",
            "....cc....",
        )),
        // 29. Six rangées serrées, les losanges tout en bas.
        BullesLevel(29, BullesGoal.GEMS, par = 10, rows = listOf(
            "aabbccddee",
            "cddeeaabb",
            "eeaabbccdd",
            "bccddeeaa",
            "ddeeaabbcc",
            "abbccddee",
            "**..**.*.*",
        )),
        // 30. Le sablier : six couleurs pour finir.
        BullesLevel(30, BullesGoal.CLEAR, par = 18, rows = listOf(
            "aabbccddee",
            ".ddeeffa.",
            "...faab...",
            "...ccd...",
            "..ddeeff..",
            "effaabbcc",
        )),
    )
}
