package com.example.data.workspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.EduMiniDatabase
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.model.PdfBookInfo
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookConversionResilienceTest {

    private fun createPdf(file: File, pageCount: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        file.parentFile?.mkdirs()
        PDDocument().use { document ->
            repeat(pageCount) { index ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(48f, 740f)
                    stream.showText("Page ${index + 1}")
                    stream.endText()
                }
            }
            document.save(file)
        }
    }

    private fun buildRepository(context: Context, db: EduMiniDatabase): EduMiniRepository =
        EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context, db.curriculumCatalogDao()),
            aiGenerationService = AiGenerationService(context),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            directWorkspaceBinder = DirectWorkspaceBinder(context, db.curriculumCatalogDao()),
            curriculumCatalogDao = db.curriculumCatalogDao(),
            appContext = context,
            roomDatabase = db
        )

    private fun sampleDraft(pdfInfo: PdfBookInfo): BookIndexIntakeDraft = BookIndexIntakeDraft(
        sourceFileName = pdfInfo.fileName,
        sourceSha256 = pdfInfo.sha256,
        totalPdfPages = pdfInfo.totalPages,
        bookTitle = "اللغة العربية",
        gradeKey = "G04",
        gradeName = "الصف الرابع الأساسي",
        subjectKey = "ARAB",
        subjectName = "اللغة العربية",
        editionKey = "2026",
        sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
        sourceLayoutEvidence = "مذكور في صفحة الغلاف أنه الجزء الثاني",
        partKey = "P02",
        offset = 1
    )

    @Test
    fun rendersMultiBatch25PagePdfAndReportsPerPageProgress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = File(context.cacheDir, "batch_25_${System.nanoTime()}.pdf")
        val output = File(context.cacheDir, "batch_out_${System.nanoTime()}")
        try {
            createPdf(source, pageCount = 25)
            val completedEvents = mutableListOf<Int>()
            val result = PdfBoxBookImageRenderer.renderAllPages(
                context = context,
                pdfFile = source,
                outputDir = output,
                expectedPdfPages = 25,
                profile = PdfImageRenderProfile.ECONOMY,
                batchSize = 8,
                onProgress = { progress -> completedEvents += progress.completedPages }
            )
            assertEquals(25, result.totalPdfPages)
            assertEquals(24, result.pageImageCount)
            assertEquals(0, result.resumedPagesCount)
            assertTrue(25 in completedEvents)
            assertTrue(1 in completedEvents)
            PdfBoxBookImageRenderer.validateRenderedArchive(output, totalPdfPages = 25)
        } finally {
            source.delete()
            output.deleteRecursively()
        }
    }

    @Test
    fun partialFailureAtPage19PreservesValidStagedImagesAndResumesRemainingPages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempPdf = File(context.cacheDir, "arabic_part2_4th_${System.nanoTime()}.pdf")
        var registeredRoot: File? = null
        try {
            createPdf(tempPdf, pageCount = 22)
            val repo = buildRepository(context, db)
            val splitter = PdfBookSplitter(context)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempPdf))
            val draft = sampleDraft(pdfInfo)
            val identity = RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = draft.gradeKey,
                editionKey = draft.editionKey,
                subjectKey = draft.subjectKey,
                componentKey = draft.componentKey,
                sourceLayout = draft.sourceLayout,
                partKey = draft.partKey
            )

            // 1. Simulate the exact crash at page 19 (0-based index 18)
            val firstAttempt = runCatching {
                repo.registerBookImagesOnly(
                    draft = draft,
                    pdfInfo = pdfInfo,
                    renderProfile = PdfImageRenderProfile.ECONOMY,
                    pageBitmapRendererOverride = { _, pageIndex, _ ->
                        if (pageIndex == 18) {
                            throw IndexOutOfBoundsException("Index 18 out of bounds for length 18")
                        }
                        Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).apply {
                            Canvas(this).drawColor(Color.WHITE)
                        }
                    }
                )
            }

            val failure = firstAttempt.exceptionOrNull() as? PdfPageConversionException
            assertNotNull("Expected PdfPageConversionException on page 19 failure", failure)
            assertEquals(PdfConversionFailureKind.PARTIAL_CONVERSION, failure!!.failureKind)
            assertEquals(19, failure.failedPdfPage)
            assertEquals(18, failure.completedPages)
            assertEquals(22, failure.totalPages)

            // Resumable checkpoint has the 18 valid images preserved
            val resumable = repo.inspectResumableBookRegistration(
                pdfInfo = pdfInfo,
                bookKey = identity.bookKey,
                renderProfile = PdfImageRenderProfile.ECONOMY
            )
            assertNotNull(resumable)
            assertEquals(18, resumable!!.validImagesCount)
            assertEquals(22, resumable.totalPages)
            assertEquals(19, resumable.lastFailedPdfPage)

            // Room has NOT committed any workspace or book yet
            assertTrue(db.eduMiniDao().observeAllWorkspaces().first().isEmpty())

            // 2. Resume conversion: pages 1..18 must NOT be re-rendered; only 19..22 are rendered.
            val renderedPageIndicesOnResume = mutableListOf<Int>()
            val workspace = repo.registerBookImagesOnly(
                draft = draft,
                pdfInfo = pdfInfo,
                renderProfile = PdfImageRenderProfile.ECONOMY,
                pageBitmapRendererOverride = { _, pageIndex, _ ->
                    renderedPageIndicesOnResume += pageIndex
                    Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).apply {
                        Canvas(this).drawColor(Color.WHITE)
                    }
                }
            )
            registeredRoot = File(workspace.rootPath)
            assertEquals(listOf(18, 19, 20, 21), renderedPageIndicesOnResume)

            val savedBook = db.eduMiniDao().getBooksForWorkspaceSnapshot(workspace.workspaceId).firstOrNull {
                it.bookKey == identity.bookKey
            }
            assertNotNull(savedBook)
            val bookDir = File(workspace.rootPath, savedBook!!.relativePath)
            PdfBoxBookImageRenderer.validateRenderedArchive(bookDir, totalPdfPages = 22)

            // Resumable checkpoint and staging PDF are cleaned up only after Room commit
            assertNull(
                repo.inspectResumableBookRegistration(
                    pdfInfo = pdfInfo,
                    bookKey = identity.bookKey,
                    renderProfile = PdfImageRenderProfile.ECONOMY
                )
            )
            assertFalse(File(pdfInfo.storedPdfPath).exists())
        } finally {
            registeredRoot?.deleteRecursively()
            tempPdf.delete()
            db.close()
        }
    }

    @Test
    fun changingRenderProfileInvalidatesIncompatibleStagedCheckpoint() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempPdf = File(context.cacheDir, "profile_switch_${System.nanoTime()}.pdf")
        var registeredRoot: File? = null
        try {
            createPdf(tempPdf, pageCount = 6)
            val repo = buildRepository(context, db)
            val pdfInfo = PdfBookSplitter(context).ingestBookPdf(Uri.fromFile(tempPdf))
            val draft = sampleDraft(pdfInfo)
            val identity = RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = draft.gradeKey,
                editionKey = draft.editionKey,
                subjectKey = draft.subjectKey,
                componentKey = draft.componentKey,
                sourceLayout = draft.sourceLayout,
                partKey = draft.partKey
            )

            runCatching {
                repo.registerBookImagesOnly(
                    draft = draft,
                    pdfInfo = pdfInfo,
                    renderProfile = PdfImageRenderProfile.HIGH,
                    pageBitmapRendererOverride = { _, pageIndex, _ ->
                        if (pageIndex == 4) throw IllegalStateException("stop at page 5")
                        Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)
                    }
                )
            }
            assertNotNull(
                repo.inspectResumableBookRegistration(pdfInfo, identity.bookKey, PdfImageRenderProfile.HIGH)
            )
            assertNull(
                repo.inspectResumableBookRegistration(pdfInfo, identity.bookKey, PdfImageRenderProfile.ECONOMY)
            )

            val renderedOnEconomy = mutableListOf<Int>()
            val workspace = repo.registerBookImagesOnly(
                draft = draft,
                pdfInfo = pdfInfo,
                renderProfile = PdfImageRenderProfile.ECONOMY,
                pageBitmapRendererOverride = { _, pageIndex, _ ->
                    renderedOnEconomy += pageIndex
                    Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)
                }
            )
            registeredRoot = File(workspace.rootPath)
            assertEquals(listOf(0, 1, 2, 3, 4, 5), renderedOnEconomy)
        } finally {
            registeredRoot?.deleteRecursively()
            tempPdf.delete()
            db.close()
        }
    }

    @Test
    fun suggestFromFileNameAndConflictDetectionHandleArabicBookFilenames() {
        val suggestion = BookIndexDraftEditor.suggestFromFileName("arabic_part2_4th.pdf")
        assertNotNull(suggestion)
        assertEquals("G04", suggestion!!.gradeKey)
        assertEquals("ARAB", suggestion.subjectKey)
        assertEquals("P02", suggestion.partKey)
        assertEquals(IndexSourceLayout.SINGLE_PART_FILE, suggestion.sourceLayout)

        val conflictingDraft = BookIndexIntakeDraft(
            sourceFileName = "arabic_part2_4th.pdf",
            sourceSha256 = "a".repeat(64),
            totalPdfPages = 122,
            bookTitle = "اللغة العربية",
            gradeKey = "G04",
            gradeName = "الصف الرابع الأساسي",
            subjectKey = "ARAB",
            subjectName = "اللغة العربية",
            editionKey = "2026",
            sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
            partKey = "P02",
            sourceLayoutEvidence = "الجزء الأول"
        )
        val conflicts = BookIndexDraftEditor.detectRegistrationConflicts(conflictingDraft)
        assertTrue(conflicts.isNotEmpty())
        assertTrue(conflicts.any { it.suggestedEvidenceFix != null })
    }

    @Test
    fun detectRegistrationConflictsCatchesUnderscoreBoundariesArabicVariantsUnitMismatchAndUnknownLayout() {
        val base = BookIndexIntakeDraft(
            sourceFileName = "science_2026.pdf",
            sourceSha256 = "b".repeat(64),
            totalPdfPages = 100,
            bookTitle = "العلوم",
            gradeKey = "G07",
            gradeName = "الصف السابع",
            subjectKey = "SCI",
            subjectName = "العلوم",
            editionKey = "2026",
            sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
            partKey = "P02",
            sourceLayoutEvidence = "book_p01_cover.pdf"
        )
        assertTrue(
            "Expected underscore-delimited p01 evidence to conflict with P02",
            BookIndexDraftEditor.detectRegistrationConflicts(base).any { it.suggestedEvidenceFix != null }
        )

        val arabicVariant = base.copy(
            partKey = "P01",
            sourceLayoutEvidence = "الغلاف مكتوب عليه جزء2"
        )
        assertTrue(
            "Expected Arabic 'جزء2' evidence to conflict with P01",
            BookIndexDraftEditor.detectRegistrationConflicts(arabicVariant).any { it.suggestedEvidenceFix != null }
        )

        val unitMismatch = base.copy(
            partKey = "P01",
            sourceLayoutEvidence = "الجزء الأول",
            units = listOf(
                BookIndexUnitDraft(
                    unitKey = "unit_01",
                    title = "الوحدة الأولى",
                    partKey = "P02",
                    lessons = emptyList()
                )
            )
        )
        assertTrue(
            "Expected mismatched unit partKey inside SINGLE_PART_FILE to be flagged",
            BookIndexDraftEditor.detectRegistrationConflicts(unitMismatch).any {
                it.message.contains("تعارض في الوحدات")
            }
        )

        val unknownLayout = base.copy(
            sourceFileName = "arabic_part2_4th.pdf",
            sourceLayout = IndexSourceLayout.UNKNOWN,
            partKey = null,
            sourceLayoutEvidence = ""
        )
        assertTrue(
            "Expected UNKNOWN layout to warn when filename indicates P02",
            BookIndexDraftEditor.detectRegistrationConflicts(unknownLayout).any {
                it.message.contains("بنية الملف لم تُحدد بعد")
            }
        )
    }
}
