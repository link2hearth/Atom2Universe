package com.Atom2Universe.app.crypto.rpg.ui

// Écrit par tools/pixel/convertir_gandalf_decors.py : ne pas retoucher à la main.

/** Les décors à débloquer : couches et éléments de chacun, dans l'ordre où ils se dessinent (voir RpgArt.WorldLook). */
internal object RpgSkinTables {
    fun look(key: String): RpgArt.WorldLook? = when (key) {
        "prairie_ete" -> prairieEte()
        "jour" -> jour()
        "fete" -> fete()
        "cabaret" -> cabaret()
        "plage" -> plage()
        "thermes" -> thermes()
        "hiver" -> hiver()
        "cour_succubes" -> courSuccubes()
        "prairie_b" -> prairieB()
        "ferme" -> ferme()
        "foret_sombre" -> foretSombre()
        "foret_brume" -> foretBrume()
        "sous_bois" -> sousBois()
        "vieux_chateau" -> vieuxChateau()
        "chateau_gothique" -> chateauGothique()
        "foret_hantee" -> foretHantee()
        "fonds_marins" -> fondsMarins()
        "ville_brume" -> villeBrume()
        "ville_moderne" -> villeModerne()
        "dunes" -> dunes()
        "campement" -> campement()
        "col_rocheux" -> colRocheux()
        "epaves" -> epaves()
        "camp_militaire" -> campMilitaire()
        "montagne_couchant" -> montagneCouchant()
        "montagnes_violettes" -> montagnesViolettes()
        "noel" -> noel()
        "chaudron" -> chaudron()
        "trone_lilith" -> troneLilith()
        "ville_neon" -> villeNeon()
        "caveau" -> caveau()
        else -> null
    }

