package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.firebase.AnalyticsTracker
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.EduMiniDatabase
import com.example.data.local.CurriculumCatalogSeedCallback
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceIndexEntity
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.repository.EduMiniRepository
import com.example.data.security.ProviderStorage
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookIndexLessonDraft
import com.example.data.workspace.BookIndexPromptTemplate
import com.example.data.workspace.BookIndexUnitDraft
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.IndexAssignmentSource
import com.example.data.workspace.IndexAssignmentStatus
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.RoomBookIndexProjection
import com.example.data.workspace.WorkspaceContractValidator
import com.example.data.workspace.WorkspaceImporter
import com.example.model.UserRole
import com.example.ui.MainViewModel
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.util.Properties
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookIndexPipelineEndToEndTest {

    @org.junit.Before
    fun registerTestKeyStore() {
        ensureTestAndroidKeyStore()
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun createSamplePdf(outFile: File, pageCount: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PDFBoxResourceLoader.init(context)
        outFile.parentFile?.mkdirs()
        PDDocument().use { document ->
            repeat(pageCount) { index ->
                val page = PDPage()
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 12f)
                    stream.newLineAtOffset(48f, 740f)
                    stream.showText("Sample textbook page ${index + 1} with searchable content for EduMini.")
                    stream.endText()
                }
            }
            document.save(outFile)
        }
    }

    private fun buildTestRepository(context: Context, db: EduMiniDatabase): EduMiniRepository =
        EduMiniRepository(
            dao = db.eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context, db.curriculumCatalogDao()),
            aiGenerationService = AiGenerationService(context),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            directWorkspaceBinder = DirectWorkspaceBinder(context, db.curriculumCatalogDao()),
            curriculumCatalogDao = db.curriculumCatalogDao(),
            appContext = context
        )

    private fun sha256Hex(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    @Test
    fun stage3_discoverySchemaIsProjectedFromRoomEntitiesAndPreservesContract() {
        val projected = RoomBookIndexProjection.buildDiscoveryResponseSchemaJson()
        assertEquals(projected, BookIndexPromptTemplate.responseSchemaJson)

        val root = json.parseToJsonElement(projected).jsonObject
        assertEquals("object", root["type"]?.jsonPrimitive?.content)

        val requiredRoot = root["required"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertTrue(requiredRoot.containsAll(listOf(
            "bookTitle",
            "gradeName",
            "gradeKey",
            "subjectName",
            "subjectKey",
            "sourceLayout",
            "sourceLayoutEvidence",
            "partKey",
            "offset",
            "units",
            "discoveryNotes"
        )))

        val rootProps = root["properties"]!!.jsonObject
        assertTrue(rootProps.containsKey("componentKey"))
        assertTrue(rootProps.containsKey("discoveryConfidence"))

        val unitObj = rootProps["units"]!!.jsonObject["items"]!!.jsonObject
        val unitProps = unitObj["properties"]!!.jsonObject
        assertTrue(unitProps.containsKey("unitKey"))
        assertTrue(unitProps.containsKey("partKey"))
        assertTrue(unitProps.containsKey("proposedPartKey"))
        assertTrue(unitProps.containsKey("assignmentStatus"))
        assertTrue(unitProps.containsKey("assignmentSource"))
        assertTrue(unitProps.containsKey("assignmentEvidence"))

        val lessonObj = unitProps["lessons"]!!.jsonObject["items"]!!.jsonObject
        val lessonProps = lessonObj["properties"]!!.jsonObject
        assertTrue(lessonProps.containsKey("lessonKey"))
        assertTrue(lessonProps.containsKey("printedPageStart"))
        assertTrue(lessonProps.containsKey("printedPageEnd"))
        assertTrue(lessonProps.containsKey("pdfPageStart"))
        assertTrue(lessonProps.containsKey("pdfPageEnd"))
    }

    @Test
    fun stage2Guard_unconfirmedDraftCannotPersistOrSplit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "unconfirmed_src_${System.currentTimeMillis()}.pdf")
        try {
            createSamplePdf(tempSrc, pageCount = 4)
            val splitter = PdfBookSplitter(context)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempSrc))
            assertEquals(4, pdfInfo.totalPages)
            assertTrue(File(pdfInfo.storedPdfPath).isFile)

            val repo = buildTestRepository(context, db)
            val unconfirmedDraft = BookIndexIntakeDraft(
                sourceFileName = pdfInfo.fileName,
                sourceSha256 = pdfInfo.sha256,
                totalPdfPages = pdfInfo.totalPages,
                bookTitle = "العلوم",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 1,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "تحقق بشري",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "الدرس الأول",
                                printedPageStart = 1,
                                printedPageEnd = 4
                            )
                        )
                    )
                ),
                reviewerConfirmed = false,
                reviewerId = null
            )

            val failure = runCatching {
                repo.approveBookIndexAndSplitWorkspace(unconfirmedDraft, pdfInfo)
            }
            assertTrue(failure.isFailure)
            assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
            assertEquals(0, db.eduMiniDao().observeAllWorkspaces().first().size)
            // Staging file stays intact so reviewer can fix and retry
            assertTrue(File(pdfInfo.storedPdfPath).isFile)
            splitter.discardIngestedBookPdf(pdfInfo)
        } finally {
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage4And5_singlePartBookPersistsRoomFirstGeneratesCanonicalFilesAndBindsImageOnlyLessons() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "single_part_science_${System.currentTimeMillis()}.pdf")
        var generatedRootDir: File? = null
        try {
            createSamplePdf(tempSrc, pageCount = 6)
            val splitter = PdfBookSplitter(context)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempSrc))
            assertEquals(6, pdfInfo.totalPages)

            val repo = buildTestRepository(context, db)
            val draft = BookIndexIntakeDraft(
                sourceFileName = pdfInfo.fileName,
                sourceSha256 = pdfInfo.sha256,
                totalPdfPages = pdfInfo.totalPages,
                bookTitle = "العلوم - الجزء الأول",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "عنوان الغلاف يشير للجزء الأول P01",
                partKey = "P01",
                offset = 2,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "المادة وتفاعلاتها",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "تأكيد المراجع على الجزء الأول",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "الخصائص الفيزيائية",
                                printedPageStart = 1,
                                printedPageEnd = 2,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER,
                                assignmentEvidence = "صفحة 1-2 مطبوعة = 3-4 فعلية"
                            ),
                            BookIndexLessonDraft(
                                lessonKey = "lesson_02",
                                title = "التغيرات الكيميائية",
                                printedPageStart = 3,
                                printedPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER,
                                assignmentEvidence = "صفحة 3-4 مطبوعة = 5-6 فعلية"
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_01"
            )

            val workspace = repo.approveBookIndexAndSplitWorkspace(draft, pdfInfo)
            val destDir = File(workspace.rootPath)
            generatedRootDir = destDir

            // 1. Verify temporary staging PDF deleted, original user PDF untouched
            assertFalse(File(pdfInfo.storedPdfPath).exists())
            assertTrue(tempSrc.isFile)

            // 2. Verify Room references resolve to the promoted files and validate their bytes.
            val dao = db.eduMiniDao()
            val persistedBook = dao.getBookSnapshot(workspace.workspaceId, "G07|2026|SCI|BASE|P01")
            assertNotNull(persistedBook)
            assertEquals("APPROVED", persistedBook!!.approvalStatus)
            assertFalse(persistedBook.requiresReview)
            assertEquals("SINGLE_PART_FILE", persistedBook.sourceLayout)
            assertEquals("P01", persistedBook.partKey)
            assertEquals(2, persistedBook.offset)
            assertEquals("VERIFIED", persistedBook.sourceReviewStatus)

            val persistedUnits = dao.getWorkspaceUnitsForBookSnapshot(workspace.workspaceId, "G07|2026|SCI|BASE|P01")
            assertEquals(1, persistedUnits.size)
            assertEquals("assigned", persistedUnits.single().assignmentStatus)

            val persistedLessons = dao.getLessonsForBookSnapshot(workspace.workspaceId, "G07|2026|SCI|BASE|P01")
                .sortedBy { it.sortOrder }
            assertEquals(2, persistedLessons.size)
            assertEquals(3, persistedLessons[0].pdfPageStart)
            assertEquals(4, persistedLessons[0].pdfPageEnd)
            assertEquals(5, persistedLessons[1].pdfPageStart)
            assertEquals(6, persistedLessons[1].pdfPageEnd)
            assertFalse(persistedBook.coverPath?.contains("staging") == true)
            assertTrue(persistedLessons.all { lesson ->
                lesson.pdfPageStart != null && lesson.pdfPageEnd != null
            })
            val persistedBookRelativePath = persistedBook.relativePath
            val persistedLessonImages = persistedLessons.flatMap { lesson ->
                RoomBookIndexProjection.lessonPageImageRelativePaths(
                    bookRelativePath = persistedBookRelativePath,
                    pdfPageStart = lesson.pdfPageStart,
                    pdfPageEnd = lesson.pdfPageEnd
                )
            }
            assertTrue(persistedLessonImages.isNotEmpty())
            assertTrue(persistedLessonImages.all { relative ->
                File(destDir, relative).let { it.isFile && it.length() > 0L }
            })
            val stagingRoot = File(context.filesDir, "edumini/staging")
            assertTrue(stagingRoot.listFiles().orEmpty().isEmpty())
            val recoveryRoot = File(context.filesDir, "edumini/approval-recovery")
            assertTrue(recoveryRoot.listFiles().orEmpty().none { it.name.endsWith(".properties") })

            // 3. The approved index remains canonical in Room; Workspace contains page images only.
            val indexFile = File(destDir, "G07/2026/SCI/P01/index.json")
            val manifestFile = File(destDir, "G07/2026/SCI/P01/book_manifest.json")
            assertFalse(indexFile.exists())
            assertFalse(manifestFile.exists())

            val indexRecord = dao.getWorkspaceIndexForBook(workspace.workspaceId, "G07|2026|SCI|BASE|P01")
            assertNotNull(indexRecord)
            assertEquals("room.catalog.v1", indexRecord!!.indexSchemaVersion)
            assertTrue(indexRecord.indexRelativePath.isBlank())
            assertTrue(indexRecord.manifestRelativePath.isNullOrBlank())
            assertTrue(indexRecord.indexSha256.matches(Regex("^[a-f0-9]{64}$")))
            assertTrue(indexRecord.manifestSha256?.matches(Regex("^[a-f0-9]{64}$")) == true)

            // 4. Verify image-only lesson source links; no per-lesson PDF or text files are created.
            assertTrue(persistedLessons.all { it.pdfPageStart != null && it.pdfPageEnd != null })
            assertTrue(persistedLessonImages.any { it.endsWith("/2.png") })
            assertTrue(persistedLessonImages.all { relative -> File(destDir, relative).isFile })

            // 5. The book folder contains only page images; approved index metadata stays in Room.
            val bookDir = File(destDir, persistedBookRelativePath)
            val bookFiles = bookDir.walkTopDown().filter { it.isFile }.toList()
            assertTrue(bookFiles.isNotEmpty())
            assertTrue(bookFiles.all { it.parentFile?.name == "images" && it.extension == "png" })
            assertFalse(File(bookDir, "index.json").exists())
            assertFalse(File(bookDir, "book_manifest.json").exists())
        } finally {
            generatedRootDir?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage4And5_mergedPartsBookPersistsRoomFirstGeneratesRootAndPartIndexesSplitsBothPartsAndBindsCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "merged_geo_${System.currentTimeMillis()}.pdf")
        var generatedRootDir: File? = null
        try {
            createSamplePdf(tempSrc, pageCount = 8)
            val splitter = PdfBookSplitter(context)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempSrc))
            assertEquals(8, pdfInfo.totalPages)

            val repo = buildTestRepository(context, db)
            db.curriculumCatalogDao().registerCustomComponent("SOC", "GEO", "الجغرافيا")
            val mergedDraft = BookIndexIntakeDraft(
                sourceFileName = pdfInfo.fileName,
                sourceSha256 = pdfInfo.sha256,
                totalPdfPages = pdfInfo.totalPages,
                bookTitle = "الجغرافيا - الجزآن الأول والثاني",
                gradeKey = "G08",
                gradeName = "الصف الثامن الأساسي",
editionKey = "2026",
                subjectKey = "SOC",
                subjectName = "الاجتماعيات",
                componentKey = "GEO",
                sourceLayout = IndexSourceLayout.MERGED_PARTS_FILE,
                sourceLayoutEvidence = "الملف يضم وحدات الفصلين الأول والثاني معاً",
                partKey = "BOTH",
                offset = 1,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "وحدة الجزء الأول",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "تنتمي للجزء الأول",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "تضاريس العالم",
                                printedPageStart = 1,
                                printedPageEnd = 2,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER,
                                assignmentEvidence = "فهرس الجزء الأول"
                            )
                        )
                    ),
                    BookIndexUnitDraft(
                        unitKey = "unit_02",
                        title = "وحدة الجزء الثاني",
                        partKey = "P02",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "تنتمي للجزء الثاني",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "المناخ والموارد",
                                printedPageStart = 5,
                                printedPageEnd = 7,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER,
                                assignmentEvidence = "فهرس الجزء الثاني"
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_02"
            )

            val workspace = repo.approveBookIndexAndSplitWorkspace(mergedDraft, pdfInfo)
            val destDir = File(workspace.rootPath)
            generatedRootDir = destDir

            val dao = db.eduMiniDao()
            val persistedBook = dao.getBookSnapshot(workspace.workspaceId, "G08|2026|SOC|GEO|BOTH")
            assertNotNull(persistedBook)
            assertEquals("MERGED_PARTS_FILE", persistedBook!!.sourceLayout)
            assertEquals("BOTH", persistedBook.partKey)
            assertEquals("APPROVED", persistedBook.approvalStatus)

            // No derivative index or manifest files are written; Room owns the approved catalog.
            assertFalse(File(destDir, "G08/2026/SOC/GEO/BOTH/index.json").exists())
            assertFalse(File(destDir, "G08/2026/SOC/GEO/BOTH/book_manifest.json").exists())
            assertFalse(File(destDir, "G08/2026/SOC/GEO/BOTH/P01/index.json").exists())
            assertFalse(File(destDir, "G08/2026/SOC/GEO/BOTH/P02/index.json").exists())
            val roomIndex = dao.getWorkspaceIndexForBook(workspace.workspaceId, "G08|2026|SOC|GEO|BOTH")
            assertNotNull(roomIndex)
            assertEquals("room.catalog.v1", roomIndex!!.indexSchemaVersion)
            assertTrue(roomIndex.indexRelativePath.isBlank())

            assertTrue(roomIndex.manifestRelativePath.isNullOrBlank())
            assertTrue(roomIndex.manifestSha256?.matches(Regex("^[a-f0-9]{64}$")) == true)

            // Lessons are linked to contiguous page images; no lesson PDFs are generated.
            val mergedLessons = dao.getLessonsForBookSnapshot(workspace.workspaceId, "G08|2026|SOC|GEO|BOTH")
            assertEquals(2, mergedLessons.size)
            assertTrue(mergedLessons.all { it.pdfPageStart != null && it.pdfPageEnd != null })
            val mergedImagePaths = mergedLessons.flatMap { lesson ->
                RoomBookIndexProjection.lessonPageImageRelativePaths(
                    bookRelativePath = persistedBook.relativePath,
                    pdfPageStart = lesson.pdfPageStart,
                    pdfPageEnd = lesson.pdfPageEnd
                )
            }
            assertTrue(mergedImagePaths.isNotEmpty())
            assertTrue(mergedImagePaths.all { relative -> File(destDir, relative).isFile })

            val mergedBookDir = File(destDir, persistedBook.relativePath)
            val mergedFiles = mergedBookDir.walkTopDown().filter { it.isFile }.toList()
            assertTrue(mergedFiles.isNotEmpty())
            assertTrue(mergedFiles.all { it.parentFile?.name == "images" && it.extension == "png" })
        } finally {
            generatedRootDir?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage1And2_mainViewModelOpensReviewDraftAllowsEditsAndCleansStagingPdfOnDismiss() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "vm_intake_${System.currentTimeMillis()}.pdf")
        try {
            PDFBoxResourceLoader.init(context)
            PDDocument().use { document ->
                for (pageIndex in 1..6) {
                    val page = PDPage()
                    document.addPage(page)
                    PDPageContentStream(document, page).use { stream ->
                        stream.beginText()
                        stream.setFont(PDType1Font.HELVETICA, 11f)
                        stream.newLineAtOffset(48f, 740f)
                        if (pageIndex == 1) {
                            stream.showText("Science Grade 6 Part 1")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Table of Contents")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Unit 1: Plants and Energy")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 1: Cell Structure .... 1-2")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 2: Photosynthesis .... 3-5")
                        } else {
                            stream.showText("Sample textbook page $pageIndex with searchable content for EduMini.")
                        }
                        stream.endText()
                    }
                }
                document.save(tempSrc)
            }
            val repo = buildTestRepository(context, db)
            val nullSync = FirestoreSyncRepository(db = null, auth = null)
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = nullSync,
                currentUserId = "local_reviewer",
                isCloudAuthenticated = false,
                analyticsTracker = AnalyticsTracker(context)
            )

            vm.startBookPdfDiscoveryIntake(Uri.fromFile(tempSrc))
            val deadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < deadline &&
                vm.uiState.value.bookIndexReview == null &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val alert = vm.uiState.value.alert
            val openedReview = vm.uiState.value.bookIndexReview
            assertNotNull(
                "Expected BookIndexReviewUiState to open after PDF intake (isBusy=${vm.uiState.value.isBusy}, alert=${alert?.title}: ${alert?.message})",
                openedReview
            )
            assertEquals(6, openedReview!!.pdfInfo.totalPages)
            assertFalse(openedReview.draft.reviewerConfirmed)
            assertEquals("G06", openedReview.draft.gradeKey)
            assertEquals("SCI", openedReview.draft.subjectKey)
            assertEquals("P01", openedReview.draft.partKey)
            assertEquals(IndexSourceLayout.SINGLE_PART_FILE, openedReview.draft.sourceLayout)
            assertEquals(1, openedReview.draft.units.size)
            assertEquals(2, openedReview.draft.units.single().lessons.size)
            val stagingFile = File(openedReview.pdfInfo.storedPdfPath)
            assertTrue(stagingFile.isFile)

            vm.updateBookIndexDraft { d ->
                com.example.data.workspace.BookIndexDraftEditor.confirmAllUnitsAndLessons(d).copy(
                    bookTitle = "العلوم المعدل",
                    editionKey = "2026",
                    sourceLayoutEvidence = "تحقق المراجع من الغلاف",
                    reviewerConfirmed = true,
                    reviewerId = "tester"
                )
            }
            val edited = vm.uiState.value.bookIndexReview!!.draft
            assertEquals(emptyList<String>(), edited.validationErrors())
            assertTrue(edited.canApprove())

            vm.dismissBookIndexReview()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertEquals(null, vm.uiState.value.bookIndexReview)
            assertFalse(stagingFile.exists())
            assertTrue(tempSrc.isFile)
        } finally {
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage1To5_learnerLocalPdfIntakeApprovesAndEnrollsGradeWhenUnassigned() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "learner_math_${System.currentTimeMillis()}.pdf")
        var generatedRootDir: File? = null
        try {
            PDFBoxResourceLoader.init(context)
            PDDocument().use { document ->
                for (pageIndex in 1..4) {
                    val page = PDPage()
                    document.addPage(page)
                    PDPageContentStream(document, page).use { stream ->
                        stream.beginText()
                        stream.setFont(PDType1Font.HELVETICA, 11f)
                        stream.newLineAtOffset(48f, 740f)
                        if (pageIndex == 1) {
                            stream.showText("Mathematics Grade 5 Part 1")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Table of Contents")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Unit 1: Numbers and Fractions")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 1: Whole Numbers .... 1-2")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 2: Fractions ........ 3-3")
                        } else {
                            stream.showText("Sample mathematics page $pageIndex for EduMini.")
                        }
                        stream.endText()
                    }
                }
                document.save(tempSrc)
            }
            val repo = buildTestRepository(context, db)
            val nullSync = FirestoreSyncRepository(db = null, auth = null)
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = nullSync,
                currentUserId = "student_01",
                isCloudAuthenticated = false,
                analyticsTracker = AnalyticsTracker(context)
            )
            vm.selectRole(UserRole.LEARNER)
            assertEquals(UserRole.LEARNER, vm.uiState.value.userRole)

            vm.startBookPdfDiscoveryIntake(Uri.fromFile(tempSrc))
            val intakeDeadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < intakeDeadline &&
                vm.uiState.value.bookIndexReview == null &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val review = vm.uiState.value.bookIndexReview
            assertNotNull(review)
            assertEquals("G05", review!!.draft.gradeKey)
            assertEquals("MATH", review.draft.subjectKey)
            assertEquals("P01", review.draft.partKey)
            assertEquals(1, review.draft.units.size)
            assertEquals(2, review.draft.units.single().lessons.size)

            vm.updateBookIndexDraft { d ->
                com.example.data.workspace.BookIndexDraftEditor.confirmAllUnitsAndLessons(d).copy(
                    bookTitle = "الرياضيات للصف الخامس",
                    editionKey = "2026",
                    sourceLayoutEvidence = "اختار الطالب كتاب الرياضيات الجزء الأول",
                    reviewerConfirmed = true,
                    reviewerId = "student_01"
                )
            }

            vm.approveAndSplitBookIndex()
            val approveDeadline = System.currentTimeMillis() + 10_000L
            while (System.currentTimeMillis() < approveDeadline &&
                (vm.uiState.value.bookIndexReview != null || vm.uiState.value.isBusy) &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(50)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertEquals(null, vm.uiState.value.alert)
            assertEquals(null, vm.uiState.value.bookIndexReview)
            assertEquals("G05|2026|MATH|BASE|P01", vm.uiState.value.selectedBookKey)
            assertEquals("G05", vm.uiState.value.activeLearner.enrolledGradeKey)

            val wsId = vm.uiState.value.selectedWorkspaceId
            assertNotNull(wsId)
            val wsEntity = db.eduMiniDao().getWorkspaceByIdSnapshot(wsId!!)
            assertNotNull(wsEntity)
            generatedRootDir = File(wsEntity!!.rootPath)
            assertFalse(File(generatedRootDir, "G05/2026/MATH/P01/index.json").exists())
            assertTrue(File(generatedRootDir, "G05/2026/MATH/P01/1.png").isFile)
        } finally {
            generatedRootDir?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage4And5_midSlicingAndContractFailureLeavesRoomAndLiveWorkspaceUntouchedAndPreservesStagingPdf() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSci = File(context.cacheDir, "existing_sci_${System.currentTimeMillis()}.pdf")
        val tempMath = File(context.cacheDir, "failing_math_${System.currentTimeMillis()}.pdf")
        var generatedRootDir: File? = null
        var failingPdfInfo: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(tempSci, pageCount = 4)
            createSamplePdf(tempMath, pageCount = 4)
            val splitter = PdfBookSplitter(context)
            val repo = buildTestRepository(context, db)

            // 1. Seed a valid existing book in G07 (SCI|P01) so we verify existing data survives a failed second import.
            val sciPdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempSci))
            val sciDraft = BookIndexIntakeDraft(
                sourceFileName = sciPdfInfo.fileName,
                sourceSha256 = sciPdfInfo.sha256,
                totalPdfPages = sciPdfInfo.totalPages,
                bookTitle = "العلوم - الجزء الأول",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 0,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "مؤكد",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "درس العلوم الأول",
                                pdfPageStart = 2,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_01"
            )
            val existingWorkspace = repo.approveBookIndexAndSplitWorkspace(sciDraft, sciPdfInfo)
            val destDir = File(existingWorkspace.rootPath)
            generatedRootDir = destDir
            val dao = db.eduMiniDao()

            // 2. Verify PdfBookSplitter itself fails cleanly mid-slicing at lesson 2 (invalid range 3..9 on 4-page PDF)
            val mathPdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempMath))
            failingPdfInfo = mathPdfInfo
            val partialStageDir = splitter.createStagingWorkspaceDir("midfail")
            try {
                val fakeBook = com.example.data.local.BookEntity(
                    workspaceId = existingWorkspace.workspaceId,
                    bookKey = "G07|2026|MATH|BASE|P01",
                    editionKey = "2026",
                    title = "الرياضيات",
                    subjectKey = "MATH",
                    componentKey = null,
                    relativePath = "G07/2026/MATH/P01",
                    lessonsCount = 2,
                    sourceLayout = "SINGLE_PART_FILE",
                    sourceLayoutEvidence = "اختبار",
                    partKey = "P01",
                    offset = 0,
                    approvalStatus = "APPROVED",
                    requiresReview = false,
                    totalPdfPages = 4,
                    sourceFileName = mathPdfInfo.fileName,
                    sourceSha256 = mathPdfInfo.sha256,
                    sourceReviewStatus = "VERIFIED"
                )
                val fakeUnits = listOf(
                    com.example.data.local.WorkspaceUnitEntity(
                        workspaceId = existingWorkspace.workspaceId,
                        bookKey = "G07|2026|MATH|BASE|P01",
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        sortOrder = 0,
                        sourceIndexPath = "",
                        assignmentStatus = "assigned",
                        assignmentSource = "REVIEWER",
                        assignmentEvidence = "اختبار"
                    )
                )
                val fakeLessons = listOf(
                    com.example.data.local.LessonEntity(
                        workspaceId = existingWorkspace.workspaceId,
                        grade = "G07",
                        rootPath = partialStageDir.absolutePath,
                        bookKey = "G07|2026|MATH|BASE|P01",
                        bookTitle = "الرياضيات",
                        subjectKey = "MATH",
                        componentKey = null,
                        unitKey = "unit_01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "lesson_01",
                        title = "الدرس الأول",
                        partKey = "P01",
                        pageRange = "1–2",
                        pdfPageStart = 2,
                        pdfPageEnd = 2,
                        sortOrder = 0
                    ),
                    com.example.data.local.LessonEntity(
                        workspaceId = existingWorkspace.workspaceId,
                        grade = "G07",
                        rootPath = partialStageDir.absolutePath,
                        bookKey = "G07|2026|MATH|BASE|P01",
                        bookTitle = "الرياضيات",
                        subjectKey = "MATH",
                        componentKey = null,
                        unitKey = "unit_01",
                        unitTitle = "الوحدة الأولى",
                        lessonKey = "lesson_02",
                        title = "الدرس الثاني المتجاوز",
                        partKey = "P01",
                        pageRange = "3–9",
                        pdfPageStart = 3,
                        pdfPageEnd = 9,
                        sortOrder = 1
                    )
                )
                val midSplitFailure = runCatching {
                    splitter.splitApprovedBookFromDatabase(
                        workspace = com.example.data.local.WorkspaceEntity(
                            workspaceId = existingWorkspace.workspaceId,
                            gradeKey = "G07",
                            rootPath = destDir.absolutePath,
                            title = existingWorkspace.title,
                            filesCount = 0,
                            warningsJson = "[]",
                            importedAt = existingWorkspace.importedAt
                        ),
                        book = fakeBook,
                        units = fakeUnits,
                        lessons = fakeLessons,
                        pdfInfo = mathPdfInfo,
                        destDir = partialStageDir
                    )
                }
                assertTrue(midSplitFailure.isFailure)
                // Page images are generated only in isolated staging before range validation fails.
                assertTrue(File(partialStageDir, "G07/2026/MATH/P01/1.png").isFile)
                assertFalse(File(destDir, "G07/2026/MATH").exists())
            } finally {
                partialStageDir.deleteRecursively()
            }

            // 3. Duplicate trailing lesson numbers must fail after image staging, without promoting files or Room rows.
            val contractFailingDraft = BookIndexIntakeDraft(
                sourceFileName = mathPdfInfo.fileName,
                sourceSha256 = mathPdfInfo.sha256,
                totalPdfPages = mathPdfInfo.totalPages,
                bookTitle = "الرياضيات - الجزء الأول",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "MATH",
                subjectName = "الرياضيات",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 0,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "مؤكد",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "الدرس الأول",
                                pdfPageStart = 2,
                                pdfPageEnd = 2,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            ),
                            BookIndexLessonDraft(
                                lessonKey = "intro_01",
                                title = "الدرس التمهيدي",
                                pdfPageStart = 3,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_01"
            )

            val pipelineFailure = runCatching {
                repo.approveBookIndexAndSplitWorkspace(contractFailingDraft, mathPdfInfo)
            }
            assertTrue(pipelineFailure.isFailure)
            assertTrue(pipelineFailure.exceptionOrNull() is IllegalArgumentException)

            // Room must still contain ONLY the existing SCI|P01 book — zero partial MATH|P01 records
            val booksInRoom = dao.getBooksForWorkspaceSnapshot(existingWorkspace.workspaceId)
            assertEquals(listOf("G07|2026|SCI|BASE|P01"), booksInRoom.map { it.bookKey })
            assertTrue(dao.getWorkspaceUnitsForBookSnapshot(existingWorkspace.workspaceId, "G07|2026|MATH|BASE|P01").isEmpty())
            assertTrue(dao.getLessonsForBookSnapshot(existingWorkspace.workspaceId, "G07|2026|MATH|BASE|P01").isEmpty())
            assertEquals(null, dao.getWorkspaceIndexForBook(existingWorkspace.workspaceId, "G07|2026|MATH|BASE|P01"))

            // Live destDir must NOT contain any MATH files, while SCI|P01 remains intact
            assertFalse(File(destDir, "G07/2026/MATH").exists())
            assertFalse(File(destDir, "G07/2026/SCI/P01/index.json").exists())
            assertFalse(File(destDir, "G07/2026/SCI/P01/book_manifest.json").exists())
            assertTrue(File(destDir, "G07/2026/SCI/P01/1.png").isFile)

            // Staging root must be clean and source staging PDF preserved for reviewer retry
            val stagingRoot = File(context.filesDir, "edumini/staging")
            assertTrue(stagingRoot.listFiles().orEmpty().isEmpty())
            assertTrue(File(mathPdfInfo.storedPdfPath).isFile)
        } finally {
            failingPdfInfo?.let { PdfBookSplitter(context).discardIngestedBookPdf(it) }
            generatedRootDir?.deleteRecursively()
            tempSci.delete()
            tempMath.delete()
            db.close()
        }
    }

    @Test
    fun stage4And5_sourceSha256MismatchRejectsBeforeSlicingOrRoomCommit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "sha_mismatch_src_${System.currentTimeMillis()}.pdf")
        var pdfInfo: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(tempSrc, pageCount = 4)
            val splitter = PdfBookSplitter(context)
            val ingested = splitter.ingestBookPdf(Uri.fromFile(tempSrc))
            pdfInfo = ingested

            // Replace the stored staging PDF with a different 4-page PDF (same page count, altered SHA-256)
            val storedFile = File(ingested.storedPdfPath)
            PDDocument().use { doc ->
                repeat(4) { idx ->
                    val page = PDPage()
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { stream ->
                        stream.beginText()
                        stream.setFont(PDType1Font.HELVETICA, 12f)
                        stream.newLineAtOffset(48f, 740f)
                        stream.showText("Tampered content page ${idx + 1}")
                        stream.endText()
                    }
                }
                doc.save(storedFile)
            }

            val repo = buildTestRepository(context, db)
            val draft = BookIndexIntakeDraft(
                sourceFileName = ingested.fileName,
                sourceSha256 = ingested.sha256,
                totalPdfPages = ingested.totalPages,
                bookTitle = "العلوم",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 0,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "مؤكد",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "الدرس الأول",
                                pdfPageStart = 2,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_01"
            )

            val failure = runCatching {
                repo.approveBookIndexAndSplitWorkspace(draft, ingested)
            }
            assertTrue(failure.isFailure)
            assertTrue(failure.exceptionOrNull()?.message?.contains("بصمة ملف المصدر") == true)
            assertEquals(0, db.eduMiniDao().observeAllWorkspaces().first().size)
            assertTrue(File(context.filesDir, "edumini/staging").listFiles().orEmpty().isEmpty())
            assertTrue(storedFile.isFile)
        } finally {
            pdfInfo?.let { PdfBookSplitter(context).discardIngestedBookPdf(it) }
            tempSrc.delete()
            db.close()
        }
    }
    private fun directorySha256(root: File): String {
        val entries = root.walkTopDown().filter { it.isFile }.associate { file ->
            root.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/') to
                (file.length() to MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                    .joinToString("") { "%02x".format(it) })
        }.toSortedMap().entries.joinToString("\\n") { (path, metadata) ->
            "$path|${metadata.first}|${metadata.second}"
        }
        return sha256Hex(entries)
    }

    private fun writeApprovalRecoveryJournal(
        context: Context,
        workspaceId: String,
        bookKey: String,
        finalDir: File,
        backupDir: File?,
        stagingDir: File,
        indexSha: String,
        hadPrevious: Boolean
    ): File {
        val journalDir = File(context.filesDir, "edumini/approval-recovery").apply {
            deleteRecursively()
            mkdirs()
        }
        val journal = File(journalDir, "approval_${workspaceId}_test.properties")
        val properties = Properties().apply {
            setProperty("workspaceId", workspaceId)
            setProperty("bookKey", bookKey)
            setProperty("finalDir", finalDir.absolutePath)
            setProperty("backupDir", backupDir?.absolutePath.orEmpty())
            setProperty("stagingDir", stagingDir.absolutePath)
            setProperty("indexSha256", indexSha)
            setProperty("manifestSha256", sha256Hex("manifest"))
            setProperty("hadPrevious", hadPrevious.toString())
            setProperty("previousBookSha256", backupDir?.let(::directorySha256).orEmpty())
            setProperty("phase", "PROMOTED")
        }
        FileOutputStream(journal).use { properties.store(it, "test recovery journal") }
        return journal
    }

    @Test
    fun startupRecoveryRestoresBackupWhenRoomWasNotCommitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val workspaceId = "recovery_backup_test"
            val finalDir = File(context.filesDir, "edumini/workspaces/$workspaceId/book").apply { mkdirs() }
            val backupDir = File(finalDir.parentFile, ".backup_book_test").apply { mkdirs() }
            val stagingDir = File(context.filesDir, "edumini/staging/$workspaceId").apply { mkdirs() }
            File(finalDir, "index.json").writeText("new-index")
            File(backupDir, "index.json").writeText("old-index")
            val journal = writeApprovalRecoveryJournal(
                context, workspaceId, "G07|2026|SCI|BASE|P01", finalDir, backupDir, stagingDir,
                sha256Hex("new-index"), hadPrevious = true
            )

            repo.recoverInterruptedBookApprovals()

            assertEquals("old-index", File(finalDir, "index.json").readText())
            assertFalse(backupDir.exists())
            assertFalse(stagingDir.exists())
            assertFalse(journal.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun startupRecoveryRemovesUncommittedFirstInstall() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val workspaceId = "recovery_first_install_test"
            val finalDir = File(context.filesDir, "edumini/workspaces/$workspaceId/book").apply { mkdirs() }
            val stagingDir = File(context.filesDir, "edumini/staging/$workspaceId").apply { mkdirs() }
            File(finalDir, "index.json").writeText("uncommitted-index")
            val journal = writeApprovalRecoveryJournal(
                context, workspaceId, "G07|2026|SCI|BASE|P01", finalDir, null, stagingDir,
                sha256Hex("uncommitted-index"), hadPrevious = false
            )

            repo.recoverInterruptedBookApprovals()

            assertFalse(finalDir.exists())
            assertFalse(stagingDir.exists())
            assertFalse(journal.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun startupRecoveryRemovesOrphanStagingCreatedBeforeJournal() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val stagingRoot = File(context.filesDir, "edumini/staging").apply { mkdirs() }
            val orphan = File(stagingRoot, "crashed_during_staging").apply { mkdirs() }
            File(orphan, "partial.pdf").writeText("partial")

            repo.recoverInterruptedBookApprovals()

            assertFalse(orphan.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun startupRecoveryFinishesCleanupWhenRoomAlreadyCommitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val dao = db.eduMiniDao()
            val workspaceId = "recovery_room_committed_test"
            val bookKey = "G07|2026|SCI|BASE|P01"
            val finalDir = File(context.filesDir, "edumini/workspaces/$workspaceId/book").apply { mkdirs() }
            val backupDir = File(finalDir.parentFile, ".backup_book_test").apply { mkdirs() }
            val stagingDir = File(context.filesDir, "edumini/staging/$workspaceId").apply { mkdirs() }
            File(finalDir, "index.json").writeText("new-index")
            File(finalDir, "book_manifest.json").writeText("manifest")
            File(backupDir, "index.json").writeText("old-index")
            dao.insertWorkspace(
                WorkspaceEntity(workspaceId, "G07", finalDir.parentFile!!.absolutePath, "Recovery test", 2, "[]", 1L)
            )
            dao.insertWorkspaceIndexes(
                listOf(
                    WorkspaceIndexEntity(
                        workspaceId = workspaceId,
                        bookKey = bookKey,
                        indexUri = File(finalDir, "index.json").absolutePath,
                        indexRelativePath = "index.json",
                        manifestUri = File(finalDir, "book_manifest.json").absolutePath,
                        manifestRelativePath = "book_manifest.json",
                        indexSha256 = sha256Hex("new-index"),
                        manifestSha256 = sha256Hex("manifest"),
                        indexSchemaVersion = "edu.book_index.v2",
                        manifestVersion = "edu.book_manifest.v2",
                        lastSyncedAt = 1L
                    )
                )
            )
            val journal = writeApprovalRecoveryJournal(
                context, workspaceId, bookKey, finalDir, backupDir, stagingDir,
                sha256Hex("new-index"), hadPrevious = true
            )

            repo.recoverInterruptedBookApprovals()

            assertEquals("new-index", File(finalDir, "index.json").readText())
            assertFalse(backupDir.exists())
            assertFalse(stagingDir.exists())
            assertFalse(journal.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun startupRecoveryPreservesBackupWhenCommittedFilesAreInvalid() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val dao = db.eduMiniDao()
            val workspaceId = "recovery_invalid_committed_test"
            val bookKey = "G07|2026|SCI|BASE|P01"
            val finalDir = File(context.filesDir, "edumini/workspaces/$workspaceId/book").apply { mkdirs() }
            val backupDir = File(finalDir.parentFile, ".backup_book_test").apply { mkdirs() }
            val stagingDir = File(context.filesDir, "edumini/staging/$workspaceId").apply { mkdirs() }
            File(finalDir, "index.json").writeText("new-index")
            File(backupDir, "index.json").writeText("old-index")
            dao.insertWorkspace(
                WorkspaceEntity(workspaceId, "G07", finalDir.parentFile!!.absolutePath, "Recovery test", 1, "[]", 1L)
            )
            dao.insertWorkspaceIndexes(
                listOf(
                    WorkspaceIndexEntity(
                        workspaceId = workspaceId,
                        bookKey = bookKey,
                        indexUri = File(finalDir, "index.json").absolutePath,
                        indexRelativePath = "index.json",
                        manifestUri = File(finalDir, "book_manifest.json").absolutePath,
                        manifestRelativePath = "book_manifest.json",
                        indexSha256 = sha256Hex("new-index"),
                        manifestSha256 = sha256Hex("manifest"),
                        indexSchemaVersion = "edu.book_index.v2",
                        manifestVersion = "edu.book_manifest.v2",
                        lastSyncedAt = 1L
                    )
                )
            )
            val journal = writeApprovalRecoveryJournal(
                context, workspaceId, bookKey, finalDir, backupDir, stagingDir,
                sha256Hex("new-index"), hadPrevious = true
            )

            val failure = runCatching { repo.recoverInterruptedBookApprovals() }
            assertTrue(failure.isFailure)
            assertTrue(backupDir.isDirectory)
            assertTrue(journal.isFile)
            assertTrue(File(finalDir, "index.json").isFile)
        } finally {
            db.close()
        }
    }

    @Test
    fun startupRecoveryRestoresBackupAfterCrashBeforePromotion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        try {
            val repo = buildTestRepository(context, db)
            val workspaceId = "recovery_backup_only_test"
            val parent = File(context.filesDir, "edumini/workspaces/$workspaceId").apply { mkdirs() }
            val finalDir = File(parent, "book")
            val backupDir = File(parent, ".backup_book_test").apply { mkdirs() }
            val stagingDir = File(context.filesDir, "edumini/staging/$workspaceId").apply { mkdirs() }
            File(backupDir, "index.json").writeText("old-index")
            val journal = writeApprovalRecoveryJournal(
                context, workspaceId, "G07|2026|SCI|BASE|P01", finalDir, backupDir, stagingDir,
                sha256Hex("new-index"), hadPrevious = true
            )

            repo.recoverInterruptedBookApprovals()

            assertEquals("old-index", File(finalDir, "index.json").readText())
            assertFalse(backupDir.exists())
            assertFalse(stagingDir.exists())
            assertFalse(journal.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun stage4And5_reapprovalExcludesBackupFromFilesCountAndPreservesBookOnFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempV1 = File(context.cacheDir, "reapprove_v1_${System.currentTimeMillis()}.pdf")
        val tempV2 = File(context.cacheDir, "reapprove_v2_${System.currentTimeMillis()}.pdf")
        var generatedRootDir: File? = null
        var failingPdfInfo: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(tempV1, pageCount = 4)
            createSamplePdf(tempV2, pageCount = 4)
            val splitter = PdfBookSplitter(context)
            val repo = buildTestRepository(context, db)

            // 1. First approval of G07 SCI|P01
            val pdfV1 = splitter.ingestBookPdf(Uri.fromFile(tempV1))
            val draftV1 = BookIndexIntakeDraft(
                sourceFileName = pdfV1.fileName,
                sourceSha256 = pdfV1.sha256,
                totalPdfPages = pdfV1.totalPages,
                bookTitle = "العلوم - الإصدار الأول",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 0,
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "مؤكد",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "درس أول",
                                pdfPageStart = 2,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                ),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_01"
            )
            val wsV1 = repo.approveBookIndexAndSplitWorkspace(draftV1, pdfV1)
            val destDir = File(wsV1.rootPath)
            generatedRootDir = destDir

            // 2. Re-approve the same book (SCI|P01) with 2 lessons; backup dir must NOT inflate filesCount
            val pdfV2 = splitter.ingestBookPdf(Uri.fromFile(tempV2))
            val draftV2 = draftV1.copy(
                sourceFileName = pdfV2.fileName,
                sourceSha256 = pdfV2.sha256,
                totalPdfPages = pdfV2.totalPages,
                bookTitle = "العلوم - الإصدار الثاني",
                units = listOf(
                    draftV1.units.single().copy(
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "درس أول محدث",
                                pdfPageStart = 2,
                                pdfPageEnd = 2,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            ),
                            BookIndexLessonDraft(
                                lessonKey = "lesson_02",
                                title = "درس ثانٍ محدث",
                                pdfPageStart = 3,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                )
            )
            val wsV2 = repo.approveBookIndexAndSplitWorkspace(draftV2, pdfV2)
            val actualOnDiskCount = destDir.walkTopDown().count { it.isFile }
            assertEquals(actualOnDiskCount, wsV2.filesCount)
            assertTrue(destDir.walkTopDown().none { it.name.startsWith(".backup_") })
            assertEquals("العلوم - الإصدار الثاني", wsV2.books.single().title)
            assertEquals(2, wsV2.lessons.size)

            // 3. Failed re-approval attempt must leave الإصدار الثاني intact in Room & disk
            val pdfBad = splitter.ingestBookPdf(Uri.fromFile(tempV1))
            failingPdfInfo = pdfBad
            val badDraft = draftV1.copy(
                sourceFileName = pdfBad.fileName,
                sourceSha256 = pdfBad.sha256,
                totalPdfPages = pdfBad.totalPages,
                bookTitle = "إصدار فاشل",
                units = listOf(
                    draftV1.units.single().copy(
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "درس 1",
                                pdfPageStart = 2,
                                pdfPageEnd = 2,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            ),
                            BookIndexLessonDraft(
                                lessonKey = "intro_01",
                                title = "درس متصادم",
                                pdfPageStart = 3,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentSource = IndexAssignmentSource.REVIEWER
                            )
                        )
                    )
                )
            )
            val failure = runCatching { repo.approveBookIndexAndSplitWorkspace(badDraft, pdfBad) }
            assertTrue(failure.isFailure)

            val persistedBook = db.eduMiniDao().getBookSnapshot(wsV2.workspaceId, "G07|2026|SCI|BASE|P01")
            assertNotNull(persistedBook)
            assertEquals("العلوم - الإصدار الثاني", persistedBook!!.title)
            assertEquals(2, db.eduMiniDao().getLessonsForBookSnapshot(wsV2.workspaceId, "G07|2026|SCI|BASE|P01").size)
            assertTrue(File(pdfBad.storedPdfPath).isFile)
        } finally {
            failingPdfInfo?.let { PdfBookSplitter(context).discardIngestedBookPdf(it) }
            generatedRootDir?.deleteRecursively()
            tempV1.delete()
            tempV2.delete()
            db.close()
        }
    }

    @Test
    fun stage1And2_deterministicTocDiscoveryStartsOnlyAfterBookRegistration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "back_toc_${System.currentTimeMillis()}.pdf")
        var stagedPdf: com.example.model.PdfBookInfo? = null
        var registeredRoot: File? = null
        try {
            PDFBoxResourceLoader.init(context)
            PDDocument().use { document ->
                for (pageIndex in 1..24) {
                    val page = PDPage()
                    document.addPage(page)
                    PDPageContentStream(document, page).use { stream ->
                        stream.beginText()
                        stream.setFont(PDType1Font.HELVETICA, 11f)
                        stream.newLineAtOffset(48f, 740f)
                        if (pageIndex == 23) {
                            stream.showText("Table of Contents")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Unit 1: Motion and Forces")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 1: Speed .... 2-8")
                            stream.newLineAtOffset(0f, -18f)
                            stream.showText("Lesson 2: Velocity .... 9-16")
                        } else {
                            stream.showText("Textbook body page $pageIndex")
                        }
                        stream.endText()
                    }
                }
                document.save(tempSrc)
            }

            val repo = buildTestRepository(context, db)
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(db = null, auth = null),
                currentUserId = "toc_reviewer",
                isCloudAuthenticated = false,
                analyticsTracker = AnalyticsTracker(context)
            )

            vm.startBookPdfDiscoveryIntake(Uri.fromFile(tempSrc))
            val intakeDeadline = System.currentTimeMillis() + 10_000L
            while (System.currentTimeMillis() < intakeDeadline &&
                vm.uiState.value.bookIndexReview == null &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val initial = vm.uiState.value.bookIndexReview
            assertNotNull(initial)
            assertTrue(initial!!.isRegistrationStage)
            assertTrue(initial.draft.units.isEmpty())
            assertTrue(File(initial.coverPreviewPath!!).isFile)
            assertEquals("table_of_contents", initial.selectedTemplateId)
            stagedPdf = initial.pdfInfo

            vm.updateBookIndexDraft { draft ->
                draft.copy(
                    bookTitle = "كتاب العلوم",
                    gradeKey = "G07",
                    gradeName = "الصف السابع الأساسي",
                    editionKey = "2026",
                    subjectKey = "SCI",
                    subjectName = "العلوم",
                    sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                    sourceLayoutEvidence = "الغلاف يوضح الجزء الأول",
                    partKey = "P01"
                )
            }
            vm.registerBookImagesOnly()
            val registrationDeadline = System.currentTimeMillis() + 15_000L
            while (System.currentTimeMillis() < registrationDeadline &&
                vm.uiState.value.bookIndexReview?.isRegistrationStage != false &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val registeredReview = vm.uiState.value.bookIndexReview
            assertNotNull(registeredReview)
            assertFalse(registeredReview!!.isRegistrationStage)
            assertTrue(registeredReview.isRegistered)
            registeredRoot = File(vm.uiState.value.workspace!!.rootPath)
            assertTrue(vm.uiState.value.workspace!!.books.any { it.bookKey == "G07|2026|SCI|BASE|P01" })
            assertTrue(vm.uiState.value.workspace!!.lessons.isEmpty())

            // Discovery is an explicit second action; only the selected TOC page is analyzed.
            vm.selectBookIndexTemplate("table_of_contents")
            vm.updateBookIndexTocPageRange("23", "23")
            vm.runSelectedBookIndexTemplateDiscovery()
            val discoveryDeadline = System.currentTimeMillis() + 12_000L
            while (System.currentTimeMillis() < discoveryDeadline && vm.uiState.value.isBusy) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val review = vm.uiState.value.bookIndexReview!!
            assertEquals(1, review.draft.units.size)
            assertEquals(2, review.draft.units.single().lessons.size)
            assertEquals(2, review.draft.units.single().lessons[0].printedPageStart)
            assertEquals(8, review.draft.units.single().lessons[0].printedPageEnd)
            assertFalse(review.draft.reviewerConfirmed)
            assertNotNull(review.lastAuditReportPath)
            val auditFile = File(review.lastAuditReportPath!!)
            assertTrue(auditFile.isFile)
            val auditJson = json.parseToJsonElement(auditFile.readText()).jsonObject
            assertEquals(review.pdfInfo.sha256, auditJson["sourceSha256"]?.jsonPrimitive?.content)
            assertEquals("table_of_contents", auditJson["templateId"]?.jsonPrimitive?.content)

            // Confirm the detected unit, then rerun a different local template preserving the human assignment.
            vm.updateBookIndexDraft { draft ->
                val confirmed = com.example.data.workspace.BookIndexDraftEditor.confirmUnitAndLessons(
                    com.example.data.workspace.BookIndexDraftEditor.setOffset(draft, 2),
                    0
                )
                confirmed.copy(
                    sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                    partKey = "P01",
                    sourceLayoutEvidence = "تحقق المراجع من الغلاف"
                )
            }
            vm.selectBookIndexTemplate("standard_units_lessons")
            vm.updateBookIndexTocPageRange("23", "23")
            vm.setPreserveConfirmedOnRegenerate(true)
            vm.runSelectedBookIndexTemplateDiscovery()

            val rerunDeadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < rerunDeadline && vm.uiState.value.isBusy) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val afterRerun = vm.uiState.value.bookIndexReview!!
            assertEquals("standard_units_lessons", afterRerun.selectedTemplateId)
            assertEquals(2, afterRerun.draft.offset)
            assertEquals(IndexSourceLayout.SINGLE_PART_FILE, afterRerun.draft.sourceLayout)
            assertEquals(IndexAssignmentSource.REVIEWER, afterRerun.draft.units.single().assignmentSource)
            assertEquals(IndexAssignmentStatus.ASSIGNED, afterRerun.draft.units.single().assignmentStatus)

            vm.dismissBookIndexReview()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        } finally {
            stagedPdf?.let { PdfBookSplitter(context).discardIngestedBookPdf(it) }
            registeredRoot?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage1And2_targetedPageRangeValidationRunsAfterExplicitRegistration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "range_pages_${System.currentTimeMillis()}.pdf")
        var stagedPdf: com.example.model.PdfBookInfo? = null
        var registeredRoot: File? = null
        try {
            createSamplePdf(tempSrc, pageCount = 25)
            val service = AiGenerationService(context)
            val targetedImages = service.extractLessonPdfPageImagesBase64(
                pdfPath = tempSrc.absolutePath,
                maxPages = 20,
                sampleAcrossDocument = false,
                pageRange = 22..24
            )
            assertEquals(3, targetedImages.size)

            val repo = buildTestRepository(context, db)
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(db = null, auth = null),
                currentUserId = "range_tester",
                isCloudAuthenticated = false,
                analyticsTracker = AnalyticsTracker(context)
            )
            vm.startBookPdfDiscoveryIntake(Uri.fromFile(tempSrc))
            val intakeDeadline = System.currentTimeMillis() + 8_000L
            while (System.currentTimeMillis() < intakeDeadline && vm.uiState.value.bookIndexReview == null) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            val initialReview = vm.uiState.value.bookIndexReview!!
            stagedPdf = initialReview.pdfInfo
            assertTrue(initialReview.isRegistrationStage)
            assertEquals(IndexSourceLayout.UNKNOWN, initialReview.draft.sourceLayout)
            assertEquals("", initialReview.draft.subjectKey)
            assertTrue(initialReview.draft.units.isEmpty())

            vm.updateBookIndexDraft { draft ->
                draft.copy(
                    bookTitle = "كتاب اختبار النطاق",
                    gradeKey = "G07",
                    gradeName = "الصف السابع الأساسي",
                    editionKey = "2026",
                    subjectKey = "SCI",
                    subjectName = "العلوم",
                    sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                    sourceLayoutEvidence = "غلاف الجزء الأول",
                    partKey = "P01"
                )
            }
            vm.registerBookImagesOnly()
            val registrationDeadline = System.currentTimeMillis() + 15_000L
            while (System.currentTimeMillis() < registrationDeadline &&
                vm.uiState.value.bookIndexReview?.isRegistrationStage != false &&
                vm.uiState.value.alert == null
            ) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(40)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertFalse(vm.uiState.value.bookIndexReview!!.isRegistrationStage)
            registeredRoot = File(vm.uiState.value.workspace!!.rootPath)

            // Out-of-bounds range must fail before any discovery request is run.
            vm.updateBookIndexTocPageRange("24", "30")
            vm.runSelectedBookIndexTemplateDiscovery()
            val errorMsg = vm.uiState.value.bookIndexReview?.discoveryError.orEmpty()
            assertTrue(errorMsg.contains("1..25"))

            vm.dismissBookIndexReview()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        } finally {
            stagedPdf?.let { PdfBookSplitter(context).discardIngestedBookPdf(it) }
            registeredRoot?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }


    @Test
    fun registrationPersistsCoverAndNumberedImagesWithoutIndexOrLessonsBeforeExplicitApproval() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val source = File(context.cacheDir, "registration_only_${System.currentTimeMillis()}.pdf")
        val splitter = PdfBookSplitter(context)
        var rootToClean: File? = null
        var stagedPdf: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(source, pageCount = 4)
            val ingestedPdf = splitter.ingestBookPdf(Uri.fromFile(source))
            stagedPdf = ingestedPdf
            val repo = buildTestRepository(context, db)
            val registrationDraft = BookIndexIntakeDraft(
                sourceFileName = ingestedPdf.fileName,
                sourceSha256 = ingestedPdf.sha256,
                totalPdfPages = ingestedPdf.totalPages,
                bookTitle = "العلوم — تسجيل فقط",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
                editionKey = "2026",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "غلاف الكتاب يوضح الجزء الأول",
                partKey = "P01",
                offset = 1
            )

            val registered = repo.registerBookImagesOnly(registrationDraft, ingestedPdf)
            rootToClean = File(registered.rootPath)
            val bookKey = "G07|2026|SCI|BASE|P01"
            val dao = db.eduMiniDao()
            val registeredBook = dao.getBookSnapshot(registered.workspaceId, bookKey)
            assertNotNull(registeredBook)
            assertEquals("REGISTERED", registeredBook!!.approvalStatus)
            assertTrue(registeredBook.requiresReview)
            assertEquals(0, registeredBook.lessonsCount)
            assertTrue(dao.getLessonsForBookSnapshot(registered.workspaceId, bookKey).isEmpty())
            assertTrue(dao.getWorkspaceUnitsForBookSnapshot(registered.workspaceId, bookKey).isEmpty())
            assertEquals(null, dao.getWorkspaceIndexForBook(registered.workspaceId, bookKey))

            val bookDir = File(registered.rootPath, registeredBook.relativePath)
            assertTrue(File(bookDir, "cover.png").isFile)
            (1..3).forEach { page -> assertTrue(File(bookDir, "$page.png").isFile) }
            assertFalse(File(bookDir, "images").exists())
            assertTrue(File(ingestedPdf.storedPdfPath).isFile)

            val approvedDraft = registrationDraft.copy(
                units = listOf(
                    BookIndexUnitDraft(
                        unitKey = "unit_01",
                        title = "الوحدة الأولى",
                        partKey = "P01",
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "أكد المراجع أن الوحدة ضمن الجزء الأول",
                        lessons = listOf(
                            BookIndexLessonDraft(
                                lessonKey = "lesson_01",
                                title = "الدرس الأول",
                                pdfPageStart = 2,
                                pdfPageEnd = 4,
                                assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                                assignmentEvidence = "النطاق يبدأ بعد صفحة الغلاف"
                            )
                        )
                    )
                ),
                reviewerConfirmed = true,
                reviewerId = "registration_test"
            )
            val approved = repo.approveBookIndexAndSplitWorkspace(approvedDraft, ingestedPdf)
            val approvedBook = dao.getBookSnapshot(approved.workspaceId, bookKey)
            assertNotNull(approvedBook)
            assertEquals("APPROVED", approvedBook!!.approvalStatus)
            assertFalse(approvedBook.requiresReview)
            assertEquals(1, dao.getLessonsForBookSnapshot(approved.workspaceId, bookKey).size)
            assertTrue(File(approved.rootPath, "${approvedBook.relativePath}/1.png").isFile)
        } finally {
            stagedPdf?.let(splitter::discardIngestedBookPdf)
            rootToClean?.deleteRecursively()
            source.delete()
            db.close()
        }
    }


}
