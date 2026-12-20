package com.example.aioffline

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class CommunityChatUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun searchInChatRequiresBothPermissionsAndNeverStartsGame() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        UiPrefs(app).toolsAuto = false
        PermissionStore(app).save(PermissionSettings(setOf(AiPermission.INTERNET)))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNode(hasSetTextAction()).performTextInput("Tìm kho GitHub để làm game rắn săn mồi")
            compose.onNodeWithContentDescription("Gửi").performClick()
            // runTurn launches a coroutine. An idle frame may precede the reply in the chat list.
            val reply = androidx.compose.ui.test.hasText("bật Internet và GitHub", substring = true)
            compose.waitUntil(10_000) { compose.onAllNodes(reply).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(reply).assertExists()
            compose.onNodeWithText("Xưởng game:", substring = true).assertDoesNotExist()
        }
    }
}
