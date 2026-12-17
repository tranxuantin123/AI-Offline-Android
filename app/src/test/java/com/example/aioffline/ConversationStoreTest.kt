package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ConversationStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun roundTripsAndSortsNewestFirst() {
        val store = ConversationStore(File(tmp.root, "c.json"))
        val old = Conversation("a", "Cũ", 1, listOf(StoredMessage("hỏi \"x\"\n", true), StoredMessage("đáp", false, "Bộ nhớ")))
        val new = Conversation("b", "Mới", 2, emptyList())
        assertTrue(store.save(listOf(old, new)))
        assertEquals(listOf(new, old), store.load())
    }

    @Test fun projectCheckpointRoundTripsAndOldHistoryStillLoads() {
        val checkpoint = ProjectCheckpoint("/home/u/demo", "Viết app", listOf("Tạo dự án", "Kiểm thử FAIL"), "FAIL")
        val conversation = Conversation("p", "Dự án", 7, emptyList(), checkpoint)
        assertEquals(conversation, ConversationStore.decode(ConversationStore.encode(listOf(conversation))).single())
        val old = ConversationStore.decode("""[{"id":"old","title":"Cũ","messages":[]}]""").single()
        assertEquals(null, old.project)
        val wrong = ConversationStore.decode("""[{"id":"old","project":{"root":"../other","task":"x"}}]""").single()
        assertEquals(null, wrong.project)
    }

    @Test fun corruptOrMissingFileYieldsEmptyHistory() {
        val f = File(tmp.root, "c.json")
        assertEquals(emptyList<Conversation>(), ConversationStore(f).load())
        f.writeText("{not json")
        assertEquals(emptyList<Conversation>(), ConversationStore(f).load())
    }

    @Test fun titleIsSingleLineAndBounded() {
        assertEquals("Xin chào bạn", ConversationStore.titleFrom("  Xin\n chào   bạn "))
        val long = ConversationStore.titleFrom("a".repeat(100))
        assertEquals(48, long.length)
        assertTrue(long.endsWith("…"))
    }

    @Test fun contextUsesRecentTurns() {
        val c = Conversation("a", "t", 0, (1..20).map { StoredMessage("m$it", it % 2 == 1) })
        val turns = c.contextTurns()
        assertEquals(12, turns.size)
        assertEquals(Turn("assistant", "m20"), turns.last())
    }
}

class ConnectionStateTest {
    @Test fun lightsFollowGatewayAndMode() {
        assertEquals(StatusLight.YELLOW, ConnectionState().light(AssistantMode.OFFLINE))
        val down = ConnectionState(true)
        assertEquals(StatusLight.RED, down.light(AssistantMode.OFFLINE))
        val noModel = ConnectionState(true, GatewayStatus(true, false, false))
        assertEquals(StatusLight.YELLOW, noModel.light(AssistantMode.OFFLINE))
        assertEquals(StatusLight.RED, noModel.light(AssistantMode.GPT))
        val gptOnly = ConnectionState(true, GatewayStatus(true, false, true))
        assertEquals(StatusLight.GREEN, gptOnly.light(AssistantMode.AUTO_GPT))
        assertEquals(StatusLight.GREEN, ConnectionState(true, GatewayStatus(true, true, false)).light(AssistantMode.OFFLINE))
    }
}
