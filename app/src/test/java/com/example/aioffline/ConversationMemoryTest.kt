package com.example.aioffline

import org.junit.Assert.*
import org.junit.Test

class ConversationMemoryTest {
    private class Memory : AnswerMemory {
        val entries = mutableMapOf<String, String>()
        var failWrites = false
        override fun get(key: String) = entries[key]
        override fun put(key: String, answer: String): Boolean {
            if (failWrites) return false
            entries[key] = answer
            return true
        }
        override fun remove(key: String): Boolean {
            if (failWrites) return false
            entries.remove(key)
            return true
        }
    }

    @Test fun nameIsLearnedFromOrdinaryChatWithoutTeaching() {
        val engine = OfflineEngine(Memory())
        assertEquals("Mình đã tự ghi nhớ tên: Nguyễn Văn An.", engine.respond("tôi tên Nguyễn Văn An"))
        assertEquals("Bạn tên là Nguyễn Văn An.", engine.respond("tôi tên gì?"))
    }
    @Test fun namesAreRememberedAfterEngineRecreationAndAliasQuestions() {
        val memory = Memory()
        OfflineEngine(memory).respond("  TÔI   TÊN LÀ An  ")
        val engine = OfflineEngine(memory)
        assertEquals("Bạn tên là An.", engine.respond("Ten toi la gi?"))
        assertEquals("Bạn tên là An.", engine.respond("Bạn có nhớ tên tôi không?"))
        assertEquals("Bạn tên là An.", engine.respond("tôi tên gì vậy?"))
    }
    @Test fun nameCorrectionReplacesOnlyTheName() {
        val engine = OfflineEngine(Memory())
        engine.respond("Tôi tên An")
        engine.respond("Tôi quê ở Huế")
        engine.respond("Tên tôi là Bình.")
        assertEquals("Bạn tên là Bình.", engine.respond("Tôi tên gì?"))
        assertEquals("Bạn đến từ Huế.", engine.respond("Quê tôi ở đâu?"))
    }
    @Test fun learnsOtherSupportedFieldsIndependently() {
        val engine = OfflineEngine(Memory())
        engine.respond("Tôi quê ở Huế")
        engine.respond("Tôi sống ở Đà Nẵng")
        engine.respond("Nghề nghiệp của tôi là kỹ thuật viên")
        engine.respond("Tôi thích đọc sách")
        assertEquals("Bạn đến từ Huế.", engine.respond("Tôi quê ở đâu"))
        assertEquals("Bạn sống ở Đà Nẵng.", engine.respond("Tôi sống ở đâu?"))
        assertEquals("Công việc của bạn là kỹ thuật viên.", engine.respond("Tôi làm nghề gì?"))
        assertEquals("Gần nhất bạn nói bạn thích đọc sách.", engine.respond("Tôi thích gì?"))
    }
    @Test fun questionsAreNotLearnedAsFacts() {
        val memory = Memory()
        val engine = OfflineEngine(memory)
        assertTrue(engine.respond("tôi tên gì").contains("chưa biết"))
        engine.respond("Tôi tên An?")
        engine.respond("Tôi tên là gì vậy")
        engine.respond("Tôi sống ở đâu?")
        assertTrue(memory.entries.isEmpty())
    }
    @Test fun ambiguousNegatedQuotedAndSecretLikeStatementsAreNotStored() {
        val memory = Memory()
        val engine = OfflineEngine(memory)
        listOf("Tôi tên không phải An", "Tôi tên hình như An", "Nếu tôi tên An", "Tôi tên \"An\"", "Tôi tên An, tôi sống ở Huế", "Tôi thích mật khẩu", "Tôi tên 12345678", "Tôi sống ở đâu vậy").forEach { engine.respond(it) }
        assertTrue(memory.entries.isEmpty())
    }
    @Test fun summariesAndExplicitForgetAreLocalAndDoNotDeleteManualKnowledge() {
        val memory = Memory()
        val engine = OfflineEngine(memory)
        engine.teach("màu cờ", "đỏ")
        engine.respond("Tôi tên An")
        engine.respond("Tôi thích đọc sách")
        assertTrue(engine.respond("Bạn nhớ gì về tôi?").contains("tên: An"))
        assertTrue(engine.respond("Bạn nhớ gì về tôi?").contains("đọc sách"))
        engine.respond("Quên tên tôi")
        assertTrue(engine.respond("tôi tên gì?").contains("chưa biết"))
        assertTrue(engine.respond("tôi thích gì?").contains("đọc sách"))
        engine.respond("Quên thông tin đã ghi nhớ")
        assertTrue(engine.respond("Bạn nhớ gì về tôi?").contains("chưa ghi nhớ"))
        assertEquals("đỏ", engine.respond("màu cờ"))
    }
    @Test fun errorsAreReportedAndFactsAreNotInvented() {
        val memory = Memory().apply { failWrites = true }
        val engine = OfflineEngine(memory)
        assertTrue(engine.respond("Tôi tên An").contains("chưa lưu được"))
        assertTrue(engine.respond("Tên tôi là gì").contains("chưa biết"))
        assertTrue(engine.respond("Quên thông tin đã ghi nhớ").contains("Chưa xóa"))
    }
    @Test fun manualKnowledgeIsStillAvailableAndCannotWriteInternalKeys() {
        val engine = OfflineEngine(Memory())
        assertTrue(engine.teach("tôi tên gì", "An"))
        assertEquals("An", engine.respond("tôi tên gì?"))
        assertFalse(engine.teach(ConversationMemory.PREFIX + "name", "Không hợp lệ"))
        assertEquals(OfflineEngine.UNKNOWN, engine.respond(ConversationMemory.PREFIX + "name"))
        assertEquals(OfflineEngine.UNKNOWN, engine.respond("Một câu chưa biết"))
    }
}
