package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

class OfflineEngineTest {
    private class TestMemory : AnswerMemory {
        private val entries = mutableMapOf<String, String>()
        override fun get(key: String) = entries[key]
        override fun put(key: String, answer: String): Boolean {
            entries[key] = answer
            return true
        }
        override fun remove(key: String): Boolean { entries.remove(key); return true }
    }

    @Test fun builtInAnswerNormalizesSpacesAndCase() {
        val engine = OfflineEngine(TestMemory())
        assertEquals(engine.answer("xin chào"), engine.answer("  XIN   CHÀO "))
        assertNotEquals(OfflineEngine.UNKNOWN, engine.answer("xin chào"))
    }

    @Test fun unknownQuestionDoesNotInventAnswer() {
        assertEquals(OfflineEngine.UNKNOWN, OfflineEngine(TestMemory()).answer("chủ đề chưa biết"))
    }

    @Test fun learnedAnswerCanBeReadByNewEngineAndOverridesBuiltIn() {
        val memory = TestMemory()
        assertTrue(OfflineEngine(memory).teach("  Xin CHÀO ", " Chào Tín! "))
        assertEquals("Chào Tín!", OfflineEngine(memory).answer("xin chào"))
    }

    @Test fun invalidTeachingDoesNotStoreAnything() {
        val memory = TestMemory()
        val engine = OfflineEngine(memory)
        assertFalse(engine.teach("  ", "a"))
        assertFalse(engine.teach("a", "  "))
        assertFalse(engine.teach("a".repeat(201), "a"))
        assertFalse(engine.teach("a", "a".repeat(1001)))
        assertEquals(OfflineEngine.UNKNOWN, engine.answer("a"))
    }

    @Test fun memoryWriteFailureIsReported() {
        val memory = object : AnswerMemory {
            override fun get(key: String): String? = null
            override fun put(key: String, answer: String) = false
            override fun remove(key: String) = false
        }
        assertFalse(OfflineEngine(memory).teach("câu hỏi", "trả lời"))
    }
}
