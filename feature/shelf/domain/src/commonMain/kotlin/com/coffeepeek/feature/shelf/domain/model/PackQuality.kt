package com.coffeepeek.feature.shelf.domain.model

/** Pre-moderation signals of one processed photo; each is cheap to collect from the scan pipeline. */
data class PackQuality(
    /** Mean share of each quad side lying on a real edge along it. */
    val sideSupport: Double,
    /** Width / height of the rectified bag. */
    val aspect: Double,
    /** Largest corner deviation from 90 degrees in the photo. */
    val angleDeviation: Double,
    /** Share of the frame covered by the quad. */
    val quadShare: Double,
    /** Share of the frame border covered by the subject (bag cut by the frame). */
    val borderTouch: Double,
    /** Textured subject (beans, crumbs) outside the quad, relative to the quad area. */
    val clutterOutside: Double,
    /** Share of the rectified bag needing repair; inpainting is optional. */
    val repaintShare: Double,
    /** Share of the bag under strong broad glare. */
    val strongGlare: Double,
)

enum class PackModerationStatus { Accepted, AcceptedWithHint, Retake }

/** Reasons in the order the user should read them; the UI maps each to a string resource. */
enum class PackModerationReason { EdgesNotFound, NotWholeBag, TooFar, OutOfFrame, ObjectsOnBag, BagCovered, Tilted, MoveCloser, Glare }

data class PackModeration(val status: PackModerationStatus, val reasons: List<PackModerationReason>)
