package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiModelDefinition
import com.example.data.local.ConceptEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.workspace.RoomBookIndexProjection
import com.example.model.BookRef
import com.example.model.LearnerProfile
import com.example.model.LessonRef
import com.example.model.ParentProgressSummary
import com.example.model.ParentSubjectSummary
import com.example.model.ProviderType
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import com.example.model.QuestionType
import com.example.model.TaskType
import com.example.ui.components.AiModelEditorDialog
import com.example.ui.components.AiSettingsUiMapper
import com.example.ui.components.BookTocImageSelector
import com.example.ui.components.QuestionAnswerInputArea
import com.example.ui.components.SubjectComponentsManagementCard
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiAuditFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tempDirs = mutableListOf<File>()

    @After
    fun cleanupTempDirs() {
        tempDirs.forEach { it.deleteRecursively() }
        tempDirs.clear()
    }

    @Test
    fun subjectComponentsDialogShowsValidationErrorsAndRegistersValidComponent() {
        var registered: Triple<String, String, String>? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    SubjectComponentsManagementCard(
                        grades = mapOf("G04" to "الصف الرابع"),
                        subjects = mapOf("SCI" to "العلوم"),
                        componentsBySubject = mapOf("SCI" to mapOf("STUDENT_BOOK" to "كتاب الطالب")),
                        onRegisterComponent = { subject, key, name ->
                            registered = Triple(subject, key, name)
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("open_add_subject_component_dialog").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تُعرض المواد المتوافقة مع الصف المختار فقط.", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("catalog_component_key_input").performTextInput("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("أدخل رمزاً إنجليزياً من 2 إلى 32 حرفاً يبدأ بحرف كبير", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("catalog_register_component_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("catalog_component_key_input").performTextClearance()
        composeRule.onNodeWithTag("catalog_component_key_input").performTextInput("WORKBOOK")
        composeRule.onNodeWithTag("catalog_component_name_input").performTextInput("كراسة النشاط")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("catalog_register_component_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(Triple("SCI", "WORKBOOK", "كراسة النشاط"), registered)
    }

    @Test
    fun settingsApiKeyFormStaysExpandedWithValidationErrorsWhenInputsInvalid() {
        var form by mutableStateOf(ProviderFormState(baseUrl = "invalid-url"))
        var submitCount = 0
        var providerSelectCalls = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    SettingsScreen(
                        form = form,
                        providers = emptyList(),
                        selectedProvider = ProviderType.GEMINI,
                        modelCatalog = emptyList(),
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        onBackToLibrary = {},
                        onSelectProviderType = {
                            providerSelectCalls++
                            form = form.copy(provider = it)
                        },
                        onBaseUrlChange = { form = form.copy(baseUrl = it) },
                        onApiKeyChange = { form = form.copy(apiKey = it) },
                        onAddOrUpdateProvider = { submitCount++ },
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag("settings_group_ai_providers"))
        composeRule.onNodeWithTag("settings_group_ai_providers").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("open_add_api_key_button")))
        composeRule.onNodeWithTag("open_add_api_key_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("provider_apikey_input").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("provider_type_${ProviderType.OPENAI_COMPATIBLE.id}")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, providerSelectCalls)
        composeRule.onNodeWithTag("provider_baseurl_input").assertExists()

        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("add_provider_button")))
        composeRule.onNodeWithTag("add_provider_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(0, submitCount)
        composeRule.onNodeWithTag("provider_baseurl_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(com.example.data.ai.OpenAiEndpointPolicy.VALIDATION_MESSAGE_AR).assertIsDisplayed()
        composeRule.onNodeWithTag("provider_apikey_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("مفتاح API مطلوب ولا يمكن تركه فارغاً.").assertIsDisplayed()
    }

    @Test
    fun aiModelEditorDialogDisplaysLocalizedArabicLifecycleLabels() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    AiModelEditorDialog(
                        editingModel = null,
                        initialProvider = ProviderType.GEMINI,
                        existingCatalog = emptyList(),
                        providerKeys = emptyList(),
                        isTestingProvider = false,
                        onTestModelCandidate = { _, _ -> },
                        onSave = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("editor_status_${AiModelDefinition.STATUS_AVAILABLE}")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(AiSettingsUiMapper.lifecycleLabel(AiModelDefinition.STATUS_AVAILABLE))
            .assertIsDisplayed()
        composeRule.onNodeWithText(AiSettingsUiMapper.lifecycleLabel(AiModelDefinition.STATUS_DEPRECATED))
            .assertIsDisplayed()
    }

    @Test
    fun questionBankConceptMappingPreloadsExistingLinksFiltersBySearchAndSyncs() {
        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = "SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "lesson_1",
            title = "الطاقة"
        )
        val q1 = QuestionItem(
            id = "q_one",
            workspaceId = "ws-1",
            gradeKey = "G07",
            bookKey = "SCI",
            unitKey = "unit_1",
            lessonKey = "lesson_1",
            lessonTitle = "الطاقة",
            type = QuestionType.MCQ,
            prompt = "السؤال الأول عن الطاقة الحركية",
            options = listOf("أ", "ب"),
            correctAnswer = "أ",
            rationale = "تعليل",
            difficulty = QuestionDifficulty.MEDIUM,
            sourcePages = "4",
            fingerprint = "fp-1",
            reviewed = true,
            createdAt = "2026-01-01T00:00:00Z",
            conceptTag = "الطاقة الحركية",
            sourceType = QuestionSourceType.AI_GENERATED
        )
        val q2 = q1.copy(
            id = "q_two",
            prompt = "السؤال الثاني عن الطاقة الكامنة",
            fingerprint = "fp-2",
            conceptTag = "الطاقة الكامنة"
        )
        val approvedConcept = ConceptEntity(
            id = "c_energy",
            workspaceId = "ws-1",
            conceptKey = "kinetic_energy",
            title = "الطاقة الحركية",
            description = "طاقة الجسم المتحرك",
            sourceEvidence = "صفحة 12",
            reviewStatus = "APPROVED",
            createdAt = "2026-01-01T00:00:00Z"
        )
        var syncedPair: Pair<String, List<String>>? = null
        var savedBloomLevel: String? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionBankScreen(
                        questions = listOf(q1, q2),
                        selectedLesson = lesson,
                        hasWorkspace = true,
                        concepts = listOf(approvedConcept),
                        questionConceptMappings = listOf(
                            QuestionConceptEntity(
                                workspaceId = "ws-1",
                                questionId = "q_one",
                                conceptId = "c_energy",
                                approvedAt = "2026-01-01T00:00:00Z",
                                approvedBy = "teacher_1"
                            )
                        ),
                        canManageConcepts = true,
                        onAddManualQuestion = { _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onCreateLearningObjective = { _, _, _, _, _, level, _, _ ->
                            savedBloomLevel = level
                        },
                        onSyncConceptQuestions = { conceptId, questionIds ->
                            syncedPair = conceptId to questionIds
                        },
                        onOpenStudio = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qb_tab_concepts").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("map_concept_questions_c_energy")))
        composeRule.onNodeWithTag("map_concept_questions_c_energy").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("concept_mapping_row_q_one").assertIsDisplayed()
        composeRule.onAllNodes(isToggleable())[0].assertIsOn()
        composeRule.onAllNodes(isToggleable())[1].assertIsOff()

        composeRule.onNodeWithTag("concept_mapping_search_input").performTextInput("الثاني")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("concept_mapping_row_q_two").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("concept_mapping_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("c_energy" to listOf("q_one", "q_two"), syncedPair)

        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("add_objective_button")))
        composeRule.onNodeWithTag("add_objective_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("objective_editor_title_input").performTextInput("يحسب الطالب الطاقة")
        composeRule.onNodeWithTag("objective_editor_level_dropdown").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("objective_bloom_analyze").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("objective_editor_save_button").performClick()
        composeRule.waitForIdle()

        assertEquals("analyze", savedBloomLevel)
    }

    @Test
    fun studioScreenDeduplicatesQuestionCountControlInBulkQuestionsMode() {
        val book = BookRef(
            bookKey = "SCI_P01",
            title = "العلوم - الفصل الأول",
            subjectKey = "SCI",
            relativePath = "books/SCI_P01",
            lessonsCount = 1,
            subjectName = "العلوم"
        )
        val lesson = LessonRef(
            grade = "G07",
            rootPath = "/tmp/ws",
            bookKey = "SCI_P01",
            bookTitle = book.title,
            subjectKey = "SCI",
            unitKey = "unit_1",
            unitTitle = "الوحدة 1",
            lessonKey = "lesson_1",
            title = "الدرس الأول"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioScreen(
                        selectedLesson = lesson,
                        workspaceBooks = listOf(book),
                        selectedBookKey = book.bookKey,
                        studioGenerationMode = StudioGenerationMode.BULK_QUESTIONS,
                        workspaceLessons = listOf(lesson),
                        task = TaskType.QUESTIONS,
                        questionCount = 5,
                        selectedQuestionTypeIds = QuestionType.DEFAULT_GENERATION_IDS,
                        questionLanguage = "ar",
                        questionStyle = "متنوعة",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = true,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        lessonPackages = emptyList(),
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectTask = {},
                        onQuestionCountChange = {},
                        onQuestionTypesChange = {},
                        onQuestionLanguageChange = {},
                        onQuestionStyleChange = {},
                        onQuestionDifficultyChange = {},
                        onToggleAttachPdfPages = {},
                        onSourceChange = {},
                        onExtraChange = {},
                        onGeneratedResultChange = {},
                        onPackageSourcePagesChange = {},
                        onGenerate = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("question_count_10"))
        composeRule.onNodeWithTag("question_count_10").assertExists()
        composeRule.onAllNodesWithText("العدد: 5").assertCountEquals(0)
    }

    @Test
    fun bookTocImageSelectorQuickPageJumpMovesWithinValidBounds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.cacheDir, "toc_jump_${System.nanoTime()}").apply { mkdirs() }
        tempDirs.add(root)
        val bookRelativePath = "G07/2026/SCI"
        (2..4).forEach { pdfPage ->
            val relativePath = requireNotNull(
                RoomBookIndexProjection.pageImageRelativePath(bookRelativePath, pdfPage)
            )
            val image = File(root, relativePath).apply { parentFile?.mkdirs() }
            val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            try {
                FileOutputStream(image).use { output ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally {
                bitmap.recycle()
            }
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    BookTocImageSelector(
                        workspaceRoot = root.absolutePath,
                        bookRelativePath = bookRelativePath,
                        totalPdfPages = 4,
                        startPage = "",
                        endPage = "",
                        onRangeChanged = { _, _ -> }
                    )
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("صورة صفحة PDF 2")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("toc_jump_page_input").performTextClearance()
        composeRule.onNodeWithTag("toc_jump_page_input").performTextInput("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toc_jump_page_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("toc_jump_page_input").performTextClearance()
        composeRule.onNodeWithTag("toc_jump_page_input").performTextInput("4")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toc_jump_page_button").assertIsEnabled().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithContentDescription("صورة صفحة PDF 4")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("صفحة PDF 4 من 4").assertIsDisplayed()
    }

    @Test
    fun parentDashboardSubjectCardWrapsFooterStatsOn320dpNarrowWidth() {
        val book = BookRef(
            bookKey = "ARAB_P01",
            title = "اللغة العربية - الفصل الدراسي الأول",
            subjectKey = "ARAB",
            relativePath = "books/ARAB_P01",
            lessonsCount = 10,
            subjectName = "اللغة العربية"
        )
        val summary = ParentProgressSummary(
            learner = LearnerProfile.DEFAULT,
            workspaceTitle = "الصف السابع",
            gradeKey = "G07",
            hasWorkspace = true,
            overallCompletionPercent = 65,
            completedLessons = 6,
            totalLessons = 10,
            quizAccuracyPercent = 88,
            subjectSummaries = listOf(
                ParentSubjectSummary(
                    book = book,
                    completedLessons = 6,
                    totalLessons = 10,
                    completionPercent = 60,
                    quizAttemptsCount = 12,
                    quizAccuracyPercent = 88,
                    masteredConceptsCount = 4,
                    weakConceptsCount = 1,
                    statusLabel = "متفوق"
                )
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    Box(modifier = Modifier.width(320.dp)) {
                        ParentDashboardScreen(
                            summary = summary,
                            availableLearners = listOf(LearnerProfile.DEFAULT),
                            onSelectLearner = {}
                        )
                    }
                }
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasTestTag("parent_subject_card_ARAB_P01"))
        composeRule.onNodeWithText("دقة الأسئلة: 88% (12 محاولة)").assertIsDisplayed()
        composeRule.onNodeWithText("مفاهيم متقنة: 4 • تحتاج تقوية: 1").assertIsDisplayed()
    }

    @Test
    fun matchingQuestionRestoresPreExistingCurrentAnswerAndUpdatesCleanly() {
        val question = QuestionItem(
            id = "q_match_1",
            workspaceId = "ws-1",
            gradeKey = "G07",
            bookKey = "SCI",
            unitKey = "unit_1",
            lessonKey = "lesson_1",
            lessonTitle = "الفضاء",
            type = QuestionType.MATCHING,
            prompt = "صل كل جرم سماوي بوصفه",
            options = listOf("الشمس=نجم", "القمر=تابع", "الأرض=كوكب"),
            correctAnswer = "الشمس=نجم;القمر=تابع;الأرض=كوكب",
            rationale = "مراجعة",
            difficulty = QuestionDifficulty.MEDIUM,
            sourcePages = "5",
            fingerprint = "fp-match",
            reviewed = true,
            createdAt = "2026-01-01T00:00:00Z",
            conceptTag = "المجموعة الشمسية",
            sourceType = QuestionSourceType.AI_GENERATED
        )
        var answer by mutableStateOf("الشمس=نجم;القمر=تابع")

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    QuestionAnswerInputArea(
                        question = question,
                        currentAnswer = answer,
                        locked = false,
                        onAnswerChange = { answer = it }
                    )
                }
            }
        }

        composeRule.onAllNodesWithText("نجم").assertCountEquals(2)
        composeRule.onAllNodesWithText("تابع").assertCountEquals(2)

        composeRule.onNodeWithText("الأرض").performClick()
        composeRule.onNodeWithText("كوكب").performClick()
        composeRule.waitForIdle()

        assertTrue(answer.contains("الشمس=نجم"))
        assertTrue(answer.contains("الأرض=كوكب"))
    }
}
