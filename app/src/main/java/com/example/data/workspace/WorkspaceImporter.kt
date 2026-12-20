package com.example.data.workspace

import android.content.Context
import com.example.data.local.CurriculumCatalogDao
import com.example.data.local.CurriculumCatalogPathResolver
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.model.BookRef
import com.example.model.ImportedWorkspace
import com.example.model.LessonRef
import com.example.model.StagedGradeSummary
import com.example.model.StagedWorkspacePreview
import com.example.model.WorkspaceIndexRef
import com.example.model.WorkspaceUnitRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import java.util.Locale

class WorkspaceImporter(
    private val context: Context,
    private val curriculumCatalogDao: CurriculumCatalogDao? = null
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val registeredBookImageArchiveImporter = RegisteredBookImageArchiveImporter(context)

    private val workspacesRoot: File
        get() = File(context.filesDir, "edumini/workspaces")

    suspend fun inspectZipFromUri(
        uri: Uri,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): StagedWorkspacePreview = withContext(Dispatchers.IO) {
        val declaredSize = queryFileSize(uri)
        if (declaredSize != null && declaredSize > MAX_ZIP_BYTES) {
            throw IllegalArgumentException("حجم ZIP أكبر من الحد التجريبي (120 MB)")
        }
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("تعذر فتح ملف ZIP المختار")
        stream.use { input ->
            inspectZipFromStream(input, declaredSize, onProgress)
        }
    }

    suspend fun inspectZipFromStream(
        inputStream: InputStream,
        declaredSizeBytes: Long? = null,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): StagedWorkspacePreview = withContext(Dispatchers.IO) {
        if (declaredSizeBytes != null && declaredSizeBytes > MAX_ZIP_BYTES) {
            throw IllegalArgumentException("حجم ZIP أكبر من الحد التجريبي (120 MB)")
        }

        val timestamp = System.currentTimeMillis()
        val stagingId = "stage-$timestamp"
        val rootDir = workspacesRoot.apply { mkdirs() }
        val tempDir = File(rootDir, ".tmp-$stagingId")

        if (tempDir.exists()) tempDir.deleteRecursively()
        tempDir.mkdirs()
        onProgress("تهيئة مساحة الفحص المؤقتة", 5)

        val zipNames = mutableListOf<String>()
        val seenNames = HashSet<String>()
        var expandedBytes = 0L

        try {
            val countingStream = CountingInputStream(BufferedInputStream(inputStream), MAX_ZIP_BYTES)
            ZipInputStream(countingStream).use { zis ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) {
                        zis.closeEntry()
                        continue
                    }

                    val normalized = safePath(entry.name)
                    if (!seenNames.add(normalized.lowercase(Locale.ROOT))) {
                        throw IllegalArgumentException("ZIP يحتوي ملفاً مكرراً: $normalized")
                    }
                    zipNames.add(normalized)
                    onProgress(
                        "فك ضغط الملفات (${zipNames.size})",
                        (10 + zipNames.size * 40 / MAX_FILES).coerceIn(10, 50)
                    )
                    if (zipNames.size > MAX_FILES) {
                        throw IllegalArgumentException("الأرشيف يحتوي عدداً كبيراً جداً من الملفات")
                    }

                    val targetFile = File(tempDir, normalized)
                    val canonicalTemp = tempDir.canonicalPath + File.separator
                    val canonicalTarget = targetFile.canonicalPath
                    if (!canonicalTarget.startsWith(canonicalTemp)) {
                        throw IllegalArgumentException("ZIP يحتوي مساراً غير آمن: ${entry.name}")
                    }
                    targetFile.parentFile?.mkdirs()

                    FileOutputStream(targetFile).use { out ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            expandedBytes += read
                            if (expandedBytes > MAX_EXPANDED_BYTES) {
                                throw IllegalArgumentException("حجم الملفات بعد فك الضغط يتجاوز 350 MB")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                    zis.closeEntry()
                }
            }

            if (zipNames.isEmpty()) {
                throw IllegalArgumentException("ZIP فارغ")
            }
            onProgress("التحقق من ملفات الحزمة وبصماتها", 58)
            val manifestReviewPaths = mutableSetOf<String>()
            val manifestReviewFindings = verifyExportManifest(tempDir, manifestReviewPaths)
            onProgress("اكتشاف الصفوف والمواد", 68)

            val gradeRoots = zipNames.mapNotNull { path ->
                GRADE_ROOT_REGEX.find(path)?.groupValues?.get(1)
            }.distinct()

            if (gradeRoots.isEmpty()) {
                throw IllegalArgumentException("ZIP يجب أن يحتوي مسارات الصفوف Gxx/YYYY/")
            }

            val zipNameSet = zipNames.toHashSet()
            val warnings = mutableListOf<String>().apply { addAll(manifestReviewFindings) }
            val reviewFindings = manifestReviewFindings.toMutableList()
            val gradeSummaries = gradeRoots.mapIndexedNotNull { gradeIndex, grade ->
                onProgress(
                    "تحليل فهارس الصف ${grade}",
                    (70 + (gradeIndex * 20 / gradeRoots.size.coerceAtLeast(1))).coerceAtMost(90)
                )
                val parsed = parseGradeFromDir(
                    baseDir = tempDir,
                    destRootPath = tempDir.absolutePath,
                    gradeKey = grade,
                    zipNames = zipNames,
                    zipNameSet = zipNameSet,
                    warningsOut = warnings,
                    reviewFindingsOut = reviewFindings,
                    reviewIndexPaths = manifestReviewPaths
                )
                if (parsed.books.isEmpty()) null else StagedGradeSummary(
                    gradeKey = grade,
                    booksCount = parsed.books.size,
                    lessonsCount = parsed.lessons.size,
                    bookTitles = parsed.books.map { it.title }
                )
            }

            if (gradeSummaries.isEmpty()) {
                val details = warnings.distinct().take(8).joinToString("\n")
                throw IllegalArgumentException(
                    "لم يتم العثور على كتاب اجتاز التحقق في Gxx/YYYY/<subject>/[<component>]/<part>." +
                        if (details.isBlank()) "" else "\n$details"
                )
            }

            onProgress("اكتملت معاينة الصفوف والمواد", 100)
            StagedWorkspacePreview(
                stagingId = stagingId,
                tempDirPath = tempDir.absolutePath,
                fileCount = zipNames.size,
                expandedBytes = expandedBytes,
                grades = gradeSummaries,
                warnings = warnings.distinct(),
                requiresReviewConfirmation = reviewFindings.isNotEmpty(),
                reviewFindings = reviewFindings.distinct(),
                reviewIndexPaths = manifestReviewPaths.toList()
            )
        } catch (e: Exception) {
            tempDir.deleteRecursively()
            throw e
        }
    }

    suspend fun commitStagedGrades(
        preview: StagedWorkspacePreview,
        selectedGrades: List<String>,
        allowReviewImport: Boolean = false,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): List<ImportedWorkspace> = withContext(Dispatchers.IO) {
        val tempDir = requireContainedStagingDir(preview.tempDirPath)
        if (!tempDir.exists()) {
            throw IllegalStateException("انتهت صلاحية المعاينة المؤقتة؛ أعد اختيار الملف.")
        }
        require(selectedGrades.isNotEmpty()) {
            "يجب اختيار صف واحد على الأقل من شاشة المعاينة قبل الاستيراد."
        }
        require(!preview.requiresReviewConfirmation || allowReviewImport) {
            "تحتوي الحزمة على فهارس تحتاج إلى مراجعة أو بصمات index غير مطابقة. اعرض التحذيرات وأكد الاستيراد الاستثنائي أولاً."
        }
        val availableGrades = preview.grades.map { it.gradeKey }.toSet()
        val previewReviewIndexPaths = preview.reviewIndexPaths.map { it.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT) }.toSet()
        val gradesToImport = selectedGrades.distinct()
        require(gradesToImport.all { it in availableGrades }) {
            "تم طلب استيراد صف غير موجود في معاينة الحزمة."
        }
        val committed = mutableListOf<ImportedWorkspace>()
        try {
            val allFiles = collectRelativeFiles(tempDir)
            val allFileSet = allFiles.toHashSet()
            val baseStamp = System.currentTimeMillis()
            gradesToImport.forEachIndexed { idx, gradeKey ->
                onProgress(
                    "التحقق من بيانات الصف ${gradeKey}",
                    (10 + idx * 70 / gradesToImport.size.coerceAtLeast(1)).coerceAtMost(80)
                )
                val gradeFiles = allFiles.filter { it.startsWith("$gradeKey/") }
                val validationWarnings = mutableListOf<String>()
                val commitReviewFindings = mutableListOf<String>()
                val validatedPreview = parseGradeFromDir(
                    baseDir = tempDir,
                    destRootPath = tempDir.absolutePath,
                    gradeKey = gradeKey,
                    zipNames = gradeFiles,
                    zipNameSet = allFileSet,
                    warningsOut = validationWarnings,
                    reviewFindingsOut = commitReviewFindings,
                    reviewIndexPaths = previewReviewIndexPaths
                )
                require(allowReviewImport || commitReviewFindings.isEmpty()) {
                    "تغيرت حالة مراجعة الفهرس أثناء الاستيراد للصف $gradeKey؛ يلزم تأكيد الاستيراد بوضع Review."
                }
                require(validatedPreview.books.isNotEmpty()) {
                    "لم يجتز أي كتاب في الصف $gradeKey التحقق النهائي قبل النسخ."
                }

                val workspaceId = "import-${baseStamp}-$gradeKey-${idx + 1}"
                val destDir = File(workspacesRoot.apply { mkdirs() }, workspaceId)
                try {
                    val validBookFiles = validatedPreview.books.flatMap { book ->
                        val bookPrefix = book.relativePath.trimEnd('/')
                        allFiles.filter { it == bookPrefix || it.startsWith("$bookPrefix/") }
                    }.distinct()
                    require(validBookFiles.isNotEmpty()) {
                        "لم يتم تحديد ملفات الكتب الصالحة للنسخ في الصف $gradeKey."
                    }

                    validatedPreview.books.forEachIndexed { bookIndex, book ->
                        val bookProgress = 20 + (idx * 70 / gradesToImport.size.coerceAtLeast(1)) +
                            ((bookIndex + 1) * 45 / validatedPreview.books.size.coerceAtLeast(1) / gradesToImport.size.coerceAtLeast(1))
                        onProgress("نسخ المادة ${book.title}", bookProgress.coerceAtMost(88))
                        val sourceBookDir = File(tempDir, book.relativePath)
                        val destinationBookDir = File(destDir, book.relativePath)
                        val sourceCanonical = sourceBookDir.canonicalPath
                        val tempCanonical = tempDir.canonicalPath + File.separator
                        require(sourceCanonical.startsWith(tempCanonical) && sourceBookDir.isDirectory) {
                            "مسار كتاب غير آمن أو غير موجود: ${book.relativePath}"
                        }
                        sourceBookDir.copyRecursively(destinationBookDir, overwrite = true)
                    }
                    listOf("full_backup.json", "manifest.json").forEach { name ->
                        val source = File(tempDir, name)
                        if (source.isFile) source.copyTo(File(destDir, name), overwrite = true)
                    }

                    val commitWarnings = validationWarnings.toMutableList()
                    val parsed = parseGradeFromDir(
                        baseDir = destDir,
                        destRootPath = destDir.absolutePath,
                        gradeKey = gradeKey,
                        zipNames = validBookFiles,
                        zipNameSet = validBookFiles.toSet(),
                        warningsOut = commitWarnings,
                        reviewIndexPaths = previewReviewIndexPaths
                    )
                    require(parsed.books.isNotEmpty()) {
                        val localized = BookMetadataMapper.gradeDisplayName(gradeKey) ?: gradeKey
                        "فشل التحقق من الكتب بعد نسخها إلى مساحة العمل الداخلية لـ$localized."
                    }
                    val localizedGradeTitle = BookMetadataMapper.gradeDisplayName(gradeKey) ?: gradeKey
                    onProgress("تثبيت مواد ودروس $localizedGradeTitle", (10 + (idx + 1) * 70 / gradesToImport.size.coerceAtLeast(1)).coerceAtMost(95))
                    committed.add(
                        ImportedWorkspace(
                            workspaceId = workspaceId,
                            gradeKey = gradeKey,
                            rootPath = destDir.absolutePath,
                            title = "$localizedGradeTitle • ${parsed.books.size} كتاب",
                            books = parsed.books,
                            lessons = parsed.lessons,
                            filesCount = validBookFiles.size,
                            warnings = commitWarnings.distinct(),
                            importedAt = baseStamp + idx,
                            indexRecords = parsed.indexRecords,
                            units = parsed.units
                        )
                    )
                } catch (e: Exception) {
                    destDir.deleteRecursively()
                    throw e
                }
            }
            if (committed.isEmpty()) {
                throw IllegalArgumentException("لم يتم العثور على كتب صالحة في الصفوف المحددة")
            }
            onProgress("اكتمل تجهيز الصفوف المحددة", 100)
            committed
        } catch (error: Exception) {
            // Multi-grade imports are staged as one package operation: remove earlier grade copies
            // if a later grade fails before the repository commits the Room transaction.
            committed.forEach { imported ->
                runCatching { File(imported.rootPath).deleteRecursively() }
            }
            throw error
        } finally {
            tempDir.deleteRecursively()
        }
    }

    fun discardStagedPreview(preview: StagedWorkspacePreview) {
        runCatching {
            val safeDir = requireContainedStagingDir(preview.tempDirPath)
            safeDir.deleteRecursively()
        }
    }

    /**
     * Restores a standalone image archive into an existing Room-backed workspace.
     * Catalog identity is supplied by Room; this archive is never allowed to create
     * or mutate book/unit/lesson metadata.
     */
    /**
     * Restores a complete image archive for exactly one book already registered in Room.
     * The caller supplies the canonical book paths and page counts from Room.
     */
    suspend fun importPageImagesZip(
        uri: Uri,
        workspaceRootPath: String,
        knownBookPageCounts: Map<String, Int>
    ): Int = registeredBookImageArchiveImporter.importZip(
        uri = uri,
        workspaceRootPath = workspaceRootPath,
        knownBookPageCounts = knownBookPageCounts
    )

    /**
     * Imports a folder selected through Android SAF into one existing Room-registered book.
     * The external folder is a temporary source only; files are copied into Workspace.
     */
    suspend fun importPageImagesFromTreeUri(
        treeUri: Uri,
        workspaceRootPath: String,
        registeredBookRelativePath: String,
        totalPdfPages: Int
    ): Int = registeredBookImageArchiveImporter.importTreeFolder(
        treeUri = treeUri,
        workspaceRootPath = workspaceRootPath,
        registeredBookRelativePath = registeredBookRelativePath,
        totalPdfPages = totalPdfPages
    )

    suspend fun recoverInterruptedBookImageImports() =
        registeredBookImageArchiveImporter.recoverInterruptedImports()

    suspend fun importFromUri(uri: Uri): ImportedWorkspace =
        importFirstGrade(inspectZipFromUri(uri))

    suspend fun importFromStream(
        inputStream: InputStream,
        declaredSizeBytes: Long? = null
    ): ImportedWorkspace = importFirstGrade(
        inspectZipFromStream(inputStream, declaredSizeBytes)
    )

    private suspend fun importFirstGrade(preview: StagedWorkspacePreview): ImportedWorkspace {
        val firstGrade = preview.grades.firstOrNull()?.gradeKey
            ?: throw IllegalArgumentException("لم يتم العثور على صف دراسي صالح داخل ملف ZIP")
        val first = commitStagedGrades(preview, listOf(firstGrade)).firstOrNull()
            ?: throw IllegalStateException("تعذر إكمال استيراد الصف المحدد")
        return if (preview.grades.size > 1) {
            first.copy(
                warnings = (first.warnings + "الأرشيف يحتوي أكثر من صف؛ تم عرض الصف الأول في الاستيراد السريع.").distinct()
            )
        } else {
            first
        }
    }

    private data class ParsedGradeTree(
        val books: List<BookRef>,
        val lessons: List<LessonRef>,
        val indexRecords: List<WorkspaceIndexRef> = emptyList(),
        val units: List<WorkspaceUnitRef> = emptyList()
    )

    private suspend fun parseCatalogPath(relativePath: String): WorkspacePathContract.ParseResult {
        val dao = curriculumCatalogDao ?: return WorkspacePathContract.parse(relativePath)
        return CurriculumCatalogPathResolver(dao).parse(relativePath)
    }

    private suspend fun parseRoomBackupGradeFromDir(
        baseDir: File,
        destRootPath: String,
        gradeKey: String,
        zipNameSet: Set<String>,
        warningsOut: MutableList<String>
    ): ParsedGradeTree {
        val backupFile = File(baseDir, "full_backup.json")
        require(backupFile.isFile) { "ملف full_backup.json غير موجود." }
        val bundle = WorkspaceExporter.parseFullBackup(readBoundedText(backupFile, MAX_BACKUP_JSON_BYTES))
        val catalog = requireNotNull(bundle.workspaceCatalog) {
            "النسخة الاحتياطية لا تحتوي بيانات مساحة العمل في Room."
        }
        require(catalog.gradeKey.equals(gradeKey, ignoreCase = true)) {
            "رمز الصف في النسخة الاحتياطية لا يطابق مسارات الصور: " + catalog.gradeKey + " / " + gradeKey
        }
        require(bundle.books.isNotEmpty() && bundle.lessons.isNotEmpty()) {
            "النسخة الاحتياطية لا تحتوي كتباً ودروساً قابلة للاستعادة."
        }
        require(bundle.books.map { it.bookKey }.distinct().size == bundle.books.size) {
            "النسخة الاحتياطية تحتوي هويات كتب مكررة."
        }
        require(bundle.units.map { it.bookKey to it.unitKey }.distinct().size == bundle.units.size) {
            "النسخة الاحتياطية تحتوي هويات وحدات مكررة."
        }
        require(bundle.lessons.map { Triple(it.bookKey, it.unitKey, it.lessonKey) }.distinct().size == bundle.lessons.size) {
            "النسخة الاحتياطية تحتوي هويات دروس مكررة."
        }

        val books = bundle.books.map { item ->
            val relativePath = requireNotNull(WorkspacePathContract.normalizeRelativePath(item.relativePath)) {
                "مسار الكتاب غير صالح في Room: " + item.relativePath
            }
            require(relativePath.startsWith(gradeKey + "/", ignoreCase = true)) {
                "مسار الكتاب لا ينتمي إلى الصف " + gradeKey + ": " + relativePath
            }
            val pathSegments = relativePath.split('/')
            require(pathSegments.size in 4..5) { "مسار الكتاب لا يطابق البنية المعتمدة: " + relativePath }
            val pathGrade = BookMetadataMapper.normalizeGradeKey(pathSegments[0])
            val pathEdition = WorkspacePathContract.normalizeEditionYear(pathSegments[1])
            val pathSubject = BookMetadataMapper.normalizeSubjectKey(pathSegments[2])
            val pathComponent = if (pathSegments.size == 5) BookMetadataMapper.normalizeComponentKey(pathSegments[3]) else null
            require(pathSegments.size == 4 || pathComponent != null) {
                "مفتاح المكوّن غير صالح في مسار الكتاب: " + relativePath
            }
            val pathPart = pathSegments.last().uppercase(java.util.Locale.ROOT)
            require(pathPart in setOf("P01", "P02", "BOTH")) {
                "مفتاح الجزء غير صالح في مسار الكتاب: " + relativePath
            }
            val expectedBookKey = listOf(pathGrade.orEmpty(), pathEdition.orEmpty(), pathSubject.orEmpty(), pathComponent ?: "BASE", pathPart).joinToString("|")
            require(pathGrade.equals(gradeKey, ignoreCase = true) &&
                pathEdition == item.editionKey && pathSubject == item.subjectKey &&
                pathComponent == item.componentKey && pathPart == item.partKey &&
                expectedBookKey == item.bookKey
            ) { "هوية الكتاب في Room لا تتطابق مع مساره: " + item.bookKey }
            val bookLessons = bundle.lessons.filter { it.bookKey == item.bookKey }
            require(bookLessons.isNotEmpty()) { "لا توجد دروس مسجلة للكتاب " + item.bookKey }
            val directImageNumbering = item.schemaVersion.equals("edu.book_index.v3", ignoreCase = true)
            bookLessons.forEach { lesson ->
                val imagePaths = RoomBookIndexProjection.lessonPageImageRelativePaths(
                    bookRelativePath = relativePath,
                    pdfPageStart = if (directImageNumbering) lesson.printedPageStart else lesson.pdfPageStart,
                    pdfPageEnd = if (directImageNumbering) lesson.printedPageEnd else lesson.pdfPageEnd,
                    directImageNumbering = directImageNumbering
                )
                require(imagePaths.isNotEmpty()) {
                    "نطاق صور الدرس غير محدد في Room: " + item.bookKey + "/" + lesson.lessonKey
                }
                imagePaths.forEach { imagePath ->
                    val normalizedImagePath = requireNotNull(WorkspacePathContract.normalizeRelativePath(imagePath)) {
                        "مسار صورة غير صالح: " + imagePath
                    }
                    require(zipNameSet.any { it.equals(normalizedImagePath, ignoreCase = true) }) {
                        "صورة مطلوبة غير موجودة في ZIP: " + normalizedImagePath
                    }
                    val imageFile = File(baseDir, normalizedImagePath)
                    require(imageFile.isFile) {
                        "ملف صورة مفقود أو غير قابل للقراءة: " + normalizedImagePath
                    }
                    runCatching { PdfBoxBookImageRenderer.validatePngFile(imageFile) }
                        .getOrElse {
                            throw IllegalArgumentException(
                                "ملف صورة مفقود أو غير قابل للقراءة: " + normalizedImagePath,
                                it
                            )
                        }
                }
            }
            val coverCandidates = listOf(relativePath + "/cover.png")
            val coverPath = coverCandidates.firstOrNull { candidate ->
                zipNameSet.any { it.equals(candidate, ignoreCase = true) }
            }?.let { File(baseDir, it).absolutePath }
            BookRef(
                bookKey = item.bookKey,
                title = item.title,
                subjectKey = item.subjectKey,
                componentKey = item.componentKey,
                relativePath = relativePath,
                lessonsCount = bookLessons.size,
                coverPath = coverPath,
                subjectName = item.subjectName,
                approvalStatus = item.approvalStatus,
                requiresReview = item.requiresReview,
                sourceReviewStatus = item.sourceReviewStatus,
                schemaVersion = item.schemaVersion,
                gradeName = item.gradeName,
                sourceLayout = item.sourceLayout,
                sourceLayoutEvidence = item.sourceLayoutEvidence,
                partKey = item.partKey,
                offset = item.offset,
                totalPdfPages = item.totalPdfPages,
                sourceFileName = item.sourceFileName,
                sourceSha256 = item.sourceSha256,
                editionKey = item.editionKey,
                tocPdfPageStart = item.tocPdfPageStart,
                tocPdfPageEnd = item.tocPdfPageEnd
            )
        }
        val bookKeys = books.map { it.bookKey }.toSet()
        val lessons = bundle.lessons.filter { it.bookKey in bookKeys }.map { item ->
            LessonRef(
                grade = item.grade,
                rootPath = destRootPath,
                bookKey = item.bookKey,
                bookTitle = item.bookTitle,
                subjectKey = item.subjectKey,
                componentKey = item.componentKey,
                unitKey = item.unitKey,
                unitTitle = item.unitTitle,
                lessonKey = item.lessonKey,
                title = item.title,
                partKey = item.partKey,
                pageRange = item.pageRange,
                printedPageRange = item.printedPageRange,
                printedPageStart = item.printedPageStart,
                printedPageEnd = item.printedPageEnd,
                pdfPageStart = item.pdfPageStart,
                pdfPageEnd = item.pdfPageEnd,
                sortOrder = item.sortOrder
            )
        }
        require(lessons.size == bundle.lessons.size) {
            "توجد دروس في النسخة الاحتياطية تشير إلى كتب غير موجودة."
        }
        val units = bundle.units.map { item ->
            require(item.bookKey in bookKeys) {
                "وحدة تشير إلى كتاب غير موجود: " + item.bookKey + "/" + item.unitKey
            }
            WorkspaceUnitRef(
                bookKey = item.bookKey,
                unitKey = item.unitKey,
                title = item.title,
                partKey = item.partKey,
                sortOrder = item.sortOrder,
                sourceIndexPath = "",
                proposedPartKey = item.proposedPartKey,
                assignmentStatus = item.assignmentStatus,
                assignmentSource = item.assignmentSource,
                assignmentEvidence = item.assignmentEvidence
            )
        }
        warningsOut.add("تم اكتشاف حزمة Room مع الصور؛ لن يُستخدم index.json في استعادة هذا الأرشيف.")
        return ParsedGradeTree(books = books, lessons = lessons, units = units)
    }

    private suspend fun parseGradeFromDir(
        baseDir: File,
        destRootPath: String,
        gradeKey: String,
        zipNames: List<String>,
        zipNameSet: Set<String>,
        warningsOut: MutableList<String>,
        reviewFindingsOut: MutableList<String>? = null,
        reviewIndexPaths: Set<String> = emptySet()
    ): ParsedGradeTree {
        val hasLegacyIndex = zipNames.any { path ->
            path.substringBefore('/').equals(gradeKey, ignoreCase = true) && CANONICAL_INDEX_REGEX.matches(path)
        }
        if (!hasLegacyIndex && File(baseDir, "full_backup.json").isFile) {
            return parseRoomBackupGradeFromDir(baseDir, destRootPath, gradeKey, zipNameSet, warningsOut)
        }
        val bookIndexPaths = zipNames.filter { path ->
            if (!path.substringBefore('/').equals(gradeKey, ignoreCase = true) ||
                !CANONICAL_INDEX_REGEX.matches(path)
            ) {
                false
            } else {
                val bookRel = path.removeSuffix("/index.json")
                val leaf = bookRel.substringAfterLast('/')
                if (leaf !in setOf("P01", "P02")) {
                    true
                } else {
                    val parentRel = bookRel.substringBeforeLast('/')
                    val parentIdentity = parseCatalogPath(parentRel) as? WorkspacePathContract.ParseResult.Resolved
                    parentIdentity?.value?.partKey != "BOTH" ||
                        zipNameSet.none { it.equals("$parentRel/index.json", ignoreCase = true) }
                }
            }
        }
        val availableIndexSha256 = zipNames
            .filter { it.equals("index.json", ignoreCase = true) || it.endsWith("/index.json", ignoreCase = true) }
            .mapNotNull { relative ->
                val file = File(baseDir, relative)
                val raw = runCatching { readBoundedText(file, MAX_METADATA_JSON_BYTES) }.getOrNull() ?: return@mapNotNull null
                val hash = sha256(raw)
                relative.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT) to hash
            }.toMap()

        val books = mutableListOf<BookRef>()
        val lessons = mutableListOf<LessonRef>()
        val indexRecords = mutableListOf<WorkspaceIndexRef>()
        val unitRefs = mutableListOf<WorkspaceUnitRef>()

        for (indexPath in bookIndexPaths) {
            val bookRel = indexPath.removeSuffix("/index.json")
            val parsedIdentity = parseCatalogPath(bookRel) as? WorkspacePathContract.ParseResult.Resolved
            if (parsedIdentity == null) {
                warningsOut.add("مسار الكتاب غير مطابق للعقد Gxx/YYYY/subject/[component]/part: $bookRel")
                continue
            }
            val pathIdentity = parsedIdentity.value
            val pathLayout = if (pathIdentity.partKey == "BOTH") {
                IndexSourceLayout.MERGED_PARTS_FILE
            } else {
                IndexSourceLayout.SINGLE_PART_FILE
            }
            val identity = runCatching {
                RoomBookIndexProjection.canonicalBookIdentity(
                    gradeKey = pathIdentity.gradeKey,
                    editionKey = pathIdentity.editionKey,
                    subjectKey = pathIdentity.subjectKey,
                    componentKey = pathIdentity.componentKey,
                    sourceLayout = pathLayout,
                    partKey = pathIdentity.partKey
                )
            }.getOrElse {
                warningsOut.add("هوية الكتاب غير صالحة في المسار $bookRel: ${it.message}")
                continue
            }
            val bookKey = identity.bookKey
            val subjectKey = identity.subjectKey
            val componentKey = identity.componentKey
            val editionKey = identity.editionKey
            val bookPartKey = identity.partKey
            val manifestFile = File(baseDir, "$bookRel/book_manifest.json").let { primary ->
                if (primary.exists()) primary else File(baseDir, "$bookRel/manifest.json")
            }
            val manifestObj: JsonObject? = if (manifestFile.isFile) {
                runCatching {
                    json.parseToJsonElement(readBoundedText(manifestFile, MAX_METADATA_JSON_BYTES)).jsonObject
                }.onFailure {
                    warningsOut.add("manifest غير صالح: $bookRel")
                }.getOrNull()
            } else {
                warningsOut.add("manifest غير موجود أو غير صالح: $bookRel")
                null
            }
            val indexFile = File(baseDir, indexPath)
            val indexRaw = runCatching { readBoundedText(indexFile, MAX_METADATA_JSON_BYTES) }.getOrElse {
                warningsOut.add("تعذر قراءة index.json: $bookRel")
                continue
            }
            val indexObj: JsonObject = try {
                json.parseToJsonElement(indexRaw).jsonObject
            } catch (_: Exception) {
                warningsOut.add("index.json غير صالح: $bookRel")
                continue
            }

            val manifestRaw = if (manifestFile.isFile) {
                try {
                    readBoundedText(manifestFile, MAX_METADATA_JSON_BYTES)
                } catch (e: Exception) {
                    warningsOut.add("تعذر قراءة book_manifest.json: $bookRel")
                    continue
                }
            } else null
            val validation = WorkspaceContractValidator.validate(
                indexRaw = indexRaw,
                manifestRaw = manifestRaw,
                expectedGrade = pathIdentity.gradeKey,
                expectedSubject = subjectKey,
                bookRelativePath = bookRel,
                availableRelativePaths = zipNameSet,
                availableIndexSha256 = availableIndexSha256,
                expectedEdition = editionKey
            )
            warningsOut.addAll(validation.warnings)
            if (!validation.isImportableWithReview) {
                warningsOut.addAll(validation.errors.map { "$bookRel: $it" })
                continue
            }
            val normalizedIndexPath = indexPath.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT)
            val manifestIndexMismatch = normalizedIndexPath in reviewIndexPaths
            val bookReviewFindings = validation.reviewRequiredErrors.map { "$bookRel: $it" } +
                if (manifestIndexMismatch) listOf("$bookRel: بصمة SHA-256 في manifest.json لا تطابق ملف index.json.") else emptyList()
            if (bookReviewFindings.isNotEmpty()) {
                reviewFindingsOut?.addAll(bookReviewFindings)
                warningsOut.addAll(bookReviewFindings)
            }

            val fallbackTitle = subjectKey + (if (componentKey != null) " / $componentKey" else "")
            val title = firstNonBlank(
                indexObj.str("displayName"),
                indexObj.str("title"),
                manifestObj?.str("displayName"),
                manifestObj?.str("title"),
                manifestObj?.str("bookTitle"),
                manifestObj?.str("displayTitle"),
                manifestObj?.str("subjectTitle"),
                fallbackTitle
            )

            val parsedLessons = parseLessons(
                index = indexObj,
                manifest = manifestObj,
                grade = gradeKey,
                rootPath = destRootPath,
                bookKey = bookKey,
                bookTitle = title,
                subjectKey = subjectKey,
                componentKey = componentKey,
                bookRel = bookRel,
                zipNameSet = zipNameSet
            )

            val directImageNumbering = indexObj.str("schemaVersion").equals("edu.book_index.v3", ignoreCase = true)
            val missingLessonImages = parsedLessons.filter { lesson ->
                val imagePaths = RoomBookIndexProjection.lessonPageImageRelativePaths(
                    bookRelativePath = bookRel,
                    pdfPageStart = if (directImageNumbering) lesson.printedPageStart else lesson.pdfPageStart,
                    pdfPageEnd = if (directImageNumbering) lesson.printedPageEnd else lesson.pdfPageEnd,
                    directImageNumbering = directImageNumbering
                )
                imagePaths.isEmpty() || imagePaths.any { relative ->
                    zipNameSet.none { it.equals(relative, ignoreCase = true) }
                }
            }
            if (validation.canonicalContract && missingLessonImages.isNotEmpty()) {
                warningsOut.add("$bookRel: صور صفحات بعض الدروس مفقودة أو غير مكتملة؛ تم إيقاف استيراد هذا الكتاب.")
                continue
            }

            val manifestCover = manifestObj?.str("cover")
                ?.trim()
                ?.removePrefix("./")
                ?.takeIf { it.isNotBlank() && runCatching { safePath(it) }.isSuccess }
            val coverRel = buildList {
                if (manifestCover != null) add("$bookRel/$manifestCover")
                add("$bookRel/cover.png")
                add("$bookRel/cover.jpg")
                add("$bookRel/cover.jpeg")
                add("$bookRel/cover.webp")
                add("$bookRel/assets/cover.png")
                add("$bookRel/P01/cover.png")
                add("$gradeKey/$editionKey/$subjectKey/cover.png")
            }.firstOrNull { candidate ->
                zipNameSet.any { it.equals(candidate, ignoreCase = true) }
            }?.let { matchedKey ->
                zipNameSet.first { it.equals(matchedKey, ignoreCase = true) }
            }
            val resolvedCoverPath = coverRel?.let { rel ->
                resolveContainedFile(baseDir, rel)?.takeIf { it.exists() }?.absolutePath
            }

            val bookPdfRel = buildList {
                add("$bookRel/book.pdf")
                add("$bookRel/${subjectKey.lowercase()}.pdf")
                add("$bookRel/P01/book.pdf")
                add("$bookRel/source.pdf")
            }.firstOrNull { candidate ->
                zipNameSet.any { it.equals(candidate, ignoreCase = true) }
            }?.let { matchedKey ->
                zipNameSet.first { it.equals(matchedKey, ignoreCase = true) }
            } ?: zipNames.firstOrNull { path ->
                path.startsWith("$bookRel/", ignoreCase = true) &&
                    path.endsWith(".pdf", ignoreCase = true) &&
                    !path.contains("/units/", ignoreCase = true)
            }
            val resolvedBookPdfPath = bookPdfRel?.let { rel ->
                resolveContainedFile(baseDir, rel)?.takeIf { it.exists() }?.absolutePath
            }

            val destIndexFile = File(destRootPath, indexPath)
            val destManifestRel = if (manifestFile.isFile) {
                runCatching {
                    manifestFile.relativeTo(baseDir).path.replace('\\', '/')
                }.getOrNull()
            } else null
            val destManifestFile = destManifestRel?.let { File(destRootPath, it) }
            val syncTimestamp = System.currentTimeMillis()
            indexRecords.add(
                WorkspaceIndexRef(
                    bookKey = bookKey,
                    indexUriOrPath = destIndexFile.absolutePath,
                    indexRelativePath = indexPath,
                    manifestUriOrPath = destManifestFile?.absolutePath,
                    manifestRelativePath = destManifestRel,
                    indexSha256 = sha256(indexRaw),
                    manifestSha256 = manifestRaw?.let(::sha256),
                    sourceSha256 = manifestObj?.str("sourceSha256")?.takeIf { it.isNotBlank() },
                    indexSchemaVersion = firstNonBlank(indexObj.str("indexVersion"), indexObj.str("schemaVersion")).takeIf { it.isNotBlank() },
                    manifestVersion = manifestObj?.str("manifestVersion")?.takeIf { it.isNotBlank() },
                    lastSyncedAt = syncTimestamp
                )
            )
            (indexObj["units"] as? JsonArray).orEmpty().forEachIndexed { unitOrder, unitElement ->
                val unit = unitElement as? JsonObject ?: return@forEachIndexed
                val uk = WorkspaceContractValidator.sourceUnitKey(unit)
                if (uk.isBlank()) return@forEachIndexed
                val resolvedUnitPart = WorkspaceContractValidator.resolveUnitPartKey(unit, indexObj, manifestObj)
                    .takeIf { it.isNotBlank() }
                unitRefs.add(
                    WorkspaceUnitRef(
                        bookKey = bookKey,
                        unitKey = uk,
                        title = firstNonBlank(unit.str("title"), unit.str("unitTitle"), unit.str("name"), uk),
                        partKey = resolvedUnitPart,
                        sortOrder = unitOrder,
                        sourceIndexPath = destIndexFile.absolutePath,
                        proposedPartKey = unit.str("proposedPartKey").ifBlank { null },
                        assignmentStatus = unit.str("assignmentStatus").ifBlank { "need_review" },
                        assignmentSource = unit.str("assignmentSource").ifBlank { "LEGACY_UNVERIFIED" },
                        assignmentEvidence = unit.str("assignmentEvidence")
                    )
                )
            }

            books.add(
                BookRef(
                    bookKey = bookKey,
                    editionKey = editionKey,
                    title = title,
                    subjectKey = subjectKey,
                    componentKey = componentKey,
                    relativePath = bookRel,
                    lessonsCount = parsedLessons.size,
                    coverPath = resolvedCoverPath,
                    sourcePdfPath = resolvedBookPdfPath,
                    subjectName = BookMetadataMapper.subjectDisplayName(
                        subjectKey,
                        firstNonBlank(indexObj.str("subjectName"), manifestObj?.str("subjectName")).ifBlank { null }
                    ),
                    approvalStatus = if (bookReviewFindings.isNotEmpty()) "NEEDS_REVIEW" else indexObj.str("approvalStatus").ifBlank { "LEGACY_UNVERIFIED" },
                    requiresReview = bookReviewFindings.isNotEmpty() || indexObj.str("requiresReview").equals("true", true),
                    sourceReviewStatus = manifestObj?.str("sourceReviewStatus")?.ifBlank { null },
                    schemaVersion = firstNonBlank(
                        indexObj.str("schemaVersion"),
                        indexObj.str("indexSchemaVersion"),
                        manifestObj?.str("schemaVersion"),
                        "edu.book_index.v2"
                    ),
                    gradeName = firstNonBlank(indexObj.str("gradeName"), manifestObj?.str("gradeName")),
                    sourceLayout = pathLayout.name,
                    sourceLayoutEvidence = firstNonBlank(indexObj.str("sourceLayoutEvidence"), manifestObj?.str("sourceLayoutEvidence")),
                    partKey = bookPartKey,
                    offset = if (indexObj.str("schemaVersion").equals("edu.book_index.v3", ignoreCase = true)) 0
                    else firstNonBlank(indexObj.str("offset"), manifestObj?.str("offset")).toIntOrNull() ?: 1,
                    totalPdfPages = firstNonBlank(indexObj.str("totalPdfPages"), manifestObj?.str("totalPdfPages")).toIntOrNull() ?: 0,
                    sourceFileName = firstNonBlank(manifestObj?.str("sourceFileName"), indexObj.str("sourceFileName")).ifBlank { null },
                    sourceSha256 = firstNonBlank(manifestObj?.str("sourceSha256"), indexObj.str("sourceSha256")).ifBlank { null }
                )
            )
            lessons.addAll(parsedLessons)
        }

        return ParsedGradeTree(
            books = books,
            lessons = lessons,
            indexRecords = indexRecords,
            units = unitRefs
        )
    }

    private fun verifyExportManifest(root: File, reviewIndexPathsOut: MutableSet<String> = mutableSetOf()): List<String> {
        val reviewFindings = mutableListOf<String>()
        val manifestFile = File(root, "manifest.json")
        if (!manifestFile.isFile) return emptyList()
        val manifest = runCatching {
            json.parseToJsonElement(readBoundedText(manifestFile, MAX_METADATA_JSON_BYTES)).jsonObject
        }.getOrElse { throw IllegalArgumentException("manifest.json غير صالح: ${it.message}") }
        val artifacts = manifest["artifacts"] as? JsonArray ?: return emptyList()
        artifacts.forEach { element ->
            val artifact = element as? JsonObject
                ?: throw IllegalArgumentException("عنصر artifacts غير صالح في manifest.json")
            val relative = artifact.str("path")
            val expectedHash = artifact.str("sha256").lowercase()
            val expectedBytes = artifact.str("bytes").toLongOrNull()
            require(relative.isNotBlank() && expectedHash.matches(Regex("^[a-f0-9]{64}$"))) {
                "بيانات بصمة غير صالحة في manifest.json"
            }
            val safeRelative = safePath(relative)
            val file = File(root, safeRelative)
            val canonicalRoot = root.canonicalPath + File.separator
            require(file.canonicalPath.startsWith(canonicalRoot) && file.isFile) {
                "ملف مفقود أو مسار غير آمن في الحزمة: $relative"
            }
            if (expectedBytes != null) {
                require(file.length() == expectedBytes) { "حجم الملف لا يطابق manifest: $relative" }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualHash != expectedHash) {
                if (safeRelative.substringAfterLast('/').equals("index.json", ignoreCase = true)) {
                    reviewIndexPathsOut.add(safeRelative.replace('\\', '/').trimStart('/').lowercase(Locale.ROOT))
                    reviewFindings.add("بصمة SHA-256 لملف الفهرس $relative غير مطابقة؛ سيُستورد بوضع Review بعد موافقتك.")
                } else {
                    throw IllegalArgumentException("فشل التحقق من SHA-256 للملف: $relative")
                }
            }
        }
        return reviewFindings.distinct()
    }

    private fun collectRelativeFiles(root: File): List<String> {
        val base = root.toPath()
        return root.walkTopDown()
            .filter { it.isFile }
            .map { base.relativize(it.toPath()).toString().replace('\\', '/') }
            .toList()
    }

    private fun parseLessons(
        index: JsonObject,
        manifest: JsonObject? = null,
        grade: String,
        rootPath: String,
        bookKey: String,
        bookTitle: String,
        subjectKey: String,
        componentKey: String?,
        bookRel: String,
        zipNameSet: Set<String>
    ): List<LessonRef> {
        val units = (index["units"] as? JsonArray) ?: return emptyList()
        val result = mutableListOf<LessonRef>()
        val cleanBookPrefix = bookRel.trim('/').lowercase(Locale.ROOT).let { if (it.isBlank()) "" else "$it/" }
        val bookEntries = zipNameSet.mapNotNull { rel ->
            val norm = rel.replace('\\', '/').trimStart('/')
            val lower = norm.lowercase(Locale.ROOT)
            if (cleanBookPrefix.isEmpty() || lower.startsWith(cleanBookPrefix)) lower to norm else null
        }.toMap()

        units.forEachIndexed { ui, unitElem ->
            val u = unitElem as? JsonObject ?: return@forEachIndexed
            val unitFolderKey = WorkspaceContractValidator.sourceUnitFolderKey(u)
            val uk = WorkspaceContractValidator.sourceUnitKey(u)
            require(uk.isNotBlank() && unitFolderKey.isNotBlank()) {
                "الوحدة رقم ${ui + 1} لا تحتوي مفتاحاً ثابتاً أو unitNumber صالحاً."
            }
            val ut = firstNonBlank(
                u.str("title"),
                u.str("unitTitle"),
                u.str("name"),
                uk
            )
            val unitPart = WorkspaceContractValidator.resolveUnitPartKey(u, index, manifest)

            val unitLessons = (u["lessons"] as? JsonArray) ?: return@forEachIndexed
            unitLessons.forEachIndexed { li, lessonElem ->
                val l = lessonElem as? JsonObject ?: return@forEachIndexed
                val lk = WorkspaceContractValidator.sourceLessonKey(l)
                require(lk.isNotBlank()) {
                    "درس رقم ${li + 1} في الوحدة $uk لا يحتوي مفتاحاً ثابتاً أو lessonNumber صالحاً."
                }
                val lt = firstNonBlank(
                    l.str("title"),
                    l.str("lessonTitle"),
                    l.str("name"),
                    lk
                )
                val directImageNumbering = index.str("schemaVersion").equals("edu.book_index.v3", ignoreCase = true)
                val printedStartPage = l.str("printedPageStart")
                val printedEndPage = l.str("printedPageEnd")
                val startPage = if (directImageNumbering) printedStartPage else firstNonBlank(
                    l.str("pdfPageStart"),
                    l.str("pdfPage"),
                    l.str("pageStart"),
                    l.str("startPage")
                )
                val endPage = if (directImageNumbering) printedEndPage else firstNonBlank(
                    l.str("pdfPageEnd"),
                    l.str("pdfPage"),
                    l.str("pageEnd"),
                    l.str("endPage")
                )
                val printedPageRange = if (printedStartPage.isNotBlank() && printedEndPage.isNotBlank()) {
                    "$printedStartPage–$printedEndPage"
                } else null
                val p = firstNonBlank(l.str("partKey"), l.str("part"), unitPart).uppercase(Locale.ROOT)
                val lessonNumStr = (l.str("lessonNumber").toIntOrNull() ?: lessonNumber(lk)).let { num ->
                    if (num >= 0) num.toString().padStart(2, '0') else "-1"
                }


                val htmlCandidates = buildList {
                    if (p == "P01" || p == "P02") {
                        add("$bookRel/$p/units/$unitFolderKey/lesson_$lessonNumStr/index.html")
                        add("$bookRel/$p/units/$unitFolderKey/lesson_$lessonNumStr.html")
                    }
                    add("$bookRel/interactive/$unitFolderKey/$lk/index.html")
                    add("$bookRel/units/$unitFolderKey/$lk/index.html")
                    add("$bookRel/units/$unitFolderKey/lesson_$lessonNumStr.html")
                }
                val matchedHtmlRel = htmlCandidates.firstOrNull { it in zipNameSet }
                val pageRange = if (startPage.isNotBlank() && endPage.isNotBlank()) {
                    "$startPage–$endPage"
                } else null

                result.add(
                    LessonRef(
                        grade = grade,
                        rootPath = rootPath,
                        bookKey = bookKey,
                        bookTitle = bookTitle,
                        subjectKey = subjectKey,
                        componentKey = componentKey,
                        unitKey = uk,
                        unitTitle = ut,
                        lessonKey = lk,
                        title = lt,
                        partKey = p.ifBlank { null },
                        pageRange = pageRange,
                        interactivePath = matchedHtmlRel?.let { File(rootPath, it).absolutePath },
                        printedPageRange = printedPageRange,
                        printedPageStart = printedStartPage.toIntOrNull(),
                        printedPageEnd = printedEndPage.toIntOrNull(),
                        pdfPageStart = startPage.toIntOrNull().takeUnless { directImageNumbering },
                        pdfPageEnd = endPage.toIntOrNull().takeUnless { directImageNumbering },
                        sortOrder = l.str("sortOrder").toIntOrNull() ?: li
                    )
                )
            }
        }
        return result
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun isReadablePdf(path: String): Boolean {
        val file = File(path)
        if (!file.isFile || file.length() < 8L) return false
        val hasPdfHeader = runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(5)
                val read = input.read(header)
                read >= 5 && String(header, Charsets.US_ASCII) == "%PDF-"
            }
        }.getOrDefault(false)
        if (!hasPdfHeader) return false
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return true
        }
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer -> renderer.pageCount > 0 }
            }
        }.getOrDefault(false)
    }

    private fun queryFileSize(uri: Uri): Long? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                } else null
            }
        }.getOrNull()
    }

    private fun safePath(rawPath: String): String {
        val normalized = rawPath.replace('\\', '/')
        val hasUnsafeSegment = normalized.split('/').any { it == ".." || it == "." }
        if (normalized.startsWith("/") ||
            DRIVE_PREFIX_REGEX.containsMatchIn(normalized) ||
            hasUnsafeSegment ||
            normalized.contains('\u0000') ||
            normalized.length > 420
        ) {
            throw IllegalArgumentException("ZIP يحتوي مساراً غير آمن: $rawPath")
        }
        return normalized
    }

    private fun lessonNumber(key: String): Int {
        val match = TRAILING_NUMBER_REGEX.find(key) ?: return -1
        return match.groupValues[1].toIntOrNull() ?: -1
    }

    private fun JsonObject.str(key: String): String {
        val elem: JsonElement = this[key] ?: return ""
        return (elem as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    }

    private fun firstNonBlank(vararg values: String?): String {
        for (v in values) {
            if (!v.isNullOrBlank()) return v
        }
        return ""
    }

    private class CountingInputStream(
        private val delegate: InputStream,
        private val maxBytes: Long
    ) : InputStream() {
        private var total = 0L

        override fun read(): Int {
            val b = delegate.read()
            if (b != -1) addAndCheck(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) addAndCheck(count.toLong())
            return count
        }

        private fun addAndCheck(delta: Long) {
            total += delta
            if (total > maxBytes) {
                throw IllegalArgumentException("حجم ZIP أكبر من الحد التجريبي (120 MB)")
            }
        }
    }

    private fun requireContainedStagingDir(rawPath: String): File {
        val rootCanonical = workspacesRoot.apply { mkdirs() }.canonicalPath + File.separator
        val candidate = File(rawPath)
        val candidateCanonical = candidate.canonicalPath
        require(candidateCanonical.startsWith(rootCanonical) && candidate.name.startsWith(".tmp-")) {
            "مسار المعاينة المؤقتة خارج مساحة العمل المسموح بها."
        }
        return candidate
    }

    private fun resolveContainedFile(baseDir: File, relativePath: String): File? {
        if (runCatching { safePath(relativePath) }.isFailure) return null
        val baseCanonical = runCatching { baseDir.canonicalPath + File.separator }.getOrNull() ?: return null
        val candidate = File(baseDir, relativePath)
        val candidateCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return candidate.takeIf { candidateCanonical.startsWith(baseCanonical) }
    }

    private fun readBoundedText(file: File, maxBytes: Long): String {
        val length = file.length()
        require(length <= maxBytes) {
            "حجم ملف البيانات ${file.name} يتجاوز الحد المسموح به."
        }
        return file.readText(Charsets.UTF_8)
    }

    companion object {
        const val MAX_ZIP_BYTES = 120L * 1024L * 1024L
        const val MAX_EXPANDED_BYTES = 350L * 1024L * 1024L
        const val MAX_FILES = 6000
        const val MAX_METADATA_JSON_BYTES = 5L * 1024L * 1024L
        const val MAX_BACKUP_JSON_BYTES = 25L * 1024L * 1024L

        private val DRIVE_PREFIX_REGEX = Regex("^[A-Za-z]:")
        private val TRAILING_NUMBER_REGEX = Regex("(\\d+)$")
        private val GRADE_ROOT_REGEX = Regex("^(G\\d{2})/")
        private val CANONICAL_INDEX_REGEX = Regex(
            "^G\\d{2}/[0-9٠-٩۰-۹]{4}/[^/]+/(?:[^/]+/)?(?:BOTH/(?:P01|P02)|P01|P02|BOTH)/index\\.json$",
            RegexOption.IGNORE_CASE
        )
        private val PART_INDEX_REGEX = Regex(
            "^G\\d{2}/[0-9٠-٩۰-۹]{4}/.+/(?:P01|P02|BOTH)/index\\.json$",
            RegexOption.IGNORE_CASE
        )
    }
}
