package com.solthariel.pawchan.update

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateInstallerRuntimeTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val updates = File(context.cacheDir, "updates")
    private val apk = File(updates, "Pawchan-test.apk")
    private val outsider = File(context.filesDir, "outsider.apk")

    @After fun cleanUp() {
        apk.delete()
        outsider.delete()
    }

    @Test fun permissionScreenIsTheAppSpecificUnknownSourcesSettings() {
        val intent = UpdateInstaller.permissionIntent(context)
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals("package:${context.packageName}", intent.dataString)
        assertNotEquals(0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Test fun installIntentHandsTheApkOverThroughTheUpdateProviderWithReadOnlyGrant() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        updates.mkdirs()
        apk.writeBytes(bytes)
        val intent = UpdateInstaller.installIntent(context, apk)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(UpdateInstaller.APK_MIME_TYPE, intent.type)
        assertEquals("content", intent.data?.scheme)
        assertEquals("${context.packageName}.update-files", intent.data?.authority)
        assertNotEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertEquals(0, intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertNotEquals(0, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        val uri = requireNotNull(intent.data)
        val served = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
        assertArrayEquals(bytes, served)
    }

    @Test fun apkOutsideTheUpdateDirectoryIsNeverShared() {
        outsider.writeBytes(byteArrayOf(1))
        assertThrows(IllegalArgumentException::class.java) { UpdateInstaller.installIntent(context, outsider) }
    }

    @Test fun launchStartsExactlyOneScreenMatchingTheInstallPermission() {
        updates.mkdirs()
        apk.writeBytes(byteArrayOf(1))
        val recorder = RecordingContext(context)
        val launched = UpdateInstaller.launch(recorder, apk)
        val started = recorder.started.single()
        assertEquals(context.packageManager.canRequestPackageInstalls(), launched)
        if (launched) {
            assertEquals(Intent.ACTION_VIEW, started.action)
            assertTrue(started.dataString.orEmpty().startsWith("content://${context.packageName}.update-files/"))
        } else {
            assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, started.action)
            assertFalse(started.dataString.orEmpty().startsWith("content://"))
        }
    }

    private class RecordingContext(
        base: Context,
    ) : ContextWrapper(base) {
        val started = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            started += intent
        }
    }
}
