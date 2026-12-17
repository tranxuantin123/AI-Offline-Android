package com.example.aioffline

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A05.32: removing one slot keeps the other model for every question; removing both goes back to Termux. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ModelSlotRemoveTest {
    @Test fun removingSlotsKeepsTheOtherModelThenFallsBackToTermux() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val folder = File(app.filesDir, "a06-gguf").apply { mkdirs() }
        File(folder, "chat.gguf").writeBytes(ByteArray(2048))
        File(folder, "coder.gguf").writeBytes(ByteArray(4096))
        // The singleton may hold an earlier test's Application (Robolectric gives each test a new files folder).
        EmbeddedModels::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        val models = EmbeddedModels.get(app)
        models.enabled = true

        assertNull(models.removeModel(ModelSlot.CHAT))
        assertFalse(File(folder, "chat.gguf").exists())
        assertEquals(0L, models.status().chatBytes)
        assertEquals(4096L, models.status().coderBytes)
        assertTrue(models.enabled)
        assertEquals(ModelSlot.CODER, models.status().slot(false))

        assertNull(models.removeModel(ModelSlot.CODER))
        assertFalse(models.status().configured)
        assertFalse(models.enabled)
        assertNull(models.removeModel(ModelSlot.CODER))
    }
}
