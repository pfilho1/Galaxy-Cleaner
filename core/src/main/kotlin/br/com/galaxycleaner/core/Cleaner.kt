package br.com.galaxycleaner.core

import java.io.File
import java.io.IOException
import java.util.ArrayDeque
import java.util.Locale

enum class Category(val label: String) {
    STICKERS("Figurinhas"), IMAGES("Imagens"), VIDEOS("Vídeos"), AUDIO("Áudios"), VOICE("Mensagens de voz"), DOWNLOADS("Downloads")
}
data class Candidate(val path: String, val name: String, val size: Long, val modified: Long, val category: Category)
data class ScanResult(val files: List<Candidate>, val warnings: List<String>, val truncated: Boolean = false)
data class DeleteResult(val deleted: List<Candidate>, val failed: List<Candidate>)

class Cleaner(private val storage: File) {
    private val inventory by lazy { StorageInventory(storage) }
    private val roots: List<Pair<File, Category>> = buildList {
        add(File(storage, "Download").absoluteFile.normalize() to Category.DOWNLOADS)
        val folders = mapOf("WhatsApp Stickers" to Category.STICKERS, "WhatsApp Images" to Category.IMAGES,
            "WhatsApp Video" to Category.VIDEOS, "WhatsApp Audio" to Category.AUDIO, "WhatsApp Voice Notes" to Category.VOICE)
        for (base in listOf("Android/media/com.whatsapp/WhatsApp/Media", "WhatsApp/Media")) {
            folders.forEach { (folder, category) -> add(File(storage, "$base/$folder").absoluteFile.normalize() to category) }
        }
    }
    private fun protected(part: String): Boolean {
        return ProtectedFiles.matches(part)
    }
    private fun rootFor(file: File): Pair<File, Category>? = roots.firstOrNull { (root, _) ->
        file.toPath().startsWith(root.toPath()) && file != root
    }
    private fun safeLocation(file: File, root: File): Boolean {
        val normalized = file.absoluteFile.normalize()
        if (normalized != file.absoluteFile || normalized.canonicalFile != normalized) return false
        if (root.canonicalFile != root) return false
        val relative = root.toPath().relativize(normalized.toPath())
        return relative.none { protected(it.toString()) }
    }
    private fun mediaTypeAllowed(file: File, category: Category): Boolean {
        val extension = file.extension.lowercase(Locale.ROOT)
        return when (category) {
            Category.DOWNLOADS -> true
            Category.IMAGES -> extension in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "avif")
            Category.STICKERS -> extension == "webp"
            Category.VIDEOS -> extension in setOf("mp4", "3gp", "mkv", "webm", "mov")
            Category.AUDIO, Category.VOICE -> extension in setOf("opus", "ogg", "mp3", "m4a", "aac", "wav", "amr", "flac")
        }
    }
    fun scan(): ScanResult {
        val found = linkedMapOf<String, Candidate>()
        val warnings = mutableListOf<String>()
        var visited = 0
        var truncated = false
        for ((root, category) in roots) {
            if (Thread.currentThread().isInterrupted) break
            try {
                if (!root.exists()) continue
                if (root.canonicalFile != root || !root.isDirectory) {
                    warnings.add("Pasta ignorada por localização inválida: $root"); continue
                }
                val stack = ArrayDeque<File>()
                stack.add(root)
                while (stack.isNotEmpty()) {
                    if (Thread.currentThread().isInterrupted) return ScanResult(found.values.toList(), warnings)
                    val directory = stack.removeLast()
                    val children = directory.listFiles()
                    if (children == null) { warnings.add("Sem acesso a: $directory"); continue }
                    for (child in children) {
                        if (++visited > 50_000) { truncated = true; break }
                        if (!safeLocation(child, root)) continue
                        if (child.isDirectory) stack.add(child)
                        else if (child.isFile && mediaTypeAllowed(child, category) && inventory.describe(child)?.deletable == true) {
                            val path = child.canonicalPath
                            found[path] = Candidate(path, child.name, child.length(), child.lastModified(), category)
                        }
                    }
                    if (truncated) break
                }
                if (truncated) break
            } catch (_: SecurityException) { warnings.add("Acesso negado a: $root") }
            catch (_: IOException) { warnings.add("Falha ao ler: $root") }
        }
        return ScanResult(found.values.sortedByDescending { it.size }, warnings, truncated)
    }
    fun isAllowed(file: File): Boolean = try {
        val normalized = file.absoluteFile.normalize()
        val root = rootFor(normalized)
        root != null && safeLocation(file, root.first) && file.isFile && mediaTypeAllowed(file, root.second) && inventory.describe(file)?.deletable == true
    } catch (_: IOException) { false } catch (_: SecurityException) { false }

    fun delete(files: List<Candidate>, confirmed: Boolean): DeleteResult {
        if (!confirmed) return DeleteResult(emptyList(), emptyList())
        val deleted = mutableListOf<Candidate>()
        val failed = mutableListOf<Candidate>()
        for (item in files.distinctBy { it.path }) {
            val file = File(item.path)
            val success = try {
                !Thread.currentThread().isInterrupted && isAllowed(file) && file.length() == item.size &&
                    file.lastModified() == item.modified && file.delete()
            } catch (_: SecurityException) { false }
            if (success) deleted.add(item) else failed.add(item)
        }
        return DeleteResult(deleted, failed)
    }
}

fun visibleFiles(files: List<Candidate>, days: Int, category: Category?, now: Long): List<Candidate> {
    val cutoff = now - days.toLong() * 86_400_000
    return files.filter { (category == null || it.category == category) &&
        (days == 0 || (it.modified > 0 && it.modified < cutoff)) }
}
