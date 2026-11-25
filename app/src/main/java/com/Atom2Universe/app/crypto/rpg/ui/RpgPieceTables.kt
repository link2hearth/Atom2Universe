package com.Atom2Universe.app.crypto.rpg.ui

/** Écrit par tools/pixel/convertir_gandalf_heros.py : ne pas modifier à la main. */
internal object RpgPieceTables {
    /**
     * La coiffe de chaque dessin de casque (rang de [RpgArt.designIndex]), répartie à la main d'après son nom :
     * g garde, v nasal, h cornes, c chaperon, k citrouille, n mineur, f paille, q casquette, e bonnet à plume,
     * r grand chapeau à plume, w sorcière, d voile de pharaon, u oreilles, m masque, p masque à bec, b foulard, t peinture.
     */
    const val HELMS = "chtpqmknrvgrdpegwhbvpcghkhghggmhgnvrveghvgvedvgvvcuccbfdgdpvrrpdrvghgghhghvhrhhvmgwhvugmrrmhdhgm"

    /** Les coiffes qui laissent voir les cheveux (chapeaux, masques) ; les autres les cachent. */
    const val KEEP_HAIR = "nfqerwdumpbt"

    /** L'armure de chaque dessin d'armure : a armure (mailles, corset armuré), l légère (chemise, corset), r robe. */
    const val ARMORS = "lallllallaaaaaallllaaaallalaaalaaaaaaaaaaaaaaaaaalaaaaaaaaaaaararraaaaaalraaaaaaaaaaaaarrrrrlaraaaaaalaaaaaaaraaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"

    /** La valeur moyenne (de 0 à 1) de chaque calque : recoloré, il garde ses ombres et ses lumières. */
    val MEANS = mapOf(
        "cape" to 0.431f,
        "f_armor" to 0.334f,
        "f_bodice" to 0.608f,
        "f_boots" to 0.196f,
        "f_corset" to 0.534f,
        "f_gloves" to 0.900f,
        "f_hair0" to 0.289f,
        "f_hair1" to 0.344f,
        "f_hair10" to 0.291f,
        "f_hair11" to 0.321f,
        "f_hair12" to 0.137f,
        "f_hair13" to 0.327f,
        "f_hair14" to 0.178f,
        "f_hair15" to 0.322f,
        "f_hair2" to 0.370f,
        "f_hair3" to 0.272f,
        "f_hair4" to 0.367f,
        "f_hair5" to 0.368f,
        "f_hair6" to 0.341f,
        "f_hair7" to 0.496f,
        "f_hair8" to 0.512f,
        "f_hair9" to 0.521f,
        "f_helm_b" to 0.309f,
        "f_helm_c" to 0.463f,
        "f_helm_d" to 0.797f,
        "f_helm_e" to 0.591f,
        "f_helm_f" to 0.693f,
        "f_helm_g" to 0.764f,
        "f_helm_h" to 0.701f,
        "f_helm_k" to 0.632f,
        "f_helm_m" to 0.781f,
        "f_helm_n" to 0.564f,
        "f_helm_p" to 0.860f,
        "f_helm_q" to 0.661f,
        "f_helm_r" to 0.582f,
        "f_helm_t" to 0.576f,
        "f_helm_u" to 0.854f,
        "f_helm_v" to 0.719f,
        "f_helm_w" to 0.318f,
        "f_shield" to 0.296f,
        "f_short" to 0.691f,
        "f_skin" to 0.852f,
        "f_skirt" to 0.698f,
        "f_sword" to 0.884f,
        "f_thigh" to 0.231f,
        "m_boots" to 0.195f,
        "m_gloves" to 0.223f,
        "m_hair0" to 0.291f,
        "m_hair1" to 0.321f,
        "m_hair10" to 0.366f,
        "m_hair11" to 0.368f,
        "m_hair12" to 0.341f,
        "m_hair13" to 0.496f,
        "m_hair14" to 0.512f,
        "m_hair15" to 0.521f,
        "m_hair2" to 0.137f,
        "m_hair3" to 0.327f,
        "m_hair4" to 0.178f,
        "m_hair5" to 0.322f,
        "m_hair6" to 0.289f,
        "m_hair7" to 0.344f,
        "m_hair8" to 0.370f,
        "m_hair9" to 0.272f,
        "m_helm_b" to 0.309f,
        "m_helm_c" to 0.463f,
        "m_helm_d" to 0.798f,
        "m_helm_e" to 0.435f,
        "m_helm_f" to 0.693f,
        "m_helm_g" to 0.764f,
        "m_helm_h" to 0.701f,
        "m_helm_k" to 0.632f,
        "m_helm_m" to 0.678f,
        "m_helm_n" to 0.564f,
        "m_helm_p" to 0.836f,
        "m_helm_q" to 0.661f,
        "m_helm_r" to 0.582f,
        "m_helm_t" to 0.576f,
        "m_helm_u" to 0.854f,
        "m_helm_v" to 0.719f,
        "m_helm_w" to 0.318f,
        "m_mail" to 0.569f,
        "m_pants" to 0.462f,
        "m_shield" to 0.296f,
        "m_shirt" to 0.770f,
        "m_skin" to 0.861f,
        "m_sword" to 0.884f,
    )

