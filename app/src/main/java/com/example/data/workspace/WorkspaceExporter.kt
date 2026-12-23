package com.example.data.workspace

import com.example.data.local.AssessmentAttemptEntity
import com.example.data.local.BookEntity
import com.example.data.local.AssessmentEntity
import com.example.data.local.DraftEntity
import com.example.data.local.LessonProgressEntity
import com.example.data.local.LessonEntity
import com.example.data.local.LessonTextEntity
import com.example.data.local.ParentStudentLinkEntity
import com.example.data.local.PromptTemplateEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionResponseEntity
import com.example.data.local.QuestionConceptEntity
import com.example.data.local.ConceptEntity
import com.example.data.local.ObjectiveConceptEntity
import com.example.data.local.LearningObjectiveEntity
import com.example.data.local.StudyDayEntity
import com.example.data.local.TeacherNoteEntity
import com.example.data.local.WorkspaceEntity
import com.example.data.local.WorkspaceUnitEntity
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.QuestionItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportReceipt(
    val entriesCount: Int,
    val draftsCount: Int,
    val questionsCount: Int
)

@Serializable
data class BackupDraftDto(
    val id: String,
    val workspaceId: String,
    val gradeKey: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val task: String,
    val title: String,
    val provider: String,
    val model: String,
    val createdAt: String,
    val content: String,
    val status: String,
    val version: Int,
    val sourcePages: String? = null,
    val sourceHash: String? = null,
    val templateId: String = "",
    val templateVersion: Int = 1,
    val responseSchemaHash: String = "",
    val requestFingerprint: String = "",
    val contentHash: String = "",
    val sourcePdfHash: String = "",
    val promptUsed: String = "",
    val responseSchemaJson: String = "",
    val sourceIndexSha256: String = "",
    val targetLearnerId: String = ""
)

@Serializable
data class BackupQuestionDto(
    val id: String,
    val workspaceId: String,
    val gradeKey: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val lessonTitle: String,
    val type: String,
    val prompt: String,
    val optionsJson: String,
    val correctAnswer: String,
    val rationale: String,
    val difficulty: String,
    val sourcePages: String? = null,
    val fingerprint: String,
    val reviewed: Boolean,
    val createdAt: String,
    val conceptTag: String = "",
    val draftId: String = "",
    val templateId: String = "",
    val promptUsed: String = "",
    val responseSchemaJson: String = "",
    val sourceIndexSha256: String = "",
    val sourceType: String = "LEGACY_UNKNOWN",
    val includedInLessonPassQuiz: Boolean = false,
    val cognitiveLevel: String = "",
    val rubricJson: String = ""
)

@Serializable
data class BackupLessonTextDto(
    val workspaceId: String,
    val gradeKey: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val lessonTitle: String,
    val content: String,
    val extractionMethod: String = "manual",
    val sourcePages: String? = null,
    val sourcePdfHash: String = "",
    val sourceIndexSha256: String = "",
    val templateId: String = "",
    val promptUsed: String = "",
    val responseSchemaJson: String = "",
    val contentHash: String = "",
    val version: Int = 1,
    val updatedAt: String
)

@Serializable
data class BackupQuestionAttemptDto(
    val id: String,
    val workspaceId: String,
    val userId: String = "learner_default",
    val questionId: String,
    val conceptTag: String,
    val selectedAnswer: String,
    val isCorrect: Boolean,
    val sourceMode: String = "lesson_quiz",
    val answeredAt: String
)

@Serializable
data class BackupConceptDto(
    val id: String,
    val workspaceId: String,
    val conceptKey: String,
    val title: String,
    val description: String,
    val sourceEvidence: String,
    val reviewStatus: String,
    val createdAt: String,
    val approvedAt: String? = null,
    val approvedBy: String? = null
)

@Serializable
data class BackupQuestionConceptDto(
    val workspaceId: String,
    val questionId: String,
    val conceptId: String,
    val approvedAt: String,
    val approvedBy: String
)

@Serializable
data class BackupLearningObjectiveDto(
    val id: String,
    val workspaceId: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val objectiveKey: String,
    val title: String,
    val description: String,
    val performanceIndicator: String,
    val cognitiveLevel: String,
    val sourceEvidence: String,
    val priority: String = "CORE",
    val reviewStatus: String = "DRAFT",
    val createdAt: String,
    val approvedAt: String? = null,
    val approvedBy: String? = null
)

@Serializable
data class BackupObjectiveConceptDto(
    val workspaceId: String,
    val objectiveId: String,
    val conceptId: String,
    val approvedAt: String,
    val approvedBy: String
)

@Serializable
data class BackupQuestionResponseDto(
    val id: String,
    val workspaceId: String,
    val userId: String,
    val questionId: String,
    val attemptGroupId: String,
    val assessmentAttemptId: String? = null,
    val sourceMode: String,
    val responseText: String,
    val conceptIdsSnapshotJson: String,
    val conceptTagSnapshot: String,
    val maxPoints: Double,
    val gradingStatus: String,
    val gradingMode: String = "MANUAL",
    val aiSuggestionJson: String = "",
    val aiSuggestedPoints: Double? = null,
    val aiRequiresManualReview: Boolean = true,
    val awardedPoints: Double? = null,
    val feedback: String = "",
    val gradedBy: String? = null,
    val gradedAt: String? = null,
    val overrideReason: String = "",
    val aiProvider: String = "",
    val aiModel: String = "",
    val aiTemplateVersion: Int = 1,
    val submittedAt: String,
    val updatedAt: String
)

@Serializable
data class BackupAssessmentDto(
    val id: String,
    val workspaceId: String,
    val title: String,
    val kind: String,
    val questionIdsJson: String,
    val timeLimitMinutes: Int,
    val passScorePercent: Int,
    val createdAt: String,
    val proctored: Boolean = false,
    val aiQuestionsOnly: Boolean = true
)

@Serializable
data class BackupAttemptDto(
    val id: String,
    val assessmentId: String,
    val assessmentTitle: String,
    val workspaceId: String,
    val correctCount: Int,
    val totalQuestions: Int,
    val scorePercent: Int,
    val passed: Boolean,
    val durationSeconds: Int,
    val earnedXp: Int,
    val completedAt: String,
    val userId: String = "learner_default",
    val proctored: Boolean = false,
    val focusLossCount: Int = 0,
    val proctoringStatus: String = "UNPROCTORED",
    val proctoringNotes: String = "",
    val gradingStatus: String = "FINALIZED",
    val pendingReviewCount: Int = 0,
    val pendingEarnedXp: Int = 0,
    val passScorePercent: Int = 60
)

@Serializable
data class BackupProgressDto(
    val workspaceId: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val completed: Boolean,
    val pointsEarned: Int,
    val completedAt: String? = null,
    val userId: String = "learner_default"
)

@Serializable
data class BackupStudyDayDto(
    val activityDate: String,
    val actionsCount: Int,
    val lastUpdatedAt: String,
    val userId: String = "learner_default"
)

@Serializable
data class BackupNoteDto(
    val workspaceId: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val noteText: String,
    val bookmarked: Boolean,
    val updatedAt: String
)

