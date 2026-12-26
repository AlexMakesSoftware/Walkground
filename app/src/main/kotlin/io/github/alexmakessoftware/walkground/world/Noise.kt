package io.github.alexmakessoftware.walkground.world

import kotlin.math.floor

private const val X_MULTIPLIER = 374761393
private const val Y_MULTIPLIER = 668265263
private const val SEED_MULTIPLIER = 1274126177
private const val FIRST_MIXER = 1103515245
private const val SECOND_MIXER = 2246822519L.toInt()
private const val UNSIGNED_INT_RANGE = 4294967296.0

internal fun asFraction(bits: Int): Double = bits.toUInt().toDouble() / UNSIGNED_INT_RANGE

/** A fixed random value, 0 to 1, for each grid point. */
fun hashNoise(x: Int, y: Int, seed: Int): Double {
    var hash = (x * X_MULTIPLIER) xor (y * Y_MULTIPLIER) xor (seed * SEED_MULTIPLIER)
    hash = (hash xor (hash ushr 13)) * FIRST_MIXER
    hash = (hash xor (hash ushr 16)) * SECOND_MIXER
    return asFraction(hash xor (hash ushr 13))
}

/** [hashNoise] smoothed between the grid points. */
fun valueNoise(x: Double, y: Double, seed: Int): Double {
    val left = floor(x)
    val top = floor(y)
    val column = left.toInt()
    val row = top.toInt()
    val across = smoothStep(0.0, 1.0, x - left)
    val down = smoothStep(0.0, 1.0, y - top)
    return lerp(
        lerp(hashNoise(column, row, seed), hashNoise(column + 1, row, seed), across),
        lerp(hashNoise(column, row + 1, seed), hashNoise(column + 1, row + 1, seed), across),
        down,
    )
}
