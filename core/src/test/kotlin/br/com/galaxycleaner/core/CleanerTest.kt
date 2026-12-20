package br.com.galaxycleaner.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CleanerTest {
    @get:Rule val temp = TemporaryFolder()
    private val root get() = temp.root
    private fun file(path: String): File = File(root, path).apply { parentFile.mkdirs(); writeText("fixture content") }
    private fun media(path: String) = file("Android/media/com.whatsapp/WhatsApp/Media/$path")

    @Test fun scansOnlySupportedFoldersAndProtectsBackups() {
        val good = media("WhatsApp Images/Sent/photo.jpg")
        val sticker = media("WhatsApp Stickers/sticker.webp")
        val download = file("Download/sub/document.pdf")
        media("WhatsApp Images/.Statuses/status.jpg")
        media("WhatsApp Images/Backups/photo.jpg")
        media("WhatsApp Images/msgstore.db.crypt15")
        media("WhatsApp Images/.nomedia")
        media("WhatsApp Documents/doc.pdf")
        file("Download/Backups/export.zip")
        file("DCIM/photo.jpg")
        file("WhatsApp/Databases/backup.db")
        assertEquals(setOf(good.canonicalPath, sticker.canonicalPath, download.canonicalPath), Cleaner(root).scan().files.map { it.path }.toSet())
    }
    @Test fun cancellationNeverDeletesAndOnlyReviewedFilesAreRemoved() {
        val first = file("Download/first.pdf")
        val other = file("Download/other.pdf")
        val cleaner = Cleaner(root)
        val snapshot = cleaner.scan().files.filter { it.name == "first.pdf" }
        cleaner.delete(snapshot, false)
        assertTrue(first.exists())
        val result = cleaner.delete(snapshot, true)
        assertEquals(1, result.deleted.size)
        assertFalse(first.exists())
        assertTrue(other.exists())
    }
    @Test fun changedFilesAndForgedOutsidePathsAreNeverDeleted() {
        val changed = file("Download/change.txt")
        val cleaner = Cleaner(root)
        val snapshot = cleaner.scan().files
        changed.appendText("new content")
        val outside = file("DCIM/keep.jpg")
        val forged = Candidate(outside.canonicalPath, outside.name, outside.length(), outside.lastModified(), Category.DOWNLOADS)
        val result = cleaner.delete(snapshot + forged, true)
        assertEquals(0, result.deleted.size)
        assertEquals(2, result.failed.size)
        assertTrue(changed.exists())
        assertTrue(outside.exists())
    }
    @Test fun traversalAndDirectoriesAreRejected() {
        file("DCIM/keep.jpg")
        file("Download/normal.txt")
        val cleaner = Cleaner(root)
        assertFalse(cleaner.isAllowed(File(root, "Download/../DCIM/keep.jpg")))
        assertFalse(cleaner.isAllowed(File(root, "Download")))
        assertTrue(cleaner.isAllowed(File(root, "Download/normal.txt")))
    }
    @Test fun cutoffUsesModificationDateAndCategory() {
        val now = 100L * 86400000
        val old = Candidate("a", "a", 1, now - 31L * 86400000, Category.IMAGES)
        val recent = old.copy(path="b", modified=now - 86400000)
        val unknownDate = old.copy(path="c", modified=0)
        val audio = old.copy(path="d", category=Category.AUDIO)
        assertEquals(listOf(old), visibleFiles(listOf(old, recent, unknownDate, audio), 30, Category.IMAGES, now))
        assertEquals(4, visibleFiles(listOf(old, recent, unknownDate, audio), 0, null, now).size)
    }
}