    private fun prairieEte() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_prairie_ete_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_prairie_ete_1", 0.03f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_ete_2", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_ete_3", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_ete_4", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_ete_5", 0.2f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_ete_15", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_prairie_ete_6"), 1500, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_7"), 1500, intArrayOf(), 0.35f, 6, 130, fps = 0f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_8"), 1500, intArrayOf(), 0.35f, 6, 40, fps = 0f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_9"), 1500, intArrayOf(), 0.35f, 6, 130, fps = 0f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_10"), 1500, intArrayOf(), 0.35f, 6, 41, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_11"), 1500, intArrayOf(), 0.35f, 6, 10, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_ete_12"), 1100, intArrayOf(), 1f, 6, 34, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_prairie_ete_13"), 1600, intArrayOf(), 1f, 6, 30, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_prairie_ete_14"), 700, intArrayOf(), 1f, 6, 13, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_prairie_ete_16"), 1300, intArrayOf(), 1f, 7, 15, fps = 8f, lift = 12, fine = false),
            RpgArt.Prop(arrayOf("sk_prairie_ete_17"), 1100, intArrayOf(455), 1f, 7, 8, fps = 6f, lift = 34, fine = false, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_18"), 1100, intArrayOf(86), 1f, 7, 10, fps = 6f, lift = 42, fine = false, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_19"), 1100, intArrayOf(765), 1f, 7, 8, fps = 12f, lift = 24, fine = false, fly = 10f, bob = 4f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_20"), 1500, intArrayOf(308), 1f, 7, 14, fps = 9f, lift = 60, fine = false, fly = 30f, bob = 3f)),
        weather = RpgArt.NONE, skin = "prairie_ete", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(11, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(96, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(5, 5), intArrayOf(0, 12)),
                RpgArt.Group(128, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(128, intArrayOf(3), intArrayOf(0))))))

    private fun jour() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_jour_0", 0f, 0f, true),
            RpgArt.Layer("sk_jour_1", 0.03f, 1f, true, flip = true),
            RpgArt.Layer("sk_jour_2", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_jour_9", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_jour_3"), 1200, intArrayOf(), 0.35f, 3, 130, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_jour_4"), 1200, intArrayOf(), 0.35f, 3, 18, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_jour_5"), 1200, intArrayOf(), 0.35f, 3, 31, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_jour_6"), 1500, intArrayOf(), 1f, 3, 35, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_jour_7"), 1500, intArrayOf(), 1f, 3, 30, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_jour_8"), 900, intArrayOf(), 1f, 3, 13, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_jour_10"), 1100, intArrayOf(426), 1f, 4, 10, fps = 6f, lift = 38, fine = false, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_jour_11"), 1100, intArrayOf(955), 1f, 4, 8, fps = 6f, lift = 46, fine = false, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_jour_12"), 1500, intArrayOf(210), 1f, 4, 18, fps = 7f, lift = 62, fine = false, fly = 24f, bob = 3f)),
        weather = RpgArt.NONE, skin = "jour", sky = 0xFF70E3CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(33, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(4), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(128, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(2), intArrayOf(0))))))

    private fun fete() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_fete_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_fete_1", 0.03f, 0f, true, flip = true),
            RpgArt.Layer("sk_fete_2", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_fete_3", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_fete_4", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_fete_5", 0.2f, 0f, true, flip = true),
            RpgArt.Layer("sk_fete_20", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_fete_6"), 1500, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_fete_7"), 1500, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_fete_8"), 1500, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_fete_9"), 1500, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_fete_10"), 1500, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_fete_11"), 1600, intArrayOf(), 1f, 6, 38, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_12"), 1600, intArrayOf(), 1f, 6, 29, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_13"), 1600, intArrayOf(), 1f, 6, 31, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_14"), 1600, intArrayOf(), 1f, 6, 30, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_15"), 1600, intArrayOf(), 1f, 6, 28, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_16"), 1600, intArrayOf(), 1f, 6, 35, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_17"), 1600, intArrayOf(), 1f, 6, 46, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_18"), 1600, intArrayOf(), 1f, 6, 30, fps = 7f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_19"), 1100, intArrayOf(), 1f, 6, 9, fps = 8f, lift = 13, fine = false),
            RpgArt.Prop(arrayOf("sk_fete_21"), 1400, intArrayOf(310), 1f, 7, 18, fps = 7f, lift = 61, fine = false, fly = 24f, bob = 3f),
            RpgArt.Prop(arrayOf("sk_fete_22"), 1100, intArrayOf(855), 1f, 7, 8, fps = 6f, lift = 40, fine = false, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "fete", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(116, intArrayOf(0, 5), intArrayOf(0, 80)),
                RpgArt.Group(78, intArrayOf(6, 1, 7), intArrayOf(0, 30, 31)),
                RpgArt.Group(7, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(2, 8, 9), intArrayOf(0, 34, 67)),
                RpgArt.Group(115, intArrayOf(10, 3), intArrayOf(0, 18)),
                RpgArt.Group(44, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(12), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(48, intArrayOf(4), intArrayOf(0))))))

    private fun cabaret() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_cabaret_0", 1f, 0f, false),
            RpgArt.Layer("sk_cabaret_20", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cabaret_1"), 900, intArrayOf(), 1f, 1, 114, fps = 0f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_2"), 900, intArrayOf(), 1f, 1, 118, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_3"), 900, intArrayOf(), 1f, 1, 28, fps = 0f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_4"), 900, intArrayOf(), 1f, 1, 31, fps = 0f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_5"), 900, intArrayOf(), 1f, 1, 33, fps = 8f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_6"), 900, intArrayOf(), 1f, 1, 29, fps = 8f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_7"), 900, intArrayOf(), 1f, 1, 55, fps = 0f, lift = 54, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_8"), 900, intArrayOf(), 1f, 1, 39, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_9"), 900, intArrayOf(), 1f, 1, 18, fps = 0f, lift = 26, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_10"), 900, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_11"), 900, intArrayOf(), 1f, 1, 34, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_12"), 900, intArrayOf(), 1f, 1, 94, fps = 0f, lift = 42, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_13"), 900, intArrayOf(), 1f, 1, 94, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_14"), 900, intArrayOf(), 1f, 1, 23, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_15"), 900, intArrayOf(), 1f, 1, 24, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_16"), 900, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_17"), 900, intArrayOf(), 1f, 1, 60, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_18"), 900, intArrayOf(), 1f, 1, 41, fps = 6f, lift = 17, fine = false),
            RpgArt.Prop(arrayOf("sk_cabaret_19"), 900, intArrayOf(), 1f, 1, 48, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "cabaret", sky = 0xFF381D28.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(121, intArrayOf(2, 1, 0, 4, 5, 3), intArrayOf(0, 1, 3, 28, 70, 92)),
                RpgArt.Group(61, intArrayOf(10, 6, 9, 7, 8), intArrayOf(0, 4, 17, 24, 36)),
                RpgArt.Group(92, intArrayOf(11, 12, 15, 13, 15, 14, 15), intArrayOf(0, 0, 3, 16, 39, 58, 75)),
                RpgArt.Group(58, intArrayOf(16, 17), intArrayOf(0, 4)),
                RpgArt.Group(104, intArrayOf(6, 9, 7, 8, 9), intArrayOf(0, 52, 58, 70, 90)),
                RpgArt.Group(46, intArrayOf(18), intArrayOf(0))))))

    private fun plage() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_plage_0", 0.03f, 0f, true),
            RpgArt.Layer("sk_plage_1", 0.05f, 1f, true, flip = true),
            RpgArt.Layer("sk_plage_13", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_plage_2"), 1000, intArrayOf(), 0.35f, 2, 82, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_plage_3"), 1000, intArrayOf(), 0.35f, 2, 82, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_plage_4"), 1500, intArrayOf(), 1f, 2, 42, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_5"), 1500, intArrayOf(), 1f, 2, 22, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_6"), 1500, intArrayOf(), 1f, 2, 19, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_7"), 1500, intArrayOf(), 1f, 2, 22, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_8"), 1500, intArrayOf(), 1f, 2, 36, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_9"), 1500, intArrayOf(), 1f, 2, 23, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_10"), 1500, intArrayOf(), 1f, 2, 23, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_11"), 1500, intArrayOf(), 1f, 2, 42, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_12"), 1500, intArrayOf(), 1f, 2, 35, fps = 6f, lift = 12, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_14"), 1100, intArrayOf(), 1f, 3, 12, fps = 8f, lift = 12, fine = false),
            RpgArt.Prop(arrayOf("sk_plage_15"), 1300, intArrayOf(410), 1f, 3, 18, fps = 7f, lift = 62, fine = false, fly = 24f, bob = 3f)),
        weather = RpgArt.NONE, skin = "plage", sky = 0xFF000050.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(120, intArrayOf(2, 0), intArrayOf(0, 40)),
                RpgArt.Group(20, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(80, intArrayOf(1, 4), intArrayOf(0, 56)),
                RpgArt.Group(10, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(33, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(9), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(80, intArrayOf(0), intArrayOf(0))))))

    private fun thermes() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_thermes_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_thermes_1", 0.03f, 0f, true, flip = true),
            RpgArt.Layer("sk_thermes_2", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_thermes_3", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_thermes_4", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_thermes_5", 0.2f, 0f, true, flip = true),
            RpgArt.Layer("sk_thermes_13", 1f, 0f, false),
            RpgArt.Layer("sk_thermes_16", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_thermes_6"), 900, intArrayOf(), 0.35f, 6, 37, fps = 0f, lift = 26, fine = true),
            RpgArt.Prop(arrayOf("sk_thermes_7"), 900, intArrayOf(), 0.35f, 6, 58, fps = 0f, lift = 28, fine = true),
            RpgArt.Prop(arrayOf("sk_thermes_8"), 900, intArrayOf(), 1f, 6, 19, fps = 6f, lift = 10, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_9"), 900, intArrayOf(), 1f, 6, 21, fps = 6f, lift = 10, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_10"), 900, intArrayOf(), 1f, 6, 24, fps = 6f, lift = 10, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_11"), 900, intArrayOf(), 1f, 6, 25, fps = 6f, lift = 10, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_12"), 900, intArrayOf(), 1f, 6, 28, fps = 6f, lift = 10, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_14"), 900, intArrayOf(), 1f, 7, 54, fps = 0f, lift = 29, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_15"), 900, intArrayOf(), 1f, 7, 54, fps = 0f, lift = 29, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_17"), 900, intArrayOf(), 1f, 8, 102, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_18"), 900, intArrayOf(), 1f, 8, 45, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_19"), 900, intArrayOf(), 1f, 8, 15, fps = 8f, lift = 12, fine = false),
            RpgArt.Prop(arrayOf("sk_thermes_20"), 1100, intArrayOf(406), 1f, 8, 11, fps = 12f, lift = 40, fine = false, fly = 16f, bob = 5f),
            RpgArt.Prop(arrayOf("sk_thermes_21"), 1100, intArrayOf(806), 1f, 8, 10, fps = 6f, lift = 48, fine = false, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "thermes", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(56, intArrayOf(0, 2), intArrayOf(0, 39)),
                RpgArt.Group(19, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(69, intArrayOf(1, 4), intArrayOf(0, 47)),
                RpgArt.Group(23, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(108, intArrayOf(9, 0), intArrayOf(0, 72)),
                RpgArt.Group(26, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(10), intArrayOf(0))))))

    private fun hiver() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_hiver_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_hiver_1", 0.03f, 0f, true, flip = true),
            RpgArt.Layer("sk_hiver_2", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_hiver_3", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_hiver_4", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_hiver_5", 0.2f, 0f, true, flip = true),
            RpgArt.Layer("sk_hiver_11", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_hiver_6"), 1000, intArrayOf(), 0.35f, 6, 46, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_hiver_7"), 1000, intArrayOf(), 0.35f, 6, 18, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_hiver_8"), 1000, intArrayOf(), 0.35f, 6, 31, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_hiver_9"), 1000, intArrayOf(), 0.35f, 6, 27, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_hiver_10"), 1300, intArrayOf(), 1f, 6, 44, fps = 6f, lift = 14, fine = false)),
        weather = RpgArt.SNOW, skin = "hiver", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(42, intArrayOf(4), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(44, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(3), intArrayOf(0))))))

    private fun courSuccubes() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_cour_succubes_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_cour_succubes_1", 0.05f, 0f, true, flip = true),
            RpgArt.Layer("sk_cour_succubes_2", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_cour_succubes_3", 0.16f, 0f, true, flip = true),
            RpgArt.Layer("sk_cour_succubes_13", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cour_succubes_4"), 1400, intArrayOf(), 0.2f, 4, 54, fps = 6f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_cour_succubes_5"), 1400, intArrayOf(), 0.25f, 4, 68, fps = 6f, lift = 48, fine = true),
            RpgArt.Prop(arrayOf("sk_cour_succubes_6"), 1400, intArrayOf(), 1f, 4, 61, fps = 6f, lift = -2, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_7"), 1400, intArrayOf(), 1f, 4, 36, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_8"), 1400, intArrayOf(), 1f, 4, 51, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_9"), 1400, intArrayOf(), 1f, 4, 43, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_10"), 1400, intArrayOf(), 1f, 4, 54, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_11"), 1400, intArrayOf(), 1f, 4, 38, fps = 6f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_cour_succubes_12"), 1400, intArrayOf(), 1f, 4, 86, fps = 6f, lift = 16, fine = false)),
        weather = RpgArt.EMBERS, skin = "cour_succubes", sky = 0xFF2A3D46.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(59, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(0, 3), intArrayOf(0, 9)),
                RpgArt.Group(49, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(84, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(66, intArrayOf(1), intArrayOf(0))))))

    private fun prairieB() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_prairie_b_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_prairie_b_1", 0.0533333f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_2", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_3", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_4", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_5", 0.186667f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_10", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_prairie_b_15", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_prairie_b_6"), 876, intArrayOf(), 0.35f, 6, 122, fps = 0f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_7"), 876, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_8"), 876, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_9"), 876, intArrayOf(), 0.35f, 6, 75, fps = 0f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_11"), 876, intArrayOf(), 0.35f, 7, 22, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_12"), 876, intArrayOf(), 0.35f, 7, 13, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_13"), 876, intArrayOf(), 0.25f, 7, 48, fps = 8f, lift = 32, fine = true),
            RpgArt.Prop(arrayOf("sk_prairie_b_14"), 876, intArrayOf(), 1f, 7, 50, fps = 0f, lift = 13, fine = false)),
        weather = RpgArt.NONE, skin = "prairie_b", sky = 0xFFD1B77A.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(132, intArrayOf(7, 0), intArrayOf(0, 12)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(20, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(120, intArrayOf(6, 5, 1, 2), intArrayOf(0, 25, 37, 72))))))

    private fun ferme() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_ferme_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_ferme_1", 0.0533333f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_2", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_3", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_4", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_5", 0.186667f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_8", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_ferme_16", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ferme_6"), 876, intArrayOf(), 0.35f, 6, 122, fps = 0f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_7"), 876, intArrayOf(), 0.35f, 6, 55, fps = 0f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_9"), 876, intArrayOf(), 0.35f, 7, 41, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_10"), 876, intArrayOf(), 0.35f, 7, 25, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_11"), 876, intArrayOf(), 0.35f, 7, 13, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_12"), 876, intArrayOf(), 0.35f, 7, 10, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_13"), 876, intArrayOf(), 0.35f, 7, 43, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_14"), 876, intArrayOf(), 0.35f, 7, 43, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_15"), 876, intArrayOf(), 0.35f, 7, 22, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ferme_17"), 876, intArrayOf(), 1f, 8, 16, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_ferme_18"), 876, intArrayOf(), 1f, 8, 9, fps = 8f, lift = 13, fine = false),
            RpgArt.Prop(arrayOf("sk_ferme_19"), 1100, intArrayOf(185), 1f, 8, 8, fps = 6f, lift = 38, fine = false, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "ferme", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(181, intArrayOf(4, 5, 0, 10, 9, 7, 6), intArrayOf(0, 11, 15, 32, 38, 85, 140)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(39, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(78, intArrayOf(3, 1), intArrayOf(0, 25)),
                RpgArt.Group(20, intArrayOf(8), intArrayOf(0))))))

    private fun foretSombre() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_foret_sombre_0", 0.05f, 0f, true),
            RpgArt.Layer("sk_foret_sombre_7", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_sombre_1"), 876, intArrayOf(), 0.35f, 1, 110, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_sombre_2"), 876, intArrayOf(), 0.35f, 1, 110, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_sombre_3"), 876, intArrayOf(), 0.35f, 1, 46, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_sombre_4"), 876, intArrayOf(), 0.35f, 1, 16, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_sombre_5"), 876, intArrayOf(), 1f, 1, 37, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_foret_sombre_6"), 876, intArrayOf(), 1f, 1, 26, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_foret_sombre_8"), 876, intArrayOf(), 1f, 2, 15, fps = 8f, lift = 13, fine = false),
            RpgArt.Prop(arrayOf("sk_foret_sombre_9"), 1100, intArrayOf(126), 1f, 2, 10, fps = 6f, lift = 46, fine = false, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "foret_sombre", sky = 0xFF1B3237.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(112, intArrayOf(4, 0), intArrayOf(0, 4)),
                RpgArt.Group(44, intArrayOf(2, 6), intArrayOf(0, 2)),
                RpgArt.Group(108, intArrayOf(1, 3, 5), intArrayOf(0, 17, 72))))))

    private fun foretBrume() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_foret_brume_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_foret_brume_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_foret_brume_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_foret_brume_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_foret_brume_7", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_brume_4"), 876, intArrayOf(), 0.35f, 4, 17, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_brume_5"), 876, intArrayOf(), 1f, 4, 34, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_foret_brume_6"), 876, intArrayOf(), 1f, 4, 42, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "foret_brume", sky = 0xFF9FC0C2.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(40, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(1), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(15, intArrayOf(0), intArrayOf(0))))))

    private fun sousBois() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_sous_bois_0", 0.02f, 0f, true, flip = true, rest = 2),
            RpgArt.Layer("sk_sous_bois_1", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_sous_bois_2", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_sous_bois_5", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_sous_bois_3"), 876, intArrayOf(), 1f, 3, 36, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_sous_bois_4"), 876, intArrayOf(), 1f, 3, 24, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "sous_bois", sky = 0xFF3B3036.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(1), intArrayOf(0))))))

    private fun vieuxChateau() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_vieux_chateau_0", 0.05f, 0f, true),
            RpgArt.Layer("sk_vieux_chateau_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_vieux_chateau_1"), 876, intArrayOf(), 0.35f, 1, 58, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_2"), 876, intArrayOf(), 0.35f, 1, 14, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_3"), 876, intArrayOf(), 0.35f, 1, 13, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_4"), 876, intArrayOf(), 0.35f, 1, 16, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_5"), 876, intArrayOf(), 0.35f, 1, 13, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_6"), 876, intArrayOf(), 0.35f, 1, 19, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_7"), 876, intArrayOf(), 1f, 1, 36, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_8"), 876, intArrayOf(), 1f, 1, 35, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_9"), 876, intArrayOf(), 1f, 1, 20, fps = 8f, lift = 13, fine = false)),
        weather = RpgArt.NONE, skin = "vieux_chateau", sky = 0xFF0F2229.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(35, intArrayOf(6, 1), intArrayOf(0, 23)),
                RpgArt.Group(33, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(69, intArrayOf(0, 8, 4), intArrayOf(0, 19, 58)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(45, intArrayOf(2, 5, 3), intArrayOf(0, 15, 30))))))

    private fun chateauGothique() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_chateau_gothique_0", 0.05f, 0f, true),
            RpgArt.Layer("sk_chateau_gothique_7", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_chateau_gothique_1"), 876, intArrayOf(), 0.35f, 1, 39, fps = 8f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_2"), 876, intArrayOf(), 0.35f, 1, 29, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_3"), 876, intArrayOf(), 1f, 1, 50, fps = 0f, lift = 13, fine = false),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_4"), 876, intArrayOf(), 1f, 1, 11, fps = 10f, lift = 18, fine = false),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_5"), 876, intArrayOf(), 1f, 1, 11, fps = 10f, lift = 18, fine = false),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_6"), 876, intArrayOf(), 1f, 1, 24, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "chateau_gothique", sky = 0xFF38322F.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(48, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(4), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(27, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(37, intArrayOf(0), intArrayOf(0))))))

    private fun foretHantee() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_foret_hantee_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_foret_hantee_1", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_foret_hantee_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_hantee_2"), 876, intArrayOf(), 0.35f, 2, 13, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_3"), 876, intArrayOf(), 0.35f, 2, 14, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_4"), 876, intArrayOf(), 0.35f, 2, 13, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_5"), 876, intArrayOf(), 0.35f, 2, 16, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_6"), 876, intArrayOf(), 0.35f, 2, 13, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_7"), 876, intArrayOf(), 0.35f, 2, 45, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_8"), 876, intArrayOf(), 0.35f, 2, 26, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_foret_hantee_9"), 876, intArrayOf(), 1f, 2, 28, fps = 8f, lift = 13, fine = false)),
        weather = RpgArt.MIST, skin = "foret_hantee", sky = 0xFF000000.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(39, intArrayOf(7, 0), intArrayOf(0, 28)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(12, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(6, 2), intArrayOf(0, 27)),
                RpgArt.Group(14, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(5, 4), intArrayOf(0, 41))))))

    private fun fondsMarins() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_fonds_marins_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_fonds_marins_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_fonds_marins_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_fonds_marins_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_fonds_marins_4", 1f, 0f, false)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "fonds_marins", sky = 0xFF3E79DD.toInt(),
        planes = arrayOf())

    private fun villeBrume() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_ville_brume_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_ville_brume_1", 0.22f, 0f, true),
            RpgArt.Layer("sk_ville_brume_4", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_brume_2"), 876, intArrayOf(), 1f, 2, 25, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_ville_brume_3"), 876, intArrayOf(), 1f, 2, 21, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "ville_brume", sky = 0xFFB6D3E1.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(23, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(1), intArrayOf(0))))))

    private fun villeModerne() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_ville_moderne_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_ville_moderne_1", 0.12f, 0f, true),
            RpgArt.Layer("sk_ville_moderne_2", 0.22f, 0f, true),
            RpgArt.Layer("sk_ville_moderne_14", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_moderne_3"), 876, intArrayOf(), 0.35f, 3, 62, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_4"), 876, intArrayOf(), 0.35f, 3, 63, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_5"), 876, intArrayOf(), 0.35f, 3, 37, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_6"), 876, intArrayOf(), 0.35f, 3, 13, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_7"), 876, intArrayOf(), 0.35f, 3, 15, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_8"), 876, intArrayOf(), 0.35f, 3, 12, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_9"), 876, intArrayOf(), 0.35f, 3, 16, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_10"), 876, intArrayOf(), 0.35f, 3, 16, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_11"), 876, intArrayOf(), 0.35f, 3, 11, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_12"), 876, intArrayOf(), 0.35f, 3, 12, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_moderne_13"), 876, intArrayOf(), 1f, 3, 25, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "ville_moderne", sky = 0xFFA5D8E2.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(72, intArrayOf(1, 10), intArrayOf(0, 49)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(60, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(128, intArrayOf(2, 3, 4, 5, 6, 7, 8, 9), intArrayOf(0, 37, 50, 64, 76, 92, 108, 118))))))

    private fun dunes() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_dunes_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_dunes_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_dunes_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_dunes_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_dunes_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_dunes_4"), 876, intArrayOf(), 0.35f, 4, 82, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_dunes_5"), 876, intArrayOf(), 0.35f, 4, 82, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_dunes_6"), 876, intArrayOf(), 0.35f, 4, 20, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_dunes_7"), 876, intArrayOf(), 0.35f, 4, 14, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_dunes_8"), 876, intArrayOf(), 1f, 4, 32, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_dunes_9"), 876, intArrayOf(), 1f, 4, 26, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "dunes", sky = 0xFFF1E7BD.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(85, intArrayOf(4, 0), intArrayOf(0, 5)),
                RpgArt.Group(80, intArrayOf(1, 5), intArrayOf(0, 53)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(30, intArrayOf(2, 3), intArrayOf(0, 18))))))

    private fun campement() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_campement_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_campement_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_campement_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_campement_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_campement_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_campement_4"), 876, intArrayOf(), 0.35f, 4, 49, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_campement_5"), 876, intArrayOf(), 0.35f, 4, 50, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_campement_6"), 876, intArrayOf(), 0.35f, 4, 34, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_campement_7"), 876, intArrayOf(), 1f, 4, 34, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_campement_8"), 876, intArrayOf(), 1f, 4, 34, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_campement_9"), 876, intArrayOf(), 1f, 4, 35, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "campement", sky = 0xFF87D3F6.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(75, intArrayOf(3, 0), intArrayOf(0, 28)),
                RpgArt.Group(32, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(93, intArrayOf(2, 1, 5), intArrayOf(0, 27, 60))))))

    private fun colRocheux() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_col_rocheux_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_col_rocheux_1", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_col_rocheux_2", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_col_rocheux_4", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_col_rocheux_3"), 876, intArrayOf(), 1f, 3, 35, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "col_rocheux", sky = 0xFFC06872.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(33, intArrayOf(0), intArrayOf(0))))))

    private fun epaves() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_epaves_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_epaves_1", 0.12f, 0f, true, flip = true),
            RpgArt.Layer("sk_epaves_2", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_epaves_5", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_epaves_3"), 876, intArrayOf(), 0.35f, 3, 45, fps = 8f, lift = 16, fine = true),
            RpgArt.Prop(arrayOf("sk_epaves_4"), 876, intArrayOf(), 1f, 3, 33, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "epaves", sky = 0xFF002D5B.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(31, intArrayOf(1), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(43, intArrayOf(0), intArrayOf(0))))))

    private fun campMilitaire() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_camp_militaire_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_camp_militaire_1", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_camp_militaire_2", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_camp_militaire_3", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_camp_militaire_4", 0.18f, 0f, true, flip = true),
            RpgArt.Layer("sk_camp_militaire_5", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_camp_militaire_11", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_camp_militaire_6"), 876, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_camp_militaire_7"), 876, intArrayOf(), 0.35f, 6, 24, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_camp_militaire_8"), 876, intArrayOf(), 0.35f, 6, 31, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_camp_militaire_9"), 876, intArrayOf(), 1f, 6, 38, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_camp_militaire_10"), 876, intArrayOf(), 1f, 6, 47, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "camp_militaire", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(82, intArrayOf(3, 0), intArrayOf(0, 34)),
                RpgArt.Group(62, intArrayOf(2, 4), intArrayOf(0, 17)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(22, intArrayOf(1), intArrayOf(0))))))

    private fun montagneCouchant() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_montagne_couchant_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_montagne_couchant_1", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagne_couchant_2", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagne_couchant_3", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagne_couchant_4", 0.18f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagne_couchant_5", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagne_couchant_9", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_montagne_couchant_6"), 876, intArrayOf(), 0.35f, 6, 34, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_7"), 876, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_8"), 876, intArrayOf(), 1f, 6, 44, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "montagne_couchant", sky = 0xFF46345E.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(72, intArrayOf(0, 2), intArrayOf(0, 30)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(48, intArrayOf(1), intArrayOf(0))))))

    private fun montagnesViolettes() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_montagnes_violettes_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_montagnes_violettes_1", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagnes_violettes_2", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagnes_violettes_3", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagnes_violettes_4", 0.18f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagnes_violettes_5", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_montagnes_violettes_7", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_6"), 876, intArrayOf(), 1f, 6, 44, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "montagnes_violettes", sky = 0xFFCA3D6A.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(42, intArrayOf(0), intArrayOf(0))))))

    private fun noel() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_noel_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_noel_1", 0.06f, 0f, true, flip = true),
            RpgArt.Layer("sk_noel_2", 0.1f, 0f, true, flip = true),
            RpgArt.Layer("sk_noel_3", 0.14f, 0f, true, flip = true),
            RpgArt.Layer("sk_noel_4", 0.18f, 0f, true, flip = true),
            RpgArt.Layer("sk_noel_5", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_noel_14", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_noel_6"), 876, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 12, fine = true),
            RpgArt.Prop(arrayOf("sk_noel_7"), 876, intArrayOf(), 0.35f, 6, 18, fps = 0f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_noel_8"), 876, intArrayOf(), 0.35f, 6, 18, fps = 0f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_noel_9"), 876, intArrayOf(), 0.35f, 6, 27, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_noel_10"), 876, intArrayOf(), 0.35f, 6, 243, fps = 8f, lift = 0, fine = true),
            RpgArt.Prop(arrayOf("sk_noel_11"), 876, intArrayOf(), 1f, 6, 32, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_noel_12"), 876, intArrayOf(), 1f, 6, 27, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_noel_13"), 876, intArrayOf(), 1f, 6, 34, fps = 0f, lift = 13, fine = false)),
        weather = RpgArt.SNOW, skin = "noel", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(66, intArrayOf(5, 7), intArrayOf(0, 34)),
                RpgArt.Group(25, intArrayOf(6), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(241, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(1, 2), intArrayOf(0, 20)),
                RpgArt.Group(25, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(0), intArrayOf(0))))))

    private fun chaudron() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_chaudron_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_chaudron_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_chaudron_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_chaudron_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_chaudron_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_chaudron_4"), 876, intArrayOf(), 0.35f, 4, 54, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_chaudron_5"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = -2, fine = true),
            RpgArt.Prop(arrayOf("sk_chaudron_6"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = -2, fine = true),
            RpgArt.Prop(arrayOf("sk_chaudron_7"), 876, intArrayOf(), 0.35f, 4, 36, fps = 8f, lift = 13, fine = true),
            RpgArt.Prop(arrayOf("sk_chaudron_8"), 876, intArrayOf(), 0.35f, 4, 13, fps = 8f, lift = 15, fine = true),
            RpgArt.Prop(arrayOf("sk_chaudron_9"), 876, intArrayOf(), 1f, 4, 51, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.EMBERS, skin = "chaudron", sky = 0xFFC83E04.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(84, intArrayOf(4, 2, 5), intArrayOf(0, 15, 35)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(0), intArrayOf(0))))))

    private fun troneLilith() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_trone_lilith_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_trone_lilith_1", 0.0866667f, 0f, true, flip = true),
            RpgArt.Layer("sk_trone_lilith_2", 0.153333f, 0f, true, flip = true),
            RpgArt.Layer("sk_trone_lilith_3", 0.22f, 0f, true, flip = true),
            RpgArt.Layer("sk_trone_lilith_10", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_trone_lilith_4"), 876, intArrayOf(), 0.35f, 4, 68, fps = 0f, lift = 18, fine = true),
            RpgArt.Prop(arrayOf("sk_trone_lilith_5"), 876, intArrayOf(), 0.35f, 4, 32, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_trone_lilith_6"), 876, intArrayOf(), 0.35f, 4, 17, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_trone_lilith_7"), 876, intArrayOf(), 1f, 4, 36, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_trone_lilith_8"), 876, intArrayOf(), 1f, 4, 36, fps = 8f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_trone_lilith_9"), 876, intArrayOf(), 1f, 4, 86, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.EMBERS, skin = "trone_lilith", sky = 0xFF2A3D46.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(104, intArrayOf(5, 2, 4), intArrayOf(0, 54, 70)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(30, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(0), intArrayOf(0))))))

    private fun villeNeon() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_ville_neon_0", 0.02f, 0f, true),
            RpgArt.Layer("sk_ville_neon_1", 0.12f, 0f, true),
            RpgArt.Layer("sk_ville_neon_2", 0.22f, 0f, true),
            RpgArt.Layer("sk_ville_neon_5", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_neon_3"), 876, intArrayOf(), 0.35f, 3, 62, fps = 8f, lift = 14, fine = true),
            RpgArt.Prop(arrayOf("sk_ville_neon_4"), 876, intArrayOf(), 1f, 3, 72, fps = 8f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "ville_neon", sky = 0xFF281D51.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(70, intArrayOf(1), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(60, intArrayOf(0), intArrayOf(0))))))

    private fun caveau() = RpgArt.WorldLook(emptyArray(),
        arrayOf(RpgArt.Layer("sk_caveau_0", 1f, 0f, true),
            RpgArt.Layer("sk_caveau_1", 1f, 0f, true),
            RpgArt.Layer("sk_caveau_2", 1f, 0f, true),
            RpgArt.Layer("sk_caveau_5", 1f, 0f, false)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_caveau_3"), 2000, intArrayOf(40), 1f, 3, 27, fps = 0f, lift = 14, fine = false),
            RpgArt.Prop(arrayOf("sk_caveau_4"), 2000, intArrayOf(142), 1f, 3, 27, fps = 0f, lift = 14, fine = false)),
        weather = RpgArt.NONE, skin = "caveau", sky = 0xFF121116.toInt(),
        planes = arrayOf())
}
