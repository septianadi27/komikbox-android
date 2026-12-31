package id.septianadi27.komikbox.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiEnvelope<T>(
    val retcode: Int = 0,
    val message: String? = null,
    val meta: Meta? = null,
    val data: T? = null
)

@Serializable
data class Meta(
    @SerialName("has_next") val hasNext: Boolean? = null,
    val limit: Int? = null,
    val offset: Int? = null,
    @SerialName("next_cursor") val nextCursor: String? = null
)

@Serializable
data class TaxonomyRef(
    @SerialName("taxonomy_id") val taxonomyId: Int? = null,
    val slug: String? = null,
    val name: String? = null
)

@Serializable
data class TaxonomyItem(
    @SerialName("taxonomy_id") val taxonomyId: Int? = null,
    val slug: String? = null,
    val name: String? = null,
    val type: String? = null
)

@Serializable
data class MangaCard(
    @SerialName("manga_id") val mangaId: String,
    val title: String,
    @SerialName("alternative_title") val alternativeTitle: String? = null,
    @SerialName("badge_text") val badgeText: String? = null,
    val description: String? = null,
    val status: Int? = null,
    @SerialName("release_year") val releaseYear: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    @SerialName("cover_portrait_url") val coverPortraitUrl: String? = null,
    @SerialName("latest_chapter_id") val latestChapterId: String? = null,
    @SerialName("latest_chapter_number") val latestChapterNumber: Double? = null,
    @SerialName("latest_chapter_time") val latestChapterTime: String? = null,
    @SerialName("view_count") val viewCount: Int? = null,
    @SerialName("bookmark_count") val bookmarkCount: Int? = null,
    val rank: Int? = null,
    @SerialName("user_rate") val userRate: Double? = null,
    val taxonomy: Map<String, List<TaxonomyRef>>? = null
) {
    val coverUrl: String?
        get() {
            for (raw in listOf(coverPortraitUrl, coverImageUrl)) {
                if (!raw.isNullOrBlank()) return raw.trim()
            }
            return null
        }
    val formatText: String?
        get() = taxonomy?.get("Format")?.firstOrNull()?.name?.takeIf { it.isNotBlank() }
    val statusText: String?
        get() = when (status) { 1 -> "Ongoing"; 2 -> "Tamat"; 3 -> "Hiatus"; else -> null }
}

@Serializable
data class MangaDetail(
    val id: Int? = null,
    @SerialName("manga_id") val mangaId: String,
    val title: String,
    val description: String? = null,
    @SerialName("alternative_title") val alternativeTitle: String? = null,
    @SerialName("release_year") val releaseYear: String? = null,
    val status: Int? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    @SerialName("cover_portrait_url") val coverPortraitUrl: String? = null,
    @SerialName("view_count") val viewCount: Int? = null,
    @SerialName("user_rate") val userRate: Double? = null,
    @SerialName("weighted_score") val weightedScore: Double? = null,
    @SerialName("latest_chapter_id") val latestChapterId: String? = null,
    @SerialName("latest_chapter_number") val latestChapterNumber: Double? = null,
    @SerialName("latest_chapter_time") val latestChapterTime: String? = null,
    @SerialName("country_id") val countryId: String? = null,
    @SerialName("bookmark_count") val bookmarkCount: Int? = null,
    @SerialName("total_chapters") val totalChapters: Int? = null,
    @SerialName("rating_count") val ratingCount: Int? = null,
    val rank: Int? = null,
    val taxonomy: Map<String, List<TaxonomyRef>>? = null
) {
    val coverUrl: String?
        get() {
            for (raw in listOf(coverPortraitUrl, coverImageUrl)) {
                if (!raw.isNullOrBlank()) return raw.trim()
            }
            return null
        }
    val statusText: String?
        get() = when (status) { 1 -> "Ongoing"; 2 -> "Tamat"; 3 -> "Hiatus"; else -> null }
}

@Serializable
data class ChapterSummary(
    @SerialName("chapter_id") val chapterId: String,
    @SerialName("manga_id") val mangaId: String,
    @SerialName("chapter_title") val chapterTitle: String? = null,
    @SerialName("chapter_number") val chapterNumber: Double = 0.0,
    @SerialName("thumbnail_image_url") val thumbnailImageUrl: String? = null,
    @SerialName("view_count") val viewCount: Int? = null,
    @SerialName("release_date") val releaseDate: String? = null
)

@Serializable
data class ChapterContent(
    val path: String? = null,
    val data: List<String>? = null,
    val dims: List<List<Int>>? = null
)

@Serializable
data class ChapterDetail(
    @SerialName("chapter_id") val chapterId: String,
    @SerialName("manga_id") val mangaId: String,
    @SerialName("chapter_number") val chapterNumber: Double = 0.0,
    @SerialName("chapter_title") val chapterTitle: String? = null,
    @SerialName("base_url") val baseUrl: String? = null,
    @SerialName("base_url_low") val baseUrlLow: String? = null,
    val chapter: ChapterContent? = null,
    @SerialName("thumbnail_image_url") val thumbnailImageUrl: String? = null,
    @SerialName("view_count") val viewCount: Int? = null,
    @SerialName("prev_chapter_id") val prevChapterId: String? = null,
    @SerialName("prev_chapter_number") val prevChapterNumber: Double? = null,
    @SerialName("next_chapter_id") val nextChapterId: String? = null,
    @SerialName("next_chapter_number") val nextChapterNumber: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null
) {
    val previousId: String? get() = prevChapterId?.takeIf { it.isNotBlank() }
    val nextId: String? get() = nextChapterId?.takeIf { it.isNotBlank() }
}

@Serializable
data class RecommendationListDetail(
    val list: RecommendationList? = null,
    val mangas: List<MangaCard>? = null
)

@Serializable
data class RecommendationList(
    val slug: String,
    val name: String? = null,
    val description: String? = null,
    @SerialName("item_count") val itemCount: Int? = null
)

@Serializable
data class SimilarMangas(val mangas: List<MangaCard>? = null)

data class PageImage(val url: String, val width: Int, val height: Int)

object ImageUrl {
    fun pageUrl(base: String, path: String, file: String): String? {
        if (base.isEmpty() || file.isEmpty()) return null
        val b = base.trimEnd('/')
        val p = if (path.startsWith("/")) path else "/$path"
        return b + p + file
    }

    fun pages(chapter: ChapterDetail, lowQuality: Boolean): List<PageImage> {
        val low = chapter.baseUrlLow ?: ""
        val base = if (lowQuality && low.isNotEmpty()) low else (chapter.baseUrl ?: low)
        val path = chapter.chapter?.path ?: ""
        val files = chapter.chapter?.data ?: emptyList()
        val dims = chapter.chapter?.dims ?: emptyList()
        return files.mapIndexedNotNull { idx, file ->
            val url = pageUrl(base, path, file) ?: return@mapIndexedNotNull null
            val dim = dims.getOrNull(idx)
            PageImage(url, dim?.getOrNull(0) ?: 0, dim?.getOrNull(1) ?: 0)
        }
    }
}

object Formatters {
    fun chapter(value: Double): String =
        if (value == Math.floor(value)) value.toLong().toString() else String.format("%.1f", value)

    fun compact(value: Int): String = when {
        value >= 1_000_000_000 -> String.format("%.1fB", value / 1e9)
        value >= 1_000_000 -> String.format("%.1fM", value / 1e6)
        value >= 1_000 -> String.format("%.1fK", value / 1e3)
        else -> value.toString()
    }

    fun bytes(value: Long): String = android.text.format.Formatter.formatShortFileSize(null, value)
}
