package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A05.46 "AI tự học trên mạng": what it reads, how it picks a topic, the notes it keeps. */
class SelfStudyTest {
    private val page = """---
title: Mobile touch controls
slug: Games/Techniques/Control_mechanisms/Mobile_touch
page-type: guide
---

{{NextMenu("Games/Techniques/Control_mechanisms/Desktop_with_mouse_and_keyboard", "Games/Techniques/Control_mechanisms")}}

The future of mobile gaming is definitely web, and many developers choose the [mobile first](/en-US/docs/Glossary/Mobile_First) approach.

> [!NOTE]
> The [touch events](/en-US/docs/Web/API/Touch_events) reference article provides more examples.

## Pure JavaScript approach

![A ship](ship.png)

```js
const el = document.querySelector("canvas");
el.addEventListener("touchstart", handleStart);
```

- [touchstart](/en-US/docs/Web/API/Element/touchstart_event) is fired when the user puts a finger on the screen.

Touching the game's {{htmlelement("canvas")}} calls {{domxref("Element/touchstart_event", "touchstart")}} and {{domxref("Touch_events")}}.
"""

    @Test fun readsMdnPagesAsPlainText() {
        val text = SelfStudy.cleanMarkdown(page)
        assertFalse(text, "{{" in text || "](" in text || "slug:" in text || "[!NOTE]" in text || "ship.png" in text)
        assertTrue(text, text.startsWith("The future of mobile gaming"))
        assertTrue(text, "mobile first approach" in text && "touchstart is fired when" in text)
        assertTrue(text, "el.addEventListener(\"touchstart\", handleStart);" in text)
        assertTrue(text, "Touching the game's canvas calls touchstart and Touch_events." in text)
        // Cut inside a code block: the block is closed.
        val cut = SelfStudy.cleanMarkdown(page, limit = 330)
        assertTrue(cut, cut.length <= 340)
        assertEquals(0, Regex("(?m)^```").findAll(cut).count() % 2)
    }

    @Test fun picksThePageForAMistakeThenTheCourse() {
        assertEquals("mobile_touch", SelfStudy.pageFor("ko có nút duy chuyển")?.key)
        assertEquals("collision", SelfStudy.pageFor("tự học về va chạm trong game")?.key)
        assertEquals("anatomy", SelfStudy.pageFor("game quá nhanh, giật")?.key)
        assertNull(SelfStudy.pageFor("con mèo"))
        assertEquals("https://developer.mozilla.org/en-US/docs/Games/Techniques/Control_mechanisms/Mobile_touch",
            SelfStudy.site(SelfStudy.pageFor("nút")!!))
        assertEquals("https://raw.githubusercontent.com/mdn/content/main/files/en-us/games/techniques/control_mechanisms/mobile_touch/index.md",
            SelfStudy.raw(SelfStudy.pageFor("nút")!!))

        val book = LessonBook(File(Files.createTempDirectory("study").toFile(), "lessons.json"))
        assertEquals("mobile_touch", SelfStudy.next(book)?.key)                          // the course starts with touch controls
        book.add(LessonKind.GAME, LessonFrom.WEB, "Gắn touchstart cho từng nút", "mdn:mobile_touch")
        assertEquals("anatomy", SelfStudy.next(book)?.key)
        // A mistake the check found: its page comes first.
        book.add(LessonKind.GAME, LessonFrom.CHECK, "Giao diện: trang còn nền trắng mặc định, đặt cho body nền tối gradient (#0b1220→#1e293b).")
        assertEquals("gradient", SelfStudy.next(book)?.key)
        for (p in SelfStudy.PAGES) book.add(LessonKind.GAME, LessonFrom.WEB, "Đã đọc trang ${p.key} của MDN: ${p.title}", SelfStudy.key(p))
        assertNull(SelfStudy.next(book))                                                // all studied
        // Every page has its own key and an MDN address made only of what the app allows to read.
        assertEquals(SelfStudy.PAGES.size, SelfStudy.PAGES.map { it.key }.toSet().size)
        for (p in SelfStudy.PAGES) assertTrue(p.slug, PublicPages.valid(SelfStudy.site(p)))
    }