    /** Le seuil de valeur sous lequel un pixel reste tel quel quand le jeu recolore un calque : les traits noirs. */
    const val FLOOR = 0.120f

    /** Les calques qui ont un autre seuil que [FLOOR]. */
    val FLOORS = mapOf(
        "m_helm_m" to 0.200f,
    )

    /**
     * Le nombre de coupes de cheveux de lui et d'elle : les calques m_hair0, m_hair1…, f_hair0… Chacun a toutes
     * les coupes du pack, les siennes d'abord, puis celles de l'autre, posées sur sa tête.
     */
    val HAIR_STYLES = intArrayOf(16, 16)

    /**
     * Les teintes de cheveux, dans l'ordre des pastilles du choix, chacune en quatre tons du plus sombre au plus clair :
     * noir, brun, chatain, roux, blond, platine, blanc, gris, rose, rouge, violet, bleu, turquoise, vert.
     */
    val HAIR_RAMPS = arrayOf(
        "0a0b08 171514 232220 383633",
        "140b0f 2c221d 402d20 523f2d",
        "211209 593b1f 865828 b57736",
        "2c0c0f 67191e 852820 993a20",
        "634219 a67730 c29a44 e6c963",
        "6e6650 a39c80 cfc8a8 f1eed8",
        "819796 a8b5b2 c7cfcc ebede9",
        "202e37 394a50 577277 819796",
        "753c54 cf657f ed8099 fdcbb0",
        "411d31 752438 a53030 cf573c",
        "45293f 6b3e75 905ea9 a884f3",
        "253a5e 3c5e8b 4f8fba 73bed3",
        "0b5e65 0b8a8f 0eaf9b 30e1b9",
        "25562e 468232 75a743 a8ca58",
    )

    /** Pour chaque coupe : ses couleurs dans le fichier (traits compris), que le jeu repeint ; les autres restent. */
    val HAIR_TONES = mapOf(
        "m_hair0" to "211209 593b1f 865828",
        "m_hair1" to "211209 593b1f 865828 b57736",
        "m_hair2" to "0a0b08 171514 232220",
        "m_hair3" to "211209 593b1f 865828 b57736",
        "m_hair4" to "0a0b08 171514 232220 383633",
        "m_hair5" to "211209 593b1f 865828 b57736",
        "m_hair6" to "211209 593b1f 865828",
        "m_hair7" to "211209 5e2027 593b1f 912b2e 865828 b92a3b b57736 d3ba4f",
        "m_hair8" to "211209 593b1f 865828 b57736",
        "m_hair9" to "211209 593b1f 865828",
        "m_hair10" to "211209 593b1f 865828 b57736",
        "m_hair11" to "211209 593b1f 865828 b57736",
        "m_hair12" to "211209 593b1f 865828 b57736",
        "m_hair13" to "3f0524 751e0e 963014 d2531a",
        "m_hair14" to "472819 4b2122 6a2f21 7e3c21 a44b31",
        "m_hair15" to "593b1f 865828 ac8638",
        "f_hair0" to "211209 593b1f 865828",
        "f_hair1" to "211209 5e2027 593b1f 912b2e 865828 b92a3b b57736 d3ba4f",
        "f_hair2" to "211209 593b1f 865828 b57736",
        "f_hair3" to "211209 593b1f 865828",
        "f_hair4" to "211209 593b1f 865828 b57736",
        "f_hair5" to "211209 593b1f 865828 b57736",
        "f_hair6" to "211209 593b1f 865828 b57736",
        "f_hair7" to "3f0524 751e0e 963014 d2531a",
        "f_hair8" to "472819 4b2122 6a2f21 7e3c21 a44b31",
        "f_hair9" to "593b1f 865828 ac8638",
        "f_hair10" to "211209 593b1f 865828",
        "f_hair11" to "211209 593b1f 865828 b57736",
        "f_hair12" to "0a0b08 171514 232220",
        "f_hair13" to "211209 593b1f 865828 b57736",
        "f_hair14" to "0a0b08 171514 232220 383633",
        "f_hair15" to "211209 593b1f 865828 b57736",
    )

