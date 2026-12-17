package com.example.aioffline

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class ProjectAgentTest {
    @Test fun parsesActions() {
        assertEquals(ProjectAction.ListDir("src"), ProjectAgent.parse("Mình xem thư mục.\nLIST src"))
        assertEquals(ProjectAction.ListDir("."), ProjectAgent.parse("LIST"))
        assertEquals(ProjectAction.Read("app/Main.kt", 10, 40), ProjectAgent.parse("**READ** `app/Main.kt 10-40`"))
        assertEquals(ProjectAction.Read("app/Main.kt", 5, 9), ProjectAgent.parse("READ app/Main.kt:5–9"))
        assertEquals(ProjectAction.Read("README.md", null, null), ProjectAgent.parse("- READ README.md"))
        assertEquals(ProjectAction.Read("a.kt", 50, null), ProjectAgent.parse("READ a.kt 50"))
        assertEquals(ProjectAction.Find("hienThi"), ProjectAgent.parse("FIND hienThi"))
        assertEquals(ProjectAction.Edit("a.kt", 3, 4, "val x = 1\nval y = 2"),
            ProjectAgent.parse("Sửa hai dòng.\nEDIT a.kt 3-4\n```kotlin\nval x = 1\nval y = 2\n```"))
        assertEquals(ProjectAction.Edit("a.kt", 7, 7, "x"), ProjectAgent.parse("```\nEDIT a.kt 7\nx\n```"))
        assertEquals(ProjectAction.Create("src/Moi.kt", "fun moi() = 1"), ProjectAgent.parse("CREATE src/Moi.kt\n```\nfun moi() = 1\n```"))
        assertTrue(ProjectAgent.parse("EDIT a.kt 3-4 nhưng quên khối mã") is ProjectAction.Invalid)
        assertTrue(ProjectAgent.parse("EDIT a.kt\n```\nx\n```") is ProjectAction.Invalid)
        assertTrue(ProjectAgent.parse("EDIT a.kt 5-2\n```\nx\n```") is ProjectAction.Invalid)
        // A final answer in prose is not an action, even with lower-case "read"/"list" words.
        assertNull(ProjectAgent.parse("Mình đã read xong, list các tệp: Main.kt và README.md. Hoàn tất."))
    }

    @Test fun plansAndCreatesAndUsesFixedTestProfiles() {
        assertEquals(ProjectAction.Plan("tạo app rồi kiểm thử"), ProjectAgent.parse("PLAN tạo app rồi kiểm thử"))
        assertEquals(ProjectAction.NewProject("demo_1"), ProjectAgent.parse("NEW demo_1"))
        assertTrue(ProjectAgent.parse("NEW ../other") is ProjectAction.Invalid)
        assertEquals(ProjectAction.Mkdir("src"), ProjectAgent.parse("MKDIR src"))
        assertEquals(ProjectAction.Test("python"), ProjectAgent.parse("TEST python"))
        assertTrue(ProjectAgent.parse("TEST python; ls") is ProjectAction.Invalid)
        assertEquals("python -B -m unittest discover -v", ProjectAgent.testCommand("python"))
        assertEquals("PASS", ProjectAgent.testStatus(RunResult(output = "Ran 2 tests", exit = 0), "python"))
        assertEquals("FAIL", ProjectAgent.testStatus(RunResult(exit = 1), "python"))
        assertEquals("CHƯA CÓ KIỂM THỬ", ProjectAgent.testStatus(RunResult(output = "Ran 0 tests", exit = 0), "python"))
        assertEquals("CHƯA HOÀN TẤT", ProjectAgent.testStatus(RunResult(exit = 0, timedOut = true), "python"))
    }

    @Test fun resumeRetainsTaskAndFitsGateway() {
        val saved = ProjectCheckpoint("/home/u/demo", "Viết ứng dụng", listOf("Tạo app.py", "Kiểm thử FAIL"), "FAIL")
        assertTrue(ProjectAgent.wantsResume("Tiếp tục!"))
        assertTrue(ProjectAgent.wantsResume("tiếp"))
        assertTrue(!ProjectAgent.wantsResume("Tiếp tục tạo dự án mới abc"))
        val p = ProjectAgent.resumePrompt(saved, "~/demo", "x".repeat(5000))
        assertTrue(p.length <= 2000)
        assertTrue(p.contains("Viết ứng dụng"))
        assertTrue(p.contains("Kiểm thử FAIL"))
        assertTrue(p.contains("Không dùng NEW"))
    }

    @Test fun staysInsideTheProject() {
        val root = "/home/u/proj"; val home = "/home/u"
        assertEquals("/home/u/proj/src/a.kt", ProjectAgent.resolve(root, home, "src/a.kt"))
        assertEquals("/home/u/proj/a.kt", ProjectAgent.resolve(root, home, "./src/../a.kt"))
        assertEquals("/home/u/proj", ProjectAgent.resolve(root, home, "."))
        assertEquals("/home/u/proj/x", ProjectAgent.resolve(root, home, "~/proj/x"))
        assertEquals("/home/u/proj/x", ProjectAgent.resolve(root, home, "/home/u/proj/x"))
        assertNull(ProjectAgent.resolve(root, home, "../other"))
        assertNull(ProjectAgent.resolve(root, home, "~/.ssh/id_rsa"))
        assertNull(ProjectAgent.resolve(root, home, "/home/u/projX/a"))
        assertNull(ProjectAgent.resolve(root, home, "/etc/passwd"))
        assertEquals("src/a.kt", ProjectAgent.relative(root, "/home/u/proj/src/a.kt"))
    }

    @Test fun readViewNumbersLinesAndPointsToTheRest() {
        val text = (1..500).joinToString("\n") { "dòng số $it của tệp" }
        val (view, last) = ProjectAgent.readView(text, 100, null)
        assertTrue(view.startsWith("100| dòng số 100"))
        assertTrue(view.length <= ProjectAgent.VIEW_CHARS + 80)
        assertTrue(view.contains("READ từ ${last + 1}"))
        assertEquals("Tệp chỉ có 500 dòng.", ProjectAgent.readView(text, 900, null).first)
        assertTrue(ProjectAgent.readView("a\nb", null, null).first.endsWith("(hết tệp, 2 dòng)"))
    }

    @Test fun promptsFitTheGatewayLimit() {
        val big = "x".repeat(5000)
        assertTrue(ProjectAgent.firstPrompt("q".repeat(3000), "~/p", big).length <= 2000)
        val p = ProjectAgent.nextPrompt("nhiệm vụ", "~/p", List(12) { "Đọc src/rat-dai-$it.kt dòng 1–40" }, big, 0, 0)
        assertTrue(p.length <= 2000)
        assertTrue(p.contains("Đã hết lượt"))
        assertTrue(ProjectAgent.nextPrompt("n", "~/p", listOf("a"), "v", 3, 0).contains("Không được sửa thêm"))
    }

    /** Real unittest run through the gateway: the AI writes a failing test, sees FAIL, fixes the code, sees PASS. */
    @Test fun liveTestFailsThenPassesAfterEdit() = runBlocking {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val files = LocalFiles(token!!)
        val client = GatewayClient(token)
        val home = files.list(null).path
        val name = "agent-test-" + java.util.UUID.randomUUID().toString().take(8)
        val script = ArrayDeque(listOf(
            "PLAN viết hàm cộng và kiểm thử",
            "NEW $name",
            "CREATE tinh.py\n```python\ndef cong(a, b):\n    return a - b\n```",
            "CREATE test_tinh.py\n```python\nimport unittest\nfrom tinh import cong\n\nclass T(unittest.TestCase):\n    def test_cong(self):\n        self.assertEqual(cong(2, 3), 5)\n```",
            "TEST python",
            "READ tinh.py 1-2",
            "EDIT tinh.py 2-2\n```python\n    return a + b\n```",
            "TEST python",
            "Đã sửa hàm cộng, kiểm thử đạt."
        ))
        val prompts = mutableListOf<String>(); val said = mutableListOf<String>()
        val final = ProjectRunner(files,
            ask = { p -> prompts += p; AssistantReply(script.removeFirst(), "Qwen") },
            confirm = { _, _, _ -> true },
            say = { t, _ -> said += t },
            runTest = { command, root -> client.run(command, root, 120) }).run("Viết hàm cộng có kiểm thử", home)
        assertTrue(said.any { it.startsWith("Kiểm thử python: FAIL") })
        assertTrue(said.any { it.startsWith("Kiểm thử python: PASS") })
        assertTrue(prompts[5].contains("FAIL") && prompts[5].contains("AssertionError"))
        assertTrue(final!!.text.contains("Kết quả xác minh: PASS"))
        assertEquals("def cong(a, b):\n    return a + b", files.read("$home/$name/tinh.py").text)
        client.run("rm -rf ~/$name", null, 30)
        Unit
    }

    /** The model omits TEST twice. The runner must notice, run real tests in the new directory and verify the fix. */
    @Test fun liveAutomaticCheckRepairsAndRetests() = runBlocking {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val files = LocalFiles(token!!)
        val client = GatewayClient(token)
        val home = files.list(null).path
        val name = "axt-verify-" + java.util.UUID.randomUUID()
        val replies = ArrayDeque(listOf(
            "PLAN demo", "NEW $name", "CREATE main.py\n```python\ndef total(a,b): return a-b\n```",
            "CREATE test_main.py\n```python\nimport unittest\nfrom main import total\nclass Test(unittest.TestCase):\n    def test_total(self): self.assertEqual(5, total(2,3))\n```",
            "Xong.", "Xong.", "READ main.py", "EDIT main.py 1-1\n```python\ndef total(a,b): return a+b\n```", "Đã sửa.", "Đã kiểm thử."
        ))
        val outcomes = mutableListOf<Int?>()
        val final = ProjectRunner(files,
            ask = { AssistantReply(replies.removeFirst(), "Qwen") },
            confirm = { _, _, _ -> true }, say = { _, _ -> },
            runTest = { command, root ->
                assertEquals("$home/$name", root)
                assertEquals("python -B -m unittest discover -v", command)
                client.run(command, root, 120).also { outcomes += it.exit }
            }, autoVerify = true, requireNewFolder = true
        ).run("Tạo dự án hàm cộng", home)
        assertEquals(listOf(1, 0), outcomes)
        assertTrue(final!!.text.endsWith("xác minh: PASS."))
        assertTrue(replies.isEmpty())
    }

    @Test fun liveNewProjectAndTestUsesNewRoot() = runBlocking {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val files = LocalFiles(token!!)
        val home = files.list(null).path
        val name = "agent-" + java.util.UUID.randomUUID().toString().take(8)
        val script = ArrayDeque(listOf(
            "PLAN tạo dự án và kiểm thử",
            "NEW $name",
            "MKDIR src",
            "CREATE src/demo.py\n```python\nprint(1)\n```",
            "TEST python",
            "Đã kiểm thử."
        ))
        val final = ProjectRunner(files,
            ask = { AssistantReply(script.removeFirst(), "Qwen") },
            confirm = { _, _, _ -> true },
            say = { _, _ -> },
            runTest = { command, root ->
                assertEquals("$home/$name", root)
                assertEquals("python -B -m unittest discover -v", command)
                RunResult(output = "Ran 0 tests", exit = 0)
            }).run("Tạo dự án mới", home)
        assertTrue(final!!.text.contains("CHƯA CÓ KIỂM THỬ"))
        assertEquals("print(1)", files.read("$home/$name/src/demo.py").text)
    }

    /** Scripted model + real gateway: list, read, find, edit (with backup), create, refused edit, outside path, final answer. */
    @Test fun liveRunReadsAndEdits() = runBlocking {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val files = LocalFiles(token!!)
        val home = files.list(null).path
        val dir = "a05-agent-test"
        GatewayClient(token).run("rm -rf ~/$dir && mkdir -p ~/$dir/src && printf '// Màn hình chính\\nfun hienThi() = 1\\nfun khac() = 0\\n' > ~/$dir/src/Main.kt && echo '# Dự án thử' > ~/$dir/README.md", null, 30)
        val script = ArrayDeque(listOf(
            "Xem thư mục src.\nLIST src",
            "READ src/Main.kt 1-3",
            "FIND hienthi",
            "EDIT src/Main.kt 2-2\n```kotlin\nfun hienThi() = 2\n```",
            "CREATE src/Moi.kt\n```kotlin\nfun moi() = 1\n```",
            "EDIT src/Khac.kt 1-1\n```\nx\n```",
            "LIST ../..",
            "Đã đổi hienThi thành 2 và tạo Moi.kt."
        ))
        val prompts = mutableListOf<String>(); val said = mutableListOf<String>(); val asked = mutableListOf<String>()
        val runner = ProjectRunner(files,
            ask = { p -> prompts += p; AssistantReply(script.removeFirst(), "Qwen") },
            confirm = { path, _, _ -> asked += path; true },
            say = { t, _ -> said += t })
        val final = runner.run("Đổi hienThi thành 2", "$home/$dir")
        assertTrue(final?.text.orEmpty().startsWith("Đã đổi hienThi thành 2 và tạo Moi.kt."))
        assertTrue(final?.text.orEmpty().contains("CHƯA KIỂM THỬ"))
        assertTrue(prompts.all { it.length <= 2000 })
        assertTrue(prompts[0].contains("README.md") && prompts[0].contains("src/"))
        assertTrue(prompts[1].contains("Main.kt"))
        assertTrue(prompts[2].contains("2| fun hienThi() = 1"))
        assertTrue(prompts[3].contains("src/Main.kt:2: fun hienThi() = 1"))
        assertTrue(prompts[4].contains("Đã ghi (có sao lưu)") && prompts[4].contains("2| fun hienThi() = 2"))
        assertTrue(prompts[6].contains("Hãy READ"))
        assertTrue(prompts[7].contains("Chỉ làm việc trong thư mục dự án"))
        assertEquals(listOf("src/Main.kt", "src/Moi.kt"), asked)
        assertEquals("// Màn hình chính\nfun hienThi() = 2\nfun khac() = 0\n", files.read("$home/$dir/src/Main.kt").text)
        assertEquals("fun moi() = 1", files.read("$home/$dir/src/Moi.kt").text)
        assertTrue(said.any { it.startsWith("**Đã sửa** `src/Main.kt`") && it.contains("Bản cũ: `~/.a03/backups/") })

        // Declined write: stops, file unchanged.
        var turn = 0
        val declined = ProjectRunner(files,
            ask = { _ -> AssistantReply(if (turn++ == 0) "READ src/Moi.kt" else "EDIT src/Moi.kt 1-1\n```\nfun moi() = 9\n```", "Qwen") },
            confirm = { _, _, _ -> false }, say = { _, _ -> })
        assertNull(declined.run("sửa", "$home/$dir"))
        assertEquals("fun moi() = 1", files.read("$home/$dir/src/Moi.kt").text)
    }
}
