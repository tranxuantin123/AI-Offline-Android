package com.example.aioffline

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A05.41 Tín: "Làm studio như Godot để có thể làm đồ họa cho game": the Xưởng tab, drawing by hand, the AI, the games. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class SpriteStudioUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun drawAPictureSaveItAndFindTheGames() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        UiPrefs(app).toolsAuto = false
        GameStore(File(app.filesDir, "games")).save("ban-thien-thach", "<!DOCTYPE html><html><body><canvas></canvas><script>\nlet s=0;\n</script></body></html>")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("Xưởng").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Ảnh pixel cho game · 12")).fetchSemanticsNodes().isNotEmpty() }
            // A new 16×16 picture: one tap paints a pixel, Lưu keeps it.
            compose.onNodeWithText("Vẽ mới").performClick()
            compose.onNodeWithText("16×16").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Trong game: SPRITES.anh · 16×16").assertExists()
            compose.onNodeWithTag("color-5").performClick()
            compose.onNodeWithTag("pixel-canvas").performTouchInput { click(Offset(width * 0.5f / 16, height * 0.5f / 16)) }
            compose.onNodeWithText("Lưu").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("Ảnh pixel cho game · 13")).fetchSemanticsNodes().isNotEmpty() }
            val saved = SpriteStore(File(app.filesDir, "sprites")).load("anh")!!
            assertEquals(5, saved.frames[0][0])
            assertEquals(1, saved.frames[0].count { it != 0 })
            // "AI vẽ" without Qwen in the app (and Offline): says what it needs.
            compose.onNodeWithText("AI vẽ").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("con mèo cam")
            compose.onNodeWithText("Vẽ").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("AI vẽ cần Qwen", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Đóng").performClick()
            // The games made in the app: "Sửa" goes back to the chat with that game in hand.
            compose.onNodeWithText("Game").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasText("ban-thien-thach")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Sửa").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Sửa game: ban-thien-thach").assertExists()
        }
    }
}
