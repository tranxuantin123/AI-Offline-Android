package com.example.aioffline

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.aioffline.ui.AppTheme
import com.example.aioffline.ui.GameSandbox
import com.example.aioffline.ui.GameScreen
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * A05.49 (phone 23:14: white screen, "Chơi lại" cut off at the top): "Chơi thử" loads the game only once its view has a
 * size, errors lie over the game without resizing it, and the app's scripts never go in front of the doctype.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class GameViewTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val page = "<!DOCTYPE html><html><head></head><body><canvas></canvas><script>var w = innerWidth</script></body></html>"

    // Robolectric never gives a WebView a size, so the waiting is checked on a plain view.
    @Test fun actsOnlyOnceTheViewHasASize() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val view = FrameLayout(app)
        var runs = 0
        GameSandbox.whenSized(view) { runs++ }
        assertEquals("no size yet", 0, runs)
        view.layout(0, 0, 1080, 0)
        assertEquals("no height yet", 0, runs)
        view.layout(0, 0, 1080, 1700)
        assertEquals("laid out: once", 1, runs)
        view.layout(0, 0, 1080, 1500)
        assertEquals("not again", 1, runs)
        GameSandbox.whenSized(view) { runs++ }
        assertEquals("already sized: at once", 2, runs)

        val web = WebView(app)
        GameSandbox.loadWhenSized(web, page)
        assertNull("the game waits for its size", shadowOf(web).lastLoadDataWithBaseURL)
    }

    @Test fun scriptsGoAfterTheDoctype() {
        assertEquals("<!DOCTYPE html><html><head>".length, GameStudio.headAt("<!DOCTYPE html><html><head><title>x</title></head></html>"))
        assertEquals("<html lang=\"vi\">".length, GameStudio.headAt("<html lang=\"vi\"><body></body></html>"))
        assertEquals("\n<!doctype html>".length, GameStudio.headAt("\n<!doctype html><meta charset=\"utf-8\"><canvas></canvas>"))
        // <header> is not <head>.
        assertEquals("<!DOCTYPE html>".length, GameStudio.headAt("<!DOCTYPE html><header>Điểm</header><canvas></canvas>"))
        assertEquals(0, GameStudio.headAt("<canvas></canvas><script></script>"))
        assertTrue(GameSandbox.recorded("<!DOCTYPE html><canvas></canvas><script>x()</script>").startsWith("<!DOCTYPE html><script>"))
    }

    @Test fun errorsLieOverTheGameWithoutResizingIt() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        var fixed: List<String>? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent { AppTheme(dark = true) { GameScreen("ran-san-moi", page, onFix = { e -> fixed = e }, onDismiss = {}) } }
            }
            compose.waitForIdle()
            val web = webIn(ShadowDialog.getLatestDialog().window!!.decorView)
            assertNotNull("the game view", web)
            // The view holding the game in the layout (the WebView itself is never laid out under Robolectric).
            val holder = web!!.parent as View
            val height = holder.height
            assertTrue("laid out: ${holder.width}x$height", holder.width > 0 && height > 0)
            web.webChromeClient!!.onConsoleMessage(ConsoleMessage("x is not defined", "", 7, ConsoleMessage.MessageLevel.ERROR))
            compose.waitForIdle()
            compose.onNodeWithText("Lỗi khi chạy: dòng 7: x is not defined").assertExists()
            assertEquals("the game keeps the size it measured", height, holder.height)
            compose.onNodeWithText("AI sửa lỗi này").performClick()
            assertEquals(listOf("dòng 7: x is not defined"), fixed)
        }
    }

    private fun webIn(v: View): WebView? = when (v) {
        is WebView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { webIn(v.getChildAt(it)) }
        else -> null
    }
}