@Serializable
data class BackupPromptTemplateDto(
    val id: String,
    val title: String,
    val task: String,
    val instructions: String,
    val createdAt: String,
    val responseSchemaJson: String = "",
    val responseMappingJson: String = "",
    val responseFormat: String = "text",
    val sourceAttachmentMode: String = "pdf_native",
    val version: Int = 1
)

@Serializable
data class BackupLearnerProfileDto(
    val userId: String,
    val displayName: String,
    val enrolledGradeKey: String? = null
)

@Serializable
data class BackupParentProfileDto(
    val userId: String,
    val displayName: String,
    val isDefault: Boolean = false
)

@Serializable
data class BackupParentStudentLinkDto(
    val parentUserId: String,
    val studentUserId: String
)

@Serializable
data class BackupWorkspaceCatalogDto(
    val gradeKey: String,
    val title: String,
    val filesCount: Int,
    val warningsJson: String,
    val importedAt: Long
)

@Serializable
data class BackupBookCatalogDto(
    val bookKey: String,
    val editionKey: String,
    val title: String,
    val subjectKey: String,
    val componentKey: String?,
    val relativePath: String,
    val lessonsCount: Int,
    val subjectName: String?,
    val schemaVersion: String,
    val gradeName: String,
    val sourceLayout: String,
    val sourceLayoutEvidence: String,
    val partKey: String?,
    val offset: Int,
    val approvalStatus: String,
    val requiresReview: Boolean,
    val totalPdfPages: Int,
    val tocPdfPageStart: Int? = null,
    val tocPdfPageEnd: Int? = null,
    val sourceFileName: String?,
    val sourceSha256: String?,
    val sourceReviewStatus: String
)

@Serializable
data class BackupWorkspaceUnitDto(
    val bookKey: String,
    val unitKey: String,
    val title: String,
    val partKey: String?,
    val sortOrder: Int,
    val proposedPartKey: String?,
    val assignmentStatus: String,
    val assignmentSource: String,
    val assignmentEvidence: String
)

@Serializable
data class BackupLessonCatalogDto(
    val grade: String,
    val bookKey: String,
    val bookTitle: String,
    val subjectKey: String,
    val componentKey: String?,
    val unitKey: String,
    val unitTitle: String,
    val lessonKey: String,
    val title: String,
    val partKey: String?,
    val pageRange: String?,
    val printedPageRange: String?,
    val printedPageStart: Int?,
    val printedPageEnd: Int?,
    val pdfPageStart: Int?,
    val pdfPageEnd: Int?,
    val sortOrder: Int
)

@Serializable
data class BackupInteractivePackageDto(
    val id: String,
    val workspaceId: String,
    val gradeKey: String,
    val bookKey: String,
    val unitKey: String,
    val lessonKey: String,
    val kind: String,
    val title: String,
    val rootDir: String = "",
    val entryFile: String,
    val sourcePages: String? = null,
    val version: Int = 1,
    val status: String = "DRAFT",
    val publishedForStudents: Boolean = false,
    val reportJson: String = "",
    val createdAt: String = ""
)

@Serializable
data class BackupWorkspaceIndexDto(
    val workspaceId: String,
    val bookKey: String,
    val indexUri: String = "",
    val indexRelativePath: String,
    val manifestUri: String? = null,
    val manifestRelativePath: String? = null,
    val indexSha256: String,
    val manifestSha256: String? = null,
    val sourceSha256: String? = null,
    val indexSchemaVersion: String? = null,
    val manifestVersion: String? = null,
    val lastSyncedAt: Long = 0L
)

@Serializable
data class BackupCurriculumEntryDto(
    val kind: String,
    val catalogKey: String,
    val canonicalName: String,
    val displayName: String,
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = true
)

@Serializable
data class BackupCurriculumAliasDto(
    val kind: String,
    val normalizedAlias: String,
    val targetKey: String,
    val isBuiltIn: Boolean = false
)

@Serializable
data class BackupCurriculumSubjectComponentDto(
    val subjectKey: String,
    val componentKey: String
)

@Serializable
data class BackupCurriculumGradeSubjectDto(
    val gradeKey: String,
    val subjectKey: String
)

@Serializable
data class BackupCurriculumGradeTermDto(
    val gradeKey: String,
    val termKey: String
)

@Serializable
data class BackupCatalogSeedStateDto(
    val seedKey: String,
    val appliedVersion: Int
)

@Serializable
data class EduMiniBackupBundle(
    val formatVersion: String = "edu-mini-backup-1.8",
    val backupScope: String = "LOCAL_FULL",
    val exportedAt: String = "",
    val workspaceId: String = "",
    val learnerProfiles: List<BackupLearnerProfileDto> = emptyList(),
    val activeLearnerId: String = LearnerProfile.DEFAULT_USER_ID,
    val drafts: List<BackupDraftDto> = emptyList(),
    val questions: List<BackupQuestionDto> = emptyList(),
    val questionAttempts: List<BackupQuestionAttemptDto> = emptyList(),
    val concepts: List<BackupConceptDto> = emptyList(),
    val questionConcepts: List<BackupQuestionConceptDto> = emptyList(),
    val learningObjectives: List<BackupLearningObjectiveDto> = emptyList(),
    val objectiveConcepts: List<BackupObjectiveConceptDto> = emptyList(),
    val questionResponses: List<BackupQuestionResponseDto> = emptyList(),
    val assessments: List<BackupAssessmentDto> = emptyList(),
    val attempts: List<BackupAttemptDto> = emptyList(),
    val progress: List<BackupProgressDto> = emptyList(),
    val teacherNotes: List<BackupNoteDto> = emptyList(),
    val studyDays: List<String> = emptyList(),
    val promptTemplates: List<BackupPromptTemplateDto> = emptyList(),
    val studyDayRecords: List<BackupStudyDayDto> = emptyList(),
    val lessonTexts: List<BackupLessonTextDto> = emptyList(),
    val workspaceCatalog: BackupWorkspaceCatalogDto? = null,
    val books: List<BackupBookCatalogDto> = emptyList(),
    val units: List<BackupWorkspaceUnitDto> = emptyList(),
    val lessons: List<BackupLessonCatalogDto> = emptyList(),
    val parentProfiles: List<BackupParentProfileDto> = emptyList(),
    val parentStudentLinks: List<BackupParentStudentLinkDto> = emptyList(),
    val interactivePackages: List<BackupInteractivePackageDto> = emptyList(),
    val workspaceIndexes: List<BackupWorkspaceIndexDto> = emptyList(),
    val curriculumEntries: List<BackupCurriculumEntryDto> = emptyList(),
    val curriculumAliases: List<BackupCurriculumAliasDto> = emptyList(),
    val curriculumSubjectComponents: List<BackupCurriculumSubjectComponentDto> = emptyList(),
    val curriculumGradeSubjects: List<BackupCurriculumGradeSubjectDto> = emptyList(),
    val curriculumGradeTerms: List<BackupCurriculumGradeTermDto> = emptyList(),
    val catalogSeedStates: List<BackupCatalogSeedStateDto> = emptyList(),
    val lessonQuizPassPercent: Int? = null
)

