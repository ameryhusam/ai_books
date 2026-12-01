package com.example.data.workspace

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Imports a complete image archive for an already registered Room book.
 * The caller must resolve the book identity from Room before invoking this class.
 * Only Workspace image files are replaced; Room metadata and non-image book files
 * are preserved.
 */
class RegisteredBookImageArchiveImporter(
    private val context: Context
) {
    private val operationMutex = Mutex()
    private var recoveryComplete = false
    suspend fun importZip(
        uri: Uri,
        workspaceRootPath: String,
        knownBookPageCounts: Map<String, Int>
    ): Int = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            recoverInterruptedImportsUnderLock()
            val workspaceRoot = requireLocalWorkspaceRoot(workspaceRootPath)
        val normalizedCounts = knownBookPageCounts.mapNotNull { (path, pages) ->
            val normalized = WorkspacePathContract.normalizeRelativePath(path)
            if (normalized == null || pages <= 0) null else normalized to pages
        }.toMap()
        require(normalizedCounts.isNotEmpty()) {
            "لا توجد كتب مسجلة في Room لاستقبال أرشيف الصور."
        }

        val stageRoot = File(context.cacheDir, "registered-book-image-zip-" + UUID.randomUUID())
        check(stageRoot.mkdirs()) { "تعذر إنشاء مساحة مؤقتة لفك أرشيف الصور." }
        val incomingBookDir = File(stageRoot, "incoming").apply { mkdirs() }
        var selectedBookPath: String? = null
        var expectedPages = 0
        val importedNames = linkedSetOf<String>()
        var expandedBytes = 0L
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("تعذر فتح أرشيف صور الكتاب.")
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val relative = safeZipPath(entry.name)
                    require(relative.matches(Regex("""(?i).+/(?:cover|[1-9][0-9]*)\.png"""))) {
                        "أرشيف الصور يحتوي مساراً أو ملفاً خارج عقد صور الكتاب: " + relative
                    }
                    val bookPath = relative.substringBeforeLast('/')
                    val pages = normalizedCounts[bookPath]
                        ?: throw IllegalArgumentException("الأرشيف يشير إلى كتاب غير مسجل في Room: " + bookPath)
                    if (selectedBookPath == null) {
                        selectedBookPath = bookPath
                        expectedPages = pages
                    } else {
                        require(selectedBookPath == bookPath) {
                            "يجب أن يحتوي أرشيف Phase 2B على صور كتاب واحد فقط."
                        }
                    }
                    val fileName = relative.substringAfterLast('/')
                    require(fileName in expectedImageNames(expectedPages)) {
                        "رقم الصورة خارج نطاق صفحات الكتاب المسجل: " + fileName
                    }
                    require(importedNames.add(fileName)) { "الأرشيف يحتوي صورة مكررة: " + fileName }
                    val target = File(incomingBookDir, fileName)
                    FileOutputStream(target).use { output ->
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            expandedBytes += read
                            require(expandedBytes <= MAX_EXPANDED_BYTES) {
                                "حجم أرشيف الصور بعد فك الضغط يتجاوز الحد المسموح."
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                    PdfBoxBookImageRenderer.validatePngFile(target)
                    zip.closeEntry()
                }
            }
            val bookPath = requireNotNull(selectedBookPath) { "أرشيف الصور فارغ." }
            val expectedNames = expectedImageNames(expectedPages)
            require(importedNames == expectedNames) {
                val missing = (expectedNames - importedNames).sorted()
                val extra = (importedNames - expectedNames).sorted()
                "أرشيف الكتاب غير مكتمل. الصور المفقودة: " + missing.joinToString("، ") +
                    "؛ الصور غير المتوقعة: " + extra.joinToString("، ")
            }
            installBookImageSet(workspaceRoot, bookPath, incomingBookDir, expectedPages)
            importedNames.size
        } finally {
            stageRoot.deleteRecursively()
        }
        }
    }

    suspend fun importTreeFolder(
        treeUri: Uri,
        workspaceRootPath: String,
        registeredBookRelativePath: String,
        totalPdfPages: Int
    ): Int = withContext(Dispatchers.IO) {
        operationMutex.withLock {
            recoverInterruptedImportsUnderLock()
            val workspaceRoot = requireLocalWorkspaceRoot(workspaceRootPath)
        val bookPath = requireNotNull(
            WorkspacePathContract.normalizeRelativePath(registeredBookRelativePath)
        ) { "مسار الكتاب المسجل غير صالح." }
        require(totalPdfPages > 0) { "عدد صفحات الكتاب المسجل غير صالح." }
        require(treeUri.scheme == "content") { "اختر مجلد الصور من نافذة ملفات Android (SAF)." }

        val expectedNames = expectedImageNames(totalPdfPages)
        val stageRoot = File(context.cacheDir, "registered-book-image-folder-" + UUID.randomUUID())
        check(stageRoot.mkdirs()) { "تعذر إنشاء مساحة مؤقتة لاستيراد مجلد الصور." }
        val incomingBookDir = File(stageRoot, "incoming").apply { mkdirs() }
        val importedNames = linkedSetOf<String>()
        var expandedBytes = 0L
        try {
            val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocumentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                ?: throw IllegalStateException("تعذر قراءة محتويات مجلد SAF المختار.")
            cursor.use { rows ->
                val idColumn = rows.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = rows.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeColumn = rows.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (rows.moveToNext()) {
                    val mime = rows.getString(mimeColumn).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val name = rows.getString(nameColumn).orEmpty()
                    if (!name.endsWith(".png", ignoreCase = true)) continue
                    require(name in expectedNames) {
                        "مجلد الصور يحتوي صورة خارج نطاق الكتاب المسجل: " + name
                    }
                    require(importedNames.add(name)) { "مجلد الصور يحتوي اسماً مكرراً: " + name }
                    val documentId = rows.getString(idColumn)
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                    val target = File(incomingBookDir, name)
                    val input = context.contentResolver.openInputStream(childUri)
                        ?: throw IllegalStateException("تعذر فتح صورة من مجلد SAF: " + name)
                    input.use { source ->
                        FileOutputStream(target).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = source.read(buffer)
                                if (read < 0) break
                                if (read == 0) continue
                                expandedBytes += read
                                require(expandedBytes <= MAX_EXPANDED_BYTES) {
                                    "حجم مجلد الصور يتجاوز الحد المسموح."
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    PdfBoxBookImageRenderer.validatePngFile(target)
                }
            }
            require(importedNames == expectedNames) {
                val missing = (expectedNames - importedNames).sorted()
                "مجلد الصور غير مكتمل. الصفحات المفقودة: " + missing.joinToString("، ")
            }
            installBookImageSet(workspaceRoot, bookPath, incomingBookDir, totalPdfPages)
            importedNames.size
        } finally {
            stageRoot.deleteRecursively()
        }
        }
    }

    suspend fun recoverInterruptedImports() = withContext(Dispatchers.IO) {
        operationMutex.withLock { recoverInterruptedImportsUnderLock() }
    }

    private fun recoverInterruptedImportsUnderLock() {
        if (recoveryComplete) return
        val journalDir = imageImportJournalDir()
        journalDir.listFiles { file -> file.isFile && file.name.endsWith(".tmp") }
            .orEmpty().forEach { temp ->
                check(temp.delete() || !temp.exists()) {
                    "تعذر تنظيف ملف استعادة استيراد صور غير مكتمل: " + temp.name
                }
            }
        journalDir.listFiles { file -> file.isFile && file.name.endsWith(".properties") }
            .orEmpty().forEach { recoverJournal(it) }
        recoveryComplete = true
    }

    private fun installBookImageSet(
        workspaceRoot: File,
        bookRelativePath: String,
        incomingBookDir: File,
        totalPdfPages: Int
    ) {
        val finalDir = File(workspaceRoot, bookRelativePath).canonicalFile
        val rootPrefix = workspaceRoot.canonicalPath + File.separator
        require(finalDir.path.startsWith(rootPrefix)) { "مسار الكتاب خارج مساحة العمل." }
        require(!finalDir.exists() || finalDir.isDirectory) {
            "مسار الكتاب موجود لكنه ليس مجلداً؛ لن تتم الكتابة فوقه."
        }
        val parent = requireNotNull(finalDir.parentFile) { "مجلد الكتاب لا يملك مساراً أباً صالحاً." }
        check(parent.exists() || parent.mkdirs()) { "تعذر إنشاء مجلد الكتاب الأب." }

        val operationId = UUID.randomUUID().toString()
        val stageDir = File(parent, ".image-import-stage-" + operationId)
        val backupDir = File(parent, ".image-import-backup-" + operationId)
        val hadOriginal = finalDir.isDirectory
        val total = totalPdfPages
        val journalFile = File(imageImportJournalDir(), operationId + ".properties")
        var journalWritten = false

        try {
            if (hadOriginal) {
                check(finalDir.copyRecursively(stageDir, overwrite = true)) {
                    "تعذر تجهيز نسخة العمل الجديدة مع الحفاظ على ملفات الكتاب الحالية."
                }
            } else {
                check(stageDir.mkdirs()) { "تعذر إنشاء مجلد تجهيز أرشيف الصور." }
            }
            stageDir.listFiles().orEmpty()
                .filter { it.isFile && isCanonicalImageName(it.name) }
                .forEach { oldImage ->
                    check(oldImage.delete() || !oldImage.exists()) {
                        "تعذر استبدال صورة قديمة: " + oldImage.name
                    }
                }
            incomingBookDir.listFiles().orEmpty().forEach { incoming ->
                check(incoming.copyTo(File(stageDir, incoming.name), overwrite = true).isFile) {
                    "تعذر تجهيز صورة جديدة: " + incoming.name
                }
            }
            validateBookImageSet(stageDir, total)
            val expectedFingerprint = imageFingerprint(stageDir, total)
            val properties = Properties().apply {
                setProperty("workspaceRoot", workspaceRoot.canonicalPath)
                setProperty("bookRelativePath", bookRelativePath)
                setProperty("finalDir", finalDir.canonicalPath)
                setProperty("stageDir", stageDir.canonicalPath)
                setProperty("backupDir", backupDir.canonicalPath)
                setProperty("totalPdfPages", total.toString())
                setProperty("expectedFingerprint", expectedFingerprint)
                setProperty("hadOriginal", hadOriginal.toString())
                setProperty("phase", "PREPARED")
            }
            recoveryComplete = false
            writeJournal(journalFile, properties)
            journalWritten = true

            if (hadOriginal) moveDirectory(finalDir, backupDir)
            properties.setProperty("phase", "BACKUP_MOVED")
            writeJournal(journalFile, properties)
            moveDirectory(stageDir, finalDir)
            properties.setProperty("phase", "NEW_ARCHIVE_PROMOTED")
            writeJournal(journalFile, properties)

            validateBookImageSet(finalDir, total)
            check(imageFingerprint(finalDir, total) == expectedFingerprint) {
                "بصمة أرشيف الصور بعد التثبيت لا تطابق الأرشيف الذي تم التحقق منه."
            }
            check(!backupDir.exists() || backupDir.deleteRecursively()) {
                "تم تثبيت الصور، لكن تعذر حذف النسخة الاحتياطية المؤقتة."
            }
            check(journalFile.delete() || !journalFile.exists()) {
                "تم تثبيت الصور، لكن تعذر حذف سجل استعادة الاستيراد."
            }
            recoveryComplete = true
        } catch (failure: Throwable) {
            runCatching {
                if (backupDir.exists()) {
                    finalDir.deleteRecursively()
                    moveDirectory(backupDir, finalDir)
                } else if (!hadOriginal) {
                    finalDir.deleteRecursively()
                }
                stageDir.deleteRecursively()
                if (journalWritten) journalFile.delete()
            }
            recoveryComplete = !journalFile.exists()
            throw failure
        }
    }

    private fun recoverJournal(journalFile: File) {
        val properties = Properties().apply { FileInputStream(journalFile).use { load(it) } }
        val workspaceRoot = File(properties.getProperty("workspaceRoot").orEmpty()).canonicalFile
        val bookRelativePath = requireNotNull(
            WorkspacePathContract.normalizeRelativePath(properties.getProperty("bookRelativePath").orEmpty())
        ) { "مسار الكتاب في سجل استعادة الصور غير صالح." }
        val finalDir = File(properties.getProperty("finalDir").orEmpty()).canonicalFile
        val expectedFinal = File(workspaceRoot, bookRelativePath).canonicalFile
        val stageDir = File(properties.getProperty("stageDir").orEmpty()).canonicalFile
        val backupDir = File(properties.getProperty("backupDir").orEmpty()).canonicalFile
        val total = properties.getProperty("totalPdfPages").toIntOrNull()
            ?: error("عدد صفحات الكتاب في سجل استعادة الصور غير صالح.")
        val fingerprint = properties.getProperty("expectedFingerprint").orEmpty()
        val hadOriginal = properties.getProperty("hadOriginal").toBooleanStrictOrNull()
            ?: error("حالة الأرشيف السابق في سجل الاستعادة غير صالحة.")
        require(finalDir == expectedFinal && finalDir.path.startsWith(workspaceRoot.path + File.separator)) {
            "مسار الوجهة في سجل استعادة الصور لا يطابق مسار الكتاب."
        }
        require(stageDir.parentFile == finalDir.parentFile &&
            stageDir.name.startsWith(".image-import-stage-")) {
            "مسار staging في سجل استعادة الصور غير آمن."
        }
        require(backupDir.parentFile == finalDir.parentFile &&
            backupDir.name.startsWith(".image-import-backup-")) {
            "مسار النسخة الاحتياطية في سجل استعادة الصور غير آمن."
        }

        val finalIsNewArchive = runCatching {
            validateBookImageSet(finalDir, total)
            imageFingerprint(finalDir, total) == fingerprint
        }.getOrDefault(false)

        if (finalIsNewArchive) {
            check(!backupDir.exists() || backupDir.deleteRecursively()) {
                "تعذر تنظيف النسخة السابقة بعد استعادة أرشيف الصور."
            }
        } else if (backupDir.exists()) {
            finalDir.deleteRecursively()
            moveDirectory(backupDir, finalDir)
        } else if (hadOriginal && finalDir.isDirectory) {
            // Promotion never moved the previous directory; keep it untouched.
        } else if (hadOriginal) {
            error("تعذر العثور على الأرشيف السابق لاستعادته؛ تم الاحتفاظ بسجل الاستعادة للتشخيص.")
        } else {
            finalDir.deleteRecursively()
        }
        check(!stageDir.exists() || stageDir.deleteRecursively()) {
            "تعذر تنظيف مجلد تجهيز استيراد الصور."
        }
        check(journalFile.delete() || !journalFile.exists()) {
            "تعذر حذف سجل استعادة استيراد الصور."
        }
    }

    private fun validateBookImageSet(bookDir: File, totalPdfPages: Int) {
        require(bookDir.isDirectory) { "مجلد صور الكتاب غير موجود." }
        val expected = expectedImageNames(totalPdfPages)
        val actual = bookDir.listFiles().orEmpty()
            .filter { it.isFile && isCanonicalImageName(it.name) }
            .map { it.name }.toSet()
        require(actual == expected) {
            val missing = (expected - actual).sorted()
            val extra = (actual - expected).sorted()
            "مجموعة صور الكتاب غير مكتملة. المفقود: " + missing.joinToString("، ") +
                "؛ الزائد: " + extra.joinToString("، ")
        }
        expected.forEach { name -> PdfBoxBookImageRenderer.validatePngFile(File(bookDir, name)) }
    }

    private fun expectedImageNames(totalPdfPages: Int): Set<String> {
        require(totalPdfPages > 0) { "عدد صفحات PDF المسجل غير صالح." }
        return buildSet {
            add("cover.png")
            (1 until totalPdfPages).forEach { add(it.toString() + ".png") }
        }
    }

    private fun isCanonicalImageName(name: String): Boolean =
        name.equals("cover.png", ignoreCase = true) ||
            name.matches(Regex("""(?i)[1-9][0-9]*\.png"""))

    private fun imageFingerprint(bookDir: File, totalPdfPages: Int): String {
        val digest = MessageDigest.getInstance("SHA-256")
        expectedImageNames(totalPdfPages).sorted().forEach { name ->
            digest.update(name.toByteArray(Charsets.UTF_8))
            File(bookDir, name).inputStream().use { input ->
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

    private fun safeZipPath(raw: String): String {
        require(raw.isNotBlank() && !raw.startsWith('/') && !raw.startsWith('\\')) {
            "الأرشيف يحتوي مساراً مطلقاً غير مسموح."
        }
        val normalizedSeparators = raw.replace('\\', '/')
        require(normalizedSeparators.split('/').none { it == ".." || it == "." || it.isBlank() }) {
            "الأرشيف يحتوي مساراً غير آمن."
        }
        return requireNotNull(WorkspacePathContract.normalizeRelativePath(normalizedSeparators)) {
            "تعذر تطبيع مسار صورة الأرشيف."
        }
    }

    private fun requireLocalWorkspaceRoot(path: String): File {
        require(!UriIO.isContentUri(path)) {
            "يجب أن تكون مساحة العمل الداخلية محلية؛ SAF هنا مصدر للصور فقط."
        }
        val root = File(path).canonicalFile
        require(root.isDirectory) { "مجلد مساحة العمل المحلي غير موجود." }
        return root
    }

    private fun moveDirectory(source: File, target: File) {
        target.parentFile?.mkdirs()
        if (source.renameTo(target)) return
        check(source.copyRecursively(target, overwrite = true)) {
            "تعذر نقل مجلد أرشيف الصور."
        }
        check(source.deleteRecursively()) { "تعذر تنظيف مجلد المصدر بعد النقل." }
    }

    private fun imageImportJournalDir(): File =
        File(context.filesDir, "edumini/book-image-import-recovery").apply { mkdirs() }

    private fun writeJournal(file: File, properties: Properties) {
        val temp = File(file.parentFile, "." + file.name + ".tmp")
        try {
            FileOutputStream(temp).use { output ->
                properties.store(output, "ai_books registered book image import recovery")
                output.fd.sync()
            }
            check(temp.renameTo(file)) { "تعذر حفظ سجل استعادة استيراد الصور." }
        } catch (failure: Throwable) {
            temp.delete()
            throw failure
        }
    }

    private companion object {
        const val MAX_EXPANDED_BYTES = 512L * 1024L * 1024L
    }
}
