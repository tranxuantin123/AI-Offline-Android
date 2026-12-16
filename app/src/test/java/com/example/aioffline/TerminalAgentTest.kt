package com.example.aioffline

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

class TerminalAgentTest {
    @Test fun findsOneCommandInReply() {
        assertEquals("df -h", TerminalAgent.commandIn("Mình xem dung lượng:\n```bash\n$ df -h\n```\nĐợi kết quả."))
        assertEquals("ls", TerminalAgent.commandIn("```\nls\n```"))
        assertNull(TerminalAgent.commandIn("```kotlin\nfun a() = 1\n```"))
        assertNull(TerminalAgent.commandIn("Ổ còn trống 20 GB."))
    }

    @Test fun flagsRiskyCommands() {
        listOf("rm -rf build", "ls; rm a", "echo hi > a.txt", "mv a b", "git reset --hard", "dd if=x of=y").forEach { assertTrue(it, TerminalAgent.isDestructive(it)) }
        listOf("ls -la", "echo hi >> log.txt", "make 2>/dev/null", "npm run build", "cat a > /dev/null").forEach { assertFalse(it, TerminalAgent.isDestructive(it)) }
        assertTrue(TerminalAgent.installs("pkg install -y git")); assertTrue(TerminalAgent.installs("pip install requests"))
        assertFalse(TerminalAgent.installs("pkg list-installed"))
    }

    @Test fun promptsStayWithinGatewayLimit() {
        assertTrue(TerminalAgent.firstPrompt("x".repeat(3000), "~").length < 2000)
        val done = (1..TerminalAgent.MAX_COMMANDS).map { "cmd $it" to RunResult("o".repeat(9000) + "CUỐI", 1) }
        val p = TerminalAgent.nextPrompt("t".repeat(3000), done)
        assertTrue(p.length < 2000); assertTrue(p.contains("CUỐI")); assertTrue(p.contains("hết lượt"))
        assertTrue(TerminalAgent.nextPrompt("xem", done.take(1)).contains("ĐÚNG MỘT lệnh"))
        assertTrue(TerminalAgent.resultMessage("ls", RunResult("a\nb", 0)).startsWith("```text\n$ ls\na\nb"))
    }
}

class CommandHelpTest {
    @Test fun explainsCommandsFlagsAndArguments() {
        val ls = CommandHelp.explain("ls -la")
        assertTrue(ls[0].startsWith("ls — ")); assertTrue(ls.any { it.trim().startsWith("-l:") }); assertTrue(ls.any { it.trim().startsWith("-a:") })
        assertTrue(CommandHelp.explain("cd ..").any { it.contains("thư mục cha") })
        assertTrue(CommandHelp.explain("git status").any { it.contains("đã sửa") })
        val chain = CommandHelp.explain("pkg update && pkg upgrade -y")
        assertTrue(chain.any { it.contains("cập nhật danh sách") } && chain.any { it.contains("nâng cấp") })
        assertTrue(CommandHelp.explain("khonglenh --x").isEmpty())
        assertTrue(CommandHelp.CATALOG.flatMap { it.second }.all { (cmd, _) -> CommandHelp.isKnown(cmd) })
    }
}

class OutputTranslatorTest {
    @Test fun translatesMessagesHeadersAndListings() {
        val err = OutputTranslator.translate("ls: cannot access 'x': No such file or directory")
        assertTrue(err.contains("Không có tệp hoặc thư mục này")); assertTrue(err.contains("Không truy cập được"))
        val listing = "total 8\ndrwx------. 2 u u 3452 Dec 16 21:19 .a03\n-rw-------. 1 u u 26 Nov 27 22:42 .lesshst\ndrwx------. 3 u u 3452 Dec 2 23:33 .android\n"
        assertTrue(OutputTranslator.translate(listing)[0].startsWith("Danh sách 3 mục: 2 thư mục, 1 tệp"))
        assertTrue(OutputTranslator.translate("Filesystem      Size  Used Avail Use% Mounted on\n/dev 10G 5G 5G 50% /").any { it.contains("Còn trống") })
        assertTrue(OutputTranslator.translate("ModuleNotFoundError: No module named 'requests.x'").contains("Cài thiếu: pip install requests"))
        assertTrue(OutputTranslator.translate("xin chào").isEmpty())
        assertTrue(OutputTranslator.aiPrompt("ls", "a".repeat(9000)).length < 2000)
    }
}

@RunWith(RobolectricTestRunner::class)
class PermissionStoreMigrationTest {
    @Test fun newConfirmationStartsOnForOldSaves() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("ai_permissions", Context.MODE_PRIVATE).edit().putString("confirm", "PAID_API").commit()
        val store = PermissionStore(ctx)
        val loaded = store.load()
        assertEquals(setOf(ConfirmAction.PAID_API, ConfirmAction.RUN_AI_COMMAND, ConfirmAction.AI_EDIT_FILE), loaded.confirm)
        store.save(loaded.copy(confirm = setOf(ConfirmAction.PAID_API)))
        Thread.sleep(50)
        assertEquals(setOf(ConfirmAction.PAID_API), PermissionStore(ctx).load().confirm)
    }
}
