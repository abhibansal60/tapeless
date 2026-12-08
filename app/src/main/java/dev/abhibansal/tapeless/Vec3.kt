package dev.abhibansal.tapeless

import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun distanceTo(o: Vec3): Float {
        val dx = x - o.x
        val dy = y - o.y
        val dz = z - o.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

fun pathLength(points: List<Vec3>): Float = points.zipWithNext { a, b -> a.distanceTo(b) }.sum()
