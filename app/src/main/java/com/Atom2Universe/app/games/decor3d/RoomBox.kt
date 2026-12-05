package com.Atom2Universe.app.games.decor3d

/** Les mêmes boîtes décrivent les meshes et les volumes solides du mobilier. */
internal data class RoomBox(
    val x: Float, val y: Float, val z: Float,
    val width: Float, val height: Float, val depth: Float, val color: Int
) {
    val left get() = x - width * 0.5f
    val right get() = x + width * 0.5f
    val bottom get() = y - height * 0.5f
    val top get() = y + height * 0.5f
    val back get() = z - depth * 0.5f
    val front get() = z + depth * 0.5f
}
