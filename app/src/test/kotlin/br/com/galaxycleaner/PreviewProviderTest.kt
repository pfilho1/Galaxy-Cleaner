package br.com.galaxycleaner

import android.net.Uri
import android.os.Environment
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [PermissionEnvironmentShadow::class])
class PreviewProviderTest {
    private fun uri(file: File) = Uri.Builder().scheme("content").authority("br.com.galaxycleaner.preview")
        .appendPath("file").appendQueryParameter("file", file.absolutePath).build()

    @Test fun mimeDoesNotDiscloseFileExistenceOrStoragePermission() {
        val existing = File(Environment.getExternalStorageDirectory(), "Download/provider-test.txt")
        existing.parentFile!!.mkdirs(); existing.writeText("fixture")
        val missing = File(existing.parentFile, "provider-missing.txt")
        val provider = PreviewProvider()
        try {
            StorageAccess.setGranted(true)
            val type = provider.getType(uri(existing))
            assertNotNull(type)
            assertEquals(type, provider.getType(uri(missing)))
            StorageAccess.setGranted(false)
            assertEquals(type, provider.getType(uri(existing)))
        } finally { existing.delete(); StorageAccess.setGranted(false) }
    }
    @Test fun providerRejectsWritesAndFilesOutsideAllowlist() {
        val outside = File(Environment.getExternalStorageDirectory(), "Android/data/another.app/provider-private.jpg")
        outside.parentFile!!.mkdirs(); outside.writeText("fixture")
        val provider = PreviewProvider()
        StorageAccess.setGranted(true)
        try {
            assertThrows(FileNotFoundException::class.java) { provider.openFile(uri(outside), "r") }
            assertThrows(FileNotFoundException::class.java) { provider.openFile(uri(outside), "w") }
        } finally { outside.delete(); StorageAccess.setGranted(false) }
    }
}
