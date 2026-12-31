package id.septianadi27.komikbox

import id.septianadi27.komikbox.data.ApiClient
import id.septianadi27.komikbox.data.ApiEnvelope
import id.septianadi27.komikbox.data.ChapterDetail
import id.septianadi27.komikbox.data.Formatters
import id.septianadi27.komikbox.data.ImageUrl
import id.septianadi27.komikbox.data.MangaCard
import id.septianadi27.komikbox.data.MangaDetail
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertNull

class CoreTest {
    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun decodesMangaListEnvelope() {
        val env = ApiClient.json.decodeFromString<ApiEnvelope<List<MangaCard>>>(fixture("manga_list.json"))
        assertEquals(0, env.retcode)
        val first = env.data!!.first()
        assertEquals("Demonic Emperor", first.title)
        assertEquals("c0f1d049-ff7f-474d-8c6a-3a55e4c44147", first.mangaId)
        assertNotNull(first.coverUrl)
    }

    @Test fun decodesMangaDetail() {
        val env = ApiClient.json.decodeFromString<ApiEnvelope<MangaDetail>>(fixture("manga_detail.json"))
        val detail = env.data!!
        assertEquals(956, detail.totalChapters)
        assertTrue((detail.taxonomy?.get("Genre") ?: emptyList()).any { it.name == "Action" })
    }

    @Test fun decodesChapterListAndDetail() {
        val chapters = ApiClient.json.decodeFromString<ApiEnvelope<List<id.septianadi27.komikbox.data.ChapterSummary>>>(fixture("chapter_list.json"))
        assertEquals(954.0, chapters.data!!.first().chapterNumber, 0.001)
        val detail = ApiClient.json.decodeFromString<ApiEnvelope<ChapterDetail>>(fixture("chapter_detail.json")).data!!
        val pages = ImageUrl.pages(detail, false)
        assertEquals(10, pages.size)
        assertEquals(800, pages.first().width)
        assertNotNull(detail.previousId)
        assertNull(detail.nextId)
    }

    @Test fun coverFallsBackWhenPortraitEmpty() {
        val card = MangaCard(mangaId = "x", title = "T", coverPortraitUrl = "", coverImageUrl = "https://cdn.test/a.jpg")
        assertEquals("https://cdn.test/a.jpg", card.coverUrl)
    }

    @Test fun formatsFractionalChapter() {
        assertEquals("954", Formatters.chapter(954.0))
        assertEquals("12.5", Formatters.chapter(12.5))
    }
}
