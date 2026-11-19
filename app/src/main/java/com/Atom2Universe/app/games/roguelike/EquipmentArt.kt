package com.Atom2Universe.app.games.roguelike

import android.graphics.Bitmap
import android.util.LruCache

internal val Equipment.inventoryColor: Int get() = if (isotopeZ != null) EquipmentArt.LEGENDARY else rarity.colorArgb

/** Les icônes d'objets des panneaux Android (inventaire, forge) : les mêmes sprites que sur le héros, doublés. */
internal object EquipmentArt {
    /** Le set d'isotope, « Légendaire » : l'or, au-dessus de l'Épique violet. */
    const val LEGENDARY = 0xFFFFD54F.toInt()
    private val cache = LruCache<String, Bitmap>(128)

    fun icon(item: Equipment): Bitmap {
        val key = "${item.base}:${item.weight}:${item.isotopeZ != null}"
        return cache.get(key) ?: DgArt.current.let { art -> art.bitmap(art.itemSprite(item, 2)) }.also { cache.put(key, it) }
    }

    fun empty(slot: EquipSlot): Bitmap = icon(Equipment(
        base = ItemBase.entries.first { it.slot == slot }, power = 1, rarity = Rarity.COMMON,
        damageMin = 0, damageMax = 0, armor = 0, implicits = emptyList(), affixes = emptyList(),
        lootId = 0,
    ))
}
