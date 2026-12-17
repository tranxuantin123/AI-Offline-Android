package com.example.aioffline

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w392dp-h850dp-xhdpi")
class TaskCenterTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private fun grant() {
        assumeTrue(BuildConfig.BUILD_TYPE == "uiTest")
        PermissionStore(app).save(PermissionSettings(PermissionSettings.CODING_PRESET))
        UiPrefs(app).autoOn = true
        UiPrefs(app).toolsAuto = false
    }

    @Test fun newMenuOpensAllFourSectionsAndRevealsNoTaskPayloadToSystem() {
        grant()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("Nhiệm vụ").performClick()
            compose.onNodeWithText("Tiến độ").assertExists()
            compose.onNodeWithText("Hẹn giờ").performClick()
            compose.onNodeWithText("Đặt lịch").performScrollTo().assertExists()
            compose.onNodeWithText("GitHub").performClick()
            compose.onNodeWithText("Kiểm tra bản dựng").assertExists()
            compose.onNode(hasText("Bộ nhớ") and hasAnyAncestor(isDialog())).performClick()
            compose.onNodeWithText("Cấu trúc dự án").assertExists()
            compose.onNodeWithText("Đóng").performClick()
            compose.waitForIdle()
            assertTrue(NightQueue(app).rows().isEmpty())
        }
    }

    @Test fun webScheduleCanBeCreatedAndCancelledFromPhoneLayout() {
        grant()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("Công cụ").performClick()
            compose.onNodeWithText("Nhiệm vụ").performClick()
            compose.onNodeWithText("Hẹn giờ").performClick()
            compose.onNodeWithText("Đọc web").performClick()
            compose.onNode(hasText("Nội dung") and hasSetTextAction()).performTextInput("Đối chiếu Hà Nội")
            compose.onNodeWithText("Đặt lịch").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals("Đối chiếu Hà Nội", NightQueue(app).rows().single().input)
            compose.onNodeWithText("Hủy lịch").performScrollTo().performClick()
            compose.onNodeWithText("Đồng ý").performClick()
            compose.waitForIdle()
            assertTrue(NightQueue(app).rows().isEmpty())
        }
    }

    @Test fun schedulerHasNoPayloadAndCancellationWinsOverLateResults() {
        grant()
        val queue = NightQueue(app)
        val now = System.currentTimeMillis()
        val row = NightTask(NightKind.WEB, now + 60_000, input="Đối chiếu Hà Nội")
        assertNull(queue.add(row))
        assertNotNull(queue.add(row.copy(id = row.id - 1)))
        val scheduler = app.getSystemService(JobScheduler::class.java)
        val job = requireNotNull(scheduler.getPendingJob(row.id))
        assertTrue(job.extras.isEmpty)
        assertTrue(job.isPersisted && job.isRequireCharging && job.isRequireBatteryNotLow)
        assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, job.networkType)
        assertEquals(row, NightQueue(app).find(row.id))
        val started = queue.begin(row.id,now + 65_000)!!
        assertEquals(1,started.attempts)
        queue.cancel(row.id)
        assertNull(scheduler.getPendingJob(row.id))
        assertFalse(queue.finish(started,"late"))
        assertNull(queue.find(row.id))
    }

    @Test fun pausedPermissionAndExpiredWorkFailClosedWithoutReplayingFinishedRows() {
        grant()
        val q = NightQueue(app)
        val now = System.currentTimeMillis()
        val row = NightTask(NightKind.PLAN,now,"Chia việc A")
        assertNull(q.add(row))
        assertNull(q.begin(row.id,now + 13*3600000L))
        assertFalse(q.find(row.id)!!.pending)
        val b = row.copy(id = row.id + 1,input="Chia việc B")
        assertNull(q.add(b))
        PermissionStore(app).save(PermissionSettings(paused = true))
        assertNull(q.begin(b.id,now))
        assertTrue(q.find(b.id)!!.result.contains("quyền"))
        assertNotNull(q.add(row.copy(id = row.id+2)))
        grant()
        assertNull(q.begin(b.id,now))
        val c = row.copy(id = row.id + 3,input="Chia việc C")
        assertNull(q.add(c))
        repeat(4) { assertEquals(it+1,q.begin(c.id,now)!!.attempts) }
        assertNull(q.begin(c.id,now))
    }

    @Test fun projectStructureIsPrivatePerRootOrBranchAndCanBeForgotten() {
        val n = ProjectNotebook(app)
        val key = ProjectNotebook.remote("a/b","release")
        val entry = FsEntry("main.py","/main.py",false,0)
        assertTrue(n.observe(key,listOf(entry)).isEmpty())
        assertTrue(n.observe(ProjectNotebook.remote("a/b","main"),listOf(entry)).isEmpty())
        assertTrue(n.observe(ProjectNotebook.local("/a/b"),listOf(entry)).isEmpty())
        assertTrue(ProjectNotebook(app).observe(key,listOf(entry)).contains("main.py"))
        n.forget(key)
        assertTrue(n.observe(key,listOf(entry)).isEmpty())
        repeat(30) { n.observe(ProjectNotebook.local("/u/p$it"),listOf(entry)) }
        assertEquals(24,n.list().size)
        n.clear()
        assertTrue(n.list().isEmpty())
    }
}
