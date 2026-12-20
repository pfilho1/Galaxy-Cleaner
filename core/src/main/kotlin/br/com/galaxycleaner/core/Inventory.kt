package br.com.galaxycleaner.core

import java.io.File
import java.io.IOException
import java.util.ArrayDeque
import java.util.Locale

enum class FileKind(val label: String) {
    PHOTO("Fotos e imagens"), VIDEO("Vídeos"), AUDIO("Áudios"), DOCUMENT("Documentos"), INSTALLER("Instaladores"), ARCHIVE("Arquivos compactados"), TEMPORARY("Possíveis temporários"), BACKUP("Backups"), OTHER("Outros")
}
data class StorageItem(val path: String, val name: String, val size: Long, val modified: Long,
    val kind: FileKind, val origin: String, val location: String, val explanation: String,
    val deletable: Boolean, val previewable: Boolean)
data class InventoryResult(val files: List<StorageItem>, val warnings: List<String>, val truncated: Boolean = false)
data class InventoryDeletion(val deleted: List<StorageItem>, val failed: List<StorageItem>)

object ProtectedFiles {
    fun reason(part: String): String? {
        val name = part.lowercase(Locale.ROOT)
        return when {
            name == ".nomedia" -> "Marcador que controla a exibição de mídias na galeria."
            name.startsWith(".") -> "Arquivo ou pasta ocultos; função não verificada."
            name.contains("backup") || name.contains("msgstore") || name.contains(".crypt") || name.endsWith(".bak") || name.endsWith(".ab") -> "Possível cópia de segurança ou arquivo de restauração."
            name == "databases" || name.endsWith(".db") || name.endsWith(".sqlite") || name.endsWith(".sqlite3") || name.endsWith(".db-wal") || name.endsWith(".db-shm") || name.endsWith(".db-journal") -> "Banco de dados ou arquivo auxiliar necessário ao aplicativo."
            name.substringAfterLast('.', "") in setOf("key","pem","p12","pfx","kdbx","vcf","ics") || Regex("password|credential|recovery|seed|wallet|authenticator").containsMatchIn(name) -> "Pode conter credenciais, recuperação, contatos ou outros dados importantes."
            name.substringAfterLast('.', "") in setOf("json","xml","ini","cfg","conf","properties","yaml","yml","toml","lock") -> "Configuração ou controle de aplicativo; finalidade não verificada."
            else -> null
        }
    }
    fun matches(part: String): Boolean = reason(part) != null
}
class StorageInventory(private val storage: File) {
    private val base = storage.absoluteFile.normalize()
    private var cachedRoots: List<File>? = null
    private fun roots(refresh: Boolean = false): List<File> {
        if (refresh || cachedRoots == null) {
            val names = listOf("Download","DCIM","Pictures","Movies","Music","Documents","Recordings","Podcasts","Audiobooks","Alarms","Ringtones","Notifications","Android/media","WhatsApp","Backups","Backup","MIUI/backup","Samsung/SmartSwitch")
            val discovered = base.listFiles()?.filter { it.isDirectory && (it.name.contains("backup",true) || it.name.equals("SmartSwitch",true)) } ?: emptyList()
            cachedRoots = (names.map { File(base,it) } + discovered).distinct()
        }
        return cachedRoots!!
    }
    private fun validPath(file: File): Boolean = file.absoluteFile == file.absoluteFile.normalize() && file.canonicalFile == file.absoluteFile.normalize() && base.canonicalFile == base
    private fun supportedRoot(file: File): File? = roots().firstOrNull { root -> file != root && file.toPath().startsWith(root.toPath()) }
    fun describe(file: File): StorageItem? = try {
        val normalized = file.absoluteFile.normalize()
        val root = supportedRoot(normalized)
        if (root == null || !validPath(file) || root.canonicalFile != root || !file.isFile) null else {
            val relative = base.toPath().relativize(normalized.toPath()).map { it.toString() }
            val location = relative.joinToString("/")
            val extension = file.extension.lowercase(Locale.ROOT)
            val backup = relative.any { val p=it.lowercase(Locale.ROOT); p.contains("backup") || p.contains("msgstore") || p.contains(".crypt") || p.endsWith(".bak") || p.endsWith(".ab") || p.equals("SmartSwitch",true) }
            val kind = when {
                backup -> FileKind.BACKUP
                extension in setOf("jpg","jpeg","png","webp","gif","heic","heif","avif","bmp","dng") -> FileKind.PHOTO
                extension in setOf("mp4","3gp","mkv","webm","mov","avi","m4v") -> FileKind.VIDEO
                extension in setOf("mp3","opus","ogg","m4a","aac","wav","amr","flac","m4b") -> FileKind.AUDIO
                extension in setOf("pdf","txt","md","rtf","doc","docx","xls","xlsx","ppt","pptx","odt","ods","csv") -> FileKind.DOCUMENT
                extension in setOf("apk","apks","xapk") -> FileKind.INSTALLER
                extension in setOf("zip","rar","7z","tar","gz","xz","bz2") -> FileKind.ARCHIVE
                extension in setOf("tmp","temp","part","crdownload","log") -> FileKind.TEMPORARY
                else -> FileKind.OTHER
            }
            val protection = relative.firstNotNullOfOrNull { ProtectedFiles.reason(it) }
                ?: if (relative.first() in setOf("Alarms","Ringtones","Notifications")) "Pode ser usado em alarmes, toques ou notificações." else null
            val origin = when {
                relative.take(2) == listOf("Android","media") && relative.size >= 3 -> {
                    val pkg = relative[2]
                    val app = when(pkg) { "com.whatsapp" -> "WhatsApp"; "com.whatsapp.w4b" -> "WhatsApp Business"; "org.telegram.messenger" -> "Telegram"; else -> pkg }
                    "$app — associação pela pasta, não pela autoria do arquivo"
                }
                relative.first() == "WhatsApp" -> "WhatsApp — localização legada"
                relative.first() == "Download" -> "Downloads — aplicativo que baixou não identificado"
                relative.take(2) == listOf("DCIM","Camera") -> "Pasta da câmera — aplicativo que criou não confirmado"
                relative.any { it.equals("Screenshots",true) } -> "Pasta de capturas de tela"
                backup -> "Pasta ou nome indica backup; aplicativo responsável não confirmado"
                else -> "Pasta ${relative.first()} — aplicativo de origem não identificado"
            }
            val explanation = when {
                protection != null -> "Protegido: $protection"
                backup -> "Protegido: possível arquivo de restauração."
                kind == FileKind.TEMPORARY -> "Pode ser temporário, diagnóstico ou download em andamento. Exclusão bloqueada sem regra específica."
                kind == FileKind.OTHER -> "Tipo não identificado. Não há informação suficiente para oferecer exclusão."
                kind == FileKind.ARCHIVE -> "Arquivo compactado. Pode conter documentos ou backups não identificados; confira o conteúdo antes de excluir."
                kind == FileKind.INSTALLER -> "Pacote de instalação baixado. Pode ser útil para reinstalação; não é tratado como lixo automaticamente."
                else -> "Conteúdo pessoal. Idade e tamanho não indicam que pode ser descartado. Revise antes de excluir."
            }
            val deletable = protection == null && !backup && kind !in setOf(FileKind.OTHER,FileKind.TEMPORARY)
            StorageItem(normalized.path,file.name,file.length(),file.lastModified(),kind,origin,location,explanation,deletable,
                protection == null && !backup && kind in setOf(FileKind.PHOTO,FileKind.VIDEO,FileKind.AUDIO,FileKind.DOCUMENT,FileKind.ARCHIVE))
        }
    } catch (_: IOException) { null } catch (_: SecurityException) { null }

