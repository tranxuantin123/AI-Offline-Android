package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAndTimingTest {
    @Test
    fun utf8DropsOnlyAnUnfinishedCharacter() {
        val full = "Xin chào 🚀 tiếng Việt".toByteArray(Charsets.UTF_8)
        assertEquals("Xin chào 🚀 tiếng Việt", Utf8.complete(full))
        // Cut inside every possible place: never a broken character, always a prefix of the text.
        for (n in 0..full.size) {
            val text = Utf8.complete(full.copyOf(n))
            assertFalse(text, text.contains('\uFFFD'))
            assertTrue(text, "Xin chào 🚀 tiếng Việt".startsWith(text))
        }
        assertEquals("Xin ch", Utf8.complete("Xin chà".toByteArray(Charsets.UTF_8).copyOf(7)))
    }

    @Test
    fun elapsedIsShort() {
        assertEquals("0,1 giây", elapsedLabel(20))
        assertEquals("0,8 giây", elapsedLabel(840))
        assertEquals("1 giây", elapsedLabel(960))
        assertEquals("12 giây", elapsedLabel(12_300))
        assertEquals("1 phút 05 giây", elapsedLabel(65_000))
    }

    @Test
    fun speakableSkipsCodeAndMarks() {
        val text = Voice.speakable("**Đây** là hàm:\n```python\ndef f():\n    return 1\n```\nXem https://vi.wikipedia.org/wiki/Python nhé.")
        assertFalse(text, text.contains("def f"))
        assertFalse(text, text.contains("**") || text.contains("https"))
        assertTrue(text, text.contains("Đây là hàm") && text.contains("đoạn mã"))
    }

    @Test
    fun chunksStayUnderTheLimitAndKeepAllWords() {
        val long = (1..120).joinToString(" ") { "Câu số $it." }
        val parts = Voice.chunks(long, 200)
        assertTrue(parts.all { it.length <= 200 })
        assertEquals(long.split(Regex("\\s+")).size, parts.sumOf { it.split(Regex("\\s+")).size })
        assertEquals(listOf("ngắn"), Voice.chunks("ngắn", 200))
    }
}
