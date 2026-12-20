package br.com.galaxycleaner.core

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class InventoryTest {
    @get:Rule val temp = TemporaryFolder()
    private fun file(path: String) = File(temp.root, path).apply { parentFile.mkdirs(); writeText("example") }
    @Test fun inventoriesPublicFoldersWithoutEnteringPrivateOrSystemAreas() {
        file("DCIM/Camera/photo.jpg"); file("Documents/report.pdf"); file("Music/song.mp3")
        file("Android/data/app/cache/a.tmp"); file("Android/obb/app/data.obb"); file("system/config.txt")
        val result = StorageInventory(temp.root).scan()
        assertEquals(setOf("photo.jpg", "report.pdf", "song.mp3"), result.files.map { it.name }.toSet())
        assertTrue(result.files.all { it.deletable })
    }
    @Test fun identifiesLocationWithoutInventingWhichAppDownloadedFile() {
        val known = file("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/voice.opus")
        val download = file("Download/strange-8492.pdf")
        val inventory = StorageInventory(temp.root)
        assertTrue(inventory.describe(known)!!.origin.contains("WhatsApp"))
        assertTrue(inventory.describe(download)!!.origin.contains("não identificado"))
        assertEquals("Download/strange-8492.pdf", inventory.describe(download)!!.location.replace('\\','/'))
    }
    @Test fun backupsAndCredentialsAreVisibleButCannotBeDeletedOrSharedAsPreviews() {
        val backup = file("Download/backup-family.zip")
        val database = file("Android/media/com.whatsapp/WhatsApp/Databases/msgstore.db.crypt15")
        val key = file("Documents/important.key")
        val marker = file("Pictures/.nomedia")
        val inventory = StorageInventory(temp.root)
        val items = listOf(backup,database,key,marker).map { inventory.describe(it)!! }
        assertTrue(items.all { !it.deletable && !it.previewable })
        assertEquals(FileKind.BACKUP, items.first().kind)
        val result = inventory.delete(items.map { it.copy(deletable=true, previewable=true) }, true)
        assertTrue(result.deleted.isEmpty())
        assertEquals(4, result.failed.size)
        assertTrue(backup.exists() && database.exists() && key.exists() && marker.exists())
    }
    @Test fun deletionRequiresConfirmationAndRejectsFilesChangedSinceReview() {
        val photo = file("DCIM/photo.jpg")
        val other = file("Documents/keep.pdf")
        val inventory = StorageInventory(temp.root)
        val snapshot = inventory.describe(photo)!!
        inventory.delete(listOf(snapshot),false)
        assertTrue(photo.exists())
        photo.appendText("changed")
        assertEquals(1, inventory.delete(listOf(snapshot),true).failed.size)
        assertTrue(photo.exists())
        assertEquals(1, inventory.delete(listOf(inventory.describe(photo)!!),true).deleted.size)
        assertFalse(photo.exists()); assertTrue(other.exists())
    }
    @Test fun unknownFilesAndPossibleTemporaryFilesAreNotDeclaredSafeToDelete() {
        val inventory = StorageInventory(temp.root)
        val unknown = inventory.describe(file("Download/unknown.zzz"))!!
        val temporary = inventory.describe(file("Download/download.part"))!!
        assertFalse(unknown.deletable)
        assertFalse(temporary.deletable)
        assertEquals(FileKind.TEMPORARY, temporary.kind)
        assertNull(inventory.describe(file("Android/data/app/photo.jpg")))
    }
    @Test fun originalCleanerAlsoRefusesUnknownFilesAndUnverifiedTemporaryFiles() {
        val temporary=file("Download/unfinished.part")
        val unknown=file("Download/unknown.zzz")
        val cleaner=Cleaner(temp.root)
        assertFalse(cleaner.isAllowed(temporary))
        assertFalse(cleaner.isAllowed(unknown))
        assertTrue(cleaner.scan().files.isEmpty())
    }
}
