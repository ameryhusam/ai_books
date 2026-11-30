package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.model.PdfBookInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import java.security.MessageDigest

class PdfBookSplitter(private val context: Context) {

    private val json = Json { prettyPrint = true }

    private val booksStorageDir: File
        get() = File(context.filesDir, "edumini/source_books")

    private val workspacesRoot: File
        get() = File(context.filesDir, "edumini/workspaces")

    suspend fun ingestBookPdf(uri: Uri): PdfBookInfo = withContext(Dispatchers.IO) {
        val fileName = queryFileName(uri) ?: "book_${System.currentTimeMillis()}.pdf"
        val dir = booksStorageDir.apply { mkdirs() }
        val storedFile = File(dir, "book_${System.currentTimeMillis()}.pdf")

        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("تعذر فتح ملف PDF المختار")

        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L
        stream.use { input ->
            FileOutputStream(storedFile).use { out ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > MAX_BOOK_PDF_BYTES) {
                        storedFile.delete()
                        throw IllegalArgumentException("حجم الكتاب يتجاوز الحد الأقصى (150 MB)")
                    }
                    digest.update(buf, 0, read)
                    out.write(buf, 0, read)
                }
            }
        }

        val pageCount = countPages(storedFile)
        if (pageCount <= 0) {
            storedFile.delete()
            throw IllegalArgumentException("ملف PDF لا يحتوي صفحات صالحة")
        }

        val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
        PdfBookInfo(
            fileName = fileName,
            storedPdfPath = storedFile.absolutePath,
            totalPages = pageCount,
            sha256 = shaHex
        )
    }

    /**
     * Removes only the app-owned temporary staging copy after the source has been consumed.
     * The selected external PDF is never deleted.
     */
    fun discardIngestedBookPdf(pdfInfo: PdfBookInfo) {
        runCatching {
            val root = booksStorageDir.canonicalFile
            val candidate = File(pdfInfo.storedPdfPath).canonicalFile
            if (candidate.path.startsWith(root.path + File.separator)) {
                candidate.delete()
            }
        }
    }

    /**
     * Staging & atomic directory helpers for approved database-driven book slicing.
     */

    data class ApprovedBookSplitResult(
        val updatedBook: com.example.data.local.BookEntity,
        val updatedLessons: List<com.example.data.local.LessonEntity>,
        val filesCount: Int,
        val warnings: List<String>
    )

    fun managedWorkspacePath(workspaceId: String): File =
        File(workspacesRoot, workspaceId)

    fun managedWorkspaceDir(workspaceId: String): File =
        File(workspacesRoot.apply { mkdirs() }, workspaceId).apply { mkdirs() }

    fun createStagingWorkspaceDir(workspaceId: String): File {
        val stagingRoot = File(context.filesDir, "edumini/staging").apply { mkdirs() }
        val uniqueName = "${workspaceId}_${java.util.UUID.randomUUID().toString().take(8)}"
        return File(stagingRoot, uniqueName).apply { mkdirs() }
    }

    fun renderBookCoverPng(sourcePdf: File, outCoverFile: File): Boolean {
        outCoverFile.parentFile?.mkdirs()
        return renderCoverPng(sourcePdf, outCoverFile)
    }

    private fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Stage 5: Slices an approved, Room-persisted or pre-commit staged book into per-part unit/lesson PDFs,
     * extracted `.txt` files, and `.extraction.json` metadata.
     * Supports both `SINGLE_PART_FILE` and `MERGED_PARTS_FILE` (P01 + P02 in one source PDF).
     * Lesson page ranges are read directly from Room/staging entities (`pdfPageStart..pdfPageEnd`) without re-applying offset.
     */
    suspend fun splitApprovedBookFromDatabase(
        workspace: com.example.data.local.WorkspaceEntity,
        book: com.example.data.local.BookEntity,
        units: List<com.example.data.local.WorkspaceUnitEntity>,
        lessons: List<com.example.data.local.LessonEntity>,
        pdfInfo: PdfBookInfo,
        destDir: File,
        finalRootDir: File = destDir,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): ApprovedBookSplitResult = withContext(Dispatchers.IO) {
        require(book.approvalStatus.equals("APPROVED", ignoreCase = true) && !book.requiresReview) {
            "لا يمكن تقطيع كتاب غير معتمد في قاعدة البيانات (${book.bookKey})."
        }
        val layout = runCatching { IndexSourceLayout.valueOf(book.sourceLayout) }
            .getOrDefault(IndexSourceLayout.UNKNOWN)
        require(layout == IndexSourceLayout.SINGLE_PART_FILE || layout == IndexSourceLayout.MERGED_PARTS_FILE) {
            "بنية مصدر الكتاب غير محددة للتقطيع: ${book.sourceLayout}"
        }
        val sourcePdf = File(pdfInfo.storedPdfPath)
        require(sourcePdf.isFile) { "ملف PDF الأصلي غير موجود" }

        onProgress("التحقق من بصمة SHA-256 وملف PDF وصفحاته", 58)
        val expectedPdfSha = pdfInfo.sha256.trim().lowercase(java.util.Locale.ROOT)
        require(expectedPdfSha.matches(Regex("^[a-f0-9]{64}$"))) {
            "بصمة SHA-256 لملف PDF المرفق غير صالحة."
        }
        val expectedBookSha = book.sourceSha256?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (expectedBookSha.isNotBlank()) {
            require(expectedBookSha == expectedPdfSha) {
                "تعارض بصمة SHA-256 بين سجل الكتاب ($expectedBookSha) وملف PDF المرحلي ($expectedPdfSha)."
            }
        }
        val actualPdfSha = computeSha256Hex(sourcePdf)
        require(actualPdfSha == expectedPdfSha) {
            "تغيرت بصمة SHA-256 لملف PDF المصدر أو تلف الملف قبل التقطيع (المتوقع $expectedPdfSha، الفعلي $actualPdfSha)."
        }

        PDFBoxResourceLoader.init(context.applicationContext)
        val actualPageCount = runCatching {
            PDDocument.load(sourcePdf, MemoryUsageSetting.setupTempFileOnly()).use { it.numberOfPages }
        }.getOrElse { error ->
            throw IllegalArgumentException("ملف PDF غير صالح أو غير قابل للقراءة: ${error.message ?: "خطأ غير معروف"}", error)
        }
        require(actualPageCount > 0) { "ملف PDF لا يحتوي صفحات" }
        require(actualPageCount == pdfInfo.totalPages) {
            "عدد صفحات PDF لا يطابق بيانات الملف: المتوقع ${pdfInfo.totalPages}، الفعلي $actualPageCount"
        }

        val identity = RoomBookIndexProjection.canonicalBookIdentity(
            gradeKey = workspace.gradeKey,
            editionKey = book.editionKey,
            subjectKey = book.subjectKey,
            componentKey = book.componentKey,
            sourceLayout = layout,
            partKey = book.partKey
        )
        val roomBookRelativePath = requireNotNull(
            WorkspacePathContract.normalizeRelativePath(book.relativePath)
        ) { "مسار الكتاب النسبي المخزن في Room غير صالح: ${book.relativePath}" }
        require(roomBookRelativePath == identity.canonicalBookRel) {
            "مسار الكتاب في Room لا يطابق الهوية المعتمدة: $roomBookRelativePath != ${identity.canonicalBookRel}"
        }
        val bookRootDir = File(destDir, roomBookRelativePath).apply { mkdirs() }
        val finalBookRootDir = File(finalRootDir, roomBookRelativePath)

        val imagesRelativeDir = RoomBookIndexProjection.coverImageRelativePath(book).substringBeforeLast('/')
        val imagesDir = File(destDir, imagesRelativeDir).apply { mkdirs() }
        val (existingCover, generatedPageImagesCount) =
            renderBookImages(sourcePdf, imagesDir, actualPageCount)

        val unitSortByKey = units.sortedBy { it.sortOrder }
            .mapIndexed { index, unit -> unit.unitKey to index }
            .toMap()
        val unitPartByKey = units.associate { it.unitKey to (it.partKey ?: "") }
        val warnings = mutableListOf<String>()
        val updatedLessons = mutableListOf<com.example.data.local.LessonEntity>()
        var generatedFilesCount = generatedPageImagesCount + if (existingCover != null) 1 else 0

        val sortedLessons = lessons.sortedWith(
            compareBy<com.example.data.local.LessonEntity> { unitSortByKey[it.unitKey] ?: Int.MAX_VALUE }
                .thenBy { it.sortOrder }
                .thenBy { it.rowId }
        )
        require(sortedLessons.isNotEmpty()) { "لا توجد دروس معتمدة للكتاب ${book.title}" }

        onProgress("تقطيع صفحات الدروس واستخراج النصوص", 64)
        val seenOutputPaths = HashSet<String>()
        PDDocument.load(sourcePdf, MemoryUsageSetting.setupTempFileOnly()).use { sourceDocument ->
            val total = sortedLessons.size.coerceAtLeast(1)
            sortedLessons.forEachIndexed { idx, lesson ->
                val startPage = lesson.pdfPageStart
                val endPage = lesson.pdfPageEnd
                require(startPage != null && endPage != null && startPage >= 1 && endPage >= startPage && endPage <= sourceDocument.numberOfPages) {
                    "نطاق صفحات PDF غير صالح للدرس ${lesson.title}: ${startPage ?: 0}–${endPage ?: 0} (إجمالي ${sourceDocument.numberOfPages})"
                }
                val resolvedPart = (lesson.partKey?.takeIf { it in setOf("P01", "P02") }
                    ?: unitPartByKey[lesson.unitKey]?.takeIf { it in setOf("P01", "P02") }
                    ?: book.partKey?.takeIf { it in setOf("P01", "P02") }
                    ?: throw IllegalStateException("تعذر تحديد الجزء (P01/P02) للدرس ${lesson.title}"))
                    .uppercase()
                if (layout == IndexSourceLayout.SINGLE_PART_FILE) {
                    require(resolvedPart == book.partKey?.uppercase()) {
                        "الجزء $resolvedPart للدرس ${lesson.title} لا يطابق جزء الكتاب المستقل ${book.partKey}"
                    }
                }

                val unitOrder = unitSortByKey[lesson.unitKey] ?: 0
                val unitFolder = RoomBookIndexProjection.unitFolderKey(lesson.unitKey, unitOrder)
                val lessonNum = RoomBookIndexProjection.extractTrailingNumber(lesson.lessonKey, lesson.sortOrder + 1)
                val partPrefix = if (book.partKey.equals("BOTH", ignoreCase = true)) "$resolvedPart/" else ""
                val baseRel = "${partPrefix}units/$unitFolder/lesson_${lessonNum.toString().padStart(2, '0')}"
                if (!seenOutputPaths.add(baseRel)) {
                    throw IllegalStateException(
                        "تعارض مسار التقطيع '$baseRel.pdf' بين أكثر من درس في نفس الوحدة (${lesson.title})."
                    )
                }
                val outPdf = File(bookRootDir, "$baseRel.pdf")
                val outText = File(bookRootDir, "$baseRel.txt")
                val outMeta = File(bookRootDir, "$baseRel.extraction.json")
                outPdf.parentFile?.mkdirs()

                val pct = 64 + ((idx + 1) * 28 / total)
                onProgress("تقطيع ${lesson.title} (${idx + 1}/$total)", pct.coerceAtMost(92))

                PDDocument().use { lessonDocument ->
                    for (pageNumber in startPage..endPage) {
                        val sourcePage = sourceDocument.getPage(pageNumber - 1)
                        val importedPage = lessonDocument.importPage(sourcePage)
                        sourcePage.resources?.let { resources -> importedPage.setResources(resources) }
                    }
                    lessonDocument.save(outPdf)
                }

                val expectedSlicePages = endPage - startPage + 1
                check(outPdf.isFile && outPdf.length() > 0L) {
                    "فشل حفظ ملف PDF المقطع للدرس ${lesson.title}: ${outPdf.name}"
                }
                val actualSlicePages = runCatching {
                    PDDocument.load(outPdf, MemoryUsageSetting.setupTempFileOnly()).use { savedDoc ->
                        savedDoc.numberOfPages
                    }
                }.getOrElse { err ->
                    throw IllegalStateException(
                        "ملف PDF الناتج للدرس ${lesson.title} غير قابل للقراءة بعد الحفظ: ${err.message ?: "خطأ غير معروف"}",
                        err
                    )
                }
                check(actualSlicePages == expectedSlicePages) {
                    "عدد صفحات شريحة الدرس ${lesson.title} لا يطابق النطاق المعتمد (المتوقع $expectedSlicePages، الفعلي $actualSlicePages)"
                }

                val extracted = runCatching {
                    PdfTextExtractor(context).extract(
                        pdfFile = sourcePdf,
                        startPage = startPage,
                        endPage = endPage
                    )
                }.getOrElse { err ->
                    PdfTextExtractionResult(
                        text = "",
                        method = "error",
                        ocrPages = 0,
                        warning = "تعذر استخراج النص: ${err.message ?: "خطأ غير معروف"}"
                    )
                }
                outText.writeText(extracted.text, Charsets.UTF_8)
                val extractionMeta = buildJsonObject {
                    put("method", extracted.method)
                    put("ocrPages", extracted.ocrPages)
                    put("warning", extracted.warning ?: "")
                    put("pdfPageStart", startPage)
                    put("pdfPageEnd", endPage)
                    if (lesson.printedPageStart != null) put("printedPageStart", lesson.printedPageStart)
                    if (lesson.printedPageEnd != null) put("printedPageEnd", lesson.printedPageEnd)
                    put("partKey", resolvedPart)
                }
                outMeta.writeText(json.encodeToString(extractionMeta), Charsets.UTF_8)
                check(outText.isFile && outMeta.isFile) {
                    "فشل كتابة ملفات النص أو البيانات الوصفية للدرس ${lesson.title}"
                }

                if (extracted.warning != null) warnings.add("${lesson.title}: ${extracted.warning}")
                if (extracted.text.isBlank()) warnings.add("${lesson.title}: لم يتم استخراج نص؛ راجع صفحات PDF يدوياً.")

                generatedFilesCount += listOf(outPdf, outText, outMeta).count { it.isFile }
                val finalPdfFile = File(finalBookRootDir, "$baseRel.pdf")
                val finalTextFile = File(finalBookRootDir, "$baseRel.txt")
                updatedLessons.add(
                    lesson.copy(
                        rootPath = finalRootDir.absolutePath,
                        partKey = resolvedPart,
                        pageRange = "$startPage–$endPage",
                        pdfPath = finalPdfFile.absolutePath,
                        sourceTextPath = finalTextFile.absolutePath
                    )
                )
            }
        }

        val finalCoverPath = if (existingCover != null) {
            File(finalRootDir, RoomBookIndexProjection.coverImageRelativePath(book)).absolutePath
        } else {
            book.coverPath
        }
        val updatedBook = book.copy(
            lessonsCount = updatedLessons.size,
            coverPath = finalCoverPath,
            sourcePdfPath = null
        )
        ApprovedBookSplitResult(
            updatedBook = updatedBook,
            updatedLessons = updatedLessons,
            filesCount = generatedFilesCount,
            warnings = warnings.distinct()
        )
    }


    /**
     * Materializes the source PDF as page images under the Room-derived canonical book path.
     * PDF page 1 is the optional cover; PDF page 2 is always images/1.png.
     * Missing cover output never shifts the numbered page sequence.
     */
    private fun renderBookImages(
        sourcePdf: File,
        imagesDir: File,
        totalPdfPages: Int
    ): Pair<File?, Int> {
        imagesDir.mkdirs()
        imagesDir.listFiles()
            ?.filter { it.isFile && it.name.matches(Regex("\\d+\\.png")) }
            ?.forEach { file ->
                check(file.delete()) { "تعذر استبدال صورة Workspace القديمة: ${file.name}" }
            }

        val numbering = PdfImageNumbering()
        val coverFile = File(imagesDir, "cover.png")
        var cover: File? = null
        var generatedCount = 0

        ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                require(renderer.pageCount == totalPdfPages) {
                    "عدد صفحات PDF تغير أثناء إنشاء صور الكتاب"
                }

                if (coverFile.isFile && coverFile.length() > 0L) {
                    cover = coverFile
                    generatedCount++
                } else if (renderer.pageCount >= 1 && renderRendererPage(renderer, 1, coverFile, 640)) {
                    cover = coverFile
                    generatedCount++
                } else {
                    coverFile.delete()
                }

                numbering.numberedPdfPages(totalPdfPages).forEach { pdfPage ->
                    val imageNumber = requireNotNull(numbering.imageSequenceForPdfPage(pdfPage))
                    val imageFile = File(imagesDir, "$imageNumber.png")
                    check(renderRendererPage(renderer, pdfPage, imageFile, 1600)) {
                        "فشل إنشاء صورة صفحة PDF رقم $pdfPage: ${imageFile.name}"
                    }
                    generatedCount++
                }
            }
        }
        return cover to generatedCount
    }

    private fun renderRendererPage(
        renderer: PdfRenderer,
        pdfPageNumber: Int,
        outputFile: File,
        targetWidthPx: Int
    ): Boolean = runCatching {
        require(pdfPageNumber in 1..renderer.pageCount)
        outputFile.parentFile?.mkdirs()
        renderer.openPage(pdfPageNumber - 1).use { page ->
            val scale = (targetWidthPx.toFloat() / page.width.coerceAtLeast(1))
                .coerceIn(0.5f, 2.5f)
            val width = (page.width * scale).toInt().coerceAtLeast(1)
            val height = (page.height * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                FileOutputStream(outputFile).use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        "تعذر ضغط صورة الصفحة إلى PNG"
                    }
                    stream.flush()
                }
            } finally {
                bitmap.recycle()
            }
        }
        outputFile.isFile && outputFile.length() > 0L
    }.getOrDefault(false)

    private fun renderCoverPng(sourcePdf: File, outCoverFile: File): Boolean {
        return runCatching {
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return false
                    renderer.openPage(0).use { page ->
                        val scale = (640f / page.width.coerceAtLeast(1)).coerceIn(0.6f, 1.8f)
                        val w = (page.width * scale).toInt().coerceAtLeast(240)
                        val h = (page.height * scale).toInt().coerceAtLeast(320)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        try {
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            FileOutputStream(outCoverFile).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 92, fos)
                            }
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
            outCoverFile.exists() && outCoverFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun countPages(pdfFile: File): Int {
        val androidRendererCount = runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }.getOrDefault(0)
        if (androidRendererCount > 0) return androidRendererCount
        return runCatching {
            PDFBoxResourceLoader.init(context.applicationContext)
            PDDocument.load(pdfFile, MemoryUsageSetting.setupTempFileOnly()).use { it.numberOfPages }
        }.getOrDefault(0)
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }



    companion object {
        const val MAX_BOOK_PDF_BYTES = 150L * 1024L * 1024L
    }
}