object WorkspaceExporter {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private data class RecordedArtifact(
        val path: String,
        val bytes: Long,
        val sha256: String
    )

    /**
     * Exports canonical book assets (page images, lesson PDFs and lesson resources)
     * with the Room snapshot. Index/manifest files and duplicate generated records
     * are deliberately omitted; Room owns the catalog and learning records.
     */
    /**
     * Backward-compatible image-only archive used by the legacy image archive flow.
     * New workspace backups must use exportRoomWorkspaceZip so Room remains canonical.
     */
    fun exportWorkspaceImagesZip(
        outputStream: OutputStream,
        workspace: ImportedWorkspace,
        context: android.content.Context
    ): ExportReceipt {
        var entriesCount = 0
        val writtenPaths = HashSet<String>()
        var prefixGrade = false
        ZipOutputStream(outputStream).use { zos ->
            fun writeImage(relativePath: String, input: java.io.InputStream) {
                val normalized = relativePath.replace('\\', '/').trimStart('/')
                val archivePath = prefixGradePath(normalized, workspace.gradeKey, prefixGrade)
                val safePath = WorkspacePathContract.normalizeRelativePath(archivePath)
                if (safePath == null || !isCanonicalPageImagePath(safePath) ||
                    !writtenPaths.add(safePath.lowercase(java.util.Locale.ROOT))
                ) {
                    input.close()
                    return
                }
                zos.putNextEntry(ZipEntry(safePath))
                input.use { it.copyTo(zos, 32 * 1024) }
                zos.closeEntry()
                entriesCount++
            }

            if (UriIO.isContentUri(workspace.rootPath)) {
                val treeUri = android.net.Uri.parse(workspace.rootPath)
                val rootDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                prefixGrade = shouldPrefixSelectedGradeSafRoot(context, treeUri, rootDocId, workspace.gradeKey)
                streamSafTreeIntoZip(context, treeUri, rootDocId, "") { relative, documentUri ->
                    context.contentResolver.openInputStream(documentUri)?.let { writeImage(relative, it) }
                }
            } else {
                val root = File(workspace.rootPath)
                require(root.isDirectory) { "Workspace image root is missing: " + workspace.rootPath }
                val canonicalRoot = root.canonicalPath + File.separator
                val rootPath = root.toPath()
                prefixGrade = shouldPrefixSelectedGradeFileRoot(root, workspace.gradeKey)
                root.walkTopDown().filter { it.isFile }.forEach { file ->
                    require(file.canonicalPath.startsWith(canonicalRoot)) {
                        "Workspace contains a file outside its root: " + file.path
                    }
                    val relative = rootPath.relativize(file.toPath()).toString().replace('\\', '/')
                    writeImage(relative, file.inputStream().buffered())
                }
            }
        }
        require(entriesCount > 0) { "لا توجد صور صفحات في مساحة العمل لتصديرها." }
        return ExportReceipt(entriesCount = entriesCount, draftsCount = 0, questionsCount = 0)
    }

