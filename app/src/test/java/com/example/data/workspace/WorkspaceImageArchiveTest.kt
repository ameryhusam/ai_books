package com.example.data.workspace

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.graphics.Bitmap
import com.example.model.ImportedWorkspace
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkspaceImageArchiveTest {

    @Test
    fun zipArchiveReplacesImagesForOneRoomKnownBookAndPreservesBookMetadata() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-restore-").toFile()
        val archive = File(root.parentFile, "workspace-images-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        try {
            val png = ByteArrayOutputStream().use { output ->
                Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                    compress(Bitmap.CompressFormat.PNG, 100, output)
                    recycle()
                }
                output.toByteArray()
            }
            val bookDir = File(workspaceRoot, bookPath).apply { mkdirs() }
            File(bookDir, "index.json").writeText("{\"preserve\":true}")
            File(bookDir, "cover.png").writeBytes(png)
            File(bookDir, "1.png").writeBytes(png)
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                listOf("cover.png", "1.png").forEach { relative ->
                    zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/$relative"))
                    zip.write(png)
                    zip.closeEntry()
                }
            }

            val imported = WorkspaceImporter(context).importPageImagesZip(
                uri = android.net.Uri.fromFile(archive),
                workspaceRootPath = workspaceRoot.absolutePath,
                knownBookPageCounts = mapOf(bookPath to 2)
            )

            assertEquals(2, imported)
            assertTrue(File(bookDir, "cover.png").isFile)
            assertTrue(File(bookDir, "1.png").isFile)
            assertEquals("{\"preserve\":true}", File(bookDir, "index.json").readText())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun signatureOnlyPngIsRejectedBecauseItCannotBeDecoded() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-invalid-").toFile()
        val archive = File(root.parentFile, "workspace-images-invalid-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        try {
            val invalidPng = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 0)
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/1.png"))
                zip.write(invalidPng)
                zip.closeEntry()
            }

            val failure = runCatching {
                WorkspaceImporter(context).importPageImagesZip(
                    uri = android.net.Uri.fromFile(archive),
                    workspaceRootPath = workspaceRoot.absolutePath,
                    knownBookPageCounts = mapOf(bookPath to 2)
                )
            }

            assertTrue("A PNG signature without decodable image data must be rejected", failure.isFailure)
            assertFalse(File(workspaceRoot, "$bookPath/1.png").exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun incompleteZipArchiveDoesNotReplacePreviousBookImages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-incomplete-").toFile()
        val archive = File(root.parentFile, "workspace-images-incomplete-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        val bookDir = File(workspaceRoot, bookPath).apply { mkdirs() }
        try {
            val png = ByteArrayOutputStream().use { output ->
                Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                    compress(Bitmap.CompressFormat.PNG, 100, output)
                    recycle()
                }
                output.toByteArray()
            }
            val oldCover = png.copyOf()
            val oldPage = png.reversedArray()
            File(bookDir, "cover.png").writeBytes(oldCover)
            File(bookDir, "1.png").writeBytes(oldPage)
            File(bookDir, "index.json").writeText("keep-index")
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/cover.png"))
                zip.write(png)
                zip.closeEntry()
                zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/1.png"))
                zip.write(png)
                zip.closeEntry()
            }

            val failure = runCatching {
                WorkspaceImporter(context).importPageImagesZip(
                    uri = android.net.Uri.fromFile(archive),
                    workspaceRootPath = workspaceRoot.absolutePath,
                    knownBookPageCounts = mapOf(bookPath to 3)
                )
            }

            assertTrue("A complete contiguous image set is required", failure.isFailure)
            assertArrayEquals(oldCover, File(bookDir, "cover.png").readBytes())
            assertArrayEquals(oldPage, File(bookDir, "1.png").readBytes())
            assertEquals("keep-index", File(bookDir, "index.json").readText())
            assertFalse(File(bookDir, "2.png").exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun oneZipCannotUpdateImagesForMultipleRegisteredBooks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-multiple-").toFile()
        val archive = File(root.parentFile, "workspace-images-multiple-${System.nanoTime()}.zip")
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val first = "G07/2026/SCI/P01"
        val second = "G07/2026/SCI/P02"
        try {
            val png = ByteArrayOutputStream().use { output ->
                Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                    compress(Bitmap.CompressFormat.PNG, 100, output)
                    recycle()
                }
                output.toByteArray()
            }
            java.util.zip.ZipOutputStream(archive.outputStream()).use { zip ->
                listOf(first, second).forEach { bookPath ->
                    listOf("cover.png", "1.png").forEach { name ->
                        zip.putNextEntry(java.util.zip.ZipEntry("$bookPath/$name"))
                        zip.write(png)
                        zip.closeEntry()
                    }
                }
            }

            val failure = runCatching {
                WorkspaceImporter(context).importPageImagesZip(
                    uri = android.net.Uri.fromFile(archive),
                    workspaceRootPath = workspaceRoot.absolutePath,
                    knownBookPageCounts = mapOf(first to 2, second to 2)
                )
            }

            assertTrue("An image-only import must target exactly one registered book", failure.isFailure)
            assertFalse(File(workspaceRoot, first).exists())
            assertFalse(File(workspaceRoot, second).exists())
        } finally {
            archive.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun safTreeFolderImportsCompleteImagesForSelectedRegisteredBook() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-saf-success-").toFile()
        val source = File(root, "source").apply { mkdirs() }
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        try {
            val png = ByteArrayOutputStream().use { output ->
                Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                    compress(Bitmap.CompressFormat.PNG, 100, output)
                    recycle()
                }
                output.toByteArray()
            }
            val cover = File(source, "cover.png").apply { writeBytes(png) }
            val page = File(source, "1.png").apply { writeBytes(png) }
            val authority = "com.example.test.bookimages." + System.nanoTime()
            val provider = FakeImageTreeProvider(mapOf("cover-doc" to cover, "page-doc" to page))
            provider.attachInfo(context, ProviderInfo().apply { this.authority = authority })
            ShadowContentResolver.registerProviderInternal(authority, provider)
            val treeUri = DocumentsContract.buildTreeDocumentUri(authority, "root")

            val imported = WorkspaceImporter(context).importPageImagesFromTreeUri(
                treeUri = treeUri,
                workspaceRootPath = workspaceRoot.absolutePath,
                registeredBookRelativePath = bookPath,
                totalPdfPages = 2
            )

            assertEquals(2, imported)
            assertTrue(File(workspaceRoot, "$bookPath/cover.png").isFile)
            assertTrue(File(workspaceRoot, "$bookPath/1.png").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun safFolderImportRejectsNonTreeUris() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-saf-").toFile()
        try {
            val importer = WorkspaceImporter(context)
            val failure = runCatching {
                importer.importPageImagesFromTreeUri(
                    treeUri = android.net.Uri.fromFile(root),
                    workspaceRootPath = root.absolutePath,
                    registeredBookRelativePath = "G07/2026/SCI/P01",
                    totalPdfPages = 2
                )
            }
            assertTrue(failure.isFailure)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun imageImportRecoveryRestoresPreviousArchiveAfterBackupMove() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-recovery-rollback-").toFile()
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        val finalDir = File(workspaceRoot, bookPath)
        val backupDir = File(finalDir.parentFile, ".image-import-backup-rollback")
        val stageDir = File(finalDir.parentFile, ".image-import-stage-rollback")
        val journalDir = File(context.filesDir, "edumini/book-image-import-recovery").apply { mkdirs() }
        val journal = File(journalDir, "rollback-${System.nanoTime()}.properties")
        try {
            val oldImages = createValidImageSet(finalDir, 0xff112233.toInt())
            check(finalDir.renameTo(backupDir))
            createValidImageSet(stageDir, 0xff445566.toInt())
            val fingerprint = testImageFingerprint(stageDir, 2)
            writeImageImportJournalForTest(
                journal = journal,
                workspaceRoot = workspaceRoot,
                bookPath = bookPath,
                finalDir = finalDir,
                stageDir = stageDir,
                backupDir = backupDir,
                totalPdfPages = 2,
                fingerprint = fingerprint,
                hadOriginal = true
            )

            RegisteredBookImageArchiveImporter(context).recoverInterruptedImports()

            assertTrue(finalDir.isDirectory)
            assertFalse(backupDir.exists())
            assertFalse(stageDir.exists())
            assertFalse(journal.exists())
            assertArrayEquals(oldImages.getValue("cover.png"), File(finalDir, "cover.png").readBytes())
            assertArrayEquals(oldImages.getValue("1.png"), File(finalDir, "1.png").readBytes())
        } finally {
            journal.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun imageImportRecoveryKeepsVerifiedNewArchiveAndRemovesBackup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-recovery-commit-").toFile()
        val workspaceRoot = File(root, "workspace").apply { mkdirs() }
        val bookPath = "G07/2026/SCI/P01"
        val finalDir = File(workspaceRoot, bookPath).apply { mkdirs() }
        val backupDir = File(finalDir.parentFile, ".image-import-backup-commit")
        val stageDir = File(finalDir.parentFile, ".image-import-stage-commit").apply { mkdirs() }
        val journalDir = File(context.filesDir, "edumini/book-image-import-recovery").apply { mkdirs() }
        val journal = File(journalDir, "commit-${System.nanoTime()}.properties")
        try {
            val oldDir = File(finalDir.parentFile, "old-book").apply { mkdirs() }
            createValidImageSet(oldDir, 0xff112233.toInt())
            check(oldDir.renameTo(backupDir))
            val newImages = createValidImageSet(finalDir, 0xff778899.toInt())
            val fingerprint = testImageFingerprint(finalDir, 2)
            writeImageImportJournalForTest(
                journal = journal,
                workspaceRoot = workspaceRoot,
                bookPath = bookPath,
                finalDir = finalDir,
                stageDir = stageDir,
                backupDir = backupDir,
                totalPdfPages = 2,
                fingerprint = fingerprint,
                hadOriginal = true
            )

            RegisteredBookImageArchiveImporter(context).recoverInterruptedImports()

            assertTrue(finalDir.isDirectory)
            assertFalse(backupDir.exists())
            assertFalse(stageDir.exists())
            assertFalse(journal.exists())
            assertArrayEquals(newImages.getValue("cover.png"), File(finalDir, "cover.png").readBytes())
            assertArrayEquals(newImages.getValue("1.png"), File(finalDir, "1.png").readBytes())
        } finally {
            journal.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun workspaceArchiveContainsOnlyCanonicalPageImages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = kotlin.io.path.createTempDirectory("workspace-image-archive-").toFile()
        try {
            val book = File(root, "G07/2026/SCI/P01")
            book.mkdirs()
            File(book, "cover.png").writeBytes(byteArrayOf(1, 2, 3))
            File(book, "1.png").writeBytes(byteArrayOf(4, 5, 6))
            File(book, "2.png").writeBytes(byteArrayOf(7, 8, 9))
            File(book, "index.json").writeText("{}")
            File(book, "book_manifest.json").writeText("{}")
            File(book, "lesson.pdf").writeBytes("%PDF-1.4".toByteArray())
            File(book, "lesson.txt").writeText("legacy")

            val workspace = ImportedWorkspace(
                workspaceId = "ws-image-export-test",
                gradeKey = "G07",
                rootPath = root.absolutePath,
                title = "اختبار الصور",
                books = emptyList(),
                lessons = emptyList(),
                filesCount = 7,
                warnings = emptyList()
            )
            val output = ByteArrayOutputStream()
            WorkspaceExporter.exportWorkspaceImagesZip(output, workspace, context)

            val entries = mutableListOf<String>()
            ZipInputStream(output.toByteArray().inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries += entry.name
                    zip.closeEntry()
                }
            }

            assertEquals(
                setOf(
                    "G07/2026/SCI/P01/cover.png",
                    "G07/2026/SCI/P01/1.png",
                    "G07/2026/SCI/P01/2.png"
                ),
                entries.toSet()
            )
            assertEquals(3, entries.size)
            assertTrue(entries.none { it.endsWith(".json") || it.endsWith(".pdf") || it.endsWith(".txt") })
        } finally {
            root.deleteRecursively()
        }
    }
    private class FakeImageTreeProvider(
        private val documents: Map<String, File>
    ) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: android.net.Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val columns = projection ?: arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            val cursor = MatrixCursor(columns)
            documents.forEach { (id, file) ->
                val row = cursor.newRow()
                columns.forEach { column ->
                    row.add(column, when (column) {
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID -> id
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME -> file.name
                        DocumentsContract.Document.COLUMN_MIME_TYPE -> "image/png"
                        else -> null
                    })
                }
            }
            return cursor
        }

        override fun getType(uri: android.net.Uri): String = "image/png"
        override fun insert(uri: android.net.Uri, values: ContentValues?): android.net.Uri? = null
        override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(
            uri: android.net.Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int = 0

        override fun openFile(uri: android.net.Uri, mode: String): ParcelFileDescriptor {
            val id = uri.lastPathSegment.orEmpty()
            val file = documents[id] ?: throw java.io.FileNotFoundException(id)
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    private fun createValidImageSet(directory: File, color: Int): Map<String, ByteArray> {
        check(directory.mkdirs() || directory.isDirectory)
        fun png(offset: Int): ByteArray = ByteArrayOutputStream().use { output ->
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                eraseColor(color + offset)
                compress(Bitmap.CompressFormat.PNG, 100, output)
                recycle()
            }
            output.toByteArray()
        }
        return mapOf("cover.png" to png(0), "1.png" to png(1)).also { images ->
            images.forEach { (name, bytes) -> File(directory, name).writeBytes(bytes) }
        }
    }

    private fun testImageFingerprint(directory: File, totalPdfPages: Int): String {
        val digest = MessageDigest.getInstance("SHA-256")
        (listOf("cover.png") + (1 until totalPdfPages).map { it.toString() + ".png" })
            .sorted().forEach { name ->
                digest.update(name.toByteArray(Charsets.UTF_8))
                File(directory, name).inputStream().use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count > 0) digest.update(buffer, 0, count)
                    }
                }
            }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writeImageImportJournalForTest(
        journal: File,
        workspaceRoot: File,
        bookPath: String,
        finalDir: File,
        stageDir: File,
        backupDir: File,
        totalPdfPages: Int,
        fingerprint: String,
        hadOriginal: Boolean
    ) {
        Properties().apply {
            setProperty("workspaceRoot", workspaceRoot.canonicalPath)
            setProperty("bookRelativePath", bookPath)
            setProperty("finalDir", finalDir.canonicalPath)
            setProperty("stageDir", stageDir.canonicalPath)
            setProperty("backupDir", backupDir.canonicalPath)
            setProperty("totalPdfPages", totalPdfPages.toString())
            setProperty("expectedFingerprint", fingerprint)
            setProperty("hadOriginal", hadOriginal.toString())
            setProperty("phase", "BACKUP_MOVED")
        }.also { properties ->
            journal.outputStream().use { output ->
                properties.store(output, "test image import recovery")
            }
        }
    }

}