    /** Ce que devient chacune de ces couleurs dans chaque teinte de [HAIR_RAMPS] (une teinte par « | »). */
    val HAIR_PAINTS = mapOf(
        "m_hair0" to "0a0b08 171514 232220|13131c 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "m_hair1" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair2" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 a67730 c29a44|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "m_hair3" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair4" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair5" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair6" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "m_hair7" to "0a0b08 5e2027 171514 912b2e 232220 b92a3b 383633 d3ba4f|140b0f 5e2027 2c221d 912b2e 402d20 b92a3b 523f2d d3ba4f|211209 5e2027 593b1f 912b2e 865828 b92a3b b57736 d3ba4f|2c0c0f 5e2027 67191e 912b2e 852820 b92a3b 993a20 d3ba4f|634219 5e2027 a67730 912b2e c29a44 b92a3b e6c963 d3ba4f|6e6650 5e2027 a39c80 912b2e cfc8a8 b92a3b f1eed8 d3ba4f|819796 5e2027 a8b5b2 912b2e c7cfcc b92a3b ebede9 d3ba4f|202e37 5e2027 394a50 912b2e 577277 b92a3b 819796 d3ba4f|753c54 5e2027 cf657f 912b2e ed8099 b92a3b fdcbb0 d3ba4f|411d31 5e2027 752438 912b2e a53030 b92a3b cf573c d3ba4f|45293f 5e2027 6b3e75 912b2e 905ea9 b92a3b a884f3 d3ba4f|253a5e 5e2027 3c5e8b 912b2e 4f8fba b92a3b 73bed3 d3ba4f|0b5e65 5e2027 0b8a8f 912b2e 0eaf9b b92a3b 30e1b9 d3ba4f|25562e 5e2027 468232 912b2e 75a743 b92a3b a8ca58 d3ba4f",
        "m_hair8" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair9" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "m_hair10" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair11" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair12" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair13" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "m_hair14" to "0a0b08 0a0b08 171514 232220 383633|140b0f 140b0f 2c221d 402d20 523f2d|211209 211209 593b1f 865828 b57736|2c0c0f 2c0c0f 67191e 852820 993a20|634219 634219 a67730 c29a44 e6c963|6e6650 6e6650 a39c80 cfc8a8 f1eed8|819796 819796 a8b5b2 c7cfcc ebede9|202e37 202e37 394a50 577277 819796|753c54 753c54 cf657f ed8099 fdcbb0|411d31 411d31 752438 a53030 cf573c|45293f 45293f 6b3e75 905ea9 a884f3|253a5e 253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 25562e 468232 75a743 a8ca58",
        "m_hair15" to "171514 232220 383633|2c221d 402d20 523f2d|593b1f 865828 b57736|67191e 852820 993a20|a67730 c29a44 e6c963|a39c80 cfc8a8 f1eed8|a8b5b2 c7cfcc ebede9|394a50 577277 819796|cf657f ed8099 fdcbb0|752438 a53030 cf573c|6b3e75 905ea9 a884f3|3c5e8b 4f8fba 73bed3|0b8a8f 0eaf9b 30e1b9|468232 75a743 a8ca58",
        "f_hair0" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "f_hair1" to "0a0b08 5e2027 171514 912b2e 232220 b92a3b 383633 d3ba4f|140b0f 5e2027 2c221d 912b2e 402d20 b92a3b 523f2d d3ba4f|211209 5e2027 593b1f 912b2e 865828 b92a3b b57736 d3ba4f|2c0c0f 5e2027 67191e 912b2e 852820 b92a3b 993a20 d3ba4f|634219 5e2027 a67730 912b2e c29a44 b92a3b e6c963 d3ba4f|6e6650 5e2027 a39c80 912b2e cfc8a8 b92a3b f1eed8 d3ba4f|819796 5e2027 a8b5b2 912b2e c7cfcc b92a3b ebede9 d3ba4f|202e37 5e2027 394a50 912b2e 577277 b92a3b 819796 d3ba4f|753c54 5e2027 cf657f 912b2e ed8099 b92a3b fdcbb0 d3ba4f|411d31 5e2027 752438 912b2e a53030 b92a3b cf573c d3ba4f|45293f 5e2027 6b3e75 912b2e 905ea9 b92a3b a884f3 d3ba4f|253a5e 5e2027 3c5e8b 912b2e 4f8fba b92a3b 73bed3 d3ba4f|0b5e65 5e2027 0b8a8f 912b2e 0eaf9b b92a3b 30e1b9 d3ba4f|25562e 5e2027 468232 912b2e 75a743 b92a3b a8ca58 d3ba4f",
        "f_hair2" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair3" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "f_hair4" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair5" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair6" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair7" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair8" to "0a0b08 0a0b08 171514 232220 383633|140b0f 140b0f 2c221d 402d20 523f2d|211209 211209 593b1f 865828 b57736|2c0c0f 2c0c0f 67191e 852820 993a20|634219 634219 a67730 c29a44 e6c963|6e6650 6e6650 a39c80 cfc8a8 f1eed8|819796 819796 a8b5b2 c7cfcc ebede9|202e37 202e37 394a50 577277 819796|753c54 753c54 cf657f ed8099 fdcbb0|411d31 411d31 752438 a53030 cf573c|45293f 45293f 6b3e75 905ea9 a884f3|253a5e 253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 25562e 468232 75a743 a8ca58",
        "f_hair9" to "171514 232220 383633|2c221d 402d20 523f2d|593b1f 865828 b57736|67191e 852820 993a20|a67730 c29a44 e6c963|a39c80 cfc8a8 f1eed8|a8b5b2 c7cfcc ebede9|394a50 577277 819796|cf657f ed8099 fdcbb0|752438 a53030 cf573c|6b3e75 905ea9 a884f3|3c5e8b 4f8fba 73bed3|0b8a8f 0eaf9b 30e1b9|468232 75a743 a8ca58",
        "f_hair10" to "0a0b08 171514 232220|13131c 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 c29a44 e6c963|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "f_hair11" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair12" to "0a0b08 171514 232220|140b0f 2c221d 402d20|211209 593b1f 865828|2c0c0f 67191e 852820|634219 a67730 c29a44|6e6650 a39c80 cfc8a8|819796 a8b5b2 c7cfcc|202e37 394a50 577277|753c54 cf657f ed8099|411d31 752438 a53030|45293f 6b3e75 905ea9|253a5e 3c5e8b 4f8fba|0b5e65 0b8a8f 0eaf9b|25562e 468232 75a743",
        "f_hair13" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair14" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
        "f_hair15" to "0a0b08 171514 232220 383633|140b0f 2c221d 402d20 523f2d|211209 593b1f 865828 b57736|2c0c0f 67191e 852820 993a20|634219 a67730 c29a44 e6c963|6e6650 a39c80 cfc8a8 f1eed8|819796 a8b5b2 c7cfcc ebede9|202e37 394a50 577277 819796|753c54 cf657f ed8099 fdcbb0|411d31 752438 a53030 cf573c|45293f 6b3e75 905ea9 a884f3|253a5e 3c5e8b 4f8fba 73bed3|0b5e65 0b8a8f 0eaf9b 30e1b9|25562e 468232 75a743 a8ca58",
    )
}