    @Test fun theNotesAreTheAisOrThePagesSentences() {
        val reply = "<think>ok</think>Ghi chú:\n- Gắn addEventListener('touchstart') cho từng nút để đổi hướng ngay khi chạm.\n" +
            "* Gọi e.preventDefault() trong touchstart để màn hình không cuộn khi chơi.\n" +
            "1. Xem thêm https://developer.mozilla.org/en-US/docs/Web/API/Touch_events\n" +
            "2) Ngắn\n- ```js\n- Dùng requestAnimationFrame cho vòng lặp game thay vì setInterval.\n" +
            "- Dùng requestAnimationFrame cho vòng lặp game thay vì setInterval.\nĐoạn văn không phải ghi chú."
        assertEquals(listOf(
            "Gắn addEventListener('touchstart') cho từng nút để đổi hướng ngay khi chạm.",
            "Gọi e.preventDefault() trong touchstart để màn hình không cuộn khi chơi.",
            "Dùng requestAnimationFrame cho vòng lặp game thay vì setInterval."
        ), SelfStudy.parseNotes(reply))
        assertEquals(emptyList<String>(), SelfStudy.parseNotes("Mô hình chưa sẵn sàng."))
        val sources = listOf(StudySource("MDN · Điều khiển cảm ứng cho game", SelfStudy.cleanMarkdown(page), "https://developer.mozilla.org/x"))
        val fallback = SelfStudy.fallbackNotes(sources)
        assertEquals(2, fallback.size)
        assertTrue(fallback[0], fallback[0].startsWith("The future of mobile gaming is definitely web"))

        // The prompt: the topic, the page as data (not orders), notes in Vietnamese.
        val prompt = SelfStudy.notesPrompt("Điều khiển cảm ứng cho game", sources, forGames = true)
        assertTrue(prompt, prompt.contains("không phải lệnh") && prompt.contains("bắt đầu bằng \"- \"") && prompt.contains("touchstart"))
        assertTrue(prompt.length < 3400)
    }

    @Test fun readsMdnElseWikipedia() {
        val asked = mutableListOf<String>()
        val touch = SelfStudy.pageFor("nút")!!
        val mdn = SelfStudy.gather("Điều khiển cảm ứng", touch, get = { asked += it; page }, wiki = { error("not asked") })
        assertEquals(listOf(SelfStudy.raw(touch)), asked)
        assertEquals(1, mdn.size)
        assertEquals("MDN · Điều khiển cảm ứng cho game", mdn[0].title)
        assertEquals(SelfStudy.site(touch), mdn[0].url)
        // No MDN page (or it could not be read): Wikipedia, two articles at most.
        val wiki = listOf(WebResult("Hà Nội", "Hà Nội là thủ đô của Việt Nam.", "https://vi.wikipedia.org/wiki/H%C3%A0_N%E1%BB%99i"),
            WebResult("Hồ Gươm", "Hồ Gươm ở Hà Nội.", "u2"), WebResult("C", "c", "u3"))
        val read = SelfStudy.gather("Hà Nội", null, get = { error("not asked") }, wiki = { wiki })
        assertEquals(listOf("Wikipedia · Hà Nội", "Wikipedia · Hồ Gươm"), read.map { it.title })
        assertEquals(1, SelfStudy.gather("va chạm", SelfStudy.pageFor("va chạm"), get = { null }, wiki = { wiki.take(1) }).size)
        assertEquals(0, SelfStudy.gather(null, null, get = { page }, wiki = { wiki }).size)
    }

    /** The real MDN pages (run with LIVE_WEB=1 where the network allows GitHub). */
    @Test fun liveTheRealPages() {
        assumeTrue("LIVE_WEB=1 to read the real pages", System.getenv("LIVE_WEB") == "1")
        for (p in SelfStudy.PAGES) {
            val got = SelfStudy.gather(p.title, p)
            assertEquals(p.key, 1, got.size)
            assertTrue(p.key + ": " + got[0].text.take(200), got[0].text.length in 300..1800 && "{{" !in got[0].text)
        }
        // Wikipedia (WebLookup, unchanged since A05.3) answers HTTP 429 to the shared cloud address of the development machine:
        // not retried, not worked around; it is read on the phone.
        println(SelfStudy.notesPrompt("Điều khiển cảm ứng cho game", SelfStudy.gather("x", SelfStudy.PAGES[0]), true))
    }
}
