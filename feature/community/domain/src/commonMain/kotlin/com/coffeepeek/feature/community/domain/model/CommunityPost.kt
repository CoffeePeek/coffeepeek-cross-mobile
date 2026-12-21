package com.coffeepeek.feature.community.domain.model

enum class PostVisibility { Private, Public }

enum class PostModeration { NotSubmitted, Pending, Approved, Rejected, Unknown }

data class PostRating(val place: Int, val service: Int, val coffee: Int)

/** [id] is the opaque public identity (author blocking); [slug] is the canonical profile slug. */
/** [streakDays] is the author's current consecutive check-in days; 0 when unknown. */
data class PostAuthor(val id: String?, val slug: String?, val name: String, val avatarUrl: String?, val streakDays: Int = 0)

data class PostDrink(val slug: String?, val customName: String?, val nameRu: String?, val nameEn: String?)

data class HomePreparation(
    val preparedOn: String,
    val brewMethodCode: String?,
    val beanName: String?,
    val doseGrams: Double?,
    val brewDurationSeconds: Int?,
    val tasteScore: Int?,
    val roasterName: String? = null,
    /** The catalogue coffee's current public slug, while it is published. */
    val coffeeProductSlug: String? = null,
    /** The post's own copy of the shelf-bag card, when the author shows the bag. */
    val shelfBagCardUrl: String? = null,
)

/** [thumbnails] may hold an empty string for a photo that has no usable feed variant; [details] falls back to the original. */
data class PostPhotos(val originals: List<String>, val thumbnails: List<String>, val details: List<String>,
    /** Width / height of each usable preview, in the same order as [originals]. */
    val aspectRatios: List<Double?> = emptyList()) {
    /** The sharper source an inline photo may upgrade to: its detail variant, else the original; the full original stays for the viewer. */
    fun inlineSource(index: Int): String? =
        (details.getOrNull(index)?.takeIf(String::isNotBlank) ?: originals.getOrNull(index))?.takeIf(String::isNotBlank)

    companion object { val None = PostPhotos(emptyList(), emptyList(), emptyList()) }
}

/** One check-in as the timeline shows it, for a shop visit ([home] is null) or a home preparation. */
data class CommunityPost(
    val id: String,
    val shopSlug: String,
    val shopName: String,
    val author: PostAuthor,
    val note: String,
    val createdAt: String,
    val visitedAt: String,
    val photos: PostPhotos,
    val rating: PostRating?,
    val drink: PostDrink?,
    val visibility: PostVisibility,
    val moderation: PostModeration,
    val contentRevision: Int,
    val rejectionReason: String?,
    val helpfulCount: Int,
    val isHelpfulByCurrentUser: Boolean,
    val isHome: Boolean,
    val home: HomePreparation?,
)
