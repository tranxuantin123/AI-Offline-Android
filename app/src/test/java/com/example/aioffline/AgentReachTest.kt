package com.example.aioffline

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AgentReachTest {
    @Test fun publicCommands() {
        assertEquals(ReachRequest("web", "search", "Kỹ thuật game 2D"), AgentReach.parse("Agent Reach web Kỹ thuật game 2D"))
        assertEquals(ReachRequest("github", "read", "Panniantong/Agent-Reach"), AgentReach.parse("Agent Reach github đọc Panniantong/Agent-Reach"))
        assertEquals(ReachRequest("youtube", "subtitle", "jNQXAC9IVRw"), AgentReach.parse("Agent Reach youtube phụ đề https://youtu.be/jNQXAC9IVRw?si=private"))
        assertEquals(ReachRequest("youtube", "read", "jNQXAC9IVRw"), AgentReach.parse("Agent Reach youtube đọc https://www.youtube.com/watch?v=jNQXAC9IVRw"))
        assertEquals(setOf("channel", "action", "target"), AgentReach.parse("Agent Reach web Python")!!.json().keys().asSequence().toSet())
    }

    @Test fun noArbitraryActionsOrPrivateInputs() {
        for (q in listOf("Agent Reach setup", "Agent Reach web --backend browser",
            "Agent Reach web mật khẩu", "Agent Reach web token", "Agent Reach web hi\nthere",
            "Agent Reach web /data/file", "Agent Reach github đọc a/..",
            "Agent Reach youtube đọc https://youtube.com.evil.org/watch?v=jNQXAC9IVRw",
            "Agent Reach youtube đọc http://127.0.0.1/")) {
            assertTrue(q, AgentReach.isRequest(q))
            assertNull(q, AgentReach.parse(q))
        }
        assertFalse(AgentReach.isRequest("Hãy tìm Agent Reach"))
        assertNull(AgentReach.fallback(Lookup.Topic("api key")))
        assertEquals(ReachRequest("web", "search", "Sinh học"), AgentReach.fallback(Lookup.Topic("Sinh học")))
    }

    @Test fun respectsPermissionAndPause() {
        val web = ReachRequest("web", "search", "Python")
        val github = ReachRequest("github", "search", "Python")
        val allowed = PermissionSettings(setOf(AiPermission.INTERNET, AiPermission.RUN_TERMUX))
        assertTrue(AgentReach.allowed(web, allowed))
        assertFalse(AgentReach.allowed(github, allowed))
        assertFalse(AgentReach.allowed(web, allowed.copy(paused = true)))
        assertFalse(AgentReach.allowed(web, PermissionSettings(setOf(AiPermission.INTERNET))))
        assertTrue(AgentReach.allowed(github, allowed.copy(granted = allowed.granted + AiPermission.GITHUB)))
    }

    @Test fun parsesBoundedSourcesAndErrors() {
        val items = JSONArray().put(JSONObject().put("title", "[Python]").put("url", "https://example.org").put("text", "Description"))
            .put(JSONObject().put("title", "Bad").put("url", "javascript:bad").put("text", "bad"))
        val reply = AgentReach.result(JSONObject().put("ok", true).put("items", items))
        assertEquals(1, reply.results.size)
        assertTrue(reply.describe().contains("https://example.org"))
        assertFalse(reply.describe().contains("javascript:"))
        assertTrue(AgentReach.result(JSONObject().put("ok", false).put("error", "NEED_SETUP")).describe().contains("chưa cài"))
        assertTrue(AgentReach.result(null).describe().contains("Chưa kết nối"))
    }
}
