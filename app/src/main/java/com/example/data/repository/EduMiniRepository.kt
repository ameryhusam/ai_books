package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CancellationException
import com.example.data.ai.AiExecutionRequest
import com.example.data.ai.AiGenerationService
import com.example.data.ai.LessonSourceAttachmentMode
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.workspace.BookIndexPromptTemplate
import com.example.data.ai.TemplateResponseAdapter
import com.example.data.ai.QuestionResponseContract
import com.example.data.ai.TemplateOutputValidator
import com.example.data.local.AssessmentAttemptEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.ConceptEntity
import com.example.data.local.AssessmentEntity
import com.example.data.local.BookEntity
import com.example.data.local.DraftEntity
import com.example.data.local.EduMiniDao
import com.example.data.local.EduMiniDatabase
import com.example.data.local.CatalogSeedStateEntity
import com.example.data.local.CurriculumCatalogAliasEntity
import com.example.data.local.CurriculumCatalogDao
import com.example.data.local.CurriculumCatalogEntryEntity
import com.example.data.local.CurriculumCatalogPathResolver
import com.example.data.local.CurriculumGradeSubjectEntity
import com.example.data.local.CurriculumGradeTermEntity
import com.example.data.local.CurriculumSubjectComponentEntity
import com.example.data.workspace.BookMetadataMapper
import com.example.data.local.GenerationRunEntity
import com.example.data.local.InteractivePackageEntity
import com.example.data.local.LessonEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.ObjectiveConceptEntity
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.LessonTextChunkEntity
import com.example.data.local.LessonTextEntity
import com.example.data.local.ParentStudentLinkEntity
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.QuestionAttemptEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.StudyDayEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TeacherNoteEntity
import com.example.data.local.UserAccountEntity
import com.example.domain.content.LessonTextExtractionParser
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.LessonTextChunkRecord
import com.example.model.LessonTextExtractionStatus
import com.example.model.LessonTextSyncStatus
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceIndexEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.data.local.WorkspaceCatalogGraph
import com.example.data.packageimport.InteractiveBundleBuilder
import com.example.data.packageimport.InteractivePackageImporter
import com.example.model.InteractiveActivityModel
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.TeacherProfile
import com.example.data.security.ProviderStorage
import com.example.data.workspace.DirectWorkspaceBinder
import com.example.data.workspace.ExportReceipt
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.UriIO
import com.example.data.workspace.WorkspaceExporter
import com.example.data.workspace.WorkspaceImporter
import com.example.data.workspace.WorkspaceImagePdfConverter
import com.example.data.workspace.RoomBookIndexProjection
import com.example.data.workspace.LessonSourcePageRangeResolver
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.DirectWorkspaceInspection
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.GeneratedResult
import com.example.model.GenerationRunRecord
import com.example.model.ImportedWorkspace
import com.example.model.InteractivePackageRecord
import com.example.model.InteractivePackageReport
import com.example.model.LearningLessonNode
import com.example.model.LearningNodeStatus
import com.example.model.LearningUnitPath
import com.example.model.LessonConceptOption
import com.example.model.LessonQuizCompletionResult
import com.example.model.LessonRef
import com.example.model.LessonTextRecord
import com.example.model.MasteryStatus
import com.example.model.PackageKind
import com.example.model.PdfBookInfo
import com.example.model.PromptTemplateRecord
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.QuestionAttemptRecord
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.QuestionSourceType
import com.example.model.StagedWorkspacePreview
import com.example.model.TaskType
import com.example.model.UnitCompletionStatus
import com.example.model.TeacherNoteRecord
import com.example.model.WorkspaceSummary
import com.example.model.WorkspaceIndexRef
import com.example.model.WorkspaceUnitRef
import com.example.domain.quiz.ExamLaunchValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.Properties
import java.io.FileInputStream
import java.io.FileOutputStream
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument

class StaleDraftRevisionException(
    val expectedVersion: Int,
    val actualVersion: Int,
    task: TaskType
) : IllegalStateException(
    "تغير إصدار مسودة ${task.labelAr} أثناء التوليد (المتوقع: $expectedVersion، الحالي: $actualVersion). أعد تحميل أحدث مسودة قبل المحاولة."
)

class EduMiniRepository(
    private val dao: EduMiniDao,
    private val providerStorage: ProviderStorage,
    private val workspaceImporter: WorkspaceImporter,
    private val aiGenerationService: AiGenerationService,
    private val pdfBookSplitter: PdfBookSplitter? = null,
    private val interactivePackageImporter: InteractivePackageImporter,
    private val directWorkspaceBinder: DirectWorkspaceBinder? = null,
    private val appContext: Context? = null,
    private val curriculumCatalogDao: CurriculumCatalogDao? = null,
    private val roomDatabase: EduMiniDatabase? = null
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val approvalOperationMutex = Mutex()
    private val approvalRecoveryMutex = Mutex()
    @Volatile private var approvalRecoveryComplete = false
    private val _lessonQuizPassPercent = MutableStateFlow(loadStoredLessonQuizPassPercent())
    val lessonQuizPassPercent: StateFlow<Int> = _lessonQuizPassPercent.asStateFlow()
    val questionBankService = QuestionBankService(dao, json)
    private val questionGradingService = QuestionGradingService(
        dao = dao,
        json = json,
        lessonPassPercentProvider = { _lessonQuizPassPercent.value }
    ) { workspaceId, lessonKey, request ->
        executeAiTask(workspaceId, "teacher_question_grading", lessonKey, request)
    }
    private val _parentLinksVersion = MutableStateFlow(0L)
    val parentLinksVersion: StateFlow<Long> = _parentLinksVersion.asStateFlow()
    private val userMigrationMutex = Mutex()
    private val draftPersistenceMutex = Mutex()
    @Volatile private var userMigrationComplete = false

    private fun loadStoredLessonQuizPassPercent(): Int {
        val raw = appContext?.getSharedPreferences(APP_SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
            ?.getInt(KEY_LESSON_QUIZ_PASS_PERCENT, LESSON_QUIZ_PASS_PERCENT)
            ?: LESSON_QUIZ_PASS_PERCENT
        return raw.coerceIn(MIN_LESSON_QUIZ_PASS_PERCENT, MAX_LESSON_QUIZ_PASS_PERCENT)
    }

    fun getLessonQuizPassPercent(): Int = _lessonQuizPassPercent.value

    fun setLessonQuizPassPercent(percent: Int) {
        val clamped = percent.coerceIn(MIN_LESSON_QUIZ_PASS_PERCENT, MAX_LESSON_QUIZ_PASS_PERCENT)
        _lessonQuizPassPercent.value = clamped
        appContext?.getSharedPreferences(APP_SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putInt(KEY_LESSON_QUIZ_PASS_PERCENT, clamped)
            ?.apply()
    }

    val allWorkspaces: Flow<List<WorkspaceSummary>> = dao.observeAllWorkspaces().map { entities ->
        ensureApprovalRecovery()
        entities.map { entity ->
            WorkspaceSummary(
                workspaceId = entity.workspaceId,
                gradeKey = entity.gradeKey,
                title = entity.title,
                filesCount = entity.filesCount,
                importedAt = entity.importedAt
            )
        }
    }

    val recentRuns: Flow<List<GenerationRunRecord>> = dao.observeRecentRuns().map { runs ->
        runs.map { entity ->
            GenerationRunRecord(
                id = entity.id,
                workspaceId = entity.workspaceId,
                lessonKey = entity.lessonKey,
                task = TaskType.fromId(entity.task),
                providerLabel = entity.providerLabel,
                model = entity.model,
                status = entity.status,
                errorSummary = entity.errorSummary,
                createdAt = entity.createdAt,
                durationMs = entity.durationMs,
                tokensUsed = entity.tokensUsed
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeWorkspace(selectedWorkspaceId: String?): Flow<ImportedWorkspace?> {
        val workspaceEntityFlow = if (selectedWorkspaceId.isNullOrBlank()) {
            dao.observeLatestWorkspace()
        } else {
            dao.observeWorkspaceById(selectedWorkspaceId)
        }
        return workspaceEntityFlow.map { entity ->
            ensureApprovalRecovery()
            entity
        }.flatMapLatest { entity ->
            if (entity == null) {
                flowOf(null)
            } else {
                combine(
                    dao.observeBooksForWorkspace(entity.workspaceId),
                    dao.observeLessonsForWorkspace(entity.workspaceId),
                    dao.observeWorkspaceIndexes(entity.workspaceId),
                    dao.observeWorkspaceUnits(entity.workspaceId)
                ) { bookEntities, lessonEntities, indexEntities, unitEntities ->
                    val warnings = runCatching {
                        json.decodeFromString<List<String>>(entity.warningsJson)
                    }.getOrDefault(emptyList())

                    ImportedWorkspace(
                        workspaceId = entity.workspaceId,
                        gradeKey = entity.gradeKey,
                        rootPath = entity.rootPath,
                        title = entity.title,
                        books = bookEntities.map { it.toModel() },
                        lessons = lessonEntities.map { it.toModel(entity.workspaceId) },
                        filesCount = entity.filesCount,
                        warnings = warnings,
                        importedAt = entity.importedAt,
                        indexRecords = indexEntities.map { it.toModel() },
                        units = unitEntities.map { it.toModel() }
                    )
                }
            }
        }
    }


    suspend fun loadCurriculumGrades(): Map<String, String> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getEntries("GRADE")
            .filter { it.isEnabled }
            .associate { it.catalogKey to it.displayName }
    }

    suspend fun loadCurriculumSubjects(): Map<String, String> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getEntries("SUBJECT")
            .filter { it.isEnabled }
            .associate { it.catalogKey to it.displayName }
    }

    suspend fun loadCurriculumComponentsBySubject(
        subjectKeys: Set<String>
    ): Map<String, Map<String, String>> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return subjectKeys.associate { rawKey ->
            val key = rawKey.trim().uppercase(java.util.Locale.ROOT)
            key to catalog.getComponentsForSubject(key).associate { it.catalogKey to it.displayName }
        }
    }

    suspend fun loadAllCurriculumComponentsBySubject(
        subjectKeys: Set<String>
    ): Map<String, List<com.example.ui.CurriculumComponentOption>> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return subjectKeys.associate { rawKey ->
            val key = rawKey.trim().uppercase(java.util.Locale.ROOT)
            key to catalog.getAllComponentsForSubject(key).map { entry ->
                com.example.ui.CurriculumComponentOption(
                    key = entry.catalogKey,
                    displayName = entry.displayName,
                    isEnabled = entry.isEnabled,
                    isBuiltIn = entry.isBuiltIn
                )
            }
        }
    }

    suspend fun registerCurriculumComponent(subjectKey: String, componentKey: String, displayName: String) {
        val catalog = curriculumCatalogDao
            ?: throw IllegalStateException("كتالوج الأقسام غير متاح في مستودع البيانات.")
        val effectiveKey = if (componentKey.trim().isBlank()) {
            generateUniqueCatalogKey(catalog, "COMPONENT", "COMP", displayName)
        } else {
            componentKey
        }
        catalog.registerCustomComponent(subjectKey, effectiveKey, displayName)
    }

    suspend fun renameCurriculumComponent(componentKey: String, newDisplayName: String) {
        val catalog = curriculumCatalogDao
            ?: throw IllegalStateException("كتالوج الأقسام غير متاح في مستودع البيانات.")
        val normalizedKey = componentKey.trim().uppercase(java.util.Locale.ROOT)
        val trimmedName = newDisplayName.trim()
        require(trimmedName.isNotBlank()) { "اسم القسم لا يمكن أن يكون فارغاً." }
        val existing = catalog.getEntry("COMPONENT", normalizedKey)
            ?: throw IllegalArgumentException("القسم غير مسجل في كتالوج Room.")
        catalog.updateDisplayName("COMPONENT", existing.catalogKey, trimmedName)
    }

    suspend fun setCurriculumComponentEnabled(componentKey: String, enabled: Boolean) {
        val catalog = curriculumCatalogDao
            ?: throw IllegalStateException("كتالوج الأقسام غير متاح في مستودع البيانات.")
        val normalizedKey = componentKey.trim().uppercase(java.util.Locale.ROOT)
        val existing = catalog.getEntry("COMPONENT", normalizedKey)
            ?: throw IllegalArgumentException("القسم غير مسجل في كتالوج Room.")
        catalog.setEnabled("COMPONENT", existing.catalogKey, enabled)
    }

    suspend fun loadCurriculumTerms(includeDisabled: Boolean = false): Map<String, String> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getEntries("TERM")
            .filter { includeDisabled || it.isEnabled }
            .associate { it.catalogKey to it.displayName }
    }

    suspend fun loadAllCurriculumEntries(kind: String): List<CurriculumCatalogEntryEntity> {
        val catalog = curriculumCatalogDao ?: return emptyList()
        return catalog.getEntries(kind.trim().uppercase(java.util.Locale.ROOT))
    }

    suspend fun loadCurriculumGradeSubjectsMap(): Map<String, Set<String>> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getAllGradeSubjectsSnapshot()
            .groupBy { it.gradeKey.uppercase(java.util.Locale.ROOT) }
            .mapValues { (_, rows) -> rows.map { it.subjectKey.uppercase(java.util.Locale.ROOT) }.toSet() }
    }

    suspend fun loadCurriculumSubjectGradesMap(): Map<String, Set<String>> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getAllGradeSubjectsSnapshot()
            .groupBy { it.subjectKey.uppercase(java.util.Locale.ROOT) }
            .mapValues { (_, rows) -> rows.map { it.gradeKey.uppercase(java.util.Locale.ROOT) }.toSet() }
    }

    suspend fun loadCurriculumGradeTermsMap(): Map<String, Set<String>> {
        val catalog = curriculumCatalogDao ?: return emptyMap()
        return catalog.getAllGradeTermsSnapshot()
            .groupBy { it.gradeKey.uppercase(java.util.Locale.ROOT) }
            .mapValues { (_, rows) -> rows.map { it.termKey.uppercase(java.util.Locale.ROOT) }.toSet() }
    }

    suspend fun buildCurriculumPromptKeysBlock(): String {
        val catalog = curriculumCatalogDao
        val grades = catalog?.getEntries("GRADE")?.filter { it.isEnabled }?.associate { it.catalogKey to it.displayName }
            ?.takeIf { it.isNotEmpty() } ?: com.example.data.workspace.BookMetadataMapper.allGrades()
        val subjects = catalog?.getEntries("SUBJECT")?.filter { it.isEnabled }?.associate { it.catalogKey to it.displayName }
            ?.takeIf { it.isNotEmpty() } ?: com.example.data.workspace.BookMetadataMapper.allSubjects()
        val components = catalog?.getEntries("COMPONENT")?.filter { it.isEnabled }?.associate { it.catalogKey to it.displayName }
            ?.takeIf { it.isNotEmpty() } ?: com.example.data.workspace.BookMetadataMapper.allComponents()
        val terms = catalog?.getEntries("TERM")?.filter { it.isEnabled }?.associate { it.catalogKey to it.displayName }
            ?.takeIf { it.isNotEmpty() } ?: com.example.data.workspace.BookMetadataMapper.allTerms()
        return buildString {
            append("Grades: ").append(grades.entries.joinToString { "${it.key}=${it.value}" }).append("\n")
            append("Subjects: ").append(subjects.entries.joinToString { "${it.key}=${it.value}" }).append("\n")
            append("Components: ").append(components.entries.joinToString { "${it.key}=${it.value}" }).append("\n")
            append("Terms: ").append(terms.entries.joinToString { "${it.key}=${it.value}" }).append("\n")
        }
    }

    private fun requireCatalogKey(rawKey: String, labelAr: String): String {
        val normalized = rawKey.trim().uppercase(java.util.Locale.ROOT)
        require(Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(normalized)) {
            "رمز $labelAr يجب أن يتكون من 2 إلى 32 حرفاً إنجليزياً كبيراً أو أرقاماً أو _ ويبدأ بحرف."
        }
        return normalized
    }

    private suspend fun generateUniqueCatalogKey(
        catalog: CurriculumCatalogDao,
        kind: String,
        prefix: String,
        displayName: String
    ): String {
        val existingKeys = catalog.getEntries(kind).map { it.catalogKey.uppercase(java.util.Locale.ROOT) }.toSet()
        val asciiSlug = displayName
            .trim()
            .uppercase(java.util.Locale.ROOT)
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .take(24)
        val base = if (asciiSlug.length >= 2 && asciiSlug.first().isLetter()) {
            asciiSlug
        } else {
            val nextNum = (1..999).firstOrNull { "${prefix}_$it" !in existingKeys } ?: 1
            return "${prefix}_$nextNum"
        }
        if (base !in existingKeys) return base
        var idx = 2
        while (idx < 1000) {
            val candidate = "${base.take(26)}_$idx"
            if (candidate !in existingKeys) return candidate
            idx++
        }
        return "${prefix}_${System.currentTimeMillis() % 100000}"
    }

    suspend fun activateOrAddClassroom(
        gradeKey: String?,
        displayName: String,
        termKeys: Set<String> = emptySet(),
        createWorkspace: Boolean = true
    ): ImportedWorkspace? {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الصفوف غير متاح.")
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم الصف لا يمكن أن يكون فارغاً." } }
        val normalizedKey = gradeKey?.trim()?.uppercase(java.util.Locale.ROOT).orEmpty()
        val effectiveKey = if (normalizedKey.isBlank()) {
            generateUniqueCatalogKey(catalog, "GRADE", "CLASS", name)
        } else {
            requireCatalogKey(normalizedKey, "الصف")
        }

        val existing = catalog.getEntry("GRADE", effectiveKey)
        val effectiveTerms = termKeys.ifEmpty {
            catalog.getEntries("TERM").filter { it.isEnabled }.map { it.catalogKey }.toSet()
        }
        if (existing != null) {
            catalog.updateEntry(existing.copy(displayName = name, isEnabled = true))
            if (effectiveTerms.isNotEmpty()) catalog.replaceGradeTerms(effectiveKey, effectiveTerms)
        } else {
            catalog.insertEntry(CurriculumCatalogEntryEntity("GRADE", effectiveKey, name, name, isEnabled = true, isBuiltIn = false))
            if (effectiveTerms.isNotEmpty()) catalog.replaceGradeTerms(effectiveKey, effectiveTerms)
        }

        if (!createWorkspace) return null
        val existingWorkspace = dao.observeAllWorkspaces().first()
            .firstOrNull { it.gradeKey.equals(effectiveKey, ignoreCase = true) }
        return if (existingWorkspace != null) {
            if (existingWorkspace.title != name) {
                updateClassroomTitle(existingWorkspace.workspaceId, name)
            }
            getWorkspaceSnapshot(existingWorkspace.workspaceId)
        } else {
            createClassroom(effectiveKey, name)
        }
    }

    suspend fun addCurriculumGrade(gradeKey: String, displayName: String, termKeys: Set<String> = emptySet()) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الصفوف غير متاح.")
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم الصف لا يمكن أن يكون فارغاً." } }
        val key = if (gradeKey.trim().isBlank()) {
            generateUniqueCatalogKey(catalog, "GRADE", "CLASS", name)
        } else {
            requireCatalogKey(gradeKey, "الصف")
        }
        require(catalog.getEntry("GRADE", key) == null) { "رمز الصف ($key) موجود مسبقاً." }
        catalog.insertEntry(CurriculumCatalogEntryEntity("GRADE", key, name, name, isEnabled = true, isBuiltIn = false))
        val effectiveTerms = termKeys.ifEmpty { catalog.getEntries("TERM").filter { it.isEnabled }.map { it.catalogKey }.toSet() }
        if (effectiveTerms.isNotEmpty()) catalog.replaceGradeTerms(key, effectiveTerms)
    }

    suspend fun updateCurriculumGrade(gradeKey: String, displayName: String, enabled: Boolean, termKeys: Set<String>) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الصفوف غير متاح.")
        val key = gradeKey.trim().uppercase(java.util.Locale.ROOT)
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم الصف لا يمكن أن يكون فارغاً." } }
        val existing = catalog.getEntry("GRADE", key) ?: throw IllegalArgumentException("الصف غير مسجل في الكتالوج.")
        catalog.updateEntry(existing.copy(displayName = name, isEnabled = enabled))
        catalog.replaceGradeTerms(key, termKeys)
    }

    /** Returns true if removed from active classrooms/hard-deleted, false if disabled due to linked books/learners. */
    suspend fun deleteOrDisableCurriculumGrade(gradeKey: String): Boolean {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الصفوف غير متاح.")
        val key = gradeKey.trim().uppercase(java.util.Locale.ROOT)
        val existing = catalog.getEntry("GRADE", key)
        val hasProtectedData = dao.countBooksForGrade(key) > 0 || dao.countLearnersForGrade(key) > 0
        if (hasProtectedData) {
            if (existing != null) catalog.setEnabled("GRADE", existing.catalogKey, false)
            return false
        }
        val emptyWorkspaces = dao.observeAllWorkspaces().first()
            .filter { it.gradeKey.equals(key, ignoreCase = true) }
        emptyWorkspaces.forEach { ws -> deleteWorkspace(ws.workspaceId, ws.rootPath) }

        if (existing != null) {
            if (!existing.isBuiltIn) {
                catalog.deleteAllSubjectsForGrade(existing.catalogKey)
                catalog.deleteAllTermsForGrade(existing.catalogKey)
                catalog.deleteAliasesForTarget("GRADE", existing.catalogKey)
                catalog.deleteEntry("GRADE", existing.catalogKey)
            } else if (!existing.isEnabled) {
                // Restore built-in catalog grade availability when its empty classroom is removed.
                catalog.setEnabled("GRADE", existing.catalogKey, true)
            }
        }
        return true
    }

    suspend fun addCurriculumTerm(termKey: String, displayName: String) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الفصول الدراسية غير متاح.")
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم الفصل الدراسي لا يمكن أن يكون فارغاً." } }
        val key = if (termKey.trim().isBlank()) {
            generateUniqueCatalogKey(catalog, "TERM", "TERM", name)
        } else {
            requireCatalogKey(termKey, "الفصل")
        }
        require(catalog.getEntry("TERM", key) == null) { "رمز الفصل ($key) موجود مسبقاً." }
        catalog.insertEntry(CurriculumCatalogEntryEntity("TERM", key, name, name, isEnabled = true, isBuiltIn = false))
    }

    suspend fun updateCurriculumTerm(termKey: String, displayName: String, enabled: Boolean) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الفصول الدراسية غير متاح.")
        val key = termKey.trim().uppercase(java.util.Locale.ROOT)
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم الفصل الدراسي لا يمكن أن يكون فارغاً." } }
        val existing = catalog.getEntry("TERM", key) ?: throw IllegalArgumentException("الفصل غير مسجل في الكتالوج.")
        catalog.updateEntry(existing.copy(displayName = name, isEnabled = enabled))
    }

    suspend fun deleteOrDisableCurriculumTerm(termKey: String): Boolean {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الفصول الدراسية غير متاح.")
        val key = termKey.trim().uppercase(java.util.Locale.ROOT)
        val existing = catalog.getEntry("TERM", key) ?: return false
        if (dao.countBooksForTerm(key) > 0) {
            catalog.setEnabled("TERM", existing.catalogKey, false)
            return false
        }
        catalog.deleteAllGradesForTerm(existing.catalogKey)
        catalog.deleteAliasesForTarget("TERM", existing.catalogKey)
        catalog.deleteEntry("TERM", existing.catalogKey)
        return true
    }

    suspend fun addCurriculumSubject(subjectKey: String, displayName: String, gradeKeys: Set<String>) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج المواد غير متاح.")
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم المادة لا يمكن أن يكون فارغاً." } }
        val key = if (subjectKey.trim().isBlank()) {
            generateUniqueCatalogKey(catalog, "SUBJECT", "SUBJ", name)
        } else {
            requireCatalogKey(subjectKey, "المادة")
        }
        require(catalog.getEntry("SUBJECT", key) == null) { "رمز المادة ($key) موجود مسبقاً." }
        catalog.insertEntry(CurriculumCatalogEntryEntity("SUBJECT", key, name, name, isEnabled = true, isBuiltIn = false))
        if (gradeKeys.isNotEmpty()) catalog.replaceSubjectGrades(key, gradeKeys)
    }

    suspend fun updateCurriculumSubject(subjectKey: String, displayName: String, enabled: Boolean, gradeKeys: Set<String>) {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج المواد غير متاح.")
        val key = subjectKey.trim().uppercase(java.util.Locale.ROOT)
        val name = displayName.trim().also { require(it.isNotEmpty()) { "اسم المادة لا يمكن أن يكون فارغاً." } }
        val existing = catalog.getEntry("SUBJECT", key) ?: throw IllegalArgumentException("المادة غير مسجلة في الكتالوج.")
        catalog.updateEntry(existing.copy(displayName = name, isEnabled = enabled))
        catalog.replaceSubjectGrades(key, gradeKeys)
    }

    suspend fun deleteOrDisableCurriculumSubject(subjectKey: String): Boolean {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج المواد غير متاح.")
        val key = subjectKey.trim().uppercase(java.util.Locale.ROOT)
        val existing = catalog.getEntry("SUBJECT", key) ?: return false
        if (dao.countBooksForSubject(key) > 0) {
            catalog.setEnabled("SUBJECT", existing.catalogKey, false)
            return false
        }
        catalog.deleteAllGradesForSubject(existing.catalogKey)
        catalog.deleteAllComponentsForSubject(existing.catalogKey)
        catalog.deleteAliasesForTarget("SUBJECT", existing.catalogKey)
        catalog.deleteEntry("SUBJECT", existing.catalogKey)
        return true
    }

    suspend fun unlinkOrDisableSubjectComponent(subjectKey: String, componentKey: String): Boolean {
        val catalog = curriculumCatalogDao ?: throw IllegalStateException("كتالوج الأقسام غير متاح.")
        val normSubject = subjectKey.trim().uppercase(java.util.Locale.ROOT)
        val normComp = componentKey.trim().uppercase(java.util.Locale.ROOT)
        if (dao.countBooksForSubjectComponent(normSubject, normComp) > 0) {
            catalog.setEnabled("COMPONENT", normComp, false)
            return false
        }
        catalog.deleteSubjectComponent(normSubject, normComp)
        if (catalog.getSubjectsForComponent(normComp).isEmpty() && dao.countBooksUsingComponent(normComp) == 0) {
            catalog.deleteAliasesForTarget("COMPONENT", normComp)
            catalog.deleteEntry("COMPONENT", normComp)
        }
        return true
    }

    suspend fun getWorkspaceSnapshot(workspaceId: String? = null): ImportedWorkspace? =
        observeWorkspace(workspaceId).first()

    suspend fun updateBookTocPageRange(
        workspaceId: String,
        bookKey: String,
        startPage: Int,
        endPage: Int
    ) = withContext(Dispatchers.IO) {
        val book = dao.getBookSnapshot(workspaceId, bookKey)
            ?: throw IllegalArgumentException("الكتاب المحدد غير مسجل في Room.")
        require(book.totalPdfPages >= 2) { "لا توجد صفحات محتوى مسجلة لهذا الكتاب." }
        require(startPage >= 2 && endPage >= startPage && endPage <= book.totalPdfPages) {
            "نطاق الفهرس يجب أن يكون متتابعاً بين الصفحة 2 و${book.totalPdfPages}، مع استثناء الغلاف."
        }
        check(dao.updateBookTocPageRange(workspaceId, bookKey, startPage, endPage) == 1) {
            "تعذر حفظ نطاق صفحات الفهرس في Room."
        }
    }

    suspend fun bindWorkspacePageImageFolder(treeUri: Uri, workspaceId: String): ImportedWorkspace =
        withContext(Dispatchers.IO) {
            require(UriIO.isTreeUri(treeUri.toString())) { "يجب اختيار مجلد مساحة العمل وليس ملفاً منفرداً." }
            val workspace = dao.getWorkspaceByIdSnapshot(workspaceId)
                ?: throw IllegalStateException("استعد نسخة قاعدة Room أولاً قبل ربط مجلد الصور.")
            val books = dao.getBooksForWorkspaceSnapshot(workspaceId)
            val lessons = dao.getLessonsForWorkspaceSnapshot(workspaceId)
            val root = "safroot::$treeUri::"
            val requiredImages = requiredLessonImagePaths(books, lessons)
            val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب للتحقق من صور الصفحات.")
            requiredImages.forEach { relative ->
                val imageUri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, root, relative)
                    ?: throw IllegalStateException("صورة صفحة مطلوبة غير موجودة في المجلد المختار: $relative")
                context.contentResolver.openInputStream(imageUri).use { input ->
                    val signature = ByteArray(8)
                    check(input != null && input.read(signature) == 8 &&
                        signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))) {
                        "ملف صورة الصفحة غير صالح: $relative"
                    }
                }
            }
            dao.insertWorkspace(
                workspace.copy(
                    rootPath = root,
                    filesCount = requiredImages.size,
                    importedAt = System.currentTimeMillis()
                )
            )
            observeWorkspace(workspaceId).first()
                ?: throw IllegalStateException("تعذر إعادة تحميل مساحة العمل بعد ربط الصور.")
        }

    suspend fun validateWorkspacePageImages(workspaceId: String): Int = withContext(Dispatchers.IO) {
        val workspace = dao.getWorkspaceByIdSnapshot(workspaceId)
            ?: throw IllegalStateException("مساحة العمل غير موجودة في Room.")
        val books = dao.getBooksForWorkspaceSnapshot(workspaceId)
        val lessons = dao.getLessonsForWorkspaceSnapshot(workspaceId)
        val requiredImages = requiredLessonImagePaths(books, lessons)
        val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب للتحقق من صور الصفحات.")
        requiredImages.forEach { relative ->
            val readable = when {
                workspace.rootPath.startsWith("safroot::") -> {
                    val uri = DirectWorkspaceBinder.resolveSafPackageAssetUri(context, workspace.rootPath, relative)
                    uri?.let { context.contentResolver.openInputStream(it)?.use { stream ->
                        val signature = ByteArray(8)
                        stream.read(signature) == 8 &&
                            signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
                    } } == true
                }
                else -> {
                    val image = File(workspace.rootPath, relative)
                    image.isFile && image.length() >= 8L && image.inputStream().use { stream ->
                        val signature = ByteArray(8)
                        stream.read(signature) == 8 &&
                            signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
                    }
                }
            }
            check(readable) { "صورة صفحة مطلوبة مفقودة أو غير صالحة: $relative" }
        }
        requiredImages.size
    }

    private fun requiredLessonImagePaths(
        books: List<BookEntity>,
        lessons: List<LessonEntity>
    ): Set<String> {
        val booksByKey = books.associateBy { it.bookKey }
        return lessons.flatMap { lesson ->
            val book = booksByKey[lesson.bookKey]
                ?: throw IllegalStateException("الدرس ${lesson.title} لا يرتبط بكتاب موجود في Room.")
            val directImageNumbering = book.schemaVersion == "edu.book_index.v3"
            com.example.data.workspace.RoomBookIndexProjection.lessonPageImageRelativePaths(
                book.relativePath,
                if (directImageNumbering) lesson.printedPageStart else lesson.pdfPageStart,
                if (directImageNumbering) lesson.printedPageEnd else lesson.pdfPageEnd,
                directImageNumbering = directImageNumbering
            )
        }.toSet()
    }

    suspend fun importWorkspacePageImagesZip(uri: Uri, workspaceId: String): Int =
        withContext(Dispatchers.IO) {
            val workspace = dao.getWorkspaceByIdSnapshot(workspaceId)
                ?: throw IllegalStateException("يجب استعادة نسخة Room الاحتياطية أولاً؛ لا توجد مساحة عمل بهذا المعرّف.")
            val books = dao.getBooksForWorkspaceSnapshot(workspaceId)
            val knownBookPageCounts = books.associate { it.relativePath to it.totalPdfPages }
            require(knownBookPageCounts.isNotEmpty()) {
                "لا توجد كتب مسجلة في Room لاستقبال أرشيف الصور."
            }
            val importedCount = workspaceImporter.importPageImagesZip(
                uri = uri,
                workspaceRootPath = workspace.rootPath,
                knownBookPageCounts = knownBookPageCounts
            )
            val updatedFileCount = File(workspace.rootPath).walkTopDown().count { it.isFile }
            dao.insertWorkspace(workspace.copy(
                filesCount = updatedFileCount,
                importedAt = System.currentTimeMillis()
            ))
            importedCount
        }

    suspend fun importWorkspaceBookImagesFolder(
        treeUri: Uri,
        workspaceId: String,
        bookKey: String
    ): Int = withContext(Dispatchers.IO) {
        val workspace = dao.getWorkspaceByIdSnapshot(workspaceId)
            ?: throw IllegalStateException("لا توجد مساحة عمل مسجلة في Room بهذا المعرّف.")
        val book = dao.getBookSnapshot(workspaceId, bookKey)
            ?: throw IllegalArgumentException("لا يمكن استيراد الصور؛ الكتاب المحدد غير مسجل في Room.")
        require(book.totalPdfPages > 0) {
            "بيانات عدد صفحات الكتاب غير متاحة في Room؛ لا يمكن اعتماد أرشيف صور غير مكتمل."
        }
        val importedCount = workspaceImporter.importPageImagesFromTreeUri(
            treeUri = treeUri,
            workspaceRootPath = workspace.rootPath,
            registeredBookRelativePath = book.relativePath,
            totalPdfPages = book.totalPdfPages
        )
        val updatedFileCount = File(workspace.rootPath).walkTopDown().count { it.isFile }
        dao.insertWorkspace(workspace.copy(
            filesCount = updatedFileCount,
            importedAt = System.currentTimeMillis()
        ))
        importedCount
    }

    suspend fun inspectWorkspaceZip(
        uri: Uri,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): StagedWorkspacePreview {
        return workspaceImporter.inspectZipFromUri(uri, onProgress)
    }

    suspend fun commitStagedWorkspaces(
        preview: StagedWorkspacePreview,
        selectedGrades: List<String>,
        allowReviewImport: Boolean = false,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): List<ImportedWorkspace> {
        val grades = selectedGrades.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
        require(grades.isNotEmpty()) { "يجب اختيار صف واحد على الأقل." }

        val existingByGrade = dao.observeAllWorkspaces().first()
            .filter { it.gradeKey.trim().uppercase() in grades }
            .groupBy { it.gradeKey.trim().uppercase() }
        val ambiguousGrades = existingByGrade.filterValues { it.size > 1 }.keys
        require(ambiguousGrades.isEmpty()) {
            "توجد أكثر من مساحة عمل مسجلة للصفوف " + ambiguousGrades.sorted().joinToString("، ") +
                "؛ لم يتم الاستيراد لتجنب تحديث مساحة غير مقصودة."
        }

        val staged = workspaceImporter.commitStagedGrades(
            preview = preview,
            selectedGrades = grades,
            allowReviewImport = allowReviewImport
        ) { stage, percent ->
            onProgress(stage, (percent * 0.88f).toInt().coerceIn(1, 88))
        }
        val replacements = staged.map { incoming ->
            val existing = existingByGrade[incoming.gradeKey.trim().uppercase()]?.singleOrNull()
            val targetWorkspaceId = existing?.workspaceId ?: incoming.workspaceId
            incoming.copy(
                workspaceId = targetWorkspaceId,
                lessons = incoming.lessons.map { lesson -> lesson.copy(workspaceId = targetWorkspaceId) }
            )
        }
        val backupRestoreTargets = mutableSetOf<String>()
        val preparedReplacements = try {
            replacements.map { incoming ->
                val backupFile = File(incoming.rootPath, "full_backup.json")
                if (!backupFile.isFile) return@map incoming
                val rawBackup = backupFile.readText(Charsets.UTF_8)
                val backupBundle = WorkspaceExporter.parseFullBackup(rawBackup)
                val backupGrade = backupBundle.workspaceCatalog?.gradeKey
                when {
                    backupGrade != null && !backupGrade.equals(incoming.gradeKey, ignoreCase = true) -> incoming.copy(
                        warnings = (incoming.warnings + "تم تخطي بيانات التعلم في full_backup.json لأن الصف المسجل فيها لا يطابق " + incoming.gradeKey + ".").distinct()
                    )
                    backupGrade == null && replacements.size > 1 -> incoming.copy(
                        warnings = (incoming.warnings + "تم تخطي full_backup.json لعدم وجود هوية صف موثوقة في أرشيف متعدد الصفوف.").distinct()
                    )
                    else -> {
                        backupRestoreTargets.add(incoming.workspaceId)
                        incoming
                    }
                }
            }
        } catch (error: Exception) {
            staged.forEach { deleteManagedWorkspaceDirectory(it.rootPath) }
            throw error
        }

        val database = roomDatabase
            ?: throw IllegalStateException("يجب تهيئة EduMiniDatabase لاستعادة حزمة مساحة العمل ذرياً.")
        try {
            database.withTransaction {
                onProgress("حفظ الصفوف والمواد في قاعدة البيانات", 92)
                val graphs = mutableListOf<WorkspaceCatalogGraph>()
                for (incoming in preparedReplacements) graphs.add(toWorkspaceCatalogGraph(incoming))
                dao.syncDirectWorkspaceCatalogBatch(graphs)
                for (incoming in preparedReplacements.filter { it.workspaceId in backupRestoreTargets }) {
                    onProgress("استعادة بيانات Room للصف " + incoming.gradeKey, 96)
                    val backupFile = File(incoming.rootPath, "full_backup.json")
                    importFullBackupJson(
                        rawJson = backupFile.readText(Charsets.UTF_8),
                        targetWorkspaceId = incoming.workspaceId,
                        restoreDeviceScopedState = false
                    )
                }
            }
        } catch (error: Exception) {
            // The Room transaction rolls back every selected grade; discard only staged files.
            staged.forEach { deleteManagedWorkspaceDirectory(it.rootPath) }
            throw error
        }

        onProgress("اكتمل تحديث الصفوف والمواد", 100)
        // Keep replaced managed folders: other Room records may still reference their files.
        // Cleanup requires a separate reference audit and explicit migration/retention policy.
        return preparedReplacements
    }

    fun discardStagedPreview(preview: StagedWorkspacePreview) {
        workspaceImporter.discardStagedPreview(preview)
    }

    suspend fun importWorkspaceZip(uri: Uri): ImportedWorkspace {
        val imported = workspaceImporter.importFromUri(uri)
        val existingGrade = dao.observeAllWorkspaces().first().firstOrNull {
            it.gradeKey.equals(imported.gradeKey, ignoreCase = true)
        }
        if (existingGrade != null) {
            File(imported.rootPath).deleteRecursively()
            val localized = BookMetadataMapper.gradeDisplayName(imported.gradeKey) ?: imported.gradeKey
            throw IllegalStateException(
                "$localized مسجل مسبقاً؛ أوقفنا الاستيراد لمنع إنشاء نسخة مكررة. استخدم مسار تحديث مساحة العمل الحالية."
            )
        }
        val database = roomDatabase
            ?: throw IllegalStateException("يجب تهيئة EduMiniDatabase لاستيراد مساحة العمل ذرياً.")
        try {
            database.withTransaction {
                val backupFile = File(imported.rootPath, "full_backup.json")
                val rawBackup = backupFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)
                if (rawBackup != null) {
                    val backupGrade = WorkspaceExporter.parseFullBackup(rawBackup).workspaceCatalog?.gradeKey
                    require(backupGrade == null || backupGrade.equals(imported.gradeKey, ignoreCase = true)) {
                        val localized = BookMetadataMapper.gradeDisplayName(imported.gradeKey) ?: imported.gradeKey
                        "بيانات full_backup.json لا تخص $localized؛ أوقفنا الاستعادة لمنع ربط بيانات صف آخر."
                    }
                }
                saveImportedWorkspace(imported)
                if (rawBackup != null) {
                    importFullBackupJson(
                        rawJson = rawBackup,
                        targetWorkspaceId = imported.workspaceId,
                        restoreDeviceScopedState = false
                    )
                }
            }
            return imported
        } catch (error: Exception) {
            File(imported.rootPath).deleteRecursively()
            throw error
        }
    }

    suspend fun inspectDirectTreeUri(
        treeUri: Uri,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): DirectWorkspaceInspection {
        val binder = directWorkspaceBinder
            ?: throw IllegalStateException("أداة ربط مساحة العمل المباشرة غير مهيأة")
        return binder.inspectTreeUri(treeUri, onProgress)
    }

    suspend fun createClassroom(gradeKey: String, title: String): ImportedWorkspace {
        val cleanGrade = gradeKey.trim().uppercase()
        require(cleanGrade.isNotBlank()) { "يرجى إدخال رمز الصف الدراسي (مثل G05)." }
        val localized = BookMetadataMapper.gradeDisplayName(cleanGrade) ?: "الصف $cleanGrade"
        val existing = dao.observeAllWorkspaces().first()
            .firstOrNull { it.gradeKey.equals(cleanGrade, ignoreCase = true) }
        require(existing == null) { "$localized موجود مسبقاً." }
        val cleanTitle = title.trim().ifBlank { localized }
        val sanitizedKey = cleanGrade.lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "class" }
        val workspace = ImportedWorkspace(
            workspaceId = "class_${sanitizedKey}_${java.util.UUID.randomUUID().toString().take(6)}",
            gradeKey = cleanGrade,
            rootPath = "",
            title = cleanTitle,
            books = emptyList(),
            lessons = emptyList(),
            filesCount = 0,
            warnings = emptyList(),
            importedAt = System.currentTimeMillis()
        )
        saveImportedWorkspace(workspace)
        return workspace
    }

    suspend fun updateClassroomTitle(workspaceId: String, newTitle: String) {
        val cleanTitle = newTitle.trim()
        require(cleanTitle.isNotEmpty()) { "اسم الصف لا يمكن أن يكون فارغاً." }
        dao.updateWorkspaceTitle(workspaceId, cleanTitle)
    }

    suspend fun bindDirectWorkspace(
        rootUriOrPath: String,
        gradeKey: String,
        onProgress: (String, Int) -> Unit = { _, _ -> },
        allowReviewImport: Boolean = false
    ): ImportedWorkspace {
        val binder = directWorkspaceBinder
            ?: throw IllegalStateException("أداة ربط مساحة العمل المباشرة غير مهيأة")
        val bound = binder.bindSingleGrade(
            rootUriOrPath = rootUriOrPath,
            gradeKey = gradeKey,
            onProgress = onProgress,
            allowReviewImport = allowReviewImport
        )
        val existingMatches = dao.observeAllWorkspaces().first().filter {
            it.gradeKey.equals(bound.workspace.gradeKey, ignoreCase = true)
        }
        require(existingMatches.size <= 1) {
            "توجد أكثر من مساحة عمل مسجلة للصف ${bound.workspace.gradeKey}؛ لم يتم الربط لتجنب تحديث مساحة غير مقصودة."
        }
        val existing = existingMatches.singleOrNull()
        val targetWorkspaceId = existing?.workspaceId ?: bound.workspace.workspaceId
        val workspaceToSave = bound.workspace.copy(
            workspaceId = targetWorkspaceId,
            lessons = bound.workspace.lessons.map { it.copy(workspaceId = targetWorkspaceId) }
        )
        val questionsToSave = bound.preloadedQuestions.map { it.copy(workspaceId = targetWorkspaceId) }
        val packagesToSave = bound.preloadedInteractivePackages.map { it.copy(workspaceId = targetWorkspaceId) }

        saveImportedWorkspace(workspaceToSave)
        if (questionsToSave.isNotEmpty()) {
            val existingFingerprints = dao.observeQuestionsForWorkspace(targetWorkspaceId)
                .first()
                .map { "${it.bookKey}|${it.unitKey}|${it.lessonKey}|${it.fingerprint}" }
                .toHashSet()
            val toInsert = questionsToSave.filter {
                "${it.bookKey}|${it.unitKey}|${it.lessonKey}|${it.fingerprint}" !in existingFingerprints
            }
            if (toInsert.isNotEmpty()) {
                dao.insertQuestions(toInsert.map { it.toEntity() })
            }
        }
        if (packagesToSave.isNotEmpty()) {
            val existingById = dao.observePackagesForWorkspace(targetWorkspaceId)
                .first()
                .associateBy { it.id }
            packagesToSave.forEach { pkg ->
                val existingPackage = existingById[pkg.id]
                if (existingPackage == null || existingPackage.rootDir != pkg.rootDir ||
                    existingPackage.entryFile != pkg.entryFile || existingPackage.reportJson != pkg.reportJson
                ) {
                    dao.insertInteractivePackage(pkg)
                }
            }
        }
        // Do not delete the previous workspace directory here. Package and learning records
        // may still reference files under its root; cleanup is deferred until references migrate.
        return workspaceToSave
    }

    suspend fun bindDirectWorkspaces(
        rootUriOrPath: String,
        gradeKeys: List<String>,
        onProgress: (String, Int) -> Unit = { _, _ -> },
        allowReviewImport: Boolean = false
    ): List<ImportedWorkspace> {
        val cleanGrades = gradeKeys.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
        if (cleanGrades.isEmpty()) return emptyList()
        val bound = mutableListOf<ImportedWorkspace>()
        val failures = mutableListOf<String>()
        for ((index, gradeKey) in cleanGrades.withIndex()) {
            val basePercent = 10 + index * 80 / cleanGrades.size
            onProgress("بدء ربط الصف $gradeKey (${index + 1}/${cleanGrades.size})", basePercent)
            runCatching {
                bindDirectWorkspace(
                    rootUriOrPath = rootUriOrPath,
                    gradeKey = gradeKey,
                    onProgress = { stage, percent ->
                        onProgress("$gradeKey: $stage", (basePercent + percent * 80 / cleanGrades.size / 100).coerceAtMost(95))
                    },
                    allowReviewImport = allowReviewImport
                )
            }
                .onSuccess { bound.add(it) }
                .onFailure { err ->
                    failures.add("$gradeKey: ${err.message ?: "خطأ غير متوقع"}")
                }
        }
        if (bound.isEmpty()) {
            throw IllegalStateException(failures.joinToString("\n\n").ifBlank { "تعذر ربط أي صف دراسي." })
        }
        if (failures.isNotEmpty()) {
            if (bound.isEmpty()) {
                throw IllegalStateException(
                    "تعذر ربط أي صف من الصفوف المحددة: " + failures.joinToString("؛ ")
                )
            }
            val existingFirst = bound.first()
            val mergedWarnings = (failures.map { "تعذر ربط صف إضافي • $it" } + existingFirst.warnings).distinct()
            val updatedFirst = existingFirst.copy(warnings = mergedWarnings)
            saveImportedWorkspace(updatedFirst)
            bound[0] = updatedFirst
        }
        onProgress("اكتمل ربط الصفوف المحددة", 100)
        return bound
    }

    suspend fun deleteWorkspace(workspaceId: String, rootPath: String) = withContext(Dispatchers.IO) {
        dao.deleteWorkspaceGraph(workspaceId)
        if (rootPath.isNotBlank() && !UriIO.isContentUri(rootPath)) {
            val dir = File(rootPath)
            val normalized = dir.canonicalPath.replace('\\', '/')
            if (normalized.contains("/edumini/workspaces/")) {
                runCatching { dir.deleteRecursively() }
            }
        }
    }

    suspend fun deleteBookFromWorkspace(
        workspaceId: String,
        bookKey: String,
        bookRelativePath: String,
        rootPath: String
    ) = withContext(Dispatchers.IO) {
        dao.deleteBookGraph(workspaceId, bookKey)
        if (rootPath.isNotBlank() && bookRelativePath.isNotBlank() && !UriIO.isContentUri(rootPath)) {
            val rootDir = File(rootPath)
            val rootCanonical = rootDir.canonicalPath.replace('\\', '/')
            if (rootCanonical.contains("/edumini/workspaces/")) {
                val cleanRel = bookRelativePath.trim().trimStart('/').replace('\\', '/')
                if (cleanRel.isNotBlank() && !cleanRel.contains("..")) {
                    val bookDir = File(rootDir, cleanRel)
                    val bookCanonical = bookDir.canonicalPath.replace('\\', '/')
                    if (bookCanonical.startsWith("$rootCanonical/") && bookDir.exists()) {
                        runCatching { bookDir.deleteRecursively() }
                    }
                }
            }
        }
    }

    suspend fun computeWorkspaceDiskBytes(rootPath: String): Long = withContext(Dispatchers.IO) {
        if (rootPath.isBlank() || UriIO.isContentUri(rootPath)) return@withContext 0L
        val dir = File(rootPath)
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun ingestBookPdf(uri: Uri): PdfBookInfo {
        val splitter = pdfBookSplitter
            ?: throw IllegalStateException("خدمة تقطيع PDF غير مهيأة في هذا السياق. تحقق من تمرير PdfBookSplitter عند إنشاء EduMiniRepository.")
        return splitter.ingestBookPdf(uri)
    }

    fun discardIngestedBookPdf(pdfInfo: PdfBookInfo) {
        pdfBookSplitter?.discardIngestedBookPdf(pdfInfo)
    }

    suspend fun renderBookCoverPreview(pdfInfo: PdfBookInfo): String = withContext(Dispatchers.IO) {
        val context = appContext ?: throw IllegalStateException("سياق التطبيق غير متاح لمعاينة غلاف الكتاب.")
        val source = File(pdfInfo.storedPdfPath)
        require(source.isFile) { "ملف PDF المرحلي غير موجود لمعاينة الغلاف." }
        val preview = File(context.cacheDir, "book_cover_preview_${UUID.randomUUID()}.png")
        try {
            com.example.data.workspace.PdfBoxBookImageRenderer
                .renderCoverPreview(context, source, preview)
            preview.absolutePath
        } catch (error: Throwable) {
            preview.delete()
            throw error
        }
    }

    data class BookRegistrationProgress(
        val phaseLabel: String,
        val stageMessage: String,
        val completedPages: Int,
        val totalPages: Int,
        val percent: Int,
        val verificationStatus: String
    )

    data class ResumableRegistrationState(
        val validImagesCount: Int,
        val totalPages: Int,
        val lastFailedPdfPage: Int?,
        val profile: com.example.data.workspace.PdfImageRenderProfile
    )

    private fun resumableRegistrationDir(
        context: Context,
        sourceSha256: String,
        bookKey: String
    ): File {
        val root = File(context.filesDir, "edumini/resumable-registration").apply { mkdirs() }
        val keyHash = sha256Text(bookKey).take(12)
        return File(root, "${sourceSha256.take(16)}_$keyHash")
    }

    private fun sha256Text(text: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun inspectResumableBookRegistration(
        pdfInfo: PdfBookInfo,
        bookKey: String,
        renderProfile: com.example.data.workspace.PdfImageRenderProfile
    ): ResumableRegistrationState? = withContext(Dispatchers.IO) {
        val context = appContext ?: return@withContext null
        if (bookKey.isBlank() || pdfInfo.sha256.isBlank() || pdfInfo.totalPages <= 0) return@withContext null
        val dir = resumableRegistrationDir(context, pdfInfo.sha256, bookKey)
        val metaFile = File(dir, ".conversion_meta.properties")
        if (!dir.isDirectory || !metaFile.isFile) return@withContext null
        val props = runCatching {
            Properties().apply { FileInputStream(metaFile).use { load(it) } }
        }.getOrNull() ?: return@withContext null
        if (!props.getProperty("sourceSha256").equals(pdfInfo.sha256, ignoreCase = true)) return@withContext null
        if (props.getProperty("totalPdfPages")?.toIntOrNull() != pdfInfo.totalPages) return@withContext null
        if (props.getProperty("renderProfile") != renderProfile.name) return@withContext null
        val report = com.example.data.workspace.PdfBoxBookImageRenderer.inspectStagedArchive(
            bookDir = dir,
            totalPdfPages = pdfInfo.totalPages,
            contentMaxDimension = renderProfile.maxDimensionPx
        )
        if (report.validPdfPages.isEmpty()) return@withContext null
        ResumableRegistrationState(
            validImagesCount = report.validPdfPages.size,
            totalPages = pdfInfo.totalPages,
            lastFailedPdfPage = props.getProperty("failedPdfPage")?.toIntOrNull(),
            profile = renderProfile
        )
    }

    suspend fun registerBookImagesOnly(
        draft: com.example.data.workspace.BookIndexIntakeDraft,
        pdfInfo: PdfBookInfo,
        renderProfile: com.example.data.workspace.PdfImageRenderProfile =
            com.example.data.workspace.PdfImageRenderProfile.STANDARD,
        onProgress: (String, Int) -> Unit = { _, _ -> },
        onDetailedProgress: (BookRegistrationProgress) -> Unit = {},
        pageBitmapRendererOverride: ((
            document: com.tom_roush.pdfbox.pdmodel.PDDocument,
            pageIndex: Int,
            dpi: Float
        ) -> android.graphics.Bitmap)? = null
    ): ImportedWorkspace = withContext(Dispatchers.IO) {
        bookRegistrationMutex.withLock {
            ensureApprovalRecovery()
            val splitter = pdfBookSplitter
                ?: throw IllegalStateException("خدمة تحويل PDF إلى صور غير مهيأة.")
            val context = appContext ?: throw IllegalStateException("سياق التطبيق غير متاح لتحويل PDF.")
            val layout = draft.sourceLayout
            require(layout != com.example.data.workspace.IndexSourceLayout.UNKNOWN) {
                "حدد بنية ملف المصدر قبل تسجيل الكتاب."
            }
            require(draft.gradeKey.isNotBlank()) { "الصف مطلوب." }
            require(draft.editionKey.isNotBlank()) { "سنة الطبعة مطلوبة." }
            require(draft.subjectKey.isNotBlank() && draft.subjectName.isNotBlank()) { "المادة مطلوبة." }
            require(draft.sourceLayoutEvidence.isNotBlank()) { "أدخل سبب تصنيف بنية الملف." }

            val identity = com.example.data.workspace.RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = draft.gradeKey,
                editionKey = draft.editionKey,
                subjectKey = draft.subjectKey,
                componentKey = draft.componentKey,
                sourceLayout = layout,
                partKey = draft.partKey
            )
            val canonicalSubjectName = curriculumCatalogDao?.let { catalog ->
                val subject = requireNotNull(catalog.getEntry("SUBJECT", identity.subjectKey)) {
                    "المادة المحددة غير موجودة في كتالوج Room."
                }
                require(subject.isEnabled) { "المادة المحددة معطلة في كتالوج Room." }
                val resolved = CurriculumCatalogPathResolver(catalog).parse(identity.canonicalBookRel)
                require(resolved is com.example.data.workspace.WorkspacePathContract.ParseResult.Resolved) {
                    "المكوّن المحدد غير مرتبط بالمادة في كتالوج Room أو أن مسار الكتاب غير صالح."
                }
                subject.displayName.trim().also {
                    require(it.isNotBlank()) { "اسم المادة العربية فارغ في كتالوج Room." }
                }
            } ?: draft.subjectName.trim().also {
                require(it.isNotBlank()) { "اسم المادة مطلوب." }
            }

            val sourcePdf = File(pdfInfo.storedPdfPath).canonicalFile
            require(sourcePdf.isFile && sourcePdf.length() > 0L) { "ملف PDF المرحلي غير موجود أو فارغ." }
            val actualSha = sha256File(sourcePdf)
            require(actualSha.equals(pdfInfo.sha256, ignoreCase = true)) {
                "تغير ملف PDF بعد رفعه؛ أعد اختياره قبل التسجيل."
            }
            require(com.example.data.workspace.PdfBoxBookImageRenderer.countPages(context, sourcePdf) == pdfInfo.totalPages) {
                "عدد صفحات PDF تغير بعد الرفع؛ أعد اختيار الملف."
            }

            val gradeWorkspaces = dao.observeAllWorkspaces().first()
                .filter { it.gradeKey.equals(identity.gradeKey, ignoreCase = true) }
            val reusableLocal = gradeWorkspaces.firstOrNull { !UriIO.isContentUri(it.rootPath) }
            val workspaceId = reusableLocal?.workspaceId
                ?: "local-${identity.gradeKey.lowercase()}-${UUID.randomUUID().toString().take(6)}"
            val rootDir = reusableLocal?.rootPath?.takeIf { it.isNotBlank() }?.let(::File)?.canonicalFile
                ?: splitter.managedWorkspacePath(workspaceId).canonicalFile
            require(!UriIO.isContentUri(rootDir.absolutePath)) { "تسجيل PDF يتطلب مساحة عمل محلية قابلة للكتابة." }
            check(rootDir.exists() || rootDir.mkdirs()) { "تعذر إنشاء جذر مساحة العمل." }

            val current = reusableLocal?.let { getWorkspaceSnapshot(it.workspaceId) }
            val existingBooks = current?.books.orEmpty()
            require(existingBooks.none { it.bookKey == identity.bookKey }) {
                "هذا الكتاب مسجل مسبقاً في مساحة العمل: ${identity.bookKey}"
            }
            val finalBookDir = File(rootDir, identity.canonicalBookRel).canonicalFile
            val rootPrefix = rootDir.canonicalPath + File.separator
            require(finalBookDir.path.startsWith(rootPrefix)) { "مسار الكتاب خارج مساحة العمل." }
            require(!finalBookDir.exists()) {
                "مجلد هذا الكتاب موجود مسبقاً دون سجل Room؛ لن تتم الكتابة فوقه تلقائياً: ${identity.canonicalBookRel}"
            }

            fun emitProgress(
                phaseLabel: String,
                stageMessage: String,
                completedPages: Int,
                totalPages: Int,
                percent: Int,
                verificationStatus: String
            ) {
                onProgress(stageMessage, percent)
                onDetailedProgress(
                    BookRegistrationProgress(
                        phaseLabel = phaseLabel,
                        stageMessage = stageMessage,
                        completedPages = completedPages,
                        totalPages = totalPages,
                        percent = percent,
                        verificationStatus = verificationStatus
                    )
                )
            }

            val resumableDir = resumableRegistrationDir(context, actualSha, identity.bookKey).apply { mkdirs() }
            val resumableMetaFile = File(resumableDir, ".conversion_meta.properties")
            val existingMeta = if (resumableMetaFile.isFile) {
                runCatching {
                    Properties().apply { FileInputStream(resumableMetaFile).use { load(it) } }
                }.getOrNull()
            } else null
            val canResumeSameProfile = existingMeta != null &&
                existingMeta.getProperty("sourceSha256").equals(actualSha, ignoreCase = true) &&
                existingMeta.getProperty("totalPdfPages")?.toIntOrNull() == pdfInfo.totalPages &&
                existingMeta.getProperty("renderProfile") == renderProfile.name &&
                existingMeta.getProperty("bookKey") == identity.bookKey
            if (!canResumeSameProfile) {
                resumableDir.listFiles()
                    ?.filter { it.isFile && (it.name == "cover.png" || it.name.matches(Regex("\\d+\\.png")) || it.name.endsWith(".tmp")) }
                    ?.forEach { it.delete() }
            }
            val conversionMeta = Properties().apply {
                setProperty("sourceSha256", actualSha)
                setProperty("totalPdfPages", pdfInfo.totalPages.toString())
                setProperty("renderProfile", renderProfile.name)
                setProperty("bookKey", identity.bookKey)
                setProperty("updatedAt", System.currentTimeMillis().toString())
            }
            writeBookRegistrationJournal(resumableMetaFile, conversionMeta)

            val stagingDir = splitter.createStagingWorkspaceDir(workspaceId).canonicalFile
            val journalDir = File(context.filesDir, "edumini/book-registration-recovery").apply { mkdirs() }
            val journalFile = File(journalDir, "${UUID.randomUUID()}.properties")
            val journal = Properties().apply {
                setProperty("workspaceId", workspaceId)
                setProperty("bookKey", identity.bookKey)
                setProperty("gradeKey", identity.gradeKey)
                setProperty("rootPath", rootDir.absolutePath)
                setProperty("relativePath", identity.canonicalBookRel)
                setProperty("finalDir", finalBookDir.absolutePath)
                setProperty("stagingDir", stagingDir.absolutePath)
                setProperty("sourcePdfPath", sourcePdf.absolutePath)
                setProperty("sourceSha256", actualSha)
                setProperty("totalPdfPages", pdfInfo.totalPages.toString())
                setProperty("renderProfile", renderProfile.name)
                setProperty("renderMaxDpi", renderProfile.maxDpi.toString())
                setProperty("renderMaxDimensionPx", renderProfile.maxDimensionPx.toString())
                setProperty("phase", "PREPARING")
            }
            try {
                writeBookRegistrationJournal(journalFile, journal)
            } catch (error: Throwable) {
                stagingDir.deleteRecursively()
                throw error
            }
            registrationRecoveryComplete = false

            try {
                val activeContext = kotlin.coroutines.coroutineContext
                emitProgress(
                    phaseLabel = "قراءة ملف PDF",
                    stageMessage = "التحقق من سلامة الملف وتجهيز التحويل (${pdfInfo.totalPages} صفحة)",
                    completedPages = 0,
                    totalPages = pdfInfo.totalPages,
                    percent = 8,
                    verificationStatus = "فحص المصدر وبصمة الملف"
                )

                val rendered = try {
                    com.example.data.workspace.PdfBoxBookImageRenderer.renderAllPages(
                        context = context,
                        pdfFile = sourcePdf,
                        outputDir = resumableDir,
                        expectedPdfPages = pdfInfo.totalPages,
                        profile = renderProfile,
                        resumeExisting = canResumeSameProfile,
                        isCancelled = { activeContext[kotlinx.coroutines.Job]?.isActive == false },
                        pageBitmapRendererOverride = pageBitmapRendererOverride,
                        onProgress = { conv ->
                            emitProgress(
                                phaseLabel = conv.phaseLabel,
                                stageMessage = "صفحة ${conv.completedPages} من ${conv.totalPages} • متبقي ${conv.remainingPages}",
                                completedPages = conv.completedPages,
                                totalPages = conv.totalPages,
                                percent = conv.percent,
                                verificationStatus = conv.verificationSummary
                            )
                        }
                    )
                } catch (convError: com.example.data.workspace.PdfPageConversionException) {
                    convError.failedPdfPage?.let {
                        conversionMeta.setProperty("failedPdfPage", it.toString())
                        runCatching { writeBookRegistrationJournal(resumableMetaFile, conversionMeta) }
                    }
                    throw convError
                }

                emitProgress(
                    phaseLabel = "التحقق من اكتمال الصور",
                    stageMessage = "التحقق من سلامة الغلاف و${rendered.pageImageCount} صورة محتوى",
                    completedPages = pdfInfo.totalPages,
                    totalPages = pdfInfo.totalPages,
                    percent = 84,
                    verificationStatus = "فحص تطابق الأسماء وسلامة فك ترميز كل PNG"
                )
                try {
                    check(
                        rendered.totalPdfPages == pdfInfo.totalPages &&
                            rendered.pageImageCount == (pdfInfo.totalPages - 1).coerceAtLeast(0)
                    ) {
                        "عدد صور المحتوى الناتجة لا يطابق صفحات PDF بعد استثناء الغلاف."
                    }
                    val stagedBookDir = File(stagingDir, identity.canonicalBookRel).apply { mkdirs() }
                    resumableDir.listFiles()
                        ?.filter { it.isFile && (it.name == "cover.png" || it.name.matches(Regex("\\d+\\.png"))) }
                        ?.forEach { img ->
                            img.copyTo(File(stagedBookDir, img.name), overwrite = true)
                        }
                    com.example.data.workspace.PdfBoxBookImageRenderer.validateRenderedArchive(
                        stagedBookDir, pdfInfo.totalPages, fullDecode = false
                    )
                    journal.setProperty("phase", "FILES_READY")
                    writeBookRegistrationJournal(journalFile, journal)

                    emitProgress(
                        phaseLabel = "حفظ الصور في مساحة العمل",
                        stageMessage = "نقل وتثبيت الصور في مجلد الكتاب المعتمد",
                        completedPages = pdfInfo.totalPages,
                        totalPages = pdfInfo.totalPages,
                        percent = 90,
                        verificationStatus = "تثبيت ${pdfInfo.totalPages} صورة والتحقق النهائي"
                    )
                    moveOrCopyDirectory(stagedBookDir, finalBookDir)
                    com.example.data.workspace.PdfBoxBookImageRenderer.validateRenderedArchive(
                        finalBookDir, pdfInfo.totalPages, fullDecode = false
                    )
                    journal.setProperty("phase", "FILES_PROMOTED")
                    writeBookRegistrationJournal(journalFile, journal)
                } catch (verifyError: Throwable) {
                    if (verifyError is CancellationException) throw verifyError
                    if (verifyError is com.example.data.workspace.PdfPageConversionException) throw verifyError
                    val report = com.example.data.workspace.PdfBoxBookImageRenderer.inspectStagedArchive(
                        resumableDir, pdfInfo.totalPages, renderProfile.maxDimensionPx
                    )
                    throw com.example.data.workspace.PdfPageConversionException(
                        failureKind = com.example.data.workspace.PdfConversionFailureKind.VERIFICATION_FAILED,
                        failedPdfPage = report.corruptPdfPages.firstOrNull() ?: report.missingPdfPages.firstOrNull(),
                        completedPages = report.validPdfPages.size,
                        totalPages = pdfInfo.totalPages,
                        userMessage = "اكتمل التحويل لكن تعذر التحقق من سلامة الأرشيف الكامل: ${verifyError.message ?: "ملف ناقص أو تالف"}",
                        technicalDetails = verifyError.stackTraceToString().take(800),
                        cause = verifyError
                    )
                }

                val book = BookRef(
                    bookKey = identity.bookKey,
                    title = canonicalSubjectName,
                    subjectKey = identity.subjectKey,
                    componentKey = identity.componentKey,
                    relativePath = identity.canonicalBookRel,
                    lessonsCount = 0,
                    coverPath = com.example.data.workspace.RoomBookIndexProjection.coverImageRelativePath(identity.canonicalBookRel),
                    sourcePdfPath = null,
                    subjectName = canonicalSubjectName,
                    approvalStatus = "REGISTERED",
                    requiresReview = true,
                    sourceReviewStatus = "PENDING_INDEX",
                    schemaVersion = "edu.book_registration.v1",
                    gradeName = draft.gradeName.ifBlank {
                        com.example.data.workspace.BookMetadataMapper.gradeDisplayName(identity.gradeKey).orEmpty()
                    },
                    sourceLayout = layout.name,
                    sourceLayoutEvidence = draft.sourceLayoutEvidence.trim(),
                    partKey = identity.partKey,
                    offset = draft.offset,
                    totalPdfPages = pdfInfo.totalPages,
                    sourceFileName = pdfInfo.fileName,
                    sourceSha256 = actualSha,
                    editionKey = identity.editionKey
                )
                val allBooks = existingBooks + book
                val workspaceTitle = if (allBooks.size == 1) {
                    "${book.gradeName} • ${book.title}"
                } else {
                    "${book.gradeName} • ${allBooks.size} كتاب"
                }
                val filesCount = rootDir.walkTopDown().count { file ->
                    file.isFile && !isBackupEntry(rootDir, file)
                }
                val updatedWorkspace = current?.copy(
                    rootPath = rootDir.absolutePath,
                    title = workspaceTitle,
                    books = allBooks,
                    filesCount = filesCount,
                    importedAt = System.currentTimeMillis()
                ) ?: ImportedWorkspace(
                    workspaceId = workspaceId,
                    gradeKey = identity.gradeKey,
                    rootPath = rootDir.absolutePath,
                    title = workspaceTitle,
                    books = allBooks,
                    lessons = emptyList(),
                    filesCount = filesCount,
                    warnings = emptyList()
                )

                emitProgress(
                    phaseLabel = "تسجيل الكتاب في Room",
                    stageMessage = "حفظ بيانات الكتاب والروابط في قاعدة البيانات",
                    completedPages = pdfInfo.totalPages,
                    totalPages = pdfInfo.totalPages,
                    percent = 95,
                    verificationStatus = "تثبيت سجل الكتاب دون إنشاء فهرس أو دروس"
                )
                try {
                    saveImportedWorkspace(updatedWorkspace)
                    journal.setProperty("phase", "ROOM_COMMITTED")
                    writeBookRegistrationJournal(journalFile, journal)

                    val committedBook = dao.getBookSnapshot(workspaceId, identity.bookKey)
                        ?: error("لم يتم تثبيت سجل الكتاب في Room بعد انتهاء عملية الحفظ.")
                    check(
                        committedBook.relativePath == identity.canonicalBookRel &&
                            committedBook.sourceSha256.equals(actualSha, ignoreCase = true)
                    ) {
                        "بيانات الكتاب المحفوظة في Room لا تطابق عملية التسجيل الحالية."
                    }
                    com.example.data.workspace.PdfBoxBookImageRenderer.validateRenderedArchive(
                        finalBookDir, pdfInfo.totalPages
                    )
                } catch (roomError: Throwable) {
                    if (roomError is CancellationException) throw roomError
                    throw com.example.data.workspace.PdfPageConversionException(
                        failureKind = com.example.data.workspace.PdfConversionFailureKind.ROOM_SAVE_FAILED,
                        failedPdfPage = null,
                        completedPages = pdfInfo.totalPages,
                        totalPages = pdfInfo.totalPages,
                        userMessage = "اكتمل تحويل والتحقق من جميع الصور (${pdfInfo.totalPages}/${pdfInfo.totalPages})، لكن تعذر تسجيل الكتاب في قاعدة البيانات: ${roomError.message ?: "خطأ في الحفظ"}",
                        technicalDetails = roomError.stackTraceToString().take(800),
                        cause = roomError
                    )
                }

                // Source PDF and resumable staging are disposable only after both the Workspace archive
                // and Room record have been verified.
                check(!sourcePdf.exists() || sourcePdf.delete()) {
                    "تم تسجيل الكتاب والتحقق من صوره، لكن تعذر حذف PDF الأصلي؛ ستُعاد محاولة التنظيف عند تشغيل التطبيق."
                }
                journal.setProperty("phase", "SOURCE_DELETED")
                writeBookRegistrationJournal(journalFile, journal)
                runCatching { resumableDir.deleteRecursively() }
                check(stagingDir.deleteRecursively() || !stagingDir.exists()) {
                    "تم تسجيل الكتاب وحذف PDF، لكن تعذر تنظيف مجلد التحويل المؤقت."
                }
                check(journalFile.delete() || !journalFile.exists()) {
                    "اكتمل التسجيل، لكن تعذر حذف سجل الاستعادة المؤقت."
                }
                registrationRecoveryComplete = true
                emitProgress(
                    phaseLabel = "اكتمل التسجيل",
                    stageMessage = "تم تسجيل الكتاب والتحقق من ${pdfInfo.totalPages} صورة",
                    completedPages = pdfInfo.totalPages,
                    totalPages = pdfInfo.totalPages,
                    percent = 100,
                    verificationStatus = "مكتمل وسليم 100%"
                )
                updatedWorkspace
            } catch (error: Throwable) {
                runCatching { recoverBookRegistrationJournal(journalFile) }
                registrationRecoveryComplete = !journalFile.exists()
                throw error
            }
        }
    }

    private val bookRegistrationMutex = Mutex()
    @Volatile private var registrationRecoveryComplete = false

    private fun writeBookRegistrationJournal(file: File, properties: Properties) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, ".${file.name}.tmp")
        FileOutputStream(temp).use { output ->
            properties.store(output, "ai_books PDF book registration recovery journal")
            output.fd.sync()
        }
        check(temp.renameTo(file)) { "تعذر حفظ سجل استعادة تسجيل الكتاب: ${file.name}" }
    }

    private suspend fun recoverBookRegistrationJournal(file: File) = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext
        val context = appContext ?: error("سياق التطبيق غير متاح لاستعادة تسجيل الكتاب.")
        val props = Properties().apply { FileInputStream(file).use { load(it) } }
        val workspaceId = props.getProperty("workspaceId").orEmpty()
        val bookKey = props.getProperty("bookKey").orEmpty()
        val rootDir = File(props.getProperty("rootPath").orEmpty()).canonicalFile
        val relativePath = requireNotNull(
            com.example.data.workspace.WorkspacePathContract.normalizeRelativePath(
                props.getProperty("relativePath").orEmpty()
            )
        ) { "مسار الكتاب في سجل الاستعادة غير صالح." }
        val finalDir = File(props.getProperty("finalDir").orEmpty()).canonicalFile
        val expectedFinal = File(rootDir, relativePath).canonicalFile
        val stagingDir = File(props.getProperty("stagingDir").orEmpty()).canonicalFile
        val stagingRoot = File(context.filesDir, "edumini/staging").canonicalFile
        val sourcePdf = File(props.getProperty("sourcePdfPath").orEmpty()).canonicalFile
        val sourceRoot = File(context.filesDir, "edumini/source_books").canonicalFile
        val sourceRootPrefix = sourceRoot.path + File.separator
        val sourceSha = props.getProperty("sourceSha256").orEmpty()
        require(sourcePdf.path.startsWith(sourceRootPrefix)) {
            "مسار PDF في سجل الاستعادة خارج مجلد المصادر المؤقتة."
        }
        val totalPages = props.getProperty("totalPdfPages").toIntOrNull()
            ?: error("عدد صفحات PDF في سجل الاستعادة غير صالح.")
        require(workspaceId.isNotBlank() && bookKey.isNotBlank() && sourceSha.isNotBlank()) {
            "سجل استعادة تسجيل الكتاب ناقص."
        }
        require(finalDir == expectedFinal && finalDir.path.startsWith(rootDir.path + File.separator)) {
            "مسار الوجهة في سجل الاستعادة لا يطابق هوية الكتاب."
        }
        require(stagingDir.path.startsWith(stagingRoot.path + File.separator)) {
            "مسار staging في سجل الاستعادة خارج المساحة المسموحة."
        }
        val roomBook = dao.getBookSnapshot(workspaceId, bookKey)
        if (roomBook == null) {
            // Room is not committed: this operation owns the promoted directory, so rollback it
            // and retain the original PDF for a safe retry.
            check(!finalDir.exists() || finalDir.deleteRecursively()) {
                "تعذر تنظيف مجلد صور غير مسجل بعد انقطاع العملية."
            }
        } else {
            require(roomBook.relativePath == relativePath &&
                roomBook.sourceSha256.equals(sourceSha, ignoreCase = true)) {
                "سجل Room لا يطابق هوية أو بصمة عملية التسجيل؛ تم الاحتفاظ بملفات الاستعادة."
            }
            com.example.data.workspace.PdfBoxBookImageRenderer.validateRenderedArchive(finalDir, totalPages)
            check(!sourcePdf.exists() || sourcePdf.delete()) {
                "الكتاب مسجل وصوره سليمة، لكن تعذر حذف PDF الأصلي أثناء الاستعادة."
            }
        }
        check(!stagingDir.exists() || stagingDir.deleteRecursively()) {
            "تعذر تنظيف ملفات التحويل المؤقتة أثناء الاستعادة."
        }
        check(file.delete() || !file.exists()) { "تعذر حذف سجل استعادة تسجيل الكتاب." }
    }

    /**
     * Runs AI-assisted index discovery from the explicitly selected images of an already
     * registered book. This path is image-archive-only: it never opens the deleted intake PDF,
     * invokes local OCR, or samples/truncates the selected TOC range.
     */
    suspend fun discoverBookIndexFromWorkspaceImages(
        workspaceId: String,
        sourceFileName: String,
        sourcePdfSha256: String,
        totalPdfPages: Int,
        workspaceRoot: String,
        bookRelativePath: String,
        tocPageRange: IntRange,
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType,
        selectedModelId: String,
        selectedProfileId: String,
        catalogModels: List<com.example.data.ai.AiModelDefinition> = emptyList(),
        extraInstructions: String = "",
        templateId: String = "ai_book_index_discovery",
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): GeneratedResult {
        require(workspaceId.isNotBlank()) { "معرّف مساحة العمل مطلوب لتسجيل محاولة اكتشاف الفهرس." }
        require(sourceFileName.isNotBlank()) { "اسم ملف مصدر الكتاب غير محدد في سجل Room." }
        require(sourcePdfSha256.matches(Regex("(?i)^[a-f0-9]{64}$"))) {
            "بصمة PDF المصدر المحفوظة في Room غير صالحة؛ لا يمكن ربط نتيجة AI بالكتاب الصحيح."
        }
        require(totalPdfPages >= 2 && tocPageRange.first >= 2 &&
            tocPageRange.last >= tocPageRange.first && tocPageRange.last <= totalPdfPages
        ) { "نطاق صفحات الفهرس يجب أن يكون ضمن 2..$totalPdfPages مع استثناء الغلاف." }
        require(tocPageRange.count() <= 20) {
            "نطاق صفحات الفهرس يتجاوز 20 صفحة في الطلب الواحد؛ قلّص النطاق دون إسقاط صفحات تلقائياً."
        }
        require(selectedModelId.isNotBlank()) { "يجب اختيار نموذج AI لاكتشاف الفهرس." }
        require(providers.any { it.id == selectedProfileId && it.provider == selectedProvider }) {
            "مفتاح API المحدد غير موجود أو لا ينتمي إلى المزود المختار."
        }
        val context = appContext ?: throw IllegalStateException("سياق التطبيق غير متاح لقراءة قالب اكتشاف الفهرس.")
        onProgress(8, "قراءة قالب اكتشاف الفهرس")
        val promptTemplate = context.assets.open(BookIndexPromptTemplate.SOURCE_PATH)
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        require(promptTemplate.isNotBlank()) { "قالب اكتشاف الفهرس فارغ." }

        onProgress(18, "قراءة صور صفحات الفهرس من أرشيف الكتاب")
        val attachments = aiGenerationService.extractWorkspaceTocPageImages(
            workspaceRoot = workspaceRoot,
            bookRelativePath = bookRelativePath,
            pdfPageStart = tocPageRange.first,
            pdfPageEnd = tocPageRange.last,
            maxPages = 20
        )
        require(attachments.size == tocPageRange.count()) {
            "عدد صور الفهرس المجهزة لا يطابق عدد الصفحات المحدد؛ أوقف الطلب لحماية ترتيب الصفحات."
        }

        val schema = BookIndexPromptTemplate.responseSchemaJson
        val catalogSource = catalogModels.ifEmpty { providerStorage.loadModelCatalog() }
        val modelFallbackIds = catalogSource
            .filter {
                it.provider == selectedProvider && it.modelId != selectedModelId && it.isEnabled &&
                    it.supportsGenerateContent &&
                    it.lifecycleStatus != com.example.data.ai.AiModelDefinition.STATUS_DEPRECATED
            }
            .sortedWith(
                compareBy<com.example.data.ai.AiModelDefinition> { !it.isDefault }
                    .thenBy { it.modelId }
                    .thenBy { it.displayName }
            )
            .map { it.modelId }
            .distinct()

        val prompt = buildString {
            append(promptTemplate.trim())
            append("\n\n## Canonical curriculum keys\n")
            append(buildCurriculumPromptKeysBlock())
            append("\n## Registered book source metadata\n")
            append("File name: ").append(sourceFileName).append("\n")
            append("Physical PDF page count: ").append(totalPdfPages).append("\n")
            append("Source PDF SHA-256 from Room: ").append(sourcePdfSha256).append("\n")
            append("Selected TOC physical PDF pages: ").append(tocPageRange.first).append("..")
                .append(tocPageRange.last).append("\n")
            append("The attached TOC images are ordered by their physical PDF source pages. Mapping: ")
            append(attachments.joinToString { "PDF ${it.pdfPageNumber} -> ${it.relativePath} (SHA-256 ${it.sha256})" })
            append("\nFor lesson ranges, return printed page numbers only. The printed page number maps directly to the numbered workspace image: page 1 -> 1.png, pages 9-12 -> 9.png..12.png.\n")
            append("Never calculate or return a PDF page offset, pdfPageStart, or pdfPageEnd. The cover is separate and must not shift lesson image numbers.\n")
            append("Never mark the result approved. Keep uncertain source layout and unit part assignments in review.\n")
            if (extraInstructions.isNotBlank()) {
                append("\n## Reviewer Discovery Hint\n").append(extraInstructions.trim()).append("\n")
            }
            append("\n## Required JSON Schema (projected from Room database)\n").append(schema)
        }
        val schemaHash = sha256Full(schema)
        val requestFingerprint = sha256Full(
            listOf(
                sourcePdfSha256,
                selectedProvider.id,
                selectedModelId,
                schemaHash,
                attachments.joinToString("|") { "${it.pdfPageNumber}:${it.sha256}" },
                prompt
            ).joinToString("|")
        )
        onProgress(42, "إرسال صور الفهرس المحددة وقالب الفهرسة إلى مزود الذكاء الاصطناعي")
        val result = executeAiTask(
            workspaceId = workspaceId,
            taskId = "BOOK_INDEX_DISCOVERY",
            request = AiExecutionRequest(
                prompt = prompt,
                providers = providers,
                selectedProvider = selectedProvider,
                requestedModelId = selectedModelId,
                requestedProfileId = selectedProfileId,
                modelFallbackIds = modelFallbackIds,
                pdfPageImagesBase64 = attachments.map { it.base64 },
                responseSchemaJson = schema,
                responseFormat = "json",
                templateId = templateId.ifBlank { "ai_book_index_discovery" },
                templateVersion = 1,
                responseSchemaHash = schemaHash,
                requestFingerprint = requestFingerprint,
                sourcePdfHash = sourcePdfSha256
            )
        )
        onProgress(92, "استلام مسودة الفهرس للتحقق والمراجعة")
        val issues = runCatching { TemplateOutputValidator.validateOutput(result.text, schema) }
            .getOrElse { listOf(it.message ?: "تعذر التحقق من صيغة JSON") }
        return result.copy(
            sourcePdfHash = sourcePdfSha256,
            responseSchemaJson = schema,
            validationIssues = issues
        )
    }

    /**
     * Runs AI-assisted PDF index discovery through the same provider execution path
     * used by Content Studio and lesson preparation. The result is a draft only.
     */
    suspend fun discoverBookIndexFromPdf(
        pdfInfo: PdfBookInfo,
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType,
        selectedModelId: String,
        selectedProfileId: String,
        catalogModels: List<com.example.data.ai.AiModelDefinition> = emptyList(),
        extraInstructions: String = "",
        tocPageRange: IntRange? = null,
        templateId: String = "ai_book_index_discovery",
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): GeneratedResult {
        require(pdfInfo.storedPdfPath.isNotBlank()) { "مسار ملف PDF غير محدد." }
        require(selectedModelId.isNotBlank()) { "يجب اختيار نموذج AI لاكتشاف الفهرس." }
        require(providers.any { it.id == selectedProfileId && it.provider == selectedProvider }) {
            "مفتاح API المحدد غير موجود أو لا ينتمي إلى المزود المختار."
        }
        val clampedTocRange = tocPageRange?.let { range ->
            require(range.first >= 1 && range.last >= range.first && range.last <= pdfInfo.totalPages) {
                "نطاق صفحات الفهرس (${range.first}–${range.last}) يجب أن يكون ضمن 1..${pdfInfo.totalPages}."
            }
            require((range.last - range.first + 1) <= 20) {
                "نطاق صفحات الفهرس لاكتشاف الذكاء الاصطناعي يجب ألا يتجاوز 20 صفحة في الطلب الواحد."
            }
            range
        }
        val context = appContext ?: throw IllegalStateException("سياق التطبيق غير متاح لقراءة قالب اكتشاف الفهرس.")
        onProgress(8, "قراءة قالب اكتشاف الفهرس")
        val promptTemplate = context.assets.open(BookIndexPromptTemplate.SOURCE_PATH)
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        require(promptTemplate.isNotBlank()) { "قالب اكتشاف الفهرس فارغ." }

        onProgress(18, "فحص ملف PDF وتجهيز المرفقات")
        // Gemini receives the complete PDF when no specific TOC page range is targeted and it fits 18 MiB.
        // When a TOC page range is specified, or for OpenAI-compatible endpoints / oversized PDFs,
        // render targeted JPEG pages so back-of-book TOCs beyond page 20 are inspected directly.
        val nativePdf = if (clampedTocRange == null) {
            runCatching {
                aiGenerationService.extractLessonPdfBase64(pdfInfo.storedPdfPath, maxBytes = 18 * 1024 * 1024)
            }.getOrNull()
        } else null
        val pageImages = if (selectedProvider == ProviderType.OPENAI_COMPATIBLE || nativePdf == null || clampedTocRange != null) {
            runCatching {
                aiGenerationService.extractLessonPdfPageImagesBase64(
                    pdfPath = pdfInfo.storedPdfPath,
                    maxPages = 20,
                    sampleAcrossDocument = false,
                    pageRange = clampedTocRange
                )
            }.getOrDefault(emptyList())
        } else emptyList()
        val effectiveNativePdf = nativePdf ?: if (pageImages.isEmpty()) {
            runCatching {
                aiGenerationService.extractLessonPdfBase64(pdfInfo.storedPdfPath, maxBytes = 18 * 1024 * 1024)
            }.getOrNull()
        } else null
        require(effectiveNativePdf != null || pageImages.isNotEmpty()) {
            "تعذر تجهيز صفحات PDF لإرسالها إلى نموذج الذكاء الاصطناعي."
        }

        val targetedEmbeddedText = if (clampedTocRange != null) {
            runCatching {
                com.example.data.workspace.PdfTextExtractor(context)
                    .extract(File(pdfInfo.storedPdfPath), clampedTocRange.first, clampedTocRange.last)
                    .text
                    .trim()
                    .take(6_000)
            }.getOrDefault("")
        } else ""

        val schema = BookIndexPromptTemplate.responseSchemaJson
        val catalogSource = catalogModels.ifEmpty { providerStorage.loadModelCatalog() }
        val modelFallbackIds = catalogSource
            .filter {
                it.provider == selectedProvider &&
                    it.modelId != selectedModelId &&
                    it.isEnabled &&
                    it.supportsGenerateContent &&
                    it.lifecycleStatus != com.example.data.ai.AiModelDefinition.STATUS_DEPRECATED
            }
            .sortedWith(
                compareBy<com.example.data.ai.AiModelDefinition> { !it.isDefault }
                    .thenBy { it.modelId }
                    .thenBy { it.displayName }
            )
            .map { it.modelId }
            .distinct()

        val prompt = buildString {
            append(promptTemplate.trim())
            append("\n\n## Canonical curriculum keys\n")
            append(buildCurriculumPromptKeysBlock())
            append("\n## Source file metadata\n")
            append("File name: ").append(pdfInfo.fileName).append("\n")
            append("Physical PDF page count: ").append(pdfInfo.totalPages).append("\n")
            append("Source SHA-256: ").append(pdfInfo.sha256).append("\n")
            append("Return printed lesson page ranges only. Printed page 1 maps directly to 1.png; do not apply a PDF offset or return pdfPageStart/pdfPageEnd.\n")
            append("Never mark the result approved. Keep uncertain source layout and unit part assignments in review.\n")
            if (clampedTocRange != null) {
                append("\n## Target Table of Contents PDF Page Range\n")
                append("Focus on physical PDF pages ${clampedTocRange.first}..${clampedTocRange.last} for the table of contents and unit/lesson index.\n")
                if (targetedEmbeddedText.isNotBlank()) {
                    append("\n### Extracted Text From Selected TOC Pages (for reference alongside images)\n")
                    append(targetedEmbeddedText).append("\n")
                }
            }
            if (extraInstructions.isNotBlank()) {
                append("\n## Reviewer Discovery Hint\n").append(extraInstructions.trim()).append("\n")
            }
            append("\n## Required JSON Schema (projected from Room database)\n").append(schema)
        }
        val schemaHash = sha256Full(schema)
        val requestFingerprint = sha256Full(
            listOf(
                pdfInfo.sha256,
                selectedProvider.id,
                selectedModelId,
                schemaHash,
                clampedTocRange?.let { "${it.first}-${it.last}" }.orEmpty(),
                prompt
            ).joinToString("|")
        )
        onProgress(42, "إرسال ملف PDF وقالب الفهرس إلى مزود الذكاء الاصطناعي")
        val result = executeAiTask(
            workspaceId = "index-discovery-${pdfInfo.sha256.take(16)}",
            taskId = "BOOK_INDEX_DISCOVERY",
            request = AiExecutionRequest(
                prompt = prompt,
                providers = providers,
                selectedProvider = selectedProvider,
                requestedModelId = selectedModelId,
                requestedProfileId = selectedProfileId,
                modelFallbackIds = modelFallbackIds,
                pdfPageImagesBase64 = pageImages,
                pdfDocumentBase64 = effectiveNativePdf?.base64,
                responseSchemaJson = schema,
                responseFormat = "json",
                templateId = templateId.ifBlank { "ai_book_index_discovery" },
                templateVersion = 1,
                responseSchemaHash = schemaHash,
                requestFingerprint = requestFingerprint,
                sourcePdfHash = pdfInfo.sha256
            )
        )
        onProgress(92, "استلام مسودة الفهرس للتحقق والمراجعة")
        val issues = runCatching { TemplateOutputValidator.validateOutput(result.text, schema) }
            .getOrElse { listOf(it.message ?: "تعذر التحقق من صيغة JSON") }
        return result.copy(
            sourcePdfHash = pdfInfo.sha256,
            responseSchemaJson = schema,
            validationIssues = issues
        )
    }

    /**
     * Runs the built-in deterministic template adapter (`table_of_contents` / `standard_units_lessons`)
     * against the staged PDF without fabricating units/lessons, and persists a discovery audit record.
     */
    suspend fun runDeterministicTocIndexDiscovery(
        pdfInfo: PdfBookInfo,
        templateId: String,
        tocPageRange: IntRange? = null,
        reviewerId: String? = null
    ): Pair<com.example.data.workspace.DeterministicTocParseResult, String?> = withContext(Dispatchers.IO) {
        val context = appContext ?: throw IllegalStateException("سياق التطبيق غير متاح لتحليل الفهرس محلياً.")
        val result = com.example.data.workspace.DeterministicTocIndexParser.extractFromPdf(
            context = context,
            pdfInfo = pdfInfo,
            templateId = templateId,
            tocPageRange = tocPageRange,
            reviewerId = reviewerId
        )
        val rangeLabel = (tocPageRange ?: result.scannedPageRange)?.let { "${it.first}-${it.last}" }
        val auditPath = saveBookIndexDiscoveryAudit(
            com.example.data.workspace.BookIndexDiscoveryAuditRecord(
                recordId = "audit-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}",
                createdAt = Instant.now().toString(),
                templateId = templateId,
                templateVersion = 1,
                discoveryMethod = result.draft.discoveryMethod.name,
                sourceFileName = pdfInfo.fileName,
                sourceSha256 = pdfInfo.sha256,
                totalPdfPages = pdfInfo.totalPages,
                tocPageRange = rangeLabel,
                providerLabel = "local_deterministic_parser",
                model = result.extractionMethod,
                promptHash = sha256Full(templateId),
                responseSchemaHash = sha256Full(BookIndexPromptTemplate.responseSchemaJson),
                requestFingerprint = sha256Full("${pdfInfo.sha256}|$templateId|${rangeLabel.orEmpty()}"),
                rawResponse = result.draft.reviewNotes,
                validationIssues = listOfNotNull(result.warning),
                parseSuccess = result.extractedLessonsCount > 0,
                parseError = result.warning
            )
        )
        result to auditPath
    }

    /**
     * Persists a discovery audit record (prompt/schema hashes, source PDF hash, provider/model,
     * raw response, validation issues) in app-owned storage for reproducibility.
     */
    suspend fun saveBookIndexDiscoveryAudit(
        record: com.example.data.workspace.BookIndexDiscoveryAuditRecord
    ): String? = withContext(Dispatchers.IO) {
        val context = appContext ?: return@withContext null
        runCatching {
            val dir = File(context.filesDir, "edumini/discovery_reports").apply { mkdirs() }
            val safeSha = record.sourceSha256.take(12).ifBlank { "unknown" }
            val outFile = File(dir, "discovery_${safeSha}_${System.currentTimeMillis()}.json")
            outFile.writeText(json.encodeToString(record), Charsets.UTF_8)
            outFile.absolutePath
        }.getOrNull()
    }

    /**
     * Stages 4 & 5 (Atomic Staging → Validation → Live Promotion & Room Commit):
     * 1) Validates reviewer approval on [draft] (including non-overlapping page ranges).
     * 2) Builds Room entity projections in memory without mutating live Room or live `destDir`.
     * 3) Serializes `index.json` (`edu.book_index.v2`) and `book_manifest.json` (`edu.book_manifest.v2`)
     *    and runs `PdfBookSplitter` in an isolated staging directory.
     * 4) Rejects any blocking `WorkspaceContractValidator` errors or review-required errors before
     *    live promotion, Room commit, or discarding the staging PDF.
     * 5) Promotes staged files with a durable recovery journal and backup/restore rollback,
     *    verifies the installed file tree, then persists Workspace, Book, Units, Lessons, and
     *    WorkspaceIndex in one Room transaction. Filesystem promotion and Room are not one ACID transaction.
     */

    /**
     * Approves an index for a book whose image archive is already registered in Room.
     * This operation persists only the reviewed catalog graph and never opens or splits a PDF.
     */
    suspend fun approveRegisteredBookIndexDraft(
        draft: com.example.data.workspace.BookIndexIntakeDraft,
        workspaceId: String,
        expectedBookRelativePath: String,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): ImportedWorkspace = withContext(Dispatchers.IO) {
        val approved = draft.requireApproved()
        onProgress("التحقق من سجل الكتاب ومساحة العمل", 8)
        val workspaceEntity = dao.getWorkspaceByIdSnapshot(workspaceId)
            ?: throw IllegalStateException("مساحة العمل المسجلة لم تعد موجودة في Room.")
        require(!UriIO.isContentUri(workspaceEntity.rootPath) && !workspaceEntity.rootPath.startsWith("safroot::")) {
            "اعتماد فهرس الصور يتطلب مساحة العمل الداخلية المحلية؛ استورد أرشيف SAF أولاً."
        }
        val rootDir = File(workspaceEntity.rootPath).canonicalFile
        require(rootDir.isDirectory) { "مجلد مساحة العمل الداخلية غير موجود." }
        require(workspaceEntity.gradeKey.equals(approved.gradeKey, ignoreCase = true)) {
            "الصف في مسودة الفهرس لا يطابق مساحة العمل المسجلة."
        }
        val identity = com.example.data.workspace.RoomBookIndexProjection.canonicalBookIdentity(
            gradeKey = approved.gradeKey,
            editionKey = approved.editionKey,
            subjectKey = approved.subjectKey,
            componentKey = approved.componentKey,
            sourceLayout = approved.sourceLayout,
            partKey = approved.partKey
        )
        require(identity.canonicalBookRel == expectedBookRelativePath) {
            "مسار هوية الكتاب في المسودة لا يطابق مسار الكتاب المسجل في Room."
        }
        val existingBook = dao.getBookSnapshot(workspaceId, identity.bookKey)
            ?: throw IllegalStateException("لا يوجد سجل Room سابق لهذا الكتاب؛ هذا المسار لا ينشئ كتباً جديدة.")
        require(existingBook.relativePath == expectedBookRelativePath) {
            "المسار النسبي للكتاب تغير عن السجل المسجل؛ أوقف الاعتماد لحماية الأرشيف."
        }
        require(existingBook.sourceSha256.equals(approved.sourceSha256, ignoreCase = true)) {
            "بصمة مصدر المسودة لا تطابق بصمة الكتاب المسجل."
        }
        require(existingBook.totalPdfPages == approved.totalPdfPages) {
            "عدد صفحات المصدر في المسودة لا يطابق سجل الكتاب المسجل."
        }

        val bundle = com.example.data.workspace.RoomBookIndexProjection.toApprovedRoomEntities(
            draft = approved,
            workspaceId = workspaceId,
            rootPath = rootDir.absolutePath,
            indexUriOrPath = "",
            existingBookRowId = existingBook.rowId
        )
        require(bundle.identity.bookKey == existingBook.bookKey &&
            bundle.book.relativePath == existingBook.relativePath
        ) { "مخطط Room الناتج لا يطابق هوية الكتاب المسجل." }

        onProgress("التحقق من صور الصفحات التي ستُربط بالدروس", 28)
        val bookDir = File(rootDir, expectedBookRelativePath).canonicalFile
        require(bookDir.isDirectory && bookDir.toPath().startsWith(rootDir.toPath())) {
            "مجلد أرشيف صور الكتاب غير موجود أو خارج مساحة العمل."
        }
        val requiredImagePaths = bundle.lessons.flatMap { lesson ->
            val directImageNumbering = bundle.book.schemaVersion == "edu.book_index.v3"
            com.example.data.workspace.RoomBookIndexProjection.lessonPageImageRelativePaths(
                expectedBookRelativePath,
                if (directImageNumbering) lesson.printedPageStart else lesson.pdfPageStart,
                if (directImageNumbering) lesson.printedPageEnd else lesson.pdfPageEnd,
                directImageNumbering = directImageNumbering
            )
        }.distinct()
        require(requiredImagePaths.isNotEmpty()) {
            "لا توجد صور صفحات مرتبطة بنطاقات الدروس في مسودة الفهرس."
        }
        requiredImagePaths.forEach { relativePath ->
            val image = File(rootDir, relativePath).canonicalFile
            require(image.toPath().startsWith(bookDir.toPath()) && image.isFile && image.length() > 0L) {
                "صورة صفحة مطلوبة غير موجودة في الأرشيف: $relativePath"
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "ملف صورة صفحة مرتبط بدرس تالف أو غير قابل للقراءة: $relativePath"
            }
        }

        onProgress("إنشاء بصمة الفهرس وحفظ الاعتماد في Room", 68)
        val bookToSave = bundle.book.copy(
            rowId = existingBook.rowId,
            coverPath = existingBook.coverPath,
            sourcePdfPath = existingBook.sourcePdfPath
        )
        val indexSha = roomCatalogFingerprint(bookToSave, bundle.units, bundle.lessons)
        val archiveSha = directoryFingerprint(bookDir)
        val indexRecord = WorkspaceIndexEntity(
            workspaceId = workspaceId,
            bookKey = existingBook.bookKey,
            indexUri = "",
            indexRelativePath = "",
            manifestUri = null,
            manifestRelativePath = null,
            indexSha256 = indexSha,
            manifestSha256 = archiveSha,
            sourceSha256 = existingBook.sourceSha256,
            indexSchemaVersion = "room.catalog.v1",
            manifestVersion = null,
            lastSyncedAt = System.currentTimeMillis()
        )
        val updatedWorkspace = workspaceEntity.copy(
            filesCount = rootDir.walkTopDown().count { it.isFile },
            importedAt = System.currentTimeMillis()
        )
        dao.upsertApprovedBookCatalog(
            workspace = updatedWorkspace,
            book = bookToSave,
            units = bundle.units,
            lessons = bundle.lessons,
            indexEntity = indexRecord
        )

        val committedBook = requireNotNull(dao.getBookSnapshot(workspaceId, existingBook.bookKey)) {
            "اختفى سجل الكتاب بعد محاولة الاعتماد في Room."
        }
        val committedIndex = dao.getWorkspaceIndexForBook(workspaceId, existingBook.bookKey)
        check(committedBook.approvalStatus == "APPROVED" && !committedBook.requiresReview) {
            "لم يثبت اعتماد سجل الكتاب في Room."
        }
        check(committedIndex?.indexSha256 == indexSha) {
            "لم تثبت بصمة الفهرس المعتمد في Room."
        }
        check(committedBook.relativePath == existingBook.relativePath &&
            committedBook.sourceSha256.equals(existingBook.sourceSha256, ignoreCase = true)
        ) { "تغيرت هوية الكتاب أو بصمة مصدره أثناء اعتماد الفهرس." }

        onProgress("تم حفظ الفهرس المعتمد دون إعادة تقطيع PDF", 100)
        val savedBooks = dao.getBooksForWorkspaceSnapshot(workspaceId).map { it.toModel() }
        val savedLessons = dao.getLessonsForWorkspaceSnapshot(workspaceId).map { it.toModel(workspaceId) }
        val savedUnits = dao.getWorkspaceUnitsForBookSnapshot(workspaceId, existingBook.bookKey).map { it.toModel() }
        val warnings = runCatching { json.decodeFromString<List<String>>(updatedWorkspace.warningsJson) }
            .getOrDefault(emptyList())
        ImportedWorkspace(
            workspaceId = workspaceId,
            gradeKey = updatedWorkspace.gradeKey,
            rootPath = updatedWorkspace.rootPath,
            title = updatedWorkspace.title,
            books = savedBooks,
            lessons = savedLessons,
            filesCount = updatedWorkspace.filesCount,
            warnings = warnings,
            importedAt = updatedWorkspace.importedAt,
            indexRecords = emptyList(),
            units = savedUnits
        )
    }

    suspend fun approveBookIndexAndSplitWorkspace(
        draft: com.example.data.workspace.BookIndexIntakeDraft,
        pdfInfo: PdfBookInfo,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ): ImportedWorkspace = withContext(Dispatchers.IO) {
        ensureApprovalRecovery()
        approvalOperationMutex.withLock {
        // Another approval may have completed or left a recovery journal while this request
        // waited for the operation lock. Reconcile again while holding that lock.
        recoverApprovalJournalUnderLock()
        val splitter = pdfBookSplitter
            ?: throw IllegalStateException("خدمة تقطيع PDF غير مهيأة في هذا السياق. تحقق من تمرير PdfBookSplitter عند إنشاء EduMiniRepository.")
        val approved = draft.requireApproved()

        onProgress("التحقق من هوية الكتاب ومساحة العمل", 10)
        val identity = com.example.data.workspace.RoomBookIndexProjection.canonicalBookIdentity(
            gradeKey = approved.gradeKey,
            editionKey = approved.editionKey,
            subjectKey = approved.subjectKey,
            componentKey = approved.componentKey,
            sourceLayout = approved.sourceLayout,
            partKey = approved.partKey
        )
        val existingGradeWorkspaces = dao.observeAllWorkspaces().first()
            .filter { it.gradeKey.equals(identity.gradeKey, ignoreCase = true) }
        val reusableLocalWorkspace = existingGradeWorkspaces.firstOrNull {
            !UriIO.isContentUri(it.rootPath)
        }
        val workspaceId = reusableLocalWorkspace?.workspaceId
            ?: "local-${identity.gradeKey.lowercase()}-${UUID.randomUUID().toString().take(6)}"
        val destDir = if (reusableLocalWorkspace != null && reusableLocalWorkspace.rootPath.isNotBlank()) {
            File(reusableLocalWorkspace.rootPath)
        } else {
            splitter.managedWorkspacePath(workspaceId)
        }

        val finalCanonicalBookDir = File(destDir, identity.canonicalBookRel)

        val gradeDisplay = com.example.data.workspace.BookMetadataMapper.gradeDisplayName(
            identity.gradeKey,
            approved.gradeName
        ) ?: identity.gradeKey
        val existingWarnings = reusableLocalWorkspace?.warningsJson?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }.orEmpty()

        onProgress("تجهيز الفهرس المعتمد في بيئة مرحلية معزولة", 24)
        val initialBundle = com.example.data.workspace.RoomBookIndexProjection.toApprovedRoomEntities(
            draft = approved,
            workspaceId = workspaceId,
            rootPath = destDir.absolutePath,
            indexUriOrPath = ""
        )
        val stagedWorkspace = WorkspaceEntity(
            workspaceId = workspaceId,
            gradeKey = identity.gradeKey,
            rootPath = destDir.absolutePath,
            title = reusableLocalWorkspace?.title?.takeIf { it.isNotBlank() }
                ?: "$gradeDisplay • ${approved.bookTitle.trim()}",
            filesCount = reusableLocalWorkspace?.filesCount ?: 0,
            warningsJson = json.encodeToString(existingWarnings),
            importedAt = System.currentTimeMillis()
        )

        val stagingDir = splitter.createStagingWorkspaceDir(workspaceId)
        try {
            val stagingCanonicalBookDir = File(stagingDir, identity.canonicalBookRel).apply { mkdirs() }

            onProgress("تجهيز سجل Room وتحويل صفحات الكتاب إلى صور", 40)

            // Slice into isolated stagingDir while resolving Room entity paths to live destDir.
            val splitResult = splitter.splitApprovedBookFromDatabase(
                workspace = stagedWorkspace,
                book = initialBundle.book,
                units = initialBundle.units,
                lessons = initialBundle.lessons,
                pdfInfo = pdfInfo,
                destDir = stagingDir,
                finalRootDir = destDir,
                onProgress = onProgress
            )

            onProgress("التحقق من صور الصفحات ونطاقات الدروس", 94)
            val expectedPageImages = splitResult.updatedLessons.flatMap { lesson ->
                com.example.data.workspace.RoomBookIndexProjection.lessonPageImageRelativePaths(
                    identity.canonicalBookRel,
                    lesson.pdfPageStart,
                    lesson.pdfPageEnd
                ).map { it.substringAfter("${identity.canonicalBookRel}/") }
            }.distinct()
            require(expectedPageImages.isNotEmpty()) { "لم يتم ربط أي صور صفحات بدروس الكتاب المعتمد." }
            expectedPageImages.forEach { relative ->
                val image = File(stagingCanonicalBookDir, relative)
                check(image.isFile && image.length() > 0L) {
                    "صورة صفحة مطلوبة غير موجودة بعد التحويل: $relative"
                }
            }
            val stagedArtifacts = stagingCanonicalBookDir.walkTopDown().filter { it.isFile }.toList()
            check(stagedArtifacts.isNotEmpty() && stagedArtifacts.all {
                it.parentFile?.canonicalFile == stagingCanonicalBookDir.canonicalFile &&
                    it.extension.equals("png", ignoreCase = true)
            }) {
                "مساحة الكتاب المرحلية يجب أن تحتوي cover.png وصور PNG المرقمة مباشرة داخل مجلد الجزء."
            }
            val canonicalIndexSha = roomCatalogFingerprint(
                splitResult.updatedBook,
                initialBundle.units,
                splitResult.updatedLessons
            )
            val canonicalManifestSha = directoryFingerprint(stagingCanonicalBookDir)
            val mergedWarnings = splitResult.warnings.distinct()
            val indexRecord = WorkspaceIndexEntity(
                workspaceId = workspaceId,
                bookKey = splitResult.updatedBook.bookKey,
                indexUri = "",
                indexRelativePath = "",
                manifestUri = null,
                manifestRelativePath = null,
                indexSha256 = canonicalIndexSha,
                manifestSha256 = canonicalManifestSha,
                sourceSha256 = splitResult.updatedBook.sourceSha256,
                indexSchemaVersion = "room.catalog.v1",
                manifestVersion = null,
                lastSyncedAt = System.currentTimeMillis()
            )

            // Persist recovery intent before touching the active directory. Startup recovery
            // reconciles this journal against the Room index hash, not the last written phase.
            onProgress("نقل الملفات المعتمدة وتثبيت قاعدة البيانات (Room)", 97)
            val existedBeforePromotion = finalCanonicalBookDir.exists()
            val backupBookDir = if (existedBeforePromotion) {
                File(
                    finalCanonicalBookDir.parentFile,
                    ".backup_${finalCanonicalBookDir.name}_${UUID.randomUUID().toString().take(6)}"
                )
            } else null
            val previousBookSha = if (existedBeforePromotion) directoryFingerprint(finalCanonicalBookDir) else ""
            val approvalJournalFile = createApprovalJournalFile(workspaceId, splitResult.updatedBook.bookKey)
            approvalRecoveryComplete = false
            writeApprovalJournal(
                approvalJournalFile, workspaceId, splitResult.updatedBook.bookKey,
                finalCanonicalBookDir, backupBookDir, stagingDir,
                canonicalIndexSha, canonicalManifestSha, existedBeforePromotion, previousBookSha, "PREPARED",
                catalogOnly = true
            )

            try {
                if (backupBookDir != null) {
                    moveOrCopyDirectory(finalCanonicalBookDir, backupBookDir)
                    updateApprovalJournalPhase(approvalJournalFile, "BACKED_UP")
                }
                val expectedBookFiles = snapshotFiles(stagingCanonicalBookDir)
                finalCanonicalBookDir.parentFile?.mkdirs()
                moveOrCopyDirectory(stagingCanonicalBookDir, finalCanonicalBookDir)

                verifyInstalledBookImages(
                    finalCanonicalBookDir, canonicalManifestSha, splitResult.updatedLessons,
                    expectedBookFiles
                )
                updateApprovalJournalPhase(approvalJournalFile, "PROMOTED")

                val actualFilesCount = destDir.walkTopDown().count { it.isFile && !isBackupEntry(destDir, it) }
                val finalizedBookCount = (
                    dao.getBooksForWorkspaceSnapshot(workspaceId).map { it.bookKey } +
                        splitResult.updatedBook.bookKey
                    ).distinct().size
                val finalizedWorkspace = stagedWorkspace.copy(
                    title = if (finalizedBookCount > 1) {
                        "$gradeDisplay • $finalizedBookCount كتاب"
                    } else {
                        "$gradeDisplay • ${splitResult.updatedBook.title}"
                    },
                    filesCount = actualFilesCount,
                    warningsJson = json.encodeToString(mergedWarnings),
                    importedAt = System.currentTimeMillis()
                )
                dao.upsertApprovedBookCatalog(
                    workspace = finalizedWorkspace,
                    book = splitResult.updatedBook,
                    units = initialBundle.units,
                    lessons = splitResult.updatedLessons,
                    indexEntity = indexRecord
                )
                updateApprovalJournalPhase(approvalJournalFile, "ROOM_COMMITTED")
                val committedIndex = dao.getWorkspaceIndexForBook(workspaceId, splitResult.updatedBook.bookKey)
                check(committedIndex?.indexSha256 == canonicalIndexSha) {
                    "لم يثبت تطابق سجل Room مع بصمة الفهرس بعد الاعتماد."
                }
                verifyInstalledBookImages(
                    finalCanonicalBookDir,
                    canonicalManifestSha,
                    dao.getLessonsForBookSnapshot(workspaceId, splitResult.updatedBook.bookKey),
                    snapshotFiles(finalCanonicalBookDir)
                )
                backupBookDir?.let { backup ->
                    check(!backup.exists() || (backup.deleteRecursively() && !backup.exists())) {
                        "تم اعتماد Room والملفات، لكن تعذر تنظيف النسخة الاحتياطية؛ ستتم معالجتها عند بدء التطبيق."
                    }
                }
                updateApprovalJournalPhase(approvalJournalFile, "CLEANED")
                check(approvalJournalFile.delete() || !approvalJournalFile.exists()) {
                    "اكتمل الاعتماد، لكن تعذر حذف سجل الاستعادة؛ سيُنظف عند بدء التطبيق."
                }
                approvalRecoveryComplete = true

                // Remove the temporary staging PDF copy ONLY after installed files and Room agree.
                splitter.discardIngestedBookPdf(pdfInfo)
                onProgress("تم اعتماد الفهرس وتقطيع الكتاب بنجاح", 100)

                val savedBooks = dao.getBooksForWorkspaceSnapshot(workspaceId).map { it.toModel() }
                val savedLessons = dao.getLessonsForWorkspaceSnapshot(workspaceId).map { it.toModel(workspaceId) }
                val savedUnits = dao.getWorkspaceUnitsForBookSnapshot(
                    workspaceId,
                    splitResult.updatedBook.bookKey
                ).map { it.toModel() }

                ImportedWorkspace(
                    workspaceId = workspaceId,
                    gradeKey = finalizedWorkspace.gradeKey,
                    rootPath = finalizedWorkspace.rootPath,
                    title = finalizedWorkspace.title,
                    books = savedBooks,
                    lessons = savedLessons,
                    filesCount = finalizedWorkspace.filesCount,
                    warnings = mergedWarnings,
                    importedAt = finalizedWorkspace.importedAt,
                    indexRecords = emptyList(),
                    units = savedUnits
                )
            } catch (commitError: Throwable) {
                val roomCommitted = runCatching {
                    dao.getWorkspaceIndexForBook(workspaceId, splitResult.updatedBook.bookKey)?.indexSha256 == canonicalIndexSha
                }.getOrDefault(false)
                if (roomCommitted) {
                    // Do not roll back files after Room committed. Keep the journal and backup
                    // so startup recovery can verify/finish safely.
                    approvalRecoveryComplete = false
                    runCatching { updateApprovalJournalPhase(approvalJournalFile, "ROOM_COMMITTED") }
                } else {
                    val rollback = runCatching {
                        if (backupBookDir?.isDirectory == true) {
                            val backupMatches = directoryFingerprint(backupBookDir) == previousBookSha
                            val activeMatches = finalCanonicalBookDir.isDirectory &&
                                directoryFingerprint(finalCanonicalBookDir) == previousBookSha
                            if (backupMatches) {
                                if (finalCanonicalBookDir.exists()) {
                                    check(finalCanonicalBookDir.deleteRecursively() || !finalCanonicalBookDir.exists())
                                }
                                moveOrCopyDirectory(backupBookDir, finalCanonicalBookDir)
                            } else if (activeMatches) {
                                check(backupBookDir.deleteRecursively() || !backupBookDir.exists())
                            } else {
                                error("تعذر إثبات سلامة النسخة السابقة أثناء rollback؛ تم الاحتفاظ بسجل الاستعادة.")
                            }
                        } else if (!existedBeforePromotion && finalCanonicalBookDir.exists()) {
                            check(finalCanonicalBookDir.deleteRecursively() || !finalCanonicalBookDir.exists())
                            if (reusableLocalWorkspace == null && destDir.walkTopDown().none { it.isFile }) {
                                runCatching { destDir.deleteRecursively() }
                            }
                        } else if (existedBeforePromotion) {
                            check(finalCanonicalBookDir.isDirectory &&
                                directoryFingerprint(finalCanonicalBookDir) == previousBookSha) {
                                "تعذر إثبات بقاء النسخة السابقة بعد فشل الاعتماد؛ تم الاحتفاظ بسجل الاستعادة وملفات staging."
                            }
                        }
                        true
                    }.getOrDefault(false)
                    if (rollback) {
                        runCatching { approvalJournalFile.delete() }
                    }
                    approvalRecoveryComplete = false
                }
                throw commitError
            }
        } finally {
            // If a journal remains, preserve staging/backup material for startup recovery.
            val safeWorkspaceId = workspaceId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(48)
            if (appContext?.let { File(it.filesDir, "edumini/approval-recovery").listFiles().orEmpty().none { file ->
                    file.name.startsWith("approval_${safeWorkspaceId}_")
                } } != false) {
                stagingDir.deleteRecursively()
            }
        }
        }
    }

    private fun createApprovalJournalFile(workspaceId: String, bookKey: String): File {
        val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب لسجل استعادة اعتماد الكتاب.")
        val dir = File(context.filesDir, "edumini/approval-recovery").apply { mkdirs() }
        val safeWorkspaceId = workspaceId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(48)
        val safeId = sha256Full("$workspaceId|$bookKey").take(24)
        return File(dir, "approval_${safeWorkspaceId}_$safeId.properties")
    }

    private fun writeApprovalJournal(
        file: File, workspaceId: String, bookKey: String, finalDir: File, backupDir: File?,
        stagingDir: File, indexSha: String, manifestSha: String, hadPrevious: Boolean,
        previousBookSha: String, phase: String, catalogOnly: Boolean = false
    ) {
        val props = Properties().apply {
            setProperty("workspaceId", workspaceId)
            setProperty("bookKey", bookKey)
            setProperty("finalDir", finalDir.absolutePath)
            setProperty("backupDir", backupDir?.absolutePath.orEmpty())
            setProperty("stagingDir", stagingDir.absolutePath)
            setProperty("indexSha256", indexSha)
            setProperty("manifestSha256", manifestSha)
            setProperty("catalogOnly", catalogOnly.toString())
            setProperty("hadPrevious", hadPrevious.toString())
            setProperty("previousBookSha256", previousBookSha)
            setProperty("phase", phase)
        }
        persistApprovalJournal(file, props)
    }

    private fun updateApprovalJournalPhase(file: File, phase: String) {
        val props = Properties().apply { FileInputStream(file).use { load(it) } }
        props.setProperty("phase", phase)
        persistApprovalJournal(file, props)
    }

    private fun persistApprovalJournal(file: File, props: Properties) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(temp).use { output ->
            props.store(output, "ai_books book approval recovery journal")
            output.fd.sync()
        }
        check(temp.renameTo(file)) { "تعذر حفظ سجل استعادة اعتماد الكتاب: ${file.name}" }
    }

    internal suspend fun recoverInterruptedBookApprovals() = ensureApprovalRecovery()

    private suspend fun ensureApprovalRecovery() = approvalOperationMutex.withLock {
        recoverApprovalJournalUnderLock()
        recoverBookRegistrationJournalsUnderLock()
        workspaceImporter.recoverInterruptedBookImageImports()
    }

    private suspend fun recoverBookRegistrationJournalsUnderLock() = withContext(Dispatchers.IO) {
        if (registrationRecoveryComplete) return@withContext
        val context = appContext ?: run { registrationRecoveryComplete = true; return@withContext }
        val dir = File(context.filesDir, "edumini/book-registration-recovery")
        dir.listFiles { candidate -> candidate.isFile && candidate.name.endsWith(".tmp") }
            .orEmpty().forEach { stale ->
                check(stale.delete() || !stale.exists()) {
                    "تعذر تنظيف ملف سجل استعادة تسجيل كتاب غير مكتمل: ${stale.name}"
                }
            }
        dir.listFiles { candidate -> candidate.isFile && candidate.name.endsWith(".properties") }
            .orEmpty().forEach { recoverBookRegistrationJournal(it) }
        registrationRecoveryComplete = true
    }

    private suspend fun recoverApprovalJournalUnderLock() = withContext(Dispatchers.IO) {
        approvalRecoveryMutex.withLock recoveryLock@ {
        if (approvalRecoveryComplete) return@recoveryLock
        val context = appContext
        if (context == null) {
            approvalRecoveryComplete = true
            return@recoveryLock
        }
        val journalDir = File(context.filesDir, "edumini/approval-recovery")
        journalDir.listFiles { file -> file.isFile && file.name.endsWith(".properties") }
            .orEmpty().forEach { journal ->
                val props = Properties().apply { FileInputStream(journal).use { load(it) } }
                val workspaceId = props.getProperty("workspaceId").orEmpty()
                val bookKey = props.getProperty("bookKey").orEmpty()
                val finalDir = File(props.getProperty("finalDir").orEmpty())
                val backupDir = props.getProperty("backupDir").orEmpty().takeIf { it.isNotBlank() }?.let(::File)
                val stagingDir = File(props.getProperty("stagingDir").orEmpty())
                val expectedIndexSha = props.getProperty("indexSha256").orEmpty()
                val expectedManifestSha = props.getProperty("manifestSha256").orEmpty()
                val catalogOnly = props.getProperty("catalogOnly", "false").toBoolean()
                val expectedPreviousBookSha = props.getProperty("previousBookSha256").orEmpty()
                val hadPrevious = props.getProperty("hadPrevious", "false").toBoolean()
                require(workspaceId.isNotBlank() && bookKey.isNotBlank() &&
                    finalDir.isAbsolute && finalDir.parentFile != null) {
                    "سجل استعادة اعتماد الكتاب غير صالح: ${journal.name}"
                }
                val stagingRoot = File(context.filesDir, "edumini/staging").canonicalPath + File.separator
                require(stagingDir.canonicalPath.startsWith(stagingRoot)) {
                    "مسار staging في سجل الاستعادة خارج مجلد staging المعتمد: ${journal.name}"
                }
                if (backupDir != null) {
                    require(backupDir.name.startsWith(".backup_") &&
                        backupDir.parentFile?.canonicalFile == finalDir.parentFile?.canonicalFile) {
                        "مسار النسخة الاحتياطية في سجل الاستعادة غير متوافق مع مجلد الكتاب: ${journal.name}"
                    }
                }
                val roomIndex = dao.getWorkspaceIndexForBook(workspaceId, bookKey)
                if (catalogOnly && roomIndex?.indexSha256 == expectedIndexSha) {
                    val book = dao.getBookSnapshot(workspaceId, bookKey)
                        ?: error("سجل الكتاب غير موجود في Room أثناء استعادة اعتماد الصور.")
                    val units = dao.getWorkspaceUnitsForBookSnapshot(workspaceId, bookKey)
                    val lessons = dao.getLessonsForBookSnapshot(workspaceId, bookKey)
                    check(roomCatalogFingerprint(book, units, lessons) == expectedIndexSha) {
                        "بصمة كتالوج Room لا تطابق سجل الاستعادة؛ تم الاحتفاظ بالنسخة الاحتياطية."
                    }
                    verifyInstalledBookImages(finalDir, expectedManifestSha, lessons, snapshotFiles(finalDir))
                    backupDir?.let { if (it.exists()) check(it.deleteRecursively()) }
                } else if (!catalogOnly && roomIndex?.indexSha256 == expectedIndexSha) {
                    val lessons = dao.getLessonsForBookSnapshot(workspaceId, bookKey)
                    val indexFile = File(finalDir, "index.json").takeIf { it.isFile }
                        ?: finalDir.walkTopDown().firstOrNull { it.isFile && it.name == "index.json" }
                    val manifestFile = File(finalDir, "book_manifest.json").takeIf { it.isFile }
                        ?: finalDir.walkTopDown().firstOrNull { it.isFile && it.name == "book_manifest.json" }
                    check(indexFile != null && manifestFile != null) {
                        "Room يشير إلى الفهرس القديم لكن ملفات index/manifest غير موجودة. حُفظت النسخة الاحتياطية وسجل الاستعادة دون حذفهما."
                    }
                    verifyInstalledBookFiles(
                        finalDir, indexFile, manifestFile, expectedIndexSha, expectedManifestSha,
                        lessons, snapshotFiles(finalDir)
                    )
                    backupDir?.let { if (it.exists()) check(it.deleteRecursively()) }
                } else {
                    if (backupDir?.isDirectory == true) {
                        val backupMatches = expectedPreviousBookSha.isNotBlank() &&
                            directoryFingerprint(backupDir) == expectedPreviousBookSha
                        val activeMatches = finalDir.isDirectory && expectedPreviousBookSha.isNotBlank() &&
                            directoryFingerprint(finalDir) == expectedPreviousBookSha
                        if (backupMatches || (expectedPreviousBookSha.isBlank() && !finalDir.exists())) {
                            if (finalDir.exists()) check(finalDir.deleteRecursively() || !finalDir.exists())
                            moveOrCopyDirectory(backupDir, finalDir)
                        } else if (activeMatches || (expectedPreviousBookSha.isBlank() && finalDir.isDirectory &&
                                directoryFingerprint(finalDir) == directoryFingerprint(backupDir))) {
                            // A fallback copy was interrupted; the original active directory is still intact.
                            check(backupDir.deleteRecursively() || !backupDir.exists())
                        } else {
                            error("تعذر إثبات اكتمال النسخة الاحتياطية أو سلامة النسخة النشطة؛ تم الاحتفاظ بسجل الاستعادة.")
                        }
                    } else if (!hadPrevious && finalDir.exists()) {
                        // No active book existed before this approval; every file here is uncommitted.
                        check(finalDir.deleteRecursively() || !finalDir.exists())
                    } else if (hadPrevious) {
                        val activeMatches = finalDir.isDirectory && (
                            expectedPreviousBookSha.isNotBlank() && directoryFingerprint(finalDir) == expectedPreviousBookSha
                        )
                        check(activeMatches) {
                            "النسخة الاحتياطية مفقودة ولا يمكن إثبات بقاء النسخة السابقة؛ حُفظ سجل الاستعادة لإيقاف تحميل مساحة العمل بأمان."
                        }
                    }
                }
                if (stagingDir.exists()) stagingDir.deleteRecursively()
                check(journal.delete() || !journal.exists()) { "تعذر حذف سجل الاستعادة: ${journal.name}" }
            }
        // A crash during staging occurs before a journal is created. At startup this directory
        // is exclusively owned by PDF approval staging, so unreferenced remnants are safe to remove.
        File(context.filesDir, "edumini/staging").listFiles().orEmpty().forEach { stale ->
            if (stale.isDirectory) stale.deleteRecursively()
        }
        journalDir.listFiles { file -> file.isFile && file.name.endsWith(".tmp") }
            .orEmpty().forEach { it.delete() }
        approvalRecoveryComplete = true
        }
    }

    private fun snapshotFiles(root: File): Map<String, Pair<Long, String>> =
        root.walkTopDown().filter { it.isFile }.associate { file ->
            root.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/') to
                (file.length() to sha256File(file))
        }

    private fun directoryFingerprint(root: File): String {
        require(root.isDirectory) { "مجلد النسخة السابقة غير موجود: ${root.absolutePath}" }
        val canonicalRoot = root.canonicalFile
        val entries = snapshotFiles(canonicalRoot).toSortedMap().entries.joinToString("\\n") { (path, metadata) ->
            "$path|${metadata.first}|${metadata.second}"
        }
        return sha256Full(entries)
    }

    private fun roomCatalogFingerprint(
        book: BookEntity,
        units: List<WorkspaceUnitEntity>,
        lessons: List<LessonEntity>
    ): String = sha256Full(buildString {
        append(book.bookKey).append('|').append(book.editionKey).append('|')
            .append(book.title).append('|').append(book.subjectKey).append('|')
            .append(book.componentKey.orEmpty()).append('|').append(book.relativePath).append('|')
            .append(book.partKey.orEmpty()).append('|').append(book.schemaVersion).append('|')
            .append(book.offset).append('|').append(book.approvalStatus).append('|').append(book.requiresReview).append('|')
            .append(book.sourceSha256.orEmpty()).append('\n')
        units.sortedWith(compareBy<WorkspaceUnitEntity> { it.sortOrder }.thenBy { it.unitKey }).forEach { unit ->
            append(unit.unitKey).append('|').append(unit.title).append('|')
                .append(unit.partKey.orEmpty()).append('|').append(unit.proposedPartKey.orEmpty()).append('|')
                .append(unit.assignmentStatus).append('|').append(unit.assignmentSource).append('|')
                .append(unit.assignmentEvidence).append('\n')
        }
        lessons.sortedWith(compareBy<LessonEntity> { it.sortOrder }.thenBy { it.unitKey }.thenBy { it.lessonKey }).forEach { lesson ->
            append(lesson.unitKey).append('|').append(lesson.lessonKey).append('|')
                .append(lesson.title).append('|').append(lesson.partKey.orEmpty()).append('|')
                .append(lesson.printedPageStart ?: 0).append('|').append(lesson.printedPageEnd ?: 0).append('|')
                .append(lesson.pdfPageStart ?: 0).append('|').append(lesson.pdfPageEnd ?: 0).append('|')
                .append(lesson.sortOrder).append('\n')
        }
    })

    private fun verifyInstalledBookImages(
        bookDir: File,
        expectedImagesFingerprint: String,
        lessons: List<LessonEntity>,
        expectedFiles: Map<String, Pair<Long, String>>
    ) {
        check(bookDir.isDirectory) { "مجلد صور الكتاب غير موجود بعد التثبيت." }
        check(directoryFingerprint(bookDir) == expectedImagesFingerprint) {
            "فشلت مطابقة بصمة صور صفحات الكتاب بعد التثبيت."
        }
        check(snapshotFiles(bookDir) == expectedFiles) {
            "تغيرت صور الكتاب أثناء النقل إلى مساحة العمل النشطة."
        }
        val files = expectedFiles.keys
        check(files.isNotEmpty() && files.all { path ->
            !path.contains('/') && path.endsWith(".png", ignoreCase = true)
        }) { "مجلد الكتاب يحتوي ملفات غير صور PNG ضمن عقد Workspace الجديد." }

        val root = bookDir.canonicalFile
        val numbering = com.example.data.workspace.PdfImageNumbering()
        lessons.forEach { lesson ->
            val startPage = lesson.pdfPageStart
                ?: throw IllegalStateException("بداية نطاق صفحات الدرس مفقودة: ${lesson.title}.")
            val endPage = lesson.pdfPageEnd
                ?: throw IllegalStateException("نهاية نطاق صفحات الدرس مفقودة: ${lesson.title}.")
            check(startPage >= 2 && endPage >= startPage) {
                "نطاق صفحات المصدر غير صالح للدرس: ${lesson.title}"
            }
            val imageNumbers = (startPage..endPage).mapNotNull(numbering::imageSequenceForPdfPage)
            check(imageNumbers.isNotEmpty()) {
                "لا يحتوي نطاق الدرس ${lesson.title} صفحات مرقمة قابلة للعرض."
            }
            imageNumbers.forEach { imageNumber ->
                val image = File(root, "$imageNumber.png")
                check(image.isFile && image.length() > 0L &&
                    image.canonicalPath.startsWith(root.path + File.separator)) {
                    "صورة صفحة الدرس غير موجودة أو خارج مجلد الكتاب: ${lesson.title} • $imageNumber.png"
                }
            }
        }
    }

    private fun verifyInstalledBookFiles(
        bookDir: File, indexFile: File, manifestFile: File, expectedIndexSha: String,
        expectedManifestSha: String, lessons: List<LessonEntity>,
        expectedFiles: Map<String, Pair<Long, String>>
    ) {
        check(bookDir.isDirectory && indexFile.isFile && manifestFile.isFile) {
            "ملفات الفهرس أو manifest غير موجودة بعد التثبيت."
        }
        check(sha256File(indexFile) == expectedIndexSha && sha256File(manifestFile) == expectedManifestSha) {
            "فشلت مطابقة SHA-256 للفهرس أو manifest بعد التثبيت."
        }
        check(snapshotFiles(bookDir) == expectedFiles) { "تغيرت ملفات الكتاب أثناء النقل إلى المساحة النشطة." }
        val root = bookDir.canonicalFile
        val numbering = com.example.data.workspace.PdfImageNumbering()
        lessons.forEach { lesson ->
            val startPage = lesson.pdfPageStart
                ?: throw IllegalStateException("بداية نطاق صفحات الدرس مفقودة: ${lesson.title}.")
            val endPage = lesson.pdfPageEnd
                ?: throw IllegalStateException("نهاية نطاق صفحات الدرس مفقودة: ${lesson.title}.")
            check(startPage >= 2 && endPage >= startPage) {
                "نطاق صفحات المصدر غير صالح للدرس: ${lesson.title}"
            }
            val imageNumbers = (startPage..endPage).mapNotNull(numbering::imageSequenceForPdfPage)
            check(imageNumbers.isNotEmpty()) {
                "لا يحتوي نطاق الدرس ${lesson.title} صفحات مرقمة قابلة للعرض."
            }
            imageNumbers.forEach { imageNumber ->
                val image = File(root, "$imageNumber.png")
                check(image.isFile && image.length() > 0L &&
                    image.canonicalPath.startsWith(root.path + File.separator)) {
                    "صورة صفحة الدرس غير موجودة أو خارج مجلد الكتاب: ${lesson.title} • $imageNumber.png"
                }
            }
        }
    }

    private fun isBackupEntry(root: File, candidate: File): Boolean =
        runCatching {
            val rel = root.toPath().relativize(candidate.toPath())
            (0 until rel.nameCount).any { idx -> rel.getName(idx).toString().startsWith(".backup_") }
        }.getOrDefault(false)

    private fun moveOrCopyDirectory(sourceDir: File, targetDir: File) {
        require(sourceDir.isDirectory) {
            "المجلد المرحلي المصدر غير موجود أو ليس مجلداً: ${sourceDir.absolutePath}"
        }
        targetDir.parentFile?.mkdirs()
        if (targetDir.exists()) {
            check(targetDir.deleteRecursively() && !targetDir.exists()) {
                "تعذر إزالة الوجهة السابقة قبل النقل: ${targetDir.absolutePath}"
            }
        }
        if (sourceDir.renameTo(targetDir)) {
            check(targetDir.isDirectory) {
                "فشل التحقق من المجلد بعد النقل: ${targetDir.absolutePath}"
            }
            return
        }

        // File.copyRecursively returns the destination File, not a Boolean.
        // Verify the complete file tree before deleting the source.
        sourceDir.copyRecursively(targetDir, overwrite = true)
        check(targetDir.isDirectory && directoriesMatch(sourceDir, targetDir)) {
            "تعذر التحقق من اكتمال نسخ المجلد من ${sourceDir.absolutePath} إلى ${targetDir.absolutePath}"
        }
        check(sourceDir.deleteRecursively() || !sourceDir.exists()) {
            "تم نسخ المجلد والتحقق منه، لكن تعذر حذف المصدر المرحلي: ${sourceDir.absolutePath}"
        }
    }

    private fun directoriesMatch(sourceDir: File, targetDir: File): Boolean {
        if (!sourceDir.isDirectory || !targetDir.isDirectory) return false
        fun snapshot(root: File): Map<String, Pair<Long, String>> =
            root.walkTopDown().filter { it.isFile }.associate { file ->
                val relative = root.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/')
                relative to (file.length() to sha256File(file))
            }
        return snapshot(sourceDir) == snapshot(targetDir)
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun saveImportedWorkspace(imported: ImportedWorkspace) {
        val graph = toWorkspaceCatalogGraph(imported)
        if (imported.indexRecords.isNotEmpty() || imported.units.isNotEmpty()) {
            dao.syncDirectWorkspaceCatalog(
                workspace = graph.workspace,
                books = graph.books,
                lessons = graph.lessons,
                indexes = graph.indexes,
                units = graph.units
            )
        } else {
            dao.saveWorkspaceGraph(graph.workspace, graph.books, graph.lessons)
        }
    }

    private suspend fun toWorkspaceCatalogGraph(imported: ImportedWorkspace): WorkspaceCatalogGraph {
        // Validate every imported BookRef against the same canonical identity used by
        // PDF approval, direct binding and ZIP parsing. Never persist a valid year with
        // a legacy or mismatched bookKey: dependent Room rows are isolated by this key.
        val canonicalBookKeys = imported.books.map { book ->
            val edition = requireNotNull(
                com.example.data.workspace.WorkspacePathContract.normalizeEditionYear(book.editionKey)
            ) {
                "كتاب مستورد بلا سنة طبعة صالحة: ${book.relativePath}"
            }
            val parsedResult = curriculumCatalogDao?.let { CurriculumCatalogPathResolver(it).parse(book.relativePath) }
                ?: com.example.data.workspace.WorkspacePathContract.parse(book.relativePath)
            val parsedPath = parsedResult as? com.example.data.workspace.WorkspacePathContract.ParseResult.Resolved
                ?: throw IllegalArgumentException("مسار الكتاب المستورد لا يطابق عقد الصف/الطبعة/المادة/القسم/الجزء أو ارتباطه في كتالوج Room: ${book.relativePath}")
            val pathIdentity = parsedPath.value
            require(book.partKey.equals(pathIdentity.partKey, ignoreCase = true)) {
                "مفتاح الجزء في بيانات الكتاب لا يطابق مساره: ${book.relativePath}"
            }
            require(pathIdentity.gradeKey.equals(imported.gradeKey, ignoreCase = true)) {
                "الصف في مسار الكتاب لا يطابق مساحة العمل: ${book.relativePath}"
            }
            require(pathIdentity.editionKey == edition) {
                "سنة الطبعة في مسار الكتاب لا تطابق بياناته: ${book.relativePath}"
            }
            require(pathIdentity.subjectKey.equals(book.subjectKey, ignoreCase = true) &&
                pathIdentity.componentKey.equals(book.componentKey, ignoreCase = true)
            ) {
                "المادة أو المكوّن في مسار الكتاب لا يطابق بياناته: ${book.relativePath}"
            }
            val layout = if (pathIdentity.partKey == "BOTH") {
                com.example.data.workspace.IndexSourceLayout.MERGED_PARTS_FILE
            } else {
                com.example.data.workspace.IndexSourceLayout.SINGLE_PART_FILE
            }
            val identity = com.example.data.workspace.RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = pathIdentity.gradeKey,
                editionKey = edition,
                subjectKey = pathIdentity.subjectKey,
                componentKey = pathIdentity.componentKey,
                sourceLayout = layout,
                partKey = pathIdentity.partKey
            )
            require(book.bookKey == identity.bookKey) {
                "مفتاح الكتاب لا يطابق هويته المركبة. المتوقع ${identity.bookKey}، المستلم ${book.bookKey}."
            }
            identity.bookKey
        }.toSet()
        require(canonicalBookKeys.size == imported.books.size) {
            "توجد هويات كتب مكررة داخل مساحة العمل المستوردة."
        }
        require(imported.lessons.all { it.bookKey in canonicalBookKeys }) {
            "يوجد درس مرتبط بمفتاح كتاب غير موجود في مساحة العمل المستوردة."
        }
        require(imported.indexRecords.all { it.bookKey in canonicalBookKeys }) {
            "يوجد فهرس مرتبط بمفتاح كتاب غير موجود في مساحة العمل المستوردة."
        }
        require(imported.units.all { it.bookKey in canonicalBookKeys }) {
            "توجد وحدة مرتبطة بمفتاح كتاب غير موجود في مساحة العمل المستوردة."
        }

        val workspaceEntity = WorkspaceEntity(
            workspaceId = imported.workspaceId,
            gradeKey = imported.gradeKey,
            rootPath = imported.rootPath,
            title = imported.title,
            filesCount = imported.filesCount,
            warningsJson = json.encodeToString(imported.warnings),
            importedAt = imported.importedAt
        )
        val bookEntities = imported.books.map { book ->
            BookEntity(
                workspaceId = imported.workspaceId,
                bookKey = book.bookKey,
                editionKey = requireNotNull(com.example.data.workspace.WorkspacePathContract.normalizeEditionYear(book.editionKey)) {
                    "كتاب مستورد بلا سنة طبعة صالحة: ${book.relativePath}"
                },
                title = book.title,
                subjectKey = book.subjectKey,
                componentKey = book.componentKey,
                relativePath = book.relativePath,
                lessonsCount = book.lessonsCount,
                coverPath = book.coverPath,
                sourcePdfPath = book.sourcePdfPath,
                subjectName = book.subjectName,
                approvalStatus = book.approvalStatus ?: "LEGACY_UNVERIFIED",
                requiresReview = book.requiresReview,
                sourceReviewStatus = book.sourceReviewStatus ?: "UNKNOWN",
                schemaVersion = book.schemaVersion,
                gradeName = book.gradeName,
                sourceLayout = book.sourceLayout,
                sourceLayoutEvidence = book.sourceLayoutEvidence,
                partKey = book.partKey,
                offset = book.offset,
                totalPdfPages = book.totalPdfPages,
                sourceFileName = book.sourceFileName,
                sourceSha256 = book.sourceSha256
            )
        }
        val lessonEntities = imported.lessons.map { lesson ->
            LessonEntity(
                workspaceId = imported.workspaceId,
                grade = lesson.grade,
                rootPath = lesson.rootPath,
                bookKey = lesson.bookKey,
                bookTitle = lesson.bookTitle,
                subjectKey = lesson.subjectKey,
                componentKey = lesson.componentKey,
                unitKey = lesson.unitKey,
                unitTitle = lesson.unitTitle,
                lessonKey = lesson.lessonKey,
                title = lesson.title,
                partKey = lesson.partKey,
                pageRange = lesson.pageRange,
                interactivePath = lesson.interactivePath,
                printedPageRange = lesson.printedPageRange,
                printedPageStart = lesson.printedPageStart,
                printedPageEnd = lesson.printedPageEnd,
                pdfPageStart = lesson.pdfPageStart,
                pdfPageEnd = lesson.pdfPageEnd,
                sortOrder = lesson.sortOrder
            )
        }
        val indexEntities = imported.indexRecords.map { index ->
            WorkspaceIndexEntity(
                workspaceId = imported.workspaceId,
                bookKey = index.bookKey,
                indexUri = index.indexUriOrPath,
                indexRelativePath = index.indexRelativePath,
                manifestUri = index.manifestUriOrPath,
                manifestRelativePath = index.manifestRelativePath,
                indexSha256 = index.indexSha256,
                manifestSha256 = index.manifestSha256,
                sourceSha256 = index.sourceSha256,
                indexSchemaVersion = index.indexSchemaVersion,
                manifestVersion = index.manifestVersion,
                lastSyncedAt = index.lastSyncedAt
            )
        }
        val unitEntities = imported.units.map { unit ->
            WorkspaceUnitEntity(
                workspaceId = imported.workspaceId,
                bookKey = unit.bookKey,
                unitKey = unit.unitKey,
                title = unit.title,
                partKey = unit.partKey,
                sortOrder = unit.sortOrder,
                sourceIndexPath = unit.sourceIndexPath,
                proposedPartKey = unit.proposedPartKey,
                assignmentStatus = unit.assignmentStatus,
                assignmentSource = unit.assignmentSource,
                assignmentEvidence = unit.assignmentEvidence
            )
        }
        return WorkspaceCatalogGraph(
            workspace = workspaceEntity,
            books = bookEntities,
            lessons = lessonEntities,
            indexes = indexEntities,
            units = unitEntities
        )
    }

    private fun deleteManagedWorkspaceDirectory(rootPath: String) {
        val context = appContext ?: return
        if (rootPath.isBlank() || UriIO.isContentUri(rootPath)) return
        runCatching {
            val managedRoot = File(context.filesDir, "edumini/workspaces").canonicalFile
            val candidate = File(rootPath).canonicalFile
            val managedPrefix = managedRoot.path + File.separator
            if (candidate.path.startsWith(managedPrefix)) {
                candidate.deleteRecursively()
            }
        }
    }

    suspend fun loadProviders(): List<ProviderConfig> = providerStorage.loadProviders()

    suspend fun loadAiModelCatalog(): List<com.example.data.ai.AiModelDefinition> =
        providerStorage.loadModelCatalog()

    suspend fun addAiModel(model: com.example.data.ai.AiModelDefinition) =
        providerStorage.addModelDefinition(model)

    suspend fun updateAiModel(originalModelId: String, model: com.example.data.ai.AiModelDefinition) =
        providerStorage.updateModelDefinition(originalModelId, model)

    suspend fun deleteAiModel(modelId: String) =
        providerStorage.deleteModelDefinition(modelId)

    suspend fun setDefaultAiModel(provider: ProviderType, modelId: String) =
        providerStorage.setDefaultModel(provider, modelId)

    suspend fun loadSelectedProviderType(): ProviderType = providerStorage.loadSelectedProviderType()

    suspend fun saveSelectedProviderType(type: ProviderType) = providerStorage.saveSelectedProviderType(type)

    suspend fun saveProviders(providers: List<ProviderConfig>) {
        providerStorage.saveProviders(providers)
    }

    suspend fun setProviderEnabled(providerId: String, enabled: Boolean): List<ProviderConfig> {
        providerStorage.setProviderEnabled(providerId, enabled)
        return providerStorage.loadProviders()
    }

    suspend fun reactivateProvider(providerId: String): List<ProviderConfig> {
        providerStorage.manuallyReactivateProvider(providerId)
        return providerStorage.loadProviders()
    }

    suspend fun testProviderConnection(profile: ProviderConfig): String {
        return aiGenerationService.testProviderConnection(profile)
    }

    suspend fun clearGenerationRuns() {
        dao.clearGenerationRuns()
    }

    suspend fun generateContent(
        workspaceId: String,
        lesson: LessonRef,
        task: TaskType,
        source: String,
        extra: String,
        providers: List<ProviderConfig>,
        selectedProvider: ProviderType,
        selectedModelId: String,
        selectedProfileId: String,
        questionCount: Int,
        attachPdfPages: Boolean,
        sourceAttachmentModeOverride: String? = null,
        questionTypeIds: List<String> = emptyList(),
        questionLanguage: String = "ar",
        questionStyleHint: String = "",
        difficultyHint: String = "",
        template: PromptTemplateRecord? = null,
        catalogModels: List<com.example.data.ai.AiModelDefinition> = emptyList(),
        knownPersonNames: Collection<String> = emptyList(),
        onProgress: (percent: Int, stage: String) -> Unit = { _, _ -> }
    ): GeneratedResult {
        require(selectedModelId.isNotBlank()) { "يجب اختيار نموذج من قائمة مدير النظام." }
        require(providers.any { it.id == selectedProfileId && it.provider == selectedProvider }) {
            "ملف API المحدد غير موجود أو لا ينتمي إلى المزود المختار."
        }
        if (providers.none { it.provider == selectedProvider && it.enabled && it.apiKey.isNotBlank() }) {
            throw IllegalStateException("لا يوجد أي ملف API مفعّل بمفتاح صالح للمزود ${selectedProvider.displayName}.")
        }
        require(questionLanguage in setOf("ar", "en", "ar_en")) { "لغة الأسئلة المحددة غير مدعومة." }
        if (task == TaskType.QUESTIONS) {
            require(questionCount in 1..30) { "عدد الأسئلة يجب أن يكون بين 1 و30." }
            val allowedTypeIds = com.example.model.QuestionType.entries.map { it.id }.toSet()
            require(questionTypeIds.distinct().size == questionTypeIds.size && questionTypeIds.all { it in allowedTypeIds }) {
                "تتضمن قائمة أنواع الأسئلة قيمة غير مدعومة أو مكررة."
            }
            val effectiveTypeCount = if (questionTypeIds.isEmpty()) 3 else questionTypeIds.size
            require(effectiveTypeCount in 1..questionCount.coerceIn(1, 30)) {
                "عدد أنواع الأسئلة المختارة أكبر من عدد الأسئلة المطلوب."
            }
        }
        onProgress(8, "قراءة بيانات الدرس وتجهيز المصدر")
        val effectiveSource = source.trim()
        val activeTemplate = template ?: dao.observePromptTemplates().first()
            .firstOrNull { it.task == task.id }
            ?.let { entity ->
                PromptTemplateRecord(
                    id = entity.id,
                    title = entity.title,
                    task = TaskType.fromId(entity.task),
                    instructions = entity.instructions,
                    isBuiltIn = entity.id.startsWith("builtin_"),
                    responseSchemaJson = entity.responseSchemaJson,
                    responseMappingJson = entity.responseMappingJson,
                    responseFormat = entity.responseFormat,
                    sourceAttachmentMode = entity.sourceAttachmentMode,
                    version = entity.version
                )
            }
            ?: DEFAULT_PROMPT_TEMPLATES.firstOrNull { it.task == task }
        onProgress(18, "تجهيز مصدر صفحات الدرس من مساحة العمل")
        val attachmentMode = if (attachPdfPages) {
            LessonSourceAttachmentMode.parse(sourceAttachmentModeOverride ?: activeTemplate?.sourceAttachmentMode)
        } else LessonSourceAttachmentMode.NONE
        val shouldAttachSource = attachPdfPages && attachmentMode != LessonSourceAttachmentMode.NONE
        val book = dao.getBooksForWorkspaceSnapshot(workspaceId.ifBlank { lesson.workspaceId })
            .firstOrNull { it.bookKey == lesson.bookKey }
        val lessonPageRange = if (shouldAttachSource) {
            val selectedBook = requireNotNull(book) {
                "تعذر العثور على الكتاب المسجل في Room لقراءة مصدر الدرس."
            }
            requireNotNull(LessonSourcePageRangeResolver.resolve(selectedBook.schemaVersion, lesson)) {
                "لا يوجد نطاق صور معتمد لهذا الدرس؛ راجع نطاق الصفحات في الفهرس المعتمد."
            }
        } else null
        val lessonImagePaths = if (shouldAttachSource) {
            val selectedBook = requireNotNull(book)
            RoomBookIndexProjection.lessonPageImageRelativePaths(
                bookRelativePath = selectedBook.relativePath,
                pdfPageStart = lessonPageRange?.start,
                pdfPageEnd = lessonPageRange?.end,
                directImageNumbering = lessonPageRange?.directImageNumbering == true
            )
        } else emptyList()
        val pageImages = if (shouldAttachSource && attachmentMode == LessonSourceAttachmentMode.WORKSPACE_IMAGES) {
            aiGenerationService.extractWorkspaceLessonPageImagesBase64(
                workspaceRoot = lesson.rootPath,
                bookRelativePath = requireNotNull(book).relativePath,
                pdfPageStart = lessonPageRange?.start,
                pdfPageEnd = lessonPageRange?.end,
                directImageNumbering = lessonPageRange?.directImageNumbering == true
            )
        } else emptyList()
        val lessonPdfPayload = if (shouldAttachSource && attachmentMode == LessonSourceAttachmentMode.WORKSPACE_PDF) {
            require(selectedProvider == ProviderType.GEMINI) {
                "إرفاق PDF الدرس متاح حالياً مع Gemini فقط؛ اختر إرفاق الصور لهذا المزود."
            }
            val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب لتجهيز PDF الدرس.")
            try {
                WorkspaceImagePdfConverter.createRequestPayload(
                    context = context,
                    workspaceRoot = lesson.rootPath,
                    imageRelativePaths = lessonImagePaths
                )
            } catch (failure: Throwable) {
                if (failure is CancellationException) throw failure
                throw IllegalStateException(
                    "تعذر تجهيز مرفق PDF من صور الدرس المحددة: ${failure.message ?: "خطأ مصدر غير معروف"}",
                    failure
                )
            }
        } else null
        onProgress(32, "التحقق من مرفقات المصدر ومخطط الاستجابة")
        require(effectiveSource.isNotBlank() || pageImages.isNotEmpty() || lessonPdfPayload != null) {
            "لم يتم تجهيز نص أو مرفق صالح؛ تحقق من ارتباط صور الدرس ونطاقه في مساحة العمل ثم أعد المحاولة."
        }
        // Question JSON is derived from the canonical question-content contract, not a second editable template schema.
        val responseSchema = when (task) {
            TaskType.QUESTIONS -> QuestionResponseContract.schemaFor(questionTypeIds, difficultyHint)
            TaskType.LESSON_TEXT,
            TaskType.OBJECTIVES, TaskType.CONCEPTS,
            TaskType.SOURCE_QUESTIONS, TaskType.EDUCATIONAL_ACTIVITIES, TaskType.INTERACTIVE_LESSON,
            TaskType.CONTENT_REVIEW -> BookIndexPromptRegistry.blueprintFor(task).schemaSnippet
            else -> activeTemplate?.responseSchemaJson.orEmpty()
        }
        // These contracts protect verbatim source questions, stable learning maps,
        // and the activity package parser. User response mappings must not rewrite their payloads.
        val isLocked = task.isContractLocked || task == TaskType.LESSON_TEXT
        val responseMapping = if (isLocked) "" else activeTemplate?.responseMappingJson.orEmpty()
        val responseFormat = if (isLocked) {
            "json"
        } else {
            activeTemplate?.responseFormat ?: if (responseSchema.isNotBlank()) "json" else "text"
        }
        if (responseFormat.equals("json", ignoreCase = true)) {
            val schemaIssues = TemplateOutputValidator.validateSchema(responseSchema)
            if (schemaIssues.isNotEmpty()) {
                throw TemplateOutputValidator.ValidationException(
                    TemplateOutputValidator.FailureCode.INVALID_TEMPLATE_SCHEMA,
                    schemaIssues
                )
            }
        }
        val templateInstructions = activeTemplate?.instructions.orEmpty().trim()
        val effectiveExtra = if (templateInstructions.isNotBlank() && extra.contains(templateInstructions)) {
            extra.trim()
        } else {
            listOf(templateInstructions, extra.trim()).filter { it.isNotBlank() }.distinct().joinToString("\n\n")
        }
        val schemaHash = sha256Full(responseSchema)
        val mappingHash = sha256Full(responseMapping)
        val pdfHash = if (shouldAttachSource) book?.sourceSha256.orEmpty() else ""
        val requestSeed = listOf(
            activeTemplate?.id.orEmpty(),
            activeTemplate?.version?.toString().orEmpty(),
            attachmentMode,
            task.id,
            lesson.grade,
            lesson.bookKey,
            lesson.unitKey,
            lesson.lessonKey,
            lesson.pageRange.orEmpty(),
            schemaHash,
            mappingHash,
            responseFormat,
            questionCount.toString(),
            questionTypeIds.sorted().joinToString(","),
            questionLanguage,
            questionStyleHint,
            difficultyHint,
            pdfHash,
            effectiveSource,
            effectiveExtra
        ).joinToString("|")
        val requestSeedHash = sha256Full(requestSeed)
        val catalogSource = catalogModels.ifEmpty { providerStorage.loadModelCatalog() }
        val modelFallbackIds = catalogSource
            .filter {
                it.provider == selectedProvider &&
                    it.modelId != selectedModelId &&
                    it.isEnabled &&
                    it.supportsGenerateContent &&
                    it.lifecycleStatus != com.example.data.ai.AiModelDefinition.STATUS_DEPRECATED
            }
            .sortedWith(
                compareBy<com.example.data.ai.AiModelDefinition> { !it.isDefault }
                    .thenBy { it.modelId }
                    .thenBy { it.displayName }
            )
            .map { it.modelId }
            .distinct()
        val startedMs = System.currentTimeMillis()
        onProgress(42, "إرسال البرومبت والمرفق إلى مزود الذكاء الاصطناعي")
        val prompt = withContext(Dispatchers.IO) {
            aiGenerationService.buildPrompt(
                lesson = lesson,
                task = task,
                source = effectiveSource,
                extra = effectiveExtra,
                questionCount = questionCount,
                questionTypeIds = questionTypeIds,
                questionLanguage = questionLanguage,
                attachedPdfPagesCount = lessonPageRange?.pageCount ?: 0,
                questionStyleHint = questionStyleHint,
                difficultyHint = difficultyHint,
                responseSchemaJson = responseSchema,
                responseFormat = responseFormat,
                knownPersonNames = knownPersonNames
            )
        }
        val result = executeAiTask(
            workspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath },
            taskId = task.id,
            lessonKey = lesson.lessonKey,
            request = AiExecutionRequest(
                prompt = prompt,
                providers = providers,
                selectedProvider = selectedProvider,
                requestedModelId = selectedModelId,
                requestedProfileId = selectedProfileId,
                modelFallbackIds = modelFallbackIds,
                pdfPageImagesBase64 = pageImages,
                pdfDocumentBase64 = lessonPdfPayload?.base64,
                responseSchemaJson = responseSchema,
                responseFormat = responseFormat,
                templateId = activeTemplate?.id.orEmpty(),
                templateVersion = activeTemplate?.version ?: 1,
                responseSchemaHash = schemaHash,
                requestFingerprint = requestSeedHash,
                sourcePdfHash = pdfHash,
                knownPersonNames = knownPersonNames
            )
        )
        onProgress(88, "فحص الاستجابة مع الاحتفاظ بالمحتوى المستلم")
        val responseIssues = mutableListOf<String>()
        if (responseFormat.equals("json", ignoreCase = true)) {
            val outputIssues = runCatching {
                TemplateOutputValidator.validateOutput(result.text, responseSchema)
            }.getOrElse { error ->
                listOf("تعذر تنفيذ فحص عقد JSON: ${error.message ?: "خطأ تحقق غير محدد"}")
            }
            responseIssues += outputIssues
        }
        if (task == TaskType.QUESTIONS) {
            val questionValidation = runCatching {
                QuestionBankEngine.parseGeneratedQuestions(
                    rawText = result.text,
                    workspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath },
                    lesson = lesson,
                    expectedCount = questionCount,
                    selectedTypeIds = questionTypeIds,
                    expectedDifficultyId = difficultyHint
                )
            }
            questionValidation.exceptionOrNull()?.message?.let { message ->
                responseIssues += message
            }
        }

        if (responseIssues.isNotEmpty()) {
            runCatching {
                dao.insertGenerationRun(
                    GenerationRunEntity(
                        id = "run-validation-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().take(6),
                        workspaceId = workspaceId.ifBlank { lesson.rootPath },
                        lessonKey = lesson.lessonKey,
                        task = task.id,
                        providerLabel = result.providerLabel,
                        model = result.model,
                        status = "RESPONSE_REVIEW_REQUIRED",
                        errorSummary = responseIssues.joinToString("; ").take(220),
                        createdAt = Instant.now().toString(),
                        durationMs = result.durationMs.coerceAtLeast(1L),
                        tokensUsed = result.tokensUsed
                    )
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                responseIssues += "تعذر حفظ سجل تشخيص التحقق: ${error.message ?: "خطأ قاعدة بيانات غير محدد"}"
            }
        }

        // Never transform a response that failed its contract: preserve exactly what the
        // provider returned so the feature UI can display and review it.
        val adaptedText = if (responseIssues.isEmpty()) {
            runCatching { TemplateResponseAdapter.adapt(result.text, responseMapping) }
                .onFailure { responseIssues += "فشل تحويل الحقول إلى نموذج التطبيق: ${it.message ?: "خطأ غير محدد"}" }
                .getOrDefault(result.text)
        } else result.text

        onProgress(96, "حفظ الاستجابة وبصماتها مع حالة التحقق")
        return result.copy(
            text = adaptedText,
            contentHash = sha256Full(adaptedText),
            validationIssues = responseIssues.toList()
        )
    }

    /**
     * The single application-owned provider execution path used by Content Studio,
     * lesson preparation, book-index discovery and future AI features.
     *
     * Feature callers prepare prompts/contracts and attachments; this method owns
     * provider-key reservation, runtime state updates, model fallback and run telemetry.
     */
    suspend fun executeAiTask(
        workspaceId: String,
        taskId: String,
        lessonKey: String = "",
        request: AiExecutionRequest
    ): GeneratedResult {
        require(taskId.isNotBlank()) { "معرّف مهمة AI مطلوب." }
        val startedAt = System.currentTimeMillis()
        val modelFallbackIds = request.modelFallbackIds.ifEmpty {
            providerStorage.loadModelCatalog()
                .filter {
                    it.provider == request.selectedProvider &&
                        it.modelId != request.requestedModelId &&
                        it.isEnabled &&
                        it.supportsGenerateContent &&
                        it.lifecycleStatus != com.example.data.ai.AiModelDefinition.STATUS_DEPRECATED
                }
                .sortedWith(compareBy<com.example.data.ai.AiModelDefinition> { !it.isDefault }.thenBy { it.displayName })
                .map { it.modelId }
                .distinct()
        }
        return aiGenerationService.execute(
            request.copy(
                modelFallbackIds = modelFallbackIds,
                onReserveProvider = { profile -> providerStorage.reserveProviderKey(profile.id) },
                onProviderStateChanged = { providerId, status, retryAfter ->
                    providerStorage.updateProviderRuntimeState(providerId, status, retryAfter)
                },
                onAttemptFinished = { providerLabel, model, success, error ->
                    dao.insertGenerationRun(
                        GenerationRunEntity(
                            id = "run-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}",
                            workspaceId = workspaceId,
                            lessonKey = lessonKey,
                            task = taskId,
                            providerLabel = providerLabel,
                            model = model,
                            status = if (success) "SUCCESS" else "FAILED",
                            errorSummary = error?.take(220),
                            createdAt = Instant.now().toString(),
                            durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
                            tokensUsed = 0
                        )
                    )
                }
            )
        )
    }

    suspend fun persistDraft(
        workspaceId: String,
        lesson: LessonRef,
        task: TaskType,
        providerLabel: String,
        model: String,
        text: String,
        title: String,
        sourceText: String,
        status: DraftStatus = DraftStatus.DRAFT,
        generation: com.example.model.GeneratedResult? = null,
        expectedLatestVersion: Int? = null,
        targetLearnerId: String = ""
    ): DraftRecord {
        val persist = suspend {
            val canonicalWorkspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
            val scopedTargetLearnerId = if (task == TaskType.REMEDIATION) targetLearnerId.trim() else ""
            val maxVer = dao.getMaxDraftVersion(
                workspaceId = canonicalWorkspaceId,
                legacyRootPath = lesson.rootPath,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                task = task.id,
                targetLearnerId = scopedTargetLearnerId
            )
            if (expectedLatestVersion != null && maxVer != expectedLatestVersion) {
                throw StaleDraftRevisionException(expectedLatestVersion, maxVer, task)
            }
            val id = "draft-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"
            val createdAt = Instant.now().toString()
            val provenanceSource = sourceText.trim()
            val sourceHash = sha256Short(provenanceSource)
            val sourceIndexSha256 = dao.getWorkspaceIndexForBook(canonicalWorkspaceId, lesson.bookKey)
                ?.indexSha256
                .orEmpty()
            val record = DraftRecord(
                id = id,
                workspaceId = canonicalWorkspaceId,
                grade = lesson.grade,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                task = task,
                title = title,
                provider = providerLabel,
                model = model,
                createdAt = createdAt,
                content = text,
                status = status.id,
                version = maxVer + 1,
                sourcePages = lesson.pageRange,
                sourceHash = sourceHash,
                templateId = generation?.templateId.orEmpty(),
                templateVersion = generation?.templateVersion ?: 1,
                responseSchemaHash = generation?.responseSchemaHash.orEmpty(),
                requestFingerprint = generation?.requestFingerprint.orEmpty(),
                contentHash = generation?.contentHash?.takeIf { it.isNotBlank() } ?: sha256Full(text),
                sourcePdfHash = generation?.sourcePdfHash.orEmpty(),
                promptUsed = generation?.promptUsed.orEmpty(),
                responseSchemaJson = generation?.responseSchemaJson.orEmpty(),
                sourceIndexSha256 = sourceIndexSha256,
                targetLearnerId = scopedTargetLearnerId
            )
            dao.insertDraft(
                DraftEntity(
                    id = record.id,
                    workspaceId = record.workspaceId,
                    gradeKey = record.grade,
                    bookKey = record.bookKey,
                    unitKey = record.unitKey,
                    lessonKey = record.lessonKey,
                    task = record.task.id,
                    title = record.title,
                    provider = record.provider,
                    model = record.model,
                    createdAt = record.createdAt,
                    content = record.content,
                    status = record.status,
                    version = record.version,
                    sourcePages = record.sourcePages,
                    sourceHash = record.sourceHash,
                    templateId = record.templateId,
                    templateVersion = record.templateVersion,
                    responseSchemaHash = record.responseSchemaHash,
                    requestFingerprint = record.requestFingerprint,
                    contentHash = record.contentHash,
                    sourcePdfHash = record.sourcePdfHash,
                    promptUsed = record.promptUsed,
                    responseSchemaJson = record.responseSchemaJson,
                    sourceIndexSha256 = record.sourceIndexSha256,
                    targetLearnerId = record.targetLearnerId
                )
            )
            record
        }
        return draftPersistenceMutex.withLock {
            val database = roomDatabase
            if (database != null) database.withTransaction { persist() } else persist()
        }
    }

    suspend fun getDraft(draftId: String): DraftRecord? {
        return dao.getDraftById(draftId)?.toDraftRecord()
    }

    suspend fun saveDraft(draft: DraftRecord) {
        dao.insertDraft(
            DraftEntity(
                id = draft.id,
                workspaceId = draft.workspaceId,
                gradeKey = draft.grade,
                bookKey = draft.bookKey,
                unitKey = draft.unitKey,
                lessonKey = draft.lessonKey,
                task = draft.task.id,
                title = draft.title,
                provider = draft.provider,
                model = draft.model,
                createdAt = draft.createdAt,
                content = draft.content,
                status = draft.status,
                version = draft.version,
                templateId = draft.templateId,
                templateVersion = draft.templateVersion,
                responseSchemaHash = draft.responseSchemaHash,
                requestFingerprint = draft.requestFingerprint,
                contentHash = draft.contentHash,
                sourcePdfHash = draft.sourcePdfHash,
                promptUsed = draft.promptUsed,
                responseSchemaJson = draft.responseSchemaJson,
                sourceIndexSha256 = draft.sourceIndexSha256,
                targetLearnerId = draft.targetLearnerId
            )
        )
    }

    suspend fun importCloudLessonTextsIntoRoom(
        workspaceId: String,
        cloudItems: List<Pair<com.example.model.CloudLessonText, List<com.example.model.CloudLessonTextChunk>>>
    ): Int = withContext(Dispatchers.IO) {
        if (workspaceId.isBlank() || cloudItems.isEmpty()) return@withContext 0
        var imported = 0
        val nowIso = Instant.now().toString()
        for ((meta, cloudChunks) in cloudItems) {
            if (meta.workspaceId != workspaceId) continue
            val orderedChunks = cloudChunks.sortedBy { it.chunkIndex }
            val reassembled = orderedChunks.joinToString("\n\n") { it.content.trim() }.trim()
            if (reassembled.isBlank()) continue
            val existing = dao.getLessonTextSnapshot(
                workspaceId = workspaceId,
                legacyRootPath = workspaceId,
                bookKey = meta.bookKey,
                unitKey = meta.unitKey,
                lessonKey = meta.lessonKey
            )
            val remoteVersion = meta.version.toInt().coerceAtLeast(1)
            val remoteHash = meta.contentHash.ifBlank { sha256Full(reassembled) }
            if (existing != null && existing.version > remoteVersion) {
                if (existing.contentHash != remoteHash) {
                    dao.updateLessonTextSyncState(
                        workspaceId = existing.workspaceId,
                        bookKey = existing.bookKey,
                        unitKey = existing.unitKey,
                        lessonKey = existing.lessonKey,
                        syncStatus = LessonTextSyncStatus.CONFLICT.id,
                        syncError = "النسخة المحلية أحدث من السحابية؛ راجع التعارض قبل المزامنة.",
                        lastSyncedAt = existing.lastSyncedAt
                    )
                }
                continue
            }
            if (existing != null && existing.version == remoteVersion && existing.contentHash == remoteHash) {
                continue
            }
            val updatedIso = meta.updatedAt?.toDate()?.toInstant()?.toString() ?: nowIso
            val entity = LessonTextEntity(
                workspaceId = workspaceId,
                gradeKey = meta.gradeKey,
                bookKey = meta.bookKey,
                unitKey = meta.unitKey,
                lessonKey = meta.lessonKey,
                lessonTitle = meta.lessonTitle,
                content = reassembled,
                extractionMethod = meta.extractionMethod,
                sourcePages = meta.sourcePages,
                sourcePdfHash = meta.sourcePdfHash,
                sourceIndexSha256 = meta.sourceIndexSha256,
                contentHash = remoteHash,
                version = remoteVersion,
                updatedAt = updatedIso,
                extractionStatus = LessonTextExtractionStatus.fromId(meta.extractionStatus).id,
                missingPagesJson = meta.missingPagesJson.ifBlank { "[]" },
                warningsJson = meta.warningsJson.ifBlank { "[]" },
                sourceType = meta.sourceType.ifBlank { "WORKSPACE_IMAGES" },
                chunkCount = orderedChunks.size,
                syncStatus = LessonTextSyncStatus.SYNCED.id,
                syncError = "",
                lastSyncedAt = nowIso
            )
            val chunkEntities = orderedChunks.map { ch ->
                LessonTextChunkEntity(
                    workspaceId = workspaceId,
                    bookKey = meta.bookKey,
                    unitKey = meta.unitKey,
                    lessonKey = meta.lessonKey,
                    chunkIndex = ch.chunkIndex.toInt(),
                    heading = ch.heading,
                    content = ch.content,
                    contentHash = ch.contentHash.ifBlank { sha256Full(ch.content) },
                    updatedAt = updatedIso
                )
            }
            dao.replaceLessonTextWithChunks(entity, chunkEntities)
            imported++
        }
        imported
    }

    suspend fun importCloudSnapshotIntoRoom(
        workspaceId: String,
        drafts: List<com.example.model.CloudDraft>,
        progressList: List<com.example.model.LessonProgress>,
        defaultLearnerId: String = LearnerProfile.DEFAULT_USER_ID
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        if (workspaceId.isBlank()) return@withContext 0 to 0
        val database = roomDatabase
        suspend fun apply(): Pair<Int, Int> {
            val ws = dao.getWorkspaceByIdSnapshot(workspaceId)
            val wsBooks = dao.getBooksForWorkspaceSnapshot(workspaceId).map { it.bookKey }.toSet()
            val wsLessons = dao.getLessonsForWorkspaceSnapshot(workspaceId)
                .map { "${it.bookKey}|${it.unitKey}|${it.lessonKey}" }
                .toSet()
            var draftsImported = 0
            for (cloudDraft in drafts) {
                val matchesWorkspace = cloudDraft.workspaceId == workspaceId ||
                    (ws != null && cloudDraft.grade.equals(ws.gradeKey, ignoreCase = true) &&
                        (cloudDraft.bookKey in wsBooks || wsBooks.isEmpty()))
                if (!matchesWorkspace || cloudDraft.content.isBlank()) continue
                val localId = cloudDraft.id.ifBlank {
                    "cloud-${cloudDraft.bookKey}-${cloudDraft.unitKey}-${cloudDraft.lessonKey}-${cloudDraft.task}-v${cloudDraft.version}"
                }
                val existing = dao.getDraftById(localId)
                val cloudVersion = cloudDraft.version.toInt().coerceAtLeast(1)
                if (existing == null || cloudVersion > existing.version ||
                    existing.status != cloudDraft.status || existing.content != cloudDraft.content
                ) {
                    val createdIso = cloudDraft.createdAt?.toDate()?.toInstant()?.toString()
                        ?: existing?.createdAt
                        ?: Instant.now().toString()
                    dao.insertDraft(
                        DraftEntity(
                            id = localId,
                            workspaceId = workspaceId,
                            gradeKey = cloudDraft.grade.ifBlank { ws?.gradeKey.orEmpty() },
                            bookKey = cloudDraft.bookKey,
                            unitKey = cloudDraft.unitKey,
                            lessonKey = cloudDraft.lessonKey,
                            task = cloudDraft.taskTypeOrDefault().id,
                            title = cloudDraft.title.ifBlank { cloudDraft.lessonKey },
                            provider = cloudDraft.provider.ifBlank { "cloud" },
                            model = cloudDraft.model.ifBlank { "cloud" },
                            createdAt = createdIso,
                            content = cloudDraft.content,
                            status = cloudDraft.statusOrDefault().id,
                            version = cloudVersion,
                            sourcePages = existing?.sourcePages,
                            sourceHash = existing?.sourceHash.orEmpty(),
                            templateId = cloudDraft.templateId,
                            templateVersion = cloudDraft.templateVersion.toInt().coerceAtLeast(1),
                            responseSchemaHash = cloudDraft.responseSchemaHash,
                            requestFingerprint = cloudDraft.requestFingerprint,
                            contentHash = cloudDraft.contentHash.ifBlank { sha256Full(cloudDraft.content) },
                            sourcePdfHash = cloudDraft.sourcePdfHash,
                            promptUsed = cloudDraft.promptUsed,
                            responseSchemaJson = cloudDraft.responseSchemaJson,
                            sourceIndexSha256 = cloudDraft.sourceIndexSha256,
                            targetLearnerId = cloudDraft.targetLearnerId
                        )
                    )
                    draftsImported++
                }
            }
            var progressImported = 0
            for (cloudProg in progressList) {
                val lessonComposite = "${cloudProg.bookKey}|${cloudProg.unitKey}|${cloudProg.lessonKey}"
                val matchesWorkspace = cloudProg.workspaceId == workspaceId ||
                    (wsLessons.isNotEmpty() && lessonComposite in wsLessons)
                if (!matchesWorkspace) continue
                val targetLearnerId = cloudProg.learnerId.trim().ifBlank { defaultLearnerId }
                val existingList = dao.observeProgressForWorkspace(workspaceId, targetLearnerId).first()
                val existing = existingList.firstOrNull {
                    it.bookKey == cloudProg.bookKey &&
                        it.unitKey == cloudProg.unitKey &&
                        it.lessonKey == cloudProg.lessonKey
                }
                val mergedCompleted = (existing?.completed == true) || cloudProg.completed
                val mergedPoints = maxOf(existing?.pointsEarned ?: 0, cloudProg.xpEarned.toInt().coerceAtLeast(0))
                val cloudCompletedAt = cloudProg.updatedAt?.toDate()?.toInstant()?.toString()
                    ?: existing?.completedAt
                    ?: if (mergedCompleted) Instant.now().toString() else null
                if (existing == null || existing.completed != mergedCompleted || existing.pointsEarned != mergedPoints) {
                    dao.upsertLessonProgress(
                        LessonProgressEntity(
                            workspaceId = workspaceId,
                            bookKey = cloudProg.bookKey,
                            unitKey = cloudProg.unitKey,
                            lessonKey = cloudProg.lessonKey,
                            completed = mergedCompleted,
                            pointsEarned = mergedPoints,
                            completedAt = cloudCompletedAt,
                            userId = targetLearnerId
                        )
                    )
                    progressImported++
                }
            }
            return draftsImported to progressImported
        }
        return@withContext if (database != null) database.withTransaction { apply() } else apply()
    }

    suspend fun approveDraft(draftId: String, approvedBy: String = "local_teacher"): Int {
        val draft = dao.getDraftById(draftId) ?: return 0
        val task = TaskType.fromId(draft.task)
        DraftLifecyclePolicy.requireApprovable(task)
        if (draft.status == DraftStatus.APPROVED.id || draft.status == DraftStatus.PUBLISHED.id) return 0
        val lessonRef = dao.getLessonsForWorkspaceSnapshot(draft.workspaceId)
            .firstOrNull {
                it.bookKey == draft.bookKey &&
                    it.unitKey == draft.unitKey &&
                    it.lessonKey == draft.lessonKey
            }?.toModel(draft.workspaceId)
            ?: LessonRef(
                grade = draft.gradeKey,
                rootPath = draft.workspaceId,
                bookKey = draft.bookKey,
                bookTitle = draft.bookKey,
                subjectKey = draft.bookKey,
                unitKey = draft.unitKey,
                unitTitle = draft.unitKey,
                lessonKey = draft.lessonKey,
                title = draft.title,
                pageRange = draft.sourcePages,
                workspaceId = draft.workspaceId
            )
        if (task == TaskType.SOURCE_QUESTIONS) {
            val alreadyStored = dao.countQuestionsForDraft(draft.id)
            val imported = if (alreadyStored > 0) emptyList() else saveQuestionsFromDraftText(
                workspaceId = draft.workspaceId,
                lesson = lessonRef,
                rawText = draft.content,
                draftId = draft.id,
                templateId = draft.templateId,
                promptUsed = draft.promptUsed,
                responseSchemaJson = draft.responseSchemaJson,
                sourceIndexSha256 = draft.sourceIndexSha256,
                sourceType = QuestionSourceType.BOOK_EXTRACTED
            )
            if (alreadyStored == 0 && imported.isEmpty()) {
                throw IllegalArgumentException("لم يتم استيراد أسئلة كتاب صالحة؛ لم تعتمد المسودة.")
            }
            // Source rows remain individually unreviewed until a teacher verifies them.
            dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
            return maxOf(alreadyStored, imported.size)
        }
        if (task == TaskType.INTERACTIVE_LESSON) {
            val eligibleBookQuestionIds = dao.observeQuestionsForWorkspace(draft.workspaceId).first()
                .filter {
                    it.bookKey == draft.bookKey && it.unitKey == draft.unitKey && it.lessonKey == draft.lessonKey &&
                        it.reviewed && it.sourceType == QuestionSourceType.BOOK_EXTRACTED.id
                }
                .map { it.id }
                .toSet()
            val lessonContent = InteractiveLessonParser.parseStrictJson(draft.content, eligibleBookQuestionIds)
                ?: throw IllegalArgumentException("تعذر اعتماد الدرس التفاعلي: المخطط غير صالح أو يحتوي مراجع لأسئلة كتاب غير معتمدة.")
            dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
            return lessonContent.bookQuestionIds.size
        }
        if (task == TaskType.LESSON_TEXT) {
            val parsed = LessonTextExtractionParser.parseStructured(draft.content)
            require(parsed.isApprovedReady) {
                val reason = parsed.validationErrors.firstOrNull()
                    ?: "مخرج نص الدرس غير مطابق للمخطط القياسي أو فارغ."
                "تعذر اعتماد نص الدرس: $reason"
            }
            saveLessonText(
                workspaceId = draft.workspaceId,
                lesson = lessonRef,
                content = parsed.combinedText,
                extractionMethod = "ai_approved",
                sourcePdfHash = draft.sourcePdfHash,
                templateId = draft.templateId,
                promptUsed = draft.promptUsed,
                responseSchemaJson = draft.responseSchemaJson,
                extractionStatus = parsed.extractionStatus.id,
                missingPages = parsed.missingPages,
                warnings = parsed.warnings,
                sourceType = "WORKSPACE_IMAGES"
            )
            dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
            return 0
        }
        if (task == TaskType.OBJECTIVES) {
            require(approvedBy.isNotBlank()) { "يجب تحديد المعلم الذي يعتمد الأهداف." }
            val sourceLesson = dao.getLessonsForWorkspaceSnapshot(draft.workspaceId).firstOrNull {
                it.bookKey == draft.bookKey && it.unitKey == draft.unitKey && it.lessonKey == draft.lessonKey
            } ?: throw IllegalArgumentException("لا يمكن اعتماد أهداف لدرس غير موجود في فهرس مساحة العمل.")
            val payload = LearningMapParser.parseObjectives(draft.content)
            val existing = dao.getLearningObjectivesForLesson(
                draft.workspaceId, sourceLesson.bookKey, sourceLesson.unitKey, sourceLesson.lessonKey
            )
            val now = Instant.now().toString()
            val approvedObjectives = payload.map { item ->
                val key = LearningMapParser.normalizeKey(item.key)
                val id = "objective-" + UUID.nameUUIDFromBytes(
                    "${draft.workspaceId}|${draft.bookKey}|${draft.unitKey}|${draft.lessonKey}|$key".toByteArray()
                ).toString()
                val candidate = LearningObjectiveEntity(
                    id = id,
                    workspaceId = draft.workspaceId,
                    bookKey = draft.bookKey,
                    unitKey = draft.unitKey,
                    lessonKey = draft.lessonKey,
                    objectiveKey = key,
                    title = item.title.trim(),
                    description = item.description.trim(),
                    performanceIndicator = item.performanceIndicator.trim(),
                    cognitiveLevel = item.cognitiveLevel.trim(),
                    sourceEvidence = item.sourceEvidence.trim(),
                    priority = item.priority.uppercase(),
                    reviewStatus = "APPROVED",
                    createdAt = now,
                    approvedAt = now,
                    approvedBy = approvedBy
                )
                val previous = existing.firstOrNull { it.objectiveKey == key }
                LearningObjectiveApprovalPolicy.resolve(
                    existing = previous,
                    candidate = candidate,
                    approvedAt = now,
                    approvedBy = approvedBy
                )
            }
            val newObjectives = approvedObjectives.filter { candidate ->
                existing.none { it.id == candidate.id && it.reviewStatus == "APPROVED" }
            }
            dao.persistApprovedObjectives(draftId, newObjectives)
            return approvedObjectives.size
        }
        if (task == TaskType.CONCEPTS) {
            require(approvedBy.isNotBlank()) { "يجب تحديد المعلم الذي يعتمد المفاهيم." }
            val sourceLesson = dao.getLessonsForWorkspaceSnapshot(draft.workspaceId).firstOrNull {
                it.bookKey == draft.bookKey && it.unitKey == draft.unitKey && it.lessonKey == draft.lessonKey
            } ?: throw IllegalArgumentException("لا يمكن اعتماد مفاهيم لدرس غير موجود في فهرس مساحة العمل.")
            val objectives = dao.getLearningObjectivesForLesson(
                draft.workspaceId, sourceLesson.bookKey, sourceLesson.unitKey, sourceLesson.lessonKey
            ).filter { it.reviewStatus == "APPROVED" }
            require(objectives.isNotEmpty()) {
                "اعتمد أهداف الدرس أولاً قبل اعتماد المفاهيم وربطها بها."
            }
            val objectiveByKey = objectives.associateBy { it.objectiveKey }
            val payload = LearningMapParser.parseConcepts(draft.content)
            val now = Instant.now().toString()
            val concepts = mutableListOf<ConceptEntity>()
            val mappings = mutableListOf<ObjectiveConceptEntity>()
            payload.forEach { item ->
                val key = LearningMapParser.normalizeKey(item.key)
                val linkedKeys = item.objectiveKeys.map(LearningMapParser::normalizeKey).distinct()
                val linkedObjectives = linkedKeys.map { objectiveKey ->
                    objectiveByKey[objectiveKey]
                        ?: throw IllegalArgumentException("المفهوم «${item.title}» مرتبط بهدف غير معتمد أو غير موجود: $objectiveKey")
                }
                val existingConcept = dao.getConceptByWorkspaceKey(draft.workspaceId, key)
                val concept = if (existingConcept != null) {
                    require(
                        existingConcept.title == item.title.trim() &&
                        existingConcept.description == item.description.trim() &&
                        existingConcept.sourceEvidence == item.sourceEvidence.trim() &&
                        existingConcept.reviewStatus == "APPROVED"
                    ) {
                        "يوجد مفهوم معتمد بالمفتاح نفسه ومحتوى مختلف؛ لا تستبدل المفهوم المعتمد تلقائياً."
                    }
                    existingConcept
                } else {
                    ConceptEntity(
                        id = "concept-${draft.workspaceId}-$key",
                        workspaceId = draft.workspaceId,
                        conceptKey = key,
                        title = item.title.trim(),
                        description = item.description.trim(),
                        sourceEvidence = item.sourceEvidence.trim(),
                        reviewStatus = "APPROVED",
                        createdAt = now,
                        approvedAt = now,
                        approvedBy = approvedBy
                    )
                }
                concepts += concept
                linkedObjectives.forEach { objective ->
                    mappings += ObjectiveConceptEntity(
                        workspaceId = draft.workspaceId,
                        objectiveId = objective.id,
                        conceptId = concept.id,
                        approvedAt = now,
                        approvedBy = approvedBy
                    )
                }
            }
            dao.persistApprovedConceptMap(draftId, concepts.distinctBy { it.id }, mappings.distinctBy { it.objectiveId to it.conceptId })
            return concepts.distinctBy { it.id }.size
        }
        if (task != TaskType.QUESTIONS && task != TaskType.EDUCATIONAL_ACTIVITIES) {
            dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
            return 0
        }
        if (task == TaskType.EDUCATIONAL_ACTIVITIES) {
            val activity = InteractiveActivityParser.parseStrictJson(draft.content, lessonRef.title)
                ?: throw IllegalArgumentException("تعذر اعتماد النشاط: بنية النشاط التفاعلي غير صالحة.")
            buildAndPublishInteractiveBundle(
                workspaceId = draft.workspaceId,
                lesson = lessonRef,
                activity = activity,
                publishForStudents = false
            ) ?: throw IllegalStateException("تعذر إنشاء الحزمة التفاعلية؛ لم يتم اعتماد المسودة.")
            dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
            return activity.steps.size
        }
        val expectedBatch = QuestionResponseContract.expectedBatchFromPrompt(draft.promptUsed)
        val alreadyStoredForDraft = dao.countQuestionsForDraft(draft.id)
        val parsedDraftQuestions = runCatching {
            QuestionBankEngine.parseQuestionsFromText(draft.content, draft.workspaceId, lessonRef)
        }.getOrDefault(emptyList())
        val savedQuestions = if (alreadyStoredForDraft > 0) {
            emptyList()
        } else {
            saveQuestionsFromDraftText(
                workspaceId = draft.workspaceId,
                lesson = lessonRef,
                rawText = draft.content,
                draftId = draft.id,
                templateId = draft.templateId,
                promptUsed = draft.promptUsed,
                responseSchemaJson = draft.responseSchemaJson,
                sourceIndexSha256 = draft.sourceIndexSha256,
                expectedQuestionCount = expectedBatch?.count,
                expectedQuestionTypeIds = expectedBatch?.typeIds.orEmpty(),
                expectedQuestionDifficultyId = expectedBatch?.difficultyId
            )
        }
        if (alreadyStoredForDraft == 0 && savedQuestions.isEmpty()) {
            throw IllegalArgumentException("لم يتم استخراج أسئلة صالحة من المسودة؛ لم يتم اعتمادها أو تغيير حالتها.")
        }
        val approvedCount = dao.approveQuestionsForDraft(draft.id)
        dao.updateDraftStatus(draftId, DraftStatus.APPROVED.id)
        val approvedLessonConcepts = getLessonConceptsSnapshot(
            workspaceId = draft.workspaceId,
            lesson = lessonRef,
            approvedOnly = true
        )
        if (approvedLessonConcepts.isNotEmpty()) {
            val draftQuestions = dao.getQuestionsForDraft(draft.id)
            val parsedByFingerprint = parsedDraftQuestions.associateBy { it.fingerprint }
            val now = Instant.now().toString()
            val conceptMappings = draftQuestions.flatMapIndexed { index, entity ->
                val matchedParsed = parsedByFingerprint[entity.fingerprint]
                    ?: parsedDraftQuestions.getOrNull(index)?.takeIf {
                        it.prompt.trim() == entity.prompt.trim()
                    }
                val candidateKeys = buildList {
                    matchedParsed?.linkedConceptId?.takeIf { it.isNotBlank() }?.let(::add)
                    matchedParsed?.conceptKeys?.forEach { key ->
                        if (key.isNotBlank()) add(key)
                    }
                }.distinct()
                val resolvedConcepts = if (candidateKeys.isNotEmpty()) {
                    candidateKeys.mapNotNull { keyOrId ->
                        ConceptQuestionGroundingEngine.resolveApprovedConcept(
                            rawConceptId = keyOrId,
                            rawConceptTag = entity.conceptTag,
                            approvedConcepts = approvedLessonConcepts
                        )
                    }.distinctBy { it.id }
                } else {
                    listOfNotNull(
                        ConceptQuestionGroundingEngine.resolveApprovedConcept(
                            rawConceptId = "",
                            rawConceptTag = entity.conceptTag,
                            approvedConcepts = approvedLessonConcepts
                        )
                    )
                }
                resolvedConcepts.map { resolved ->
                    QuestionConceptEntity(
                        workspaceId = draft.workspaceId,
                        questionId = entity.id,
                        conceptId = resolved.id,
                        approvedAt = now,
                        approvedBy = approvedBy.ifBlank { "teacher" }
                    )
                }
            }
            if (conceptMappings.isNotEmpty()) {
                dao.insertQuestionConceptMappings(conceptMappings.distinctBy { it.questionId to it.conceptId })
            }
        }
        return maxOf(approvedCount, savedQuestions.size)
    }

    /**
     * Explicit publishing step separating APPROVED (internally reviewed) from PUBLISHED (live for students).
     */
    suspend fun publishDraft(draftId: String): Int {
        val initial = dao.getDraftById(draftId) ?: return 0
        DraftLifecyclePolicy.requirePublishable(TaskType.fromId(initial.task))
        if (initial.status == DraftStatus.PUBLISHED.id) return 0
        var syncedCount = 0
        if (initial.status == DraftStatus.DRAFT.id) {
            syncedCount = approveDraft(draftId)
        }
        val current = dao.getDraftById(draftId) ?: return syncedCount
        if (TaskType.fromId(current.task) == TaskType.EDUCATIONAL_ACTIVITIES) {
            val packages = dao.observePackagesForLesson(
                workspaceId = current.workspaceId,
                bookKey = current.bookKey,
                unitKey = current.unitKey,
                lessonKey = current.lessonKey
            ).first()
            val candidatePkg = packages.firstOrNull { pkgEntity ->
                val report = runCatching {
                    json.decodeFromString<InteractivePackageReport>(pkgEntity.reportJson)
                }.getOrNull()
                report?.hasBlockers != true
            }
            if (candidatePkg != null && !candidatePkg.publishedForStudents) {
                dao.publishPackageVersion(
                    workspaceId = candidatePkg.workspaceId,
                    bookKey = candidatePkg.bookKey,
                    unitKey = candidatePkg.unitKey,
                    lessonKey = candidatePkg.lessonKey,
                    packageId = candidatePkg.id
                )
            }
        }
        dao.updateDraftStatus(draftId, DraftStatus.PUBLISHED.id)
        return syncedCount
    }

    suspend fun buildAndPublishInteractiveBundle(
        workspaceId: String,
        lesson: LessonRef,
        activity: InteractiveActivityModel,
        publishForStudents: Boolean = true
    ): InteractivePackageRecord? {
        val ctx = appContext ?: return null
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val maxVer = dao.getMaxPackageVersion(
            workspaceId = canonicalWs,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )
        val nextVersion = maxVer + 1
        val staged = InteractiveBundleBuilder.materializePackage(
            context = ctx,
            importer = interactivePackageImporter,
            activity = activity,
            lesson = lesson,
            nextVersion = nextVersion
        )
        val id = "pkg-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"
        val createdAt = Instant.now().toString()
        val hasBlockers = staged.report.hasBlockers
        val shouldPublish = publishForStudents && !hasBlockers
        val record = InteractivePackageRecord(
            id = id,
            workspaceId = canonicalWs,
            gradeKey = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            kind = staged.kind,
            title = staged.title,
            rootDir = staged.rootDir,
            entryFile = staged.entryFile,
            sourcePages = lesson.pageRange,
            version = nextVersion,
            status = if (hasBlockers) "BLOCKED" else if (shouldPublish) "APPROVED" else "PREVIEW",
            publishedForStudents = shouldPublish,
            report = staged.report,
            createdAt = createdAt
        )
        dao.insertInteractivePackage(
            InteractivePackageEntity(
                id = record.id,
                workspaceId = record.workspaceId,
                gradeKey = record.gradeKey,
                bookKey = record.bookKey,
                unitKey = record.unitKey,
                lessonKey = record.lessonKey,
                kind = record.kind.id,
                title = record.title,
                rootDir = record.rootDir,
                entryFile = record.entryFile,
                sourcePages = record.sourcePages,
                version = record.version,
                status = record.status,
                publishedForStudents = record.publishedForStudents,
                reportJson = json.encodeToString(record.report),
                createdAt = record.createdAt
            )
        )
        if (shouldPublish) {
            dao.publishPackageVersion(
                workspaceId = canonicalWs,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                packageId = record.id
            )
        }
        return record
    }

    fun observeDraftsForLesson(workspaceId: String, lesson: LessonRef): Flow<List<DraftRecord>> {
        val canonicalWorkspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        return dao.observeDraftsForLesson(
            workspaceId = canonicalWorkspaceId,
            legacyRootPath = lesson.rootPath,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        ).map { list ->
            list.map { it.toDraftRecord() }
        }
    }

    fun observeDraftsForWorkspace(workspaceId: String, legacyRootPath: String): Flow<List<DraftRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return dao.observeDraftsForWorkspace(workspaceId, legacyRootPath).map { list ->
            list.map { it.toDraftRecord() }.sortedByDescending { it.createdAt }
        }
    }

    suspend fun deleteDraft(draftId: String) {
        dao.deleteDraftById(draftId)
    }

    fun observeLessonText(workspaceId: String, lesson: LessonRef): Flow<LessonTextRecord?> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return flowOf(null)
        return dao.observeLessonText(
            workspaceId = canonicalWs,
            legacyRootPath = lesson.rootPath,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        ).map { it?.toModel() }
    }

    fun observeLessonTextsForWorkspace(workspaceId: String, legacyRootPath: String = workspaceId): Flow<List<LessonTextRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return dao.observeLessonTextsForWorkspace(workspaceId, legacyRootPath).map { list ->
            list.map { it.toModel() }
        }
    }

    suspend fun getLessonTextSnapshot(workspaceId: String, lesson: LessonRef): LessonTextRecord? {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return null
        return dao.getLessonTextSnapshot(
            workspaceId = canonicalWs,
            legacyRootPath = lesson.rootPath,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )?.toModel()
    }

    /**
     * Reads the approved lesson text from Room. Workspace sidecar TXT/Markdown files
     * are not a content source in the image-only Workspace contract.
     */
    suspend fun readLessonSourceText(lesson: LessonRef): String? = withContext(Dispatchers.IO) {
        val workspaceId = lesson.workspaceId.ifBlank { lesson.rootPath }
        if (workspaceId.isBlank()) return@withContext null
        dao.getLessonTextSnapshot(
            workspaceId = workspaceId,
            legacyRootPath = lesson.rootPath,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )?.content?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun saveLessonText(
        workspaceId: String,
        lesson: LessonRef,
        content: String,
        extractionMethod: String = "manual",
        sourcePdfHash: String = "",
        templateId: String = "",
        promptUsed: String = "",
        responseSchemaJson: String = "",
        extractionStatus: String = LessonTextExtractionStatus.COMPLETE.id,
        missingPages: List<String> = emptyList(),
        warnings: List<String> = emptyList(),
        sourceType: String = if (extractionMethod == "manual") "MANUAL" else "WORKSPACE_IMAGES"
    ): LessonTextRecord {
        val cleanContent = content.trim()
        require(cleanContent.isNotBlank()) { "لا يوجد محتوى نصي صالح لحفظه للدرس." }
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        require(canonicalWs.isNotBlank()) { "معرّف مساحة العمل غير محدد لحفظ نص الدرس." }
        val existing = dao.getLessonTextSnapshot(
            workspaceId = canonicalWs,
            legacyRootPath = lesson.rootPath,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )
        val indexSha = dao.getWorkspaceIndexForBook(canonicalWs, lesson.bookKey)?.indexSha256.orEmpty()
        val nextVersion = (existing?.version ?: 0) + 1
        val now = Instant.now().toString()
        val chunks = LessonTextExtractionParser.splitIntoChunks(
            workspaceId = canonicalWs,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            content = cleanContent,
            updatedAt = now
        )
        val entity = LessonTextEntity(
            workspaceId = canonicalWs,
            gradeKey = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            content = cleanContent,
            extractionMethod = extractionMethod.ifBlank { "manual" },
            sourcePages = lesson.pageRange,
            sourcePdfHash = sourcePdfHash,
            sourceIndexSha256 = indexSha,
            templateId = templateId,
            promptUsed = promptUsed,
            responseSchemaJson = responseSchemaJson,
            contentHash = sha256Full(cleanContent),
            version = nextVersion,
            updatedAt = now,
            extractionStatus = LessonTextExtractionStatus.fromId(extractionStatus).id,
            missingPagesJson = json.encodeToString(missingPages.distinct()),
            warningsJson = json.encodeToString(warnings.distinct()),
            sourceType = sourceType.ifBlank { "WORKSPACE_IMAGES" },
            chunkCount = chunks.size,
            syncStatus = LessonTextSyncStatus.PENDING_UPLOAD.id,
            syncError = "",
            lastSyncedAt = existing?.lastSyncedAt.orEmpty()
        )
        val chunkEntities = chunks.map { c ->
            LessonTextChunkEntity(
                workspaceId = c.workspaceId,
                bookKey = c.bookKey,
                unitKey = c.unitKey,
                lessonKey = c.lessonKey,
                chunkIndex = c.chunkIndex,
                heading = c.heading,
                content = c.content,
                contentHash = c.contentHash,
                updatedAt = c.updatedAt
            )
        }
        dao.replaceLessonTextWithChunks(entity, chunkEntities)
        enqueueSyncOutbox(
            entityType = "lesson_text",
            entityId = lessonTextCompositeKey(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey),
            operation = "UPSERT",
            workspaceId = canonicalWs,
            payloadRef = "${lesson.bookKey}|${lesson.unitKey}|${lesson.lessonKey}"
        )
        return entity.toModel()
    }

    suspend fun getLessonTextChunksSnapshot(workspaceId: String, lesson: LessonRef): List<LessonTextChunkRecord> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return emptyList()
        return dao.getLessonTextChunksSnapshot(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey)
            .map {
                LessonTextChunkRecord(
                    workspaceId = it.workspaceId,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    chunkIndex = it.chunkIndex,
                    heading = it.heading,
                    content = it.content,
                    contentHash = it.contentHash,
                    updatedAt = it.updatedAt
                )
            }
    }

    suspend fun getReassembledLessonTextSnapshot(workspaceId: String, lesson: LessonRef): LessonTextRecord? {
        val record = getLessonTextSnapshot(workspaceId, lesson) ?: return null
        val chunks = getLessonTextChunksSnapshot(record.workspaceId, lesson)
        if (chunks.isEmpty()) return record
        val reassembled = LessonTextExtractionParser.reassembleChunks(chunks)
        return if (reassembled.isNotBlank()) record.copy(content = reassembled, chunkCount = chunks.size) else record
    }

    suspend fun deleteLessonText(workspaceId: String, lesson: LessonRef) {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return
        dao.deleteLessonTextAndChunks(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey)
        enqueueSyncOutbox(
            entityType = "lesson_text",
            entityId = lessonTextCompositeKey(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey),
            operation = "DELETE",
            workspaceId = canonicalWs,
            payloadRef = "${lesson.bookKey}|${lesson.unitKey}|${lesson.lessonKey}"
        )
    }

    suspend fun markLessonTextSyncState(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        status: LessonTextSyncStatus,
        error: String = "",
        syncedAt: String = if (status == LessonTextSyncStatus.SYNCED) Instant.now().toString() else ""
    ) {
        dao.updateLessonTextSyncState(
            workspaceId = workspaceId,
            bookKey = bookKey,
            unitKey = unitKey,
            lessonKey = lessonKey,
            syncStatus = status.id,
            syncError = error.take(500),
            lastSyncedAt = syncedAt
        )
    }

    fun observePendingSyncOutboxCount(): Flow<Int> = dao.observePendingSyncOutboxCount()

    suspend fun getPendingSyncOutboxItems(limit: Int = 50): List<SyncOutboxEntity> =
        dao.getPendingSyncOutboxItems(limit)

    suspend fun resolveOutboxItemCompleted(id: String) {
        dao.deleteSyncOutboxItem(id)
    }

    suspend fun markOutboxItemFailed(id: String, currentRetryCount: Int, errorMessage: String) {
        dao.updateSyncOutboxStatus(
            id = id,
            status = "FAILED",
            retryCount = currentRetryCount + 1,
            lastError = errorMessage.take(500),
            updatedAt = Instant.now().toString()
        )
    }

    private suspend fun enqueueSyncOutbox(
        entityType: String,
        entityId: String,
        operation: String,
        workspaceId: String,
        payloadRef: String
    ) {
        val now = Instant.now().toString()
        val id = "${entityType}_${sha256Full(entityId).take(24)}"
        dao.upsertSyncOutboxItem(
            SyncOutboxEntity(
                id = id,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                workspaceId = workspaceId,
                payloadRef = payloadRef,
                status = "PENDING",
                retryCount = 0,
                lastError = "",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun lessonTextCompositeKey(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): String = "$workspaceId|$bookKey|$unitKey|$lessonKey"

    fun extractLessonTextFromOutput(rawText: String): String =
        LessonTextExtractionParser.extractTextOrRaw(rawText)

    suspend fun importInteractivePackage(
        uri: Uri,
        workspaceId: String,
        lesson: LessonRef,
        sourcePages: String?
    ): InteractivePackageRecord {
        val canonicalWorkspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val maxVer = dao.getMaxPackageVersion(
            workspaceId = canonicalWorkspaceId,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )
        val nextVersion = maxVer + 1
        val staged = interactivePackageImporter.importFromUri(
            uri = uri,
            lesson = lesson,
            sourcePages = sourcePages,
            nextVersion = nextVersion
        )
        val id = "pkg-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"
        val createdAt = Instant.now().toString()
        val record = InteractivePackageRecord(
            id = id,
            workspaceId = canonicalWorkspaceId,
            gradeKey = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            kind = staged.kind,
            title = staged.title,
            rootDir = staged.rootDir,
            entryFile = staged.entryFile,
            sourcePages = sourcePages?.takeIf { it.isNotBlank() } ?: lesson.pageRange,
            version = nextVersion,
            status = if (staged.report.hasBlockers) "BLOCKED" else "PREVIEW",
            publishedForStudents = false,
            report = staged.report,
            createdAt = createdAt
        )
        dao.insertInteractivePackage(
            InteractivePackageEntity(
                id = record.id,
                workspaceId = record.workspaceId,
                gradeKey = record.gradeKey,
                bookKey = record.bookKey,
                unitKey = record.unitKey,
                lessonKey = record.lessonKey,
                kind = record.kind.id,
                title = record.title,
                rootDir = record.rootDir,
                entryFile = record.entryFile,
                sourcePages = record.sourcePages,
                version = record.version,
                status = record.status,
                publishedForStudents = record.publishedForStudents,
                reportJson = json.encodeToString(record.report),
                createdAt = record.createdAt
            )
        )
        return record
    }

    fun observePackagesForLesson(
        workspaceId: String,
        lesson: LessonRef
    ): Flow<List<InteractivePackageRecord>> {
        val canonicalWorkspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        return dao.observePackagesForLesson(
            workspaceId = canonicalWorkspaceId,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        ).map { list ->
            list.map { entity ->
                val report = runCatching {
                    json.decodeFromString<InteractivePackageReport>(entity.reportJson)
                }.getOrElse {
                    InteractivePackageReport(
                        kind = PackageKind.fromId(entity.kind),
                        fileName = entity.entryFile,
                        entryRelativePath = entity.entryFile,
                        totalFiles = 1,
                        totalBytes = 0L,
                        has3dAssets = false,
                        assetExtensions = emptyList(),
                        externalUrls = emptyList(),
                        missingReferencedAssets = emptyList(),
                        findings = emptyList(),
                        linkedLessonMatch = true
                    )
                }
                InteractivePackageRecord(
                    id = entity.id,
                    workspaceId = entity.workspaceId,
                    gradeKey = entity.gradeKey,
                    bookKey = entity.bookKey,
                    unitKey = entity.unitKey,
                    lessonKey = entity.lessonKey,
                    kind = PackageKind.fromId(entity.kind),
                    title = entity.title,
                    rootDir = entity.rootDir,
                    entryFile = entity.entryFile,
                    sourcePages = entity.sourcePages,
                    version = entity.version,
                    status = entity.status,
                    publishedForStudents = entity.publishedForStudents,
                    report = report,
                    createdAt = entity.createdAt
                )
            }
        }
    }

    fun observePackagesForWorkspace(workspaceId: String): Flow<List<InteractivePackageRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return dao.observePackagesForWorkspace(workspaceId).map { list ->
            list.map { entity ->
                val report = runCatching {
                    json.decodeFromString<InteractivePackageReport>(entity.reportJson)
                }.getOrElse {
                    InteractivePackageReport(
                        kind = PackageKind.fromId(entity.kind),
                        fileName = entity.entryFile,
                        entryRelativePath = entity.entryFile,
                        totalFiles = 1,
                        totalBytes = 0L,
                        has3dAssets = false,
                        assetExtensions = emptyList(),
                        externalUrls = emptyList(),
                        missingReferencedAssets = emptyList(),
                        findings = emptyList(),
                        linkedLessonMatch = true
                    )
                }
                InteractivePackageRecord(
                    id = entity.id,
                    workspaceId = entity.workspaceId,
                    gradeKey = entity.gradeKey,
                    bookKey = entity.bookKey,
                    unitKey = entity.unitKey,
                    lessonKey = entity.lessonKey,
                    kind = PackageKind.fromId(entity.kind),
                    title = entity.title,
                    rootDir = entity.rootDir,
                    entryFile = entity.entryFile,
                    sourcePages = entity.sourcePages,
                    version = entity.version,
                    status = entity.status,
                    publishedForStudents = entity.publishedForStudents,
                    report = report,
                    createdAt = entity.createdAt
                )
            }
        }
    }

    suspend fun publishInteractivePackage(pkg: InteractivePackageRecord) {
        require(!pkg.report.hasBlockers) { "لا يمكن نشر حزمة تحتوي مخالفات أمنية حرجة" }
        dao.publishPackageVersion(
            workspaceId = pkg.workspaceId,
            bookKey = pkg.bookKey,
            unitKey = pkg.unitKey,
            lessonKey = pkg.lessonKey,
            packageId = pkg.id
        )
    }

    suspend fun deleteInteractivePackage(pkg: InteractivePackageRecord) {
        dao.deletePackageById(pkg.id)
        runCatching { File(pkg.rootDir).deleteRecursively() }
    }

    fun observeDashboardSummary(
        workspace: ImportedWorkspace?,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ): Flow<DashboardSummary> {
        val safeUserId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        if (workspace == null) {
            return dao.observeStudyDays(safeUserId).map { studyDays ->
                val activityDates = MilestoneBadgeEngine.collectActivityDates(
                    studyDayStrings = studyDays.map { it.activityDate },
                    drafts = emptyList(),
                    packages = emptyList(),
                    progressRows = emptyList()
                )
                val streak = MilestoneBadgeEngine.computeStudyStreak(activityDates)
                val badges = MilestoneBadgeEngine.evaluateBadges(
                    totalLessons = 0,
                    completedLessons = 0,
                    overallCompletionPercent = 0,
                    draftsCount = 0,
                    approvedDraftsCount = 0,
                    packagesCount = 0,
                    publishedPackagesCount = 0,
                    bookProgress = emptyList(),
                    unitPaths = emptyList(),
                    streak = streak
                )
                DashboardSummary(
                    hasWorkspace = false,
                    currentStreakDays = streak.currentStreakDays,
                    longestStreakDays = streak.longestStreakDays,
                    unlockedBadgesCount = badges.count { it.unlocked },
                    badges = badges
                )
            }
        }
        return combine(
            dao.observeDraftsForWorkspace(workspace.workspaceId, workspace.rootPath),
            dao.observePackagesForWorkspace(workspace.workspaceId),
            dao.observeProgressForWorkspace(workspace.workspaceId, safeUserId),
            dao.observeStudyDays(safeUserId),
            combine(
                dao.observeAssessmentAttempts(workspace.workspaceId, safeUserId),
                dao.observeQuestionsForWorkspace(workspace.workspaceId),
                dao.observeQuestionAttemptsForWorkspaceAndUser(workspace.workspaceId, safeUserId)
            ) { aAttempts, qEntities, qAttempts ->
                Triple(aAttempts, qEntities, qAttempts)
            }
        ) { drafts, packages, progressRows, studyDays, extras ->
            val (aAttempts, qEntities, qAttempts) = extras
            computeDashboardSummary(
                workspace = workspace,
                drafts = drafts,
                packages = packages,
                progressRows = progressRows,
                studyDayStrings = studyDays.map { it.activityDate },
                assessmentAttempts = aAttempts,
                questions = qEntities.map { it.toModel() },
                questionAttempts = qAttempts.map { it.toModel() }
            )
        }
    }

    suspend fun toggleLessonCompleted(
        workspaceId: String,
        lesson: LessonRef,
        currentlyCompleted: Boolean,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ) {
        val nextCompleted = !currentlyCompleted
        val canonicalWorkspaceId = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        dao.upsertLessonProgress(
            LessonProgressEntity(
                workspaceId = canonicalWorkspaceId,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                completed = nextCompleted,
                pointsEarned = if (nextCompleted) POINTS_LESSON_COMPLETED else 0,
                completedAt = if (nextCompleted) Instant.now().toString() else null,
                userId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
            )
        )
        if (nextCompleted) {
            recordStudyActivity(userId = userId)
        }
    }

    fun observeQuestionAttempts(
        workspaceId: String,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ): Flow<List<QuestionAttemptRecord>> {
        return questionBankService.observeUserAttempts(workspaceId, userId)
    }

    fun observePendingQuestionResponses(workspaceId: String): Flow<List<QuestionResponseReviewRecord>> =
        questionGradingService.observePendingResponses(workspaceId)

    fun observeUserQuestionResponses(workspaceId: String, userId: String): Flow<List<QuestionResponseEntity>> =
        questionGradingService.observeUserResponses(workspaceId, userId)

    fun observePublishedQuestionFeedback(workspaceId: String, userId: String): Flow<List<StudentQuestionFeedbackRecord>> =
        questionGradingService.observePublishedFeedback(workspaceId, userId)

    fun observeConceptsForWorkspace(workspaceId: String): Flow<List<com.example.data.local.ConceptEntity>> =
        if (workspaceId.isBlank()) flowOf(emptyList()) else dao.observeConcepts(workspaceId)

    fun observeConceptsForLesson(workspaceId: String, lesson: LessonRef): Flow<List<LessonConceptOption>> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return flowOf(emptyList())
        return dao.observeConceptsForLesson(
            workspaceId = canonicalWs,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        ).map { list ->
            list.map { with(ConceptQuestionGroundingEngine) { it.toOption() } }
        }
    }

    suspend fun getLessonConceptsSnapshot(
        workspaceId: String,
        lesson: LessonRef,
        approvedOnly: Boolean = false
    ): List<LessonConceptOption> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return emptyList()
        return dao.getConceptsForLesson(
            workspaceId = canonicalWs,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        )
            .filter { !approvedOnly || it.reviewStatus == "APPROVED" }
            .map { with(ConceptQuestionGroundingEngine) { it.toOption() } }
    }

    fun observeConceptEvidence(workspaceId: String, userId: String): Flow<CanonicalConceptMasteryEvidence> =
        questionGradingService.observeConceptEvidence(workspaceId, userId)

    suspend fun finalizeQuestionResponseGrade(
        responseId: String, awardedPoints: Double, feedback: String, teacherId: String,
        overrideReason: String = "", acceptAiSuggestion: Boolean = false
    ) = questionGradingService.finalizeGrade(
        responseId, awardedPoints, feedback, teacherId, overrideReason, acceptAiSuggestion
    )

    suspend fun rejectAiQuestionGradeSuggestion(responseId: String) =
        questionGradingService.rejectAiSuggestion(responseId)

    suspend fun requestAiQuestionGrade(
        responseId: String, providers: List<ProviderConfig>, selectedProvider: ProviderType,
        modelId: String, profileId: String, knownPersonNames: Collection<String> = emptyList()
    ): AiGradeSuggestion = questionGradingService.requestAiSuggestion(
        responseId, providers, selectedProvider, modelId, profileId, knownPersonNames
    )

    suspend fun createConceptDraft(
        workspaceId: String, conceptKey: String, title: String, description: String,
        sourceEvidence: String, createdBy: String
    ): String = questionGradingService.createConceptDraft(
        workspaceId, conceptKey, title, description, sourceEvidence, createdBy
    )

    suspend fun approveConcept(conceptId: String, teacherId: String) =
        questionGradingService.approveConcept(conceptId, teacherId)

    suspend fun updateConcept(
        conceptId: String,
        title: String,
        description: String,
        sourceEvidence: String
    ) = questionGradingService.updateConcept(conceptId, title, description, sourceEvidence)

    suspend fun deleteConcept(conceptId: String) =
        questionGradingService.deleteConcept(conceptId)

    fun observeLearningObjectivesForWorkspace(workspaceId: String): Flow<List<com.example.data.local.LearningObjectiveEntity>> =
        if (workspaceId.isBlank()) flowOf(emptyList()) else dao.observeLearningObjectivesForWorkspace(workspaceId)

    suspend fun getLessonObjectivesSnapshot(
        workspaceId: String,
        lesson: LessonRef,
        approvedOnly: Boolean = true
    ): List<com.example.data.local.LearningObjectiveEntity> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return emptyList()
        return dao.observeLearningObjectivesForLesson(
            workspaceId = canonicalWs,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey
        ).first().let { list ->
            if (approvedOnly) list.filter { it.reviewStatus == "APPROVED" } else list
        }
    }

    suspend fun createLearningObjective(
        workspaceId: String,
        lesson: LessonRef,
        objectiveKey: String,
        title: String,
        description: String,
        performanceIndicator: String,
        cognitiveLevel: String,
        sourceEvidence: String,
        priority: String,
        createdBy: String
    ): String {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        require(canonicalWs.isNotBlank() && title.isNotBlank()) { "بيانات الهدف التعليمي غير مكتملة." }
        val normalizedKey = LearningMapParser.normalizeKey(objectiveKey.ifBlank { title })
        val id = "objective-" + UUID.nameUUIDFromBytes(
            "$canonicalWs|${lesson.bookKey}|${lesson.unitKey}|${lesson.lessonKey}|$normalizedKey".toByteArray()
        ).toString()
        require(dao.getLearningObjective(id) == null) { "يوجد هدف تعليمي بنفس المفتاح لهذا الدرس بالفعل." }
        val now = Instant.now().toString()
        val safeActor = createdBy.ifBlank { "teacher_local" }
        dao.upsertLearningObjective(
            LearningObjectiveEntity(
                id = id,
                workspaceId = canonicalWs,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                objectiveKey = normalizedKey,
                title = title.trim(),
                description = description.trim(),
                performanceIndicator = performanceIndicator.trim(),
                cognitiveLevel = com.example.model.BloomLevel.normalizeOrDefault(cognitiveLevel),
                sourceEvidence = sourceEvidence.trim().ifBlank { lesson.title },
                priority = com.example.model.ObjectivePriority.normalize(priority),
                reviewStatus = "APPROVED",
                createdAt = now,
                approvedAt = now,
                approvedBy = safeActor
            )
        )
        return id
    }

    suspend fun updateLearningObjective(
        objectiveId: String,
        title: String,
        description: String,
        performanceIndicator: String,
        cognitiveLevel: String,
        sourceEvidence: String,
        priority: String
    ) {
        require(objectiveId.isNotBlank() && title.isNotBlank()) { "يجب إدخال عنوان الهدف التعليمي." }
        dao.getLearningObjective(objectiveId) ?: error("الهدف التعليمي غير موجود.")
        check(
            dao.updateLearningObjective(
                objectiveId = objectiveId,
                title = title.trim(),
                description = description.trim(),
                performanceIndicator = performanceIndicator.trim(),
                cognitiveLevel = com.example.model.BloomLevel.normalizeOrDefault(cognitiveLevel),
                sourceEvidence = sourceEvidence.trim(),
                priority = com.example.model.ObjectivePriority.normalize(priority)
            ) == 1
        ) {
            "تعذر تحديث الهدف التعليمي."
        }
    }

    suspend fun deleteLearningObjective(objectiveId: String) {
        if (objectiveId.isBlank()) return
        dao.deleteLearningObjectiveGraph(objectiveId)
    }

    fun observeQuestionConceptMappingsForWorkspace(workspaceId: String): Flow<List<QuestionConceptEntity>> =
        if (workspaceId.isBlank()) flowOf(emptyList()) else dao.observeQuestionConceptMappingsForWorkspace(workspaceId)

    suspend fun mapQuestionToApprovedConcepts(
        workspaceId: String, questionId: String, conceptIds: List<String>, teacherId: String
    ) = questionGradingService.mapQuestionToApprovedConcepts(workspaceId, questionId, conceptIds, teacherId)

    suspend fun syncApprovedConceptQuestionMappings(
        workspaceId: String,
        conceptId: String,
        questionIds: List<String>,
        teacherId: String
    ) = questionGradingService.syncApprovedConceptQuestionMappings(workspaceId, conceptId, questionIds, teacherId)

    suspend fun recordLessonQuizAttempt(
        workspaceId: String,
        lesson: LessonRef,
        questions: List<QuestionItem>,
        selectedAnswers: Map<String, String>,
        sourceMode: String = "lesson_quiz",
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ): LessonQuizCompletionResult {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val safeUserId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        require(questions.isNotEmpty()) {
            "يجب اختيار سؤال واحد على الأقل ضمن اختبار اجتياز الدرس قبل التسليم."
        }
        val invalidQuestion = questions.firstOrNull {
            !it.includedInLessonPassQuiz || !LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(it, lesson)
        }
        require(invalidQuestion == null) {
            invalidQuestion?.let { item ->
                if (!item.includedInLessonPassQuiz) {
                    "السؤال (${item.id}) غير مضاف إلى اختبار اجتياز الدرس."
                } else {
                    LessonQuizSourcePolicy.lessonPassQuizIneligibilityReasonAr(item, lesson)
                        ?: "السؤال (${item.id}) غير مؤهل لاختبار اجتياز الدرس."
                }
            } ?: "يحتوي اختبار اجتياز الدرس على سؤال غير مؤهل."
        }
        val recorded = questionGradingService.recordResponses(
            workspaceId = canonicalWs,
            userId = safeUserId,
            questions = questions,
            answers = selectedAnswers,
            sourceMode = sourceMode
        )
        val scorePercent = if (recorded.maxPoints > 0.0) {
            QuestionGradingEngine.scorePercent(recorded.awardedPoints, recorded.maxPoints)
        } else 0
        val passThreshold = _lessonQuizPassPercent.value
        val passed = recorded.pendingReviewCount == 0 &&
            questions.isNotEmpty() && scorePercent >= passThreshold
        val now = Instant.now().toString()
        val existingProgress = dao.observeProgressForWorkspace(canonicalWs, safeUserId).first()
            .firstOrNull {
                it.bookKey == lesson.bookKey && it.unitKey == lesson.unitKey && it.lessonKey == lesson.lessonKey
            }
        val bonusXp = if (recorded.pendingReviewCount > 0) 0 else recorded.fullyCorrectCount * 5
        if (recorded.pendingReviewCount == 0) {
            if (passed && existingProgress?.completed != true) {
                dao.upsertLessonProgress(
                    LessonProgressEntity(
                        workspaceId = canonicalWs, bookKey = lesson.bookKey, unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey, completed = true,
                        pointsEarned = POINTS_LESSON_COMPLETED + bonusXp,
                        completedAt = now, userId = safeUserId
                    )
                )
            } else if (existingProgress != null) {
                dao.upsertLessonProgress(existingProgress.copy(pointsEarned = existingProgress.pointsEarned + bonusXp))
            } else if (bonusXp > 0) {
                dao.upsertLessonProgress(
                    LessonProgressEntity(
                        workspaceId = canonicalWs, bookKey = lesson.bookKey, unitKey = lesson.unitKey,
                        lessonKey = lesson.lessonKey, completed = false, pointsEarned = bonusXp,
                        completedAt = null, userId = safeUserId
                    )
                )
            }
        }
        if (questions.isNotEmpty()) recordStudyActivity(userId = safeUserId)
        val allAttempts = questionBankService.observeUserAttempts(canonicalWs, safeUserId).first()
        val conceptSummaries = ConceptMasteryEngine.computeConceptSummaries(questions, allAttempts)
        return LessonQuizCompletionResult(
            lessonKey = lesson.lessonKey, bookKey = lesson.bookKey, unitKey = lesson.unitKey,
            correctCount = recorded.fullyCorrectCount, totalQuestions = questions.size,
            scorePercent = scorePercent, passed = passed,
            lessonMarkedCompleted = existingProgress?.completed == true || passed,
            earnedXp = bonusXp + if (passed && existingProgress?.completed != true) POINTS_LESSON_COMPLETED else 0,
            weakConcepts = conceptSummaries.filter { it.status == MasteryStatus.NEEDS_REINFORCEMENT },
            masteredConcepts = conceptSummaries.filter { it.status == MasteryStatus.MASTERED },
            pendingReviewCount = recorded.pendingReviewCount
        )
    }

    suspend fun recordStandaloneQuestionAttempts(
        workspaceId: String,
        questions: List<QuestionItem>,
        selectedAnswers: Map<String, String>,
        sourceMode: String,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ) {
        val recorded = questionGradingService.recordResponses(
            workspaceId = workspaceId,
            userId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID },
            questions = questions,
            answers = selectedAnswers,
            sourceMode = sourceMode
        )
        val activityRecordedByParent = sourceMode.equals("timed_assessment", ignoreCase = true) ||
            sourceMode.equals("bank_quiz", ignoreCase = true)
        if (questions.isNotEmpty() && !activityRecordedByParent) {
            recordStudyActivity(userId = userId)
        }
    }

    suspend fun recordInteractiveCheckpointAttempt(
        workspaceId: String,
        userId: String = LearnerProfile.DEFAULT_USER_ID,
        lesson: LessonRef,
        prompt: String,
        conceptTag: String,
        selectedAnswer: String,
        correctAnswer: String,
        isCorrect: Boolean,
        options: List<String> = emptyList(),
        sourceMode: String = "interactive_html"
    ) {
        val recorded = questionBankService.recordInteractiveCheckpointResultForUser(
            workspaceId = workspaceId,
            userId = userId,
            lesson = lesson,
            prompt = prompt,
            conceptTag = conceptTag,
            selectedAnswer = selectedAnswer,
            correctAnswer = correctAnswer,
            isCorrect = isCorrect,
            options = options,
            sourceMode = sourceMode
        )
        if (recorded != null) {
            recordStudyActivity(userId = userId)
        }
    }

    suspend fun recordStudyActivity(
        date: LocalDate = LocalDate.now(),
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ) {
        val safeUserId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        val dateIso = date.toString()
        val existing = dao.getStudyDay(dateIso, safeUserId)
        dao.upsertStudyDay(
            StudyDayEntity(
                activityDate = dateIso,
                actionsCount = (existing?.actionsCount ?: 0) + 1,
                lastUpdatedAt = Instant.now().toString(),
                userId = safeUserId
            )
        )
    }

    fun computeDashboardSummary(
        workspace: ImportedWorkspace,
        drafts: List<DraftEntity>,
        packages: List<InteractivePackageEntity>,
        progressRows: List<LessonProgressEntity>,
        studyDayStrings: List<String> = emptyList(),
        today: LocalDate = LocalDate.now(),
        assessmentAttempts: List<AssessmentAttemptEntity> = emptyList(),
        questions: List<QuestionItem> = emptyList(),
        questionAttempts: List<QuestionAttemptRecord> = emptyList()
    ): DashboardSummary {
        val draftsByLesson = drafts.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val pkgsByLesson = packages.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val progressByLesson = progressRows.associateBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val masteryQuestions = questions.filter { it.reviewed }
        val officialQuestions = masteryQuestions.filter { !it.id.startsWith("q-int-") }
        val questionsByLesson = officialQuestions.groupBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        val attemptsByQuestionId = questionAttempts.groupBy { it.questionId }

        val nodes = workspace.lessons.map { lesson ->
            val key = Triple(lesson.bookKey, lesson.unitKey, lesson.lessonKey)
            val lDrafts = draftsByLesson[key].orEmpty()
            val lPkgs = pkgsByLesson[key].orEmpty()
            val lQuestions = questionsByLesson[key].orEmpty()
            val prog = progressByLesson[key]

            val lessonAttemptCount = lQuestions.sumOf { q -> attemptsByQuestionId[q.id]?.size ?: 0 }
            // Only PUBLISHED drafts count as ready/visible for students; APPROVED alone remains admin-only.
            val publishedDraftsCount = lDrafts.count { it.status == DraftStatus.PUBLISHED.id }
            val publishedPkgsCount = lPkgs.count { it.publishedForStudents }
            val isCompleted = prog?.completed == true

            val status = when {
                isCompleted -> LearningNodeStatus.COMPLETED
                publishedDraftsCount > 0 || publishedPkgsCount > 0 || lQuestions.isNotEmpty() -> LearningNodeStatus.READY
                lDrafts.isNotEmpty() || lPkgs.isNotEmpty() || lessonAttemptCount > 0 -> LearningNodeStatus.IN_PROGRESS
                else -> LearningNodeStatus.NOT_STARTED
            }

            // Learner-facing points are awarded only for content explicitly published to students.
            val draftPoints = if (publishedDraftsCount > 0) POINTS_APPROVED_DRAFT else 0
            val pkgPoints = if (publishedPkgsCount > 0) POINTS_PUBLISHED_PACKAGE else 0
            val completionPoints = if (isCompleted) POINTS_LESSON_COMPLETED else 0
            val lessonPoints = draftPoints + pkgPoints + completionPoints

            val passQuizQuestions = LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions(lQuestions, lesson)
            LearningLessonNode(
                lesson = lesson,
                status = status,
                isCompleted = isCompleted,
                draftsCount = lDrafts.size,
                approvedDraftsCount = publishedDraftsCount,
                packagesCount = lPkgs.size,
                publishedPackagesCount = publishedPkgsCount,
                pointsEarned = lessonPoints,
                maxPossiblePoints = POINTS_MAX_PER_LESSON,
                questionsCount = lQuestions.size,
                quizAttemptedCount = lessonAttemptCount,
                quizPassed = isCompleted,
                hasGeneratedMaterials = publishedDraftsCount > 0 || publishedPkgsCount > 0 || lQuestions.isNotEmpty(),
                passQuizQuestionsCount = passQuizQuestions.size
            )
        }

        val totalLessons = nodes.size
        val completedLessons = nodes.count { it.isCompleted }
        val preparedLessons = nodes.count {
            it.status == LearningNodeStatus.COMPLETED || it.status == LearningNodeStatus.READY
        }
        val approvedItemsCount = drafts.count { it.status == DraftStatus.PUBLISHED.id } +
            packages.count { it.publishedForStudents }

        val overallCompletionPercent = if (totalLessons == 0) 0 else ((completedLessons * 100f) / totalLessons).toInt()
        val preparationPercent = if (totalLessons == 0) 0 else ((preparedLessons * 100f) / totalLessons).toInt()

        val nodesByBook = nodes.groupBy { it.lesson.bookKey }
        val bookProgress = workspace.books.map { book ->
            val bNodes = nodesByBook[book.bookKey].orEmpty()
            val bTotal = bNodes.size.coerceAtLeast(book.lessonsCount)
            val bCompleted = bNodes.count { it.isCompleted }
            val bPrepared = bNodes.count {
                it.status == LearningNodeStatus.COMPLETED || it.status == LearningNodeStatus.READY
            }
            BookProgressSummary(
                book = book,
                completedLessons = bCompleted,
                preparedLessons = bPrepared,
                totalLessons = bTotal,
                completionPercent = if (bTotal == 0) 0 else ((bCompleted * 100f) / bTotal).toInt(),
                preparationPercent = if (bTotal == 0) 0 else ((bPrepared * 100f) / bTotal).toInt(),
                earnedPoints = bNodes.sumOf { it.pointsEarned }
            )
        }

        val bookByKey = workspace.books.associateBy { it.bookKey }
        val unitMetaByKey = workspace.units.associateBy { it.bookKey to it.unitKey }
        val bookOrderByKey = workspace.books.mapIndexed { index, book -> book.bookKey to index }.toMap()

        val unitPaths = nodes
            .groupBy { Triple(it.lesson.bookKey, it.lesson.unitKey, it.lesson.unitTitle) }
            .map { (key, uNodes) ->
                val sortedNodes = uNodes.sortedWith(
                    compareBy<LearningLessonNode> { it.lesson.sortOrder }.thenBy { it.lesson.lessonKey }
                )
                val unitMeta = unitMetaByKey[key.first to key.second]
                val book = bookByKey[key.first]
                val firstLesson = sortedNodes.firstOrNull()?.lesson
                val uCompleted = sortedNodes.count { it.isCompleted }
                val uTotal = sortedNodes.size
                val uInProgress = sortedNodes.count { !it.isCompleted && it.quizAttemptedCount > 0 }
                val uQuestions = sortedNodes.sumOf { it.questionsCount }
                val uGenerated = sortedNodes.sumOf {
                    it.approvedDraftsCount + it.publishedPackagesCount + it.questionsCount
                }
                val uStatus = when {
                    uTotal > 0 && uCompleted == uTotal -> UnitCompletionStatus.COMPLETED
                    uCompleted > 0 || uInProgress > 0 -> UnitCompletionStatus.IN_PROGRESS
                    else -> UnitCompletionStatus.NOT_STARTED
                }
                LearningUnitPath(
                    unitKey = "${key.first}_${key.second}",
                    unitTitle = unitMeta?.title?.takeIf { it.isNotBlank() } ?: key.third,
                    bookTitle = book?.title ?: firstLesson?.bookTitle.orEmpty(),
                    completedCount = uCompleted,
                    totalCount = uTotal,
                    completionPercent = if (uTotal == 0) 0 else ((uCompleted * 100f) / uTotal).toInt(),
                    nodes = sortedNodes,
                    status = uStatus,
                    questionsCount = uQuestions,
                    generatedContentCount = uGenerated,
                    inProgressCount = uInProgress,
                    bookKey = key.first,
                    subjectKey = book?.subjectKey ?: firstLesson?.subjectKey.orEmpty(),
                    componentKey = book?.componentKey ?: firstLesson?.componentKey,
                    partKey = unitMeta?.partKey ?: firstLesson?.partKey ?: book?.partKey,
                    sortOrder = unitMeta?.sortOrder ?: Int.MAX_VALUE
                )
            }
            .sortedWith(
                compareBy<LearningUnitPath> { bookOrderByKey[it.bookKey] ?: Int.MAX_VALUE }
                    .thenBy { it.sortOrder }
                    .thenBy { it.unitKey }
            )

        val activityDates = MilestoneBadgeEngine.collectActivityDates(
            studyDayStrings = studyDayStrings,
            drafts = drafts,
            packages = packages,
            progressRows = progressRows
        )
        val streak = MilestoneBadgeEngine.computeStudyStreak(
            activityDates = activityDates,
            today = today
        )
        val publishedDraftsCount = drafts.count { it.status == DraftStatus.PUBLISHED.id }
        val publishedPackagesCount = packages.count { it.publishedForStudents }
        val badges = MilestoneBadgeEngine.evaluateBadges(
            totalLessons = totalLessons,
            completedLessons = completedLessons,
            overallCompletionPercent = overallCompletionPercent,
            draftsCount = drafts.size,
            approvedDraftsCount = publishedDraftsCount,
            packagesCount = packages.size,
            publishedPackagesCount = publishedPackagesCount,
            bookProgress = bookProgress,
            unitPaths = unitPaths,
            streak = streak
        )

        val bookTitleByKey = workspace.books.associate { it.bookKey to it.title }
        val conceptSummaries = ConceptMasteryEngine.computeConceptSummaries(
            questions = masteryQuestions,
            attempts = questionAttempts,
            bookTitleByKey = bookTitleByKey
        )
        val weakConcepts = conceptSummaries.filter { it.status == MasteryStatus.NEEDS_REINFORCEMENT }
        val masteredConceptsCount = conceptSummaries.count { it.status == MasteryStatus.MASTERED }

        val lessonPointsSum = nodes.sumOf { node ->
            val bonus = progressByLesson[Triple(node.lesson.bookKey, node.lesson.unitKey, node.lesson.lessonKey)]
                ?.pointsEarned
                ?.let { saved ->
                    if (node.isCompleted) (saved - POINTS_LESSON_COMPLETED).coerceAtLeast(0) else saved.coerceAtLeast(0)
                } ?: 0
            node.pointsEarned + bonus
        }
        val assessmentXpSum = assessmentAttempts.sumOf { it.earnedXp.coerceAtLeast(0) }
        val badgeBonusSum = badges.filter { it.unlocked }.sumOf { it.pointsBonus }
        val totalPoints = lessonPointsSum + badgeBonusSum + assessmentXpSum
        val levelStats = com.example.domain.progress.LearningProgressCalculator.resolveLevelStats(totalPoints)
        val level = levelStats.level
        val pointsPerLevel = levelStats.pointsPerLevel
        val pointsIntoLevel = levelStats.pointsIntoLevel
        val levelTitle = levelStats.levelTitle

        val weakConceptKeys = weakConcepts.map { it.conceptTag.trim().lowercase() }.toSet()
        val weakCompoundLessonKeys = weakConcepts.mapNotNull { c ->
            val lKey = c.lessonKey?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bKey = c.bookKey?.takeIf { it.isNotBlank() }
            val uKey = c.unitKey?.takeIf { it.isNotBlank() }
            Triple(bKey, uKey, lKey)
        }.toSet()
        val completedSequenceKeys = nodes.filter { it.isCompleted }
            .map { LessonSequenceGate.key(it.lesson) }
            .toSet()
        val unlockedIncompleteNodes = nodes.filter { node ->
            if (node.isCompleted) return@filter false
            val bookLessons = nodesByBook[node.lesson.bookKey].orEmpty().map { it.lesson }
            LessonSequenceGate.isUnlocked(node.lesson, bookLessons, completedSequenceKeys)
        }
        val nextRecommended = unlockedIncompleteNodes.firstOrNull { node ->
            val exactTriple = Triple(node.lesson.bookKey, node.lesson.unitKey, node.lesson.lessonKey)
            val unitFallbackTriple = Triple(node.lesson.bookKey, null, node.lesson.lessonKey)
            val legacyLessonOnlyTriple = Triple(null, null, node.lesson.lessonKey)
            node.quizAttemptedCount > 0 ||
                exactTriple in weakCompoundLessonKeys ||
                unitFallbackTriple in weakCompoundLessonKeys ||
                legacyLessonOnlyTriple in weakCompoundLessonKeys ||
                node.lesson.title.trim().lowercase() in weakConceptKeys
        }?.lesson
            ?: unlockedIncompleteNodes.firstOrNull { it.hasGeneratedMaterials }?.lesson
            ?: unlockedIncompleteNodes.firstOrNull()?.lesson
            ?: nodes.firstOrNull { !it.isCompleted }?.lesson
            ?: nodes.firstOrNull()?.lesson

        return DashboardSummary(
            hasWorkspace = true,
            gradeKey = workspace.gradeKey,
            workspaceTitle = workspace.title,
            totalLessons = totalLessons,
            completedLessons = completedLessons,
            preparedLessons = preparedLessons,
            approvedItemsCount = approvedItemsCount,
            overallCompletionPercent = overallCompletionPercent,
            preparationPercent = preparationPercent,
            totalPoints = totalPoints,
            level = level,
            levelTitle = levelTitle,
            pointsIntoLevel = pointsIntoLevel,
            pointsPerLevel = pointsPerLevel,
            currentStreakDays = streak.currentStreakDays,
            longestStreakDays = streak.longestStreakDays,
            unlockedBadgesCount = badges.count { it.unlocked },
            bookProgress = bookProgress,
            unitPaths = unitPaths,
            badges = badges,
            nextRecommendedLesson = nextRecommended,
            weakConcepts = weakConcepts,
            masteredConceptsCount = masteredConceptsCount,
            weakConceptsCount = weakConcepts.size
        )
    }

    fun observeQuestionsForWorkspace(workspaceId: String): Flow<List<QuestionItem>> {
        if (workspaceId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return dao.observeQuestionsForWorkspace(workspaceId).map { entities ->
            val mapped = entities.map { it.toModel() }
            QuestionBankEngine.markDuplicates(mapped)
        }
    }

    suspend fun saveQuestionsFromDraftText(
        workspaceId: String,
        lesson: LessonRef,
        rawText: String,
        draftId: String = "",
        templateId: String = "",
        promptUsed: String = "",
        responseSchemaJson: String = "",
        sourceIndexSha256: String = "",
        expectedQuestionCount: Int? = null,
        expectedQuestionTypeIds: List<String> = emptyList(),
        expectedQuestionDifficultyId: String? = null,
        sourceType: QuestionSourceType = QuestionSourceType.AI_GENERATED
    ): List<QuestionItem> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val parsed = if (sourceType == QuestionSourceType.BOOK_EXTRACTED) {
            QuestionBankEngine.parseSourceQuestions(rawText, canonicalWs, lesson)
        } else if (expectedQuestionCount != null) {
            QuestionBankEngine.parseGeneratedQuestions(
                rawText = rawText,
                workspaceId = canonicalWs,
                lesson = lesson,
                expectedCount = expectedQuestionCount,
                selectedTypeIds = expectedQuestionTypeIds,
                expectedDifficultyId = expectedQuestionDifficultyId
            )
        } else {
            QuestionBankEngine.parseQuestionsFromText(rawText, canonicalWs, lesson)
        }
        if (parsed.isEmpty()) return emptyList()
        val classifiedQuestions = parsed.map { it.copy(sourceType = sourceType) }
        val effectiveIndexSha = sourceIndexSha256.ifBlank {
            dao.getWorkspaceIndexForBook(canonicalWs, lesson.bookKey)?.indexSha256.orEmpty()
        }
        return questionBankService.saveQuestionsWithConceptTags(
            workspaceId = canonicalWs,
            lesson = lesson,
            parsedQuestions = classifiedQuestions,
            draftId = draftId,
            templateId = templateId,
            promptUsed = promptUsed,
            responseSchemaJson = responseSchemaJson,
            sourceIndexSha256 = effectiveIndexSha,
            requireAllNew = expectedQuestionCount != null
        )
    }

    suspend fun addManualQuestion(
        workspaceId: String,
        lesson: LessonRef,
        type: QuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        rationale: String,
        difficulty: QuestionDifficulty,
        conceptTag: String = "",
        cognitiveLevel: String = "",
        rubricCriteria: List<com.example.model.RubricCriterion> = emptyList()
    ): QuestionItem {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val indexSha = dao.getWorkspaceIndexForBook(canonicalWs, lesson.bookKey)?.indexSha256.orEmpty()
        val item = QuestionItem(
            id = "q-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}",
            workspaceId = canonicalWs,
            gradeKey = lesson.grade,
            bookKey = lesson.bookKey,
            unitKey = lesson.unitKey,
            lessonKey = lesson.lessonKey,
            lessonTitle = lesson.title,
            type = type,
            prompt = prompt.trim(),
            options = options.map { it.trim() }.filter { it.isNotBlank() },
            correctAnswer = correctAnswer.trim(),
            rationale = rationale.trim(),
            difficulty = difficulty,
            sourcePages = lesson.pageRange,
            fingerprint = QuestionBankEngine.computeFingerprint(prompt),
            reviewed = true,
            createdAt = Instant.now().toString(),
            conceptTag = conceptTag.trim().ifBlank { lesson.title },
            sourceIndexSha256 = indexSha,
            sourceType = QuestionSourceType.MANUAL,
            cognitiveLevel = com.example.model.BloomLevel.normalize(cognitiveLevel),
            rubricCriteria = rubricCriteria
        )
        dao.insertQuestions(listOf(item.toEntity()))
        return item
    }

    suspend fun updateQuestion(
        questionId: String,
        type: QuestionType,
        prompt: String,
        options: List<String>,
        correctAnswer: String,
        rationale: String,
        difficulty: QuestionDifficulty,
        conceptTag: String,
        reviewed: Boolean,
        cognitiveLevel: String = "",
        rubricCriteria: List<com.example.model.RubricCriterion> = emptyList()
    ) {
        val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }
        dao.updateQuestionDetails(
            questionId = questionId,
            prompt = prompt.trim(),
            optionsJson = json.encodeToString(cleanOpts),
            correctAnswer = correctAnswer.trim(),
            rationale = rationale.trim(),
            difficulty = difficulty.id,
            conceptTag = conceptTag.trim(),
            type = type.id,
            reviewed = reviewed,
            cognitiveLevel = com.example.model.BloomLevel.normalize(cognitiveLevel),
            rubricJson = if (rubricCriteria.isEmpty()) "" else json.encodeToString(rubricCriteria)
        )
    }

    suspend fun toggleQuestionReviewed(questionId: String, reviewed: Boolean) {
        dao.updateQuestionReviewed(questionId, !reviewed)
    }

    suspend fun setQuestionIncludedInLessonPassQuiz(
        questionId: String,
        included: Boolean,
        targetLesson: LessonRef? = null
    ) {
        val entity = dao.getQuestionById(questionId)
            ?: throw IllegalArgumentException("السؤال غير موجود في قاعدة البيانات.")
        if (included) {
            val reason = LessonQuizSourcePolicy.lessonPassQuizIneligibilityReasonAr(
                question = entity.toModel(),
                targetLesson = targetLesson
            )
            require(reason == null) { reason.orEmpty() }
        }
        dao.updateQuestionLessonPassQuizMembership(questionId, included)
    }

    suspend fun includeEligibleLessonQuestionsInPassQuiz(
        workspaceId: String,
        lesson: LessonRef,
        maxToAdd: Int = 5
    ): Int {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        val allQuestions = dao.observeQuestionsForWorkspace(canonicalWs).first().map { it.toModel() }
        val lessonQuestions = allQuestions.filter {
            it.bookKey == lesson.bookKey &&
                it.unitKey == lesson.unitKey &&
                it.lessonKey == lesson.lessonKey
        }
        val eligibleUnlinked = lessonQuestions
            .filter { !it.includedInLessonPassQuiz && LessonQuizSourcePolicy.isEligibleForLessonPassQuiz(it, lesson) }
            .sortedBy { q ->
                when (q.sourceType) {
                    QuestionSourceType.BOOK_EXTRACTED -> 0
                    QuestionSourceType.MANUAL -> 1
                    QuestionSourceType.AI_GENERATED, QuestionSourceType.AI_REFORMULATED -> 2
                    QuestionSourceType.INTERACTIVE_CHECKPOINT, QuestionSourceType.LEGACY_UNKNOWN -> 3
                }
            }
            .take(maxToAdd.coerceAtLeast(1))
        eligibleUnlinked.forEach { q ->
            dao.updateQuestionLessonPassQuizMembership(q.id, true)
        }
        return eligibleUnlinked.size
    }

    suspend fun deleteQuestion(questionId: String) {
        dao.deleteQuestionGraph(questionId)
    }

    suspend fun exportLegacyWorkspaceZip(
        outputStream: OutputStream,
        workspace: ImportedWorkspace,
        learnerProfiles: List<LearnerProfile> = emptyList(),
        activeLearnerId: String = LearnerProfile.DEFAULT_USER_ID
    ): ExportReceipt = withContext(Dispatchers.IO) {
        val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب لتصدير صور مساحة العمل.")
        val backupBuffer = java.io.ByteArrayOutputStream()
        exportFullBackupJson(
            outputStream = backupBuffer,
            workspace = workspace,
            learnerProfiles = learnerProfiles,
            activeLearnerId = activeLearnerId,
            backupScope = "WORKSPACE"
        )
        val receipt = WorkspaceExporter.exportRoomWorkspaceZip(
            outputStream = outputStream,
            workspace = workspace,
            context = context,
            fullBackupJson = backupBuffer.toString(Charsets.UTF_8.name())
        )
        receipt.copy(
            draftsCount = dao.observeDraftsForWorkspace(workspace.workspaceId, workspace.rootPath).first().size,
            questionsCount = dao.observeQuestionsForWorkspace(workspace.workspaceId).first().size
        )
    }

    suspend fun exportFullBackupJson(
        outputStream: OutputStream,
        workspace: ImportedWorkspace,
        learnerProfiles: List<LearnerProfile> = emptyList(),
        activeLearnerId: String = LearnerProfile.DEFAULT_USER_ID,
        backupScope: String = "LOCAL_FULL"
    ): Int = withContext(Dispatchers.IO) {
        require(backupScope in setOf("LOCAL_FULL", "WORKSPACE")) {
            "نطاق النسخة الاحتياطية غير معروف: " + backupScope
        }
        val includeDeviceScopedState = backupScope == "LOCAL_FULL"
        val drafts = dao.observeDraftsForWorkspace(workspace.workspaceId, workspace.rootPath).first()
        val questions = dao.observeQuestionsForWorkspace(workspace.workspaceId).first()
        val assessments = dao.observeAssessmentsForWorkspace(workspace.workspaceId).first()
        val attempts = dao.observeAllAssessmentAttempts(workspace.workspaceId).first()
        val qAttempts = dao.observeQuestionAttemptsForWorkspace(workspace.workspaceId).first()
        val concepts = dao.observeConcepts(workspace.workspaceId).first()
        val questionConcepts = dao.observeQuestionConceptMappingsForWorkspace(workspace.workspaceId).first()
        val learningObjectives = dao.observeLearningObjectivesForWorkspace(workspace.workspaceId).first()
        val objectiveConcepts = dao.observeObjectiveConceptMappingsForWorkspace(workspace.workspaceId).first()
        val questionResponses = dao.getQuestionResponsesForWorkspace(workspace.workspaceId)
        val progress = dao.observeAllProgressForWorkspace(workspace.workspaceId).first()
        val notes = dao.observeTeacherNotesForWorkspace(workspace.workspaceId).first()
        val studyDays = if (includeDeviceScopedState) dao.observeAllStudyDays().first() else emptyList()
        val templates = if (includeDeviceScopedState) dao.observePromptTemplates().first() else emptyList()
        val lessonTexts = dao.observeLessonTextsForWorkspace(workspace.workspaceId, workspace.rootPath).first()
        val workspaceCatalog = dao.getWorkspaceByIdSnapshot(workspace.workspaceId)
        val catalogBooks = dao.getBooksForWorkspaceSnapshot(workspace.workspaceId)
        val catalogUnits = dao.observeWorkspaceUnits(workspace.workspaceId).first()
        val catalogLessons = dao.getLessonsForWorkspaceSnapshot(workspace.workspaceId)
        val roomLearners = if (includeDeviceScopedState) {
            dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_LEARNER).map {
                LearnerProfile(userId = it.userId, displayName = it.displayName, enrolledGradeKey = it.enrolledGradeKey)
            }
        } else emptyList()
        val effectiveLearners = if (includeDeviceScopedState) {
            (learnerProfiles + roomLearners).distinctBy { it.userId }
        } else emptyList()
        val parentProfiles = if (includeDeviceScopedState) {
            dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_PARENT).map {
                ParentProfile(userId = it.userId, displayName = it.displayName, isDefault = it.isDefault)
            }
        } else emptyList()
        val parentLinks = if (includeDeviceScopedState) {
            dao.observeAllParentStudentLinks().first()
        } else emptyList()
        val interactivePackages = dao.observePackagesForWorkspace(workspace.workspaceId).first()
        val workspaceIndexes = dao.observeWorkspaceIndexes(workspace.workspaceId).first()
        val curriculumEntries = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllEntriesSnapshot().orEmpty()
        } else emptyList()
        val curriculumAliases = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllAliasesSnapshot().orEmpty()
        } else emptyList()
        val curriculumSubjectComponents = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllSubjectComponentsSnapshot().orEmpty()
        } else emptyList()
        val curriculumGradeSubjects = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllGradeSubjectsSnapshot().orEmpty()
        } else emptyList()
        val curriculumGradeTerms = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllGradeTermsSnapshot().orEmpty()
        } else emptyList()
        val catalogSeedStates = if (includeDeviceScopedState) {
            curriculumCatalogDao?.getAllSeedStatesSnapshot().orEmpty()
        } else emptyList()
        val payload = WorkspaceExporter.serializeFullBackup(
            workspaceId = workspace.workspaceId,
            drafts = drafts,
            questions = questions,
            assessments = assessments,
            attempts = attempts,
            progress = progress,
            notes = notes,
            studyDays = studyDays,
            templates = templates,
            questionAttempts = qAttempts,
            concepts = concepts,
            questionConcepts = questionConcepts,
            learningObjectives = learningObjectives,
            objectiveConcepts = objectiveConcepts,
            questionResponses = questionResponses,
            learnerProfiles = effectiveLearners,
            activeLearnerId = activeLearnerId,
            lessonTexts = lessonTexts,
            workspace = workspaceCatalog,
            books = catalogBooks,
            units = catalogUnits,
            lessons = catalogLessons,
            backupScope = backupScope,
            parentProfiles = parentProfiles,
            parentStudentLinks = parentLinks,
            interactivePackages = interactivePackages,
            workspaceIndexes = workspaceIndexes,
            curriculumEntries = curriculumEntries,
            curriculumAliases = curriculumAliases,
            curriculumSubjectComponents = curriculumSubjectComponents,
            curriculumGradeSubjects = curriculumGradeSubjects,
            curriculumGradeTerms = curriculumGradeTerms,
            catalogSeedStates = catalogSeedStates,
            lessonQuizPassPercent = if (includeDeviceScopedState) getLessonQuizPassPercent() else null
        )
        outputStream.writer(Charsets.UTF_8).use { writer ->
            writer.write(payload)
        }
        drafts.size + questions.size + assessments.size + notes.size + qAttempts.size + concepts.size + questionConcepts.size + learningObjectives.size + objectiveConcepts.size + questionResponses.size + lessonTexts.size + catalogBooks.size + catalogUnits.size + catalogLessons.size + interactivePackages.size
    }

    suspend fun importFullBackupJson(
        rawJson: String,
        targetWorkspaceId: String,
        restoreDeviceScopedState: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val database = roomDatabase
            ?: throw IllegalStateException("يجب تهيئة EduMiniDatabase لاستعادة النسخة الاحتياطية ذرياً.")
        database.withTransaction {
        val context = appContext ?: throw IllegalStateException("سياق التطبيق مطلوب لاستعادة النسخة الاحتياطية.")
        val bundle = WorkspaceExporter.parseFullBackup(rawJson)
        require(bundle.backupScope in setOf("LOCAL_FULL", "WORKSPACE")) {
            "نطاق النسخة الاحتياطية غير معروف: " + bundle.backupScope
        }
        val shouldRestoreDeviceScopedState = restoreDeviceScopedState && bundle.backupScope == "LOCAL_FULL"
        fun requireUniqueBackupIds(label: String, ids: List<String>) {
            require(ids.all { it.isNotBlank() } && ids.distinct().size == ids.size) {
                "النسخة الاحتياطية تحتوي معرّفات مفقودة أو مكررة في " + label + "."
            }
        }
        requireUniqueBackupIds("المسودات", bundle.drafts.map { it.id })
        requireUniqueBackupIds("الأسئلة", bundle.questions.map { it.id })
        requireUniqueBackupIds("التقييمات", bundle.assessments.map { it.id })
        requireUniqueBackupIds("محاولات التقييم", bundle.attempts.map { it.id })
        requireUniqueBackupIds("محاولات الأسئلة", bundle.questionAttempts.map { it.id })
        requireUniqueBackupIds("المفاهيم", bundle.concepts.map { it.id })
        requireUniqueBackupIds("الأهداف التعليمية", bundle.learningObjectives.map { it.id })
        requireUniqueBackupIds("الإجابات", bundle.questionResponses.map { it.id })
        requireUniqueBackupIds("الحزم التفاعلية", bundle.interactivePackages.map { it.id })
        require(bundle.objectiveConcepts.map { it.objectiveId to it.conceptId }.distinct().size == bundle.objectiveConcepts.size) {
            "النسخة الاحتياطية تحتوي ربطاً مكرراً بين الأهداف والمفاهيم."
        }
        require(bundle.questionConcepts.map { it.questionId to it.conceptId }.distinct().size == bundle.questionConcepts.size) {
            "النسخة الاحتياطية تحتوي ربطاً مكرراً بين الأسئلة والمفاهيم."
        }
        require(bundle.questionResponses.map { it.attemptGroupId to it.questionId }.distinct().size == bundle.questionResponses.size) {
            "النسخة الاحتياطية تحتوي إجابة مكررة داخل المحاولة."
        }
        require(bundle.questionConcepts.all {
            it.questionId in bundle.questions.map { q -> q.id }.toSet() &&
                it.conceptId in bundle.concepts.map { concept -> concept.id }.toSet()
        }) {
            "النسخة الاحتياطية تحتوي ربطاً يشير إلى سؤال أو مفهوم غير موجود."
        }
        require(bundle.objectiveConcepts.all {
            it.objectiveId in bundle.learningObjectives.map { objective -> objective.id }.toSet() &&
                it.conceptId in bundle.concepts.map { concept -> concept.id }.toSet()
        }) {
            "النسخة الاحتياطية تحتوي ربطاً يشير إلى هدف أو مفهوم غير موجود."
        }
        require(bundle.questionResponses.all {
            it.questionId in bundle.questions.map { q -> q.id }.toSet() &&
                (it.assessmentAttemptId == null || it.assessmentAttemptId in bundle.attempts.map { attempt -> attempt.id }.toSet())
        }) {
            "النسخة الاحتياطية تحتوي إجابة تشير إلى سؤال أو محاولة امتحان غير موجودة."
        }
        val wsId = targetWorkspaceId.ifBlank { bundle.workspaceId }
        val remapIds = wsId != bundle.workspaceId

        bundle.workspaceCatalog?.let { catalog ->
            val existingWorkspace = dao.getWorkspaceByIdSnapshot(wsId)
            val localRoot = existingWorkspace?.rootPath
                ?: java.io.File(context.filesDir, "edumini/workspaces/$wsId").absolutePath
            val existingWarnings = existingWorkspace?.warningsJson?.let { raw ->
                runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            }.orEmpty()
            val backupWarnings = runCatching {
                json.decodeFromString<List<String>>(catalog.warningsJson)
            }.getOrDefault(emptyList())
            val restoredWorkspace = WorkspaceEntity(
                workspaceId = wsId,
                gradeKey = catalog.gradeKey,
                rootPath = localRoot,
                title = catalog.title,
                filesCount = existingWorkspace?.filesCount ?: catalog.filesCount,
                warningsJson = json.encodeToString((existingWarnings + backupWarnings).distinct()),
                importedAt = System.currentTimeMillis()
            )
            val existingBooksByKey = dao.getBooksForWorkspaceSnapshot(wsId).associateBy { it.bookKey }
            val restoredBooks = bundle.books.map { book ->
                val existingBook = existingBooksByKey[book.bookKey]
                BookEntity(
                    workspaceId = wsId,
                    bookKey = book.bookKey,
                    editionKey = book.editionKey,
                    title = book.title,
                    subjectKey = book.subjectKey,
                    componentKey = book.componentKey,
                    relativePath = book.relativePath,
                    lessonsCount = book.lessonsCount,
                    coverPath = existingBook?.coverPath,
                    sourcePdfPath = existingBook?.sourcePdfPath,
                    subjectName = book.subjectName,
                    schemaVersion = book.schemaVersion,
                    gradeName = book.gradeName,
                    sourceLayout = book.sourceLayout,
                    sourceLayoutEvidence = book.sourceLayoutEvidence,
                    partKey = book.partKey,
                    offset = book.offset,
                    approvalStatus = book.approvalStatus,
                    requiresReview = book.requiresReview,
                    totalPdfPages = book.totalPdfPages,
                    tocPdfPageStart = book.tocPdfPageStart,
                    tocPdfPageEnd = book.tocPdfPageEnd,
                    sourceFileName = book.sourceFileName,
                    sourceSha256 = book.sourceSha256,
                    sourceReviewStatus = book.sourceReviewStatus
                )
            }
            val existingUnitsByIdentity = dao.observeWorkspaceUnits(wsId).first()
                .associateBy { it.bookKey to it.unitKey }
            val restoredUnits = bundle.units.map { unit ->
                WorkspaceUnitEntity(
                    workspaceId = wsId,
                    bookKey = unit.bookKey,
                    unitKey = unit.unitKey,
                    title = unit.title,
                    partKey = unit.partKey,
                    sortOrder = unit.sortOrder,
                    sourceIndexPath = existingUnitsByIdentity[unit.bookKey to unit.unitKey]?.sourceIndexPath.orEmpty(),
                    proposedPartKey = unit.proposedPartKey,
                    assignmentStatus = unit.assignmentStatus,
                    assignmentSource = unit.assignmentSource,
                    assignmentEvidence = unit.assignmentEvidence
                )
            }
            val restoredLessons = bundle.lessons.map { lesson ->
                LessonEntity(
                    workspaceId = wsId,
                    grade = lesson.grade,
                    rootPath = localRoot,
                    bookKey = lesson.bookKey,
                    bookTitle = lesson.bookTitle,
                    subjectKey = lesson.subjectKey,
                    componentKey = lesson.componentKey,
                    unitKey = lesson.unitKey,
                    unitTitle = lesson.unitTitle,
                    lessonKey = lesson.lessonKey,
                    title = lesson.title,
                    partKey = lesson.partKey,
                    pageRange = lesson.pageRange,
                    interactivePath = null,
                    printedPageRange = lesson.printedPageRange,
                    printedPageStart = lesson.printedPageStart,
                    printedPageEnd = lesson.printedPageEnd,
                    pdfPageStart = lesson.pdfPageStart,
                    pdfPageEnd = lesson.pdfPageEnd,
                    sortOrder = lesson.sortOrder
                )
            }
            val existingIndexesByBook = dao.observeWorkspaceIndexes(wsId).first().associateBy { it.bookKey }
            val restoredIndexes = if (bundle.workspaceIndexes.isNotEmpty()) {
                val fromBackup = bundle.workspaceIndexes.map { idx ->
                    val existing = existingIndexesByBook[idx.bookKey]
                    WorkspaceIndexEntity(
                        workspaceId = wsId,
                        bookKey = idx.bookKey,
                        indexUri = existing?.indexUri ?: idx.indexUri,
                        indexRelativePath = idx.indexRelativePath,
                        manifestUri = existing?.manifestUri ?: idx.manifestUri,
                        manifestRelativePath = idx.manifestRelativePath,
                        indexSha256 = idx.indexSha256,
                        manifestSha256 = idx.manifestSha256,
                        sourceSha256 = idx.sourceSha256,
                        indexSchemaVersion = idx.indexSchemaVersion,
                        manifestVersion = idx.manifestVersion,
                        lastSyncedAt = idx.lastSyncedAt
                    )
                }
                val backupBooksSet = fromBackup.map { it.bookKey }.toSet()
                fromBackup + existingIndexesByBook.values.filter { it.bookKey !in backupBooksSet }
            } else {
                existingIndexesByBook.values.toList()
            }
            dao.syncDirectWorkspaceCatalog(
                workspace = restoredWorkspace,
                books = restoredBooks,
                lessons = restoredLessons,
                indexes = restoredIndexes,
                units = restoredUnits
            )
        }
        fun stableImportedId(kind: String, sourceId: String): String {
            val identity = wsId + "|" + kind + "|" + sourceId
            return kind + "-import-" + UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8)).toString()
        }
        val draftIdMap = bundle.drafts.associate { it.id to if (remapIds) stableImportedId("draft", it.id) else it.id }
        val questionIdMap = bundle.questions.associate { it.id to if (remapIds) stableImportedId("question", it.id) else it.id }
        val assessmentIdMap = bundle.assessments.associate { it.id to if (remapIds) stableImportedId("assessment", it.id) else it.id }
        val attemptIdMap = bundle.attempts.associate { it.id to if (remapIds) stableImportedId("attempt", it.id) else it.id }
        val conceptIdMap = bundle.concepts.associate { it.id to if (remapIds) stableImportedId("concept", it.id) else it.id }
        val objectiveIdMap = bundle.learningObjectives.associate {
            it.id to if (remapIds) stableImportedId("objective", it.id) else it.id
        }
        val responseIdMap = bundle.questionResponses.associate {
            it.id to if (remapIds) stableImportedId("question-response", it.id) else it.id
        }
        val attemptGroupIdMap = bundle.questionResponses.map { it.attemptGroupId }.distinct().associateWith {
            if (remapIds) stableImportedId("question-response-group", it) else it
        }
        bundle.drafts.forEach { d ->
            dao.insertDraft(
                DraftEntity(
                    id = draftIdMap[d.id] ?: d.id,
                    workspaceId = wsId.ifBlank { d.workspaceId },
                    gradeKey = d.gradeKey,
                    bookKey = d.bookKey,
                    unitKey = d.unitKey,
                    lessonKey = d.lessonKey,
                    task = d.task,
                    title = d.title,
                    provider = d.provider,
                    model = d.model,
                    createdAt = d.createdAt,
                    content = d.content,
                    status = d.status,
                    version = d.version,
                    sourcePages = d.sourcePages,
                    sourceHash = d.sourceHash,
                    templateId = d.templateId,
                    templateVersion = d.templateVersion,
                    responseSchemaHash = d.responseSchemaHash,
                    requestFingerprint = d.requestFingerprint,
                    contentHash = d.contentHash,
                    sourcePdfHash = d.sourcePdfHash,
                    promptUsed = d.promptUsed,
                    responseSchemaJson = d.responseSchemaJson,
                    sourceIndexSha256 = d.sourceIndexSha256,
                    targetLearnerId = d.targetLearnerId
                )
            )
        }
        if (bundle.questions.isNotEmpty()) {
            dao.insertQuestions(
                bundle.questions.map { q ->
                    QuestionEntity(
                        id = questionIdMap[q.id] ?: q.id,
                        workspaceId = wsId.ifBlank { q.workspaceId },
                        gradeKey = q.gradeKey,
                        bookKey = q.bookKey,
                        unitKey = q.unitKey,
                        lessonKey = q.lessonKey,
                        lessonTitle = q.lessonTitle,
                        type = q.type,
                        prompt = q.prompt,
                        optionsJson = q.optionsJson,
                        correctAnswer = q.correctAnswer,
                        rationale = q.rationale,
                        difficulty = q.difficulty,
                        sourcePages = q.sourcePages,
                        fingerprint = q.fingerprint,
                        reviewed = q.reviewed,
                        createdAt = q.createdAt,
                        conceptTag = q.conceptTag,
                        draftId = draftIdMap[q.draftId] ?: q.draftId,
                        templateId = q.templateId,
                        promptUsed = q.promptUsed,
                        responseSchemaJson = q.responseSchemaJson,
                        sourceIndexSha256 = q.sourceIndexSha256,
                        sourceType = q.sourceType,
                        includedInLessonPassQuiz = q.includedInLessonPassQuiz,
                        cognitiveLevel = com.example.model.BloomLevel.normalize(q.cognitiveLevel),
                        rubricJson = q.rubricJson
                    )
                }
            )
        }
        if (bundle.questionAttempts.isNotEmpty()) {
            dao.insertQuestionAttempts(
                bundle.questionAttempts.map { qa ->
                    QuestionAttemptEntity(
                        id = if (remapIds) stableImportedId("question-attempt", qa.id) else qa.id,
                        workspaceId = wsId.ifBlank { qa.workspaceId },
                        userId = qa.userId.ifBlank { LearnerProfile.DEFAULT_USER_ID },
                        questionId = questionIdMap[qa.questionId] ?: qa.questionId,
                        conceptTag = qa.conceptTag,
                        selectedAnswer = qa.selectedAnswer,
                        isCorrect = qa.isCorrect,
                        sourceMode = qa.sourceMode,
                        answeredAt = qa.answeredAt
                    )
                }
            )
        }
        bundle.concepts.forEach { concept ->
            dao.upsertConcept(
                ConceptEntity(
                    id = conceptIdMap[concept.id] ?: concept.id,
                    workspaceId = wsId.ifBlank { concept.workspaceId },
                    conceptKey = concept.conceptKey,
                    title = concept.title,
                    description = concept.description,
                    sourceEvidence = concept.sourceEvidence,
                    reviewStatus = concept.reviewStatus,
                    createdAt = concept.createdAt,
                    approvedAt = concept.approvedAt,
                    approvedBy = concept.approvedBy
                )
            )
        }
        bundle.learningObjectives.forEach { objective ->
            dao.upsertLearningObjective(
                LearningObjectiveEntity(
                    id = objectiveIdMap[objective.id] ?: objective.id,
                    workspaceId = wsId.ifBlank { objective.workspaceId },
                    bookKey = objective.bookKey,
                    unitKey = objective.unitKey,
                    lessonKey = objective.lessonKey,
                    objectiveKey = objective.objectiveKey,
                    title = objective.title,
                    description = objective.description,
                    performanceIndicator = objective.performanceIndicator,
                    cognitiveLevel = com.example.model.BloomLevel.normalize(objective.cognitiveLevel)
                        .ifBlank { objective.cognitiveLevel.trim() },
                    sourceEvidence = objective.sourceEvidence,
                    priority = objective.priority,
                    reviewStatus = objective.reviewStatus,
                    createdAt = objective.createdAt,
                    approvedAt = objective.approvedAt,
                    approvedBy = objective.approvedBy
                )
            )
        }
        if (bundle.objectiveConcepts.isNotEmpty()) {
            dao.insertObjectiveConceptMappings(
                bundle.objectiveConcepts.map { mapping ->
                    ObjectiveConceptEntity(
                        workspaceId = wsId.ifBlank { mapping.workspaceId },
                        objectiveId = objectiveIdMap[mapping.objectiveId] ?: mapping.objectiveId,
                        conceptId = conceptIdMap[mapping.conceptId] ?: mapping.conceptId,
                        approvedAt = mapping.approvedAt,
                        approvedBy = mapping.approvedBy
                    )
                }
            )
        }
        if (bundle.questionConcepts.isNotEmpty()) {
            dao.insertQuestionConceptMappings(
                bundle.questionConcepts.map { mapping ->
                    QuestionConceptEntity(
                        workspaceId = wsId.ifBlank { mapping.workspaceId },
                        questionId = questionIdMap[mapping.questionId] ?: mapping.questionId,
                        conceptId = conceptIdMap[mapping.conceptId] ?: mapping.conceptId,
                        approvedAt = mapping.approvedAt,
                        approvedBy = mapping.approvedBy
                    )
                }
            )
        }
        bundle.assessments.forEach { a ->
            dao.insertAssessment(
                AssessmentEntity(
                    id = assessmentIdMap[a.id] ?: a.id,
                    workspaceId = wsId.ifBlank { a.workspaceId },
                    title = a.title,
                    kind = a.kind,
                    questionIdsJson = runCatching {
                        json.encodeToString(
                            json.decodeFromString<List<String>>(a.questionIdsJson)
                                .map { questionIdMap[it] ?: it }
                        )
                    }.getOrDefault(a.questionIdsJson),
                    timeLimitMinutes = a.timeLimitMinutes,
                    passScorePercent = a.passScorePercent,
                    createdAt = a.createdAt,
                    proctored = a.proctored,
                    aiQuestionsOnly = a.aiQuestionsOnly
                )
            )
        }
        bundle.attempts.forEach { at ->
            dao.insertAssessmentAttempt(
                AssessmentAttemptEntity(
                    id = attemptIdMap[at.id] ?: at.id,
                    assessmentId = assessmentIdMap[at.assessmentId] ?: at.assessmentId,
                    assessmentTitle = at.assessmentTitle,
                    workspaceId = wsId.ifBlank { at.workspaceId },
                    correctCount = at.correctCount,
                    totalQuestions = at.totalQuestions,
                    scorePercent = at.scorePercent,
                    passed = at.passed,
                    durationSeconds = at.durationSeconds,
                    earnedXp = at.earnedXp,
                    completedAt = at.completedAt,
                    userId = at.userId,
                    proctored = at.proctored,
                    focusLossCount = at.focusLossCount,
                    proctoringStatus = at.proctoringStatus,
                    proctoringNotes = at.proctoringNotes,
                    gradingStatus = at.gradingStatus,
                    pendingReviewCount = at.pendingReviewCount,
                    pendingEarnedXp = at.pendingEarnedXp,
                    passScorePercent = at.passScorePercent
                )
            )
        }
        if (bundle.questionResponses.isNotEmpty()) {
            dao.insertQuestionResponses(
                bundle.questionResponses.map { response ->
                    val conceptSnapshot = json.decodeFromString<List<String>>(response.conceptIdsSnapshotJson)
                    require(conceptSnapshot.all { it in conceptIdMap }) {
                        "إجابة محفوظة تشير إلى مفهوم غير موجود في النسخة الاحتياطية."
                    }
                    QuestionResponseEntity(
                        id = responseIdMap[response.id] ?: response.id,
                        workspaceId = wsId.ifBlank { response.workspaceId },
                        userId = response.userId.ifBlank { LearnerProfile.DEFAULT_USER_ID },
                        questionId = questionIdMap[response.questionId] ?: response.questionId,
                        attemptGroupId = attemptGroupIdMap[response.attemptGroupId] ?: response.attemptGroupId,
                        assessmentAttemptId = response.assessmentAttemptId?.let { attemptIdMap[it] ?: it },
                        sourceMode = response.sourceMode,
                        responseText = response.responseText,
                        conceptIdsSnapshotJson = json.encodeToString(conceptSnapshot.map { conceptIdMap[it] ?: it }),
                        conceptTagSnapshot = response.conceptTagSnapshot,
                        maxPoints = response.maxPoints,
                        gradingStatus = response.gradingStatus,
                        gradingMode = response.gradingMode,
                        aiSuggestionJson = response.aiSuggestionJson,
                        aiSuggestedPoints = response.aiSuggestedPoints,
                        aiRequiresManualReview = response.aiRequiresManualReview,
                        awardedPoints = response.awardedPoints,
                        feedback = response.feedback,
                        gradedBy = response.gradedBy,
                        gradedAt = response.gradedAt,
                        overrideReason = response.overrideReason,
                        aiProvider = response.aiProvider,
                        aiModel = response.aiModel,
                        aiTemplateVersion = response.aiTemplateVersion,
                        submittedAt = response.submittedAt,
                        updatedAt = response.updatedAt
                    )
                }
            )
        }
        bundle.progress.forEach { p ->
            dao.upsertLessonProgress(
                LessonProgressEntity(
                    workspaceId = wsId.ifBlank { p.workspaceId },
                    bookKey = p.bookKey,
                    unitKey = p.unitKey,
                    lessonKey = p.lessonKey,
                    completed = p.completed,
                    pointsEarned = p.pointsEarned,
                    completedAt = p.completedAt,
                    userId = p.userId
                )
            )
        }
        bundle.teacherNotes.forEach { n ->
            dao.upsertTeacherNote(
                TeacherNoteEntity(
                    workspaceId = wsId.ifBlank { n.workspaceId },
                    bookKey = n.bookKey,
                    unitKey = n.unitKey,
                    lessonKey = n.lessonKey,
                    noteText = n.noteText,
                    bookmarked = n.bookmarked,
                    updatedAt = n.updatedAt
                )
            )
        }
        if (shouldRestoreDeviceScopedState && bundle.studyDayRecords.isNotEmpty()) {
            bundle.studyDayRecords.forEach { day ->
                if (day.activityDate.isNotBlank() && dao.getStudyDay(day.activityDate, day.userId) == null) {
                    dao.upsertStudyDay(
                        StudyDayEntity(
                            activityDate = day.activityDate,
                            actionsCount = day.actionsCount,
                            lastUpdatedAt = day.lastUpdatedAt,
                            userId = day.userId
                        )
                    )
                }
            }
        } else if (shouldRestoreDeviceScopedState) {
            // Backward compatibility with edu-mini-backup-1.1 files that stored dates only.
            bundle.studyDays.forEach { dateIso ->
                if (dateIso.isNotBlank() && dao.getStudyDay(dateIso) == null) {
                    dao.upsertStudyDay(
                        StudyDayEntity(
                            activityDate = dateIso,
                            actionsCount = 1,
                            lastUpdatedAt = Instant.now().toString()
                        )
                    )
                }
            }
        }
        if (shouldRestoreDeviceScopedState) bundle.promptTemplates.forEach { t ->
            dao.insertPromptTemplate(
                PromptTemplateEntity(
                    id = t.id,
                    title = t.title,
                    task = t.task,
                    instructions = t.instructions,
                    createdAt = t.createdAt,
                    responseSchemaJson = t.responseSchemaJson,
                    responseMappingJson = t.responseMappingJson,
                    responseFormat = t.responseFormat,
                    sourceAttachmentMode = t.sourceAttachmentMode,
                    version = t.version
                )
            )
        }
        bundle.lessonTexts.forEach { lt ->
            dao.upsertLessonText(
                LessonTextEntity(
                    workspaceId = wsId.ifBlank { lt.workspaceId },
                    gradeKey = lt.gradeKey,
                    bookKey = lt.bookKey,
                    unitKey = lt.unitKey,
                    lessonKey = lt.lessonKey,
                    lessonTitle = lt.lessonTitle,
                    content = lt.content,
                    extractionMethod = lt.extractionMethod,
                    sourcePages = lt.sourcePages,
                    sourcePdfHash = lt.sourcePdfHash,
                    sourceIndexSha256 = lt.sourceIndexSha256,
                    templateId = lt.templateId,
                    promptUsed = lt.promptUsed,
                    responseSchemaJson = lt.responseSchemaJson,
                    contentHash = lt.contentHash,
                    version = lt.version,
                    updatedAt = lt.updatedAt
                )
            )
        }
        if (shouldRestoreDeviceScopedState && bundle.learnerProfiles.isNotEmpty()) {
            val restoredProfiles = bundle.learnerProfiles
                .map {
                    LearnerProfile(
                        userId = it.userId,
                        displayName = it.displayName,
                        enrolledGradeKey = it.enrolledGradeKey?.trim()?.takeIf { g -> g.isNotBlank() }?.uppercase()
                    )
                }
                .filter { it.userId.isNotBlank() && it.displayName.isNotBlank() }
                .distinctBy { it.userId }
                .let { profiles ->
                    if (profiles.any { it.userId == LearnerProfile.DEFAULT_USER_ID }) profiles
                    else listOf(LearnerProfile.DEFAULT) + profiles
                }
            if (restoredProfiles.isNotEmpty()) {
                val nowIso = Instant.now().toString()
                dao.upsertUserAccounts(
                    restoredProfiles.map { profile ->
                        UserAccountEntity(
                            userId = profile.userId,
                            role = UserAccountEntity.ROLE_LEARNER,
                            displayName = profile.displayName,
                            enrolledGradeKey = profile.enrolledGradeKey,
                            isDefault = profile.userId == LearnerProfile.DEFAULT_USER_ID,
                            isActive = true,
                            createdAt = nowIso,
                            updatedAt = nowIso
                        )
                    }
                )
                val restoredActiveId = bundle.activeLearnerId.takeIf { id ->
                    restoredProfiles.any { it.userId == id }
                } ?: restoredProfiles.first().userId
                writeLearnerPrefs(
                    "edumini_learner_profiles",
                    mapOf(
                        "profiles_json" to json.encodeToString(restoredProfiles),
                        "active_learner_id" to restoredActiveId
                    )
                )
            }
        }
        if (shouldRestoreDeviceScopedState && bundle.parentProfiles.isNotEmpty()) {
            val nowIso = Instant.now().toString()
            val restoredParents = bundle.parentProfiles
                .filter { it.userId.isNotBlank() && it.displayName.isNotBlank() }
                .distinctBy { it.userId }
                .map { parent ->
                    UserAccountEntity(
                        userId = parent.userId,
                        role = UserAccountEntity.ROLE_PARENT,
                        displayName = parent.displayName,
                        isDefault = parent.isDefault || parent.userId == LOCAL_PARENT_ACCOUNT_ID,
                        isActive = true,
                        createdAt = nowIso,
                        updatedAt = nowIso
                    )
                }
            if (restoredParents.isNotEmpty()) {
                dao.upsertUserAccounts(restoredParents)
            }
        }
        if (shouldRestoreDeviceScopedState && bundle.parentStudentLinks.isNotEmpty()) {
            val nowIso = Instant.now().toString()
            bundle.parentStudentLinks.groupBy { it.parentUserId }.forEach { (parentId, items) ->
                val cleanParent = parentId.trim()
                if (cleanParent.isNotBlank()) {
                    ensureUserPlaceholderInRoom(cleanParent, UserAccountEntity.ROLE_PARENT, "ولي أمر", nowIso)
                    val studentIds = items.map { it.studentUserId.trim() }.filter { it.isNotEmpty() }.distinct()
                    studentIds.forEach { sid ->
                        ensureUserPlaceholderInRoom(sid, UserAccountEntity.ROLE_LEARNER, "طالب", nowIso)
                    }
                    dao.replaceParentStudentLinks(
                        cleanParent,
                        studentIds.map { sid ->
                            ParentStudentLinkEntity(
                                parentUserId = cleanParent,
                                studentUserId = sid,
                                createdAt = nowIso,
                                createdBy = "backup_restore"
                            )
                        }
                    )
                    writeLearnerPrefs(
                        PARENT_LINKS_PREFS_NAME,
                        mapOf("links_$cleanParent" to json.encodeToString(studentIds))
                    )
                }
            }
            _parentLinksVersion.value += 1L
        }
        bundle.interactivePackages.forEach { pkg ->
            val targetId = if (remapIds) stableImportedId("pkg", pkg.id) else pkg.id
            dao.insertInteractivePackage(
                InteractivePackageEntity(
                    id = targetId,
                    workspaceId = wsId.ifBlank { pkg.workspaceId },
                    gradeKey = pkg.gradeKey,
                    bookKey = pkg.bookKey,
                    unitKey = pkg.unitKey,
                    lessonKey = pkg.lessonKey,
                    kind = pkg.kind,
                    title = pkg.title,
                    rootDir = pkg.rootDir,
                    entryFile = pkg.entryFile,
                    sourcePages = pkg.sourcePages,
                    version = pkg.version,
                    status = pkg.status,
                    publishedForStudents = pkg.publishedForStudents,
                    reportJson = pkg.reportJson,
                    createdAt = pkg.createdAt
                )
            )
        }
        if (shouldRestoreDeviceScopedState) {
            curriculumCatalogDao?.let { catalogDao ->
                if (bundle.curriculumEntries.isNotEmpty()) {
                    catalogDao.upsertEntries(
                        bundle.curriculumEntries.map { entry ->
                            CurriculumCatalogEntryEntity(
                                kind = entry.kind,
                                catalogKey = entry.catalogKey,
                                canonicalName = entry.canonicalName,
                                displayName = entry.displayName,
                                isEnabled = entry.isEnabled,
                                isBuiltIn = entry.isBuiltIn
                            )
                        }
                    )
                }
                if (bundle.curriculumAliases.isNotEmpty()) {
                    catalogDao.insertAliasesIgnore(
                        bundle.curriculumAliases.map { alias ->
                            CurriculumCatalogAliasEntity(
                                kind = alias.kind,
                                normalizedAlias = alias.normalizedAlias,
                                targetKey = alias.targetKey,
                                isBuiltIn = alias.isBuiltIn
                            )
                        }
                    )
                }
                if (bundle.curriculumSubjectComponents.isNotEmpty()) {
                    catalogDao.insertSubjectComponents(
                        bundle.curriculumSubjectComponents.map { link ->
                            CurriculumSubjectComponentEntity(
                                subjectKey = link.subjectKey,
                                componentKey = link.componentKey
                            )
                        }
                    )
                }
                if (bundle.curriculumGradeSubjects.isNotEmpty()) {
                    catalogDao.insertGradeSubjects(
                        bundle.curriculumGradeSubjects.map { link ->
                            CurriculumGradeSubjectEntity(
                                gradeKey = link.gradeKey,
                                subjectKey = link.subjectKey
                            )
                        }
                    )
                }
                if (bundle.curriculumGradeTerms.isNotEmpty()) {
                    catalogDao.insertGradeTerms(
                        bundle.curriculumGradeTerms.map { link ->
                            CurriculumGradeTermEntity(
                                gradeKey = link.gradeKey,
                                termKey = link.termKey
                            )
                        }
                    )
                }
                if (bundle.catalogSeedStates.isNotEmpty()) {
                    catalogDao.upsertSeedStates(
                        bundle.catalogSeedStates.map { st ->
                            CatalogSeedStateEntity(
                                seedKey = st.seedKey,
                                appliedVersion = st.appliedVersion
                            )
                        }
                    )
                }
            }
            bundle.lessonQuizPassPercent?.let { restoredPassPercent ->
                setLessonQuizPassPercent(restoredPassPercent)
            }
        }
        val lessonTextsSuffix = if (bundle.lessonTexts.isNotEmpty()) "، و${bundle.lessonTexts.size} نص درس" else ""
        val packagesSuffix = if (bundle.interactivePackages.isNotEmpty()) "، و${bundle.interactivePackages.size} حزمة تفاعلية" else ""
        "تمت استعادة ${bundle.drafts.size} مسودة، ${bundle.questions.size} سؤال، ${bundle.assessments.size} تقييم، و${bundle.teacherNotes.size} ملاحظة$lessonTextsSuffix$packagesSuffix بنجاح."
        }
    }

    fun observeAssessmentsForWorkspace(workspaceId: String): Flow<List<AssessmentRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return dao.observeAssessmentsForWorkspace(workspaceId).map { list ->
            list.map { e ->
                val ids = runCatching { json.decodeFromString<List<String>>(e.questionIdsJson) }.getOrDefault(emptyList())
                AssessmentRecord(
                    id = e.id,
                    workspaceId = e.workspaceId,
                    title = e.title,
                    kind = AssessmentKind.fromId(e.kind),
                    questionIds = ids,
                    timeLimitMinutes = e.timeLimitMinutes,
                    passScorePercent = e.passScorePercent,
                    createdAt = e.createdAt,
                    proctored = e.proctored,
                    aiQuestionsOnly = e.aiQuestionsOnly
                )
            }
        }
    }

    suspend fun createAssessment(
        workspaceId: String,
        title: String,
        kind: AssessmentKind,
        questionIds: List<String>,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean = false,
        aiQuestionsOnly: Boolean = true
    ): AssessmentRecord {
        val cleanIds = questionIds.distinct()
        require(workspaceId.isNotBlank() && title.isNotBlank()) { "بيانات التقييم غير مكتملة." }
        val candidateRecord = AssessmentRecord(
            id = "asm-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}",
            workspaceId = workspaceId,
            title = title.trim(),
            kind = kind,
            questionIds = cleanIds,
            timeLimitMinutes = timeLimitMinutes.coerceIn(0, 180),
            passScorePercent = passScorePercent.coerceIn(10, 100),
            createdAt = Instant.now().toString(),
            proctored = proctored,
            aiQuestionsOnly = aiQuestionsOnly
        )
        validateAssessmentQuestionsOrThrow(candidateRecord)
        dao.insertAssessment(
            AssessmentEntity(
                id = candidateRecord.id,
                workspaceId = candidateRecord.workspaceId,
                title = candidateRecord.title,
                kind = candidateRecord.kind.id,
                questionIdsJson = json.encodeToString(candidateRecord.questionIds),
                timeLimitMinutes = candidateRecord.timeLimitMinutes,
                passScorePercent = candidateRecord.passScorePercent,
                createdAt = candidateRecord.createdAt,
                proctored = candidateRecord.proctored,
                aiQuestionsOnly = candidateRecord.aiQuestionsOnly
            )
        )
        return candidateRecord
    }

    suspend fun updateAssessment(
        assessmentId: String,
        title: String,
        kind: AssessmentKind,
        questionIds: List<String>,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean,
        aiQuestionsOnly: Boolean
    ) {
        val cleanIds = questionIds.distinct()
        require(assessmentId.isNotBlank() && title.isNotBlank() && cleanIds.isNotEmpty()) {
            "بيانات التقييم غير مكتملة."
        }
        val existing = dao.getAssessmentById(assessmentId)
            ?: throw IllegalArgumentException("التقييم غير موجود أو تعذر تحديثه.")
        validateAssessmentQuestionsOrThrow(
            AssessmentRecord(
                id = existing.id,
                workspaceId = existing.workspaceId,
                title = title.trim(),
                kind = kind,
                questionIds = cleanIds,
                timeLimitMinutes = timeLimitMinutes.coerceIn(0, 180),
                passScorePercent = passScorePercent.coerceIn(10, 100),
                createdAt = existing.createdAt,
                proctored = proctored,
                aiQuestionsOnly = aiQuestionsOnly
            )
        )
        check(
            dao.updateAssessment(
                assessmentId = assessmentId,
                title = title.trim(),
                kind = kind.id,
                questionIdsJson = json.encodeToString(cleanIds),
                timeLimitMinutes = timeLimitMinutes.coerceIn(0, 180),
                passScorePercent = passScorePercent.coerceIn(10, 100),
                proctored = proctored,
                aiQuestionsOnly = aiQuestionsOnly
            ) == 1
        ) {
            "التقييم غير موجود أو تعذر تحديثه."
        }
    }

    private suspend fun validateAssessmentQuestionsOrThrow(assessment: AssessmentRecord) {
        val questionsById = dao.observeQuestionsForWorkspace(assessment.workspaceId)
            .first()
            .associate { it.id to it.toModel() }
        val validation = LessonQuizSourcePolicy.validateAssessmentForLaunch(assessment, questionsById)
        require(validation.isValid) {
            validation.failureReasonAr.ifBlank { "الأسئلة المحددة غير مؤهلة لهذا التقييم." }
        }
    }

    suspend fun deleteAssessment(assessmentId: String) {
        dao.deleteAssessmentById(assessmentId)
    }

    fun observeAssessmentAttempts(
        workspaceId: String,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ): Flow<List<AssessmentAttemptRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        val safeUserId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        return dao.observeAssessmentAttempts(workspaceId, safeUserId).map { list ->
            list.map { e ->
                AssessmentAttemptRecord(
                    id = e.id,
                    assessmentId = e.assessmentId,
                    assessmentTitle = e.assessmentTitle,
                    workspaceId = e.workspaceId,
                    correctCount = e.correctCount,
                    totalQuestions = e.totalQuestions,
                    scorePercent = e.scorePercent,
                    passed = e.passed,
                    durationSeconds = e.durationSeconds,
                    earnedXp = e.earnedXp,
                    completedAt = e.completedAt,
                    proctored = e.proctored,
                    focusLossCount = e.focusLossCount,
                    proctoringStatus = e.proctoringStatus,
                    proctoringNotes = e.proctoringNotes,
                    gradingStatus = e.gradingStatus,
                    pendingReviewCount = e.pendingReviewCount
                )
            }
        }
    }

    suspend fun recordAssessmentAttempt(
        assessment: AssessmentRecord,
        correctCount: Int,
        totalQuestions: Int,
        scorePercent: Int,
        durationSeconds: Int,
        earnedXp: Int,
        userId: String = LearnerProfile.DEFAULT_USER_ID,
        proctored: Boolean = assessment.proctored,
        focusLossCount: Int = 0,
        proctoringStatus: String = if (assessment.proctored) "CLEAN" else "UNPROCTORED",
        proctoringNotes: String = "",
        questions: List<QuestionItem> = emptyList(),
        answers: Map<String, String> = emptyMap()
    ): AssessmentAttemptRecord {
        val attemptId = "att-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"
        val safeUserId = userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        if (questions.isNotEmpty()) {
            val validation = LessonQuizSourcePolicy.validateAssessmentForLaunch(
                assessment = assessment,
                questionsById = questions.associateBy { it.id }
            )
            require(validation.isValid) {
                validation.failureReasonAr.ifBlank { "تعذر تسجيل المحاولة لأن أسئلة التقييم غير مؤهلة." }
            }
        }
        val total = if (questions.isNotEmpty()) questions.size else totalQuestions
        val estimatedPending = questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
        var finalScore = scorePercent
        var finalCorrectCount = correctCount
        var pending = estimatedPending
        var finalized = estimatedPending == 0
        var passed = false

        suspend fun persistAttemptAndAnswers() {
            dao.insertAssessmentAttempt(
                AssessmentAttemptEntity(
                    id = attemptId,
                    assessmentId = assessment.id,
                    assessmentTitle = assessment.title,
                    workspaceId = assessment.workspaceId,
                    correctCount = 0,
                    totalQuestions = total,
                    scorePercent = 0,
                    passed = false,
                    durationSeconds = durationSeconds,
                    earnedXp = 0,
                    completedAt = Instant.now().toString(),
                    userId = safeUserId,
                    proctored = proctored,
                    focusLossCount = focusLossCount,
                    proctoringStatus = proctoringStatus,
                    proctoringNotes = proctoringNotes,
                    gradingStatus = if (estimatedPending > 0) "PENDING_REVIEW" else "FINALIZED",
                    pendingReviewCount = estimatedPending,
                    pendingEarnedXp = earnedXp,
                    passScorePercent = assessment.passScorePercent
                )
            )
            val summary = if (questions.isNotEmpty()) {
                questionGradingService.recordResponses(
                    workspaceId = assessment.workspaceId,
                    userId = safeUserId,
                    questions = questions,
                    answers = answers,
                    sourceMode = "timed_assessment",
                    attemptGroupId = attemptId,
                    assessmentAttemptId = attemptId
                )
            } else {
                ResponseRecordingSummary(0, correctCount.toDouble(), totalQuestions.toDouble(), correctCount)
            }
            pending = summary.pendingReviewCount
            finalized = pending == 0
            finalScore = if (questions.isNotEmpty() && summary.maxPoints > 0.0) {
                QuestionGradingEngine.scorePercent(summary.awardedPoints, summary.maxPoints)
            } else scorePercent
            finalCorrectCount = if (questions.isNotEmpty()) summary.fullyCorrectCount else correctCount
            passed = finalized && finalScore >= assessment.passScorePercent
            dao.updateAssessmentAttemptGrading(
                attemptId = attemptId,
                correctCount = finalCorrectCount,
                scorePercent = finalScore,
                passed = passed,
                finalEarnedXp = if (finalized) earnedXp else 0,
                gradingStatus = if (finalized) "FINALIZED" else "PENDING_REVIEW",
                pendingReviewCount = pending
            )
        }

        if (roomDatabase != null) {
            roomDatabase.withTransaction { persistAttemptAndAnswers() }
        } else {
            persistAttemptAndAnswers()
        }

        val record = AssessmentAttemptRecord(
            id = attemptId,
            assessmentId = assessment.id,
            assessmentTitle = assessment.title,
            workspaceId = assessment.workspaceId,
            correctCount = finalCorrectCount,
            totalQuestions = total,
            scorePercent = finalScore,
            passed = passed,
            durationSeconds = durationSeconds,
            earnedXp = if (finalized) earnedXp else 0,
            completedAt = Instant.now().toString(),
            proctored = proctored,
            focusLossCount = focusLossCount,
            proctoringStatus = proctoringStatus,
            proctoringNotes = proctoringNotes,
            gradingStatus = if (finalized) "FINALIZED" else "PENDING_REVIEW",
            pendingReviewCount = pending
        )
        recordStudyActivity(userId = safeUserId)
        return record
    }

    suspend fun validateAssessmentForLaunch(assessment: AssessmentRecord): ExamLaunchValidationResult {
        val workspaceQuestions = dao.observeQuestionsForWorkspace(assessment.workspaceId)
            .first()
            .map { it.toModel() }
            .associateBy { it.id }
        return LessonQuizSourcePolicy.validateAssessmentForLaunch(
            assessment = assessment,
            questionsById = workspaceQuestions
        )
    }

    suspend fun recordValidatedAssessmentAttempt(
        assessment: AssessmentRecord,
        correctCount: Int,
        totalQuestions: Int,
        scorePercent: Int,
        durationSeconds: Int,
        earnedXp: Int,
        userId: String = LearnerProfile.DEFAULT_USER_ID,
        proctored: Boolean = assessment.proctored,
        focusLossCount: Int = 0,
        proctoringStatus: String = if (assessment.proctored) "CLEAN" else "UNPROCTORED",
        proctoringNotes: String = ""
    ): AssessmentAttemptRecord {
        val validation = validateAssessmentForLaunch(assessment)
        check(validation.isValid) {
            validation.failureReasonAr.ifBlank { "تعذر تسجيل المحاولة لعدم استيفاء سياسة مصدر الأسئلة." }
        }
        return recordAssessmentAttempt(
            assessment = assessment,
            correctCount = correctCount,
            totalQuestions = totalQuestions,
            scorePercent = scorePercent,
            durationSeconds = durationSeconds,
            earnedXp = earnedXp,
            userId = userId,
            proctored = proctored,
            focusLossCount = focusLossCount,
            proctoringStatus = proctoringStatus,
            proctoringNotes = proctoringNotes
        )
    }

    fun observeTeacherNote(workspaceId: String, lesson: LessonRef): Flow<TeacherNoteRecord?> {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        return dao.observeTeacherNote(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey).map { e ->
            e?.let {
                TeacherNoteRecord(
                    workspaceId = it.workspaceId,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    noteText = it.noteText,
                    bookmarked = it.bookmarked,
                    updatedAt = it.updatedAt
                )
            }
        }
    }

    fun observeTeacherNotesForWorkspace(workspaceId: String): Flow<List<TeacherNoteRecord>> {
        if (workspaceId.isBlank()) return flowOf(emptyList())
        return dao.observeTeacherNotesForWorkspace(workspaceId).map { list ->
            list.map { e ->
                TeacherNoteRecord(
                    workspaceId = e.workspaceId,
                    bookKey = e.bookKey,
                    unitKey = e.unitKey,
                    lessonKey = e.lessonKey,
                    noteText = e.noteText,
                    bookmarked = e.bookmarked,
                    updatedAt = e.updatedAt
                )
            }
        }
    }

    suspend fun saveTeacherNote(
        workspaceId: String,
        lesson: LessonRef,
        noteText: String,
        bookmarked: Boolean
    ) {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        dao.upsertTeacherNote(
            TeacherNoteEntity(
                workspaceId = canonicalWs,
                bookKey = lesson.bookKey,
                unitKey = lesson.unitKey,
                lessonKey = lesson.lessonKey,
                noteText = noteText.trim(),
                bookmarked = bookmarked,
                updatedAt = Instant.now().toString()
            )
        )
    }

    suspend fun deleteTeacherNote(workspaceId: String, lesson: LessonRef) {
        val canonicalWs = workspaceId.ifBlank { lesson.workspaceId }.ifBlank { lesson.rootPath }
        if (canonicalWs.isBlank()) return
        dao.deleteTeacherNote(canonicalWs, lesson.bookKey, lesson.unitKey, lesson.lessonKey)
    }

    fun observePromptTemplates(): Flow<List<PromptTemplateRecord>> {
        return dao.observePromptTemplates().map { custom ->
            // The old built-in activity prompt is obsolete. Existing draft records
            // still resolve through TaskType.fromId("interactive"), but this duplicate
            // template must not compete with the unified educational-activities prompt.
            custom.filterNot { it.id == "builtin_interactive_steps" }.map { e ->
                PromptTemplateRecord(
                    id = e.id,
                    title = e.title,
                    task = TaskType.fromId(e.task),
                    instructions = e.instructions,
                    isBuiltIn = e.id.startsWith("builtin_"),
                    responseSchemaJson = e.responseSchemaJson,
                    responseMappingJson = e.responseMappingJson,
                    responseFormat = e.responseFormat,
                    sourceAttachmentMode = e.sourceAttachmentMode,
                    version = e.version
                )
            }
        }
    }

    suspend fun ensureDefaultPromptTemplates() {
        val now = Instant.now().toString()
        dao.insertPromptTemplates(
            DEFAULT_PROMPT_TEMPLATES.map { template ->
                PromptTemplateEntity(
                    id = template.id,
                    title = template.title,
                    task = template.task.id,
                    instructions = template.instructions,
                    createdAt = now,
                    responseSchemaJson = template.responseSchemaJson,
                    responseMappingJson = template.responseMappingJson,
                    responseFormat = template.responseFormat,
                    sourceAttachmentMode = template.sourceAttachmentMode,
                    version = template.version
                )
            }
        )
        val existingById = dao.observePromptTemplates().first().associateBy { it.id }
        DEFAULT_PROMPT_TEMPLATES.forEach { defaultTpl ->
            val current = existingById[defaultTpl.id] ?: return@forEach
            if (current.version <= 1 && (
                    current.title != defaultTpl.title ||
                    current.task != defaultTpl.task.id ||
                    current.instructions != defaultTpl.instructions ||
                    current.responseSchemaJson != defaultTpl.responseSchemaJson ||
                    current.responseMappingJson != defaultTpl.responseMappingJson ||
                    current.responseFormat != defaultTpl.responseFormat ||
                    current.sourceAttachmentMode != defaultTpl.sourceAttachmentMode
                )
            ) {
                dao.syncBuiltInPromptTemplate(
                    templateId = current.id,
                    title = defaultTpl.title,
                    task = defaultTpl.task.id,
                    instructions = defaultTpl.instructions,
                    responseSchemaJson = defaultTpl.responseSchemaJson,
                    responseMappingJson = defaultTpl.responseMappingJson,
                    responseFormat = defaultTpl.responseFormat,
                    sourceAttachmentMode = defaultTpl.sourceAttachmentMode
                )
            }
        }
    }

    suspend fun savePromptTemplate(
        title: String,
        task: TaskType,
        instructions: String,
        responseSchemaJson: String = "",
        responseMappingJson: String = "",
        responseFormat: String = if (responseSchemaJson.isBlank()) "text" else "json",
        sourceAttachmentMode: String = "pdf_native",
        templateId: String? = null
    ) {
        require(responseSchemaJson.isBlank() || runCatching { json.parseToJsonElement(responseSchemaJson).jsonObject }.isSuccess) {
            "مخطط الاستجابة يجب أن يكون JSON object صالحاً."
        }
        require(responseMappingJson.isBlank() || runCatching { json.parseToJsonElement(responseMappingJson).jsonObject }.isSuccess) {
            "خريطة توافق الحقول يجب أن تكون JSON object صالحة."
        }
        if (!templateId.isNullOrBlank()) {
            dao.updatePromptTemplate(
                templateId = templateId,
                title = title.trim(),
                task = task.id,
                instructions = instructions.trim(),
                responseSchemaJson = responseSchemaJson.trim(),
                responseMappingJson = responseMappingJson.trim(),
                responseFormat = responseFormat,
                sourceAttachmentMode = sourceAttachmentMode
            )
            return
        }
        dao.insertPromptTemplate(
            PromptTemplateEntity(
                id = "tpl-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(5)}",
                title = title.trim(),
                task = task.id,
                instructions = instructions.trim(),
                createdAt = Instant.now().toString(),
                responseSchemaJson = responseSchemaJson.trim(),
                responseMappingJson = responseMappingJson.trim(),
                responseFormat = responseFormat,
                sourceAttachmentMode = sourceAttachmentMode
            )
        )
    }

    suspend fun deletePromptTemplate(id: String) {
        dao.deletePromptTemplateById(id)
    }

    private fun DraftEntity.toDraftRecord() = DraftRecord(
        id = id,
        workspaceId = workspaceId,
        grade = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        task = TaskType.fromId(task),
        title = title,
        provider = provider,
        model = model,
        createdAt = createdAt,
        content = content,
        status = status,
        version = version,
        sourcePages = sourcePages,
        sourceHash = sourceHash,
        templateId = templateId,
        templateVersion = templateVersion,
        responseSchemaHash = responseSchemaHash,
        requestFingerprint = requestFingerprint,
        contentHash = contentHash,
        sourcePdfHash = sourcePdfHash,
        promptUsed = promptUsed,
        responseSchemaJson = responseSchemaJson,
        sourceIndexSha256 = sourceIndexSha256,
        targetLearnerId = targetLearnerId
    )

    private fun LessonTextEntity.toModel() = LessonTextRecord(
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        content = content,
        extractionMethod = extractionMethod,
        sourcePages = sourcePages,
        sourcePdfHash = sourcePdfHash,
        sourceIndexSha256 = sourceIndexSha256,
        templateId = templateId,
        promptUsed = promptUsed,
        responseSchemaJson = responseSchemaJson,
        contentHash = contentHash,
        version = version,
        updatedAt = updatedAt,
        extractionStatus = extractionStatus,
        missingPagesJson = missingPagesJson,
        warningsJson = warningsJson,
        sourceType = sourceType,
        chunkCount = chunkCount,
        syncStatus = syncStatus,
        syncError = syncError,
        lastSyncedAt = lastSyncedAt
    )

    private fun QuestionEntity.toModel(): QuestionItem {
        val opts = runCatching { json.decodeFromString<List<String>>(optionsJson) }.getOrDefault(emptyList())
        return QuestionItem(
            id = id,
            workspaceId = workspaceId,
            gradeKey = gradeKey,
            bookKey = bookKey,
            unitKey = unitKey,
            lessonKey = lessonKey,
            lessonTitle = lessonTitle,
            type = QuestionType.fromId(type),
            prompt = prompt,
            options = opts,
            correctAnswer = correctAnswer,
            rationale = rationale,
            difficulty = QuestionDifficulty.fromId(difficulty),
            sourcePages = sourcePages,
            fingerprint = fingerprint,
            reviewed = reviewed,
            createdAt = createdAt,
            conceptTag = conceptTag.ifBlank { lessonTitle },
            draftId = draftId,
            templateId = templateId,
            promptUsed = promptUsed,
            responseSchemaJson = responseSchemaJson,
            sourceIndexSha256 = sourceIndexSha256,
            sourceType = QuestionSourceType.fromId(sourceType),
            includedInLessonPassQuiz = includedInLessonPassQuiz,
            cognitiveLevel = com.example.model.BloomLevel.normalize(cognitiveLevel),
            rubricCriteria = runCatching {
                if (rubricJson.isBlank()) emptyList()
                else json.decodeFromString<List<com.example.model.RubricCriterion>>(rubricJson)
            }.getOrDefault(emptyList())
        )
    }

    private fun QuestionItem.toEntity() = QuestionEntity(
        id = id,
        workspaceId = workspaceId,
        gradeKey = gradeKey,
        bookKey = bookKey,
        unitKey = unitKey,
        lessonKey = lessonKey,
        lessonTitle = lessonTitle,
        type = type.id,
        prompt = prompt,
        optionsJson = json.encodeToString(options),
        correctAnswer = correctAnswer,
        rationale = rationale,
        difficulty = difficulty.id,
        sourcePages = sourcePages,
        fingerprint = fingerprint,
        reviewed = reviewed,
        createdAt = createdAt,
        conceptTag = conceptTag.ifBlank { lessonTitle },
        draftId = draftId,
        templateId = templateId,
        promptUsed = promptUsed,
        responseSchemaJson = responseSchemaJson,
        sourceIndexSha256 = sourceIndexSha256,
        sourceType = sourceType.id,
        includedInLessonPassQuiz = includedInLessonPassQuiz,
        cognitiveLevel = com.example.model.BloomLevel.normalize(cognitiveLevel),
        rubricJson = if (rubricCriteria.isEmpty()) "" else json.encodeToString(rubricCriteria)
    )

    private fun QuestionAttemptEntity.toModel() = QuestionAttemptRecord(
        id = id,
        workspaceId = workspaceId,
        userId = userId,
        questionId = questionId,
        conceptTag = conceptTag,
        selectedAnswer = selectedAnswer,
        isCorrect = isCorrect,
        sourceMode = sourceMode,
        answeredAt = answeredAt
    )

    private fun sha256Full(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun sha256Short(text: String): String? {
        if (text.isBlank()) return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(16)
    }

    private fun WorkspaceIndexEntity.toModel() = WorkspaceIndexRef(
        bookKey = bookKey,
        indexUriOrPath = indexUri,
        indexRelativePath = indexRelativePath,
        manifestUriOrPath = manifestUri,
        manifestRelativePath = manifestRelativePath,
        indexSha256 = indexSha256,
        manifestSha256 = manifestSha256,
        sourceSha256 = sourceSha256,
        indexSchemaVersion = indexSchemaVersion,
        manifestVersion = manifestVersion,
        lastSyncedAt = lastSyncedAt
    )

    private fun WorkspaceUnitEntity.toModel() = WorkspaceUnitRef(
        bookKey = bookKey,
        unitKey = unitKey,
        title = title,
        partKey = partKey,
        sortOrder = sortOrder,
        sourceIndexPath = sourceIndexPath,
        proposedPartKey = proposedPartKey,
        assignmentStatus = assignmentStatus,
        assignmentSource = assignmentSource,
        assignmentEvidence = assignmentEvidence
    )

    private fun BookEntity.toModel() = BookRef(
        bookKey = bookKey,
        editionKey = editionKey,
        title = title,
        subjectKey = subjectKey,
        componentKey = componentKey,
        relativePath = relativePath,
        lessonsCount = lessonsCount,
        coverPath = coverPath,
        sourcePdfPath = sourcePdfPath,
        subjectName = subjectName,
        approvalStatus = approvalStatus,
        requiresReview = requiresReview,
        sourceReviewStatus = sourceReviewStatus,
        schemaVersion = schemaVersion,
        gradeName = gradeName,
        sourceLayout = sourceLayout,
        sourceLayoutEvidence = sourceLayoutEvidence,
        partKey = partKey,
        offset = offset,
        totalPdfPages = totalPdfPages,
        tocPdfPageStart = tocPdfPageStart,
        tocPdfPageEnd = tocPdfPageEnd,
        sourceFileName = sourceFileName,
        sourceSha256 = sourceSha256,
        termKey = termKey
    )

    private fun LessonEntity.toModel(wsId: String) = LessonRef(
        grade = grade,
        rootPath = rootPath,
        bookKey = bookKey,
        bookTitle = bookTitle,
        subjectKey = subjectKey,
        componentKey = componentKey,
        unitKey = unitKey,
        unitTitle = unitTitle,
        lessonKey = lessonKey,
        title = title,
        partKey = partKey,
        pageRange = pageRange,
        workspaceId = wsId,
        interactivePath = interactivePath,
        printedPageRange = printedPageRange,
        printedPageStart = printedPageStart,
        printedPageEnd = printedPageEnd,
        pdfPageStart = pdfPageStart,
        pdfPageEnd = pdfPageEnd,
        sortOrder = sortOrder
    )

    fun openOutputStreamForUri(uri: Uri): OutputStream? {
        return appContext?.contentResolver?.openOutputStream(uri)
    }

    fun readUtf8FromUri(uri: Uri): String? {
        return appContext?.contentResolver?.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
    }

    fun readLearnerPref(prefsName: String, key: String): String? {
        return appContext?.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            ?.getString(key, null)
    }

    fun writeLearnerPrefs(prefsName: String, pairs: Map<String, String>) {
        val prefs = appContext?.getSharedPreferences(prefsName, Context.MODE_PRIVATE) ?: return
        prefs.edit().apply {
            pairs.forEach { (k, v) -> putString(k, v) }
        }.apply()
    }

    fun observeLearners(): Flow<List<LearnerProfile>> =
        dao.observeUsersByRole(UserAccountEntity.ROLE_LEARNER).map { entities ->
            entities.map {
                LearnerProfile(
                    userId = it.userId,
                    displayName = it.displayName,
                    enrolledGradeKey = it.enrolledGradeKey
                )
            }
        }

    fun observeParents(): Flow<List<ParentProfile>> =
        dao.observeUsersByRole(UserAccountEntity.ROLE_PARENT).map { entities ->
            entities.map {
                ParentProfile(
                    userId = it.userId,
                    displayName = it.displayName,
                    isDefault = it.isDefault
                )
            }
        }

    fun observeAllParentLinks(): Flow<Map<String, List<String>>> =
        dao.observeAllParentStudentLinks().map { links ->
            links.groupBy({ it.parentUserId }, { it.studentUserId })
                .mapValues { (_, ids) -> ids.distinct() }
        }

    private suspend fun ensureUserPlaceholderInRoom(
        userId: String,
        role: String,
        fallbackName: String,
        nowIso: String
    ) {
        if (dao.getUserAccount(userId) == null) {
            dao.insertUserAccountIfMissing(
                UserAccountEntity(
                    userId = userId,
                    role = role,
                    displayName = fallbackName,
                    enrolledGradeKey = null,
                    isDefault = (userId == LearnerProfile.DEFAULT_USER_ID || userId == LOCAL_PARENT_ACCOUNT_ID),
                    isActive = true,
                    createdAt = nowIso,
                    updatedAt = nowIso
                )
            )
        }
    }

    suspend fun migrateLegacyUsersAndLinksIfNeeded() = userMigrationMutex.withLock {
        if (userMigrationComplete) return@withLock
        val nowIso = Instant.now().toString()
        val existingLearners = dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_LEARNER)
        val rawLearnersJson = readLearnerPref("edumini_learner_profiles", "profiles_json")
        val legacyLearners = if (!rawLearnersJson.isNullOrBlank()) {
            runCatching { json.decodeFromString<List<LearnerProfile>>(rawLearnersJson) }
                .getOrDefault(emptyList())
                .filter { it.userId.isNotBlank() && it.displayName.isNotBlank() }
        } else emptyList()

        val seededLearners = buildList {
            if (existingLearners.none { it.userId == LearnerProfile.DEFAULT_USER_ID } &&
                legacyLearners.none { it.userId == LearnerProfile.DEFAULT_USER_ID }
            ) {
                add(LearnerProfile.DEFAULT)
            }
            addAll(legacyLearners)
        }.distinctBy { it.userId }

        seededLearners.forEach { profile ->
            if (existingLearners.none { it.userId == profile.userId }) {
                dao.insertUserAccountIfMissing(
                    UserAccountEntity(
                        userId = profile.userId,
                        role = UserAccountEntity.ROLE_LEARNER,
                        displayName = profile.displayName,
                        enrolledGradeKey = profile.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
                        isDefault = profile.userId == LearnerProfile.DEFAULT_USER_ID,
                        isActive = true,
                        createdAt = nowIso,
                        updatedAt = nowIso
                    )
                )
            }
        }

        val existingParents = dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_PARENT)
        if (existingParents.none { it.userId == LOCAL_PARENT_ACCOUNT_ID }) {
            dao.insertUserAccountIfMissing(
                UserAccountEntity(
                    userId = LOCAL_PARENT_ACCOUNT_ID,
                    role = UserAccountEntity.ROLE_PARENT,
                    displayName = ParentProfile.DEFAULT.displayName,
                    isDefault = true,
                    isActive = true,
                    createdAt = nowIso,
                    updatedAt = nowIso
                )
            )
        }

        // Migrate any SharedPreferences parent links idempotently into Room if Room has none for that parent.
        val parentPrefs = appContext?.getSharedPreferences(PARENT_LINKS_PREFS_NAME, Context.MODE_PRIVATE)
        val allLinkKeys = parentPrefs?.all?.keys.orEmpty().filter { it.startsWith("links_") }
        allLinkKeys.forEach { prefKey ->
            val parentId = prefKey.removePrefix("links_").trim()
            if (parentId.isNotBlank()) {
                val roomLinks = dao.getLinkedStudentIdsSnapshot(parentId)
                if (roomLinks.isEmpty()) {
                    val raw = parentPrefs?.getString(prefKey, null)
                    val legacyIds = if (!raw.isNullOrBlank()) {
                        runCatching { json.decodeFromString<List<String>>(raw) }
                            .getOrDefault(emptyList())
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                    } else emptyList()
                    if (legacyIds.isNotEmpty()) {
                        ensureUserPlaceholderInRoom(parentId, UserAccountEntity.ROLE_PARENT, "ولي الأمر", nowIso)
                        legacyIds.forEach { sid ->
                            ensureUserPlaceholderInRoom(sid, UserAccountEntity.ROLE_LEARNER, "طالب", nowIso)
                        }
                        dao.insertParentStudentLinks(
                            legacyIds.map { sid ->
                                ParentStudentLinkEntity(
                                    parentUserId = parentId,
                                    studentUserId = sid,
                                    createdAt = nowIso,
                                    createdBy = "migration"
                                )
                            }
                        )
                    }
                }
            }
        }
        userMigrationComplete = true
    }

    suspend fun syncLearnerProfilesToRoom(profiles: List<LearnerProfile>, activeId: String? = null) {
        val nowIso = Instant.now().toString()
        val normalized = profiles
            .filter { it.userId.isNotBlank() && it.displayName.isNotBlank() }
            .distinctBy { it.userId }
            .let { list ->
                if (list.any { it.userId == LearnerProfile.DEFAULT_USER_ID }) list
                else listOf(LearnerProfile.DEFAULT) + list
            }
        val existingIds = dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_LEARNER).map { it.userId }.toSet()
        val keepIds = normalized.map { it.userId }.toSet()
        (existingIds - keepIds).forEach { removedId ->
            dao.deleteNonDefaultUserAccount(removedId)
        }
        dao.upsertUserAccounts(
            normalized.map { profile ->
                UserAccountEntity(
                    userId = profile.userId,
                    role = UserAccountEntity.ROLE_LEARNER,
                    displayName = profile.displayName,
                    enrolledGradeKey = profile.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
                    isDefault = profile.userId == LearnerProfile.DEFAULT_USER_ID,
                    isActive = true,
                    createdAt = nowIso,
                    updatedAt = nowIso
                )
            }
        )
        val pairs = mutableMapOf("profiles_json" to json.encodeToString(normalized))
        if (!activeId.isNullOrBlank()) {
            pairs["active_learner_id"] = activeId
        }
        writeLearnerPrefs("edumini_learner_profiles", pairs)
    }

    suspend fun ensureParentAccount(
        userId: String,
        displayName: String,
        cloudUid: String? = null,
        isDefault: Boolean = false
    ): ParentProfile {
        val cleanId = userId.trim().ifBlank { LOCAL_PARENT_ACCOUNT_ID }
        val cleanName = displayName.trim().ifBlank { ParentProfile.DEFAULT.displayName }
        val nowIso = Instant.now().toString()
        val existing = dao.getUserAccount(cleanId)
        dao.upsertUserAccount(
            UserAccountEntity(
                userId = cleanId,
                role = UserAccountEntity.ROLE_PARENT,
                displayName = cleanName,
                cloudUid = cloudUid ?: existing?.cloudUid,
                isDefault = isDefault || existing?.isDefault == true || cleanId == LOCAL_PARENT_ACCOUNT_ID,
                isActive = true,
                createdAt = existing?.createdAt ?: nowIso,
                updatedAt = nowIso
            )
        )
        return ParentProfile(
            userId = cleanId,
            displayName = cleanName,
            isDefault = isDefault || cleanId == LOCAL_PARENT_ACCOUNT_ID
        )
    }

    suspend fun createParentAccount(displayName: String): ParentProfile {
        val cleanName = displayName.trim()
        require(cleanName.isNotEmpty()) { "أدخل اسم ولي الأمر." }
        val existing = dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_PARENT)
        val duplicate = existing.firstOrNull { it.displayName.equals(cleanName, ignoreCase = true) }
        if (duplicate != null) {
            return ParentProfile(duplicate.userId, duplicate.displayName, duplicate.isDefault)
        }
        val parentId = "parent_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        return ensureParentAccount(userId = parentId, displayName = cleanName, isDefault = false)
    }

    suspend fun deleteParentAccount(parentUserId: String): Boolean {
        if (parentUserId == LOCAL_PARENT_ACCOUNT_ID) return false
        val deleted = dao.deleteNonDefaultUserAccount(parentUserId)
        if (deleted > 0) {
            appContext?.getSharedPreferences(PARENT_LINKS_PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()?.remove("links_$parentUserId")?.apply()
            _parentLinksVersion.value += 1L
        }
        return deleted > 0
    }

    suspend fun renameParentAccount(parentUserId: String, newDisplayName: String) {
        val cleanName = newDisplayName.trim()
        require(cleanName.isNotEmpty()) { "أدخل اسم ولي الأمر." }
        dao.updateUserDisplayName(parentUserId, cleanName, Instant.now().toString())
    }

    suspend fun getTeacherProfilesSnapshot(): List<TeacherProfile> =
        dao.getUsersByRoleSnapshot(UserAccountEntity.ROLE_TEACHER).map {
            TeacherProfile(userId = it.userId, displayName = it.displayName, assignedGradeKey = it.enrolledGradeKey)
        }

    fun observeTeacherProfiles(): Flow<List<TeacherProfile>> =
        dao.observeUsersByRole(UserAccountEntity.ROLE_TEACHER).map { list ->
            list.map {
                TeacherProfile(userId = it.userId, displayName = it.displayName, assignedGradeKey = it.enrolledGradeKey)
            }
        }

    suspend fun createTeacherAccount(displayName: String, assignedGradeKey: String? = null): TeacherProfile {
        val cleanName = displayName.trim()
        require(cleanName.isNotEmpty()) { "أدخل اسم المعلم." }
        val id = "teacher_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val nowIso = Instant.now().toString()
        val cleanGrade = assignedGradeKey?.trim()?.uppercase(java.util.Locale.ROOT)?.takeIf { it.isNotBlank() }
        dao.upsertUserAccount(
            UserAccountEntity(
                userId = id,
                role = UserAccountEntity.ROLE_TEACHER,
                displayName = cleanName,
                enrolledGradeKey = cleanGrade,
                isDefault = false,
                isActive = true,
                createdAt = nowIso,
                updatedAt = nowIso
            )
        )
        return TeacherProfile(userId = id, displayName = cleanName, assignedGradeKey = cleanGrade)
    }

    suspend fun updateUserProfileDetails(
        userId: String,
        role: String,
        displayName: String,
        gradeKey: String?
    ) {
        val cleanName = displayName.trim()
        require(cleanName.isNotEmpty()) { "الاسم لا يمكن أن يكون فارغاً." }
        val cleanGrade = gradeKey?.trim()?.uppercase(java.util.Locale.ROOT)?.takeIf { it.isNotBlank() }
        dao.updateUserProfile(userId, role, cleanName, cleanGrade, Instant.now().toString())
    }

    suspend fun deleteTeacherAccount(teacherUserId: String): Boolean =
        dao.deleteNonDefaultUserAccount(teacherUserId) > 0

    suspend fun getLinkedStudentIds(parentAccountId: String): List<String> {
        val cleanParent = parentAccountId.trim().ifBlank { return emptyList() }
        migrateLegacyUsersAndLinksIfNeeded()
        val roomLinks = dao.getLinkedStudentIdsSnapshot(cleanParent)
        if (roomLinks.isNotEmpty()) return roomLinks
        val raw = readLearnerPref(PARENT_LINKS_PREFS_NAME, "links_$cleanParent") ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }
            .getOrDefault(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    suspend fun requireParentCanAccessStudent(parentAccountId: String, studentId: String) {
        val cleanParent = parentAccountId.trim()
        val cleanStudent = studentId.trim()
        require(cleanParent.isNotBlank() && cleanStudent.isNotBlank()) {
            "معرّف ولي الأمر أو الطالب غير صالح."
        }
        val allowed = getLinkedStudentIds(cleanParent)
        if (cleanStudent !in allowed) {
            throw SecurityException("غير مصرح لولي الأمر بالوصول إلى بيانات هذا الطالب.")
        }
    }

    suspend fun setLinkedStudentIds(parentAccountId: String, studentIds: List<String>) {
        val cleanParent = parentAccountId.trim().ifBlank { return }
        val cleanStudents = studentIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val nowIso = Instant.now().toString()
        ensureUserPlaceholderInRoom(
            userId = cleanParent,
            role = UserAccountEntity.ROLE_PARENT,
            fallbackName = if (cleanParent == LOCAL_PARENT_ACCOUNT_ID) ParentProfile.DEFAULT.displayName else "ولي الأمر",
            nowIso = nowIso
        )
        cleanStudents.forEach { sid ->
            ensureUserPlaceholderInRoom(
                userId = sid,
                role = UserAccountEntity.ROLE_LEARNER,
                fallbackName = if (sid == LearnerProfile.DEFAULT_USER_ID) LearnerProfile.DEFAULT.displayName else "طالب",
                nowIso = nowIso
            )
        }
        dao.replaceParentStudentLinks(
            cleanParent,
            cleanStudents.map { sid ->
                ParentStudentLinkEntity(
                    parentUserId = cleanParent,
                    studentUserId = sid,
                    createdAt = nowIso,
                    createdBy = "admin"
                )
            }
        )
        writeLearnerPrefs(
            PARENT_LINKS_PREFS_NAME,
            mapOf("links_$cleanParent" to json.encodeToString(cleanStudents))
        )
        _parentLinksVersion.value += 1L
    }

    suspend fun toggleStudentParentLink(parentAccountId: String, studentId: String): List<String> {
        val cleanStudent = studentId.trim()
        if (cleanStudent.isBlank()) return getLinkedStudentIds(parentAccountId)
        val current = getLinkedStudentIds(parentAccountId)
        val updated = if (cleanStudent in current) current - cleanStudent else current + cleanStudent
        setLinkedStudentIds(parentAccountId, updated)
        return updated
    }

    suspend fun getWorkspaceDraftsSnapshot(workspaceId: String, rootPath: String): List<DraftRecord> {
        return dao.observeDraftsForWorkspace(workspaceId, rootPath).first().map { it.toDraftRecord() }
    }

    suspend fun getWorkspaceProgressSnapshot(
        workspaceId: String,
        userId: String = LearnerProfile.DEFAULT_USER_ID
    ): List<LessonProgressEntity> {
        return dao.observeProgressForWorkspace(
            workspaceId,
            userId.ifBlank { LearnerProfile.DEFAULT_USER_ID }
        ).first()
    }

    companion object {
        const val APP_SETTINGS_PREFS_NAME = "edumini_app_settings"
        const val KEY_LESSON_QUIZ_PASS_PERCENT = "lesson_quiz_pass_percent"
        const val PARENT_LINKS_PREFS_NAME = "edumini_parent_links"
        const val LOCAL_PARENT_ACCOUNT_ID = "parent_local"
        const val LESSON_QUIZ_PASS_PERCENT = 90
        const val MIN_LESSON_QUIZ_PASS_PERCENT = 50
        const val MAX_LESSON_QUIZ_PASS_PERCENT = 100
        const val POINTS_LESSON_COMPLETED = 50
        const val POINTS_APPROVED_DRAFT = 20
        const val POINTS_DRAFT_CREATED = 10
        const val POINTS_PUBLISHED_PACKAGE = 25
        const val POINTS_PACKAGE_UPLOADED = 15
        const val POINTS_MAX_PER_LESSON = POINTS_LESSON_COMPLETED + POINTS_APPROVED_DRAFT + POINTS_PUBLISHED_PACKAGE

        val DEFAULT_PROMPT_TEMPLATES = listOf(
            PromptTemplateRecord(
                id = "builtin_scaffolding",
                title = "شرح مبسط مع مثال حياتي",
                task = TaskType.EXPLANATION,
                instructions = "قسّم الشرح إلى 3 خطوات واضحة، أضف مثالاً من الحياة اليومية، واختم بقاعدة ذهبية للحفظ.",
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.EXPLANATION).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_summary",
                title = "ملخص مركّز في نقاط سريعة",
                task = TaskType.SUMMARY,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.SUMMARY).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.SUMMARY).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_objectives",
                title = "الأهداف السلوكية والمفردات المفتاحية",
                task = TaskType.OBJECTIVES,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.OBJECTIVES).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.OBJECTIVES).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_vocab_cards",
                title = "مسرد مصطلحات سياقي",
                task = TaskType.VOCABULARY,
                instructions = "استخرج أهم المصطلحات في جدول منظم: المصطلح، المعنى المبسط، ومثال من سياق الدرس.",
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.VOCABULARY).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_worked_examples",
                title = "أمثلة محلولة خطوة بخطوة",
                task = TaskType.WORKED_EXAMPLES,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.WORKED_EXAMPLES).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.WORKED_EXAMPLES).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_lesson_review",
                title = "مراجعة شاملة وتصحيح المفاهيم",
                task = TaskType.LESSON_REVIEW,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.LESSON_REVIEW).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.LESSON_REVIEW).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_difficulty_adapter",
                title = "مواءمة المستويات (3 مسارات)",
                task = TaskType.DIFFICULTY_ADAPTER,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.DIFFICULTY_ADAPTER).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.DIFFICULTY_ADAPTER).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_bloom_questions",
                title = "أسئلة متدرجة (تذكر/فهم/تطبيق)",
                task = TaskType.QUESTIONS,
                instructions = "وزّع الأسئلة بين مستويات بلوم: سؤال تذكر مباشر، سؤال فهم واستنتاج، وسؤال تطبيقي مع الإجابة والتفسير.",
                isBuiltIn = true,
                responseSchemaJson = "",
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_concepts",
                title = "استخراج المفاهيم",
                task = TaskType.CONCEPTS,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.CONCEPTS).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.CONCEPTS).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_source_questions",
                title = "أسئلة الكتاب الأصلية",
                task = TaskType.SOURCE_QUESTIONS,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.SOURCE_QUESTIONS).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.SOURCE_QUESTIONS).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_interactive_lesson",
                title = "درس تفاعلي شارح",
                task = TaskType.INTERACTIVE_LESSON,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.INTERACTIVE_LESSON).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.INTERACTIVE_LESSON).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_educational_activities",
                title = "استخراج وابتكار الأنشطة",
                task = TaskType.EDUCATIONAL_ACTIVITIES,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.EDUCATIONAL_ACTIVITIES).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.EDUCATIONAL_ACTIVITIES).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_assessment",
                title = "بناء تقييم الدرس",
                task = TaskType.ASSESSMENT,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.ASSESSMENT).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.ASSESSMENT).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_remediation",
                title = "موارد التقوية",
                task = TaskType.REMEDIATION,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.REMEDIATION).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.REMEDIATION).schemaSnippet
            ),
            PromptTemplateRecord(
                id = "builtin_content_review",
                title = "مراجعة صحة المحتوى",
                task = TaskType.CONTENT_REVIEW,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.CONTENT_REVIEW).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.CONTENT_REVIEW).schemaSnippet,
                responseFormat = "json"
            ),
            PromptTemplateRecord(
                id = "builtin_learner_report",
                title = "تقرير المتعلم",
                task = TaskType.LEARNER_REPORT,
                instructions = BookIndexPromptRegistry.blueprintFor(TaskType.LEARNER_REPORT).quickInstructions,
                isBuiltIn = true,
                responseSchemaJson = BookIndexPromptRegistry.blueprintFor(TaskType.LEARNER_REPORT).schemaSnippet
            )
        )
    }
}
