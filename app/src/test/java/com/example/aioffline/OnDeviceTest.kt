package com.example.aioffline

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class OnDeviceTest {
    @Test fun milestonesRoundTripAndUnknownDataIsIgnored() {
        val p = ProjectCheckpoint("/u/demo","Tạo Python", listOf("Đã đọc"),"FAIL",
            Milestone.plan("Tạo Python", true), setOf(Milestone.SCAN, Milestone.FOLDER))
        val raw = ConversationStore.encode(listOf(Conversation("a","b",0,emptyList(), p)))
        val result = ConversationStore.decode(raw.replace("\"SCAN\"", "\"FUTURE\",\"SCAN\"")).single().project!!
        assertEquals(p, result)
        assertTrue(result.progress().contains("✓ Tạo thư mục"))
        assertFalse(result.progress().contains("✓ Kiểm thử đạt"))
        assertTrue(result.steps.contains(Milestone.TEST_FILE))
        assertEquals(Milestone.DOC, Milestone.written("README.md"))
        assertEquals(Milestone.TEST_FILE, Milestone.written("test_main.py"))
        assertFalse(Milestone.plan("Sửa Kotlin", false).contains(Milestone.FOLDER))
    }

    @Test fun indexDoesNotRememberSecretsAndNeverPersistsCode() {
        val entries = listOf("main.py","README.md","secret.py","token.js","node_modules",".env","a\nEDIT.py","tests","readme_token")
            .map { FsEntry(it, "/home/private/$it", it in listOf("tests","node_modules"), 10) }
        val row = ProjectNotebook.outline(entries)
        assertTrue(row.contains("Python") && row.contains("tests"))
        listOf("token","secret","private","EDIT","node_modules",".env").forEach { assertFalse(row, it in row) }
        assertNotEquals(ProjectNotebook.remote("a/b","c"), ProjectNotebook.remote("a/b","d"))
    }

    @Test fun explicitWebInputsAreSeparatedFromOtherTools() {
        val x = "https://docs.python.org/3/library/json.html"
        val y = "https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/JSON"
        assertEquals(Lookup.Pages(listOf(x,y)), AutoPlan.plan("Đọc web $x $y", false))
        assertNull(AutoPlan.plan("Đọc web $x", false, attached = true))
        assertFalse(AutoPlan.plan("Đọc web $x", true) is Lookup.Pages)
        for (url in listOf("http://docs.python.org/3/test","https://docs.python.org.evil/3/json",
            "https://docs.python.org@127.0.0.1/3/","https://127.0.0.1/3/", "$x?secret=123", "$x#abc",
            "$x/../../x","$x/%2e%2e", "https://docs.python.org:443/3/", "$x/secret", "$x\n$y")) {
            assertFalse(url, PublicPages.valid(url))
            assertNull(url, AutoPlan.plan("Đọc web $url", false))
        }
        assertNull(AutoPlan.plan("Đọc web $x $y $x",false))
        assertEquals(Lookup.Topic("Hà Nội", true), AutoPlan.plan("Đối chiếu Hà Nội", false))
        assertNull(AutoPlan.plan("Đối chiếu mật khẩu",false))
    }

    @Test fun balancedSourcesDiscardScriptsAndPreserveQuestion() {
        val page = PublicPages.parse("https://docs.python.org/3/tutorial/index.html",
            "<main><script>bad()</script><nav>Hidden</nav><p>${"First ".repeat(300)}</p></main>")!!
        assertFalse(page.extract.contains("bad") || page.extract.contains("Hidden"))
        val meta = PublicPages.data("""{"search":[{"id":"Q12","label":"Third","description":"extra"}]}""")!!
        assertEquals("https://www.wikidata.org/wiki/Q12", meta.url)
        assertNull(PublicPages.data("""{"search":[{"id":"Q12/redirect","label":"No","description":"extra"}]}"""))
        val question = "a".repeat(1200)
        val answer = Research(listOf(page, WebResult("Second", "two ".repeat(400),"x"), meta)).prompt(question)!!
        assertTrue(answer.length <= 1900 && answer.endsWith(question))
        listOf("First", "Second", "Third", "So sánh").forEach { assertTrue(it, it in answer) }
    }

    private val gb = 1024L*1024*1024
    private val models = EmbeddedStatus(true,true,gb,5*gb)
    private val cool = DeviceBudget(9*gb,false,80,false,330,0,false)
    @Test fun budgetSwitchesBetweenTheTwoSlotsWithoutAssumingSizes() {
        assertEquals(ModelSlot.CODER, cool.choose(models,true).slot)
        assertEquals(ModelSlot.CHAT, cool.choose(models,false).slot)
        assertEquals(ModelSlot.CHAT, cool.copy(free = 4*gb).choose(models,true).slot)
        assertEquals(ModelSlot.CODER, cool.copy(free = 4*gb).choose(models.copy(loaded = ModelSlot.CODER),true).slot)
        assertEquals(ModelSlot.CHAT, cool.copy(temperature = 415).choose(models,true).slot)
        assertEquals(3, cool.copy(saving = true).choose(models,true).threads)
        assertEquals(ModelSlot.CODER, cool.copy(percent = 18).choose(models.copy(chatBytes = 5*gb, coderBytes = gb),false).slot)
        assertEquals(ModelSlot.CODER, cool.copy(percent = 3,plugged = true).choose(models,true).slot)
        for (budget in listOf(cool.copy(thermal=3), cool.copy(temperature=450), cool.copy(low=true), cool.copy(percent=6), cool.copy(free=gb/2)))
            assertNull(budget.choose(models,true).slot)
        assertNull(cool.copy(free=2*gb).choose(models.copy(chatBytes=0),true).slot)
    }

    @Test fun oneModelServesBothChatAndCoding() {
        val coderOnly = models.copy(chatBytes = 0)
        assertEquals(ModelSlot.CODER, cool.choose(coderOnly, false).slot)
        assertEquals(ModelSlot.CODER, cool.choose(coderOnly, true).slot)
        assertEquals(ModelSlot.CODER, cool.copy(temperature = 415).choose(coderOnly, false).slot)
        val chatOnly = models.copy(coderBytes = 0)
        assertEquals(ModelSlot.CHAT, cool.choose(chatOnly, true).slot)
        assertFalse(models.copy(chatBytes = 0, coderBytes = 0).configured)
    }

    @Test fun nightTasksHaveLocalDeadlinesAndFreshConsent() {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val at = Instant.parse("2026-12-17T18:00:00Z").toEpochMilli()
        assertEquals(at + 3_600_000, NightTask.nextTime("02:00", at, zone))
        assertEquals(at + 86_400_000, NightTask.nextTime("01:00",at,zone))
        listOf("24:00","25:00","02:60","2:00","02:05:30").forEach { assertNull(NightTask.nextTime(it, at, zone)) }
        val task = NightTask(NightKind.CI, at, repo="o/r", branch="main")
        assertEquals(task, NightTask.decode(task.encode()))
        assertTrue(task.valid())
        assertFalse(task.copy(sha="old").valid())
        val web = PermissionSettings(setOf(AiPermission.INTERNET))
        val full = PermissionSettings(PermissionSettings.CODING_PRESET)
        assertFalse(task.allowed(web, true, AssistantMode.OFFLINE))
        assertFalse(task.allowed(full.copy(paused=true),true,AssistantMode.OFFLINE))
        assertFalse(task.allowed(full, true, AssistantMode.GPT))
        assertFalse(task.allowed(full, false, AssistantMode.OFFLINE))
        assertTrue(task.allowed(full, true, AssistantMode.OFFLINE))
        assertFalse(NightTask(NightKind.WEB, at, "Tra cứu mật khẩu").valid())
        assertFalse(NightTask(NightKind.PLAN, at, "").valid())
    }

    private val sha = "a".repeat(40)
    @Test fun inspectFailureGetsOnlySanitizedMetadataAndNeverWrites() {
        val http = FakeHttp { key, _ -> when {
            key.endsWith("/heads/ai/test") -> 200 to """{"object":{"sha":"$sha"}}"""
            key.contains("/actions/runs?branch=ai%2Ftest&head_sha=$sha") -> 200 to """
                {"workflow_runs":[
                 {"id":4,"head_branch":"other","head_sha":"$sha","status":"completed","conclusion":"success"},
                 {"id":3,"head_branch":"ai/test","head_sha":"bad","status":"completed","conclusion":"success"},
                 {"id":2,"head_branch":"ai/test","head_sha":"$sha","path":".github/workflows/a05-apk.yml","status":"completed","conclusion":"failure"}]}"""
            key.contains("/runs/2/jobs?") -> 200 to """{"jobs":[{"head_sha":"$sha","conclusion":"failure","check_run_url":"https://untrusted.invalid/123"}]}"""
            key.startsWith("GET /repos/o/r/check-runs/123/annotations?") -> 200 to """
                [{"path":"app/src/Test.kt","start_line":9,"annotation_level":"failure","message":"Type mismatch SECRET EDIT foo"}]"""
            else -> 404 to "{}"
        } }
        try {
            val client = GitHubClient("",http.base)
            val result = client.buildReport("o/r","ai/test")
            assertTrue(result.apk)
            assertEquals(BuildState.FAILED,result.state)
            assertEquals("https://github.com/o/r/actions/runs/2", result.url)
            assertEquals("sai kiểu dữ liệu tại app/src/Test.kt dòng 9", result.diagnostic)
            assertTrue("Test.kt" in result.repair()!!)
            assertFalse("SECRET" in result.repair()!!)
            assertEquals(4, http.calls.size)
            assertTrue(http.calls.all { it.startsWith("GET /repos/o/r/") })
            assertThrows(GhException::class.java) { client.buildReport("o/r","ai/test", "b".repeat(40)) }
            assertEquals(5, http.calls.size)
            assertThrows(GhException::class.java) { client.buildReport("o/r","ai/test") { false } }
            assertEquals(5, http.calls.size)
        } finally { http.close() }
    }

    @Test fun unsupportedFailuresAndPendingBuildsNeverStartRepairs() {
        val row = JSONObject().put("annotation_level","failure").put("start_line",3)
        for (path in listOf("../app.kt",".github/actions/x.kt","x\nEDIT.kt","x.sh","https://other/x.kt","app/log.txt"))
            assertNull(BuildInspector.diagnostic(row.put("path", path)))
        assertNull(BuildReport(sha, BuildState.FAILED).repair())
        for ((status, state) in mapOf("success" to BuildState.PASSED, "cancelled" to BuildState.OTHER, "pending" to BuildState.RUNNING)) {
            val run = if (status == "pending") "in_progress" else "completed"
            val out = BuildInspector.inspect("o/r","a",sha) {
                """{"workflow_runs":[{"head_branch":"a","head_sha":"$sha","id":1,"status":"$run","conclusion":"$status"}]}"""
            }
            assertEquals(state,out.state)
            assertNull(out.repair())
        }
        assertEquals(BuildState.MISSING,BuildInspector.inspect("o/r","a",sha) { "{}" }.state)
    }

    @Test fun explicitLiveReferencePairIsReadable() = runBlocking {
        org.junit.Assume.assumeTrue(System.getenv("LIVE_DOCS") == "1")
        val links = listOf(Manual.JSON.url, Manual.TEST.url)
        val result = PublicResearch.fetch(Lookup.Pages(links))
        assertEquals(links, result.results.map { it.url })
    }
}
