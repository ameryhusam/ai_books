package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.local.ConceptEntity
import com.example.model.AchievementBadge
import com.example.model.BadgeCategory
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonRef
import com.example.model.MasteryStatus
import com.example.model.ParentProgressSummary
import com.example.model.PromptTemplateRecord
import com.example.model.QuestionDifficulty
import com.example.model.StudentAssessmentsTab
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.ui.screens.LearnerMasteryScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.QuestionBankScreen
import com.example.ui.screens.StudentContentScreen
import com.example.ui.screens.StudentPathScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi")
class AuditCompletionVerificationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun libraryShortcutReplacesDuplicateBackupButtonsWhenCallbackProvided() {
        var backupSettingsOpened = false
        val book = BookRef(
            bookKey = "BOOK_SCI",
            title = "العلوم",
            subjectKey = "SCI",
            relativePath = "sci.pdf",
            lessonsCount = 1
        )
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "درس الماء"
        )
        val workspace = ImportedWorkspace(
            workspaceId = "ws-g04",
            gradeKey = "G04",
            rootPath = "/tmp/ws",
            title = "الصف الرابع",
            books = listOf(book),
            lessons = listOf(lesson),
            filesCount = 1,
            warnings = emptyList()
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LibraryScreen(
                        workspace = workspace,
                        workspaces = emptyList(),
                        selectedBookKey = "BOOK_SCI",
                        selectedLesson = lesson,
                        activeProvidersCount = 1,
                        isBusy = false,
                        onBindDirectFolder = {},
                        onSelectWorkspace = {},
                        onSelectBook = {},
                        onOpenLesson = {},
                        onOpenBackupSettings = { backupSettingsOpened = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("workspace_tools_drawer"))
        composeRule.onNodeWithTag("library_tools_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("library_screen_scroll")
            .performScrollToNode(hasTestTag("library_open_backup_settings_button"))
        composeRule.onNodeWithTag("library_open_backup_settings_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(backupSettingsOpened)
        composeRule.onAllNodesWithTag("export_backup_json_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("restore_backup_json_button").assertCountEquals(0)
    }

    @Test
    fun parentPrivacyInfoOpensDialogOnDemand() {
        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ParentDashboardScreen(
                        summary = ParentProgressSummary(
                            learner = LearnerProfile(
                                userId = "l1",
                                displayName = "أحمد",
                                enrolledGradeKey = "G04"
                            ),
                            gradeKey = "G04",
                            hasWorkspace = false
                        ),
                        availableLearners = listOf(
                            LearnerProfile(
                                userId = "l1",
                                displayName = "أحمد",
                                enrolledGradeKey = "G04"
                            )
                        ),
                        onSelectLearner = {},
                        activeParentName = "ولي الأمر"
                    )
                }
            }
        }

        composeRule.onAllNodesWithTag("parent_privacy_notice").assertCountEquals(0)
        composeRule.onNodeWithTag("parent_privacy_info_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("خصوصية بيانات المتابعة", substring = true).assertIsDisplayed()
    }

    @Test
    fun studentPathSearchChipAndBadgesSheetWorkWithCompletedUnitCollapsed() {
        var searchOpened = false
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة المكتملة",
            lessonKey = "L01",
            title = "درس مكتمل"
        )
        val completedNode = LearningLessonNode(
            lesson = lesson,
            status = LearningNodeStatus.COMPLETED,
            isCompleted = true,
            draftsCount = 1,
            approvedDraftsCount = 1,
            packagesCount = 0,
            publishedPackagesCount = 0,
            pointsEarned = 20,
            maxPossiblePoints = 20,
            quizPassed = true
        )
        val unitPath = LearningUnitPath(
            unitKey = "U01",
            unitTitle = "الوحدة المكتملة",
            bookTitle = "العلوم",
            completedCount = 1,
            totalCount = 1,
            completionPercent = 100,
            nodes = listOf(completedNode),
            status = UnitCompletionStatus.COMPLETED,
            bookKey = "BOOK_SCI",
            subjectKey = "SCI"
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    StudentPathScreen(
                        summary = DashboardSummary(
                            hasWorkspace = true,
                            totalLessons = 1,
                            completedLessons = 1,
                            currentStreakDays = 2,
                            longestStreakDays = 3,
                            unlockedBadgesCount = 1,
                            badges = listOf(
                                AchievementBadge(
                                    id = "b1",
                                    title = "المواظب",
                                    subtitle = "يومين متتاليين",
                                    unlocked = true,
                                    pointsBonus = 10,
                                    category = BadgeCategory.STREAK,
                                    currentProgress = 1,
                                    targetProgress = 1
                                )
                            ),
                            unitPaths = listOf(unitPath)
                        ),
                        onOpenGlobalSearch = { searchOpened = true }
                    )
                }
            }
        }

        // Completed unit starts collapsed until manually expanded
        composeRule.onAllNodesWithTag("zigzag_stage_node_L01").assertCountEquals(0)
        composeRule.onNodeWithTag("student_path_global_search_button").assertIsDisplayed().performClick()
        assertTrue(searchOpened)

        composeRule.onNodeWithTag("student_path_badges_chip").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_path_badges_sheet").assertIsDisplayed()
    }

    @Test
    fun learnerMasteryTriggersSearchAndConceptRemediation() {
        var searchOpened = false
        var remediated: Pair<String?, TaskType>? = null
        val weakConcept = ConceptMasterySummary(
            conceptTag = "الكسور",
            questionsCount = 4,
            attemptsCount = 4,
            correctCount = 1,
            wrongCount = 3,
            accuracyPercent = 25,
            status = MasteryStatus.NEEDS_REINFORCEMENT
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LearnerMasteryScreen(
                        concepts = listOf(weakConcept),
                        questions = emptyList(),
                        questionStats = emptyMap(),
                        totalPoints = 10,
                        selectedTab = StudentAssessmentsTab.CONCEPTS,
                        onLaunchReinforcement = {},
                        onOpenGlobalSearch = { searchOpened = true },
                        onGenerateConceptRemediation = { tag, task -> remediated = tag to task }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mastery_global_search_button").assertIsDisplayed().performClick()
        assertTrue(searchOpened)

        composeRule.onNodeWithTag("mastery_remediate_concept_الكسور")
            .assertIsDisplayed()
            .performClick()
        assertEquals("الكسور" to TaskType.REMEDIATION, remediated)
    }

    @Test
    fun questionBankExposesGlobalSearchButtonInHero() {
        var searchOpened = false
        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    QuestionBankScreen(
                        questions = emptyList(),
                        questionStats = emptyMap(),
                        selectedLesson = null,
                        hasWorkspace = false,
                        onUpdateQuestion = { _, _, _, _, _, _, _, _, _ -> },
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        onOpenStudio = {},
                        onOpenGlobalSearch = { searchOpened = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("question_bank_global_search_button").assertIsDisplayed().performClick()
        assertTrue(searchOpened)
    }

    @Test
    fun studioAdvancedOptionsSheetShowsTemplatesAndAppliesSelection() {
        var appliedTemplateId: String? = null
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة",
            lessonKey = "L01",
            title = "الدرس الأول"
        )
        val template = PromptTemplateRecord(
            id = "tpl_short",
            title = "شرح مختصر",
            task = TaskType.EXPLANATION,
            instructions = "اشرح بأسلوب مبسط"
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    StudioScreen(
                        selectedLesson = lesson,
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = emptyList(),
                        questionLanguage = "ar",
                        questionStyle = "classic",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = false,
                        sourceText = "",
                        extraInstructions = "",
                        generatedResult = "",
                        displayGeneratedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        lessonPackages = emptyList(),
                        currentLessonTextContent = null,
                        onSaveCurrentAsLessonText = {},
                        onUseStoredLessonTextAsSource = {},
                        onDeleteStoredLessonText = {},
                        teacherNote = null,
                        onDeleteTeacherNote = {},
                        promptTemplates = listOf(template),
                        activePromptTemplateId = "",
                        isBusy = false,
                        onBackToLibrary = {},
                        onSelectLesson = {},
                        onOpenPromptSourcesDialog = {},
                        onPreviewPdf = { _, _, _ -> },
                        onShowFeedback = {},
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
                        onCancelGeneration = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onLaunchInteractiveActivity = { _, _ -> },
                        onPublishInteractiveBundle = {},
                        onOpenStudentStudy = {},
                        onSaveTeacherNote = { _, _ -> },
                        onApplyPromptTemplate = { appliedTemplateId = it.id },
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onLoadCloudDraft = {},
                        onApproveCloudDraft = {},
                        onDeleteCloudDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_advanced_options_button"))
        composeRule.onNodeWithTag("studio_advanced_options_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_advanced_options_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("template_pill_tpl_short").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("tpl_short", appliedTemplateId)
    }

    @Test
    fun studioStickyGenerateBarRemainsVisibleOnComposeTabAndHidesOnOutputTab() {
        var generateInvoked = false
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = "BOOK_SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "U01",
            unitTitle = "الوحدة",
            lessonKey = "L01",
            title = "الدرس الأول"
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    StudioScreen(
                        selectedLesson = lesson,
                        task = TaskType.EXPLANATION,
                        questionCount = 5,
                        selectedQuestionTypeIds = emptyList(),
                        questionLanguage = "ar",
                        questionStyle = "classic",
                        questionDifficulty = QuestionDifficulty.MEDIUM,
                        attachPdfPages = false,
                        sourceText = "نص مصدر",
                        extraInstructions = "",
                        generatedResult = "",
                        displayGeneratedResult = "",
                        packageSourcePages = "",
                        lessonDrafts = emptyList(),
                        cloudDraftsState = SyncUiState.Success(emptyList()),
                        lessonPackages = emptyList(),
                        currentLessonTextContent = null,
                        onSaveCurrentAsLessonText = {},
                        onUseStoredLessonTextAsSource = {},
                        onDeleteStoredLessonText = {},
                        teacherNote = null,
                        onDeleteTeacherNote = {},
                        promptTemplates = emptyList(),
                        activePromptTemplateId = "",
                        isBusy = false,
                        onSelectLesson = {},
                        onOpenPromptSourcesDialog = {},
                        onPreviewPdf = { _, _, _ -> },
                        onShowFeedback = {},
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
                        onGenerate = { generateInvoked = true },
                        onCancelGeneration = {},
                        onSaveEditedDraft = {},
                        onSaveToQuestionBank = {},
                        onLaunchInteractiveActivity = { _, _ -> },
                        onPublishInteractiveBundle = {},
                        onOpenStudentStudy = {},
                        onSaveTeacherNote = { _, _ -> },
                        onApplyPromptTemplate = {},
                        onApproveDraft = {},
                        onLoadDraft = {},
                        onDeleteDraft = {},
                        onLoadCloudDraft = {},
                        onApproveCloudDraft = {},
                        onDeleteCloudDraft = {},
                        onPickInteractivePackage = {},
                        onPreviewPackage = { _, _ -> },
                        onPublishPackage = {},
                        onDeletePackage = {}
                    )
                }
            }
        }

        // Fixed bottom generate bar is immediately visible on Compose tab without scrolling
        composeRule.onNodeWithTag("studio_sticky_generate_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("generate_button").assertIsDisplayed().performClick()
        assertTrue(generateInvoked)

        // Switching to Output tab hides the sticky generate bar
        composeRule.onNodeWithTag("studio_screen_scroll")
            .performScrollToNode(hasTestTag("studio_tab_output"))
        composeRule.onNodeWithTag("studio_tab_output").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("studio_sticky_generate_bar").assertCountEquals(0)
    }

    @Test
    fun questionBankApprovedConceptOffersDirectRemediationAction() {
        var remediated: Pair<String?, TaskType>? = null
        val approvedConcept = ConceptEntity(
            id = "c_approved_1",
            workspaceId = "ws_1",
            conceptKey = "الكسور_المتكافئة",
            title = "الكسور المتكافئة",
            description = "تمثيل الكسر بصور متساوية القيمة",
            sourceEvidence = "ص 18",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-20T00:00:00Z",
            approvedAt = "2026-12-20T01:00:00Z",
            approvedBy = "teacher"
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    QuestionBankScreen(
                        questions = emptyList(),
                        questionStats = emptyMap(),
                        selectedLesson = null,
                        hasWorkspace = true,
                        onToggleReviewed = { _, _ -> },
                        onDeleteQuestion = {},
                        onQuizCompleted = { _, _, _, _ -> },
                        concepts = listOf(approvedConcept),
                        canManageConcepts = true,
                        onOpenStudio = {},
                        onGenerateConceptRemediation = { tag, task -> remediated = tag to task }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("qb_tab_concepts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("question_bank_list")
            .performScrollToNode(hasTestTag("qb_remediate_concept_c_approved_1"))
        composeRule.onNodeWithTag("qb_remediate_concept_c_approved_1")
            .assertIsDisplayed()
            .performClick()
        assertEquals("الكسور_المتكافئة" to TaskType.REMEDIATION, remediated)
    }

    @Test
    fun studentContentMobileBooksShowcaseCanCollapseAndExpand() {
        val mathBook = BookRef(
            bookKey = "BOOK_MATH",
            title = "الرياضيات",
            subjectKey = "MATH",
            relativePath = "books/math",
            lessonsCount = 1,
            subjectName = "الرياضيات"
        )
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "/tmp/ws",
            bookKey = mathBook.bookKey,
            bookTitle = mathBook.title,
            subjectKey = "MATH",
            unitKey = "U01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "L01",
            title = "الدرس الأول"
        )
        val summary = DashboardSummary(
            hasWorkspace = true,
            totalLessons = 1,
            completedLessons = 0,
            bookProgress = listOf(
                BookProgressSummary(
                    book = mathBook,
                    completedLessons = 0,
                    preparedLessons = 1,
                    totalLessons = 1,
                    completionPercent = 0,
                    preparationPercent = 100,
                    earnedPoints = 0
                )
            ),
            unitPaths = listOf(
                LearningUnitPath(
                    bookKey = mathBook.bookKey,
                    bookTitle = mathBook.title,
                    unitKey = "U01",
                    unitTitle = "الوحدة الأولى",
                    completedCount = 0,
                    totalCount = 1,
                    completionPercent = 0,
                    status = UnitCompletionStatus.IN_PROGRESS,
                    nodes = listOf(
                        LearningLessonNode(
                            lesson = lesson,
                            status = LearningNodeStatus.READY,
                            isCompleted = false,
                            draftsCount = 1,
                            approvedDraftsCount = 1,
                            packagesCount = 0,
                            publishedPackagesCount = 0,
                            pointsEarned = 0,
                            maxPossiblePoints = 20
                        )
                    )
                )
            )
        )

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    StudentContentScreen(summary = summary)
                }
            }
        }

        composeRule.onNodeWithTag("student_books_showcase_section").assertIsDisplayed()
        composeRule.onNodeWithTag("student_content_toggle_books_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("student_books_showcase_section").assertCountEquals(0)
        composeRule.onNodeWithTag("student_content_compact_books_bar").assertIsDisplayed()

        composeRule.onNodeWithTag("student_content_toggle_books_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_books_showcase_section").assertIsDisplayed()
    }
}
