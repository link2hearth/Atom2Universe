package com.Atom2Universe.app.games.decor3d

import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(scale: Float) = Vec3(x * scale, y * scale, z * scale)

    fun normalized(): Vec3 {
        val length = sqrt(x * x + y * y + z * z).coerceAtLeast(0.0001f)
        return Vec3(x / length, y / length, z / length)
    }
}
