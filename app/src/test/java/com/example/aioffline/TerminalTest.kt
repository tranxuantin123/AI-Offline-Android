package com.example.aioffline

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class TerminalTest {
    @Test fun parsesGatewayReplies() {
        val ok = Terminal.parse(200, """{"ok":true,"exit":2,"output":"lỗi","timed_out":false,"ms":350,"cwd":"/h/a","home":"/h"}""")
        assertEquals(RunResult("lỗi", 2, false, 350, "/h/a", "/h"), ok)
        assertEquals(Terminal.NOT_ENABLED, Terminal.parse(403, null).error)
        assertNotNull(Terminal.parse(409, null).error)
        assertNotNull(Terminal.parse(401, null).error)
        assertNotNull(Terminal.parse(200, "không phải json").error)
    }

    @Test fun labelsLikeTermux() {
        assertEquals("~", Terminal.label(null, null))
        assertEquals("~", Terminal.label("/data/home", "/data/home"))
        assertEquals("~/proj", Terminal.label("/data/home/proj", "/data/home"))
        assertEquals("/sdcard", Terminal.label("/sdcard", "/data/home"))
        assertEquals("/data/homework", Terminal.label("/data/homework", "/data/home"))
    }

    @Test fun shellBlocksAndPrompt() {
        assertTrue(Terminal.isShell("Bash")); assertFalse(Terminal.isShell("kotlin"))
        assertEquals("pkg install -y git\ngit --version", Terminal.commandFrom("$ pkg install -y git\n$ git --version\n"))
        val p = Terminal.prompt("make", RunResult("x".repeat(9000) + "LỖI CUỐI", 2), "q".repeat(900))
        assertTrue(p.length < 2000); assertTrue(p.contains("LỖI CUỐI")); assertTrue(p.contains("mã thoát 2"))
        assertTrue(Terminal.prompt("ls", RunResult(error = "Không kết nối"), "?").contains("không chạy được"))
    }

    /** App client against a real gateway started with --allow-run; runs only with LIVE_GATEWAY=<token>. */
    @Test fun liveRunsThroughGateway() {
        val token = System.getenv("LIVE_GATEWAY"); assumeTrue(token != null)
        val gw = GatewayClient(token!!)
        assertTrue(gw.status().runEnabled)
        val r = gw.run("echo xin chào && mkdir -p a05-test && cd a05-test", null, 20)
        println("LIVE_RUN=" + r)
        assertEquals(0, r.exit); assertTrue(r.output.contains("xin chào")); assertTrue(r.cwd!!.endsWith("/a05-test"))
        val r2 = gw.run("pwd; exit 4", r.cwd, 20)
        assertEquals(4, r2.exit); assertTrue(r2.output.trim().endsWith("/a05-test"))
        assertTrue(gw.run("sleep 10", null, 1).timedOut)
        gw.run("export TEN_TEST=Tin", null, 20)
        assertEquals("Tin", gw.run("echo \"\$TEN_TEST\"", null, 20).output.trim())
        Thread { Thread.sleep(700); println("LIVE_STOP=" + gw.stopRun()) }.start()
        val stopped = gw.run("sleep 30; echo khong", null, 60)
        println("LIVE_STOPPED=" + stopped)
        assertTrue(stopped.stopped); assertFalse(stopped.output.contains("khong"))
    }
}