    fun scan(): InventoryResult {
        val files = linkedMapOf<String,StorageItem>()
        val warnings = mutableListOf<String>()
        var visited = 0
        for (root in roots(refresh=true)) {
            if (Thread.currentThread().isInterrupted) break
            try {
                if (!root.exists()) continue
                if (!root.isDirectory || root.canonicalFile != root) { warnings.add("Pasta ignorada: $root"); continue }
                val stack = ArrayDeque<File>(); stack.add(root)
                while (stack.isNotEmpty()) {
                    if (Thread.currentThread().isInterrupted) return InventoryResult(files.values.toList(),warnings)
                    val directory = stack.removeLast()
                    val children = directory.listFiles()
                    if (children == null) { if(warnings.size<100) warnings.add("Sem acesso: $directory"); continue }
                    for (child in children) {
                        if (++visited > 50_000) return InventoryResult(files.values.sortedByDescending { it.size },warnings,true)
                        if (!validPath(child)) continue
                        if (child.isDirectory) {
                            if (!child.name.startsWith(".")) stack.add(child)
                        } else describe(child)?.let { files[it.path]=it }
                    }
                }
            } catch (_: IOException) { if(warnings.size<100) warnings.add("Falha ao ler: $root") }
            catch (_: SecurityException) { if(warnings.size<100) warnings.add("Acesso negado: $root") }
        }
        return InventoryResult(files.values.sortedByDescending { it.size },warnings)
    }
    fun delete(items: List<StorageItem>, confirmed: Boolean): InventoryDeletion {
        if (!confirmed) return InventoryDeletion(emptyList(),emptyList())
        val deleted = mutableListOf<StorageItem>(); val failed = mutableListOf<StorageItem>()
        for (snapshot in items.distinctBy { it.path }) {
            val current = describe(File(snapshot.path))
            val success = try { !Thread.currentThread().isInterrupted && current != null && current.deletable &&
                current.size == snapshot.size && current.modified == snapshot.modified && File(current.path).delete()
            } catch (_: SecurityException) { false }
            if(success) deleted.add(snapshot) else failed.add(snapshot)
        }
        return InventoryDeletion(deleted,failed)
    }
}
