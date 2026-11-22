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
        "f_armor" to 0.363f,
        "f_bodice" to 0.608f,
        "f_boots" to 0.231f,
        "f_corset" to 0.554f,
        "f_gloves" to 0.900f,
        "f_hair" to 0.285f,
        "f_helm_b" to 0.357f,
        "f_helm_c" to 0.546f,
        "f_helm_d" to 0.797f,
        "f_helm_e" to 0.615f,
        "f_helm_f" to 0.717f,
        "f_helm_g" to 0.764f,
        "f_helm_h" to 0.701f,
        "f_helm_k" to 0.632f,
        "f_helm_m" to 0.781f,
        "f_helm_n" to 0.598f,
        "f_helm_p" to 0.860f,
        "f_helm_q" to 0.661f,
        "f_helm_r" to 0.582f,
        "f_helm_t" to 0.576f,
        "f_helm_u" to 0.854f,
        "f_helm_v" to 0.719f,
        "f_helm_w" to 0.372f,
        "f_shield" to 0.352f,
        "f_skin" to 0.856f,
        "f_skirt" to 0.698f,
        "f_sword" to 0.884f,
        "m_boots" to 0.231f,
        "m_gloves" to 0.251f,
        "m_hair" to 0.449f,
        "m_helm_b" to 0.357f,
        "m_helm_c" to 0.546f,
        "m_helm_d" to 0.798f,
        "m_helm_e" to 0.476f,
        "m_helm_f" to 0.717f,
        "m_helm_g" to 0.764f,
        "m_helm_h" to 0.701f,
        "m_helm_k" to 0.632f,
        "m_helm_m" to 0.678f,
        "m_helm_n" to 0.598f,
        "m_helm_p" to 0.836f,
        "m_helm_q" to 0.661f,
        "m_helm_r" to 0.582f,
        "m_helm_t" to 0.576f,
        "m_helm_u" to 0.854f,
        "m_helm_v" to 0.719f,
        "m_helm_w" to 0.373f,
        "m_mail" to 0.569f,
        "m_pants" to 0.555f,
        "m_shield" to 0.352f,
        "m_shirt" to 0.770f,
        "m_skin" to 0.864f,
        "m_sword" to 0.884f,
    )
}
