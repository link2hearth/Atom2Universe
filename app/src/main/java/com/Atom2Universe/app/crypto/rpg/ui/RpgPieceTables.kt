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
        "f_hair" to 0.246f,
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
        "f_skin" to 0.852f,
        "f_skirt" to 0.698f,
        "f_sword" to 0.884f,
        "f_thigh" to 0.231f,
        "m_boots" to 0.195f,
        "m_gloves" to 0.223f,
        "m_hair" to 0.328f,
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
}
