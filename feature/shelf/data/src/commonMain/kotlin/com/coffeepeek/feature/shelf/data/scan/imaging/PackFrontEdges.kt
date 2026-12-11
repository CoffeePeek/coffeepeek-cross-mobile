package com.coffeepeek.feature.shelf.data.scan.imaging

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/** Image boundaries retain colour contrast: a dark bag and blue background can have equal luminance. */
internal class FrontEdges(val mask: BooleanArray, val angles: FloatArray)

internal fun frontEdges(gray: Plane, color: RgbPlanes? = null): FrontEdges {
    val channels = color?.let { listOf(it.r, it.g, it.b) } ?: listOf(gray)
    val smooth = channels.map { it.gaussianBlur(sigmaForKernel(3)) }
    val masks = smooth.map { it.canny(20f, 60f) }
    val gradients = smooth.map { it.sobel() }
    val mask = BooleanArray(gray.data.size) { i -> masks.any { it[i] } }
    val angles = FloatArray(mask.size) { i -> if (mask[i]) frontEdgeAngle(i, masks, gradients) else 0f }
    return FrontEdges(mask, angles)
}

private fun frontEdgeAngle(index: Int, masks: List<BooleanArray>, gradients: List<Pair<Plane, Plane>>): Float {
    var channel = 0
    var strongest = -1f
    for (candidate in masks.indices) {
        if (!masks[candidate][index]) continue
        val magnitude = abs(gradients[candidate].first.data[index]) + abs(gradients[candidate].second.data[index])
        if (magnitude <= strongest) continue
        strongest = magnitude
        channel = candidate
    }
    val (gx, gy) = gradients[channel]
    val angle = atan2(gy.data[index], gx.data[index])
    return ((angle % PI.toFloat()) + PI.toFloat()) % PI.toFloat()
}
