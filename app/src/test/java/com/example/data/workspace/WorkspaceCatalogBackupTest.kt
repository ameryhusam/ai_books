package com.example.data.workspace

import com.example.data.local.BookEntity
import com.example.data.local.AssessmentAttemptEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.ConceptEntity
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.ObjectiveConceptEntity
import com.example.data.local.LessonEntity
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.StudyDayEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.model.LearnerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceCatalogBackupTest {

    @Test
    fun fullBackupRoundTripsRoomBooksUnitsAndLessonPageRangesWithoutDevicePaths() {
        val workspace = WorkspaceEntity(
            workspaceId = "ws-1",
            gradeKey = "G07",
            rootPath = "/device/private/workspace",
            title = "الصف السابع",
            filesCount = 3,
            warningsJson = "[]",
            importedAt = 1234L
        )
        val book = BookEntity(
            workspaceId = "ws-1",
            bookKey = "G07|2026|SCI|BASE|BOTH",
            editionKey = "2026",
            title = "العلوم",
            subjectKey = "SCI",
            componentKey = null,
            relativePath = "G07/2026/SCI/BOTH",
            lessonsCount = 1,
            coverPath = "/old/device/cover.png",
            sourcePdfPath = "/old/device/book.pdf",
            partKey = "BOTH",
            offset = 1,
            approvalStatus = "APPROVED",
            requiresReview = false,
            totalPdfPages = 12,
            sourceFileName = "science.pdf",
            sourceSha256 = "a".repeat(64),
            sourceReviewStatus = "VERIFIED"
        )
        val unit = WorkspaceUnitEntity(
            workspaceId = "ws-1",
            bookKey = book.bookKey,
            unitKey = "unit_01",
            title = "الوحدة الأولى",
            partKey = "P01",
            sortOrder = 0,
            sourceIndexPath = "/old/device/index.json",
            proposedPartKey = null,
            assignmentStatus = "assigned",
            assignmentSource = "REVIEWER",
            assignmentEvidence = "تمت المراجعة"
        )
        val lesson = LessonEntity(
            workspaceId = "ws-1",
            grade = "G07",
            rootPath = "/old/device/workspace",
            bookKey = book.bookKey,
            bookTitle = book.title,
            subjectKey = "SCI",
            componentKey = null,
            unitKey = unit.unitKey,
            unitTitle = unit.title,
            lessonKey = "lesson_01",
            title = "الدرس الأول",
            partKey = "P01",
            pageRange = "2–4",
            printedPageRange = "10–12",
            printedPageStart = 10,
            printedPageEnd = 12,
            pdfPageStart = 2,
            pdfPageEnd = 4,
            sortOrder = 0
        )

        val concept = ConceptEntity(
            id = "concept-math",
            workspaceId = workspace.workspaceId,
            conceptKey = "multiplication",
            title = "الضرب",
            description = "فهم عملية الضرب",
            sourceEvidence = "7 × 8 = 56",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-02T10:00:00Z",
            approvedAt = "2026-12-02T10:05:00Z",
            approvedBy = "teacher-1"
        )
        val mapping = QuestionConceptEntity(
            workspaceId = workspace.workspaceId,
            questionId = "question-1",
            conceptId = concept.id,
            approvedAt = "2026-12-02T10:05:00Z",
            approvedBy = "teacher-1"
        )
        val objective = LearningObjectiveEntity(
            id = "objective-multiply",
            workspaceId = workspace.workspaceId,
            bookKey = book.bookKey,
            unitKey = unit.unitKey,
            lessonKey = lesson.lessonKey,
            objectiveKey = "represent_multiplication",
            title = "يمثل الضرب",
            description = "تمثيل الضرب بجمع متكرر",
            performanceIndicator = "يكتب مجموعاً متكرراً مكافئاً",
            cognitiveLevel = "تطبيق",
            sourceEvidence = "7 × 8 = 56",
            priority = "CORE",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-02T10:00:00Z",
            approvedAt = "2026-12-02T10:05:00Z",
            approvedBy = "teacher-1"
        )
        val objectiveConcept = ObjectiveConceptEntity(
            workspaceId = workspace.workspaceId,
            objectiveId = objective.id,
            conceptId = concept.id,
            approvedAt = "2026-12-02T10:05:00Z",
            approvedBy = "teacher-1"
        )
        val response = QuestionResponseEntity(
            id = "response-1",
            workspaceId = workspace.workspaceId,
            userId = "student-1",
            questionId = "question-1",
            attemptGroupId = "attempt-group-1",
            assessmentAttemptId = "assessment-attempt-1",
            sourceMode = "timed_assessment",
            responseText = "الخطأ في الناتج",
            conceptIdsSnapshotJson = """["concept-math"]""",
            conceptTagSnapshot = "الضرب",
            maxPoints = 1.0,
            gradingStatus = "AI_SUGGESTED",
            gradingMode = "AI_ASSISTED",
            aiSuggestionJson = """{"suggestedPoints":0.7,"maxPoints":1.0}""",
            aiSuggestedPoints = 0.7,
            aiRequiresManualReview = true,
            aiProvider = "Gemini",
            aiModel = "gemini-3.5-flash",
            aiTemplateVersion = 2,
            submittedAt = "2026-12-02T10:10:00Z",
            updatedAt = "2026-12-02T10:11:00Z"
        )
        val attempt = AssessmentAttemptEntity(
            id = "assessment-attempt-1",
            assessmentId = "assessment-1",
            assessmentTitle = "اختبار المفاهيم",
            workspaceId = workspace.workspaceId,
            correctCount = 1,
            totalQuestions = 2,
            scorePercent = 50,
            passed = false,
            durationSeconds = 120,
            earnedXp = 0,
            completedAt = "2026-12-02T10:11:00Z",
            gradingStatus = "PENDING_REVIEW",
            pendingReviewCount = 1,
            pendingEarnedXp = 25,
            passScorePercent = 70
        )
        val raw = WorkspaceExporter.serializeFullBackup(
            workspaceId = workspace.workspaceId,
            drafts = emptyList(),
            questions = emptyList(),
            assessments = emptyList(),
            attempts = listOf(attempt),
            progress = emptyList(),
            notes = emptyList(),
            studyDays = emptyList(),
            templates = emptyList(),
            concepts = listOf(concept),
            questionConcepts = listOf(mapping),
            learningObjectives = listOf(objective),
            objectiveConcepts = listOf(objectiveConcept),
            questionResponses = listOf(response),
            learnerProfiles = listOf(LearnerProfile.DEFAULT),
            workspace = workspace,
            books = listOf(book),
            units = listOf(unit),
            lessons = listOf(lesson)
        )
        val restored = WorkspaceExporter.parseFullBackup(raw)

        assertEquals("G07", restored.workspaceCatalog?.gradeKey)
        assertEquals(book.bookKey, restored.books.single().bookKey)
        assertEquals("G07/2026/SCI/BOTH", restored.books.single().relativePath)
        assertEquals("P01", restored.units.single().partKey)
        assertEquals(2, restored.lessons.single().pdfPageStart)
        assertEquals(4, restored.lessons.single().pdfPageEnd)
        assertEquals("APPROVED", restored.concepts.single().reviewStatus)
        assertEquals("teacher-1", restored.concepts.single().approvedBy)
        assertEquals("concept-math", restored.questionConcepts.single().conceptId)
        assertEquals("represent_multiplication", restored.learningObjectives.single().objectiveKey)
        assertEquals("يمثل الضرب", restored.learningObjectives.single().title)
        assertEquals(objective.id, restored.objectiveConcepts.single().objectiveId)
        assertEquals(concept.id, restored.objectiveConcepts.single().conceptId)
        assertEquals("AI_SUGGESTED", restored.questionResponses.single().gradingStatus)
        assertEquals(0.7, restored.questionResponses.single().aiSuggestedPoints!!, 0.001)
        assertEquals("gemini-3.5-flash", restored.questionResponses.single().aiModel)
        assertEquals("PENDING_REVIEW", restored.attempts.single().gradingStatus)
        assertEquals(1, restored.attempts.single().pendingReviewCount)
        assertEquals(25, restored.attempts.single().pendingEarnedXp)
        assertEquals(70, restored.attempts.single().passScorePercent)
        assertFalse(raw.contains("/old/device"))
        assertFalse(raw.contains("lesson.pdf"))
        assertFalse(raw.contains("lesson.txt"))
        assertFalse(raw.contains("index.json"))
    }
    @Test
    fun workspaceScopeExcludesDeviceGlobalLearnersTemplatesAndStudyDays() {
        val raw = WorkspaceExporter.serializeFullBackup(
            workspaceId = "ws-grade-only",
            drafts = emptyList(),
            questions = emptyList(),
            assessments = emptyList(),
            attempts = emptyList(),
            progress = emptyList(),
            notes = emptyList(),
            studyDays = listOf(
                StudyDayEntity(
                    activityDate = "2026-12-01",
                    actionsCount = 4,
                    lastUpdatedAt = "2026-12-01T18:00:00Z",
                    userId = "learner-local"
                )
            ),
            templates = listOf(
                PromptTemplateEntity(
                    id = "global-template",
                    title = "قالب عام",
                    task = "LESSON_REVIEW",
                    instructions = "تعليمات عامة",
                    createdAt = "2026-12-01T10:00:00Z"
                )
            ),
            learnerProfiles = listOf(
                LearnerProfile(userId = "learner-local", displayName = "متعلم محلي")
            ),
            activeLearnerId = "learner-local",
            backupScope = "WORKSPACE"
        )

        val restored = WorkspaceExporter.parseFullBackup(raw)
        assertEquals("WORKSPACE", restored.backupScope)
        assertTrue(restored.learnerProfiles.isEmpty())
        assertEquals(LearnerProfile.DEFAULT_USER_ID, restored.activeLearnerId)
        assertTrue(restored.studyDays.isEmpty())
        assertTrue(restored.studyDayRecords.isEmpty())
        assertTrue(restored.promptTemplates.isEmpty())
    }

}
