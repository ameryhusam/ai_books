package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.MockResponse
import okhttp3.OkHttpClient
import kotlinx.serialization.json.JsonPrimitive
import com.example.model.ProviderType
import com.example.model.PdfBookInfo
import com.example.model.LessonRef
import com.example.model.ProviderConfig
import com.example.data.workspace.BookIndexDraftEditor
import com.example.data.workspace.BookIndexAiResponseParser
import com.example.data.ai.AiModelCatalogDefaults
import com.example.data.firebase.AnalyticsTracker
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.local.EduMiniDatabase
import com.example.data.local.BookEntity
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
import com.example.data.workspace.PdfImageRenderProfile
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.RoomBookIndexProjection
import com.example.data.workspace.LessonSourcePageRangeResolver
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

    private fun sha256Bytes(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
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
        assertFalse(lessonProps.containsKey("pdfPageStart"))
        assertFalse(lessonProps.containsKey("pdfPageEnd"))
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
            assertTrue(bookFiles.all {
                it.parentFile?.canonicalFile == bookDir.canonicalFile && it.extension == "png"
            })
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
            assertTrue(mergedFiles.all {
                it.parentFile?.canonicalFile == mergedBookDir.canonicalFile && it.extension == "png"
            })
        } finally {
            generatedRootDir?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun stage1And2_pdfUploadShowsCoverAndManualMetadataWithoutAutomaticDiscovery() = runBlocking {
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
            assertTrue(openedReview.isRegistrationStage)
            assertFalse(openedReview.isRegistered)
            assertEquals(PdfImageRenderProfile.STANDARD, openedReview.renderProfile)
            vm.selectBookPdfRenderProfile(PdfImageRenderProfile.HIGH)
            assertEquals(PdfImageRenderProfile.HIGH, vm.uiState.value.bookIndexReview!!.renderProfile)
            assertFalse(openedReview.draft.reviewerConfirmed)
            assertEquals("", openedReview.draft.gradeKey)
            assertEquals("", openedReview.draft.subjectKey)
            assertEquals(IndexSourceLayout.UNKNOWN, openedReview.draft.sourceLayout)
            assertTrue(openedReview.draft.units.isEmpty())
            assertEquals("table_of_contents", openedReview.selectedTemplateId)
            val stagingFile = File(openedReview.pdfInfo.storedPdfPath)
            assertTrue(stagingFile.isFile)
            assertTrue(File(openedReview.coverPreviewPath!!).isFile)

            vm.updateBookIndexDraft { d ->
                d.copy(
                    bookTitle = "العلوم المعدل",
                    gradeKey = "G06",
                    gradeName = "الصف السادس",
                    subjectKey = "SCI",
                    subjectName = "العلوم",
                    editionKey = "2026",
                    sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                    sourceLayoutEvidence = "تحقق المراجع من الغلاف",
                    partKey = "P01"
                )
            }
            val edited = vm.uiState.value.bookIndexReview!!.draft
            assertEquals("العلوم المعدل", edited.bookTitle)
            assertEquals("2026", edited.editionKey)
            assertTrue(edited.units.isEmpty())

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
    fun stage1To5_learnerCannotRegisterBookPdfOrEnrollGradeFromLocalIntake() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "learner_math_${System.currentTimeMillis()}.pdf")
        try {
            createSamplePdf(tempSrc, pageCount = 4)
            val repo = buildTestRepository(context, db)
            val vm = MainViewModel(
                repository = repo,
                firestoreSync = FirestoreSyncRepository(db = null, auth = null),
                currentUserId = "student_01",
                isCloudAuthenticated = false,
                analyticsTracker = AnalyticsTracker(context)
            )
            vm.selectRole(UserRole.LEARNER)
            assertEquals(UserRole.LEARNER, vm.uiState.value.userRole)

            vm.startBookPdfDiscoveryIntake(Uri.fromFile(tempSrc))
            Shadows.shadowOf(Looper.getMainLooper()).idle()

            assertEquals(null, vm.uiState.value.bookIndexReview)
            assertNotNull(vm.uiState.value.alert)
            assertEquals("غير مسموح بتسجيل الكتب", vm.uiState.value.alert?.title)
            assertEquals(null, vm.uiState.value.workspace)
            assertEquals(null, vm.uiState.value.selectedWorkspaceId)
            assertTrue(vm.uiState.value.activeLearner.enrolledGradeKey.isNullOrBlank())
            assertTrue(tempSrc.isFile)
        } finally {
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
            assertEquals("العلوم", wsV2.books.single().title)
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
            assertEquals("العلوم", persistedBook!!.title)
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
    fun registrationUiDoesNotStartIndexDiscoveryAfterPdfHasBeenDeleted() = runBlocking {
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

            // Index extraction waits for the image archive viewer and explicit page selection.
            assertFalse(File(registeredReview.pdfInfo.storedPdfPath).exists())
            vm.runSelectedBookIndexTemplateDiscovery()
            val discoveryMessage = vm.uiState.value.bookIndexReview?.discoveryError.orEmpty()
            assertTrue(discoveryMessage.contains("عارض الكتاب"))
            val registeredBook = db.eduMiniDao().getBookSnapshot(
                vm.uiState.value.workspace!!.workspaceId, "G07|2026|SCI|BASE|P01"
            )
            assertNotNull(registeredBook)
            assertEquals(null, db.eduMiniDao().getWorkspaceIndexForBook(
                vm.uiState.value.workspace!!.workspaceId, "G07|2026|SCI|BASE|P01"
            ))
            assertTrue(db.eduMiniDao().getLessonsForBookSnapshot(
                vm.uiState.value.workspace!!.workspaceId, "G07|2026|SCI|BASE|P01"
            ).isEmpty())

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
    fun contentPageResolverRejectsCoverAndMapsPdfPagesToNumberedImages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val tempSrc = File(context.cacheDir, "range_pages_${System.currentTimeMillis()}.pdf")
        var registeredRoot: File? = null
        var stagedPdf: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(tempSrc, pageCount = 5)
            val splitter = PdfBookSplitter(context)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(tempSrc))
            stagedPdf = pdfInfo
            val repo = buildTestRepository(context, db)
            val draft = BookIndexIntakeDraft(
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
                partKey = "P01"
            )

            val registered = repo.registerBookImagesOnly(draft, pdfInfo)
            registeredRoot = File(registered.rootPath)
            val book = db.eduMiniDao().getBookSnapshot(registered.workspaceId, "G07|2026|SCI|BASE|P01")
            assertNotNull(book)
            assertFalse(File(pdfInfo.storedPdfPath).exists())

            val coverRangeFailure = runCatching {
                RoomBookIndexProjection.lessonPageImageRelativePaths(book!!.relativePath, 1, 2)
            }
            assertTrue("Content ranges must reject physical PDF page 1 (cover)", coverRangeFailure.isFailure)
            assertEquals(
                listOf(
                    "${book!!.relativePath}/1.png",
                    "${book.relativePath}/2.png",
                    "${book.relativePath}/3.png"
                ),
                RoomBookIndexProjection.lessonPageImageRelativePaths(book.relativePath, 2, 4)
            )
        } finally {
            stagedPdf?.let { File(it.storedPdfPath).delete() }
            registeredRoot?.deleteRecursively()
            tempSrc.delete()
            db.close()
        }
    }

    @Test
    fun registrationPersistsVerifiedImageArchiveWithoutIndexAndDeletesSourcePdf() = runBlocking {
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
            val originalStoredPdf = File(ingestedPdf.storedPdfPath)
            assertTrue(originalStoredPdf.isFile)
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
            assertEquals(null, registeredBook.sourcePdfPath)
            assertEquals(ingestedPdf.sha256, registeredBook.sourceSha256)
            assertTrue(dao.getLessonsForBookSnapshot(registered.workspaceId, bookKey).isEmpty())
            assertTrue(dao.getWorkspaceUnitsForBookSnapshot(registered.workspaceId, bookKey).isEmpty())
            assertEquals(null, dao.getWorkspaceIndexForBook(registered.workspaceId, bookKey))

            val bookDir = File(registered.rootPath, registeredBook.relativePath)
            assertTrue(File(bookDir, "cover.png").isFile)
            (1..3).forEach { page -> assertTrue(File(bookDir, "$page.png").isFile) }
            assertFalse(File(bookDir, "images").exists())
            assertFalse("Original PDF must be deleted after verified Room registration", originalStoredPdf.exists())
            com.example.data.workspace.PdfBoxBookImageRenderer.validateRenderedArchive(bookDir, 4)
        } finally {
            stagedPdf?.let { File(it.storedPdfPath).delete() }
            rootToClean?.deleteRecursively()
            source.delete()
            db.close()
        }
    }

    private fun writeRegistrationJournalForTest(
        context: Context,
        workspaceId: String,
        bookKey: String,
        root: File,
        relativePath: String,
        finalDir: File,
        stagingDir: File,
        sourcePdf: File,
        sourceSha256: String,
        totalPdfPages: Int
    ): File {
        val dir = File(context.filesDir, "edumini/book-registration-recovery").apply { mkdirs() }
        val journal = File(dir, "test-${System.nanoTime()}.properties")
        val properties = Properties().apply {
            setProperty("workspaceId", workspaceId)
            setProperty("bookKey", bookKey)
            setProperty("gradeKey", "G07")
            setProperty("rootPath", root.canonicalPath)
            setProperty("relativePath", relativePath)
            setProperty("finalDir", finalDir.canonicalPath)
            setProperty("stagingDir", stagingDir.canonicalPath)
            setProperty("sourcePdfPath", sourcePdf.canonicalPath)
            setProperty("sourceSha256", sourceSha256)
            setProperty("totalPdfPages", totalPdfPages.toString())
            setProperty("phase", "FILES_PROMOTED")
        }
        FileOutputStream(journal).use { output ->
            properties.store(output, "registration recovery test")
            output.fd.sync()
        }
        return journal
    }

    @Test
    fun recoveryRollsBackPromotedImagesWhenRoomWasNotCommitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val source = File(context.cacheDir, "recovery_before_room_${System.nanoTime()}.pdf")
        val splitter = PdfBookSplitter(context)
        var staged: com.example.model.PdfBookInfo? = null
        try {
            createSamplePdf(source, 3)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(source))
            staged = pdfInfo
            val workspaceId = "recovery-before-room"
            val root = splitter.managedWorkspacePath(workspaceId).apply { mkdirs() }
            val relative = "G07/2026/SCI/P01"
            val finalDir = File(root, relative).apply { mkdirs() }
            File(finalDir, "1.png").writeText("partial promotion")
            val staging = splitter.createStagingWorkspaceDir(workspaceId)
            val journal = writeRegistrationJournalForTest(
                context, workspaceId, "G07|2026|SCI|BASE|P01", root, relative,
                finalDir, staging, File(pdfInfo.storedPdfPath), pdfInfo.sha256, pdfInfo.totalPages
            )

            val restartedRepository = buildTestRepository(context, db)
            restartedRepository.observeWorkspace(null).first()

            assertFalse("Uncommitted promoted files must be rolled back", finalDir.exists())
            assertFalse("Staging files must be removed", staging.exists())
            assertFalse("Recovered journal must be removed", journal.exists())
            assertTrue("Source PDF must remain available for retry", File(pdfInfo.storedPdfPath).isFile)
            assertEquals(null, db.eduMiniDao().getBookSnapshot(workspaceId, "G07|2026|SCI|BASE|P01"))
        } finally {
            staged?.let { File(it.storedPdfPath).delete() }
            source.delete()
            db.close()
        }
    }

    @Test
    fun recoveryFinishesCleanupWhenRoomAndImageArchiveWereAlreadyCommitted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val source = File(context.cacheDir, "recovery_after_room_${System.nanoTime()}.pdf")
        val splitter = PdfBookSplitter(context)
        var rootToClean: File? = null
        try {
            createSamplePdf(source, 4)
            val pdfInfo = splitter.ingestBookPdf(Uri.fromFile(source))
            val originalPdf = File(pdfInfo.storedPdfPath)
            val backupPdf = File(context.cacheDir, "recovery_source_backup_${System.nanoTime()}.pdf")
            originalPdf.copyTo(backupPdf, overwrite = true)
            val draft = BookIndexIntakeDraft(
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
                sourceLayoutEvidence = "الجزء الأول",
                partKey = "P01"
            )
            val repo = buildTestRepository(context, db)
            val registered = repo.registerBookImagesOnly(draft, pdfInfo)
            rootToClean = File(registered.rootPath)
            assertFalse(originalPdf.exists())

            backupPdf.copyTo(originalPdf, overwrite = true)
            val book = db.eduMiniDao().getBookSnapshot(registered.workspaceId, "G07|2026|SCI|BASE|P01")!!
            val staging = splitter.createStagingWorkspaceDir(registered.workspaceId)
            val finalDir = File(registered.rootPath, book.relativePath)
            val journal = writeRegistrationJournalForTest(
                context, registered.workspaceId, book.bookKey, File(registered.rootPath),
                book.relativePath, finalDir, staging, originalPdf, pdfInfo.sha256, pdfInfo.totalPages
            )

            val restartedRepository = buildTestRepository(context, db)
            restartedRepository.observeWorkspace(null).first()

            assertTrue("Committed image archive must remain available", File(finalDir, "cover.png").isFile)
            assertFalse("Recovery must delete the retained source PDF", originalPdf.exists())
            assertFalse(staging.exists())
            assertFalse(journal.exists())
            assertNotNull(db.eduMiniDao().getBookSnapshot(registered.workspaceId, book.bookKey))
            backupPdf.delete()
            Unit
        } finally {
            rootToClean?.deleteRecursively()
            source.delete()
            db.close()
        }
    }

    @Test
    fun registeredImageBookIndexApprovalPersistsRoomCatalogWithoutPdfSplitter() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val workspaceId = "ws-registered-image-approval"
        val root = File(context.cacheDir, workspaceId).apply { deleteRecursively(); mkdirs() }
        val relativePath = "G07/2026/SCI/P01"
        val identity = RoomBookIndexProjection.canonicalBookIdentity(
            gradeKey = "G07",
            editionKey = "2026",
            subjectKey = "SCI",
            componentKey = null,
            sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
            partKey = "P01"
        )
        val sourceHash = "a".repeat(64)
        try {
            val bookDir = File(root, relativePath).apply { mkdirs() }
            listOf("cover.png", "1.png", "2.png", "3.png").forEach { name ->
                val bitmap = Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
                try {
                    File(bookDir, name).outputStream().use { output ->
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            val dao = db.eduMiniDao()
            dao.insertWorkspace(WorkspaceEntity(
                workspaceId = workspaceId,
                gradeKey = "G07",
                rootPath = root.absolutePath,
                title = "الصف السابع",
                filesCount = 4,
                warningsJson = "[]",
                importedAt = 1L
            ))
            dao.insertBooks(listOf(BookEntity(
                workspaceId = workspaceId,
                bookKey = identity.bookKey,
                editionKey = "2026",
                title = "العلوم",
                subjectKey = "SCI",
                componentKey = null,
                relativePath = relativePath,
                lessonsCount = 0,
                coverPath = "$relativePath/cover.png",
                subjectName = "العلوم",
                gradeName = "الصف السابع الأساسي",
                sourceLayout = "SINGLE_PART_FILE",
                sourceLayoutEvidence = "عنوان الغلاف يحدد الجزء الأول",
                partKey = "P01",
                offset = 1,
                approvalStatus = "DRAFT",
                requiresReview = true,
                totalPdfPages = 4,
                tocPdfPageStart = 2,
                tocPdfPageEnd = 3,
                sourceFileName = "science.pdf",
                sourceSha256 = sourceHash,
                sourceReviewStatus = "VERIFIED"
            )))

            val repo = EduMiniRepository(
                dao = dao,
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context, db.curriculumCatalogDao()),
                aiGenerationService = AiGenerationService(context),
                pdfBookSplitter = null,
                interactivePackageImporter = InteractivePackageImporter(context),
                directWorkspaceBinder = DirectWorkspaceBinder(context, db.curriculumCatalogDao()),
                appContext = context,
                curriculumCatalogDao = db.curriculumCatalogDao()
            )
            val draft = BookIndexIntakeDraft(
                sourceFileName = "science.pdf",
                sourceSha256 = sourceHash,
                totalPdfPages = 4,
                bookTitle = "العلوم",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "تم التحقق من غلاف الجزء الأول",
                partKey = "P01",
                offset = 1,
                editionKey = "2026",
                units = listOf(BookIndexUnitDraft(
                    unitKey = "unit_01",
                    title = "الوحدة الأولى",
                    partKey = "P01",
                    assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                    assignmentSource = IndexAssignmentSource.REVIEWER,
                    assignmentEvidence = "تأكيد المراجع",
                    lessons = listOf(BookIndexLessonDraft(
                        lessonKey = "lesson_01",
                        title = "الدرس الأول",
                        printedPageStart = 1,
                        printedPageEnd = 2,
                        pdfPageStart = 2,
                        pdfPageEnd = 3,
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "مطابقة صفحات الدرس مع صور الأرشيف"
                    ))
                )),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_test"
            )

            val originalArchiveFiles = bookDir.walkTopDown().filter { it.isFile }
                .associate { it.name to sha256Bytes(it.readBytes()) }
            val saved = repo.approveRegisteredBookIndexDraft(draft, workspaceId, relativePath)

            val persistedBook = dao.getBookSnapshot(workspaceId, identity.bookKey)!!
            assertEquals("APPROVED", persistedBook.approvalStatus)
            assertFalse(persistedBook.requiresReview)
            assertEquals(2, persistedBook.tocPdfPageStart)
            assertEquals(3, persistedBook.tocPdfPageEnd)
            assertEquals(relativePath, persistedBook.relativePath)
            assertEquals(sourceHash, persistedBook.sourceSha256)
            assertEquals(1, persistedBook.lessonsCount)

            val persistedUnits = dao.getWorkspaceUnitsForBookSnapshot(workspaceId, identity.bookKey)
            val persistedLessons = dao.getLessonsForBookSnapshot(workspaceId, identity.bookKey)
            val index = dao.getWorkspaceIndexForBook(workspaceId, identity.bookKey)
            assertEquals(1, persistedUnits.size)
            assertEquals("assigned", persistedUnits.single().assignmentStatus)
            assertEquals(1, persistedLessons.size)
            assertEquals(2, persistedLessons.single().pdfPageStart)
            assertEquals(3, persistedLessons.single().pdfPageEnd)
            assertNotNull(index)
            assertTrue(index!!.indexSha256.isNotBlank())
            assertEquals("", index.indexUri)
            assertEquals(1, saved.lessons.count { it.bookKey == identity.bookKey })
            assertEquals(originalArchiveFiles, bookDir.walkTopDown().filter { it.isFile }
                .associate { it.name to sha256Bytes(it.readBytes()) })
        } finally {
            root.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun registeredImageBookIndexApprovalRejectsMissingLessonImageWithoutRoomWrites() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val workspaceId = "ws-registered-image-missing"
        val root = File(context.cacheDir, workspaceId).apply { deleteRecursively(); mkdirs() }
        val relativePath = "G07/2026/SCI/P01"
        val identity = RoomBookIndexProjection.canonicalBookIdentity(
            "G07", "2026", "SCI", null, IndexSourceLayout.SINGLE_PART_FILE, "P01"
        )
        val sourceHash = "b".repeat(64)
        try {
            val bookDir = File(root, relativePath).apply { mkdirs() }
            listOf("cover.png", "1.png").forEach { name ->
                val bitmap = Bitmap.createBitmap(24, 36, Bitmap.Config.ARGB_8888)
                try {
                    File(bookDir, name).outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                } finally {
                    bitmap.recycle()
                }
            }
            val dao = db.eduMiniDao()
            dao.insertWorkspace(WorkspaceEntity(workspaceId, "G07", root.absolutePath, "الصف السابع", 2, "[]", 1L))
            dao.insertBooks(listOf(BookEntity(
                workspaceId = workspaceId,
                bookKey = identity.bookKey,
                editionKey = "2026",
                title = "العلوم",
                subjectKey = "SCI",
                componentKey = null,
                relativePath = relativePath,
                lessonsCount = 0,
                subjectName = "العلوم",
                sourceLayout = "SINGLE_PART_FILE",
                sourceLayoutEvidence = "غلاف الجزء الأول",
                partKey = "P01",
                offset = 1,
                approvalStatus = "DRAFT",
                requiresReview = true,
                totalPdfPages = 4,
                sourceFileName = "science.pdf",
                sourceSha256 = sourceHash,
                sourceReviewStatus = "VERIFIED"
            )))
            val repo = EduMiniRepository(
                dao = dao,
                providerStorage = ProviderStorage(context),
                workspaceImporter = WorkspaceImporter(context, db.curriculumCatalogDao()),
                aiGenerationService = AiGenerationService(context),
                pdfBookSplitter = null,
                interactivePackageImporter = InteractivePackageImporter(context),
                directWorkspaceBinder = DirectWorkspaceBinder(context, db.curriculumCatalogDao()),
                appContext = context,
                curriculumCatalogDao = db.curriculumCatalogDao()
            )
            val draft = BookIndexIntakeDraft(
                sourceFileName = "science.pdf",
                sourceSha256 = sourceHash,
                totalPdfPages = 4,
                bookTitle = "العلوم",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "تم التحقق من غلاف الجزء الأول",
                partKey = "P01",
                offset = 0,
                directImageNumbering = true,
                editionKey = "2026",
                units = listOf(BookIndexUnitDraft(
                    unitKey = "unit_01",
                    title = "الوحدة الأولى",
                    partKey = "P01",
                    assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                    assignmentSource = IndexAssignmentSource.REVIEWER,
                    assignmentEvidence = "تأكيد المراجع",
                    lessons = listOf(BookIndexLessonDraft(
                        lessonKey = "lesson_01",
                        title = "الدرس الأول",
                        printedPageStart = 2,
                        printedPageEnd = 2,
                        assignmentStatus = IndexAssignmentStatus.ASSIGNED,
                        assignmentSource = IndexAssignmentSource.REVIEWER,
                        assignmentEvidence = "نطاق معتمد"
                    ))
                )),
                discoveryMethod = IndexDiscoveryMethod.AI_PROMPT,
                reviewerConfirmed = true,
                reviewerId = "reviewer_test"
            )

            val failure = runCatching {
                repo.approveRegisteredBookIndexDraft(draft, workspaceId, relativePath)
            }.exceptionOrNull()
            assertNotNull(failure)
            assertTrue(failure!!.message.orEmpty().contains("2.png"))
            assertEquals("DRAFT", dao.getBookSnapshot(workspaceId, identity.bookKey)!!.approvalStatus)
            assertTrue(dao.getWorkspaceUnitsForBookSnapshot(workspaceId, identity.bookKey).isEmpty())
            assertTrue(dao.getLessonsForBookSnapshot(workspaceId, identity.bookKey).isEmpty())
            assertEquals(null, dao.getWorkspaceIndexForBook(workspaceId, identity.bookKey))
        } finally {
            root.deleteRecursively()
            db.close()
        }
    }

    @Test
    fun directImageRangesMapToSameNumberedFilesWhileLegacyPdfMappingRemainsUnchanged() {
        val bookPath = "G07/2026/SCI/P01"
        assertEquals(
            listOf("$bookPath/1.png"),
            RoomBookIndexProjection.lessonPageImageRelativePaths(
                bookPath, 1, 1, directImageNumbering = true
            )
        )
        assertEquals(
            (9..12).map { "$bookPath/$it.png" },
            RoomBookIndexProjection.lessonPageImageRelativePaths(
                bookPath, 9, 12, directImageNumbering = true
            )
        )
        assertEquals(
            listOf("$bookPath/1.png"),
            RoomBookIndexProjection.lessonPageImageRelativePaths(bookPath, 2, 2)
        )
        assertEquals(null, RoomBookIndexProjection.pageImageRelativePath(bookPath, 1))
        assertEquals(
            "$bookPath/1.png",
            RoomBookIndexProjection.pageImageRelativePath(bookPath, 1, directImageNumbering = true)
        )
    }

    @Test
    fun approvedLessonSourceRangeUsesV3ImageCoordinatesAndLegacyPdfCoordinates() {
        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/workspace",
            bookKey = "SCI_2026",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "lesson_01",
            title = "الدرس الأول",
            printedPageStart = 1,
            printedPageEnd = 3
        )

        val directRange = LessonSourcePageRangeResolver.resolve("edu.book_index.v3", lesson)
        assertNotNull(directRange)
        assertEquals(1, directRange!!.start)
        assertEquals(3, directRange.end)
        assertEquals(3, directRange.pageCount)
        assertTrue(directRange.directImageNumbering)

        val legacyLesson = lesson.copy(
            printedPageStart = null,
            printedPageEnd = null,
            pdfPageStart = 2,
            pdfPageEnd = 4
        )
        val legacyRange = LessonSourcePageRangeResolver.resolve("edu.book_index.v2", legacyLesson)
        assertNotNull(legacyRange)
        assertEquals(2, legacyRange!!.start)
        assertEquals(4, legacyRange.end)
        assertEquals(3, legacyRange.pageCount)
        assertFalse(legacyRange.directImageNumbering)

        assertEquals(
            null,
            LessonSourcePageRangeResolver.resolve(
                "edu.book_index.v2",
                legacyLesson.copy(pdfPageStart = 1)
            )
        )
    }

    @Test
    fun existingLessonGenerationAttachmentFlowReadsDirectImageNumberedPages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val workspaceRoot = File(context.cacheDir, "direct_lesson_images_${System.currentTimeMillis()}")
        val bookPath = "G07/2026/SCI/P01"
        val bookDir = File(workspaceRoot, bookPath).apply { mkdirs() }
        try {
            listOf("1.png", "2.png").forEach { name ->
                val bitmap = Bitmap.createBitmap(24, 36, Bitmap.Config.ARGB_8888)
                try {
                    File(bookDir, name).outputStream().use { output ->
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            val images = AiGenerationService(context).extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = workspaceRoot.absolutePath,
                bookRelativePath = bookPath,
                pdfPageStart = 1,
                pdfPageEnd = 2,
                directImageNumbering = true
            )
            assertEquals(2, images.size)
            assertTrue(images.all { it.isNotBlank() })
        } finally {
            workspaceRoot.deleteRecursively()
        }
    }

    @Test
    fun lessonImageAttachmentRejectsPageRangesThatWouldRequireSilentSampling() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val workspaceRoot = File(context.cacheDir, "lesson_image_limit_${System.currentTimeMillis()}")
        val bookPath = "G07/2026/SCI/P01"
        val bookDir = File(workspaceRoot, bookPath).apply { mkdirs() }
        try {
            (1..21).forEach { page ->
                val bitmap = Bitmap.createBitmap(24, 36, Bitmap.Config.ARGB_8888)
                try {
                    File(bookDir, "$page.png").outputStream().use { output ->
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            val failure = runCatching {
                AiGenerationService(context).extractWorkspaceLessonPageImagesBase64(
                    workspaceRoot = workspaceRoot.absolutePath,
                    bookRelativePath = bookPath,
                    pdfPageStart = 1,
                    pdfPageEnd = 21,
                    directImageNumbering = true
                )
            }.exceptionOrNull()
            assertTrue("Expected an explicit page-limit error, got: $failure", failure is IllegalArgumentException)
            assertTrue(failure?.message.orEmpty().contains("لم يتم إسقاط أي صفحة"))
        } finally {
            workspaceRoot.deleteRecursively()
        }
    }

    @Test
    fun selectedTocImagesFlowThroughMockGeminiReviewParserAndRoomApproval() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, EduMiniDatabase::class.java)
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()
        val server = MockWebServer()
        val workspaceId = "ws-ai-index-mock-provider"
        val root = File(context.cacheDir, workspaceId).apply { deleteRecursively(); mkdirs() }
        val relativePath = "G07/2026/SCI/P01"
        val identity = RoomBookIndexProjection.canonicalBookIdentity(
            "G07", "2026", "SCI", null, IndexSourceLayout.SINGLE_PART_FILE, "P01"
        )
        val sourceHash = "c".repeat(64)
        val provider = ProviderConfig(
            id = "gemini-mock-profile",
            provider = ProviderType.GEMINI,
            label = "Gemini mock",
            model = "gemini-3.5-flash",
            baseUrl = "",
            apiKey = "test-api-key",
            enabled = true,
            createdAt = 1L
        )
        val responseJson = """
            {
              "bookTitle": "العلوم",
              "gradeName": "الصف السابع الأساسي",
              "gradeKey": "G07",
              "editionKey": "2026",
              "subjectName": "العلوم",
              "subjectKey": "SCI",
              "sourceLayout": "SINGLE_PART_FILE",
              "sourceLayoutEvidence": "عنوان الغلاف يشير إلى الجزء الأول",
              "partKey": "P01",
              "units": [{
                "unitKey": "unit_01",
                "title": "الوحدة الأولى",
                "partKey": "P01",
                "proposedPartKey": "P01",
                "assignmentStatus": "assigned",
                "assignmentSource": "INDEX_EVIDENCE",
                "assignmentEvidence": "عنوان الوحدة ظاهر في صفحة الفهرس",
                "lessons": [{
                  "lessonKey": "lesson_01",
                  "title": "الدرس الأول",
                  "printedPageStart": 1,
                  "printedPageEnd": 2,
                  "assignmentStatus": "assigned",
                  "assignmentEvidence": "مدخل الفهرس يحدد بداية الدرس ونهايته"
                }]
              }],
              "discoveryNotes": ["تم استخراج وحدة ودرس من صور النطاق المحدد"]
            }
        """.trimIndent()
        try {
            server.start()
            val bookDir = File(root, relativePath).apply { mkdirs() }
            listOf("cover.png", "1.png", "2.png", "3.png").forEach { name ->
                val bitmap = Bitmap.createBitmap(32, 48, Bitmap.Config.ARGB_8888)
                try {
                    File(bookDir, name).outputStream().use { output ->
                        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            val dao = db.eduMiniDao()
            dao.insertWorkspace(WorkspaceEntity(
                workspaceId, "G07", root.absolutePath, "الصف السابع", 3, "[]", 1L
            ))
            dao.insertBooks(listOf(BookEntity(
                workspaceId = workspaceId,
                bookKey = identity.bookKey,
                editionKey = "2026",
                title = "العلوم",
                subjectKey = "SCI",
                componentKey = null,
                relativePath = relativePath,
                lessonsCount = 0,
                coverPath = "$relativePath/cover.png",
                subjectName = "العلوم",
                gradeName = "الصف السابع الأساسي",
                sourceLayout = "SINGLE_PART_FILE",
                sourceLayoutEvidence = "عنوان الغلاف",
                partKey = "P01",
                offset = 1,
                approvalStatus = "DRAFT",
                requiresReview = true,
                totalPdfPages = 4,
                tocPdfPageStart = 2,
                tocPdfPageEnd = 3,
                sourceFileName = "science.pdf",
                sourceSha256 = sourceHash,
                sourceReviewStatus = "VERIFIED"
            )))

            val providerStorage = ProviderStorage(context)
            providerStorage.saveProviders(listOf(provider))
            val repository = EduMiniRepository(
                dao = dao,
                providerStorage = providerStorage,
                workspaceImporter = WorkspaceImporter(context, db.curriculumCatalogDao()),
                aiGenerationService = AiGenerationService(
                    context = context,
                    client = OkHttpClient(),
                    geminiEndpointBase = server.url("/v1beta/models").toString().trimEnd('/')
                ),
                pdfBookSplitter = null,
                interactivePackageImporter = InteractivePackageImporter(context),
                directWorkspaceBinder = DirectWorkspaceBinder(context, db.curriculumCatalogDao()),
                appContext = context,
                curriculumCatalogDao = db.curriculumCatalogDao()
            )
            val envelope = """{"candidates":[{"content":{"parts":[{"text":""" + JsonPrimitive(responseJson).toString() + """}]}}],"usageMetadata":{"totalTokenCount":73}}"""
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(envelope))

            val generated = repository.discoverBookIndexFromWorkspaceImages(
                workspaceId = workspaceId,
                sourceFileName = "science.pdf",
                sourcePdfSha256 = sourceHash,
                totalPdfPages = 4,
                workspaceRoot = root.absolutePath,
                bookRelativePath = relativePath,
                tocPageRange = 2..3,
                providers = listOf(provider),
                selectedProvider = ProviderType.GEMINI,
                selectedModelId = "gemini-3.5-flash",
                selectedProfileId = provider.id,
                catalogModels = listOf(AiModelCatalogDefaults.entries.first())
            )
            assertEquals(responseJson, generated.text)
            assertEquals("gemini-3.5-flash", generated.model)
            assertEquals(sourceHash, generated.sourcePdfHash)
            assertTrue(generated.validationIssues.isEmpty())

            val recorded = server.takeRequest()
            assertEquals("/v1beta/models/gemini-3.5-flash:generateContent", recorded.path)
            assertEquals("test-api-key", recorded.getHeader("x-goog-api-key"))
            val requestBody = recorded.body.readUtf8()
            assertFalse(requestBody.contains("application/pdf"))
            assertEquals(2, Regex("inlineData").findAll(requestBody).count())
            assertTrue(requestBody.contains("PDF 2 -> " + relativePath + "/1.png"))
            assertTrue(requestBody.contains("PDF 3 -> " + relativePath + "/2.png"))

            val parsed = BookIndexAiResponseParser.parse(
                generated.text,
                PdfBookInfo("science.pdf", "", 4, sourceHash)
            )
            val canonicalDraft = parsed.copy(
                bookTitle = "العلوم",
                gradeKey = "G07",
                gradeName = "الصف السابع الأساسي",
                subjectKey = "SCI",
                subjectName = "العلوم",
                sourceLayout = IndexSourceLayout.SINGLE_PART_FILE,
                sourceLayoutEvidence = "تحقق المراجع من بنية الجزء",
                partKey = "P01",
                offset = 1,
                editionKey = "2026"
            )
            val reviewedDraft = BookIndexDraftEditor.confirmAllUnitsAndLessons(canonicalDraft).copy(
                reviewerConfirmed = true,
                reviewerId = "reviewer_test"
            )
            assertTrue(reviewedDraft.validationErrors().toString(), reviewedDraft.canApprove())

            val approved = repository.approveRegisteredBookIndexDraft(
                draft = reviewedDraft,
                workspaceId = workspaceId,
                expectedBookRelativePath = relativePath
            )
            val persistedBook = dao.getBookSnapshot(workspaceId, identity.bookKey)!!
            assertEquals("APPROVED", persistedBook.approvalStatus)
            assertEquals("edu.book_index.v3", persistedBook.schemaVersion)
            assertEquals(0, persistedBook.offset)
            assertEquals(2, persistedBook.tocPdfPageStart)
            assertEquals(3, persistedBook.tocPdfPageEnd)
            assertEquals(1, dao.getWorkspaceUnitsForBookSnapshot(workspaceId, identity.bookKey).size)
            val persistedLesson = dao.getLessonsForBookSnapshot(workspaceId, identity.bookKey).single()
            assertEquals(1, persistedLesson.printedPageStart)
            assertEquals(2, persistedLesson.printedPageEnd)
            assertEquals(null, persistedLesson.pdfPageStart)
            assertEquals(null, persistedLesson.pdfPageEnd)
            assertEquals(1, approved.lessons.count { it.bookKey == identity.bookKey })
            assertTrue(dao.getWorkspaceIndexForBook(workspaceId, identity.bookKey)?.indexSha256.orEmpty().isNotBlank())
            assertEquals(1, dao.observeRecentRuns().first().count { it.workspaceId == workspaceId && it.task == "BOOK_INDEX_DISCOVERY" })
        } finally {
            server.shutdown()
            root.deleteRecursively()
            db.close()
        }
    }

}
