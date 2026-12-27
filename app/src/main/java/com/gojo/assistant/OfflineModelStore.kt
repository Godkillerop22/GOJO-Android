package com.gojo.assistant

import android.content.ContentResolver
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object OfflineModelStore {
    private const val maxExpandedBytes = 250L * 1024L * 1024L
    private const val maxEntries = 20_000
    private const val maxSingleFileBytes = 100L * 1024L * 1024L

    fun importZip(resolver: ContentResolver, uri: Uri, filesDir: File): String {
        val root = File(filesDir, "vosk-models").canonicalFile
        check(root.path.startsWith(filesDir.canonicalPath + File.separator)) { "Invalid model directory" }
        if (!root.exists() && !root.mkdirs()) error("Cannot create model directory")
        val staging = File(root, "import-staging")
        val target = File(root, "imported")
        val backup = File(root, "import-backup")
        deleteTree(staging)
        if (!staging.mkdirs()) error("Cannot create import staging directory")
        var entryCount = 0
        var expandedBytes = 0L
        try {
            val source = resolver.openInputStream(uri) ?: error("Cannot open selected ZIP")
            ZipInputStream(BufferedInputStream(source)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount++
                    if (entryCount > maxEntries) error("ZIP contains too many entries")
                    val name = entry.name
                    if (name.isBlank() || name.startsWith('/') || name.startsWith('\\') || name.contains('\\') ||
                        name.split('/').any { it == ".." || it == "." }) error("ZIP contains an unsafe path")
                    val output = File(staging, name).canonicalFile
                    if (output.path != staging.canonicalPath && !output.path.startsWith(staging.canonicalPath + File.separator)) {
                        error("ZIP entry escapes the import directory")
                    }
                    if (entry.isDirectory) {
                        if (!output.exists() && !output.mkdirs()) error("Cannot create archive directory")
                    } else {
                        val parent = output.parentFile ?: error("Invalid archive entry")
                        if (!parent.exists() && !parent.mkdirs()) error("Cannot create archive directory")
                        FileOutputStream(output).use { out ->
                            val buffer = ByteArray(16 * 1024)
                            var fileBytes = 0L
                            while (true) {
                                val read = zip.read(buffer)
                                if (read < 0) break
                                fileBytes += read
                                expandedBytes += read
                                if (fileBytes > maxSingleFileBytes || expandedBytes > maxExpandedBytes) {
                                    error("ZIP expands beyond the 250 MiB safety limit")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            if (entryCount == 0) error("ZIP archive is empty")
            deleteTree(backup)
            if (target.exists() && !target.renameTo(backup)) error("Cannot replace previous import")
            if (!staging.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("Cannot install imported files")
            }
            deleteTree(backup)
            return "Imported $entryCount ZIP entries ($expandedBytes bytes) to ${target.name}. Model runtime is not installed."
        } catch (error: Exception) {
            deleteTree(staging)
            throw error
        }
    }

    private fun deleteTree(path: File) {
        if (!path.exists()) return
        if (path.isDirectory) path.listFiles()?.forEach(::deleteTree)
        if (!path.delete()) error("Cannot clean model import temporary files")
    }
}
