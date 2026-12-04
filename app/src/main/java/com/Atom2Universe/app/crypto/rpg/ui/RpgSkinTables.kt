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
        "bureaux" -> bureaux()
        "studio" -> studio()
        "foret_critters" -> foretCritters()
        "camp_horde" -> campHorde()
        "ville_nuit" -> villeNuit()
        "ville_rose" -> villeRose()
        "ville_bleue" -> villeBleue()
        "ville_rouge" -> villeRouge()
        "ville_jour" -> villeJour()
        "ville_violette" -> villeViolette()
        "ville_nuages" -> villeNuages()
        "ville_turquoise" -> villeTurquoise()
        "grand_chene" -> grandChene()
        "collines" -> collines()
        "pic_enneige" -> picEnneige()
        "bosquets" -> bosquets()
        "grands_nuages" -> grandsNuages()
        "montagne_nuit" -> montagneNuit()
        "rochers_dresses" -> rochersDresses()
        "falaises" -> falaises()
        "colline_fleurie" -> collineFleurie()
        "prairie_ciel" -> prairieCiel()
        "orage_lointain" -> orageLointain()
        "sapins_bleus" -> sapinsBleus()
        "montagne_verte" -> montagneVerte()
        "allee_bouleaux" -> alleeBouleaux()
        "plaine" -> plaine()
        "cumulus" -> cumulus()
        "lac_montagne" -> lacMontagne()
        "dunes_roses" -> dunesRoses()
        "foret_lune" -> foretLune()
        "cascades" -> cascades()
        "grotte_bleue" -> grotteBleue()
        "grotte_grise" -> grotteGrise()
        "grotte_violette" -> grotteViolette()
        "grotte_rouge" -> grotteRouge()
        "apres_midi" -> apresMidi()
        "falaise_mer" -> falaiseMer()
        "mont_vert" -> montVert()
        "lune_rousse" -> luneRousse()
        "canyon" -> canyon()
        "deux_lunes" -> deuxLunes()
        "aube_rouge" -> aubeRouge()
        "foret_profonde" -> foretProfonde()
        "montagnes_grises" -> montagnesGrises()
        "rue_halloween" -> rueHalloween()
        "ecole_abandonnee" -> ecoleAbandonnee()
        "tetes_de_pierre" -> tetesDePierre()
        "bois_vivant" -> boisVivant()
        "foret_automne" -> foretAutomne()
        "cimetiere_automne" -> cimetiereAutomne()
        "pied_du_chateau" -> piedDuChateau()
        "salle_du_trone" -> salleDuTrone()
        "cachot" -> cachot()
        "cuisines" -> cuisines()
        "egouts" -> egouts()
        "bord_de_mer" -> bordDeMer()
        "champ_de_mais" -> champDeMais()
        "village_japonais" -> villageJaponais()
        "bourg_jour" -> bourgJour()
        "bourg_nuit" -> bourgNuit()
        "bourg_neige" -> bourgNeige()
        "rue_de_la_ville" -> rueDeLaVille()
        "ville_morte" -> villeMorte()
        "ville_cyber" -> villeCyber()
        "gare_frontiere" -> gareFrontiere()
        "oasis" -> oasis()
        "village_gele" -> villageGele()
        "ville_fantome" -> villeFantome()
        "village_foret" -> villageForet()
        "quartier_des_mages" -> quartierDesMages()
        "arbres_geants" -> arbresGeants()
        "foret_noire" -> foretNoire()
        "antre_sorciere" -> antreSorciere()
        "monts_nuages" -> montsNuages()
        "caveau" -> caveau()
        else -> null
    }

    /** Les lumières des éléments que l'outil sait faire luire (cristaux, champignons) : x, y du dessin, portée, couleur. */
    val GLOWS: Map<String, RpgArt.Companion.Glow> = mapOf(
        "sk_foret_critters_14" to RpgArt.Companion.Glow(8, 7, 26, 0x6EE6FF),
        "sk_foret_critters_15" to RpgArt.Companion.Glow(6, 6, 26, 0xB48CFF),
        "sk_foret_critters_16" to RpgArt.Companion.Glow(10, 8, 26, 0xA6FF7A),
        "sk_foret_critters_18" to RpgArt.Companion.Glow(17, 18, 30, 0x6EE6FF),
        "sk_foret_critters_20" to RpgArt.Companion.Glow(25, 17, 30, 0xB48CFF),
        "sk_foret_critters_24" to RpgArt.Companion.Glow(13, 9, 30, 0xB48CFF),
        "sk_foret_critters_25" to RpgArt.Companion.Glow(66, 54, 34, 0xB48CFF),
        "sk_foret_critters_27" to RpgArt.Companion.Glow(44, 58, 34, 0x6EE6FF),
        "sk_foret_critters_28" to RpgArt.Companion.Glow(54, 38, 34, 0xB48CFF),
        "sk_foret_critters_29" to RpgArt.Companion.Glow(38, 40, 34, 0x6EE6FF),
        "sk_foret_critters_30" to RpgArt.Companion.Glow(32, 28, 34, 0x6EE6FF),
        "sk_foret_critters_33" to RpgArt.Companion.Glow(11, 9, 30, 0x6EE6FF),
        "sk_camp_horde_9" to RpgArt.Companion.Glow(21, 45, 30, 0xFFC878),
        "sk_camp_horde_16" to RpgArt.Companion.Glow(15, 20, 40, 0xFFC878),
        "sk_rue_halloween_31" to RpgArt.Companion.Glow(10, 10, 34, 0xFFF2E0),
        "sk_rue_halloween_32" to RpgArt.Companion.Glow(14, 14, 16, 0xFFDCA0),
        "sk_rue_halloween_33" to RpgArt.Companion.Glow(13, 14, 16, 0xFFDCA0),
        "sk_rue_halloween_34" to RpgArt.Companion.Glow(14, 13, 16, 0xFFDCA0),
        "sk_rue_halloween_35" to RpgArt.Companion.Glow(14, 13, 16, 0xFFDCA0),
        "sk_rue_halloween_36" to RpgArt.Companion.Glow(12, 4, 20, 0xFFDCA0),
        "sk_rue_halloween_37" to RpgArt.Companion.Glow(7, 13, 22, 0xFFDCA0),
        "sk_ecole_abandonnee_23" to RpgArt.Companion.Glow(26, 38, 30, 0xFFC878),
        "sk_cimetiere_automne_29" to RpgArt.Companion.Glow(12, 4, 20, 0xFFDCA0),
        "sk_pied_du_chateau_8" to RpgArt.Companion.Glow(20, 11, 30, 0xFFF2E0),
        "sk_pied_du_chateau_10" to RpgArt.Companion.Glow(12, 6, 26, 0xFFC878),
        "sk_pied_du_chateau_13" to RpgArt.Companion.Glow(3, 3, 18, 0xFFDCA0),
        "sk_salle_du_trone_1" to RpgArt.Companion.Glow(7, 3, 22, 0xFFDCA0),
        "sk_salle_du_trone_5" to RpgArt.Companion.Glow(7, 3, 22, 0xFFDCA0),
        "sk_salle_du_trone_7" to RpgArt.Companion.Glow(24, 30, 34, 0xFFC878),
        "sk_cachot_1" to RpgArt.Companion.Glow(6, 3, 26, 0xFFDCA0),
        "sk_cachot_6" to RpgArt.Companion.Glow(6, 3, 26, 0xFFDCA0),
        "sk_cuisines_4" to RpgArt.Companion.Glow(32, 90, 34, 0xFFC878),
        "sk_bourg_jour_19" to RpgArt.Companion.Glow(20, 10, 0, 0xFFF2E0),
        "sk_bourg_jour_22" to RpgArt.Companion.Glow(20, 10, 0, 0xFFF2E0),
        "sk_bourg_jour_25" to RpgArt.Companion.Glow(20, 10, 0, 0xFFF2E0),
        "sk_bourg_nuit_18" to RpgArt.Companion.Glow(20, 10, 34, 0xFFF2E0),
        "sk_bourg_nuit_21" to RpgArt.Companion.Glow(20, 10, 34, 0xFFF2E0),
        "sk_bourg_nuit_24" to RpgArt.Companion.Glow(20, 10, 34, 0xFFF2E0),
        "sk_bourg_neige_17" to RpgArt.Companion.Glow(20, 10, 30, 0xFFF2E0),
        "sk_bourg_neige_20" to RpgArt.Companion.Glow(20, 10, 30, 0xFFF2E0),
        "sk_bourg_neige_23" to RpgArt.Companion.Glow(20, 10, 30, 0xFFF2E0),
        "sk_rue_de_la_ville_22" to RpgArt.Companion.Glow(21, 8, 30, 0xFFF2E0),
        "sk_rue_de_la_ville_26" to RpgArt.Companion.Glow(21, 8, 30, 0xFFF2E0),
        "sk_ville_morte_18" to RpgArt.Companion.Glow(26, 38, 30, 0xFFC878),
        "sk_ville_cyber_19" to RpgArt.Companion.Glow(21, 8, 30, 0xFFF2E0),
        "sk_ville_cyber_22" to RpgArt.Companion.Glow(21, 8, 30, 0xFFF2E0),
        "sk_ville_fantome_14" to RpgArt.Companion.Glow(16, 16, 16, 0xFFDCA0),
        "sk_ville_fantome_16" to RpgArt.Companion.Glow(7, 3, 16, 0xFFDCA0),
        "sk_ville_fantome_19" to RpgArt.Companion.Glow(16, 16, 16, 0xFFDCA0),
        "sk_antre_sorciere_1" to RpgArt.Companion.Glow(56, 109, 34, 0xFFC878),
        "sk_antre_sorciere_4" to RpgArt.Companion.Glow(12, 4, 18, 0xFFDCA0),
        "sk_antre_sorciere_8" to RpgArt.Companion.Glow(15, 12, 26, 0xFFC878),
        "sk_antre_sorciere_11" to RpgArt.Companion.Glow(12, 4, 18, 0xFFDCA0))

    private fun prairieEte() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_prairie_ete_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_prairie_ete_2", 0.03f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_3", 0.06f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_4", 0.1f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_5", 0.14f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_6", 0.2f, 0f, 2),
            RpgArt.Layer("sk_prairie_ete_33", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_prairie_ete_7"), 1500, intArrayOf(), 0.35f, 7, 98, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_8"), 1500, intArrayOf(), 0.35f, 7, 130, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_9"), 1500, intArrayOf(), 0.35f, 7, 40, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_10"), 1500, intArrayOf(), 0.35f, 7, 130, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_11"), 1500, intArrayOf(), 0.35f, 7, 41, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_12"), 1500, intArrayOf(), 0.35f, 7, 10, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_13"), 876, intArrayOf(), 0.35f, 7, 96, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_14"), 876, intArrayOf(), 0.35f, 7, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_15"), 876, intArrayOf(), 0.35f, 7, 81, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_16"), 876, intArrayOf(), 0.35f, 7, 102, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_17"), 876, intArrayOf(), 0.35f, 7, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_18"), 876, intArrayOf(), 0.35f, 7, 39, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_19"), 876, intArrayOf(), 0.35f, 7, 80, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_20"), 876, intArrayOf(), 0.35f, 7, 53, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_21"), 876, intArrayOf(), 0.35f, 7, 51, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_22"), 1100, intArrayOf(), 1f, 7, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_23"), 1600, intArrayOf(), 1f, 7, 30, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_24"), 700, intArrayOf(), 1f, 7, 13, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_25"), 876, intArrayOf(), 1f, 7, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_26"), 876, intArrayOf(), 1f, 7, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_27"), 876, intArrayOf(), 1f, 7, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_28"), 876, intArrayOf(), 1f, 7, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_29"), 876, intArrayOf(), 1f, 7, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_30"), 876, intArrayOf(), 1f, 7, 26, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_31"), 876, intArrayOf(), 1f, 7, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_32"), 876, intArrayOf(), 1f, 7, 68, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_ete_34"), 1300, intArrayOf(), 1f, 8, 15, fps = 8f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_35"), 1100, intArrayOf(455), 1f, 8, 8, fps = 6f, lift = 34, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_36"), 1100, intArrayOf(86), 1f, 8, 10, fps = 6f, lift = 42, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_37"), 1100, intArrayOf(765), 1f, 8, 8, fps = 12f, lift = 24, grain = 1, fly = 10f, bob = 4f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_38"), 1500, intArrayOf(308), 1f, 8, 14, fps = 9f, lift = 60, grain = 1, fly = 30f, bob = 3f),
            RpgArt.Prop(arrayOf("sk_prairie_ete_39"), 876, intArrayOf(), 1f, 8, 36, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_40"), 876, intArrayOf(), 1f, 8, 49, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_ete_41"), 876, intArrayOf(), 1f, 8, 43, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "prairie_ete", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(11, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(47, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(76, intArrayOf(19, 20), intArrayOf(0, 35)),
                RpgArt.Group(20, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(23, 24), intArrayOf(0, 17)),
                RpgArt.Group(66, intArrayOf(25), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(96, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(5, 5), intArrayOf(0, 12)),
                RpgArt.Group(128, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(128, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(122, intArrayOf(6, 7), intArrayOf(0, 82)),
                RpgArt.Group(79, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(131, intArrayOf(9, 10), intArrayOf(0, 86)),
                RpgArt.Group(37, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(78, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(85, intArrayOf(13, 14), intArrayOf(0, 36)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(34, intArrayOf(31), intArrayOf(0)),
                RpgArt.Group(47, intArrayOf(32), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(33), intArrayOf(0))))))

    private fun jour() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_jour_0", 0f, 0f, 2),
            RpgArt.Layer("sk_jour_1", 0.03f, 1f, 2),
            RpgArt.Layer("sk_jour_2", 0.12f, 0f, 2),
            RpgArt.Layer("sk_jour_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_jour_3"), 1200, intArrayOf(), 0.35f, 3, 130, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_4"), 1200, intArrayOf(), 0.35f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_5"), 1200, intArrayOf(), 0.35f, 3, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_6"), 876, intArrayOf(), 0.35f, 3, 106, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_7"), 876, intArrayOf(), 0.35f, 3, 81, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_8"), 876, intArrayOf(), 0.35f, 3, 41, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_9"), 876, intArrayOf(), 0.35f, 3, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_10"), 876, intArrayOf(), 0.35f, 3, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_11"), 876, intArrayOf(), 0.35f, 3, 60, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_12"), 876, intArrayOf(), 0.35f, 3, 33, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_jour_13"), 1500, intArrayOf(), 1f, 3, 35, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_14"), 1500, intArrayOf(), 1f, 3, 30, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_15"), 900, intArrayOf(), 1f, 3, 13, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_16"), 876, intArrayOf(), 1f, 3, 48, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_17"), 876, intArrayOf(), 1f, 3, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_18"), 876, intArrayOf(), 1f, 3, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_19"), 876, intArrayOf(), 1f, 3, 31, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_21"), 1100, intArrayOf(426), 1f, 4, 10, fps = 6f, lift = 38, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_jour_22"), 1100, intArrayOf(955), 1f, 4, 8, fps = 6f, lift = 46, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_jour_23"), 1500, intArrayOf(210), 1f, 4, 18, fps = 7f, lift = 62, grain = 1, fly = 24f, bob = 3f),
            RpgArt.Prop(arrayOf("sk_jour_24"), 876, intArrayOf(), 1f, 4, 48, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_jour_25"), 876, intArrayOf(), 1f, 4, 49, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "jour", sky = 0xFF70E3CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(33, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(46, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(47, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(16), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(128, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(104, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(106, intArrayOf(4, 5), intArrayOf(0, 67)),
                RpgArt.Group(69, intArrayOf(6, 7), intArrayOf(0, 28)),
                RpgArt.Group(80, intArrayOf(8, 9), intArrayOf(0, 48)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(46, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(47, intArrayOf(21), intArrayOf(0))))))

    private fun fete() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_fete_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_fete_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_fete_2", 0.03f, 0f, 2),
            RpgArt.Layer("sk_fete_3", 0.06f, 0f, 2),
            RpgArt.Layer("sk_fete_4", 0.1f, 0f, 2),
            RpgArt.Layer("sk_fete_5", 0.14f, 0f, 2),
            RpgArt.Layer("sk_fete_6", 0.2f, 0f, 2),
            RpgArt.Layer("sk_fete_30", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_fete_7"), 1500, intArrayOf(), 0.35f, 7, 98, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_8"), 1500, intArrayOf(), 0.35f, 7, 50, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_9"), 1500, intArrayOf(), 0.35f, 7, 98, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_10"), 1500, intArrayOf(), 0.35f, 7, 98, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_11"), 1500, intArrayOf(), 0.35f, 7, 50, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_12"), 876, intArrayOf(), 0.35f, 7, 96, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_13"), 876, intArrayOf(), 0.35f, 7, 79, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_14"), 876, intArrayOf(), 0.35f, 7, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_15"), 876, intArrayOf(), 0.35f, 7, 39, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_16"), 876, intArrayOf(), 0.35f, 7, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_17"), 876, intArrayOf(), 0.35f, 7, 60, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fete_18"), 1600, intArrayOf(), 1f, 7, 38, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_19"), 1600, intArrayOf(), 1f, 7, 29, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_20"), 1600, intArrayOf(), 1f, 7, 31, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_21"), 1600, intArrayOf(), 1f, 7, 30, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_22"), 1600, intArrayOf(), 1f, 7, 28, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_23"), 1600, intArrayOf(), 1f, 7, 35, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_24"), 1600, intArrayOf(), 1f, 7, 46, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_25"), 1600, intArrayOf(), 1f, 7, 30, fps = 7f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_26"), 1100, intArrayOf(), 1f, 7, 9, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_27"), 876, intArrayOf(), 1f, 7, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_28"), 876, intArrayOf(), 1f, 7, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_29"), 876, intArrayOf(), 1f, 7, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fete_31"), 1400, intArrayOf(310), 1f, 8, 18, fps = 7f, lift = 61, grain = 1, fly = 24f, bob = 3f),
            RpgArt.Prop(arrayOf("sk_fete_32"), 1100, intArrayOf(855), 1f, 8, 8, fps = 6f, lift = 40, grain = 1, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "fete", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(36, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(60, intArrayOf(12, 13), intArrayOf(0, 31)),
                RpgArt.Group(7, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(59, intArrayOf(14, 15), intArrayOf(0, 33)),
                RpgArt.Group(33, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(44, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(47, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(71, intArrayOf(21, 22), intArrayOf(0, 24)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(96, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(94, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(105, intArrayOf(6, 7), intArrayOf(0, 64)),
                RpgArt.Group(66, intArrayOf(8, 9), intArrayOf(0, 26)),
                RpgArt.Group(58, intArrayOf(10), intArrayOf(0))))))

    private fun cabaret() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cabaret_0", 1f, 0f, 1),
            RpgArt.Layer("sk_cabaret_22", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cabaret_1"), 900, intArrayOf(), 1f, 1, 114, fps = 0f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_2"), 900, intArrayOf(), 1f, 1, 118, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_3"), 900, intArrayOf(), 1f, 1, 28, fps = 0f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_4"), 900, intArrayOf(), 1f, 1, 31, fps = 0f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_5"), 900, intArrayOf(), 1f, 1, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_6"), 900, intArrayOf(), 1f, 1, 33, fps = 8f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_7"), 900, intArrayOf(), 1f, 1, 29, fps = 8f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_8"), 900, intArrayOf(), 1f, 1, 55, fps = 0f, lift = 54, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_9"), 900, intArrayOf(), 1f, 1, 39, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_10"), 900, intArrayOf(), 1f, 1, 18, fps = 0f, lift = 26, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_11"), 900, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_12"), 900, intArrayOf(), 1f, 1, 34, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_13"), 900, intArrayOf(), 1f, 1, 94, fps = 0f, lift = 42, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_14"), 900, intArrayOf(), 1f, 1, 94, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_15"), 900, intArrayOf(), 1f, 1, 23, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_16"), 900, intArrayOf(), 1f, 1, 24, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_17"), 900, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_18"), 900, intArrayOf(), 1f, 1, 21, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_19"), 900, intArrayOf(), 1f, 1, 60, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_20"), 900, intArrayOf(), 1f, 1, 41, fps = 6f, lift = 17, grain = 1),
            RpgArt.Prop(arrayOf("sk_cabaret_21"), 900, intArrayOf(), 1f, 1, 48, fps = 8f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "cabaret", sky = 0xFF381D28.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(157, intArrayOf(2, 1, 0, 5, 6, 3, 4), intArrayOf(0, 1, 3, 28, 70, 92, 125)),
                RpgArt.Group(61, intArrayOf(11, 7, 10, 8, 9), intArrayOf(0, 4, 17, 24, 36)),
                RpgArt.Group(92, intArrayOf(12, 13, 16, 14, 16, 15, 16), intArrayOf(0, 0, 3, 16, 39, 58, 75)),
                RpgArt.Group(78, intArrayOf(17, 18, 19), intArrayOf(0, 20, 24)),
                RpgArt.Group(104, intArrayOf(7, 10, 8, 9, 10), intArrayOf(0, 52, 58, 70, 90)),
                RpgArt.Group(46, intArrayOf(20), intArrayOf(0))))))

    private fun plage() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_plage_0", 0.03f, 0f, 2),
            RpgArt.Layer("sk_plage_1", 0.05f, 1f, 2),
            RpgArt.Layer("sk_plage_29", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_plage_2"), 1000, intArrayOf(), 0.35f, 2, 82, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_3"), 1000, intArrayOf(), 0.35f, 2, 82, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_4"), 876, intArrayOf(), 0.35f, 2, 112, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_5"), 876, intArrayOf(), 0.35f, 2, 100, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_6"), 876, intArrayOf(), 0.35f, 2, 32, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_7"), 876, intArrayOf(), 0.35f, 2, 147, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_8"), 876, intArrayOf(), 0.35f, 2, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_9"), 876, intArrayOf(), 0.35f, 2, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_10"), 876, intArrayOf(), 0.35f, 2, 72, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_plage_11"), 1500, intArrayOf(), 1f, 2, 69, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_12"), 1500, intArrayOf(), 1f, 2, 69, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_13"), 1500, intArrayOf(), 1f, 2, 41, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_14"), 1500, intArrayOf(), 1f, 2, 17, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_15"), 1500, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_16"), 1500, intArrayOf(), 1f, 2, 42, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_17"), 1500, intArrayOf(), 1f, 2, 22, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_18"), 1500, intArrayOf(), 1f, 2, 19, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_19"), 1500, intArrayOf(), 1f, 2, 22, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_20"), 1500, intArrayOf(), 1f, 2, 36, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_21"), 1500, intArrayOf(), 1f, 2, 23, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_22"), 1500, intArrayOf(), 1f, 2, 23, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_23"), 1500, intArrayOf(), 1f, 2, 42, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_24"), 1500, intArrayOf(), 1f, 2, 35, fps = 6f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_25"), 876, intArrayOf(), 1f, 2, 48, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_26"), 876, intArrayOf(), 1f, 2, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_27"), 876, intArrayOf(), 1f, 2, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_28"), 876, intArrayOf(), 1f, 2, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_30"), 1100, intArrayOf(), 1f, 3, 12, fps = 8f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_plage_31"), 1300, intArrayOf(410), 1f, 3, 18, fps = 7f, lift = 62, grain = 1, fly = 24f, bob = 3f),
            RpgArt.Prop(arrayOf("sk_plage_32"), 876, intArrayOf(), 1f, 3, 28, fps = 0f, lift = -4, grain = 1)),
        weather = RpgArt.NONE, skin = "plage", sky = 0xFF000050.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(40, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(9, 15), intArrayOf(0, 2)),
                RpgArt.Group(17, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(62, intArrayOf(11, 17), intArrayOf(0, 42)),
                RpgArt.Group(34, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(12, 22), intArrayOf(0, 19)),
                RpgArt.Group(21, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(78, intArrayOf(10, 21), intArrayOf(0, 38)),
                RpgArt.Group(46, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(26), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(80, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(80, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(80, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(110, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(119, intArrayOf(3, 4), intArrayOf(0, 89)),
                RpgArt.Group(174, intArrayOf(5, 6), intArrayOf(0, 133)),
                RpgArt.Group(45, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(70, intArrayOf(8), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(26, intArrayOf(29), intArrayOf(0))))))

    private fun thermes() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_thermes_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_thermes_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_thermes_2", 0.03f, 0f, 2),
            RpgArt.Layer("sk_thermes_3", 0.06f, 0f, 2),
            RpgArt.Layer("sk_thermes_4", 0.1f, 0f, 2),
            RpgArt.Layer("sk_thermes_5", 0.14f, 0f, 2),
            RpgArt.Layer("sk_thermes_6", 0.2f, 0f, 2),
            RpgArt.Layer("sk_thermes_22", 1f, 0f, 1),
            RpgArt.Layer("sk_thermes_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_thermes_7"), 900, intArrayOf(), 0.35f, 7, 37, fps = 0f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_8"), 900, intArrayOf(), 0.35f, 7, 58, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_9"), 876, intArrayOf(), 0.35f, 7, 91, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_10"), 876, intArrayOf(), 0.35f, 7, 111, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_11"), 876, intArrayOf(), 0.35f, 7, 54, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_12"), 876, intArrayOf(), 0.35f, 7, 47, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_13"), 876, intArrayOf(), 0.35f, 7, 46, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_14"), 876, intArrayOf(), 0.35f, 7, 79, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_15"), 876, intArrayOf(), 0.35f, 7, 40, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_16"), 876, intArrayOf(), 0.35f, 7, 64, fps = 0f, lift = 28, grain = 2),
            RpgArt.Prop(arrayOf("sk_thermes_17"), 900, intArrayOf(), 1f, 7, 19, fps = 6f, lift = 10, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_18"), 900, intArrayOf(), 1f, 7, 21, fps = 6f, lift = 10, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_19"), 900, intArrayOf(), 1f, 7, 24, fps = 6f, lift = 10, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_20"), 900, intArrayOf(), 1f, 7, 25, fps = 6f, lift = 10, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_21"), 900, intArrayOf(), 1f, 7, 28, fps = 6f, lift = 10, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_23"), 900, intArrayOf(), 1f, 8, 54, fps = 0f, lift = 29, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_24"), 900, intArrayOf(), 1f, 8, 54, fps = 0f, lift = 29, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_26"), 900, intArrayOf(), 1f, 9, 102, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_27"), 900, intArrayOf(), 1f, 9, 45, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_28"), 900, intArrayOf(), 1f, 9, 15, fps = 8f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_thermes_29"), 1100, intArrayOf(406), 1f, 9, 11, fps = 12f, lift = 40, grain = 1, fly = 16f, bob = 5f),
            RpgArt.Prop(arrayOf("sk_thermes_30"), 1100, intArrayOf(806), 1f, 9, 10, fps = 6f, lift = 48, grain = 1, fly = 7f, bob = 6f)),
        weather = RpgArt.NONE, skin = "thermes", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(17, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(100, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(18), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(35, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(56, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(89, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(145, intArrayOf(3, 4), intArrayOf(0, 93)),
                RpgArt.Group(76, intArrayOf(5, 6), intArrayOf(0, 32)),
                RpgArt.Group(103, intArrayOf(7, 8), intArrayOf(0, 65)),
                RpgArt.Group(62, intArrayOf(9), intArrayOf(0))))))

    private fun hiver() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_hiver_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_hiver_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_hiver_2", 0.03f, 0f, 2),
            RpgArt.Layer("sk_hiver_3", 0.06f, 0f, 2),
            RpgArt.Layer("sk_hiver_4", 0.1f, 0f, 2),
            RpgArt.Layer("sk_hiver_5", 0.14f, 0f, 2),
            RpgArt.Layer("sk_hiver_6", 0.2f, 0f, 2),
            RpgArt.Layer("sk_hiver_33", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_hiver_7"), 1000, intArrayOf(), 0.35f, 7, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_8"), 1000, intArrayOf(), 0.35f, 7, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_9"), 1000, intArrayOf(), 0.35f, 7, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_10"), 1000, intArrayOf(), 0.35f, 7, 27, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_11"), 876, intArrayOf(), 0.35f, 7, 51, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_12"), 876, intArrayOf(), 0.35f, 7, 51, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_13"), 876, intArrayOf(), 0.35f, 7, 102, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_14"), 876, intArrayOf(), 0.35f, 7, 66, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_15"), 876, intArrayOf(), 0.35f, 7, 79, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_16"), 876, intArrayOf(), 0.35f, 7, 110, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_17"), 876, intArrayOf(), 0.35f, 7, 166, fps = 0f, lift = -3, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_18"), 876, intArrayOf(), 0.35f, 7, 25, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_19"), 876, intArrayOf(), 0.35f, 7, 27, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_20"), 1300, intArrayOf(), 1f, 7, 44, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_21"), 876, intArrayOf(), 1f, 7, 32, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_22"), 876, intArrayOf(), 1f, 7, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_23"), 876, intArrayOf(), 1f, 7, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_24"), 876, intArrayOf(), 1f, 7, 77, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_25"), 876, intArrayOf(), 1f, 7, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_26"), 876, intArrayOf(), 1f, 7, 31, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_27"), 876, intArrayOf(), 1f, 7, 26, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_28"), 876, intArrayOf(), 1f, 7, 38, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_29"), 876, intArrayOf(), 1f, 7, 73, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_30"), 876, intArrayOf(), 1f, 7, 107, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_31"), 876, intArrayOf(), 1f, 7, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_32"), 876, intArrayOf(), 1f, 7, 56, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_hiver_34"), 876, intArrayOf(), 1f, 8, 34, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_35"), 876, intArrayOf(), 1f, 8, 54, fps = 0f, lift = -5, grain = 1),
            RpgArt.Prop(arrayOf("sk_hiver_36"), 876, intArrayOf(), 1f, 8, 28, fps = 0f, lift = -5, grain = 1)),
        weather = RpgArt.SNOW, skin = "hiver", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(42, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(62, intArrayOf(14, 15), intArrayOf(0, 21)),
                RpgArt.Group(51, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(98, intArrayOf(17, 18), intArrayOf(0, 65)),
                RpgArt.Group(29, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(71, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(105, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(54, intArrayOf(25), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(44, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(83, intArrayOf(4, 5), intArrayOf(0, 34)),
                RpgArt.Group(100, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(64, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(108, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(164, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(12), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(32, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(28), intArrayOf(0))))))

    private fun courSuccubes() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cour_succubes_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_cour_succubes_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_cour_succubes_4", 0.05f, 0f, 2),
            RpgArt.Layer("sk_cour_succubes_5", 0.1f, 0f, 2),
            RpgArt.Layer("sk_cour_succubes_6", 0.16f, 0f, 2),
            RpgArt.Layer("sk_cour_succubes_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cour_succubes_2"), 1100, intArrayOf(666), 0.03f, 2, 31, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_3"), 1100, intArrayOf(198), 0.03f, 2, 35, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_7"), 1400, intArrayOf(), 0.2f, 5, 54, fps = 6f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_8"), 1400, intArrayOf(), 0.25f, 5, 68, fps = 6f, lift = 48, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_9"), 876, intArrayOf(), 0.35f, 5, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_10"), 1400, intArrayOf(), 1f, 5, 61, fps = 6f, lift = -2, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_11"), 1400, intArrayOf(), 1f, 5, 36, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_12"), 1400, intArrayOf(), 1f, 5, 51, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_13"), 1400, intArrayOf(), 1f, 5, 43, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_14"), 1400, intArrayOf(), 1f, 5, 54, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_15"), 1400, intArrayOf(), 1f, 5, 38, fps = 6f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_16"), 1400, intArrayOf(), 1f, 5, 86, fps = 6f, lift = 16, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_17"), 876, intArrayOf(), 1f, 5, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_18"), 876, intArrayOf(), 1f, 5, 52, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_19"), 876, intArrayOf(), 1f, 5, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_20"), 876, intArrayOf(), 1f, 5, 70, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_21"), 876, intArrayOf(), 1f, 5, 69, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_22"), 876, intArrayOf(), 1f, 5, 58, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_23"), 876, intArrayOf(), 1f, 5, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_24"), 876, intArrayOf(), 1f, 5, 41, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cour_succubes_26"), 876, intArrayOf(), 1f, 6, 28, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_cour_succubes_27"), 876, intArrayOf(), 1f, 6, 18, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.EMBERS, skin = "cour_succubes", sky = 0xFF2A3D46.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(59, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(49, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(84, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(50, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(68, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(56, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(71, intArrayOf(18, 19), intArrayOf(0, 32)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(52, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(4), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(26, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(21), intArrayOf(0))))))

    private fun prairieB() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_prairie_b_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_prairie_b_2", 0.06f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_3", 0.1f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_4", 0.14f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_5", 0.18f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_6", 0.22f, 0f, 2),
            RpgArt.Layer("sk_prairie_b_29", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_prairie_b_7"), 876, intArrayOf(), 0.35f, 7, 122, fps = 0f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_8"), 876, intArrayOf(), 0.35f, 7, 50, fps = 0f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_9"), 876, intArrayOf(), 0.35f, 7, 50, fps = 0f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_10"), 876, intArrayOf(), 0.35f, 7, 75, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_11"), 876, intArrayOf(), 0.35f, 7, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_12"), 876, intArrayOf(), 0.35f, 7, 13, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_13"), 876, intArrayOf(), 0.25f, 7, 48, fps = 8f, lift = 32, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_14"), 876, intArrayOf(), 0.35f, 7, 96, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_15"), 876, intArrayOf(), 0.35f, 7, 111, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_16"), 876, intArrayOf(), 0.35f, 7, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_17"), 876, intArrayOf(), 0.35f, 7, 102, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_18"), 876, intArrayOf(), 0.35f, 7, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_19"), 876, intArrayOf(), 0.35f, 7, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_20"), 876, intArrayOf(), 0.35f, 7, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_21"), 876, intArrayOf(), 0.35f, 7, 53, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_22"), 876, intArrayOf(), 0.35f, 7, 106, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_prairie_b_23"), 876, intArrayOf(), 1f, 7, 50, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_24"), 876, intArrayOf(), 1f, 7, 42, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_25"), 876, intArrayOf(), 1f, 7, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_26"), 876, intArrayOf(), 1f, 7, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_27"), 876, intArrayOf(), 1f, 7, 52, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_28"), 876, intArrayOf(), 1f, 7, 67, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_30"), 876, intArrayOf(), 1f, 8, 42, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_prairie_b_31"), 876, intArrayOf(), 1f, 8, 50, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "prairie_b", sky = 0xFFD1B77A.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(48, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(18, 19), intArrayOf(0, 36)),
                RpgArt.Group(50, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(65, intArrayOf(21), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(120, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(120, intArrayOf(6, 5, 1, 2), intArrayOf(0, 25, 37, 72)),
                RpgArt.Group(94, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(137, intArrayOf(8, 9), intArrayOf(0, 97)),
                RpgArt.Group(100, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(91, intArrayOf(11, 12), intArrayOf(0, 51)),
                RpgArt.Group(79, intArrayOf(13, 14), intArrayOf(0, 28)),
                RpgArt.Group(104, intArrayOf(15), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(40, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(23), intArrayOf(0))))))

    private fun ferme() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ferme_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_ferme_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_ferme_2", 0.0533333f, 0f, 2),
            RpgArt.Layer("sk_ferme_3", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_ferme_4", 0.12f, 0f, 2),
            RpgArt.Layer("sk_ferme_5", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_ferme_6", 0.186667f, 0f, 2),
            RpgArt.Layer("sk_ferme_9", 0.22f, 0f, 2),
            RpgArt.Layer("sk_ferme_30", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ferme_7"), 876, intArrayOf(), 0.35f, 7, 122, fps = 0f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_8"), 876, intArrayOf(), 0.35f, 7, 55, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_10"), 876, intArrayOf(), 0.35f, 8, 41, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_11"), 876, intArrayOf(), 0.35f, 8, 25, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_12"), 876, intArrayOf(), 0.35f, 8, 13, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_13"), 876, intArrayOf(), 0.35f, 8, 10, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_14"), 876, intArrayOf(), 0.35f, 8, 43, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_15"), 876, intArrayOf(), 0.35f, 8, 43, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_16"), 876, intArrayOf(), 0.35f, 8, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_17"), 876, intArrayOf(), 0.35f, 8, 80, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_18"), 876, intArrayOf(), 0.35f, 8, 81, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_19"), 876, intArrayOf(), 0.35f, 8, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_20"), 876, intArrayOf(), 0.35f, 8, 106, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_21"), 876, intArrayOf(), 0.35f, 8, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_22"), 876, intArrayOf(), 0.35f, 8, 31, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_23"), 876, intArrayOf(), 0.35f, 8, 171, fps = 0f, lift = 1, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_24"), 876, intArrayOf(), 1f, 8, 49, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_25"), 876, intArrayOf(), 1f, 8, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_26"), 876, intArrayOf(), 1f, 8, 33, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_27"), 876, intArrayOf(), 1f, 8, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_28"), 876, intArrayOf(), 1f, 8, 66, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_29"), 876, intArrayOf(), 1f, 8, 88, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ferme_31"), 876, intArrayOf(), 1f, 9, 16, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_32"), 876, intArrayOf(), 1f, 9, 9, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_ferme_33"), 1100, intArrayOf(185), 1f, 9, 8, fps = 6f, lift = 38, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_ferme_34"), 876, intArrayOf(), 1f, 9, 45, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "ferme", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(21, intArrayOf(23, 22), intArrayOf(0, 6)),
                RpgArt.Group(47, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(31, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(64, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(86, intArrayOf(21), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(39, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(78, intArrayOf(3, 1), intArrayOf(0, 25)),
                RpgArt.Group(20, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(181, intArrayOf(4, 5, 0, 7, 6), intArrayOf(0, 11, 15, 85, 140)),
                RpgArt.Group(78, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(107, intArrayOf(10, 11), intArrayOf(0, 66)),
                RpgArt.Group(133, intArrayOf(12, 13), intArrayOf(0, 92)),
                RpgArt.Group(29, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(169, intArrayOf(15), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(25), intArrayOf(0))))))

    private fun foretSombre() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_sombre_0", 0.05f, 0f, 2),
            RpgArt.Layer("sk_foret_sombre_21", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_sombre_1"), 876, intArrayOf(), 0.35f, 1, 110, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_2"), 876, intArrayOf(), 0.35f, 1, 110, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_3"), 876, intArrayOf(), 0.35f, 1, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_4"), 876, intArrayOf(), 0.35f, 1, 16, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_5"), 876, intArrayOf(), 0.35f, 1, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_6"), 876, intArrayOf(), 0.35f, 1, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_7"), 876, intArrayOf(), 0.35f, 1, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_8"), 876, intArrayOf(), 0.35f, 1, 106, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_9"), 876, intArrayOf(), 0.35f, 1, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_10"), 876, intArrayOf(), 0.35f, 1, 167, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_11"), 876, intArrayOf(), 0.35f, 1, 53, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_12"), 876, intArrayOf(), 1f, 1, 37, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_13"), 876, intArrayOf(), 1f, 1, 26, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_14"), 876, intArrayOf(), 1f, 1, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_15"), 876, intArrayOf(), 1f, 1, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_16"), 876, intArrayOf(), 1f, 1, 29, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_17"), 876, intArrayOf(), 1f, 1, 79, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_18"), 876, intArrayOf(), 1f, 1, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_19"), 876, intArrayOf(), 1f, 1, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_20"), 876, intArrayOf(), 1f, 1, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_sombre_22"), 876, intArrayOf(), 1f, 2, 15, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_23"), 1100, intArrayOf(126), 1f, 2, 10, fps = 6f, lift = 46, grain = 1, fly = 7f, bob = 6f),
            RpgArt.Prop(arrayOf("sk_foret_sombre_24"), 876, intArrayOf(), 1f, 2, 45, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_sombre_25"), 876, intArrayOf(), 1f, 2, 25, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "foret_sombre", sky = 0xFF1B3237.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(35, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(72, intArrayOf(18, 19), intArrayOf(0, 32)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(108, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(44, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(108, intArrayOf(1, 3), intArrayOf(0, 17)),
                RpgArt.Group(45, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(82, intArrayOf(5, 6), intArrayOf(0, 42)),
                RpgArt.Group(104, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(165, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(10), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(23), intArrayOf(0))))))

    private fun foretBrume() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_brume_0", 0.02f, 0f, 1),
            RpgArt.Layer("sk_foret_brume_1", 0.0866667f, 0f, 1),
            RpgArt.Layer("sk_foret_brume_2", 0.153333f, 0f, 1),
            RpgArt.Layer("sk_foret_brume_3", 0.22f, 0f, 2),
            RpgArt.Layer("sk_foret_brume_21", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_brume_4"), 876, intArrayOf(), 0.35f, 4, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_5"), 876, intArrayOf(), 0.35f, 4, 91, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_6"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_7"), 876, intArrayOf(), 0.35f, 4, 54, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_8"), 876, intArrayOf(), 0.35f, 4, 111, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_9"), 876, intArrayOf(), 0.35f, 4, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_10"), 876, intArrayOf(), 0.35f, 4, 144, fps = 0f, lift = 1, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_11"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_12"), 876, intArrayOf(), 1f, 4, 34, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_13"), 876, intArrayOf(), 1f, 4, 42, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_14"), 876, intArrayOf(), 1f, 4, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_15"), 876, intArrayOf(), 1f, 4, 61, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_16"), 876, intArrayOf(), 1f, 4, 26, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_17"), 876, intArrayOf(), 1f, 4, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_18"), 876, intArrayOf(), 1f, 4, 25, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_19"), 876, intArrayOf(), 1f, 4, 68, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_brume_20"), 876, intArrayOf(), 1f, 4, 88, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_brume_22"), 876, intArrayOf(), 1f, 5, 45, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "foret_brume", sky = 0xFF9FC0C2.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(40, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(59, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(86, intArrayOf(16), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(63, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(89, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(84, intArrayOf(2, 3), intArrayOf(0, 31)),
                RpgArt.Group(109, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(142, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(17), intArrayOf(0))))))

    private fun sousBois() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_sous_bois_0", 0.02f, 0f, 2, rest = 2),
            RpgArt.Layer("sk_sous_bois_1", 0.12f, 0f, 2),
            RpgArt.Layer("sk_sous_bois_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_sous_bois_17", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_sous_bois_3"), 876, intArrayOf(), 0.35f, 3, 80, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_4"), 876, intArrayOf(), 0.35f, 3, 89, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_5"), 876, intArrayOf(), 0.35f, 3, 81, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_6"), 876, intArrayOf(), 0.35f, 3, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_7"), 876, intArrayOf(), 0.35f, 3, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_8"), 876, intArrayOf(), 0.35f, 3, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_9"), 876, intArrayOf(), 0.35f, 3, 102, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_sous_bois_10"), 876, intArrayOf(), 1f, 3, 36, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_11"), 876, intArrayOf(), 1f, 3, 24, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_12"), 876, intArrayOf(), 1f, 3, 42, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_13"), 876, intArrayOf(), 1f, 3, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_14"), 876, intArrayOf(), 1f, 3, 41, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_15"), 876, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_16"), 876, intArrayOf(), 1f, 3, 31, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_18"), 876, intArrayOf(), 1f, 4, 42, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_sous_bois_19"), 876, intArrayOf(), 1f, 4, 50, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "sous_bois", sky = 0xFF3B3036.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(13), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(78, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(87, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(107, intArrayOf(2, 3), intArrayOf(0, 67)),
                RpgArt.Group(63, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(54, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(100, intArrayOf(6), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(40, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(15), intArrayOf(0))))))

    private fun vieuxChateau() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_vieux_chateau_0", 0.05f, 0f, 2),
            RpgArt.Layer("sk_vieux_chateau_10", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_vieux_chateau_1"), 876, intArrayOf(), 0.35f, 1, 58, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_2"), 876, intArrayOf(), 0.35f, 1, 14, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_3"), 876, intArrayOf(), 0.35f, 1, 13, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_4"), 876, intArrayOf(), 0.35f, 1, 16, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_5"), 876, intArrayOf(), 0.35f, 1, 13, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_6"), 876, intArrayOf(), 0.35f, 1, 19, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_7"), 876, intArrayOf(), 1f, 1, 36, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_8"), 876, intArrayOf(), 1f, 1, 35, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_vieux_chateau_9"), 876, intArrayOf(), 1f, 1, 20, fps = 8f, lift = 13, grain = 1)),
        weather = RpgArt.NONE, skin = "vieux_chateau", sky = 0xFF0F2229.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(33, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(8), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(12, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(2, 5, 3), intArrayOf(0, 15, 30)),
                RpgArt.Group(69, intArrayOf(0, 4), intArrayOf(0, 58))))))

    private fun chateauGothique() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_chateau_gothique_0", 0.05f, 0f, 2),
            RpgArt.Layer("sk_chateau_gothique_7", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_chateau_gothique_1"), 876, intArrayOf(), 0.35f, 1, 39, fps = 8f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_2"), 876, intArrayOf(), 0.35f, 1, 29, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_3"), 876, intArrayOf(), 1f, 1, 50, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_4"), 876, intArrayOf(), 1f, 1, 11, fps = 10f, lift = 18, grain = 1),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_5"), 876, intArrayOf(), 1f, 1, 11, fps = 10f, lift = 18, grain = 1),
            RpgArt.Prop(arrayOf("sk_chateau_gothique_6"), 876, intArrayOf(), 1f, 1, 24, fps = 8f, lift = 14, grain = 1)),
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

    private fun foretHantee() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_hantee_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_foret_hantee_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_foret_hantee_4", 0.22f, 0f, 2),
            RpgArt.Layer("sk_foret_hantee_28", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_hantee_2"), 1100, intArrayOf(659), 0.03f, 2, 17, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_3"), 1100, intArrayOf(202), 0.03f, 2, 42, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_5"), 876, intArrayOf(), 0.35f, 3, 13, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_6"), 876, intArrayOf(), 0.35f, 3, 14, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_7"), 876, intArrayOf(), 0.35f, 3, 13, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_8"), 876, intArrayOf(), 0.35f, 3, 16, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_9"), 876, intArrayOf(), 0.35f, 3, 13, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_10"), 876, intArrayOf(), 0.35f, 3, 45, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_11"), 876, intArrayOf(), 0.35f, 3, 26, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_12"), 876, intArrayOf(), 0.35f, 3, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_13"), 876, intArrayOf(), 0.35f, 3, 89, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_14"), 876, intArrayOf(), 0.35f, 3, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_15"), 876, intArrayOf(), 0.35f, 3, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_16"), 876, intArrayOf(), 0.35f, 3, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_17"), 876, intArrayOf(), 0.35f, 3, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_18"), 876, intArrayOf(), 1f, 3, 28, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_19"), 876, intArrayOf(), 1f, 3, 41, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_20"), 876, intArrayOf(), 1f, 3, 44, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_21"), 876, intArrayOf(), 1f, 3, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_22"), 876, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_23"), 876, intArrayOf(), 1f, 3, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_24"), 876, intArrayOf(), 1f, 3, 52, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_25"), 876, intArrayOf(), 1f, 3, 75, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_26"), 876, intArrayOf(), 1f, 3, 61, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_27"), 876, intArrayOf(), 1f, 3, 54, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_hantee_29"), 876, intArrayOf(), 1f, 4, 45, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_hantee_30"), 876, intArrayOf(), 1f, 4, 35, fps = 0f, lift = -5, grain = 1)),
        weather = RpgArt.MIST, skin = "foret_hantee", sky = 0xFF000000.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(26, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(42, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(50, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(59, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(24), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(11, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(8, 4), intArrayOf(0, 27)),
                RpgArt.Group(14, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(7, 6), intArrayOf(0, 41)),
                RpgArt.Group(45, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(115, intArrayOf(10, 11), intArrayOf(0, 75)),
                RpgArt.Group(63, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(54, intArrayOf(14), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(33, intArrayOf(26), intArrayOf(0))))))

    private fun fondsMarins() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_fonds_marins_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_fonds_marins_1", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_fonds_marins_2", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_fonds_marins_3", 0.22f, 0f, 2),
            RpgArt.Layer("sk_fonds_marins_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_fonds_marins_4"), 876, intArrayOf(), 0.35f, 4, 60, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_5"), 876, intArrayOf(), 0.35f, 4, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_6"), 876, intArrayOf(), 1f, 4, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_7"), 876, intArrayOf(), 1f, 4, 74, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_8"), 876, intArrayOf(), 1f, 4, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_9"), 876, intArrayOf(), 1f, 4, 48, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_10"), 876, intArrayOf(), 1f, 4, 40, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_11"), 876, intArrayOf(), 1f, 4, 65, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_12"), 876, intArrayOf(), 1f, 4, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_13"), 876, intArrayOf(), 1f, 4, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_14"), 876, intArrayOf(), 1f, 4, 69, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_15"), 876, intArrayOf(), 1f, 4, 92, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_16"), 876, intArrayOf(), 1f, 4, 71, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_17"), 876, intArrayOf(), 1f, 4, 39, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_18"), 876, intArrayOf(), 1f, 4, 103, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_19"), 876, intArrayOf(), 1f, 4, 69, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_20"), 876, intArrayOf(), 1f, 4, 40, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_21"), 876, intArrayOf(), 1f, 4, 34, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_22"), 876, intArrayOf(), 1f, 4, 53, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_23"), 876, intArrayOf(), 1f, 4, 37, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_fonds_marins_25"), 876, intArrayOf(), 1f, 5, 42, fps = 0f, lift = -5, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_26"), 876, intArrayOf(), 1f, 5, 48, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_fonds_marins_27"), 876, intArrayOf(), 1f, 5, 25, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "fonds_marins", sky = 0xFF3E79DD.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(72, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(46, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(63, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(72, intArrayOf(8, 9), intArrayOf(0, 32)),
                RpgArt.Group(67, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(90, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(95, intArrayOf(12, 13), intArrayOf(0, 58)),
                RpgArt.Group(101, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(16, 17), intArrayOf(0, 28)),
                RpgArt.Group(76, intArrayOf(18, 19), intArrayOf(0, 40)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(58, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(1), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(40, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(46, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(22), intArrayOf(0))))))

    private fun villeBrume() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_brume_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_ville_brume_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_ville_brume_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_ville_brume_10", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_brume_3"), 876, intArrayOf(), 0.35f, 3, 106, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_brume_4"), 876, intArrayOf(), 0.35f, 3, 102, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_brume_5"), 876, intArrayOf(), 0.35f, 3, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_brume_6"), 876, intArrayOf(), 0.35f, 3, 96, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_brume_7"), 876, intArrayOf(), 0.35f, 3, 53, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_brume_8"), 876, intArrayOf(), 1f, 3, 25, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ville_brume_9"), 876, intArrayOf(), 1f, 3, 21, fps = 8f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "ville_brume", sky = 0xFFB6D3E1.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(23, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(6), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(104, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(128, intArrayOf(1, 2), intArrayOf(0, 87)),
                RpgArt.Group(94, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(4), intArrayOf(0))))))

    private fun villeModerne() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_moderne_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_ville_moderne_1", 0.12f, 0f, 2),
            RpgArt.Layer("sk_ville_moderne_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_ville_moderne_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_moderne_3"), 876, intArrayOf(), 0.35f, 3, 62, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_4"), 876, intArrayOf(), 0.35f, 3, 63, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_5"), 876, intArrayOf(), 0.35f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_6"), 876, intArrayOf(), 0.35f, 3, 37, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_7"), 876, intArrayOf(), 0.35f, 3, 13, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_8"), 876, intArrayOf(), 0.35f, 3, 15, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_9"), 876, intArrayOf(), 0.35f, 3, 12, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_10"), 876, intArrayOf(), 0.35f, 3, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_11"), 876, intArrayOf(), 0.35f, 3, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_12"), 876, intArrayOf(), 0.35f, 3, 11, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_13"), 876, intArrayOf(), 0.35f, 3, 12, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_14"), 876, intArrayOf(), 0.35f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_moderne_15"), 876, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ville_moderne_16"), 876, intArrayOf(), 1f, 3, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ville_moderne_17"), 876, intArrayOf(), 1f, 3, 47, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ville_moderne_18"), 876, intArrayOf(), 1f, 3, 19, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_ville_moderne_19"), 876, intArrayOf(), 1f, 3, 25, fps = 8f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "ville_moderne", sky = 0xFFA5D8E2.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(44, intArrayOf(12, 13), intArrayOf(0, 12)),
                RpgArt.Group(45, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(16), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(60, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(151, intArrayOf(2, 3, 4, 5, 6, 7, 8, 9, 10, 11), intArrayOf(0, 12, 49, 61, 76, 87, 103, 119, 130, 144)),
                RpgArt.Group(61, intArrayOf(1), intArrayOf(0))))))

    private fun dunes() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_dunes_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_dunes_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_dunes_2", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_dunes_3", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_dunes_4", 0.22f, 0f, 2),
            RpgArt.Layer("sk_dunes_26", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_dunes_5"), 876, intArrayOf(), 0.35f, 5, 82, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_6"), 876, intArrayOf(), 0.35f, 5, 82, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_7"), 876, intArrayOf(), 0.35f, 5, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_8"), 876, intArrayOf(), 0.35f, 5, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_9"), 876, intArrayOf(), 0.35f, 5, 62, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_10"), 876, intArrayOf(), 0.35f, 5, 98, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_11"), 876, intArrayOf(), 0.35f, 5, 147, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_12"), 876, intArrayOf(), 0.35f, 5, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_13"), 876, intArrayOf(), 0.35f, 5, 72, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_14"), 876, intArrayOf(), 0.35f, 5, 122, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_15"), 876, intArrayOf(), 0.35f, 5, 165, fps = 0f, lift = 9, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_16"), 876, intArrayOf(), 0.35f, 5, 25, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_17"), 876, intArrayOf(), 0.35f, 5, 36, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_18"), 876, intArrayOf(), 0.35f, 5, 39, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_dunes_19"), 876, intArrayOf(), 1f, 5, 32, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_20"), 876, intArrayOf(), 1f, 5, 26, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_21"), 876, intArrayOf(), 1f, 5, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_22"), 876, intArrayOf(), 1f, 5, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_23"), 876, intArrayOf(), 1f, 5, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_24"), 876, intArrayOf(), 1f, 5, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_25"), 876, intArrayOf(), 1f, 5, 23, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_27"), 876, intArrayOf(), 1f, 6, 28, fps = 0f, lift = -4, grain = 1),
            RpgArt.Prop(arrayOf("sk_dunes_28"), 876, intArrayOf(), 1f, 6, 53, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "dunes", sky = 0xFFF1E7BD.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(30, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(18, 19), intArrayOf(0, 18)),
                RpgArt.Group(21, intArrayOf(20), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(80, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(2, 3), intArrayOf(0, 18)),
                RpgArt.Group(80, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(60, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(145, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(100, intArrayOf(7, 8), intArrayOf(0, 30)),
                RpgArt.Group(120, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(163, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(50, intArrayOf(11, 12), intArrayOf(0, 16)),
                RpgArt.Group(37, intArrayOf(13), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(26, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(22), intArrayOf(0))))))

    private fun campement() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_campement_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_campement_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_campement_2", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_campement_3", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_campement_4", 0.22f, 0f, 2),
            RpgArt.Layer("sk_campement_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_campement_5"), 876, intArrayOf(), 0.35f, 5, 49, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_6"), 876, intArrayOf(), 0.35f, 5, 50, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_7"), 876, intArrayOf(), 0.35f, 5, 34, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_8"), 876, intArrayOf(), 0.35f, 5, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_9"), 876, intArrayOf(), 0.35f, 5, 147, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_10"), 876, intArrayOf(), 0.35f, 5, 98, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_11"), 876, intArrayOf(), 0.35f, 5, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_12"), 876, intArrayOf(), 0.35f, 5, 62, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_13"), 876, intArrayOf(), 1f, 5, 34, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_14"), 876, intArrayOf(), 1f, 5, 34, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_15"), 876, intArrayOf(), 1f, 5, 35, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_16"), 876, intArrayOf(), 1f, 5, 69, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_17"), 876, intArrayOf(), 1f, 5, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_18"), 876, intArrayOf(), 1f, 5, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_campement_19"), 876, intArrayOf(), 1f, 5, 51, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_campement_21"), 876, intArrayOf(), 1f, 6, 28, fps = 0f, lift = -4, grain = 1)),
        weather = RpgArt.NONE, skin = "campement", sky = 0xFF87D3F6.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(32, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(33, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(49, intArrayOf(14), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(47, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(75, intArrayOf(2, 1), intArrayOf(0, 27)),
                RpgArt.Group(43, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(145, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(124, intArrayOf(5, 6), intArrayOf(0, 84)),
                RpgArt.Group(60, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(26, intArrayOf(15), intArrayOf(0))))))

    private fun colRocheux() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_col_rocheux_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_col_rocheux_1", 0.12f, 0f, 2),
            RpgArt.Layer("sk_col_rocheux_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_col_rocheux_16", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_col_rocheux_3"), 876, intArrayOf(), 0.35f, 3, 62, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_4"), 876, intArrayOf(), 0.35f, 3, 25, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_5"), 876, intArrayOf(), 0.35f, 3, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_6"), 876, intArrayOf(), 0.35f, 3, 72, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_7"), 876, intArrayOf(), 1f, 3, 35, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_8"), 876, intArrayOf(), 1f, 3, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_9"), 876, intArrayOf(), 1f, 3, 65, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_10"), 876, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_11"), 876, intArrayOf(), 1f, 3, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_12"), 876, intArrayOf(), 1f, 3, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_13"), 876, intArrayOf(), 1f, 3, 92, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_14"), 876, intArrayOf(), 1f, 3, 68, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_15"), 876, intArrayOf(), 1f, 3, 47, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_col_rocheux_17"), 876, intArrayOf(), 1f, 4, 23, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_col_rocheux_18"), 876, intArrayOf(), 1f, 4, 31, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "col_rocheux", sky = 0xFFC06872.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(33, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(63, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(7, 8), intArrayOf(0, 15)),
                RpgArt.Group(61, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(90, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(12), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(76, intArrayOf(0, 1), intArrayOf(0, 53)),
                RpgArt.Group(43, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(70, intArrayOf(3), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(21, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(14), intArrayOf(0))))))

    private fun epaves() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_epaves_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_epaves_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_epaves_3", 0.12f, 0f, 2),
            RpgArt.Layer("sk_epaves_4", 0.22f, 0f, 2),
            RpgArt.Layer("sk_epaves_12", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_epaves_2"), 1100, intArrayOf(199), 0.03f, 2, 37, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_epaves_5"), 876, intArrayOf(), 0.35f, 4, 45, fps = 8f, lift = 16, grain = 2),
            RpgArt.Prop(arrayOf("sk_epaves_6"), 876, intArrayOf(), 1f, 4, 33, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_epaves_7"), 876, intArrayOf(), 1f, 4, 79, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_epaves_8"), 876, intArrayOf(), 1f, 4, 31, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_epaves_9"), 876, intArrayOf(), 1f, 4, 103, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_epaves_10"), 876, intArrayOf(), 1f, 4, 71, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_epaves_11"), 876, intArrayOf(), 1f, 4, 75, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "epaves", sky = 0xFF002D5B.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(31, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(101, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(69, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(43, intArrayOf(1), intArrayOf(0))))))

    private fun campMilitaire() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_camp_militaire_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_camp_militaire_2", 0.06f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_3", 0.1f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_4", 0.14f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_5", 0.18f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_6", 0.22f, 0f, 2),
            RpgArt.Layer("sk_camp_militaire_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_camp_militaire_7"), 876, intArrayOf(), 0.35f, 7, 50, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_8"), 876, intArrayOf(), 0.35f, 7, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_9"), 876, intArrayOf(), 0.35f, 7, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_10"), 876, intArrayOf(), 0.35f, 7, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_11"), 876, intArrayOf(), 0.35f, 7, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_12"), 876, intArrayOf(), 0.35f, 7, 37, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_13"), 876, intArrayOf(), 0.35f, 7, 80, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_14"), 876, intArrayOf(), 0.35f, 7, 43, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_15"), 876, intArrayOf(), 0.35f, 7, 144, fps = 0f, lift = 1, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_16"), 876, intArrayOf(), 1f, 7, 38, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_17"), 876, intArrayOf(), 1f, 7, 47, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_18"), 876, intArrayOf(), 1f, 7, 29, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_19"), 876, intArrayOf(), 1f, 7, 25, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_20"), 876, intArrayOf(), 1f, 7, 38, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_21"), 876, intArrayOf(), 1f, 7, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_22"), 876, intArrayOf(), 1f, 7, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_23"), 876, intArrayOf(), 1f, 7, 29, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_camp_militaire_24"), 876, intArrayOf(), 1f, 7, 71, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_militaire_26"), 876, intArrayOf(), 1f, 8, 45, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "camp_militaire", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(36, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(69, intArrayOf(17), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(48, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(63, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(4, 5), intArrayOf(0, 32)),
                RpgArt.Group(78, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(142, intArrayOf(8), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(18), intArrayOf(0))))))

    private fun montagneCouchant() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_montagne_couchant_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_1", 0.06f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_2", 0.1f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_3", 0.14f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_4", 0.18f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_5", 0.22f, 0f, 2),
            RpgArt.Layer("sk_montagne_couchant_18", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_montagne_couchant_6"), 876, intArrayOf(), 0.35f, 6, 34, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_7"), 876, intArrayOf(), 0.35f, 6, 50, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_8"), 876, intArrayOf(), 0.35f, 6, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_9"), 876, intArrayOf(), 0.35f, 6, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_10"), 876, intArrayOf(), 0.35f, 6, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_11"), 876, intArrayOf(), 1f, 6, 44, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_12"), 876, intArrayOf(), 1f, 6, 26, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_13"), 876, intArrayOf(), 1f, 6, 79, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_14"), 876, intArrayOf(), 1f, 6, 65, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_15"), 876, intArrayOf(), 1f, 6, 30, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_16"), 876, intArrayOf(), 1f, 6, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_17"), 876, intArrayOf(), 1f, 6, 92, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagne_couchant_19"), 876, intArrayOf(), 1f, 7, 45, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "montagne_couchant", sky = 0xFF46345E.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(42, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(63, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(90, intArrayOf(11), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(32, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(54, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(63, intArrayOf(4), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(12), intArrayOf(0))))))

    private fun montagnesViolettes() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_montagnes_violettes_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_1", 0.06f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_2", 0.1f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_3", 0.14f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_4", 0.18f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_5", 0.22f, 0f, 2),
            RpgArt.Layer("sk_montagnes_violettes_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_6"), 876, intArrayOf(), 0.35f, 6, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_7"), 876, intArrayOf(), 0.35f, 6, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_8"), 876, intArrayOf(), 0.35f, 6, 41, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_9"), 876, intArrayOf(), 0.35f, 6, 48, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_10"), 876, intArrayOf(), 1f, 6, 44, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_11"), 876, intArrayOf(), 1f, 6, 48, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_12"), 876, intArrayOf(), 1f, 6, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_13"), 876, intArrayOf(), 1f, 6, 46, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_14"), 876, intArrayOf(), 1f, 6, 40, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_15"), 876, intArrayOf(), 1f, 6, 38, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_16"), 876, intArrayOf(), 1f, 6, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_17"), 876, intArrayOf(), 1f, 6, 57, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_18"), 876, intArrayOf(), 1f, 6, 75, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_19"), 876, intArrayOf(), 1f, 6, 40, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_violettes_21"), 876, intArrayOf(), 1f, 7, 48, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.NONE, skin = "montagnes_violettes", sky = 0xFFCA3D6A.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(42, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(46, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(44, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(55, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(13), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(45, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(81, intArrayOf(1, 2), intArrayOf(0, 42)),
                RpgArt.Group(46, intArrayOf(3), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(46, intArrayOf(14), intArrayOf(0))))))

    private fun noel() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_noel_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_noel_1", 0.06f, 0f, 2),
            RpgArt.Layer("sk_noel_2", 0.1f, 0f, 2),
            RpgArt.Layer("sk_noel_3", 0.14f, 0f, 2),
            RpgArt.Layer("sk_noel_4", 0.18f, 0f, 2),
            RpgArt.Layer("sk_noel_5", 0.22f, 0f, 2),
            RpgArt.Layer("sk_noel_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_noel_6"), 876, intArrayOf(), 0.35f, 6, 98, fps = 0f, lift = 12, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_7"), 876, intArrayOf(), 0.35f, 6, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_8"), 876, intArrayOf(), 0.35f, 6, 18, fps = 0f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_9"), 876, intArrayOf(), 0.35f, 6, 27, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_10"), 876, intArrayOf(), 0.35f, 6, 243, fps = 8f, lift = 0, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_11"), 876, intArrayOf(), 0.35f, 6, 86, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_12"), 876, intArrayOf(), 0.35f, 6, 77, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_13"), 876, intArrayOf(), 0.35f, 6, 51, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_14"), 876, intArrayOf(), 0.35f, 6, 153, fps = 0f, lift = 3, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_15"), 876, intArrayOf(), 1f, 6, 32, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_16"), 876, intArrayOf(), 1f, 6, 27, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_17"), 876, intArrayOf(), 1f, 6, 34, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_18"), 876, intArrayOf(), 1f, 6, 18, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_19"), 876, intArrayOf(), 1f, 6, 30, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_20"), 876, intArrayOf(), 1f, 6, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_21"), 876, intArrayOf(), 1f, 6, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_22"), 876, intArrayOf(), 1f, 6, 23, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_23"), 876, intArrayOf(), 1f, 6, 90, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_24"), 876, intArrayOf(), 1f, 6, 77, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_noel_26"), 876, intArrayOf(), 1f, 7, 34, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_noel_27"), 876, intArrayOf(), 1f, 7, 28, fps = 0f, lift = -5, grain = 1)),
        weather = RpgArt.SNOW, skin = "noel", sky = 0xFF80C2CE.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(66, intArrayOf(9, 11), intArrayOf(0, 34)),
                RpgArt.Group(25, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(88, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(75, intArrayOf(18), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(241, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(36, intArrayOf(1, 2), intArrayOf(0, 20)),
                RpgArt.Group(25, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(96, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(84, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(75, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(49, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(151, intArrayOf(8), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(32, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(20), intArrayOf(0))))))

    private fun chaudron() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_chaudron_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_chaudron_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_chaudron_3", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_chaudron_4", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_chaudron_5", 0.22f, 0f, 2),
            RpgArt.Layer("sk_chaudron_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_chaudron_2"), 1100, intArrayOf(196), 0.03f, 2, 31, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_6"), 876, intArrayOf(), 0.35f, 5, 54, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_7"), 876, intArrayOf(), 0.35f, 5, 47, fps = 0f, lift = -2, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_8"), 876, intArrayOf(), 0.35f, 5, 47, fps = 0f, lift = -2, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_9"), 876, intArrayOf(), 0.35f, 5, 36, fps = 8f, lift = 13, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_10"), 876, intArrayOf(), 0.35f, 5, 13, fps = 8f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_11"), 876, intArrayOf(), 0.35f, 5, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_12"), 876, intArrayOf(), 0.35f, 5, 32, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_13"), 876, intArrayOf(), 1f, 5, 51, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_14"), 876, intArrayOf(), 1f, 5, 54, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_15"), 876, intArrayOf(), 1f, 5, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_16"), 876, intArrayOf(), 1f, 5, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_17"), 876, intArrayOf(), 1f, 5, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_18"), 876, intArrayOf(), 1f, 5, 70, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_19"), 876, intArrayOf(), 1f, 5, 79, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_20"), 876, intArrayOf(), 1f, 5, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_21"), 876, intArrayOf(), 1f, 5, 40, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_22"), 876, intArrayOf(), 1f, 5, 71, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_23"), 876, intArrayOf(), 1f, 5, 70, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_chaudron_25"), 876, intArrayOf(), 1f, 6, 19, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_chaudron_26"), 876, intArrayOf(), 1f, 6, 18, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.EMBERS, skin = "chaudron", sky = 0xFFC83E04.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(49, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(41, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(68, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(77, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(71, intArrayOf(15, 16), intArrayOf(0, 32)),
                RpgArt.Group(69, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(68, intArrayOf(18), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(60, intArrayOf(5, 3), intArrayOf(0, 15)),
                RpgArt.Group(54, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(7), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(17, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(20), intArrayOf(0))))))

    private fun troneLilith() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_trone_lilith_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_trone_lilith_1", 0.03f, 1.2f, 2, rest = 4),
            RpgArt.Layer("sk_trone_lilith_4", 0.0866667f, 0f, 2),
            RpgArt.Layer("sk_trone_lilith_5", 0.153333f, 0f, 2),
            RpgArt.Layer("sk_trone_lilith_6", 0.22f, 0f, 2),
            RpgArt.Layer("sk_trone_lilith_21", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_trone_lilith_2"), 1100, intArrayOf(669), 0.03f, 2, 37, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_3"), 1100, intArrayOf(198), 0.03f, 2, 35, fps = 3f, lift = 26, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_7"), 876, intArrayOf(), 0.35f, 5, 68, fps = 0f, lift = 18, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_8"), 876, intArrayOf(), 0.35f, 5, 32, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_9"), 876, intArrayOf(), 1f, 5, 36, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_10"), 876, intArrayOf(), 1f, 5, 36, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_11"), 876, intArrayOf(), 1f, 5, 86, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_12"), 876, intArrayOf(), 1f, 5, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_13"), 876, intArrayOf(), 1f, 5, 52, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_14"), 876, intArrayOf(), 1f, 5, 46, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_15"), 876, intArrayOf(), 1f, 5, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_16"), 876, intArrayOf(), 1f, 5, 69, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_17"), 876, intArrayOf(), 1f, 5, 54, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_18"), 876, intArrayOf(), 1f, 5, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_19"), 876, intArrayOf(), 1f, 5, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_20"), 876, intArrayOf(), 1f, 5, 58, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_trone_lilith_22"), 876, intArrayOf(), 1f, 6, 28, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_trone_lilith_23"), 876, intArrayOf(), 1f, 6, 27, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.EMBERS, skin = "trone_lilith", sky = 0xFF2A3D46.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(34, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(104, intArrayOf(6, 5), intArrayOf(0, 70)),
                RpgArt.Group(51, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(50, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(44, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(35, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(67, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(52, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(64, intArrayOf(13, 14), intArrayOf(0, 35)),
                RpgArt.Group(56, intArrayOf(15), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(30, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(66, intArrayOf(2), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(26, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(17), intArrayOf(0))))))

    private fun villeNeon() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_neon_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_ville_neon_1", 0.12f, 0f, 2),
            RpgArt.Layer("sk_ville_neon_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_ville_neon_5", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_neon_3"), 876, intArrayOf(), 0.35f, 3, 62, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_neon_4"), 876, intArrayOf(), 1f, 3, 72, fps = 8f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "ville_neon", sky = 0xFF281D51.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(70, intArrayOf(1), intArrayOf(0)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(60, intArrayOf(0), intArrayOf(0))))))

    private fun bureaux() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bureaux_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_bureaux_1", 0.12f, 0f, 2),
            RpgArt.Layer("sk_bureaux_2", 0.22f, 0f, 2),
            RpgArt.Layer("sk_bureaux_3", 1f, 0f, 1),
            RpgArt.Layer("sk_bureaux_4", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bureaux_5"), 876, intArrayOf(), 1f, 5, 17, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_6"), 876, intArrayOf(), 1f, 5, 59, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_7"), 876, intArrayOf(), 1f, 5, 31, fps = 0f, lift = 35, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_8"), 876, intArrayOf(), 1f, 5, 9, fps = 0f, lift = 35, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_9"), 876, intArrayOf(), 1f, 5, 21, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_10"), 876, intArrayOf(), 1f, 5, 13, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_11"), 876, intArrayOf(), 1f, 5, 17, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_12"), 876, intArrayOf(), 1f, 5, 31, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_13"), 876, intArrayOf(), 1f, 5, 30, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_14"), 876, intArrayOf(), 1f, 5, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_15"), 876, intArrayOf(), 1f, 5, 66, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_16"), 876, intArrayOf(), 1f, 5, 34, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_17"), 876, intArrayOf(), 1f, 5, 21, fps = 0f, lift = 24, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_18"), 876, intArrayOf(), 1f, 5, 19, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_19"), 876, intArrayOf(), 1f, 5, 20, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_20"), 876, intArrayOf(), 1f, 5, 41, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_21"), 876, intArrayOf(), 1f, 5, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_22"), 876, intArrayOf(), 1f, 5, 25, fps = 0f, lift = 35, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_23"), 876, intArrayOf(), 1f, 5, 11, fps = 0f, lift = 35, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_24"), 876, intArrayOf(), 1f, 5, 21, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_25"), 876, intArrayOf(), 1f, 5, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_26"), 876, intArrayOf(), 1f, 5, 31, fps = 0f, lift = 36, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_27"), 876, intArrayOf(), 1f, 5, 20, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_28"), 876, intArrayOf(), 1f, 5, 19, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_29"), 876, intArrayOf(), 1f, 5, 27, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_30"), 876, intArrayOf(), 1f, 5, 24, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bureaux_31"), 876, intArrayOf(), 1f, 5, 17, fps = 0f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "bureaux", sky = 0xFF807C7A.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(85, intArrayOf(5, 1, 2, 0, 3, 4), intArrayOf(0, 11, 13, 32, 50, 66)),
                RpgArt.Group(80, intArrayOf(6, 7, 8), intArrayOf(0, 18, 52)),
                RpgArt.Group(161, intArrayOf(9, 10, 11, 12, 13), intArrayOf(0, 36, 106, 112, 144)),
                RpgArt.Group(109, intArrayOf(14, 15, 16, 17, 18), intArrayOf(0, 20, 61, 68, 96)),
                RpgArt.Group(88, intArrayOf(19, 21, 20, 22, 23), intArrayOf(0, 19, 20, 52, 71)),
                RpgArt.Group(70, intArrayOf(24, 25, 26), intArrayOf(0, 28, 55))))))

    private fun studio() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_studio_0", 1f, 0f, 1),
            RpgArt.Layer("sk_studio_1", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_studio_2"), 876, intArrayOf(), 1f, 2, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_3"), 876, intArrayOf(), 1f, 2, 82, fps = 0f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_4"), 876, intArrayOf(), 1f, 2, 19, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_5"), 876, intArrayOf(), 1f, 2, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_6"), 876, intArrayOf(), 1f, 2, 23, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_7"), 876, intArrayOf(), 1f, 2, 82, fps = 0f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_8"), 876, intArrayOf(), 1f, 2, 45, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_9"), 876, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_10"), 876, intArrayOf(), 1f, 2, 27, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_11"), 876, intArrayOf(), 1f, 2, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_12"), 876, intArrayOf(), 1f, 2, 82, fps = 0f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_13"), 876, intArrayOf(), 1f, 2, 42, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_14"), 876, intArrayOf(), 1f, 2, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_15"), 876, intArrayOf(), 1f, 2, 21, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_16"), 876, intArrayOf(), 1f, 2, 66, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_17"), 876, intArrayOf(), 1f, 2, 32, fps = 8f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_18"), 876, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_19"), 876, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_20"), 876, intArrayOf(), 1f, 2, 82, fps = 0f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_21"), 876, intArrayOf(), 1f, 2, 29, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_22"), 876, intArrayOf(), 1f, 2, 92, fps = 0f, lift = 12, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_23"), 876, intArrayOf(), 1f, 2, 45, fps = 8f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_24"), 876, intArrayOf(), 1f, 2, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_studio_25"), 876, intArrayOf(), 1f, 2, 27, fps = 0f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "studio", sky = 0xFF1A181E.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(154, intArrayOf(0, 1, 2, 3, 4), intArrayOf(0, 27, 58, 106, 132)),
                RpgArt.Group(127, intArrayOf(5, 6, 7, 8), intArrayOf(0, 18, 84, 102)),
                RpgArt.Group(107, intArrayOf(9, 10, 11), intArrayOf(0, 27, 47)),
                RpgArt.Group(47, intArrayOf(12, 13), intArrayOf(0, 28)),
                RpgArt.Group(109, intArrayOf(14, 15, 16), intArrayOf(0, 67, 95)),
                RpgArt.Group(98, intArrayOf(17, 18, 19), intArrayOf(0, 18, 44)),
                RpgArt.Group(138, intArrayOf(20, 21, 22, 23), intArrayOf(0, 18, 90, 112))))))

    private fun foretCritters() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_critters_0", 0.02f, 0f, 2),
            RpgArt.Layer("sk_foret_critters_1", 0.05f, 0f, 2),
            RpgArt.Layer("sk_foret_critters_2", 0.1f, 0f, 2),
            RpgArt.Layer("sk_foret_critters_3", 0.18f, 0f, 2),
            RpgArt.Layer("sk_foret_critters_31", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_critters_4"), 1600, intArrayOf(), 0.35f, 4, 29, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_5"), 1600, intArrayOf(), 0.35f, 4, 21, fps = 7f, lift = 34, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_6"), 876, intArrayOf(), 0.35f, 4, 89, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_7"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_8"), 876, intArrayOf(), 0.35f, 4, 42, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_9"), 876, intArrayOf(), 0.35f, 4, 65, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_10"), 876, intArrayOf(), 0.35f, 4, 45, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_11"), 876, intArrayOf(), 0.35f, 4, 56, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_12"), 876, intArrayOf(), 0.35f, 4, 53, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_13"), 876, intArrayOf(), 0.35f, 4, 47, fps = 0f, lift = 15, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_14"), 1300, intArrayOf(), 1f, 4, 19, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_15"), 1300, intArrayOf(), 1f, 4, 15, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_16"), 1300, intArrayOf(), 1f, 4, 22, fps = 0f, lift = 13, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_17"), 876, intArrayOf(), 1f, 4, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_18"), 876, intArrayOf(), 1f, 4, 36, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_19"), 876, intArrayOf(), 1f, 4, 41, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_20"), 876, intArrayOf(), 1f, 4, 53, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_21"), 876, intArrayOf(), 1f, 4, 45, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_22"), 876, intArrayOf(), 1f, 4, 43, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_23"), 876, intArrayOf(), 1f, 4, 63, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_24"), 876, intArrayOf(), 1f, 4, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_25"), 876, intArrayOf(), 1f, 4, 69, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_26"), 876, intArrayOf(), 1f, 4, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_27"), 876, intArrayOf(), 1f, 4, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_28"), 876, intArrayOf(), 1f, 4, 57, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_29"), 876, intArrayOf(), 1f, 4, 40, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_30"), 876, intArrayOf(), 1f, 4, 34, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_critters_32"), 876, intArrayOf(), 1f, 5, 45, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_33"), 876, intArrayOf(), 1f, 5, 25, fps = 0f, lift = -6, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_critters_34"), 876, intArrayOf(), 1f, 5, 45, fps = 0f, lift = -6, grain = 1)),
        weather = RpgArt.FIREFLIES, skin = "foret_critters", sky = 0xFF0E142E.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(17, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(34, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(82, intArrayOf(16, 17), intArrayOf(0, 38)),
                RpgArt.Group(41, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(95, intArrayOf(21, 22), intArrayOf(0, 54)),
                RpgArt.Group(44, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(55, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(61, intArrayOf(25, 26), intArrayOf(0, 28)))),
            RpgArt.Plane(0.35f, 2, arrayOf(
                RpgArt.Group(27, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(87, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(73, intArrayOf(3, 4), intArrayOf(0, 32)),
                RpgArt.Group(93, intArrayOf(5, 6), intArrayOf(0, 50)),
                RpgArt.Group(54, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(51, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(45, intArrayOf(9), intArrayOf(0)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(43, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(28), intArrayOf(0)),
                RpgArt.Group(43, intArrayOf(29), intArrayOf(0))))))

    private fun campHorde() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_camp_horde_0", 0f, 0f, 3, rest = 1),
            RpgArt.Layer("sk_camp_horde_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_camp_horde_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_camp_horde_3", 0.09f, 0f, 3),
            RpgArt.Layer("sk_camp_horde_6", 0.2f, 0f, 3),
            RpgArt.Layer("sk_camp_horde_15", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_camp_horde_4"), 533, intArrayOf(129), 0.09f, 4, 23, fps = 0f, lift = 12, grain = 4),
            RpgArt.Prop(arrayOf("sk_camp_horde_5"), 533, intArrayOf(423), 0.09f, 4, 23, fps = 0f, lift = 12, grain = 4),
            RpgArt.Prop(arrayOf("sk_camp_horde_7"), 1300, intArrayOf(), 1f, 5, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_8"), 1300, intArrayOf(), 1f, 5, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_9"), 1300, intArrayOf(), 1f, 5, 23, fps = 9f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_10"), 1300, intArrayOf(), 1f, 5, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_11"), 1300, intArrayOf(), 1f, 5, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_12"), 1300, intArrayOf(), 1f, 5, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_13"), 1300, intArrayOf(), 1f, 5, 32, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_14"), 1300, intArrayOf(), 1f, 5, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_camp_horde_16"), 1300, intArrayOf(), 1f, 6, 34, fps = 8f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "camp_horde", sky = 0xFF634281.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(22, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(9), intArrayOf(0))))))

    private fun villeNuit() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_nuit_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_2", 0.065f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_3", 0.11f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_4", 0.155f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_5", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_nuit_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_nuit", sky = 0xFF1F52B7.toInt(),
        planes = arrayOf())

    private fun villeRose() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_rose_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_2", 0.056f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_3", 0.092f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_4", 0.128f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_5", 0.164f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_6", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_rose_7", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_rose", sky = 0xFFCD90B9.toInt(),
        planes = arrayOf())

    private fun villeBleue() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_bleue_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_2", 0.065f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_3", 0.11f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_4", 0.155f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_5", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_bleue_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_bleue", sky = 0xFFA0DAE8.toInt(),
        planes = arrayOf())

    private fun villeRouge() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_rouge_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_2", 0.056f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_3", 0.092f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_4", 0.128f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_5", 0.164f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_6", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_rouge_7", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_rouge", sky = 0xFFF8BDA9.toInt(),
        planes = arrayOf())

    private fun villeJour() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_jour_0", 0f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_2", 0.065f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_3", 0.11f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_4", 0.155f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_5", 0.2f, 0f, 3),
            RpgArt.Layer("sk_ville_jour_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_jour", sky = 0xFF0098DB.toInt(),
        planes = arrayOf())

    private fun villeViolette() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_violette_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_2", 0.056f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_3", 0.092f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_4", 0.128f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_5", 0.164f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_6", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_violette_7", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_violette", sky = 0xFFFFB9FF.toInt(),
        planes = arrayOf())

    private fun villeNuages() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_nuages_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_2", 0.065f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_3", 0.11f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_4", 0.155f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_5", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_nuages_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_nuages", sky = 0xFFFFFFFF.toInt(),
        planes = arrayOf())

    private fun villeTurquoise() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_turquoise_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_2", 0.065f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_3", 0.11f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_4", 0.155f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_5", 0.2f, 0f, 4),
            RpgArt.Layer("sk_ville_turquoise_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "ville_turquoise", sky = 0xFF4888B7.toInt(),
        planes = arrayOf())

    private fun grandChene() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grand_chene_0", 0f, 0f, 4),
            RpgArt.Layer("sk_grand_chene_1", 0.11f, 0f, 4),
            RpgArt.Layer("sk_grand_chene_9", 0.2f, 0f, 4),
            RpgArt.Layer("sk_grand_chene_10", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_grand_chene_2"), 876, intArrayOf(), 0.14f, 2, 47, fps = 0f, lift = 11, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_3"), 876, intArrayOf(), 0.14f, 2, 47, fps = 0f, lift = 11, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_4"), 876, intArrayOf(), 0.14f, 2, 50, fps = 0f, lift = 9, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_5"), 876, intArrayOf(), 0.14f, 2, 17, fps = 0f, lift = 10, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_6"), 876, intArrayOf(), 0.14f, 2, 22, fps = 0f, lift = 10, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_7"), 876, intArrayOf(), 0.14f, 2, 72, fps = 0f, lift = 10, grain = 4),
            RpgArt.Prop(arrayOf("sk_grand_chene_8"), 876, intArrayOf(), 0.14f, 2, 50, fps = 0f, lift = 9, grain = 4)),
        weather = RpgArt.NONE, skin = "grand_chene", sky = 0xFF08A6D5.toInt(),
        planes = arrayOf(
            RpgArt.Plane(0.14f, 1, arrayOf(
                RpgArt.Group(98, intArrayOf(0, 1, 2, 5), intArrayOf(0, 44, 13, 28)),
                RpgArt.Group(70, intArrayOf(1, 5), intArrayOf(17, 0)),
                RpgArt.Group(61, intArrayOf(0, 2), intArrayOf(0, 13)),
                RpgArt.Group(128, intArrayOf(0, 2, 5), intArrayOf(0, 0, 58)),
                RpgArt.Group(125, intArrayOf(1, 2, 5), intArrayOf(55, 78, 0)),
                RpgArt.Group(75, intArrayOf(1, 5, 6), intArrayOf(17, 0, 28)),
                RpgArt.Group(35, intArrayOf(3, 4), intArrayOf(20, 0)),
                RpgArt.Group(20, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(92, intArrayOf(1, 4, 5), intArrayOf(12, 0, 22)),
                RpgArt.Group(75, intArrayOf(0, 2, 3), intArrayOf(10, 28, 0))))))

    private fun collines() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_collines_0", 0f, 0f, 3),
            RpgArt.Layer("sk_collines_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_collines_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_collines_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_collines_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "collines", sky = 0xFF65BAE3.toInt(),
        planes = arrayOf())

    private fun picEnneige() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_pic_enneige_0", 0f, 0f, 4),
            RpgArt.Layer("sk_pic_enneige_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_pic_enneige_2", 0.11f, 0f, 4),
            RpgArt.Layer("sk_pic_enneige_3", 0.2f, 0f, 4),
            RpgArt.Layer("sk_pic_enneige_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "pic_enneige", sky = 0xFF76B9E3.toInt(),
        planes = arrayOf())

    private fun bosquets() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bosquets_0", 0f, 0f, 4),
            RpgArt.Layer("sk_bosquets_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_bosquets_2", 0.11f, 0f, 4),
            RpgArt.Layer("sk_bosquets_3", 0.2f, 0f, 4),
            RpgArt.Layer("sk_bosquets_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "bosquets", sky = 0xFF90B7C6.toInt(),
        planes = arrayOf())

    private fun grandsNuages() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grands_nuages_0", 0f, 0f, 4),
            RpgArt.Layer("sk_grands_nuages_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_grands_nuages_2", 0.08f, 0f, 4),
            RpgArt.Layer("sk_grands_nuages_3", 0.14f, 0f, 4),
            RpgArt.Layer("sk_grands_nuages_4", 0.2f, 0f, 4),
            RpgArt.Layer("sk_grands_nuages_5", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "grands_nuages", sky = 0xFF026493.toInt(),
        planes = arrayOf())

    private fun montagneNuit() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_montagne_nuit_0", 0f, 0f, 4),
            RpgArt.Layer("sk_montagne_nuit_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_montagne_nuit_2", 0.2f, 0f, 4),
            RpgArt.Layer("sk_montagne_nuit_3", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "montagne_nuit", sky = 0xFF002140.toInt(),
        planes = arrayOf())

    private fun rochersDresses() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_rochers_dresses_0", 0f, 0f, 3),
            RpgArt.Layer("sk_rochers_dresses_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_rochers_dresses_2", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "rochers_dresses", sky = 0xFF71BAE7.toInt(),
        planes = arrayOf())

    private fun falaises() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_falaises_0", 0f, 0f, 4),
            RpgArt.Layer("sk_falaises_1", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "falaises", sky = 0xFFD8EFF5.toInt(),
        planes = arrayOf())

    private fun collineFleurie() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_colline_fleurie_0", 0f, 0f, 3),
            RpgArt.Layer("sk_colline_fleurie_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_colline_fleurie_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_colline_fleurie_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_colline_fleurie_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "colline_fleurie", sky = 0xFFC1C4C9.toInt(),
        planes = arrayOf())

    private fun prairieCiel() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_prairie_ciel_0", 0f, 0f, 3),
            RpgArt.Layer("sk_prairie_ciel_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_prairie_ciel_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_prairie_ciel_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_prairie_ciel_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "prairie_ciel", sky = 0xFF3E97B3.toInt(),
        planes = arrayOf())

    private fun orageLointain() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_orage_lointain_0", 0f, 0f, 3),
            RpgArt.Layer("sk_orage_lointain_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_orage_lointain_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_orage_lointain_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_orage_lointain_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "orage_lointain", sky = 0xFFE3A564.toInt(),
        planes = arrayOf())

    private fun sapinsBleus() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_sapins_bleus_0", 0f, 0f, 4),
            RpgArt.Layer("sk_sapins_bleus_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_sapins_bleus_2", 0.2f, 0f, 4),
            RpgArt.Layer("sk_sapins_bleus_3", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "sapins_bleus", sky = 0xFF4A8DDB.toInt(),
        planes = arrayOf())

    private fun montagneVerte() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_montagne_verte_0", 0f, 0f, 4),
            RpgArt.Layer("sk_montagne_verte_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_montagne_verte_2", 0.11f, 0f, 4),
            RpgArt.Layer("sk_montagne_verte_3", 0.2f, 0f, 4),
            RpgArt.Layer("sk_montagne_verte_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "montagne_verte", sky = 0xFF6CC2D9.toInt(),
        planes = arrayOf())

    private fun alleeBouleaux() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_allee_bouleaux_0", 0f, 0f, 3),
            RpgArt.Layer("sk_allee_bouleaux_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_allee_bouleaux_2", 0.08f, 0f, 3),
            RpgArt.Layer("sk_allee_bouleaux_3", 0.14f, 0f, 3),
            RpgArt.Layer("sk_allee_bouleaux_4", 0.2f, 0f, 3),
            RpgArt.Layer("sk_allee_bouleaux_5", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "allee_bouleaux", sky = 0xFF4573C9.toInt(),
        planes = arrayOf())

    private fun plaine() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_plaine_0", 0f, 0f, 3),
            RpgArt.Layer("sk_plaine_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_plaine_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_plaine_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_plaine_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "plaine", sky = 0xFFBCD2F4.toInt(),
        planes = arrayOf())

    private fun cumulus() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cumulus_0", 0f, 0f, 4),
            RpgArt.Layer("sk_cumulus_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_cumulus_2", 0.11f, 0f, 4),
            RpgArt.Layer("sk_cumulus_3", 0.2f, 0f, 4),
            RpgArt.Layer("sk_cumulus_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "cumulus", sky = 0xFF376E95.toInt(),
        planes = arrayOf())

    private fun lacMontagne() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_lac_montagne_0", 0f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_2", 0.056f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_3", 0.092f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_4", 0.128f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_5", 0.164f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_6", 0.2f, 0f, 4),
            RpgArt.Layer("sk_lac_montagne_7", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "lac_montagne", sky = 0xFF3DDEEC.toInt(),
        planes = arrayOf())

    private fun dunesRoses() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_dunes_roses_0", 0f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_2", 0.0457143f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_3", 0.0714286f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_4", 0.0971429f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_5", 0.122857f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_6", 0.148571f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_7", 0.174286f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_8", 0.2f, 0f, 4),
            RpgArt.Layer("sk_dunes_roses_9", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "dunes_roses", sky = 0xFF53BCC6.toInt(),
        planes = arrayOf())

    private fun foretLune() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_lune_0", 0f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_2", 0.05f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_3", 0.08f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_4", 0.11f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_5", 0.14f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_6", 0.17f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_7", 0.2f, 0f, 4),
            RpgArt.Layer("sk_foret_lune_8", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "foret_lune", sky = 0xFF12273B.toInt(),
        planes = arrayOf())

    private fun cascades() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cascades_0", 0f, 0f, 4),
            RpgArt.Layer("sk_cascades_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_cascades_2", 0.08f, 0f, 4),
            RpgArt.Layer("sk_cascades_3", 0.14f, 0f, 4),
            RpgArt.Layer("sk_cascades_4", 0.2f, 0f, 4),
            RpgArt.Layer("sk_cascades_5", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "cascades", sky = 0xFF9186A1.toInt(),
        planes = arrayOf())

    private fun grotteBleue() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grotte_bleue_0", 0f, 0f, 3),
            RpgArt.Layer("sk_grotte_bleue_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_grotte_bleue_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_grotte_bleue_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_grotte_bleue_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "grotte_bleue", sky = 0xFF2B3A5F.toInt(),
        planes = arrayOf())

    private fun grotteGrise() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grotte_grise_0", 0f, 0f, 3),
            RpgArt.Layer("sk_grotte_grise_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_grotte_grise_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_grotte_grise_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_grotte_grise_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "grotte_grise", sky = 0xFF263238.toInt(),
        planes = arrayOf())

    private fun grotteViolette() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grotte_violette_0", 0f, 0f, 3),
            RpgArt.Layer("sk_grotte_violette_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_grotte_violette_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_grotte_violette_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_grotte_violette_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "grotte_violette", sky = 0xFF37375C.toInt(),
        planes = arrayOf())

    private fun grotteRouge() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_grotte_rouge_0", 0f, 0f, 3),
            RpgArt.Layer("sk_grotte_rouge_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_grotte_rouge_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_grotte_rouge_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_grotte_rouge_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "grotte_rouge", sky = 0xFF110000.toInt(),
        planes = arrayOf())

    private fun apresMidi() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_apres_midi_0", 0f, 0f, 3),
            RpgArt.Layer("sk_apres_midi_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_apres_midi_2", 0.2f, 0f, 3),
            RpgArt.Layer("sk_apres_midi_3", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "apres_midi", sky = 0xFF637CD8.toInt(),
        planes = arrayOf())

    private fun falaiseMer() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_falaise_mer_0", 0f, 0f, 3),
            RpgArt.Layer("sk_falaise_mer_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_falaise_mer_2", 0.2f, 0f, 3),
            RpgArt.Layer("sk_falaise_mer_3", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "falaise_mer", sky = 0xFF4D9BE6.toInt(),
        planes = arrayOf())

    private fun montVert() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_mont_vert_0", 0f, 0f, 3),
            RpgArt.Layer("sk_mont_vert_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_mont_vert_2", 0.11f, 0f, 3),
            RpgArt.Layer("sk_mont_vert_3", 0.2f, 0f, 3),
            RpgArt.Layer("sk_mont_vert_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "mont_vert", sky = 0xFF0099DB.toInt(),
        planes = arrayOf())

    private fun luneRousse() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_lune_rousse_0", 0f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_2", 0.065f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_3", 0.11f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_4", 0.155f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_5", 0.2f, 0f, 3),
            RpgArt.Layer("sk_lune_rousse_6", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "lune_rousse", sky = 0xFF3E2E53.toInt(),
        planes = arrayOf())

    private fun canyon() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_canyon_0", 0f, 0f, 3),
            RpgArt.Layer("sk_canyon_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_canyon_2", 0.08f, 0f, 3),
            RpgArt.Layer("sk_canyon_3", 0.14f, 0f, 3),
            RpgArt.Layer("sk_canyon_4", 0.2f, 0f, 3),
            RpgArt.Layer("sk_canyon_5", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "canyon", sky = 0xFFFB6E67.toInt(),
        planes = arrayOf())

    private fun deuxLunes() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_deux_lunes_0", 0f, 0f, 2),
            RpgArt.Layer("sk_deux_lunes_1", 0.02f, 0f, 2),
            RpgArt.Layer("sk_deux_lunes_2", 0.08f, 0f, 2),
            RpgArt.Layer("sk_deux_lunes_3", 0.14f, 0f, 2),
            RpgArt.Layer("sk_deux_lunes_4", 0.2f, 0f, 2),
            RpgArt.Layer("sk_deux_lunes_5", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "deux_lunes", sky = 0xFF866286.toInt(),
        planes = arrayOf())

    private fun aubeRouge() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_aube_rouge_0", 0f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_1", 0.02f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_3", 0.08f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_4", 0.11f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_5", 0.14f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_6", 0.17f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_7", 0.2f, 0f, 3),
            RpgArt.Layer("sk_aube_rouge_8", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "aube_rouge", sky = 0xFFFFFFFF.toInt(),
        planes = arrayOf())

    private fun foretProfonde() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_profonde_0", 0f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_2", 0.0425f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_3", 0.065f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_4", 0.0875f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_5", 0.11f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_6", 0.1325f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_7", 0.155f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_8", 0.1775f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_9", 0.2f, 0f, 4),
            RpgArt.Layer("sk_foret_profonde_10", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "foret_profonde", sky = 0xFF7693B3.toInt(),
        planes = arrayOf())

    private fun montagnesGrises() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_montagnes_grises_0", 0f, 0f, 4),
            RpgArt.Layer("sk_montagnes_grises_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_montagnes_grises_2", 0.2f, 0f, 4),
            RpgArt.Layer("sk_montagnes_grises_11", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_montagnes_grises_3"), 876, intArrayOf(), 1f, 3, 37, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_4"), 876, intArrayOf(), 1f, 3, 52, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_5"), 876, intArrayOf(), 1f, 3, 50, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_6"), 876, intArrayOf(), 1f, 3, 28, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_7"), 876, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_8"), 876, intArrayOf(), 1f, 3, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_9"), 876, intArrayOf(), 1f, 3, 41, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_montagnes_grises_10"), 876, intArrayOf(), 1f, 3, 42, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "montagnes_grises", sky = 0xFF68B5DF.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(35, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(50, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(48, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(38, intArrayOf(3, 4), intArrayOf(0, 21)))),
            RpgArt.Plane(1f, 1, arrayOf(
                RpgArt.Group(44, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf()),
                RpgArt.Group(160, intArrayOf(), intArrayOf())))))

    private fun rueHalloween() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_rue_halloween_0", 0f, 0f, 3),
            RpgArt.Layer("sk_rue_halloween_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_rue_halloween_2", 0.03f, 0f, 3),
            RpgArt.Layer("sk_rue_halloween_45", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_rue_halloween_3"), 383, intArrayOf(61), 0.1f, 3, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_4"), 383, intArrayOf(102), 0.1f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_5"), 383, intArrayOf(165), 0.1f, 3, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_6"), 383, intArrayOf(204), 0.1f, 3, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_7"), 383, intArrayOf(264), 0.1f, 3, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_8"), 383, intArrayOf(302), 0.1f, 3, 37, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_9"), 383, intArrayOf(362), 0.1f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_halloween_10"), 383, intArrayOf(128), 0.1f, 3, 29, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_rue_halloween_11"), 383, intArrayOf(226), 0.1f, 3, 26, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_rue_halloween_12"), 383, intArrayOf(326), 0.1f, 3, 27, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_rue_halloween_13"), 1900, intArrayOf(58), 0.28f, 3, 55, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_14"), 1900, intArrayOf(93), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_15"), 1900, intArrayOf(253), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_16"), 1900, intArrayOf(326), 0.28f, 3, 51, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_17"), 1900, intArrayOf(475), 0.28f, 3, 49, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_18"), 1900, intArrayOf(528), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_19"), 1900, intArrayOf(652), 0.28f, 3, 52, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_20"), 1900, intArrayOf(776), 0.28f, 3, 51, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_21"), 1900, intArrayOf(858), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_22"), 1900, intArrayOf(978), 0.28f, 3, 55, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_23"), 1900, intArrayOf(1125), 0.28f, 3, 49, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_24"), 1900, intArrayOf(1198), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_25"), 1900, intArrayOf(1327), 0.28f, 3, 52, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_26"), 1900, intArrayOf(1501), 0.28f, 3, 51, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_27"), 1900, intArrayOf(1583), 0.28f, 3, 15, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_28"), 1900, intArrayOf(1700), 0.28f, 3, 49, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_29"), 1900, intArrayOf(1853), 0.28f, 3, 55, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_30"), 1900, intArrayOf(196), 0.28f, 3, 60, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_rue_halloween_31"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_32"), 1400, intArrayOf(), 1f, 3, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_33"), 1400, intArrayOf(), 1f, 3, 15, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_34"), 1400, intArrayOf(), 1f, 3, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_35"), 1400, intArrayOf(), 1f, 3, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_36"), 1400, intArrayOf(), 1f, 3, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_37"), 1400, intArrayOf(), 1f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_38"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_39"), 1400, intArrayOf(), 1f, 3, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_40"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_41"), 1400, intArrayOf(), 1f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_42"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_43"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_halloween_44"), 1400, intArrayOf(), 1f, 3, 28, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "rue_halloween", sky = 0xFF3E2E53.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(29), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(28), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(33), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(35), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(30), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(37), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(34), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(31), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(36), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(28), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(38), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(33), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(32), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(39), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(40), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(41), intArrayOf(0))))))

    private fun ecoleAbandonnee() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ecole_abandonnee_0", 0f, 0f, 3),
            RpgArt.Layer("sk_ecole_abandonnee_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_ecole_abandonnee_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_ecole_abandonnee_29", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_3"), 321, intArrayOf(54), 0.08f, 3, 35, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_4"), 321, intArrayOf(99), 0.08f, 3, 32, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_5"), 321, intArrayOf(146), 0.08f, 3, 35, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_6"), 321, intArrayOf(194), 0.08f, 3, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_7"), 321, intArrayOf(243), 0.08f, 3, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_8"), 321, intArrayOf(288), 0.08f, 3, 33, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_9"), 1049, intArrayOf(83), 0.22f, 3, 64, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_10"), 1049, intArrayOf(168), 0.22f, 3, 62, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_11"), 1049, intArrayOf(255), 0.22f, 3, 64, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_12"), 1049, intArrayOf(341), 0.22f, 3, 63, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_13"), 1049, intArrayOf(424), 0.22f, 3, 60, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_14"), 1049, intArrayOf(505), 0.22f, 3, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_15"), 1049, intArrayOf(588), 0.22f, 3, 60, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_16"), 1049, intArrayOf(674), 0.22f, 3, 63, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_17"), 1049, intArrayOf(764), 0.22f, 3, 68, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_18"), 1049, intArrayOf(849), 0.22f, 3, 62, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_19"), 1049, intArrayOf(925), 0.22f, 3, 53, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_20"), 1049, intArrayOf(1006), 0.22f, 3, 58, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_21"), 1400, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_22"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_23"), 1400, intArrayOf(), 1f, 3, 20, fps = 8f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_24"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_25"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_26"), 1400, intArrayOf(), 1f, 3, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_27"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ecole_abandonnee_28"), 1400, intArrayOf(), 1f, 3, 15, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "ecole_abandonnee", sky = 0xFF65BAE3.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(21, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(25), intArrayOf(0))))))

    private fun tetesDePierre() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_tetes_de_pierre_0", 0f, 0f, 4),
            RpgArt.Layer("sk_tetes_de_pierre_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_tetes_de_pierre_2", 0.03f, 0f, 4),
            RpgArt.Layer("sk_tetes_de_pierre_3", 0.05f, 0f, 4),
            RpgArt.Layer("sk_tetes_de_pierre_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_4"), 430, intArrayOf(39), 0.07f, 4, 20, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_5"), 430, intArrayOf(140), 0.07f, 4, 23, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_6"), 430, intArrayOf(238), 0.07f, 4, 21, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_7"), 430, intArrayOf(332), 0.07f, 4, 16, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_8"), 632, intArrayOf(76), 0.2f, 4, 56, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_9"), 632, intArrayOf(224), 0.2f, 4, 54, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_10"), 632, intArrayOf(369), 0.2f, 4, 49, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_11"), 632, intArrayOf(520), 0.2f, 4, 58, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_12"), 632, intArrayOf(142), 0.2f, 4, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_13"), 632, intArrayOf(293), 0.2f, 4, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_14"), 632, intArrayOf(434), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_15"), 632, intArrayOf(584), 0.2f, 4, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_16"), 1400, intArrayOf(), 1f, 4, 21, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_17"), 1400, intArrayOf(), 1f, 4, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_18"), 1400, intArrayOf(), 1f, 4, 21, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_19"), 1400, intArrayOf(), 1f, 4, 26, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_20"), 1400, intArrayOf(), 1f, 4, 17, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_21"), 1400, intArrayOf(), 1f, 4, 21, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_22"), 1400, intArrayOf(), 1f, 4, 16, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_tetes_de_pierre_23"), 1400, intArrayOf(), 1f, 4, 11, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "tetes_de_pierre", sky = 0xFF3DDEEC.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(19, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(19), intArrayOf(0))))))

    private fun boisVivant() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bois_vivant_0", 0f, 0f, 4),
            RpgArt.Layer("sk_bois_vivant_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_bois_vivant_2", 0.05f, 0f, 4),
            RpgArt.Layer("sk_bois_vivant_36", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bois_vivant_3"), 418, intArrayOf(48), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_4"), 418, intArrayOf(76), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_5"), 418, intArrayOf(109), 0.1f, 3, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_6"), 418, intArrayOf(139), 0.1f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_7"), 418, intArrayOf(169), 0.1f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_8"), 418, intArrayOf(196), 0.1f, 3, 27, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_9"), 418, intArrayOf(224), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_10"), 418, intArrayOf(243), 0.1f, 3, 19, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_11"), 418, intArrayOf(267), 0.1f, 3, 24, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_12"), 418, intArrayOf(284), 0.1f, 3, 17, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_13"), 418, intArrayOf(312), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_14"), 418, intArrayOf(342), 0.1f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_15"), 418, intArrayOf(370), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_16"), 418, intArrayOf(398), 0.1f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_17"), 418, intArrayOf(73), 0.22f, 3, 54, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_18"), 418, intArrayOf(120), 0.22f, 3, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_19"), 418, intArrayOf(199), 0.22f, 3, 66, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_20"), 418, intArrayOf(246), 0.22f, 3, 35, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_21"), 418, intArrayOf(308), 0.22f, 3, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_22"), 418, intArrayOf(343), 0.22f, 3, 22, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_23"), 418, intArrayOf(385), 0.22f, 3, 29, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_24"), 1400, intArrayOf(), 1f, 3, 25, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_25"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bois_vivant_26"), 1400, intArrayOf(), 1f, 3, 27, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_27"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bois_vivant_28"), 1400, intArrayOf(), 1f, 3, 31, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_29"), 1400, intArrayOf(), 1f, 3, 25, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bois_vivant_30"), 1400, intArrayOf(), 1f, 3, 16, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_31"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_bois_vivant_32"), 1400, intArrayOf(), 1f, 3, 20, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_33"), 1400, intArrayOf(), 1f, 3, 29, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bois_vivant_34"), 1400, intArrayOf(), 1f, 3, 32, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bois_vivant_35"), 1400, intArrayOf(), 1f, 3, 31, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "bois_vivant", sky = 0xFF90B7C6.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(23, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(28), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(29), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(30), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(31), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(32), intArrayOf(0))))))

    private fun foretAutomne() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_automne_0", 0f, 0f, 3),
            RpgArt.Layer("sk_foret_automne_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_foret_automne_29", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_automne_2"), 369, intArrayOf(43), 0.09f, 2, 24, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_3"), 369, intArrayOf(62), 0.09f, 2, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_4"), 369, intArrayOf(85), 0.09f, 2, 25, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_5"), 369, intArrayOf(110), 0.09f, 2, 26, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_6"), 369, intArrayOf(127), 0.09f, 2, 18, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_7"), 369, intArrayOf(145), 0.09f, 2, 19, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_8"), 369, intArrayOf(168), 0.09f, 2, 25, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_9"), 369, intArrayOf(188), 0.09f, 2, 21, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_10"), 369, intArrayOf(209), 0.09f, 2, 22, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_11"), 369, intArrayOf(225), 0.09f, 2, 17, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_12"), 369, intArrayOf(246), 0.09f, 2, 23, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_13"), 369, intArrayOf(268), 0.09f, 2, 23, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_14"), 369, intArrayOf(284), 0.09f, 2, 17, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_15"), 369, intArrayOf(306), 0.09f, 2, 23, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_16"), 369, intArrayOf(327), 0.09f, 2, 22, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_17"), 369, intArrayOf(350), 0.09f, 2, 24, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_18"), 521, intArrayOf(84), 0.22f, 2, 65, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_19"), 521, intArrayOf(207), 0.22f, 2, 65, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_20"), 521, intArrayOf(324), 0.22f, 2, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_21"), 521, intArrayOf(443), 0.22f, 2, 62, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_22"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_23"), 1400, intArrayOf(), 1f, 2, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_24"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_25"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_automne_26"), 1400, intArrayOf(), 1f, 2, 22, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_foret_automne_27"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_foret_automne_28"), 1400, intArrayOf(), 1f, 2, 21, fps = 0f, lift = 14, grain = 4)),
        weather = RpgArt.NONE, skin = "foret_automne", sky = 0xFFBCD2F4.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(26), intArrayOf(0))))))

    private fun cimetiereAutomne() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cimetiere_automne_0", 0f, 0f, 2),
            RpgArt.Layer("sk_cimetiere_automne_1", 0.01f, 0f, 2),
            RpgArt.Layer("sk_cimetiere_automne_31", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_2"), 403, intArrayOf(245), 0.08f, 2, 21, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_3"), 403, intArrayOf(47), 0.08f, 2, 28, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_4"), 403, intArrayOf(145), 0.08f, 2, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_5"), 403, intArrayOf(81), 0.08f, 2, 31, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_6"), 403, intArrayOf(107), 0.08f, 2, 23, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_7"), 403, intArrayOf(182), 0.08f, 2, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_8"), 403, intArrayOf(222), 0.08f, 2, 38, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_9"), 403, intArrayOf(278), 0.08f, 2, 30, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_10"), 403, intArrayOf(313), 0.08f, 2, 33, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_11"), 403, intArrayOf(345), 0.08f, 2, 29, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_12"), 403, intArrayOf(380), 0.08f, 2, 32, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_13"), 436, intArrayOf(52), 0.2f, 2, 32, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_14"), 436, intArrayOf(118), 0.2f, 2, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_15"), 436, intArrayOf(185), 0.2f, 2, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_16"), 436, intArrayOf(254), 0.2f, 2, 37, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_17"), 436, intArrayOf(320), 0.2f, 2, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_18"), 436, intArrayOf(383), 0.2f, 2, 30, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_19"), 1400, intArrayOf(), 1f, 2, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_20"), 1400, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_21"), 1400, intArrayOf(), 1f, 2, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_22"), 1400, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_23"), 1400, intArrayOf(), 1f, 2, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_24"), 1400, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_25"), 1400, intArrayOf(), 1f, 2, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_26"), 1400, intArrayOf(), 1f, 2, 11, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_27"), 1400, intArrayOf(), 1f, 2, 4, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_28"), 1400, intArrayOf(), 1f, 2, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_29"), 1400, intArrayOf(), 1f, 2, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cimetiere_automne_30"), 1400, intArrayOf(), 1f, 2, 13, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "cimetiere_automne", sky = 0xFF866286.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(8, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(2, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(28), intArrayOf(0))))))

    private fun piedDuChateau() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_pied_du_chateau_0", 0f, 0f, 3),
            RpgArt.Layer("sk_pied_du_chateau_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_pied_du_chateau_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_pied_du_chateau_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_3"), 560, intArrayOf(208), 0.06f, 3, 58, fps = 0f, lift = 12, grain = 4),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_4"), 876, intArrayOf(), 0.09f, 3, 21, fps = 0f, lift = 26, grain = 4),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_5"), 876, intArrayOf(), 0.09f, 3, 21, fps = 0f, lift = 26, grain = 4),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_6"), 876, intArrayOf(), 0.09f, 3, 18, fps = 0f, lift = 26, grain = 4),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_7"), 462, intArrayOf(464), 0.12f, 3, 464, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_8"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_9"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_10"), 1400, intArrayOf(), 1f, 3, 14, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_11"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_12"), 1400, intArrayOf(), 1f, 3, 21, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_13"), 1400, intArrayOf(), 1f, 3, 6, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_14"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_15"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_16"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_17"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_18"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_pied_du_chateau_19"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "pied_du_chateau", sky = 0xFF0099DB.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(4, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(16), intArrayOf(0)))),
            RpgArt.Plane(0.09f, 3, arrayOf(
                RpgArt.Group(19, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(53, intArrayOf(1, 2), intArrayOf(0, 34)),
                RpgArt.Group(45, intArrayOf(3, 2), intArrayOf(0, 26)),
                RpgArt.Group(46, intArrayOf(1, 3), intArrayOf(0, 30))))))

    private fun salleDuTrone() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_salle_du_trone_0", 0.6f, 0f, 2),
            RpgArt.Layer("sk_salle_du_trone_13", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_salle_du_trone_1"), 1400, intArrayOf(), 1f, 1, 10, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_2"), 1400, intArrayOf(), 1f, 1, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_3"), 1400, intArrayOf(), 1f, 1, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_4"), 1400, intArrayOf(), 1f, 1, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_5"), 1400, intArrayOf(), 1f, 1, 10, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_6"), 1400, intArrayOf(), 1f, 1, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_7"), 1400, intArrayOf(), 1f, 1, 26, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_8"), 1400, intArrayOf(), 1f, 1, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_9"), 1400, intArrayOf(), 1f, 1, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_10"), 1400, intArrayOf(), 1f, 1, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_11"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_salle_du_trone_12"), 1400, intArrayOf(), 1f, 1, 20, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "salle_du_trone", sky = 0xFF352B3B.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(8, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(11), intArrayOf(0))))))

    private fun cachot() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cachot_0", 0.6f, 0f, 2),
            RpgArt.Layer("sk_cachot_13", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cachot_1"), 1400, intArrayOf(), 1f, 1, 8, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_2"), 1400, intArrayOf(), 1f, 1, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_3"), 1400, intArrayOf(), 1f, 1, 32, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_4"), 1400, intArrayOf(), 1f, 1, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_5"), 1400, intArrayOf(), 1f, 1, 25, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_6"), 1400, intArrayOf(), 1f, 1, 8, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_7"), 1400, intArrayOf(), 1f, 1, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_8"), 1400, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_9"), 1400, intArrayOf(), 1f, 1, 32, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_10"), 1400, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_11"), 1400, intArrayOf(), 1f, 1, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cachot_12"), 1400, intArrayOf(), 1f, 1, 17, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "cachot", sky = 0xFF32343C.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(6, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(6, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(11), intArrayOf(0))))))

    private fun cuisines() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_cuisines_0", 0.6f, 0f, 2),
            RpgArt.Layer("sk_cuisines_11", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_cuisines_1"), 1400, intArrayOf(), 1f, 1, 38, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_2"), 1400, intArrayOf(), 1f, 1, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_3"), 1400, intArrayOf(), 1f, 1, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_4"), 1400, intArrayOf(), 1f, 1, 34, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_5"), 1400, intArrayOf(), 1f, 1, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_6"), 1400, intArrayOf(), 1f, 1, 21, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_7"), 1400, intArrayOf(), 1f, 1, 46, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_8"), 1400, intArrayOf(), 1f, 1, 15, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_9"), 1400, intArrayOf(), 1f, 1, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_cuisines_10"), 1400, intArrayOf(), 1f, 1, 19, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "cuisines", sky = 0xFF3C2F36.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(36, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(32, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(44, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(13, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(9), intArrayOf(0))))))

    private fun egouts() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_egouts_0", 1f, 0f, 2),
            RpgArt.Layer("sk_egouts_17", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_egouts_1"), 1400, intArrayOf(), 1f, 1, 16, fps = 8f, lift = 36, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_2"), 1400, intArrayOf(), 1f, 1, 16, fps = 8f, lift = 36, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_3"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_4"), 1400, intArrayOf(), 1f, 1, 8, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_5"), 1400, intArrayOf(), 1f, 1, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_6"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_7"), 1400, intArrayOf(), 1f, 1, 8, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_8"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_9"), 1400, intArrayOf(), 1f, 1, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_10"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_11"), 1400, intArrayOf(), 1f, 1, 8, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_12"), 1400, intArrayOf(), 1f, 1, 9, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_13"), 1400, intArrayOf(), 1f, 1, 12, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_14"), 1400, intArrayOf(), 1f, 1, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_15"), 1400, intArrayOf(), 1f, 1, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_egouts_16"), 1400, intArrayOf(), 1f, 1, 8, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "egouts", sky = 0xFF364440.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(10, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(0, 3), intArrayOf(0, 11)),
                RpgArt.Group(21, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(6, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(10, 1), intArrayOf(0, 10)),
                RpgArt.Group(7, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(6, intArrayOf(15), intArrayOf(0))))))

    private fun bordDeMer() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bord_de_mer_0", 0f, 0f, 3),
            RpgArt.Layer("sk_bord_de_mer_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_bord_de_mer_2", 0.04f, 0f, 3),
            RpgArt.Layer("sk_bord_de_mer_26", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bord_de_mer_3"), 640, intArrayOf(125), 0.04f, 3, 36, fps = 0f, lift = 29, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_4"), 640, intArrayOf(341), 0.04f, 3, 41, fps = 0f, lift = 29, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_5"), 640, intArrayOf(554), 0.04f, 3, 40, fps = 0f, lift = 29, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_6"), 650, intArrayOf(54), 0.18f, 3, 34, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_7"), 650, intArrayOf(105), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_8"), 650, intArrayOf(156), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_9"), 650, intArrayOf(205), 0.18f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_10"), 650, intArrayOf(256), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_11"), 650, intArrayOf(308), 0.18f, 3, 34, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_12"), 650, intArrayOf(358), 0.18f, 3, 32, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_13"), 650, intArrayOf(410), 0.18f, 3, 34, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_14"), 650, intArrayOf(461), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_15"), 650, intArrayOf(512), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_16"), 650, intArrayOf(561), 0.18f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_17"), 650, intArrayOf(612), 0.18f, 3, 33, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_18"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_19"), 1400, intArrayOf(), 1f, 3, 10, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_20"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_21"), 1400, intArrayOf(), 1f, 3, 14, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_22"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_23"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_24"), 1400, intArrayOf(), 1f, 3, 14, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_bord_de_mer_25"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 4)),
        weather = RpgArt.NONE, skin = "bord_de_mer", sky = 0xFF4D9BE6.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(15, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(22), intArrayOf(0))))))

    private fun champDeMais() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_champ_de_mais_0", 0f, 0f, 3),
            RpgArt.Layer("sk_champ_de_mais_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_champ_de_mais_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_champ_de_mais_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_champ_de_mais_3"), 599, intArrayOf(76), 0.1f, 3, 56, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_4"), 599, intArrayOf(136), 0.1f, 3, 58, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_5"), 599, intArrayOf(203), 0.1f, 3, 65, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_6"), 599, intArrayOf(330), 0.1f, 3, 64, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_7"), 599, intArrayOf(397), 0.1f, 3, 65, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_8"), 599, intArrayOf(463), 0.1f, 3, 64, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_9"), 599, intArrayOf(523), 0.1f, 3, 58, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_10"), 599, intArrayOf(264), 0.1f, 3, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_11"), 599, intArrayOf(577), 0.1f, 3, 52, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_12"), 1400, intArrayOf(), 1f, 3, 20, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_13"), 1400, intArrayOf(), 1f, 3, 31, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_14"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_15"), 1400, intArrayOf(), 1f, 3, 27, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_16"), 1400, intArrayOf(), 1f, 3, 21, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_17"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_18"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_19"), 1400, intArrayOf(), 1f, 3, 21, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_20"), 1400, intArrayOf(), 1f, 3, 31, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_21"), 1400, intArrayOf(), 1f, 3, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_22"), 1400, intArrayOf(), 1f, 3, 20, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_champ_de_mais_23"), 1400, intArrayOf(), 1f, 3, 27, fps = 8f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "champ_de_mais", sky = 0xFF3E97B3.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(18, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(20), intArrayOf(0))))))

    private fun villageJaponais() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_village_japonais_0", 0f, 0f, 4),
            RpgArt.Layer("sk_village_japonais_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_village_japonais_31", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_village_japonais_2"), 850, intArrayOf(115), 0.12f, 2, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_3"), 850, intArrayOf(214), 0.12f, 2, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_4"), 850, intArrayOf(284), 0.12f, 2, 24, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_5"), 850, intArrayOf(384), 0.12f, 2, 22, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_6"), 850, intArrayOf(489), 0.12f, 2, 26, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_7"), 850, intArrayOf(592), 0.12f, 2, 25, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_8"), 850, intArrayOf(686), 0.12f, 2, 17, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_9"), 850, intArrayOf(790), 0.12f, 2, 26, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_10"), 850, intArrayOf(53), 0.12f, 2, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_11"), 850, intArrayOf(82), 0.12f, 2, 29, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_12"), 850, intArrayOf(152), 0.12f, 2, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_13"), 850, intArrayOf(194), 0.12f, 2, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_14"), 850, intArrayOf(223), 0.12f, 2, 10, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_15"), 850, intArrayOf(261), 0.12f, 2, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_16"), 850, intArrayOf(323), 0.12f, 2, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_17"), 850, intArrayOf(362), 0.12f, 2, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_18"), 850, intArrayOf(426), 0.12f, 2, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_19"), 850, intArrayOf(464), 0.12f, 2, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_20"), 850, intArrayOf(527), 0.12f, 2, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_21"), 850, intArrayOf(567), 0.12f, 2, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_22"), 850, intArrayOf(634), 0.12f, 2, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_23"), 850, intArrayOf(669), 0.12f, 2, 35, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_24"), 850, intArrayOf(730), 0.12f, 2, 44, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_25"), 850, intArrayOf(764), 0.12f, 2, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_26"), 850, intArrayOf(830), 0.12f, 2, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_japonais_27"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_28"), 1400, intArrayOf(), 1f, 2, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_29"), 1400, intArrayOf(), 1f, 2, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_japonais_30"), 1400, intArrayOf(), 1f, 2, 21, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "village_japonais", sky = 0xFF76B9E3.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(18, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(28), intArrayOf(0))))))

    private fun bourgJour() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bourg_jour_0", 0f, 0f, 3),
            RpgArt.Layer("sk_bourg_jour_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_bourg_jour_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_bourg_jour_27", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bourg_jour_3"), 396, intArrayOf(71), 0.08f, 3, 52, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_4"), 396, intArrayOf(118), 0.08f, 3, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_5"), 396, intArrayOf(162), 0.08f, 3, 45, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_6"), 396, intArrayOf(199), 0.08f, 3, 39, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_7"), 396, intArrayOf(246), 0.08f, 3, 48, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_8"), 396, intArrayOf(293), 0.08f, 3, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_9"), 396, intArrayOf(342), 0.08f, 3, 50, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_10"), 396, intArrayOf(377), 0.08f, 3, 37, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_jour_11"), 858, intArrayOf(97), 0.2f, 3, 78, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_12"), 858, intArrayOf(197), 0.2f, 3, 68, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_13"), 858, intArrayOf(286), 0.2f, 3, 56, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_14"), 858, intArrayOf(396), 0.2f, 3, 77, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_15"), 858, intArrayOf(494), 0.2f, 3, 66, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_16"), 858, intArrayOf(607), 0.2f, 3, 79, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_17"), 858, intArrayOf(701), 0.2f, 3, 62, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_18"), 858, intArrayOf(806), 0.2f, 3, 72, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_19"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_20"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_21"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_22"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_23"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_24"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bourg_jour_25"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_jour_26"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "bourg_jour", sky = 0xFF65BAE3.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(23), intArrayOf(0))))))

    private fun bourgNuit() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bourg_nuit_0", 0f, 0f, 4),
            RpgArt.Layer("sk_bourg_nuit_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_bourg_nuit_26", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bourg_nuit_2"), 396, intArrayOf(71), 0.08f, 2, 52, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_3"), 396, intArrayOf(118), 0.08f, 2, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_4"), 396, intArrayOf(162), 0.08f, 2, 45, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_5"), 396, intArrayOf(199), 0.08f, 2, 39, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_6"), 396, intArrayOf(245), 0.08f, 2, 47, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_7"), 396, intArrayOf(293), 0.08f, 2, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_8"), 396, intArrayOf(342), 0.08f, 2, 50, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_9"), 396, intArrayOf(377), 0.08f, 2, 37, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_10"), 858, intArrayOf(97), 0.2f, 2, 78, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_11"), 858, intArrayOf(197), 0.2f, 2, 68, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_12"), 858, intArrayOf(286), 0.2f, 2, 56, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_13"), 858, intArrayOf(396), 0.2f, 2, 77, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_14"), 858, intArrayOf(494), 0.2f, 2, 66, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_15"), 858, intArrayOf(607), 0.2f, 2, 79, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_16"), 858, intArrayOf(701), 0.2f, 2, 62, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_17"), 858, intArrayOf(806), 0.2f, 2, 72, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_18"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_19"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_20"), 1400, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_21"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_22"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_23"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_24"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_nuit_25"), 1400, intArrayOf(), 1f, 2, 12, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "bourg_nuit", sky = 0xFF1F52B7.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(23), intArrayOf(0))))))

    private fun bourgNeige() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_bourg_neige_0", 0f, 0f, 4),
            RpgArt.Layer("sk_bourg_neige_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_bourg_neige_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_bourg_neige_2"), 408, intArrayOf(71), 0.08f, 2, 52, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_3"), 408, intArrayOf(119), 0.08f, 2, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_4"), 408, intArrayOf(162), 0.08f, 2, 45, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_5"), 408, intArrayOf(210), 0.08f, 2, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_6"), 408, intArrayOf(253), 0.08f, 2, 44, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_7"), 408, intArrayOf(303), 0.08f, 2, 51, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_8"), 408, intArrayOf(341), 0.08f, 2, 40, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_9"), 408, intArrayOf(389), 0.08f, 2, 49, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_bourg_neige_10"), 765, intArrayOf(96), 0.2f, 2, 77, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_11"), 765, intArrayOf(198), 0.2f, 2, 69, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_12"), 765, intArrayOf(293), 0.2f, 2, 62, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_13"), 765, intArrayOf(400), 0.2f, 2, 74, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_14"), 765, intArrayOf(512), 0.2f, 2, 80, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_15"), 765, intArrayOf(623), 0.2f, 2, 78, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_16"), 765, intArrayOf(712), 0.2f, 2, 57, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_17"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_18"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_19"), 1400, intArrayOf(), 1f, 2, 18, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_20"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_21"), 1400, intArrayOf(), 1f, 2, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_22"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_bourg_neige_23"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_bourg_neige_24"), 1400, intArrayOf(), 1f, 2, 12, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "bourg_neige", sky = 0xFF002140.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(22), intArrayOf(0))))))

    private fun rueDeLaVille() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_rue_de_la_ville_0", 0f, 0f, 3),
            RpgArt.Layer("sk_rue_de_la_ville_1", 0.02f, 0f, 4),
            RpgArt.Layer("sk_rue_de_la_ville_2", 0.05f, 0f, 4),
            RpgArt.Layer("sk_rue_de_la_ville_3", 0.09f, 0f, 4),
            RpgArt.Layer("sk_rue_de_la_ville_29", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_4"), 572, intArrayOf(56), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_5"), 572, intArrayOf(87), 0.2f, 4, 32, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_6"), 572, intArrayOf(122), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_7"), 572, intArrayOf(141), 0.2f, 4, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_8"), 572, intArrayOf(175), 0.2f, 4, 35, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_9"), 572, intArrayOf(211), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_10"), 572, intArrayOf(241), 0.2f, 4, 31, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_11"), 572, intArrayOf(260), 0.2f, 4, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_12"), 572, intArrayOf(290), 0.2f, 4, 31, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_13"), 572, intArrayOf(320), 0.2f, 4, 32, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_14"), 572, intArrayOf(351), 0.2f, 4, 32, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_15"), 572, intArrayOf(370), 0.2f, 4, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_16"), 572, intArrayOf(400), 0.2f, 4, 31, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_17"), 572, intArrayOf(430), 0.2f, 4, 31, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_18"), 572, intArrayOf(466), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_19"), 572, intArrayOf(485), 0.2f, 4, 20, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_20"), 572, intArrayOf(520), 0.2f, 4, 37, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_21"), 572, intArrayOf(553), 0.2f, 4, 34, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_22"), 1400, intArrayOf(), 1f, 4, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_23"), 1400, intArrayOf(), 1f, 4, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_24"), 1400, intArrayOf(), 1f, 4, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_25"), 1400, intArrayOf(), 1f, 4, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_26"), 1400, intArrayOf(), 1f, 4, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_27"), 1400, intArrayOf(), 1f, 4, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_rue_de_la_ville_28"), 1400, intArrayOf(), 1f, 4, 20, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "rue_de_la_ville", sky = 0xFF5CAFFD.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(20), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(21), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(22), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(24), intArrayOf(0))))))

    private fun villeMorte() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_morte_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_morte_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_ville_morte_2", 0.03f, 0f, 4),
            RpgArt.Layer("sk_ville_morte_3", 0.05f, 0f, 4),
            RpgArt.Layer("sk_ville_morte_21", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_morte_4"), 699, intArrayOf(79), 0.22f, 4, 60, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_5"), 699, intArrayOf(125), 0.22f, 4, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_6"), 699, intArrayOf(202), 0.22f, 4, 64, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_7"), 699, intArrayOf(278), 0.22f, 4, 63, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_8"), 699, intArrayOf(354), 0.22f, 4, 63, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_9"), 699, intArrayOf(407), 0.22f, 4, 41, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_10"), 699, intArrayOf(478), 0.22f, 4, 58, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_11"), 699, intArrayOf(524), 0.22f, 4, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_12"), 699, intArrayOf(600), 0.22f, 4, 64, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_13"), 699, intArrayOf(666), 0.22f, 4, 53, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_14"), 1400, intArrayOf(), 1f, 4, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_15"), 1400, intArrayOf(), 1f, 4, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_16"), 1400, intArrayOf(), 1f, 4, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_17"), 1400, intArrayOf(), 1f, 4, 20, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_morte_18"), 1400, intArrayOf(), 1f, 4, 20, fps = 8f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_morte_19"), 1400, intArrayOf(), 1f, 4, 13, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_morte_20"), 1400, intArrayOf(), 1f, 4, 12, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "ville_morte", sky = 0xFFF8BDA9.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(8, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(11, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(16), intArrayOf(0))))))

    private fun villeCyber() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_cyber_0", 0f, 0f, 4),
            RpgArt.Layer("sk_ville_cyber_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_ville_cyber_2", 0.05f, 0f, 4),
            RpgArt.Layer("sk_ville_cyber_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_cyber_3"), 965, intArrayOf(75), 0.14f, 3, 55, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_4"), 965, intArrayOf(124), 0.14f, 3, 50, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_5"), 965, intArrayOf(173), 0.14f, 3, 49, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_6"), 965, intArrayOf(223), 0.14f, 3, 50, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_7"), 965, intArrayOf(281), 0.14f, 3, 58, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_8"), 965, intArrayOf(337), 0.14f, 3, 56, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_9"), 965, intArrayOf(451), 0.14f, 3, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_10"), 965, intArrayOf(508), 0.14f, 3, 57, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_11"), 965, intArrayOf(565), 0.14f, 3, 58, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_12"), 965, intArrayOf(624), 0.14f, 3, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_13"), 965, intArrayOf(686), 0.14f, 3, 62, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_14"), 965, intArrayOf(744), 0.14f, 3, 59, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_15"), 965, intArrayOf(885), 0.14f, 3, 61, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_16"), 965, intArrayOf(945), 0.14f, 3, 60, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_17"), 965, intArrayOf(392), 0.14f, 3, 56, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_cyber_18"), 965, intArrayOf(825), 0.14f, 3, 81, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_cyber_19"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_cyber_20"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_21"), 1400, intArrayOf(), 1f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_cyber_22"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_cyber_23"), 1400, intArrayOf(), 1f, 3, 14, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "ville_cyber", sky = 0xFFFFB9FF.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(20), intArrayOf(0))))))

    private fun gareFrontiere() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_gare_frontiere_0", 0f, 0f, 3),
            RpgArt.Layer("sk_gare_frontiere_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_gare_frontiere_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_gare_frontiere_23", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_gare_frontiere_3"), 512, intArrayOf(61), 0.08f, 3, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_4"), 512, intArrayOf(156), 0.08f, 3, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_5"), 512, intArrayOf(249), 0.08f, 3, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_6"), 512, intArrayOf(344), 0.08f, 3, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_7"), 512, intArrayOf(439), 0.08f, 3, 43, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_8"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_9"), 1400, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_10"), 1400, intArrayOf(), 1f, 3, 21, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_11"), 1400, intArrayOf(), 1f, 3, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_12"), 1400, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_13"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_14"), 32, intArrayOf(34), 0.2f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_15"), 1000, intArrayOf(40), 0.2f, 3, 78, fps = 8f, lift = 10, grain = 3, train = RpgArt.Train(intArrayOf(13), intArrayOf(14, 15, 16, 17, 18, 19), 8, 16, 40f, 60f)),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_16"), 1000, intArrayOf(), 0.2f, 3, 66, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_17"), 1000, intArrayOf(), 0.2f, 3, 78, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_18"), 1000, intArrayOf(), 0.2f, 3, 66, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_19"), 1000, intArrayOf(), 0.2f, 3, 66, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_20"), 1000, intArrayOf(), 0.2f, 3, 66, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_21"), 1000, intArrayOf(), 0.2f, 3, 84, fps = 0f, lift = 10, grain = 3),
            RpgArt.Prop(arrayOf("sk_gare_frontiere_22"), 1000, intArrayOf(), 0.2f, 3, 84, fps = 0f, lift = 10, grain = 3)),
        weather = RpgArt.NONE, skin = "gare_frontiere", sky = 0xFFFB6E67.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(16, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(19, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(10), intArrayOf(0))))))

    private fun oasis() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_oasis_0", 0f, 0f, 4),
            RpgArt.Layer("sk_oasis_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_oasis_2", 0.0233333f, 0f, 4),
            RpgArt.Layer("sk_oasis_3", 0.0366667f, 0f, 4),
            RpgArt.Layer("sk_oasis_4", 0.05f, 0f, 4),
            RpgArt.Layer("sk_oasis_20", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_oasis_5"), 537, intArrayOf(72), 0.15f, 5, 52, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_6"), 537, intArrayOf(122), 0.15f, 5, 22, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_7"), 537, intArrayOf(199), 0.15f, 5, 50, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_8"), 537, intArrayOf(278), 0.15f, 5, 51, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_9"), 537, intArrayOf(336), 0.15f, 5, 31, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_10"), 537, intArrayOf(428), 0.15f, 5, 64, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_11"), 537, intArrayOf(489), 0.15f, 5, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_12"), 1400, intArrayOf(), 1f, 5, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_13"), 1400, intArrayOf(), 1f, 5, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_14"), 1400, intArrayOf(), 1f, 5, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_15"), 1400, intArrayOf(), 1f, 5, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_16"), 1400, intArrayOf(), 1f, 5, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_17"), 1400, intArrayOf(), 1f, 5, 29, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_18"), 1400, intArrayOf(), 1f, 5, 32, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_oasis_19"), 1400, intArrayOf(), 1f, 5, 33, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "oasis", sky = 0xFF53BCC6.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(22, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(31, intArrayOf(14), intArrayOf(0))))))

    private fun villageGele() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_village_gele_0", 0f, 0f, 4),
            RpgArt.Layer("sk_village_gele_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_village_gele_18", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_village_gele_2"), 380, intArrayOf(51), 0.12f, 2, 32, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_3"), 380, intArrayOf(88), 0.12f, 2, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_4"), 380, intArrayOf(125), 0.12f, 2, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_5"), 380, intArrayOf(156), 0.12f, 2, 31, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_6"), 380, intArrayOf(188), 0.12f, 2, 32, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_7"), 380, intArrayOf(221), 0.12f, 2, 32, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_8"), 380, intArrayOf(258), 0.12f, 2, 37, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_9"), 380, intArrayOf(295), 0.12f, 2, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_10"), 380, intArrayOf(327), 0.12f, 2, 31, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_11"), 380, intArrayOf(359), 0.12f, 2, 32, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_gele_12"), 1400, intArrayOf(), 1f, 2, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_gele_13"), 1400, intArrayOf(), 1f, 2, 14, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_gele_14"), 1400, intArrayOf(), 1f, 2, 24, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_gele_15"), 1400, intArrayOf(), 1f, 2, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_gele_16"), 1400, intArrayOf(), 1f, 2, 17, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_gele_17"), 1400, intArrayOf(), 1f, 2, 17, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "village_gele", sky = 0xFF002140.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(14, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(15, intArrayOf(15), intArrayOf(0))))))

    private fun villeFantome() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_ville_fantome_0", 0f, 0f, 3),
            RpgArt.Layer("sk_ville_fantome_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_ville_fantome_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_ville_fantome_24", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_ville_fantome_3"), 296, intArrayOf(60), 0.09f, 3, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_4"), 296, intArrayOf(106), 0.09f, 3, 44, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_5"), 296, intArrayOf(151), 0.09f, 3, 43, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_6"), 296, intArrayOf(193), 0.09f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_7"), 296, intArrayOf(234), 0.09f, 3, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_8"), 296, intArrayOf(274), 0.09f, 3, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_ville_fantome_9"), 668, intArrayOf(80), 0.2f, 3, 61, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_10"), 668, intArrayOf(239), 0.2f, 3, 61, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_11"), 668, intArrayOf(391), 0.2f, 3, 54, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_12"), 668, intArrayOf(550), 0.2f, 3, 61, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_13"), 1400, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_14"), 1400, intArrayOf(), 1f, 3, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_15"), 1400, intArrayOf(), 1f, 3, 27, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_16"), 1400, intArrayOf(), 1f, 3, 10, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_17"), 1400, intArrayOf(), 1f, 3, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_18"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_19"), 1400, intArrayOf(), 1f, 3, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_20"), 1400, intArrayOf(), 1f, 3, 32, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_21"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_22"), 1400, intArrayOf(), 1f, 3, 31, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_ville_fantome_23"), 1400, intArrayOf(), 1f, 3, 23, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "ville_fantome", sky = 0xFF3E2E53.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(21, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(11), intArrayOf(0)),
                RpgArt.Group(25, intArrayOf(12), intArrayOf(0)),
                RpgArt.Group(8, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(18, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(29, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(20), intArrayOf(0))))))

    private fun villageForet() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_village_foret_0", 0f, 0f, 3),
            RpgArt.Layer("sk_village_foret_1", 0.01f, 0f, 3),
            RpgArt.Layer("sk_village_foret_2", 0.05f, 0f, 3),
            RpgArt.Layer("sk_village_foret_50", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_village_foret_3"), 1264, intArrayOf(86), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_4"), 1264, intArrayOf(151), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_5"), 1264, intArrayOf(222), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_6"), 1264, intArrayOf(290), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_7"), 1264, intArrayOf(356), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_8"), 1264, intArrayOf(414), 0.12f, 3, 27, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_9"), 1264, intArrayOf(477), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_10"), 1264, intArrayOf(523), 0.12f, 3, 19, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_11"), 1264, intArrayOf(583), 0.12f, 3, 24, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_12"), 1264, intArrayOf(636), 0.12f, 3, 17, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_13"), 1264, intArrayOf(700), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_14"), 1264, intArrayOf(764), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_15"), 1264, intArrayOf(823), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_16"), 1264, intArrayOf(883), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_17"), 1264, intArrayOf(942), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_18"), 1264, intArrayOf(1001), 0.12f, 3, 28, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_19"), 1264, intArrayOf(1065), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_20"), 1264, intArrayOf(1126), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_21"), 1264, intArrayOf(1187), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_22"), 1264, intArrayOf(1245), 0.12f, 3, 27, fps = 0f, lift = 8, grain = 2),
            RpgArt.Prop(arrayOf("sk_village_foret_23"), 1264, intArrayOf(59), 0.12f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_24"), 1264, intArrayOf(125), 0.12f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_25"), 1264, intArrayOf(190), 0.12f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_26"), 1264, intArrayOf(261), 0.12f, 3, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_27"), 1264, intArrayOf(327), 0.12f, 3, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_28"), 1264, intArrayOf(388), 0.12f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_29"), 1264, intArrayOf(450), 0.12f, 3, 37, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_30"), 1264, intArrayOf(505), 0.12f, 3, 30, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_31"), 1264, intArrayOf(560), 0.12f, 3, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_32"), 1264, intArrayOf(620), 0.12f, 3, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_33"), 1264, intArrayOf(674), 0.12f, 3, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_34"), 1264, intArrayOf(735), 0.12f, 3, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_35"), 1264, intArrayOf(796), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_36"), 1264, intArrayOf(856), 0.12f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_37"), 1264, intArrayOf(915), 0.12f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_38"), 1264, intArrayOf(974), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_39"), 1264, intArrayOf(1033), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_40"), 1264, intArrayOf(1098), 0.12f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_41"), 1264, intArrayOf(1159), 0.12f, 3, 34, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_42"), 1264, intArrayOf(1219), 0.12f, 3, 33, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_43"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_village_foret_44"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_village_foret_45"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_village_foret_46"), 1400, intArrayOf(), 1f, 3, 25, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_village_foret_47"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_village_foret_48"), 1400, intArrayOf(), 1f, 3, 24, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_village_foret_49"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "village_foret", sky = 0xFF4573C9.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(20, intArrayOf(40), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(41), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(42), intArrayOf(0)),
                RpgArt.Group(23, intArrayOf(43), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(44), intArrayOf(0)),
                RpgArt.Group(22, intArrayOf(45), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(46), intArrayOf(0))))))

    private fun quartierDesMages() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_quartier_des_mages_0", 0f, 0f, 4),
            RpgArt.Layer("sk_quartier_des_mages_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_quartier_des_mages_2", 0.03f, 0f, 4),
            RpgArt.Layer("sk_quartier_des_mages_3", 0.05f, 0f, 4),
            RpgArt.Layer("sk_quartier_des_mages_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_4"), 545, intArrayOf(57), 0.1f, 4, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_5"), 545, intArrayOf(97), 0.1f, 4, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_6"), 545, intArrayOf(136), 0.1f, 4, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_7"), 545, intArrayOf(174), 0.1f, 4, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_8"), 545, intArrayOf(210), 0.1f, 4, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_9"), 545, intArrayOf(250), 0.1f, 4, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_10"), 545, intArrayOf(291), 0.1f, 4, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_11"), 545, intArrayOf(331), 0.1f, 4, 41, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_12"), 545, intArrayOf(373), 0.1f, 4, 42, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_13"), 545, intArrayOf(413), 0.1f, 4, 40, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_14"), 545, intArrayOf(451), 0.1f, 4, 39, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_15"), 545, intArrayOf(487), 0.1f, 4, 36, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_16"), 545, intArrayOf(525), 0.1f, 4, 38, fps = 0f, lift = 8, grain = 3),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_17"), 1400, intArrayOf(), 1f, 4, 42, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_18"), 1400, intArrayOf(), 1f, 4, 39, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_19"), 1400, intArrayOf(), 1f, 4, 41, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_20"), 1400, intArrayOf(), 1f, 4, 42, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_21"), 1400, intArrayOf(), 1f, 4, 44, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_22"), 1400, intArrayOf(), 1f, 4, 35, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_23"), 1400, intArrayOf(), 1f, 4, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_quartier_des_mages_24"), 1400, intArrayOf(), 1f, 4, 11, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "quartier_des_mages", sky = 0xFF12273B.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(40, intArrayOf(13), intArrayOf(0)),
                RpgArt.Group(37, intArrayOf(14), intArrayOf(0)),
                RpgArt.Group(39, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(40, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(42, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(33, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(20), intArrayOf(0))))))

    private fun arbresGeants() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_arbres_geants_0", 0f, 0f, 4),
            RpgArt.Layer("sk_arbres_geants_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_arbres_geants_2", 0.03f, 0f, 4),
            RpgArt.Layer("sk_arbres_geants_3", 0.05f, 0f, 4),
            RpgArt.Layer("sk_arbres_geants_25", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_arbres_geants_4"), 1412, intArrayOf(104), 0.16f, 4, 85, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_5"), 1412, intArrayOf(176), 0.16f, 4, 59, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_6"), 1412, intArrayOf(274), 0.16f, 4, 86, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_7"), 1412, intArrayOf(357), 0.16f, 4, 70, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_8"), 1412, intArrayOf(449), 0.16f, 4, 80, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_9"), 1412, intArrayOf(538), 0.16f, 4, 76, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_10"), 1412, intArrayOf(636), 0.16f, 4, 86, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_11"), 1412, intArrayOf(724), 0.16f, 4, 75, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_12"), 1412, intArrayOf(820), 0.16f, 4, 84, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_13"), 1412, intArrayOf(916), 0.16f, 4, 83, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_14"), 1412, intArrayOf(1001), 0.16f, 4, 72, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_15"), 1412, intArrayOf(1098), 0.16f, 4, 84, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_16"), 1412, intArrayOf(1196), 0.16f, 4, 85, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_17"), 1412, intArrayOf(1281), 0.16f, 4, 73, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_18"), 1412, intArrayOf(1379), 0.16f, 4, 85, fps = 0f, lift = 1, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_19"), 1400, intArrayOf(), 1f, 4, 40, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_20"), 1400, intArrayOf(), 1f, 4, 30, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_21"), 1400, intArrayOf(), 1f, 4, 29, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_arbres_geants_22"), 1400, intArrayOf(), 1f, 4, 29, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_23"), 1400, intArrayOf(), 1f, 4, 22, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_arbres_geants_24"), 1400, intArrayOf(), 1f, 4, 26, fps = 0f, lift = 14, grain = 3)),
        weather = RpgArt.NONE, skin = "arbres_geants", sky = 0xFF7693B3.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(38, intArrayOf(15), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(16), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(17), intArrayOf(0)),
                RpgArt.Group(27, intArrayOf(18), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(19), intArrayOf(0)),
                RpgArt.Group(24, intArrayOf(20), intArrayOf(0))))))

    private fun foretNoire() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_foret_noire_0", 0f, 0f, 4),
            RpgArt.Layer("sk_foret_noire_1", 0.01f, 0f, 4),
            RpgArt.Layer("sk_foret_noire_2", 0.05f, 0f, 4),
            RpgArt.Layer("sk_foret_noire_33", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_foret_noire_3"), 536, intArrayOf(51), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_4"), 536, intArrayOf(81), 0.1f, 3, 32, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_5"), 536, intArrayOf(117), 0.1f, 3, 38, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_6"), 536, intArrayOf(151), 0.1f, 3, 36, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_7"), 536, intArrayOf(180), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_8"), 536, intArrayOf(209), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_9"), 536, intArrayOf(239), 0.1f, 3, 32, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_10"), 536, intArrayOf(279), 0.1f, 3, 42, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_11"), 536, intArrayOf(313), 0.1f, 3, 36, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_12"), 536, intArrayOf(349), 0.1f, 3, 38, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_13"), 536, intArrayOf(378), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_14"), 536, intArrayOf(410), 0.1f, 3, 34, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_15"), 536, intArrayOf(438), 0.1f, 3, 30, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_16"), 536, intArrayOf(460), 0.1f, 3, 24, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_17"), 536, intArrayOf(489), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_18"), 536, intArrayOf(518), 0.1f, 3, 31, fps = 0f, lift = 8, grain = 1),
            RpgArt.Prop(arrayOf("sk_foret_noire_19"), 686, intArrayOf(52), 0.2f, 3, 33, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_20"), 686, intArrayOf(144), 0.2f, 3, 34, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_21"), 686, intArrayOf(238), 0.2f, 3, 36, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_22"), 686, intArrayOf(332), 0.2f, 3, 36, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_23"), 686, intArrayOf(425), 0.2f, 3, 36, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_24"), 686, intArrayOf(515), 0.2f, 3, 32, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_25"), 686, intArrayOf(608), 0.2f, 3, 36, fps = 0f, lift = 8, grain = 4),
            RpgArt.Prop(arrayOf("sk_foret_noire_26"), 1400, intArrayOf(), 1f, 3, 20, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_27"), 1400, intArrayOf(), 1f, 3, 22, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_28"), 1400, intArrayOf(), 1f, 3, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_29"), 1400, intArrayOf(), 1f, 3, 16, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_30"), 1400, intArrayOf(), 1f, 3, 11, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_31"), 1400, intArrayOf(), 1f, 3, 28, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_foret_noire_32"), 1400, intArrayOf(), 1f, 3, 12, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "foret_noire", sky = 0xFF12273B.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(18, intArrayOf(23), intArrayOf(0)),
                RpgArt.Group(20, intArrayOf(24), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(25), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(26), intArrayOf(0)),
                RpgArt.Group(9, intArrayOf(27), intArrayOf(0)),
                RpgArt.Group(26, intArrayOf(28), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(29), intArrayOf(0))))))

    private fun antreSorciere() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_antre_sorciere_0", 0.6f, 0f, 2),
            RpgArt.Layer("sk_antre_sorciere_13", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_antre_sorciere_1"), 1400, intArrayOf(), 1f, 1, 30, fps = 8f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_2"), 1400, intArrayOf(), 1f, 1, 23, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_3"), 1400, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_4"), 1400, intArrayOf(), 1f, 1, 14, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_5"), 1400, intArrayOf(), 1f, 1, 32, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_6"), 1400, intArrayOf(), 1f, 1, 30, fps = 8f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_7"), 1400, intArrayOf(), 1f, 1, 19, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_8"), 1400, intArrayOf(), 1f, 1, 12, fps = 8f, lift = 14, grain = 3),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_9"), 1400, intArrayOf(), 1f, 1, 18, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_10"), 1400, intArrayOf(), 1f, 1, 33, fps = 0f, lift = 14, grain = 4),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_11"), 1400, intArrayOf(), 1f, 1, 14, fps = 8f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_antre_sorciere_12"), 1400, intArrayOf(), 1f, 1, 16, fps = 0f, lift = 14, grain = 2)),
        weather = RpgArt.NONE, skin = "antre_sorciere", sky = 0xFF393043.toInt(),
        planes = arrayOf(
            RpgArt.Plane(1f, 2, arrayOf(
                RpgArt.Group(28, intArrayOf(0), intArrayOf(0)),
                RpgArt.Group(21, intArrayOf(1), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(2), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(3), intArrayOf(0)),
                RpgArt.Group(30, intArrayOf(4), intArrayOf(0)),
                RpgArt.Group(28, intArrayOf(5), intArrayOf(0)),
                RpgArt.Group(17, intArrayOf(6), intArrayOf(0)),
                RpgArt.Group(10, intArrayOf(7), intArrayOf(0)),
                RpgArt.Group(16, intArrayOf(8), intArrayOf(0)),
                RpgArt.Group(31, intArrayOf(9), intArrayOf(0)),
                RpgArt.Group(12, intArrayOf(10), intArrayOf(0)),
                RpgArt.Group(14, intArrayOf(11), intArrayOf(0))))))

    private fun montsNuages() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_monts_nuages_0", 0f, 0f, 2),
            RpgArt.Layer("sk_monts_nuages_1", 0.02f, 0f, 2),
            RpgArt.Layer("sk_monts_nuages_2", 0.11f, 0f, 2),
            RpgArt.Layer("sk_monts_nuages_3", 0.2f, 0f, 2),
            RpgArt.Layer("sk_monts_nuages_4", 1f, 0f, 1)),
        arrayOf(
            ),
        weather = RpgArt.NONE, skin = "monts_nuages", sky = 0xFF0098DC.toInt(),
        planes = arrayOf())

    private fun caveau() = RpgArt.WorldLook(
        arrayOf(RpgArt.Layer("sk_caveau_0", 1f, 0f, 4),
            RpgArt.Layer("sk_caveau_1", 1f, 0f, 2),
            RpgArt.Layer("sk_caveau_2", 1f, 0f, 2),
            RpgArt.Layer("sk_caveau_10", 1f, 0f, 1)),
        arrayOf(
            RpgArt.Prop(arrayOf("sk_caveau_3"), 2000, intArrayOf(368), 1f, 3, 75, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_caveau_4"), 2000, intArrayOf(266), 1f, 3, 59, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_caveau_5"), 2000, intArrayOf(204), 1f, 3, 42, fps = 0f, lift = 14, grain = 2),
            RpgArt.Prop(arrayOf("sk_caveau_6"), 2000, intArrayOf(40), 1f, 3, 27, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_caveau_7"), 2000, intArrayOf(142), 1f, 3, 27, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_caveau_8"), 2000, intArrayOf(108), 1f, 3, 58, fps = 0f, lift = 14, grain = 1),
            RpgArt.Prop(arrayOf("sk_caveau_9"), 2000, intArrayOf(175), 1f, 3, 28, fps = 0f, lift = 14, grain = 1)),
        weather = RpgArt.NONE, skin = "caveau", sky = 0xFF121117.toInt(),
        planes = arrayOf())
}