    fun exportRoomWorkspaceZip(
        outputStream: OutputStream,
        workspace: ImportedWorkspace,
        context: android.content.Context,
        fullBackupJson: String
    ): ExportReceipt {
        require(fullBackupJson.isNotBlank()) { "تعذر إنشاء النسخة الاحتياطية لبيانات Room." }
        var entriesCount = 0
        var pageImageCount = 0
        var prefixGrade = false
        val writtenPaths = HashSet<String>()
        ZipOutputStream(outputStream).use { zos ->
            fun writeAsset(relativePath: String, input: java.io.InputStream) {
                val normalized = relativePath.replace('\\', '/').trimStart('/')
                val archivePath = prefixGradePath(normalized, workspace.gradeKey, prefixGrade)
                val fileName = archivePath.substringAfterLast('/').lowercase(java.util.Locale.ROOT)
                val isLessonPdf = archivePath.split('/').any {
                    it.equals("units", ignoreCase = true) || it.equals("lessons", ignoreCase = true)
                }
                val isUnlinkedSourcePdf = fileName.endsWith(".pdf") && !isLessonPdf
                if (!isWorkspaceBookAssetPath(archivePath) || isUnlinkedSourcePdf ||
                    fileName in setOf("index.json", "book_manifest.json", "full_backup.json")
                ) {
                    input.close()
                    return
                }
                val safeArchivePath = requireNotNull(WorkspacePathContract.normalizeRelativePath(archivePath)) {
                    "مسار أصل غير صالح داخل مساحة العمل: " + archivePath
                }
                if (!writtenPaths.add(safeArchivePath.lowercase(java.util.Locale.ROOT))) {
                    input.close()
                    return
                }
                zos.putNextEntry(ZipEntry(safeArchivePath))
                input.use { it.copyTo(zos, 32 * 1024) }
                zos.closeEntry()
                entriesCount++
                if (isCanonicalPageImagePath(safeArchivePath)) pageImageCount++
            }

            if (workspace.rootPath.isNotBlank()) {
                if (UriIO.isContentUri(workspace.rootPath)) {
                    val treeUri = android.net.Uri.parse(workspace.rootPath)
                    val rootDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                    prefixGrade = shouldPrefixSelectedGradeSafRoot(context, treeUri, rootDocId, workspace.gradeKey)
                    streamSafTreeIntoZip(context, treeUri, rootDocId, "") { relative, documentUri ->
                        context.contentResolver.openInputStream(documentUri)?.let {
                            writeAsset(relative, it)
                        }
                    }
                } else {
                    val root = File(workspace.rootPath)
                    if (root.isDirectory) {
                        val canonicalRoot = root.canonicalPath + File.separator
                        val rootPath = root.toPath()
                        prefixGrade = shouldPrefixSelectedGradeFileRoot(root, workspace.gradeKey)
                        root.walkTopDown().filter { it.isFile }.forEach { file ->
                            require(file.canonicalPath.startsWith(canonicalRoot)) {
                                "Workspace contains a file outside its root: " + file.path
                            }
                            val relative = rootPath.relativize(file.toPath()).toString().replace('\\', '/')
                            writeAsset(relative, file.inputStream().buffered())
                        }
                    } else if (workspace.books.isEmpty() && workspace.lessons.isEmpty()) {
                        throw IllegalArgumentException("مجلد مساحة العمل غير موجود: ${workspace.rootPath}")
                    }
                }
            }
            zos.putNextEntry(ZipEntry("full_backup.json"))
            zos.write(fullBackupJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            entriesCount++
        }
        val parsedBackup = runCatching { parseFullBackup(fullBackupJson) }.getOrNull()
        val hasRoomContent = workspace.books.isNotEmpty() ||
            workspace.lessons.isNotEmpty() ||
            (parsedBackup != null && (
                parsedBackup.books.isNotEmpty() ||
                    parsedBackup.lessons.isNotEmpty() ||
                    parsedBackup.drafts.isNotEmpty() ||
                    parsedBackup.questions.isNotEmpty() ||
                    parsedBackup.assessments.isNotEmpty() ||
                    parsedBackup.lessonTexts.isNotEmpty() ||
                    parsedBackup.interactivePackages.isNotEmpty()
                ))
        require(pageImageCount > 0 || hasRoomContent) {
            "لا توجد صور صفحات أو محتوى دراسي في مساحة العمل لتصديرها."
        }
        return ExportReceipt(entriesCount = entriesCount, draftsCount = 0, questionsCount = 0)
    }

    private fun isWorkspaceBookAssetPath(relativePath: String): Boolean {
        val segments = relativePath.replace('\\', '/').trim('/').split('/')
        if (segments.size < 5) return false
        if (BookMetadataMapper.normalizeGradeKey(segments[0]) == null) return false
        if (WorkspacePathContract.normalizeEditionYear(segments[1]) == null) return false
        val partIndex = when {
            segments.getOrNull(3)?.let { it in setOf("P01", "P02", "BOTH") } == true -> 3
            segments.getOrNull(4)?.let { it in setOf("P01", "P02", "BOTH") } == true -> 4
            else -> return false
        }
        return segments.size > partIndex + 1
    }

    private fun isCanonicalPageImagePath(relativePath: String): Boolean {
        val segments = relativePath.replace('\\', '/').trim('/').split('/')
        val fileName = segments.lastOrNull() ?: return false
        val partKey = segments.getOrNull(segments.lastIndex - 1) ?: return false
        return partKey in setOf("P01", "P02", "BOTH") &&
            fileName.matches(Regex("""(?i)(?:cover|[1-9][0-9]*)\.png"""))
    }

    fun exportLegacyWorkspaceZip(
        outputStream: OutputStream,
        workspace: ImportedWorkspace,
        drafts: List<DraftEntity>,
        questions: List<QuestionItem>,
        assessments: List<AssessmentEntity> = emptyList(),
        fullBackupJson: String? = null,
        context: android.content.Context? = null,
        lessonTexts: List<LessonTextEntity> = emptyList()
    ): ExportReceipt {
        val recordedArtifacts = mutableListOf<RecordedArtifact>()
        val writtenPaths = HashSet<String>()

        ZipOutputStream(outputStream).use { zos ->
            fun writeBytesEntry(path: String, data: ByteArray) {
                if (!writtenPaths.add(path)) return
                val hash = sha256(data)
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
                recordedArtifacts.add(RecordedArtifact(path, data.size.toLong(), hash))
            }

            fun writeStreamEntry(path: String, input: java.io.InputStream) {
                if (!writtenPaths.add(path)) {
                    input.close()
                    return
                }
                val digest = MessageDigest.getInstance("SHA-256")
                var countBytes = 0L
                val buf = ByteArray(32 * 1024)
                zos.putNextEntry(ZipEntry(path))
                input.use { stream ->
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        digest.update(buf, 0, read)
                        zos.write(buf, 0, read)
                        countBytes += read
                    }
                }
                zos.closeEntry()
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                recordedArtifacts.add(RecordedArtifact(path, countBytes, hash))
            }

            // Stream source workspace files straight to ZIP without buffering everything in RAM
            if (UriIO.isContentUri(workspace.rootPath) && context != null) {
                val treeUri = android.net.Uri.parse(workspace.rootPath)
                val rootDocId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                val prefixGrade = shouldPrefixSelectedGradeSafRoot(context, treeUri, rootDocId, workspace.gradeKey)
                streamSafTreeIntoZip(context, treeUri, rootDocId, "") { rel, docUri ->
                    context.contentResolver.openInputStream(docUri)?.let { stream ->
                        writeStreamEntry(prefixGradePath(rel, workspace.gradeKey, prefixGrade), stream)
                    }
                }
            } else {
                val workspaceRoot = File(workspace.rootPath)
                require(workspaceRoot.isDirectory) { "Workspace source directory is missing: ${workspace.rootPath}" }
                val rootPath = workspaceRoot.toPath()
                val canonicalWorkspaceRoot = workspaceRoot.canonicalPath + File.separator
                val prefixGrade = shouldPrefixSelectedGradeFileRoot(workspaceRoot, workspace.gradeKey)
                workspaceRoot.walkTopDown().filter { it.isFile }.forEach { file ->
                    require(file.canonicalPath.startsWith(canonicalWorkspaceRoot)) {
                        "Workspace contains a file reference outside its root: ${file.path}"
                    }
                    val relative = rootPath.relativize(file.toPath()).toString().replace('\\', '/')
                    require(!relative.startsWith("../") && !relative.startsWith("/")) { "Unsafe workspace path: $relative" }
                    writeStreamEntry(prefixGradePath(relative, workspace.gradeKey, prefixGrade), file.inputStream().buffered())
                }
            }

            if (!fullBackupJson.isNullOrBlank()) {
                writeBytesEntry("full_backup.json", fullBackupJson.toByteArray(Charsets.UTF_8))
            }

            // 1. Export drafts per lesson
            val draftsByLesson = drafts.groupBy { listOf(it.workspaceId, it.bookKey, it.unitKey, it.lessonKey).joinToString("|") }
            draftsByLesson.forEach { (key, list) ->
                val identity = key.split("|")
                val bookKey = identity.getOrElse(1) { "book" }
                val unitKey = identity.getOrElse(2) { "unit" }
                val lessonKey = identity.getOrElse(3) { "lesson" }
                val orderedDrafts = list.sortedWith(compareBy<DraftEntity> { it.task }.thenBy { it.version })
                orderedDrafts.forEach { draft ->
                    val fileName = "${draft.task.replace('_', '-')}-v${draft.version}.json"
                    val draftPayload = buildJsonObject {
                        put("workspaceId", workspace.workspaceId)
                        put("gradeKey", workspace.gradeKey)
                        put("bookKey", bookKey)
                        put("unitKey", unitKey)
                        put("lessonKey", lessonKey)
                        put("task", draft.task)
                        put("version", draft.version)
                        put("status", draft.status)
                        put("provider", draft.provider)
                        put("model", draft.model)
                        put("sourcePages", draft.sourcePages.orEmpty())
                        put("sourceHash", draft.sourceHash.orEmpty())
                        put("templateId", draft.templateId)
                        put("templateVersion", draft.templateVersion)
                        put("sourceIndexSha256", draft.sourceIndexSha256)
                        put("promptUsed", draft.promptUsed)
                        put("responseSchemaJson", draft.responseSchemaJson)
                        put("createdAt", draft.createdAt)
                        put("content", draft.content)
                    }.toString().toByteArray(Charsets.UTF_8)

                    writeBytesEntry("edu_mini_generated/$bookKey/$unitKey/$lessonKey/$fileName", draftPayload)
                    writeBytesEntry("ai_content/$bookKey/$unitKey/$lessonKey/$fileName", draftPayload)
                }
                val latestByTask = orderedDrafts.groupBy { it.task }.mapValues { (_, versions) ->
                    versions.maxByOrNull { it.version }!!
                }
                latestByTask.forEach { (_, latest) ->
                    val legacyName = when (latest.task) {
                        "interactive", "educational_activities" -> "educational-activities-draft.json"
                        "questions" -> "ai-question-drafts.json"
                        else -> "${latest.task.replace('_', '-')}-draft.json"
                    }
                    val payload = buildJsonObject {
                        put("workspaceId", workspace.workspaceId)
                        put("gradeKey", workspace.gradeKey)
                        put("bookKey", bookKey)
                        put("unitKey", unitKey)
                        put("lessonKey", lessonKey)
                        put("task", latest.task)
                        put("version", latest.version)
                        put("status", latest.status)
                        put("provider", latest.provider)
                        put("model", latest.model)
                        put("sourcePages", latest.sourcePages.orEmpty())
                        put("sourceHash", latest.sourceHash.orEmpty())
                        put("templateId", latest.templateId)
                        put("templateVersion", latest.templateVersion)
                        put("sourceIndexSha256", latest.sourceIndexSha256)
                        put("promptUsed", latest.promptUsed)
                        put("responseSchemaJson", latest.responseSchemaJson)
                        put("createdAt", latest.createdAt)
                        put("content", latest.content)
                    }.toString().toByteArray(Charsets.UTF_8)
                    writeBytesEntry("edu_mini_generated/$bookKey/$unitKey/$lessonKey/$legacyName", payload)
                }
            }

            // 2. Export canonical questions/<unitKey>/<lessonKey>/ai_generated.json
            val questionsByLesson = questions.groupBy { listOf(it.workspaceId, it.bookKey, it.unitKey, it.lessonKey).joinToString("|") }
            questionsByLesson.forEach { (key, qList) ->
                val identity = key.split("|")
                val bookKey = identity.getOrElse(1) { "book" }
                val unitKey = identity.getOrElse(2) { "unit" }
                val lessonKey = identity.getOrElse(3) { "lesson" }
                val qPayload = buildJsonObject {
                    put("workspaceId", identity.firstOrNull().orEmpty())
                    put("bookKey", bookKey)
                    put("unitKey", unitKey)
                    put("lessonKey", lessonKey)
                    put("count", qList.size)
                    put("questions", buildJsonArray {
                        qList.forEach { q ->
                            add(buildJsonObject {
                                put("id", q.id)
                                put("type", q.type.id)
                                put("conceptTag", q.conceptTag)
                                put("prompt", q.prompt)
                                put("options", buildJsonArray {
                                    q.options.forEach { add(JsonPrimitive(it)) }
                                })
                                put("correctAnswer", q.correctAnswer)
                                put("rationale", q.rationale)
                                put("difficulty", q.difficulty.id)
                                put("sourcePages", q.sourcePages.orEmpty())
                                put("fingerprint", q.fingerprint)
                                put("reviewed", q.reviewed)
                                put("draftId", q.draftId)
                                put("templateId", q.templateId)
                                put("sourceIndexSha256", q.sourceIndexSha256)
                                put("sourceType", q.sourceType.id)
                                put("includedInLessonPassQuiz", q.includedInLessonPassQuiz)
                                put("cognitiveLevel", q.cognitiveLevel)
                                put(
                                    "rubricJson",
                                    if (q.rubricCriteria.isEmpty()) "" else json.encodeToString(q.rubricCriteria)
                                )
                                put("promptUsed", q.promptUsed)
                                put("responseSchemaJson", q.responseSchemaJson)
                            })
                        }
                    })
                }.toString().toByteArray(Charsets.UTF_8)
                writeBytesEntry("questions/$bookKey/$unitKey/$lessonKey/ai_generated.json", qPayload)
            }

            // 2b. Export stored lesson texts
            lessonTexts.forEach { lt ->
                val ltPayload = buildJsonObject {
                    put("workspaceId", workspace.workspaceId)
                    put("gradeKey", lt.gradeKey)
                    put("bookKey", lt.bookKey)
                    put("unitKey", lt.unitKey)
                    put("lessonKey", lt.lessonKey)
                    put("lessonTitle", lt.lessonTitle)
                    put("extractionMethod", lt.extractionMethod)
                    put("sourcePages", lt.sourcePages.orEmpty())
                    put("sourcePdfHash", lt.sourcePdfHash)
                    put("sourceIndexSha256", lt.sourceIndexSha256)
                    put("templateId", lt.templateId)
                    put("promptUsed", lt.promptUsed)
                    put("responseSchemaJson", lt.responseSchemaJson)
                    put("contentHash", lt.contentHash)
                    put("version", lt.version)
                    put("updatedAt", lt.updatedAt)
                    put("content", lt.content)
                }.toString().toByteArray(Charsets.UTF_8)
                writeBytesEntry("lesson_texts/${lt.bookKey}/${lt.unitKey}/${lt.lessonKey}/lesson_text.json", ltPayload)
                writeBytesEntry("lesson_texts/${lt.bookKey}/${lt.unitKey}/${lt.lessonKey}/lesson_text.txt", lt.content.toByteArray(Charsets.UTF_8))
            }

            // 3. Export assessments
            if (assessments.isNotEmpty()) {
                val assessmentsPayload = buildJsonObject {
                    put("workspaceId", workspace.workspaceId)
                    put("count", assessments.size)
                    put("assessments", buildJsonArray {
                        assessments.forEach { a ->
                            add(buildJsonObject {
                                put("id", a.id)
                                put("title", a.title)
                                put("kind", a.kind)
                                put("questionIdsJson", a.questionIdsJson)
                                put("timeLimitMinutes", a.timeLimitMinutes)
                                put("passScorePercent", a.passScorePercent)
                                put("createdAt", a.createdAt)
                                put("proctored", a.proctored)
                                put("aiQuestionsOnly", a.aiQuestionsOnly)
                            })
                        }
                    })
                }.toString().toByteArray(Charsets.UTF_8)
                writeBytesEntry("assessments/assessments.json", assessmentsPayload)
            }

            // 4. Write manifest.json last using recorded SHA-256 checksums
            val manifestPayload = buildJsonObject {
                put("formatVersion", "edu-mini-indexer2-1.0")
                put("exportedAt", Instant.now().toString())
                put("workspaceId", workspace.workspaceId)
                put("gradeKey", workspace.gradeKey)
                put("workspaceTitle", workspace.title)
                put("booksCount", workspace.books.size)
                put("lessonsCount", workspace.lessons.size)
                put("draftsCount", drafts.size)
                put("questionsCount", questions.size)
                put("lessonTextsCount", lessonTexts.size)
                put("assessmentsCount", assessments.size)
                put("artifacts", buildJsonArray {
                    recordedArtifacts.forEach { item ->
                        add(buildJsonObject {
                            put("path", item.path)
                            put("bytes", item.bytes)
                            put("sha256", item.sha256)
                        })
                    }
                })
            }
            val manifestBytes = json.encodeToString(manifestPayload).toByteArray(Charsets.UTF_8)
            writeBytesEntry("manifest.json", manifestBytes)
        }

        return ExportReceipt(
            entriesCount = recordedArtifacts.size,
            draftsCount = drafts.size,
            questionsCount = questions.size
        )
    }

