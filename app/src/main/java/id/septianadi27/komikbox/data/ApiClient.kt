package id.septianadi27.komikbox.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

class ApiClient(var baseUrl: String = DEFAULT_BASE) {
    companion object {
        const val DEFAULT_BASE = "https://api.shinigami.io/v1"
        val json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val detailCache = mutableMapOf<String, Pair<MangaDetail, Long>>()
    private val chapterCache = mutableMapOf<String, Pair<List<ChapterSummary>, Long>>()

    private suspend inline fun <reified T> envelope(path: String, query: Map<String, String> = emptyMap()): ApiEnvelope<T> {
        val url = baseUrl.trimEnd('/') + "/" + path.trimStart('/')
        val builder = (url.toHttpUrlOrNull() ?: throw ApiException("Alamat server tidak valid")).newBuilder()
        query.forEach { (k, v) -> if (v.isNotEmpty()) builder.addQueryParameter(k, v) }
        val request = Request.Builder().url(builder.build()).header("Accept", "application/json").build()
        val body = withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw ApiException("Server menjawab ${resp.code}")
                    resp.body?.string() ?: throw ApiException("Tidak bisa terhubung ke server")
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: Exception) {
                throw ApiException("Tidak bisa terhubung ke server")
            }
        }
        val env = try {
            json.decodeFromString<ApiEnvelope<T>>(body)
        } catch (e: Exception) {
            throw ApiException("Format respons tidak dikenali")
        }
        if (env.retcode != 0) throw ApiException(env.message ?: "Permintaan ditolak server")
        return env
    }

    suspend fun list(query: Map<String, String>): ApiEnvelope<List<MangaCard>> = envelope("manga/list", query)

    suspend fun top(limit: Int = 12, filter: String? = null, cursor: String? = null): ApiEnvelope<List<MangaCard>> {
        val q = mutableMapOf("limit" to limit.toString())
        if (!filter.isNullOrBlank()) q["filter"] = filter
        if (!cursor.isNullOrBlank()) q["cursor"] = cursor
        return envelope("manga/top", q)
    }

    suspend fun detail(id: String): MangaDetail {
        val cached = detailCache[id]
        if (cached != null && System.currentTimeMillis() - cached.second < 300_000) return cached.first
        val env: ApiEnvelope<MangaDetail> = envelope("manga/detail/$id")
        val value = env.data ?: throw ApiException("Seri tidak ditemukan")
        detailCache[id] = value to System.currentTimeMillis()
        return value
    }

    suspend fun similar(id: String): List<MangaCard> {
        val env: ApiEnvelope<SimilarMangas> = envelope("manga/$id/similar")
        return env.data?.mangas ?: emptyList()
    }

    suspend fun chapters(mangaId: String): List<ChapterSummary> {
        val cached = chapterCache[mangaId]
        if (cached != null && System.currentTimeMillis() - cached.second < 300_000) return cached.first
        val env: ApiEnvelope<List<ChapterSummary>> = envelope(
            "chapter/$mangaId/list",
            mapOf("limit" to "2000", "sort_by" to "chapter_number", "sort_order" to "desc")
        )
        val value = env.data ?: emptyList()
        chapterCache[mangaId] = value to System.currentTimeMillis()
        return value
    }

    suspend fun chapterDetail(id: String): ChapterDetail {
        val env: ApiEnvelope<ChapterDetail> = envelope("chapter/detail/$id")
        return env.data ?: throw ApiException("Chapter tidak ditemukan")
    }

    suspend fun taxonomy(type: String, limit: Int = 100): List<TaxonomyItem> {
        val env: ApiEnvelope<List<TaxonomyItem>> = envelope("taxonomy/list", mapOf("type" to type, "limit" to limit.toString()))
        return env.data ?: emptyList()
    }

    suspend fun recommendationList(slug: String): RecommendationListDetail {
        val env: ApiEnvelope<RecommendationListDetail> = envelope("manga/recommendation/lists/$slug")
        return env.data ?: throw ApiException("Rekomendasi tidak tersedia")
    }

    fun clearCaches() {
        detailCache.clear()
        chapterCache.clear()
    }
}
