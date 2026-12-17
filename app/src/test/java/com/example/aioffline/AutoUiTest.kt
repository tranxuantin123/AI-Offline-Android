package com.example.aioffline

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class AutoUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    // A05.33: tools stay on together (Tín: "luôn bật để AI có thể tự động hoá"); tự hành still turns paid GPT off.
    @Test fun consentGrantsInternetOnlyAndTurnsOffPaidMode() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val prefs = UiPrefs(app)
        prefs.mode = AssistantMode.AUTO_GPT
        prefs.agentOn = true
        prefs.webOn = true
        prefs.toolsAuto = false
        assertFalse(prefs.autoOn)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("AI tự hành").performClick()
            compose.onNodeWithText("Hủy").performClick()
            compose.waitForIdle()
            assertTrue(PermissionStore(app).load().granted.isEmpty())
            assertFalse(prefs.autoOn)
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("AI tự hành").performClick()
            compose.onNodeWithText("Cho phép và bật").performClick()
            compose.waitForIdle()
            assertEquals(setOf(AiPermission.INTERNET), PermissionStore(app).load().granted)
            assertEquals(AssistantMode.OFFLINE, prefs.mode)
            assertTrue(prefs.autoOn && prefs.agentOn && prefs.webOn)
            // Terminal is not allowed yet, so the label lists the two tools that work; tapping it turns everything off.
            compose.onNodeWithText("AI tự chọn: Tự hành · Web").performClick()
            compose.waitForIdle()
            assertFalse(prefs.autoOn || prefs.agentOn || prefs.webOn)
        }
    }

    @Test fun turnAllToolsOnTogetherThenOffWithOneTap() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val prefs = UiPrefs(app)
        prefs.mode = AssistantMode.OFFLINE
        prefs.toolsAuto = false
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("Bật tất cả công cụ").performClick()
            compose.onNodeWithText("Bật tất cả").performClick()
            compose.waitForIdle()
            assertEquals(setOf(AiPermission.INTERNET, AiPermission.RUN_TERMUX, AiPermission.READ_FILES), PermissionStore(app).load().granted)
            assertTrue(prefs.autoOn && prefs.webOn && prefs.agentOn && prefs.projectOn)
            assertEquals(AssistantMode.OFFLINE, prefs.mode)
            compose.onNodeWithText("AI tự chọn: Tự hành · Dự án · Terminal · Web").assertExists()
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("Tắt tất cả công cụ").performClick()
            compose.waitForIdle()
            assertFalse(prefs.autoOn || prefs.webOn || prefs.agentOn || prefs.projectOn || prefs.toolsAuto)
        }
    }

    // A05.34 (Tín: "Các công cụ nên auto bật"): first start asks once, then every start has all tools on.
    // A05.37: one app start per test (two starts in one test failed once on CI inside Compose).
    @Test fun toolsTurnOnByThemselvesAfterOneConsent() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val prefs = UiPrefs(app)
        assertTrue(prefs.toolsAuto)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Luôn bật tất cả công cụ?").assertExists()
            compose.onNodeWithText("Bật tất cả").performClick()
            compose.waitForIdle()
            assertTrue(prefs.autoOn && prefs.webOn && prefs.agentOn && prefs.projectOn && prefs.toolsAuto)
            compose.onNodeWithText("AI tự chọn: Tự hành · Dự án · Terminal · Web").assertExists()
        }
    }

    @Test fun laterStartsTurnToolsBackOnWithoutAsking() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        PermissionStore(app).save(PermissionSettings(granted = setOf(AiPermission.INTERNET, AiPermission.RUN_TERMUX, AiPermission.READ_FILES)))
        val prefs = UiPrefs(app)
        prefs.autoOn = true; prefs.agentOn = true; prefs.projectOn = true
        prefs.webOn = false   // e.g. lost on an update; the start turns it back on without asking
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitForIdle()
            compose.onNodeWithText("Luôn bật tất cả công cụ?").assertDoesNotExist()
            compose.onNodeWithText("AI tự chọn: Tự hành · Dự án · Terminal · Web").assertExists()
            assertTrue(prefs.webOn)
        }
    }

    @Test fun decliningTheAutoToolsDialogIsRemembered() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = UiPrefs(app)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Hủy").performClick()
            compose.waitForIdle()
            assertFalse(prefs.toolsAuto)
            assertTrue(PermissionStore(app).load().granted.isEmpty())
            compose.onNodeWithText("Luôn bật tất cả công cụ?").assertDoesNotExist()
        }
    }

    @Test fun delayedStopNotificationCannotStopNextTask() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = Robolectric.buildService(AutoTaskService::class.java).create()
        val service = controller.get()
        var stops = 0
        val old = AutoTaskService.start(app) { fail("First task already finished") }
        assertNotNull(old)
        AutoTaskService.finish(app, old)
        val current = AutoTaskService.start(app) { stops++ }
        try {
            assertNotNull(current)
            service.onStartCommand(Intent().putExtra("turn", current), 0, 1)
            assertNotNull(shadowOf(service).lastForegroundNotification)
            service.onStartCommand(Intent("stop").putExtra("turn", old), 0, 2)
            assertEquals(0, stops)
            service.onStartCommand(Intent("stop").putExtra("turn", current), 0, 3)
            assertEquals(1, stops)
        } finally {
            AutoTaskService.finish(app, current)
            controller.destroy()
        }
    }

    @Test fun turnEndingBeforeServiceStartsStillKeepsForegroundPromise() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = Robolectric.buildService(AutoTaskService::class.java).create()
        val service = controller.get()
        val id = AutoTaskService.start(app) { fail("Turn already finished") }
        assertNotNull(id)
        AutoTaskService.finish(app, id)
        try {
            service.onStartCommand(Intent().putExtra("turn", id), 0, 1)
            assertTrue(shadowOf(service).isForegroundStopped)
            assertTrue(shadowOf(service).isStoppedBySelf)
        } finally {
            controller.destroy()
        }
    }
}