    private fun prefixGradePath(relativePath: String, gradeKey: String, shouldPrefix: Boolean): String {
        val normalizedGrade = BookMetadataMapper.normalizeGradeKey(gradeKey) ?: return relativePath
        val safeRelative = relativePath.replace('\\', '/').trimStart('/')
        if (!shouldPrefix || safeRelative.equals(normalizedGrade, ignoreCase = true) ||
            safeRelative.startsWith("$normalizedGrade/", ignoreCase = true)
        ) return safeRelative
        return "$normalizedGrade/$safeRelative"
    }

    private fun shouldPrefixSelectedGradeFileRoot(root: File, gradeKey: String): Boolean {
        val normalizedGrade = BookMetadataMapper.normalizeGradeKey(gradeKey) ?: return false
        val directories = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        val hasYearDirectory = directories.any {
            WorkspacePathContract.normalizeEditionYear(it.name) != null
        }
        val hasGradeDirectory = directories.any {
            BookMetadataMapper.normalizeGradeKey(it.name) == normalizedGrade
        }
        return hasYearDirectory && !hasGradeDirectory
    }

    private fun shouldPrefixSelectedGradeSafRoot(
        context: android.content.Context,
        treeUri: android.net.Uri,
        rootDocumentId: String,
        gradeKey: String
    ): Boolean {
        val normalizedGrade = BookMetadataMapper.normalizeGradeKey(gradeKey) ?: return false
        val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocumentId)
        val projection = arrayOf(
            android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val directoryNames = runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIndex = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                buildList {
                    while (cursor.moveToNext()) {
                        val name = if (nameIndex >= 0) cursor.getString(nameIndex) else continue
                        val mime = if (mimeIndex >= 0) cursor.getString(mimeIndex).orEmpty() else ""
                        if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) add(name)
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
        val hasYearDirectory = directoryNames.any {
            WorkspacePathContract.normalizeEditionYear(it) != null
        }
        val hasGradeDirectory = directoryNames.any {
            BookMetadataMapper.normalizeGradeKey(it) == normalizedGrade
        }
        return hasYearDirectory && !hasGradeDirectory
    }

    private fun streamSafTreeIntoZip(
        context: android.content.Context,
        treeUri: android.net.Uri,
        parentDocId: String,
        parentRel: String,
        onFile: (relativePath: String, documentUri: android.net.Uri) -> Unit
    ) {
        val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else continue
                    if (name.startsWith(".")) continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val rel = if (parentRel.isBlank()) name else "$parentRel/$name"
                    if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                        streamSafTreeIntoZip(context, treeUri, docId, rel, onFile)
                    } else {
                        onFile(rel, android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    }
                }
            }
        }
    }

    fun serializeFullBackup(
        workspaceId: String,
        drafts: List<DraftEntity>,
        questions: List<QuestionEntity>,
        assessments: List<AssessmentEntity>,
        attempts: List<AssessmentAttemptEntity>,
        progress: List<LessonProgressEntity>,
        notes: List<TeacherNoteEntity>,
        studyDays: List<StudyDayEntity>,
        templates: List<PromptTemplateEntity>,
        questionAttempts: List<com.example.data.local.QuestionAttemptEntity> = emptyList(),
        concepts: List<ConceptEntity> = emptyList(),
        questionConcepts: List<QuestionConceptEntity> = emptyList(),
        learningObjectives: List<LearningObjectiveEntity> = emptyList(),
        objectiveConcepts: List<ObjectiveConceptEntity> = emptyList(),
        questionResponses: List<QuestionResponseEntity> = emptyList(),
        learnerProfiles: List<LearnerProfile> = emptyList(),
        activeLearnerId: String = LearnerProfile.DEFAULT_USER_ID,
        lessonTexts: List<LessonTextEntity> = emptyList(),
        workspace: WorkspaceEntity? = null,
        books: List<BookEntity> = emptyList(),
        units: List<WorkspaceUnitEntity> = emptyList(),
        lessons: List<LessonEntity> = emptyList(),
        backupScope: String = "LOCAL_FULL",
        parentProfiles: List<ParentProfile> = emptyList(),
        parentStudentLinks: List<ParentStudentLinkEntity> = emptyList(),
        interactivePackages: List<com.example.data.local.InteractivePackageEntity> = emptyList(),
        workspaceIndexes: List<com.example.data.local.WorkspaceIndexEntity> = emptyList(),
        curriculumEntries: List<com.example.data.local.CurriculumCatalogEntryEntity> = emptyList(),
        curriculumAliases: List<com.example.data.local.CurriculumCatalogAliasEntity> = emptyList(),
        curriculumSubjectComponents: List<com.example.data.local.CurriculumSubjectComponentEntity> = emptyList(),
        curriculumGradeSubjects: List<com.example.data.local.CurriculumGradeSubjectEntity> = emptyList(),
        curriculumGradeTerms: List<com.example.data.local.CurriculumGradeTermEntity> = emptyList(),
        catalogSeedStates: List<com.example.data.local.CatalogSeedStateEntity> = emptyList(),
        lessonQuizPassPercent: Int? = null
    ): String {
        require(backupScope in setOf("LOCAL_FULL", "WORKSPACE")) {
            "نطاق النسخة الاحتياطية غير معروف: " + backupScope
        }
        val includeDeviceScopedState = backupScope == "LOCAL_FULL"
        val bundle = EduMiniBackupBundle(
            backupScope = backupScope,
            exportedAt = Instant.now().toString(),
            workspaceId = workspaceId,
            learnerProfiles = if (includeDeviceScopedState) learnerProfiles.distinctBy { it.userId }.map {
                BackupLearnerProfileDto(
                    userId = it.userId,
                    displayName = it.displayName,
                    enrolledGradeKey = it.enrolledGradeKey
                )
            } else emptyList(),
            activeLearnerId = if (includeDeviceScopedState) activeLearnerId else LearnerProfile.DEFAULT_USER_ID,
            parentProfiles = if (includeDeviceScopedState) parentProfiles.distinctBy { it.userId }.map {
                BackupParentProfileDto(
                    userId = it.userId,
                    displayName = it.displayName,
                    isDefault = it.isDefault
                )
            } else emptyList(),
            parentStudentLinks = if (includeDeviceScopedState) parentStudentLinks.distinctBy {
                it.parentUserId to it.studentUserId
            }.map {
                BackupParentStudentLinkDto(
                    parentUserId = it.parentUserId,
                    studentUserId = it.studentUserId
                )
            } else emptyList(),
            drafts = drafts.map {
                BackupDraftDto(
                    id = it.id,
                    workspaceId = it.workspaceId,
                    gradeKey = it.gradeKey,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    task = it.task,
                    title = it.title,
                    provider = it.provider,
                    model = it.model,
                    createdAt = it.createdAt,
                    content = it.content,
                    status = it.status,
                    version = it.version,
                    sourcePages = it.sourcePages,
                    sourceHash = it.sourceHash,
                    templateId = it.templateId,
                    templateVersion = it.templateVersion,
                    responseSchemaHash = it.responseSchemaHash,
                    requestFingerprint = it.requestFingerprint,
                    contentHash = it.contentHash,
                    sourcePdfHash = it.sourcePdfHash,
                    promptUsed = it.promptUsed,
                    responseSchemaJson = it.responseSchemaJson,
                    sourceIndexSha256 = it.sourceIndexSha256,
                    targetLearnerId = it.targetLearnerId
                )
            },
            questions = questions.map {
                BackupQuestionDto(
                    id = it.id,
                    workspaceId = it.workspaceId,
                    gradeKey = it.gradeKey,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    lessonTitle = it.lessonTitle,
                    type = it.type,
                    prompt = it.prompt,
                    optionsJson = it.optionsJson,
                    correctAnswer = it.correctAnswer,
                    rationale = it.rationale,
                    difficulty = it.difficulty,
                    sourcePages = it.sourcePages,
                    fingerprint = it.fingerprint,
                    reviewed = it.reviewed,
                    createdAt = it.createdAt,
                    conceptTag = it.conceptTag,
                    draftId = it.draftId,
                    templateId = it.templateId,
                    promptUsed = it.promptUsed,
                    responseSchemaJson = it.responseSchemaJson,
                    sourceIndexSha256 = it.sourceIndexSha256,
                    sourceType = it.sourceType,
                    includedInLessonPassQuiz = it.includedInLessonPassQuiz,
                    cognitiveLevel = it.cognitiveLevel,
                    rubricJson = it.rubricJson
                )
            },
            questionAttempts = questionAttempts.map {
                BackupQuestionAttemptDto(
                    id = it.id,
                    workspaceId = it.workspaceId,
                    userId = it.userId,
                    questionId = it.questionId,
                    conceptTag = it.conceptTag,
                    selectedAnswer = it.selectedAnswer,
                    isCorrect = it.isCorrect,
                    sourceMode = it.sourceMode,
                    answeredAt = it.answeredAt
                )
            },
            concepts = concepts.map {
                BackupConceptDto(
                    id = it.id, workspaceId = it.workspaceId, conceptKey = it.conceptKey,
                    title = it.title, description = it.description, sourceEvidence = it.sourceEvidence,
                    reviewStatus = it.reviewStatus, createdAt = it.createdAt,
                    approvedAt = it.approvedAt, approvedBy = it.approvedBy
                )
            },
            questionConcepts = questionConcepts.map {
                BackupQuestionConceptDto(
                    workspaceId = it.workspaceId, questionId = it.questionId,
                    conceptId = it.conceptId, approvedAt = it.approvedAt, approvedBy = it.approvedBy
                )
            },
            learningObjectives = learningObjectives.map {
                BackupLearningObjectiveDto(
                    id = it.id, workspaceId = it.workspaceId, bookKey = it.bookKey,
                    unitKey = it.unitKey, lessonKey = it.lessonKey, objectiveKey = it.objectiveKey,
                    title = it.title, description = it.description,
                    performanceIndicator = it.performanceIndicator, cognitiveLevel = it.cognitiveLevel,
                    sourceEvidence = it.sourceEvidence, priority = it.priority, reviewStatus = it.reviewStatus,
                    createdAt = it.createdAt, approvedAt = it.approvedAt, approvedBy = it.approvedBy
                )
            },
            objectiveConcepts = objectiveConcepts.map {
                BackupObjectiveConceptDto(
                    workspaceId = it.workspaceId, objectiveId = it.objectiveId,
                    conceptId = it.conceptId, approvedAt = it.approvedAt, approvedBy = it.approvedBy
                )
            },
            questionResponses = questionResponses.map {
                BackupQuestionResponseDto(
                    id = it.id, workspaceId = it.workspaceId, userId = it.userId,
                    questionId = it.questionId, attemptGroupId = it.attemptGroupId,
                    assessmentAttemptId = it.assessmentAttemptId, sourceMode = it.sourceMode,
                    responseText = it.responseText, conceptIdsSnapshotJson = it.conceptIdsSnapshotJson,
                    conceptTagSnapshot = it.conceptTagSnapshot, maxPoints = it.maxPoints,
                    gradingStatus = it.gradingStatus, gradingMode = it.gradingMode,
                    aiSuggestionJson = it.aiSuggestionJson, aiSuggestedPoints = it.aiSuggestedPoints,
                    aiRequiresManualReview = it.aiRequiresManualReview, awardedPoints = it.awardedPoints,
                    feedback = it.feedback, gradedBy = it.gradedBy, gradedAt = it.gradedAt,
                    overrideReason = it.overrideReason, aiProvider = it.aiProvider, aiModel = it.aiModel,
                    aiTemplateVersion = it.aiTemplateVersion, submittedAt = it.submittedAt, updatedAt = it.updatedAt
                )
            },
            assessments = assessments.map {
                BackupAssessmentDto(
                    id = it.id,
                    workspaceId = it.workspaceId,
                    title = it.title,
                    kind = it.kind,
                    questionIdsJson = it.questionIdsJson,
                    timeLimitMinutes = it.timeLimitMinutes,
                    passScorePercent = it.passScorePercent,
                    createdAt = it.createdAt,
                    proctored = it.proctored,
                    aiQuestionsOnly = it.aiQuestionsOnly
                )
            },
            attempts = attempts.map {
                BackupAttemptDto(
                    id = it.id,
                    assessmentId = it.assessmentId,
                    assessmentTitle = it.assessmentTitle,
                    workspaceId = it.workspaceId,
                    correctCount = it.correctCount,
                    totalQuestions = it.totalQuestions,
                    scorePercent = it.scorePercent,
                    passed = it.passed,
                    durationSeconds = it.durationSeconds,
                    earnedXp = it.earnedXp,
                    completedAt = it.completedAt,
                    userId = it.userId,
                    proctored = it.proctored,
                    focusLossCount = it.focusLossCount,
                    proctoringStatus = it.proctoringStatus,
                    proctoringNotes = it.proctoringNotes,
                    gradingStatus = it.gradingStatus,
                    pendingReviewCount = it.pendingReviewCount,
                    pendingEarnedXp = it.pendingEarnedXp,
                    passScorePercent = it.passScorePercent
                )
            },
            progress = progress.map {
                BackupProgressDto(
                    workspaceId = it.workspaceId,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    completed = it.completed,
                    pointsEarned = it.pointsEarned,
                    completedAt = it.completedAt,
                    userId = it.userId
                )
            },
            teacherNotes = notes.map {
                BackupNoteDto(
                    workspaceId = it.workspaceId,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    noteText = it.noteText,
                    bookmarked = it.bookmarked,
                    updatedAt = it.updatedAt
                )
            },
            studyDays = if (includeDeviceScopedState) studyDays.map { it.activityDate }.distinct() else emptyList(),
            promptTemplates = if (includeDeviceScopedState) templates.map {
                BackupPromptTemplateDto(
                    id = it.id,
                    title = it.title,
                    task = it.task,
                    instructions = it.instructions,
                    createdAt = it.createdAt,
                    responseSchemaJson = it.responseSchemaJson,
                    responseMappingJson = it.responseMappingJson,
                    responseFormat = it.responseFormat,
                    sourceAttachmentMode = it.sourceAttachmentMode,
                    version = it.version
                )
            } else emptyList(),
            studyDayRecords = if (includeDeviceScopedState) studyDays.map {
                BackupStudyDayDto(
                    activityDate = it.activityDate,
                    actionsCount = it.actionsCount,
                    lastUpdatedAt = it.lastUpdatedAt,
                    userId = it.userId
                )
            } else emptyList(),
            lessonTexts = lessonTexts.map {
                BackupLessonTextDto(
                    workspaceId = it.workspaceId,
                    gradeKey = it.gradeKey,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    lessonTitle = it.lessonTitle,
                    content = it.content,
                    extractionMethod = it.extractionMethod,
                    sourcePages = it.sourcePages,
                    sourcePdfHash = it.sourcePdfHash,
                    sourceIndexSha256 = it.sourceIndexSha256,
                    templateId = it.templateId,
                    promptUsed = it.promptUsed,
                    responseSchemaJson = it.responseSchemaJson,
                    contentHash = it.contentHash,
                    version = it.version,
                    updatedAt = it.updatedAt
                )
            },
            workspaceCatalog = workspace?.let {
                BackupWorkspaceCatalogDto(
                    gradeKey = it.gradeKey,
                    title = it.title,
                    filesCount = it.filesCount,
                    warningsJson = it.warningsJson,
                    importedAt = it.importedAt
                )
            },
            books = books.map {
                BackupBookCatalogDto(
                    bookKey = it.bookKey,
                    editionKey = it.editionKey,
                    title = it.title,
                    subjectKey = it.subjectKey,
                    componentKey = it.componentKey,
                    relativePath = it.relativePath,
                    lessonsCount = it.lessonsCount,
                    subjectName = it.subjectName,
                    schemaVersion = it.schemaVersion,
                    gradeName = it.gradeName,
                    sourceLayout = it.sourceLayout,
                    sourceLayoutEvidence = it.sourceLayoutEvidence,
                    partKey = it.partKey,
                    offset = it.offset,
                    approvalStatus = it.approvalStatus,
                    requiresReview = it.requiresReview,
                    totalPdfPages = it.totalPdfPages,
                    tocPdfPageStart = it.tocPdfPageStart,
                    tocPdfPageEnd = it.tocPdfPageEnd,
                    sourceFileName = it.sourceFileName,
                    sourceSha256 = it.sourceSha256,
                    sourceReviewStatus = it.sourceReviewStatus
                )
            },
            units = units.map {
                BackupWorkspaceUnitDto(
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    title = it.title,
                    partKey = it.partKey,
                    sortOrder = it.sortOrder,
                    proposedPartKey = it.proposedPartKey,
                    assignmentStatus = it.assignmentStatus,
                    assignmentSource = it.assignmentSource,
                    assignmentEvidence = it.assignmentEvidence
                )
            },
            lessons = lessons.map {
                BackupLessonCatalogDto(
                    grade = it.grade,
                    bookKey = it.bookKey,
                    bookTitle = it.bookTitle,
                    subjectKey = it.subjectKey,
                    componentKey = it.componentKey,
                    unitKey = it.unitKey,
                    unitTitle = it.unitTitle,
                    lessonKey = it.lessonKey,
                    title = it.title,
                    partKey = it.partKey,
                    pageRange = it.pageRange,
                    printedPageRange = it.printedPageRange,
                    printedPageStart = it.printedPageStart,
                    printedPageEnd = it.printedPageEnd,
                    pdfPageStart = it.pdfPageStart,
                    pdfPageEnd = it.pdfPageEnd,
                    sortOrder = it.sortOrder
                )
            },
            interactivePackages = interactivePackages.map {
                BackupInteractivePackageDto(
                    id = it.id,
                    workspaceId = it.workspaceId,
                    gradeKey = it.gradeKey,
                    bookKey = it.bookKey,
                    unitKey = it.unitKey,
                    lessonKey = it.lessonKey,
                    kind = it.kind,
                    title = it.title,
                    rootDir = it.rootDir,
                    entryFile = it.entryFile,
                    sourcePages = it.sourcePages,
                    version = it.version,
                    status = it.status,
                    publishedForStudents = it.publishedForStudents,
                    reportJson = it.reportJson,
                    createdAt = it.createdAt
                )
            },
            workspaceIndexes = workspaceIndexes.map {
                BackupWorkspaceIndexDto(
                    workspaceId = it.workspaceId,
                    bookKey = it.bookKey,
                    indexUri = it.indexUri,
                    indexRelativePath = it.indexRelativePath,
                    manifestUri = it.manifestUri,
                    manifestRelativePath = it.manifestRelativePath,
                    indexSha256 = it.indexSha256,
                    manifestSha256 = it.manifestSha256,
                    sourceSha256 = it.sourceSha256,
                    indexSchemaVersion = it.indexSchemaVersion,
                    manifestVersion = it.manifestVersion,
                    lastSyncedAt = it.lastSyncedAt
                )
            },
            curriculumEntries = if (includeDeviceScopedState) curriculumEntries.map {
                BackupCurriculumEntryDto(
                    kind = it.kind,
                    catalogKey = it.catalogKey,
                    canonicalName = it.canonicalName,
                    displayName = it.displayName,
                    isEnabled = it.isEnabled,
                    isBuiltIn = it.isBuiltIn
                )
            } else emptyList(),
            curriculumAliases = if (includeDeviceScopedState) curriculumAliases.map {
                BackupCurriculumAliasDto(
                    kind = it.kind,
                    normalizedAlias = it.normalizedAlias,
                    targetKey = it.targetKey,
                    isBuiltIn = it.isBuiltIn
                )
            } else emptyList(),
            curriculumSubjectComponents = if (includeDeviceScopedState) curriculumSubjectComponents.map {
                BackupCurriculumSubjectComponentDto(
                    subjectKey = it.subjectKey,
                    componentKey = it.componentKey
                )
            } else emptyList(),
            curriculumGradeSubjects = if (includeDeviceScopedState) curriculumGradeSubjects.map {
                BackupCurriculumGradeSubjectDto(
                    gradeKey = it.gradeKey,
                    subjectKey = it.subjectKey
                )
            } else emptyList(),
            curriculumGradeTerms = if (includeDeviceScopedState) curriculumGradeTerms.map {
                BackupCurriculumGradeTermDto(
                    gradeKey = it.gradeKey,
                    termKey = it.termKey
                )
            } else emptyList(),
            catalogSeedStates = if (includeDeviceScopedState) catalogSeedStates.map {
                BackupCatalogSeedStateDto(
                    seedKey = it.seedKey,
                    appliedVersion = it.appliedVersion
                )
            } else emptyList(),
            lessonQuizPassPercent = if (includeDeviceScopedState) lessonQuizPassPercent else null
        )
        return json.encodeToString(bundle)
    }

    fun parseFullBackup(rawJson: String): EduMiniBackupBundle {
        return json.decodeFromString<EduMiniBackupBundle>(rawJson)
    }

    private fun sha256(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}
