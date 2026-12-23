package com.example.data.local

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val workspaceId: String,
    val gradeKey: String,
    val rootPath: String,
    val title: String,
    val filesCount: Int,
    val warningsJson: String,
    val importedAt: Long
)

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["workspaceId"]),
        Index(name = "index_books_workspaceId_bookKey", value = ["workspaceId", "bookKey"], unique = true),
        Index(name = "index_books_workspaceId_editionKey", value = ["workspaceId", "editionKey"])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val workspaceId: String,
    val bookKey: String,
    val editionKey: String,
    val title: String,
    val subjectKey: String,
    val componentKey: String?,
    val relativePath: String,
    val lessonsCount: Int,
    val coverPath: String? = null,
    val sourcePdfPath: String? = null,
    val subjectName: String? = null,
    @ColumnInfo(defaultValue = "'edu.book_index.v2'") val schemaVersion: String = "edu.book_index.v2",
    @ColumnInfo(defaultValue = "''") val gradeName: String = "",
    @ColumnInfo(defaultValue = "'UNKNOWN'") val sourceLayout: String = "UNKNOWN",
    @ColumnInfo(defaultValue = "''") val sourceLayoutEvidence: String = "",
    val partKey: String? = null,
    // Existing books migrate with offset 0 because their original page mapping is unknown.
    // New approved intake drafts use the contract default (+1) and persist it explicitly.
    @ColumnInfo(defaultValue = "0") val offset: Int = 1,
    @ColumnInfo(defaultValue = "'LEGACY_UNVERIFIED'") val approvalStatus: String = "LEGACY_UNVERIFIED",
    @ColumnInfo(defaultValue = "1") val requiresReview: Boolean = true,
    @ColumnInfo(defaultValue = "0") val totalPdfPages: Int = 0,
    @ColumnInfo(defaultValue = "NULL") val tocPdfPageStart: Int? = null,
    @ColumnInfo(defaultValue = "NULL") val tocPdfPageEnd: Int? = null,
    val sourceFileName: String? = null,
    val sourceSha256: String? = null,
    @ColumnInfo(defaultValue = "'UNKNOWN'") val sourceReviewStatus: String = "UNKNOWN",
    @ColumnInfo(name = "term_key", defaultValue = "NULL") val termKey: String? = null
)

@Entity(
    tableName = "lessons",
    indices = [
        Index(value = ["workspaceId", "bookKey"]),
        Index(
            name = "index_lessons_workspaceId_bookKey_unitKey_lessonKey",
            value = ["workspaceId", "bookKey", "unitKey", "lessonKey"],
            unique = true
        ),
        Index(
            name = "idx_lessons_workspace_book_unit_sort",
            value = ["workspaceId", "bookKey", "unitKey", "sort_order"]
        )
    ]
)
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val workspaceId: String,
    val grade: String,
    val rootPath: String,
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
    @ColumnInfo(name = "interactive_path") val interactivePath: String? = null,
    @ColumnInfo(name = "printed_page_range") val printedPageRange: String? = null,
    @ColumnInfo(name = "printed_page_start") val printedPageStart: Int? = null,
    @ColumnInfo(name = "printed_page_end") val printedPageEnd: Int? = null,
    @ColumnInfo(name = "pdf_page_start") val pdfPageStart: Int? = null,
    @ColumnInfo(name = "pdf_page_end") val pdfPageEnd: Int? = null,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0
)

@Entity(
    tableName = "workspace_indexes",
    primaryKeys = ["workspace_id", "book_key"]
)
data class WorkspaceIndexEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "index_uri") val indexUri: String,
    @ColumnInfo(name = "index_relative_path") val indexRelativePath: String,
    @ColumnInfo(name = "manifest_uri") val manifestUri: String?,
    @ColumnInfo(name = "manifest_relative_path") val manifestRelativePath: String?,
    @ColumnInfo(name = "index_sha256") val indexSha256: String,
    @ColumnInfo(name = "manifest_sha256") val manifestSha256: String?,
    @ColumnInfo(name = "source_sha256") val sourceSha256: String? = null,
    @ColumnInfo(name = "index_schema_version") val indexSchemaVersion: String?,
    @ColumnInfo(name = "manifest_version") val manifestVersion: String?,
    @ColumnInfo(name = "last_synced_at") val lastSyncedAt: Long
)

@Entity(
    tableName = "workspace_units",
    primaryKeys = ["workspace_id", "book_key", "unit_key"],
    indices = [Index(name = "idx_workspace_units_part", value = ["workspace_id", "book_key", "part_key"])]
)
data class WorkspaceUnitEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "part_key") val partKey: String?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "source_index_path") val sourceIndexPath: String,
    @ColumnInfo(name = "proposed_part_key") val proposedPartKey: String? = null,
    @ColumnInfo(name = "assignment_status", defaultValue = "'need_review'") val assignmentStatus: String = "need_review",
    @ColumnInfo(name = "assignment_source", defaultValue = "'LEGACY_UNVERIFIED'") val assignmentSource: String = "LEGACY_UNVERIFIED",
    @ColumnInfo(name = "assignment_evidence", defaultValue = "''") val assignmentEvidence: String = ""
)

@Entity(
    tableName = "generation_drafts",
    indices = [
        Index(
            name = "idx_drafts_lesson",
            value = ["workspace_id", "book_key", "unit_key", "lesson_key", "created_at"]
        )
    ]
)
data class DraftEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "task") val task: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "provider") val provider: String,
    @ColumnInfo(name = "model") val model: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "content") val content: String,
    @ColumnInfo(name = "status") val status: String = "DRAFT",
    @ColumnInfo(name = "version") val version: Int = 1,
    @ColumnInfo(name = "source_pages") val sourcePages: String? = null,
    @ColumnInfo(name = "source_hash") val sourceHash: String? = null,
    @ColumnInfo(name = "template_id", defaultValue = "''") val templateId: String = "",
    @ColumnInfo(name = "template_version", defaultValue = "1") val templateVersion: Int = 1,
    @ColumnInfo(name = "response_schema_hash", defaultValue = "''") val responseSchemaHash: String = "",
    @ColumnInfo(name = "request_fingerprint", defaultValue = "''") val requestFingerprint: String = "",
    @ColumnInfo(name = "content_hash", defaultValue = "''") val contentHash: String = "",
    @ColumnInfo(name = "source_pdf_hash", defaultValue = "''") val sourcePdfHash: String = "",
    @ColumnInfo(name = "prompt_used", defaultValue = "''") val promptUsed: String = "",
    @ColumnInfo(name = "response_schema_json", defaultValue = "''") val responseSchemaJson: String = "",
    @ColumnInfo(name = "source_index_sha256", defaultValue = "''") val sourceIndexSha256: String = "",
    @ColumnInfo(name = "target_learner_id", defaultValue = "''") val targetLearnerId: String = ""
)

@Entity(
    tableName = "interactive_packages",
    indices = [
        Index(
            name = "idx_packages_lesson",
            value = ["workspace_id", "book_key", "unit_key", "lesson_key", "version"]
        )
    ]
)
data class InteractivePackageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "root_dir") val rootDir: String,
    @ColumnInfo(name = "entry_file") val entryFile: String,
    @ColumnInfo(name = "source_pages") val sourcePages: String?,
    @ColumnInfo(name = "version") val version: Int,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "published_for_students") val publishedForStudents: Boolean,
    @ColumnInfo(name = "report_json") val reportJson: String,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "generation_runs",
    indices = [Index(name = "idx_runs_created", value = ["created_at"])]
)
data class GenerationRunEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "task") val task: String,
    @ColumnInfo(name = "provider_label") val providerLabel: String,
    @ColumnInfo(name = "model") val model: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "error_summary") val errorSummary: String?,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 0L,
    @ColumnInfo(name = "tokens_used") val tokensUsed: Int = 0
)

@Entity(
    tableName = "lesson_progress",
    primaryKeys = ["workspace_id", "book_key", "unit_key", "lesson_key", "user_id"],
    indices = [Index(name = "idx_lesson_progress_ws_user", value = ["workspace_id", "user_id"])]
)
data class LessonProgressEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "completed") val completed: Boolean = false,
    @ColumnInfo(name = "points_earned") val pointsEarned: Int = 0,
    @ColumnInfo(name = "completed_at") val completedAt: String? = null,
    @ColumnInfo(name = "user_id", defaultValue = "'learner_default'") val userId: String = "learner_default"
)

@Entity(tableName = "study_days", primaryKeys = ["activity_date", "user_id"], indices = [Index(name = "idx_study_days_user_date", value = ["user_id", "activity_date"])])
data class StudyDayEntity(
    @ColumnInfo(name = "activity_date") val activityDate: String,
    @ColumnInfo(name = "actions_count") val actionsCount: Int = 1,
    @ColumnInfo(name = "last_updated_at") val lastUpdatedAt: String,
    @ColumnInfo(name = "user_id", defaultValue = "'learner_default'") val userId: String = "learner_default"
)

@Entity(
    tableName = "questions",
    indices = [
        Index(
            name = "idx_questions_workspace_lesson",
            value = ["workspace_id", "book_key", "unit_key", "lesson_key"]
        )
    ]
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "lesson_title") val lessonTitle: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "prompt") val prompt: String,
    @ColumnInfo(name = "options_json") val optionsJson: String,
    @ColumnInfo(name = "correct_answer") val correctAnswer: String,
    @ColumnInfo(name = "rationale") val rationale: String,
    @ColumnInfo(name = "difficulty") val difficulty: String,
    @ColumnInfo(name = "source_pages") val sourcePages: String?,
    @ColumnInfo(name = "fingerprint") val fingerprint: String,
    @ColumnInfo(name = "reviewed") val reviewed: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "concept_tag") val conceptTag: String = "",
    @ColumnInfo(name = "draft_id", defaultValue = "''") val draftId: String = "",
    @ColumnInfo(name = "template_id", defaultValue = "''") val templateId: String = "",
    @ColumnInfo(name = "prompt_used", defaultValue = "''") val promptUsed: String = "",
    @ColumnInfo(name = "response_schema_json", defaultValue = "''") val responseSchemaJson: String = "",
    @ColumnInfo(name = "source_index_sha256", defaultValue = "''") val sourceIndexSha256: String = "",
    @ColumnInfo(name = "source_type", defaultValue = "'LEGACY_UNKNOWN'") val sourceType: String = "LEGACY_UNKNOWN",
    @ColumnInfo(name = "included_in_lesson_pass_quiz", defaultValue = "0") val includedInLessonPassQuiz: Boolean = false,
    @ColumnInfo(name = "cognitive_level", defaultValue = "''") val cognitiveLevel: String = "",
    @ColumnInfo(name = "rubric_json", defaultValue = "''") val rubricJson: String = ""
)

@Entity(
    tableName = "lesson_texts",
    primaryKeys = ["workspace_id", "book_key", "unit_key", "lesson_key"],
    indices = [Index(name = "idx_lesson_texts_ws", value = ["workspace_id"])]
)
data class LessonTextEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "lesson_title") val lessonTitle: String,
    @ColumnInfo(name = "content") val content: String,
    @ColumnInfo(name = "extraction_method", defaultValue = "'manual'") val extractionMethod: String = "manual",
    @ColumnInfo(name = "source_pages") val sourcePages: String? = null,
    @ColumnInfo(name = "source_pdf_hash", defaultValue = "''") val sourcePdfHash: String = "",
    @ColumnInfo(name = "source_index_sha256", defaultValue = "''") val sourceIndexSha256: String = "",
    @ColumnInfo(name = "template_id", defaultValue = "''") val templateId: String = "",
    @ColumnInfo(name = "prompt_used", defaultValue = "''") val promptUsed: String = "",
    @ColumnInfo(name = "response_schema_json", defaultValue = "''") val responseSchemaJson: String = "",
    @ColumnInfo(name = "content_hash", defaultValue = "''") val contentHash: String = "",
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int = 1,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "extraction_status", defaultValue = "'COMPLETE'") val extractionStatus: String = "COMPLETE",
    @ColumnInfo(name = "missing_pages_json", defaultValue = "'[]'") val missingPagesJson: String = "[]",
    @ColumnInfo(name = "warnings_json", defaultValue = "'[]'") val warningsJson: String = "[]",
    @ColumnInfo(name = "source_type", defaultValue = "'WORKSPACE_IMAGES'") val sourceType: String = "WORKSPACE_IMAGES",
    @ColumnInfo(name = "chunk_count", defaultValue = "0") val chunkCount: Int = 0,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: String = "LOCAL_ONLY",
    @ColumnInfo(name = "sync_error", defaultValue = "''") val syncError: String = "",
    @ColumnInfo(name = "last_synced_at", defaultValue = "''") val lastSyncedAt: String = ""
)

@Entity(
    tableName = "lesson_text_chunks",
    primaryKeys = ["workspace_id", "book_key", "unit_key", "lesson_key", "chunk_index"],
    indices = [
        Index(
            name = "idx_lesson_text_chunks_lesson",
            value = ["workspace_id", "book_key", "unit_key", "lesson_key", "chunk_index"]
        )
    ]
)
data class LessonTextChunkEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "chunk_index") val chunkIndex: Int,
    @ColumnInfo(name = "heading", defaultValue = "''") val heading: String = "",
    @ColumnInfo(name = "content") val content: String,
    @ColumnInfo(name = "content_hash", defaultValue = "''") val contentHash: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(name = "idx_sync_outbox_status", value = ["status", "updated_at"]),
        Index(name = "idx_sync_outbox_entity", value = ["entity_type", "entity_id"])
    ]
)
data class SyncOutboxEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "operation") val operation: String,
    @ColumnInfo(name = "workspace_id", defaultValue = "''") val workspaceId: String = "",
    @ColumnInfo(name = "payload_ref", defaultValue = "''") val payloadRef: String = "",
    @ColumnInfo(name = "status", defaultValue = "'PENDING'") val status: String = "PENDING",
    @ColumnInfo(name = "retry_count", defaultValue = "0") val retryCount: Int = 0,
    @ColumnInfo(name = "last_error", defaultValue = "''") val lastError: String = "",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "question_attempts",
    indices = [
        Index(
            name = "idx_q_attempts_ws_question",
            value = ["workspace_id", "question_id", "answered_at"]
        ),
        Index(
            name = "idx_q_attempts_ws_concept",
            value = ["workspace_id", "concept_tag"]
        ),
        Index(
            name = "idx_q_attempts_ws_user",
            value = ["workspace_id", "user_id", "answered_at"]
        )
    ]
)
data class QuestionAttemptEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "user_id") val userId: String = "learner_default",
    @ColumnInfo(name = "question_id") val questionId: String,
    @ColumnInfo(name = "concept_tag") val conceptTag: String,
    @ColumnInfo(name = "selected_answer") val selectedAnswer: String,
    @ColumnInfo(name = "is_correct") val isCorrect: Boolean,
    @ColumnInfo(name = "source_mode") val sourceMode: String = "lesson_quiz",
    @ColumnInfo(name = "answered_at") val answeredAt: String
)

@Entity(
    tableName = "assessments",
    indices = [Index(name = "idx_assessments_ws", value = ["workspace_id"])]
)
data class AssessmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "question_ids_json") val questionIdsJson: String,
    @ColumnInfo(name = "time_limit_minutes") val timeLimitMinutes: Int,
    @ColumnInfo(name = "pass_score_percent") val passScorePercent: Int,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "proctored", defaultValue = "0") val proctored: Boolean = false,
    @ColumnInfo(name = "ai_questions_only", defaultValue = "1") val aiQuestionsOnly: Boolean = true
)

@Entity(
    tableName = "assessment_attempts",
    indices = [
        Index(name = "idx_attempts_ws", value = ["workspace_id", "completed_at"]),
        Index(name = "idx_attempts_ws_user", value = ["workspace_id", "user_id", "completed_at"])
    ]
)
data class AssessmentAttemptEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "assessment_id") val assessmentId: String,
    @ColumnInfo(name = "assessment_title") val assessmentTitle: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "correct_count") val correctCount: Int,
    @ColumnInfo(name = "total_questions") val totalQuestions: Int,
    @ColumnInfo(name = "score_percent") val scorePercent: Int,
    @ColumnInfo(name = "passed") val passed: Boolean,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Int,
    @ColumnInfo(name = "earned_xp") val earnedXp: Int,
    @ColumnInfo(name = "completed_at") val completedAt: String,
    @ColumnInfo(name = "user_id", defaultValue = "'learner_default'") val userId: String = "learner_default",
    @ColumnInfo(name = "proctored", defaultValue = "0") val proctored: Boolean = false,
    @ColumnInfo(name = "focus_loss_count", defaultValue = "0") val focusLossCount: Int = 0,
    @ColumnInfo(name = "proctoring_status", defaultValue = "'UNPROCTORED'") val proctoringStatus: String = "UNPROCTORED",
    @ColumnInfo(name = "proctoring_notes", defaultValue = "''") val proctoringNotes: String = "",
    @ColumnInfo(name = "grading_status", defaultValue = "'FINALIZED'") val gradingStatus: String = "FINALIZED",
    @ColumnInfo(name = "pending_review_count", defaultValue = "0") val pendingReviewCount: Int = 0,
    @ColumnInfo(name = "pending_earned_xp", defaultValue = "0") val pendingEarnedXp: Int = 0,
    @ColumnInfo(name = "pass_score_percent", defaultValue = "60") val passScorePercent: Int = 60
)

@Entity(
    tableName = "teacher_notes",
    primaryKeys = ["workspace_id", "book_key", "unit_key", "lesson_key"]
)
data class TeacherNoteEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "note_text") val noteText: String,
    @ColumnInfo(name = "bookmarked") val bookmarked: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(tableName = "prompt_templates")
data class PromptTemplateEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "task") val task: String,
    @ColumnInfo(name = "instructions") val instructions: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "response_schema_json", defaultValue = "''") val responseSchemaJson: String = "",
    @ColumnInfo(name = "response_mapping_json", defaultValue = "''") val responseMappingJson: String = "",
    @ColumnInfo(name = "response_format", defaultValue = "'text'") val responseFormat: String = "text",
    @ColumnInfo(name = "source_attachment_mode", defaultValue = "'pdf_native'") val sourceAttachmentMode: String = "pdf_native",
    @ColumnInfo(name = "version", defaultValue = "1") val version: Int = 1
)

@Entity(
    tableName = "concepts",
    indices = [
        Index(name = "idx_concepts_workspace", value = ["workspace_id"]),
        Index(name = "idx_concepts_workspace_key", value = ["workspace_id", "concept_key"], unique = true)
    ]
)
data class ConceptEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "concept_key") val conceptKey: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "source_evidence") val sourceEvidence: String,
    @ColumnInfo(name = "review_status", defaultValue = "'DRAFT'") val reviewStatus: String = "DRAFT",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "approved_at") val approvedAt: String? = null,
    @ColumnInfo(name = "approved_by") val approvedBy: String? = null
)

@Entity(
    tableName = "question_concepts",
    primaryKeys = ["question_id", "concept_id"],
    indices = [
        Index(name = "idx_question_concepts_workspace", value = ["workspace_id"]),
        Index(name = "idx_question_concepts_concept", value = ["concept_id"])
    ]
)
data class QuestionConceptEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "question_id") val questionId: String,
    @ColumnInfo(name = "concept_id") val conceptId: String,
    @ColumnInfo(name = "approved_at") val approvedAt: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String
)

@Entity(
    tableName = "learning_objectives",
    indices = [
        Index(name = "idx_learning_objectives_lesson", value = ["workspace_id", "book_key", "unit_key", "lesson_key"]),
        Index(name = "idx_learning_objectives_lesson_key", value = ["workspace_id", "book_key", "unit_key", "lesson_key", "objective_key"], unique = true)
    ]
)
data class LearningObjectiveEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "unit_key") val unitKey: String,
    @ColumnInfo(name = "lesson_key") val lessonKey: String,
    @ColumnInfo(name = "objective_key") val objectiveKey: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "performance_indicator") val performanceIndicator: String,
    @ColumnInfo(name = "cognitive_level") val cognitiveLevel: String,
    @ColumnInfo(name = "source_evidence") val sourceEvidence: String,
    @ColumnInfo(name = "priority", defaultValue = "'CORE'") val priority: String = "CORE",
    @ColumnInfo(name = "review_status", defaultValue = "'DRAFT'") val reviewStatus: String = "DRAFT",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "approved_at") val approvedAt: String? = null,
    @ColumnInfo(name = "approved_by") val approvedBy: String? = null
)

@Entity(
    tableName = "objective_concepts",
    primaryKeys = ["objective_id", "concept_id"],
    indices = [
        Index(name = "idx_objective_concepts_workspace", value = ["workspace_id"]),
        Index(name = "idx_objective_concepts_concept", value = ["concept_id"])
    ]
)
data class ObjectiveConceptEntity(
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "objective_id") val objectiveId: String,
    @ColumnInfo(name = "concept_id") val conceptId: String,
    @ColumnInfo(name = "approved_at") val approvedAt: String,
    @ColumnInfo(name = "approved_by") val approvedBy: String
)

@Entity(
    tableName = "question_responses",
    indices = [
        Index(name = "idx_question_responses_workspace_status", value = ["workspace_id", "grading_status", "submitted_at"]),
        Index(name = "idx_question_responses_user", value = ["workspace_id", "user_id", "submitted_at"]),
        Index(name = "idx_question_responses_assessment", value = ["assessment_attempt_id"]),
        Index(name = "idx_question_responses_attempt_question", value = ["attempt_group_id", "question_id"], unique = true)
    ]
)
data class QuestionResponseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "question_id") val questionId: String,
    @ColumnInfo(name = "attempt_group_id") val attemptGroupId: String,
    @ColumnInfo(name = "assessment_attempt_id") val assessmentAttemptId: String? = null,
    @ColumnInfo(name = "source_mode") val sourceMode: String,
    @ColumnInfo(name = "response_text") val responseText: String,
    @ColumnInfo(name = "concept_ids_snapshot_json") val conceptIdsSnapshotJson: String,
    @ColumnInfo(name = "concept_tag_snapshot") val conceptTagSnapshot: String,
    @ColumnInfo(name = "max_points") val maxPoints: Double,
    @ColumnInfo(name = "grading_status") val gradingStatus: String,
    @ColumnInfo(name = "grading_mode") val gradingMode: String = "MANUAL",
    @ColumnInfo(name = "ai_suggestion_json") val aiSuggestionJson: String = "",
    @ColumnInfo(name = "ai_suggested_points") val aiSuggestedPoints: Double? = null,
    @ColumnInfo(name = "ai_requires_manual_review", defaultValue = "1") val aiRequiresManualReview: Boolean = true,
    @ColumnInfo(name = "awarded_points") val awardedPoints: Double? = null,
    @ColumnInfo(name = "feedback") val feedback: String = "",
    @ColumnInfo(name = "graded_by") val gradedBy: String? = null,
    @ColumnInfo(name = "graded_at") val gradedAt: String? = null,
    @ColumnInfo(name = "override_reason") val overrideReason: String = "",
    @ColumnInfo(name = "ai_provider") val aiProvider: String = "",
    @ColumnInfo(name = "ai_model") val aiModel: String = "",
    @ColumnInfo(name = "ai_template_version") val aiTemplateVersion: Int = 1,
    @ColumnInfo(name = "submitted_at") val submittedAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "user_accounts",
    indices = [
        Index(name = "idx_user_accounts_role", value = ["role"]),
        Index(name = "idx_user_accounts_grade", value = ["enrolled_grade_key"])
    ]
)
data class UserAccountEntity(
    @PrimaryKey @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "role") val role: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "enrolled_grade_key") val enrolledGradeKey: String? = null,
    @ColumnInfo(name = "cloud_uid") val cloudUid: String? = null,
    @ColumnInfo(name = "is_default", defaultValue = "0") val isDefault: Boolean = false,
    @ColumnInfo(name = "is_active", defaultValue = "1") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
) {
    companion object {
        const val ROLE_LEARNER = "LEARNER"
        const val ROLE_TEACHER = "TEACHER"
        const val ROLE_PARENT = "PARENT"
        const val ROLE_ADMIN = "ADMIN"
    }
}

@Entity(
    tableName = "parent_student_links",
    primaryKeys = ["parent_user_id", "student_user_id"],
    foreignKeys = [
        ForeignKey(
            entity = UserAccountEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["parent_user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UserAccountEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["student_user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(name = "idx_parent_links_parent", value = ["parent_user_id"]),
        Index(name = "idx_parent_links_student", value = ["student_user_id"])
    ]
)
data class ParentStudentLinkEntity(
    @ColumnInfo(name = "parent_user_id") val parentUserId: String,
    @ColumnInfo(name = "student_user_id") val studentUserId: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "created_by", defaultValue = "'admin'") val createdBy: String = "admin"
)

data class WorkspaceCatalogGraph(
    val workspace: WorkspaceEntity,
    val books: List<BookEntity>,
    val lessons: List<LessonEntity>,
    val indexes: List<WorkspaceIndexEntity>,
    val units: List<WorkspaceUnitEntity>
)

@Dao
interface EduMiniDao {
    @Query("SELECT * FROM workspaces ORDER BY importedAt DESC LIMIT 1")
    fun observeLatestWorkspace(): Flow<WorkspaceEntity?>

    @Query("SELECT * FROM workspaces ORDER BY importedAt DESC")
    fun observeAllWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE workspaceId = :workspaceId LIMIT 1")
    fun observeWorkspaceById(workspaceId: String): Flow<WorkspaceEntity?>

    @Query("SELECT * FROM books WHERE workspaceId = :workspaceId ORDER BY rowId ASC")
    fun observeBooksForWorkspace(workspaceId: String): Flow<List<BookEntity>>

    @Query("SELECT * FROM lessons WHERE workspaceId = :workspaceId ORDER BY rowId ASC")
    fun observeLessonsForWorkspace(workspaceId: String): Flow<List<LessonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: WorkspaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<BookEntity>)

    @Query("SELECT * FROM books WHERE workspaceId = :workspaceId")
    suspend fun getBooksForWorkspaceSnapshot(workspaceId: String): List<BookEntity>

    @Query("DELETE FROM books WHERE rowId = :rowId")
    suspend fun deleteBookByRowId(rowId: Long)

    @Query("DELETE FROM lessons WHERE rowId = :rowId")
    suspend fun deleteLessonByRowId(rowId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Transaction
    suspend fun saveWorkspaceGraph(
        workspace: WorkspaceEntity,
        books: List<BookEntity>,
        lessons: List<LessonEntity>
    ) {
        insertWorkspace(workspace)
        insertBooks(books)
        insertLessons(lessons)
    }

    @Query("DELETE FROM workspace_indexes WHERE workspace_id = :workspaceId")
    suspend fun deleteWorkspaceIndexes(workspaceId: String)

    @Query("DELETE FROM workspace_units WHERE workspace_id = :workspaceId")
    suspend fun deleteWorkspaceUnits(workspaceId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspaceIndexes(indexes: List<WorkspaceIndexEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspaceUnits(units: List<WorkspaceUnitEntity>)

    @Transaction
    suspend fun syncDirectWorkspaceCatalog(
        workspace: WorkspaceEntity,
        books: List<BookEntity>,
        lessons: List<LessonEntity>,
        indexes: List<WorkspaceIndexEntity>,
        units: List<WorkspaceUnitEntity>
    ) {
        // Reject ambiguous input instead of silently dropping duplicate catalog rows.
        // This protects Room restore/import from masking conflicting book or lesson records.
        require(books.map { it.bookKey }.distinct().size == books.size) {
            "الحزمة تحتوي هويات كتب مكررة داخل مساحة العمل."
        }
        require(lessons.map { Triple(it.bookKey, it.unitKey, it.lessonKey) }.distinct().size == lessons.size) {
            "الحزمة تحتوي هويات دروس مكررة داخل الكتاب أو الوحدة."
        }
        require(units.map { it.bookKey to it.unitKey }.distinct().size == units.size) {
            "الحزمة تحتوي هويات وحدات مكررة داخل الكتاب."
        }
        require(indexes.map { it.bookKey }.distinct().size == indexes.size) {
            "الحزمة تحتوي أكثر من سجل فهرس للكتاب نفسه."
        }

        insertWorkspace(workspace)

        // Keep stable Room row IDs for identities that still exist in the refreshed index.
        val existingBooks = getBooksForWorkspaceSnapshot(workspace.workspaceId)
        val incomingBooks = books
        val incomingBookKeys = incomingBooks.map { it.bookKey }.toSet()
        existingBooks.filterNot { it.bookKey in incomingBookKeys }.forEach {
            deleteBookByRowId(it.rowId)
        }
        val existingBooksByKey = existingBooks.associateBy { it.bookKey }
        val stableBooks = incomingBooks.map { incoming ->
            existingBooksByKey[incoming.bookKey]?.let { existing ->
                incoming.copy(
                    rowId = existing.rowId,
                    tocPdfPageStart = existing.tocPdfPageStart,
                    tocPdfPageEnd = existing.tocPdfPageEnd
                )
            } ?: incoming
        }

        val existingLessons = getLessonsForWorkspaceSnapshot(workspace.workspaceId)
        val incomingLessons = lessons
        val incomingLessonKeys = incomingLessons.map {
            Triple(it.bookKey, it.unitKey, it.lessonKey)
        }.toSet()
        existingLessons.filterNot {
            Triple(it.bookKey, it.unitKey, it.lessonKey) in incomingLessonKeys
        }.forEach {
            deleteLessonByRowId(it.rowId)
        }
        val existingLessonsByKey = existingLessons.associateBy {
            Triple(it.bookKey, it.unitKey, it.lessonKey)
        }
        val stableLessons = incomingLessons.map { incoming ->
            val key = Triple(incoming.bookKey, incoming.unitKey, incoming.lessonKey)
            existingLessonsByKey[key]?.let { incoming.copy(rowId = it.rowId) } ?: incoming
        }

        if (stableBooks.isNotEmpty()) insertBooks(stableBooks)
        if (stableLessons.isNotEmpty()) insertLessons(stableLessons)

        deleteWorkspaceIndexes(workspace.workspaceId)
        deleteWorkspaceUnits(workspace.workspaceId)
        if (indexes.isNotEmpty()) insertWorkspaceIndexes(indexes)
        if (units.isNotEmpty()) insertWorkspaceUnits(units)
    }

    @Transaction
    suspend fun syncDirectWorkspaceCatalogBatch(graphs: List<WorkspaceCatalogGraph>) {
        graphs.forEach { graph ->
            syncDirectWorkspaceCatalog(
                workspace = graph.workspace,
                books = graph.books,
                lessons = graph.lessons,
                indexes = graph.indexes,
                units = graph.units
            )
        }
    }

    @Query("SELECT * FROM workspace_indexes WHERE workspace_id = :workspaceId ORDER BY book_key")
    fun observeWorkspaceIndexes(workspaceId: String): Flow<List<WorkspaceIndexEntity>>

    @Query("SELECT * FROM workspace_indexes WHERE workspace_id = :workspaceId AND book_key = :bookKey LIMIT 1")
    suspend fun getWorkspaceIndexForBook(workspaceId: String, bookKey: String): WorkspaceIndexEntity?

    @Query("SELECT * FROM workspace_units WHERE workspace_id = :workspaceId ORDER BY book_key, sort_order")
    fun observeWorkspaceUnits(workspaceId: String): Flow<List<WorkspaceUnitEntity>>

    @Query("SELECT * FROM workspaces WHERE workspaceId = :workspaceId LIMIT 1")
    suspend fun getWorkspaceByIdSnapshot(workspaceId: String): WorkspaceEntity?

    @Query("SELECT * FROM books WHERE workspaceId = :workspaceId AND bookKey = :bookKey LIMIT 1")
    suspend fun getBookSnapshot(workspaceId: String, bookKey: String): BookEntity?

    @Query("UPDATE books SET tocPdfPageStart = :startPage, tocPdfPageEnd = :endPage WHERE workspaceId = :workspaceId AND bookKey = :bookKey")
    suspend fun updateBookTocPageRange(workspaceId: String, bookKey: String, startPage: Int, endPage: Int): Int

    @Query("SELECT * FROM workspace_units WHERE workspace_id = :workspaceId AND book_key = :bookKey ORDER BY sort_order ASC")
    suspend fun getWorkspaceUnitsForBookSnapshot(workspaceId: String, bookKey: String): List<WorkspaceUnitEntity>

    @Query("SELECT * FROM lessons WHERE workspaceId = :workspaceId AND bookKey = :bookKey ORDER BY sort_order ASC, rowId ASC")
    suspend fun getLessonsForBookSnapshot(workspaceId: String, bookKey: String): List<LessonEntity>

    @Query("DELETE FROM workspace_units WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteWorkspaceUnitsForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM lessons WHERE workspaceId = :workspaceId AND bookKey = :bookKey")
    suspend fun deleteLessonsForBook(workspaceId: String, bookKey: String)

    @Transaction
    suspend fun upsertApprovedBookCatalog(
        workspace: WorkspaceEntity,
        book: BookEntity,
        units: List<WorkspaceUnitEntity>,
        lessons: List<LessonEntity>,
        indexEntity: WorkspaceIndexEntity? = null
    ) {
        insertWorkspace(workspace)
        val existingBook = getBookSnapshot(workspace.workspaceId, book.bookKey)
        val bookToSave = if (existingBook != null) {
            book.copy(
                rowId = if (book.rowId == 0L) existingBook.rowId else book.rowId,
                tocPdfPageStart = existingBook.tocPdfPageStart,
                tocPdfPageEnd = existingBook.tocPdfPageEnd
            )
        } else {
            book
        }
        insertBooks(listOf(bookToSave))

        deleteWorkspaceUnitsForBook(workspace.workspaceId, book.bookKey)
        if (units.isNotEmpty()) {
            insertWorkspaceUnits(units)
        }

        val existingLessons = getLessonsForBookSnapshot(workspace.workspaceId, book.bookKey)
            .associateBy { Triple(it.bookKey, it.unitKey, it.lessonKey) }
        deleteLessonsForBook(workspace.workspaceId, book.bookKey)
        if (lessons.isNotEmpty()) {
            val stableLessons = lessons.map { incoming ->
                val key = Triple(incoming.bookKey, incoming.unitKey, incoming.lessonKey)
                existingLessons[key]?.let { incoming.copy(rowId = it.rowId) } ?: incoming
            }
            insertLessons(stableLessons)
        }

        if (indexEntity != null) {
            insertWorkspaceIndexes(listOf(indexEntity))
        }
    }

    @Query(
        """
        SELECT * FROM lesson_texts
        WHERE (workspace_id = :workspaceId OR workspace_id = :legacyRootPath)
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        ORDER BY updated_at DESC
        LIMIT 1
        """
    )
    fun observeLessonText(
        workspaceId: String,
        legacyRootPath: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Flow<LessonTextEntity?>

    @Query(
        """
        SELECT * FROM lesson_texts
        WHERE (workspace_id = :workspaceId OR workspace_id = :legacyRootPath)
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        ORDER BY updated_at DESC
        LIMIT 1
        """
    )
    suspend fun getLessonTextSnapshot(
        workspaceId: String,
        legacyRootPath: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): LessonTextEntity?

    @Query("SELECT * FROM lesson_texts WHERE workspace_id = :workspaceId OR workspace_id = :legacyRootPath ORDER BY updated_at DESC")
    fun observeLessonTextsForWorkspace(workspaceId: String, legacyRootPath: String = workspaceId): Flow<List<LessonTextEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonText(lessonText: LessonTextEntity)

    @Query(
        """
        DELETE FROM lesson_texts
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        """
    )
    suspend fun deleteLessonText(workspaceId: String, bookKey: String, unitKey: String, lessonKey: String)

    @Query("DELETE FROM lesson_texts WHERE workspace_id = :workspaceId")
    suspend fun deleteLessonTextsByWorkspace(workspaceId: String)

    @Query(
        """
        SELECT * FROM lesson_text_chunks
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        ORDER BY chunk_index ASC
        """
    )
    suspend fun getLessonTextChunksSnapshot(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): List<LessonTextChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonTextChunks(chunks: List<LessonTextChunkEntity>)

    @Query(
        """
        DELETE FROM lesson_text_chunks
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        """
    )
    suspend fun deleteLessonTextChunks(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    )

    @Query("DELETE FROM lesson_text_chunks WHERE workspace_id = :workspaceId")
    suspend fun deleteLessonTextChunksByWorkspace(workspaceId: String)

    @Query("DELETE FROM lesson_text_chunks WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteLessonTextChunksForBook(workspaceId: String, bookKey: String)

    @Transaction
    suspend fun replaceLessonTextWithChunks(
        lessonText: LessonTextEntity,
        chunks: List<LessonTextChunkEntity>
    ) {
        upsertLessonText(lessonText)
        deleteLessonTextChunks(
            workspaceId = lessonText.workspaceId,
            bookKey = lessonText.bookKey,
            unitKey = lessonText.unitKey,
            lessonKey = lessonText.lessonKey
        )
        if (chunks.isNotEmpty()) {
            insertLessonTextChunks(chunks)
        }
    }

    @Transaction
    suspend fun deleteLessonTextAndChunks(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ) {
        deleteLessonTextChunks(workspaceId, bookKey, unitKey, lessonKey)
        deleteLessonText(workspaceId, bookKey, unitKey, lessonKey)
    }

    @Query(
        """
        UPDATE lesson_texts
        SET sync_status = :syncStatus,
            sync_error = :syncError,
            last_synced_at = :lastSyncedAt
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        """
    )
    suspend fun updateLessonTextSyncState(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        syncStatus: String,
        syncError: String,
        lastSyncedAt: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncOutboxItem(item: SyncOutboxEntity)

    @Query("SELECT * FROM sync_outbox WHERE status IN ('PENDING', 'FAILED') ORDER BY updated_at ASC LIMIT :limit")
    suspend fun getPendingSyncOutboxItems(limit: Int = 50): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status IN ('PENDING', 'FAILED')")
    fun observePendingSyncOutboxCount(): Flow<Int>

    @Query("UPDATE sync_outbox SET status = :status, retry_count = :retryCount, last_error = :lastError, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateSyncOutboxStatus(
        id: String,
        status: String,
        retryCount: Int,
        lastError: String,
        updatedAt: String
    )

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteSyncOutboxItem(id: String)

    @Query("DELETE FROM sync_outbox WHERE entity_type = :entityType AND entity_id = :entityId")
    suspend fun deleteSyncOutboxForEntity(entityType: String, entityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: DraftEntity)

    @Query(
        """
        SELECT * FROM generation_drafts
        WHERE (workspace_id = :workspaceId OR workspace_id = :legacyRootPath)
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        ORDER BY version DESC, created_at DESC
        """
    )
    fun observeDraftsForLesson(
        workspaceId: String,
        legacyRootPath: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Flow<List<DraftEntity>>

    @Query(
        """
        SELECT COALESCE(MAX(version), 0) FROM generation_drafts
        WHERE (workspace_id = :workspaceId OR workspace_id = :legacyRootPath)
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
          AND task = :task
          AND target_learner_id = :targetLearnerId
        """
    )
    suspend fun getMaxDraftVersion(
        workspaceId: String,
        legacyRootPath: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        task: String,
        targetLearnerId: String = ""
    ): Int

    @Query("UPDATE generation_drafts SET status = :status WHERE id = :draftId")
    suspend fun updateDraftStatus(draftId: String, status: String)

    @Transaction
    suspend fun persistApprovedObjectives(draftId: String, objectives: List<LearningObjectiveEntity>) {
        upsertLearningObjectives(objectives)
        updateDraftStatus(draftId, "APPROVED")
    }

    @Transaction
    suspend fun persistApprovedConceptMap(
        draftId: String,
        concepts: List<ConceptEntity>,
        mappings: List<ObjectiveConceptEntity>
    ) {
        concepts.forEach { upsertConcept(it) }
        insertObjectiveConceptMappings(mappings)
        updateDraftStatus(draftId, "APPROVED")
    }

    @Query("SELECT * FROM generation_drafts WHERE id = :draftId LIMIT 1")
    suspend fun getDraftById(draftId: String): DraftEntity?

    @Query("SELECT * FROM lessons WHERE workspaceId = :workspaceId")
    suspend fun getLessonsForWorkspaceSnapshot(workspaceId: String): List<LessonEntity>

    @Query("DELETE FROM generation_drafts WHERE id = :draftId")
    suspend fun deleteDraftById(draftId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInteractivePackage(pkg: InteractivePackageEntity)

    @Query(
        """
        SELECT * FROM interactive_packages
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        ORDER BY version DESC
        """
    )
    fun observePackagesForLesson(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Flow<List<InteractivePackageEntity>>

    @Query(
        """
        SELECT COALESCE(MAX(version), 0) FROM interactive_packages
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        """
    )
    suspend fun getMaxPackageVersion(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Int

    @Query(
        """
        UPDATE interactive_packages
        SET published_for_students = 0,
            status = CASE WHEN status = 'APPROVED' THEN 'ARCHIVED' ELSE status END
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
          AND id != :activePackageId
        """
    )
    suspend fun archiveOtherPackageVersions(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        activePackageId: String
    )

    @Query(
        """
        UPDATE interactive_packages
        SET status = 'APPROVED',
            published_for_students = :publishForStudents
        WHERE id = :packageId
        """
    )
    suspend fun approvePackageVersion(packageId: String, publishForStudents: Boolean)

    @Transaction
    suspend fun publishPackageVersion(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String,
        packageId: String
    ) {
        archiveOtherPackageVersions(workspaceId, bookKey, unitKey, lessonKey, packageId)
        approvePackageVersion(packageId, true)
    }

    @Query("DELETE FROM interactive_packages WHERE id = :packageId")
    suspend fun deletePackageById(packageId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenerationRun(run: GenerationRunEntity)

    @Query("SELECT * FROM generation_runs ORDER BY created_at DESC LIMIT 25")
    fun observeRecentRuns(): Flow<List<GenerationRunEntity>>

    @Query(
        """
        SELECT * FROM generation_drafts
        WHERE workspace_id = :workspaceId OR workspace_id = :legacyRootPath
        """
    )
    fun observeDraftsForWorkspace(
        workspaceId: String,
        legacyRootPath: String
    ): Flow<List<DraftEntity>>

    @Query("SELECT * FROM interactive_packages WHERE workspace_id = :workspaceId")
    fun observePackagesForWorkspace(workspaceId: String): Flow<List<InteractivePackageEntity>>

    @Query("SELECT * FROM lesson_progress WHERE workspace_id = :workspaceId AND user_id = :userId")
    fun observeProgressForWorkspace(workspaceId: String, userId: String = "learner_default"): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE workspace_id = :workspaceId")
    fun observeAllProgressForWorkspace(workspaceId: String): Flow<List<LessonProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    @Query("SELECT * FROM study_days WHERE user_id = :userId ORDER BY activity_date DESC")
    fun observeStudyDays(userId: String = "learner_default"): Flow<List<StudyDayEntity>>

    @Query("SELECT * FROM study_days ORDER BY activity_date DESC")
    fun observeAllStudyDays(): Flow<List<StudyDayEntity>>

    @Query("SELECT * FROM study_days WHERE activity_date = :dateIso AND user_id = :userId LIMIT 1")
    suspend fun getStudyDay(dateIso: String, userId: String = "learner_default"): StudyDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyDay(studyDay: StudyDayEntity)

    @Query("SELECT * FROM questions WHERE id = :questionId LIMIT 1")
    suspend fun getQuestionById(questionId: String): QuestionEntity?

    @Query("SELECT * FROM assessment_attempts WHERE id = :attemptId LIMIT 1")
    suspend fun getAssessmentAttempt(attemptId: String): AssessmentAttemptEntity?

    @Query("SELECT * FROM questions WHERE workspace_id = :workspaceId ORDER BY created_at DESC")
    fun observeQuestionsForWorkspace(workspaceId: String): Flow<List<QuestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<QuestionEntity>)

    @Query("SELECT COUNT(*) FROM questions WHERE draft_id = :draftId")
    suspend fun countQuestionsForDraft(draftId: String): Int

    @Query("SELECT * FROM questions WHERE draft_id = :draftId ORDER BY created_at ASC")
    suspend fun getQuestionsForDraft(draftId: String): List<QuestionEntity>

    @Query("UPDATE questions SET reviewed = 1 WHERE draft_id = :draftId")
    suspend fun approveQuestionsForDraft(draftId: String): Int

    @Transaction
    suspend fun approveQuestionDraftWithConceptMappings(
        draftId: String,
        mappings: List<QuestionConceptEntity>
    ): Int {
        if (mappings.isNotEmpty()) insertQuestionConceptMappings(mappings)
        val approvedCount = approveQuestionsForDraft(draftId)
        updateDraftStatus(draftId, "APPROVED")
        return approvedCount
    }

    @Query("UPDATE questions SET reviewed = :reviewed WHERE id = :questionId")
    suspend fun updateQuestionReviewed(questionId: String, reviewed: Boolean)

    @Query(
        """
        UPDATE questions
        SET prompt = :prompt,
            options_json = :optionsJson,
            correct_answer = :correctAnswer,
            rationale = :rationale,
            difficulty = :difficulty,
            concept_tag = :conceptTag,
            type = :type,
            reviewed = :reviewed,
            cognitive_level = :cognitiveLevel,
            rubric_json = :rubricJson
        WHERE id = :questionId
        """
    )
    suspend fun updateQuestionDetails(
        questionId: String,
        prompt: String,
        optionsJson: String,
        correctAnswer: String,
        rationale: String,
        difficulty: String,
        conceptTag: String,
        type: String,
        reviewed: Boolean,
        cognitiveLevel: String = "",
        rubricJson: String = ""
    )

    @Query("UPDATE questions SET concept_tag = :conceptTag WHERE id = :questionId")
    suspend fun updateQuestionConceptTag(questionId: String, conceptTag: String)

    @Query("UPDATE questions SET included_in_lesson_pass_quiz = :included WHERE id = :questionId")
    suspend fun updateQuestionLessonPassQuizMembership(questionId: String, included: Boolean): Int

    @Query("DELETE FROM questions WHERE id = :questionId")
    suspend fun deleteQuestionById(questionId: String)

    @Query("DELETE FROM question_responses WHERE question_id = :questionId")
    suspend fun deleteQuestionResponsesByQuestion(questionId: String)

    @Query("DELETE FROM question_concepts WHERE question_id = :questionId")
    suspend fun deleteQuestionConceptMappingsByQuestion(questionId: String)

    @Transaction
    suspend fun deleteQuestionGraph(questionId: String) {
        deleteQuestionResponsesByQuestion(questionId)
        deleteQuestionConceptMappingsByQuestion(questionId)
        deleteQuestionById(questionId)
    }

    @Query("SELECT * FROM question_attempts WHERE workspace_id = :workspaceId ORDER BY answered_at DESC")
    fun observeQuestionAttemptsForWorkspace(workspaceId: String): Flow<List<QuestionAttemptEntity>>

    @Query("SELECT * FROM question_attempts WHERE workspace_id = :workspaceId AND user_id = :userId ORDER BY answered_at DESC")
    fun observeQuestionAttemptsForWorkspaceAndUser(workspaceId: String, userId: String): Flow<List<QuestionAttemptEntity>>

    @Query("SELECT * FROM question_attempts WHERE workspace_id = :workspaceId AND user_id = :userId AND concept_tag = :conceptTag ORDER BY answered_at DESC")
    fun observeQuestionAttemptsForConceptAndUser(
        workspaceId: String,
        userId: String,
        conceptTag: String
    ): Flow<List<QuestionAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionAttempts(attempts: List<QuestionAttemptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConcept(concept: ConceptEntity)

    @Query("SELECT * FROM concepts WHERE workspace_id = :workspaceId ORDER BY title COLLATE NOCASE")
    fun observeConcepts(workspaceId: String): Flow<List<ConceptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearningObjective(objective: LearningObjectiveEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLearningObjectives(objectives: List<LearningObjectiveEntity>)

    @Query("SELECT * FROM concepts WHERE workspace_id = :workspaceId AND concept_key = :conceptKey LIMIT 1")
    suspend fun getConceptByWorkspaceKey(workspaceId: String, conceptKey: String): ConceptEntity?

    @Query("""
        SELECT DISTINCT c.* FROM concepts c
        INNER JOIN objective_concepts oc
            ON oc.concept_id = c.id AND oc.workspace_id = c.workspace_id
        INNER JOIN learning_objectives lo
            ON lo.id = oc.objective_id AND lo.workspace_id = oc.workspace_id
        WHERE c.workspace_id = :workspaceId
          AND lo.workspace_id = :workspaceId
          AND lo.book_key = :bookKey
          AND lo.unit_key = :unitKey
          AND lo.lesson_key = :lessonKey
          AND c.review_status = 'APPROVED'
          AND lo.review_status = 'APPROVED'
        ORDER BY c.concept_key
    """)
    suspend fun getApprovedConceptsForLesson(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): List<ConceptEntity>

    @Query("""
        SELECT * FROM learning_objectives
        WHERE workspace_id = :workspaceId AND book_key = :bookKey
          AND unit_key = :unitKey AND lesson_key = :lessonKey
        ORDER BY objective_key
    """)
    suspend fun getLearningObjectivesForLesson(
        workspaceId: String, bookKey: String, unitKey: String, lessonKey: String
    ): List<LearningObjectiveEntity>

    @Query("""
        SELECT * FROM learning_objectives
        WHERE workspace_id = :workspaceId AND book_key = :bookKey
          AND unit_key = :unitKey AND lesson_key = :lessonKey
        ORDER BY objective_key
    """)
    fun observeLearningObjectivesForLesson(
        workspaceId: String, bookKey: String, unitKey: String, lessonKey: String
    ): Flow<List<LearningObjectiveEntity>>

    @Query("""
        SELECT * FROM learning_objectives
        WHERE workspace_id = :workspaceId AND book_key = :bookKey
          AND unit_key = :unitKey AND lesson_key = :lessonKey
          AND objective_key = :objectiveKey LIMIT 1
    """)
    suspend fun getLearningObjectiveByKey(
        workspaceId: String, bookKey: String, unitKey: String, lessonKey: String, objectiveKey: String
    ): LearningObjectiveEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertObjectiveConceptMappings(mappings: List<ObjectiveConceptEntity>)

    @Query("SELECT * FROM learning_objectives WHERE workspace_id = :workspaceId ORDER BY book_key, unit_key, lesson_key, objective_key")
    fun observeLearningObjectivesForWorkspace(workspaceId: String): Flow<List<LearningObjectiveEntity>>

    @Query("SELECT * FROM learning_objectives WHERE id = :objectiveId LIMIT 1")
    suspend fun getLearningObjective(objectiveId: String): LearningObjectiveEntity?

    @Query("""
        UPDATE learning_objectives
        SET title = :title,
            description = :description,
            performance_indicator = :performanceIndicator,
            cognitive_level = :cognitiveLevel,
            source_evidence = :sourceEvidence,
            priority = :priority
        WHERE id = :objectiveId
    """)
    suspend fun updateLearningObjective(
        objectiveId: String,
        title: String,
        description: String,
        performanceIndicator: String,
        cognitiveLevel: String,
        sourceEvidence: String,
        priority: String
    ): Int

    @Query("DELETE FROM objective_concepts WHERE objective_id = :objectiveId")
    suspend fun deleteObjectiveConceptMappingsByObjective(objectiveId: String)

    @Query("DELETE FROM learning_objectives WHERE id = :objectiveId")
    suspend fun deleteLearningObjectiveById(objectiveId: String)

    @Transaction
    suspend fun deleteLearningObjectiveGraph(objectiveId: String) {
        deleteObjectiveConceptMappingsByObjective(objectiveId)
        deleteLearningObjectiveById(objectiveId)
    }

    @Query("SELECT * FROM objective_concepts WHERE workspace_id = :workspaceId ORDER BY objective_id, concept_id")
    fun observeObjectiveConceptMappingsForWorkspace(workspaceId: String): Flow<List<ObjectiveConceptEntity>>

    @Query("""
        SELECT DISTINCT c.* FROM concepts c
        INNER JOIN objective_concepts oc ON oc.concept_id = c.id AND oc.workspace_id = c.workspace_id
        INNER JOIN learning_objectives lo ON lo.id = oc.objective_id AND lo.workspace_id = oc.workspace_id
        WHERE c.workspace_id = :workspaceId
          AND lo.book_key = :bookKey
          AND lo.unit_key = :unitKey
          AND lo.lesson_key = :lessonKey
        ORDER BY c.title COLLATE NOCASE
    """)
    suspend fun getConceptsForLesson(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): List<ConceptEntity>

    @Query("""
        SELECT DISTINCT c.* FROM concepts c
        INNER JOIN objective_concepts oc ON oc.concept_id = c.id AND oc.workspace_id = c.workspace_id
        INNER JOIN learning_objectives lo ON lo.id = oc.objective_id AND lo.workspace_id = oc.workspace_id
        WHERE c.workspace_id = :workspaceId
          AND lo.book_key = :bookKey
          AND lo.unit_key = :unitKey
          AND lo.lesson_key = :lessonKey
        ORDER BY c.title COLLATE NOCASE
    """)
    fun observeConceptsForLesson(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Flow<List<ConceptEntity>>

    @Query("""
        SELECT oc.* FROM objective_concepts oc
        INNER JOIN learning_objectives lo ON lo.id = oc.objective_id AND lo.workspace_id = oc.workspace_id
        INNER JOIN concepts c ON c.id = oc.concept_id AND c.workspace_id = oc.workspace_id
        WHERE oc.workspace_id = :workspaceId AND lo.book_key = :bookKey
          AND lo.unit_key = :unitKey AND lo.lesson_key = :lessonKey
        ORDER BY lo.objective_key, c.title COLLATE NOCASE
    """)
    fun observeObjectiveConceptMappingsForLesson(
        workspaceId: String, bookKey: String, unitKey: String, lessonKey: String
    ): Flow<List<ObjectiveConceptEntity>>


    @Query("SELECT * FROM concepts WHERE id = :conceptId LIMIT 1")
    suspend fun getConcept(conceptId: String): ConceptEntity?

    @Query("UPDATE concepts SET title = :title, description = :description, source_evidence = :sourceEvidence WHERE id = :conceptId AND review_status = 'DRAFT'")
    suspend fun updateConceptDraft(conceptId: String, title: String, description: String, sourceEvidence: String): Int

    @Query("UPDATE concepts SET title = :title, description = :description, source_evidence = :sourceEvidence WHERE id = :conceptId")
    suspend fun updateConceptDetails(conceptId: String, title: String, description: String, sourceEvidence: String): Int

    @Query("DELETE FROM question_concepts WHERE concept_id = :conceptId")
    suspend fun deleteQuestionConceptMappingsByConcept(conceptId: String)

    @Query("DELETE FROM objective_concepts WHERE concept_id = :conceptId")
    suspend fun deleteObjectiveConceptMappingsByConcept(conceptId: String)

    @Query("DELETE FROM concepts WHERE id = :conceptId")
    suspend fun deleteConceptById(conceptId: String)

    @Transaction
    suspend fun deleteConceptGraph(conceptId: String) {
        deleteQuestionConceptMappingsByConcept(conceptId)
        deleteObjectiveConceptMappingsByConcept(conceptId)
        deleteConceptById(conceptId)
    }

    @Query("UPDATE concepts SET review_status = 'APPROVED', approved_at = :approvedAt, approved_by = :approvedBy WHERE id = :conceptId AND review_status = 'DRAFT'")
    suspend fun approveConcept(conceptId: String, approvedAt: String, approvedBy: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionConceptMappings(mappings: List<QuestionConceptEntity>)

    @Transaction
    suspend fun replaceMappingsForConcept(conceptId: String, mappings: List<QuestionConceptEntity>) {
        deleteQuestionConceptMappingsByConcept(conceptId)
        if (mappings.isNotEmpty()) insertQuestionConceptMappings(mappings)
    }

    @Query("""
        SELECT qc.concept_id FROM question_concepts qc
        INNER JOIN concepts c ON c.id = qc.concept_id AND c.workspace_id = qc.workspace_id
        WHERE qc.question_id = :questionId AND c.review_status = 'APPROVED'
        ORDER BY qc.concept_id
    """)
    suspend fun getApprovedConceptIdsForQuestion(questionId: String): List<String>

    @Query("SELECT * FROM question_responses WHERE workspace_id = :workspaceId AND grading_status IN ('PENDING_REVIEW', 'AI_SUGGESTED', 'RETURNED_FOR_REVIEW') ORDER BY submitted_at ASC")
    fun observePendingQuestionResponses(workspaceId: String): Flow<List<QuestionResponseEntity>>

    @Query("SELECT * FROM question_responses WHERE workspace_id = :workspaceId AND user_id = :userId ORDER BY submitted_at DESC")
    fun observeQuestionResponsesForUser(workspaceId: String, userId: String): Flow<List<QuestionResponseEntity>>

    @Query("""
        SELECT * FROM question_responses
        WHERE workspace_id = :workspaceId AND user_id = :userId
          AND grading_status IN ('GRADED_AUTO', 'GRADED_MANUAL', 'GRADED_AI_APPROVED')
        ORDER BY submitted_at DESC
    """)
    fun observeFinalQuestionResponsesForUser(workspaceId: String, userId: String): Flow<List<QuestionResponseEntity>>

    @Query("SELECT * FROM question_responses WHERE workspace_id = :workspaceId ORDER BY submitted_at DESC")
    suspend fun getQuestionResponsesForWorkspace(workspaceId: String): List<QuestionResponseEntity>

    @Query("SELECT * FROM question_concepts WHERE workspace_id = :workspaceId")
    fun observeQuestionConceptMappingsForWorkspace(workspaceId: String): Flow<List<QuestionConceptEntity>>

    @Query("SELECT * FROM question_responses WHERE attempt_group_id = :attemptGroupId ORDER BY question_id")
    suspend fun getQuestionResponsesForAttempt(attemptGroupId: String): List<QuestionResponseEntity>

    @Query("SELECT * FROM question_responses WHERE id = :responseId LIMIT 1")
    suspend fun getQuestionResponse(responseId: String): QuestionResponseEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionResponses(responses: List<QuestionResponseEntity>)

    @Transaction
    suspend fun insertQuestionResponsesAndAttempts(
        responses: List<QuestionResponseEntity>,
        attempts: List<QuestionAttemptEntity>
    ) {
        if (responses.isNotEmpty()) insertQuestionResponses(responses)
        if (attempts.isNotEmpty()) insertQuestionAttempts(attempts)
    }

    @Query("UPDATE question_responses SET grading_status = 'AI_SUGGESTED', ai_suggestion_json = :suggestionJson, ai_suggested_points = :suggestedPoints, ai_requires_manual_review = :requiresManualReview, ai_provider = :provider, ai_model = :model, ai_template_version = :templateVersion, updated_at = :updatedAt WHERE id = :responseId AND grading_status = 'PENDING_REVIEW'")
    suspend fun saveAiGradeSuggestion(responseId: String, suggestionJson: String, suggestedPoints: Double, requiresManualReview: Boolean, provider: String, model: String, templateVersion: Int, updatedAt: String): Int

    @Query("UPDATE question_responses SET grading_status = 'RETURNED_FOR_REVIEW', ai_requires_manual_review = 1, updated_at = :updatedAt WHERE id = :responseId AND grading_status = 'AI_SUGGESTED'")
    suspend fun rejectAiGradeSuggestion(responseId: String, updatedAt: String): Int

    @Query("UPDATE question_responses SET grading_status = :status, grading_mode = :gradingMode, awarded_points = :awardedPoints, feedback = :feedback, graded_by = :gradedBy, graded_at = :gradedAt, override_reason = :overrideReason, updated_at = :gradedAt WHERE id = :responseId AND grading_status IN ('PENDING_REVIEW', 'AI_SUGGESTED', 'RETURNED_FOR_REVIEW')")
    suspend fun finalizeQuestionResponse(responseId: String, status: String, gradingMode: String, awardedPoints: Double, feedback: String, gradedBy: String, gradedAt: String, overrideReason: String): Int

    @Transaction
    suspend fun finalizeQuestionResponseAndAttempt(
        responseId: String, status: String, gradingMode: String, awardedPoints: Double,
        feedback: String, gradedBy: String, gradedAt: String, overrideReason: String,
        attempt: QuestionAttemptEntity
    ): Int {
        val changed = finalizeQuestionResponse(
            responseId, status, gradingMode, awardedPoints, feedback, gradedBy, gradedAt, overrideReason
        )
        if (changed == 1) insertQuestionAttempts(listOf(attempt))
        return changed
    }

    @Query("SELECT * FROM question_responses WHERE assessment_attempt_id = :assessmentAttemptId ORDER BY submitted_at")
    suspend fun getResponsesForAssessmentAttempt(assessmentAttemptId: String): List<QuestionResponseEntity>

    @Query("UPDATE assessment_attempts SET correct_count = :correctCount, score_percent = :scorePercent, passed = :passed, earned_xp = CASE WHEN :gradingStatus = 'FINALIZED' THEN :finalEarnedXp ELSE 0 END, pending_earned_xp = CASE WHEN :gradingStatus = 'FINALIZED' THEN 0 ELSE pending_earned_xp END, grading_status = :gradingStatus, pending_review_count = :pendingReviewCount WHERE id = :attemptId")
    suspend fun updateAssessmentAttemptGrading(attemptId: String, correctCount: Int, scorePercent: Int, passed: Boolean, finalEarnedXp: Int, gradingStatus: String, pendingReviewCount: Int): Int

    @Query("DELETE FROM question_attempts WHERE workspace_id = :workspaceId")
    suspend fun deleteQuestionAttemptsByWorkspace(workspaceId: String)

    @Query("DELETE FROM generation_runs")
    suspend fun clearGenerationRuns()

    @Query("DELETE FROM generation_runs WHERE workspace_id = :workspaceId")
    suspend fun deleteGenerationRunsByWorkspace(workspaceId: String)

    @Query("SELECT * FROM assessments WHERE workspace_id = :workspaceId ORDER BY created_at DESC")
    fun observeAssessmentsForWorkspace(workspaceId: String): Flow<List<AssessmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssessment(assessment: AssessmentEntity)

    @Query("""
        UPDATE assessments
        SET title = :title,
            kind = :kind,
            question_ids_json = :questionIdsJson,
            time_limit_minutes = :timeLimitMinutes,
            pass_score_percent = :passScorePercent,
            proctored = :proctored,
            ai_questions_only = :aiQuestionsOnly
        WHERE id = :assessmentId
    """)
    suspend fun updateAssessment(
        assessmentId: String,
        title: String,
        kind: String,
        questionIdsJson: String,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean,
        aiQuestionsOnly: Boolean
    ): Int

    @Query("SELECT * FROM assessments WHERE id = :assessmentId LIMIT 1")
    suspend fun getAssessmentById(assessmentId: String): AssessmentEntity?

    @Query("DELETE FROM assessments WHERE id = :assessmentId")
    suspend fun deleteAssessmentById(assessmentId: String)

    @Query("SELECT * FROM assessment_attempts WHERE workspace_id = :workspaceId AND user_id = :userId ORDER BY completed_at DESC")
    fun observeAssessmentAttempts(workspaceId: String, userId: String = "learner_default"): Flow<List<AssessmentAttemptEntity>>

    @Query("SELECT * FROM assessment_attempts WHERE workspace_id = :workspaceId ORDER BY completed_at DESC")
    fun observeAllAssessmentAttempts(workspaceId: String): Flow<List<AssessmentAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssessmentAttempt(attempt: AssessmentAttemptEntity)

    @Query(
        """
        SELECT * FROM teacher_notes
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
        LIMIT 1
        """
    )
    fun observeTeacherNote(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Flow<TeacherNoteEntity?>

    @Query("SELECT * FROM teacher_notes WHERE workspace_id = :workspaceId")
    fun observeTeacherNotesForWorkspace(workspaceId: String): Flow<List<TeacherNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeacherNote(note: TeacherNoteEntity)

    @Query("""
        DELETE FROM teacher_notes
        WHERE workspace_id = :workspaceId
          AND book_key = :bookKey
          AND unit_key = :unitKey
          AND lesson_key = :lessonKey
    """)
    suspend fun deleteTeacherNote(
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    )

    @Query("SELECT * FROM prompt_templates ORDER BY created_at DESC")
    fun observePromptTemplates(): Flow<List<PromptTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromptTemplate(template: PromptTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPromptTemplates(templates: List<PromptTemplateEntity>)

    @Query("UPDATE prompt_templates SET title = :title, task = :task, instructions = :instructions, response_schema_json = :responseSchemaJson, response_mapping_json = :responseMappingJson, response_format = :responseFormat, source_attachment_mode = :sourceAttachmentMode, version = version + 1 WHERE id = :templateId")
    suspend fun updatePromptTemplate(templateId: String, title: String, task: String, instructions: String, responseSchemaJson: String, responseMappingJson: String, responseFormat: String, sourceAttachmentMode: String)

    @Query("UPDATE prompt_templates SET title = :title, task = :task, instructions = :instructions, response_schema_json = :responseSchemaJson, response_mapping_json = :responseMappingJson, response_format = :responseFormat, source_attachment_mode = :sourceAttachmentMode WHERE id = :templateId AND version <= 1")
    suspend fun syncBuiltInPromptTemplate(templateId: String, title: String, task: String, instructions: String, responseSchemaJson: String, responseMappingJson: String, responseFormat: String, sourceAttachmentMode: String)

    @Query("DELETE FROM prompt_templates WHERE id = :templateId")
    suspend fun deletePromptTemplateById(templateId: String)

    @Query("DELETE FROM workspaces WHERE workspaceId = :workspaceId")
    suspend fun deleteWorkspaceById(workspaceId: String)

    @Query("DELETE FROM books WHERE workspaceId = :workspaceId")
    suspend fun deleteBooksByWorkspace(workspaceId: String)

    @Query("DELETE FROM lessons WHERE workspaceId = :workspaceId")
    suspend fun deleteLessonsByWorkspace(workspaceId: String)

    @Query("DELETE FROM generation_drafts WHERE workspace_id = :workspaceId")
    suspend fun deleteDraftsByWorkspace(workspaceId: String)

    @Query("DELETE FROM interactive_packages WHERE workspace_id = :workspaceId")
    suspend fun deletePackagesByWorkspace(workspaceId: String)

    @Query("DELETE FROM lesson_progress WHERE workspace_id = :workspaceId")
    suspend fun deleteProgressByWorkspace(workspaceId: String)

    @Query("DELETE FROM questions WHERE workspace_id = :workspaceId")
    suspend fun deleteQuestionsByWorkspace(workspaceId: String)

    @Query("DELETE FROM assessments WHERE workspace_id = :workspaceId")
    suspend fun deleteAssessmentsByWorkspace(workspaceId: String)

    @Query("DELETE FROM assessment_attempts WHERE workspace_id = :workspaceId")
    suspend fun deleteAttemptsByWorkspace(workspaceId: String)

    @Query("DELETE FROM teacher_notes WHERE workspace_id = :workspaceId")
    suspend fun deleteNotesByWorkspace(workspaceId: String)

    @Query("DELETE FROM books WHERE workspaceId = :workspaceId AND bookKey = :bookKey")
    suspend fun deleteBookByKey(workspaceId: String, bookKey: String)

    @Query("DELETE FROM workspace_indexes WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteWorkspaceIndexForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM generation_drafts WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteDraftsForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM lesson_texts WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteLessonTextsForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM interactive_packages WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deletePackagesForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM lesson_progress WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteProgressForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM questions WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteQuestionsForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM question_responses WHERE workspace_id = :workspaceId AND question_id IN (SELECT id FROM questions WHERE workspace_id = :workspaceId AND book_key = :bookKey)")
    suspend fun deleteQuestionResponsesForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM question_concepts WHERE workspace_id = :workspaceId AND question_id IN (SELECT id FROM questions WHERE workspace_id = :workspaceId AND book_key = :bookKey)")
    suspend fun deleteQuestionConceptMappingsForBook(workspaceId: String, bookKey: String)

    @Query("DELETE FROM question_responses WHERE workspace_id = :workspaceId")
    suspend fun deleteQuestionResponsesByWorkspace(workspaceId: String)

    @Query("DELETE FROM question_concepts WHERE workspace_id = :workspaceId")
    suspend fun deleteQuestionConceptMappingsByWorkspace(workspaceId: String)

    @Query("DELETE FROM concepts WHERE workspace_id = :workspaceId")
    suspend fun deleteConceptsByWorkspace(workspaceId: String)

    @Query("DELETE FROM teacher_notes WHERE workspace_id = :workspaceId AND book_key = :bookKey")
    suspend fun deleteNotesForBook(workspaceId: String, bookKey: String)

    @Transaction
    suspend fun deleteBookGraph(workspaceId: String, bookKey: String) {
        deleteBookByKey(workspaceId, bookKey)
        deleteLessonsForBook(workspaceId, bookKey)
        deleteWorkspaceIndexForBook(workspaceId, bookKey)
        deleteWorkspaceUnitsForBook(workspaceId, bookKey)
        deleteLessonTextsForBook(workspaceId, bookKey)
        deleteDraftsForBook(workspaceId, bookKey)
        deletePackagesForBook(workspaceId, bookKey)
        deleteProgressForBook(workspaceId, bookKey)
        deleteQuestionResponsesForBook(workspaceId, bookKey)
        deleteQuestionConceptMappingsForBook(workspaceId, bookKey)
        deleteQuestionsForBook(workspaceId, bookKey)
        deleteNotesForBook(workspaceId, bookKey)
    }

    @Transaction
    suspend fun deleteWorkspaceGraph(workspaceId: String) {
        deleteWorkspaceById(workspaceId)
        deleteBooksByWorkspace(workspaceId)
        deleteLessonsByWorkspace(workspaceId)
        deleteWorkspaceIndexes(workspaceId)
        deleteWorkspaceUnits(workspaceId)
        deleteLessonTextsByWorkspace(workspaceId)
        deleteDraftsByWorkspace(workspaceId)
        deletePackagesByWorkspace(workspaceId)
        deleteProgressByWorkspace(workspaceId)
        deleteQuestionResponsesByWorkspace(workspaceId)
        deleteQuestionConceptMappingsByWorkspace(workspaceId)
        deleteConceptsByWorkspace(workspaceId)
        deleteQuestionsByWorkspace(workspaceId)
        deleteAssessmentsByWorkspace(workspaceId)
        deleteAttemptsByWorkspace(workspaceId)
        deleteNotesByWorkspace(workspaceId)
        deleteGenerationRunsByWorkspace(workspaceId)
        deleteQuestionAttemptsByWorkspace(workspaceId)
    }

    @Query("SELECT * FROM user_accounts ORDER BY is_default DESC, created_at ASC, user_id ASC")
    fun observeUserAccounts(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE role = :role ORDER BY is_default DESC, created_at ASC, user_id ASC")
    fun observeUsersByRole(role: String): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE role = :role ORDER BY is_default DESC, created_at ASC, user_id ASC")
    suspend fun getUsersByRoleSnapshot(role: String): List<UserAccountEntity>

    @Query("SELECT * FROM user_accounts WHERE user_id = :userId LIMIT 1")
    suspend fun getUserAccount(userId: String): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserAccount(user: UserAccountEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUserAccountIfMissing(user: UserAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserAccounts(users: List<UserAccountEntity>)

    @Query("UPDATE user_accounts SET enrolled_grade_key = :gradeKey, updated_at = :updatedAt WHERE user_id = :userId")
    suspend fun updateUserEnrolledGrade(userId: String, gradeKey: String?, updatedAt: String): Int

    @Query("DELETE FROM user_accounts WHERE user_id = :userId AND is_default = 0")
    suspend fun deleteNonDefaultUserAccount(userId: String): Int

    @Query("SELECT * FROM parent_student_links ORDER BY parent_user_id ASC, created_at ASC")
    fun observeAllParentStudentLinks(): Flow<List<ParentStudentLinkEntity>>

    @Query("SELECT student_user_id FROM parent_student_links WHERE parent_user_id = :parentUserId ORDER BY created_at ASC")
    fun observeLinkedStudentIds(parentUserId: String): Flow<List<String>>

    @Query("SELECT student_user_id FROM parent_student_links WHERE parent_user_id = :parentUserId ORDER BY created_at ASC")
    suspend fun getLinkedStudentIdsSnapshot(parentUserId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParentStudentLinks(links: List<ParentStudentLinkEntity>)

    @Query("DELETE FROM parent_student_links WHERE parent_user_id = :parentUserId")
    suspend fun deleteLinksForParent(parentUserId: String)

    @Query("DELETE FROM parent_student_links WHERE parent_user_id = :parentUserId AND student_user_id = :studentUserId")
    suspend fun deleteParentStudentLink(parentUserId: String, studentUserId: String)

    @Transaction
    suspend fun replaceParentStudentLinks(parentUserId: String, links: List<ParentStudentLinkEntity>) {
        deleteLinksForParent(parentUserId)
        if (links.isNotEmpty()) {
            insertParentStudentLinks(links)
        }
    }

    @Query("UPDATE workspaces SET title = :title WHERE workspaceId = :workspaceId")
    suspend fun updateWorkspaceTitle(workspaceId: String, title: String): Int

    @Query("UPDATE user_accounts SET role = :role, display_name = :displayName, enrolled_grade_key = :gradeKey, updated_at = :updatedAt WHERE user_id = :userId")
    suspend fun updateUserProfile(
        userId: String,
        role: String,
        displayName: String,
        gradeKey: String?,
        updatedAt: String
    ): Int

    @Query("UPDATE user_accounts SET display_name = :displayName, updated_at = :updatedAt WHERE user_id = :userId")
    suspend fun updateUserDisplayName(userId: String, displayName: String, updatedAt: String): Int

    @Query("SELECT COUNT(*) FROM workspaces WHERE UPPER(gradeKey) = UPPER(:gradeKey)")
    suspend fun countWorkspacesForGrade(gradeKey: String): Int

    @Query("""
        SELECT COUNT(*) FROM books AS b
        INNER JOIN workspaces AS w ON w.workspaceId = b.workspaceId
        WHERE UPPER(w.gradeKey) = UPPER(:gradeKey)
    """)
    suspend fun countBooksForGrade(gradeKey: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE UPPER(subjectKey) = UPPER(:subjectKey)")
    suspend fun countBooksForSubject(subjectKey: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE UPPER(subjectKey) = UPPER(:subjectKey) AND UPPER(COALESCE(componentKey, '')) = UPPER(:componentKey)")
    suspend fun countBooksForSubjectComponent(subjectKey: String, componentKey: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE UPPER(COALESCE(componentKey, '')) = UPPER(:componentKey)")
    suspend fun countBooksUsingComponent(componentKey: String): Int

    @Query("SELECT COUNT(*) FROM books WHERE UPPER(COALESCE(term_key, '')) = UPPER(:termKey)")
    suspend fun countBooksForTerm(termKey: String): Int

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'LEARNER' AND UPPER(COALESCE(enrolled_grade_key, '')) = UPPER(:gradeKey)")
    suspend fun countLearnersForGrade(gradeKey: String): Int
}

@Database(
    entities = [
        WorkspaceEntity::class,
        BookEntity::class,
        LessonEntity::class,
        WorkspaceIndexEntity::class,
        WorkspaceUnitEntity::class,
        DraftEntity::class,
        LessonTextEntity::class,
        LessonTextChunkEntity::class,
        SyncOutboxEntity::class,
        InteractivePackageEntity::class,
        GenerationRunEntity::class,
        LessonProgressEntity::class,
        StudyDayEntity::class,
        QuestionEntity::class,
        QuestionAttemptEntity::class,
        AssessmentEntity::class,
        AssessmentAttemptEntity::class,
        TeacherNoteEntity::class,
        PromptTemplateEntity::class,
        CurriculumCatalogEntryEntity::class,
        CurriculumCatalogAliasEntity::class,
        CurriculumSubjectComponentEntity::class,
        CurriculumGradeSubjectEntity::class,
        CurriculumGradeTermEntity::class,
        CatalogSeedStateEntity::class,
        ConceptEntity::class,
        QuestionConceptEntity::class,
        LearningObjectiveEntity::class,
        ObjectiveConceptEntity::class,
        QuestionResponseEntity::class,
        UserAccountEntity::class,
        ParentStudentLinkEntity::class
    ],
    version = 34,
    exportSchema = true
)
abstract class EduMiniDatabase : RoomDatabase() {
    abstract fun eduMiniDao(): EduMiniDao
    abstract fun curriculumCatalogDao(): CurriculumCatalogDao

    companion object {
        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS curriculum_subject_components (subject_key TEXT NOT NULL, component_key TEXT NOT NULL, PRIMARY KEY(subject_key, component_key))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_curriculum_subject_components_component_key ON curriculum_subject_components(component_key)"
                )
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS lessons_new")
                db.execSQL(
                    """
                    CREATE TABLE lessons_new (
                        rowId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        workspaceId TEXT NOT NULL,
                        grade TEXT NOT NULL,
                        rootPath TEXT NOT NULL,
                        bookKey TEXT NOT NULL,
                        bookTitle TEXT NOT NULL,
                        subjectKey TEXT NOT NULL,
                        componentKey TEXT,
                        unitKey TEXT NOT NULL,
                        unitTitle TEXT NOT NULL,
                        lessonKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        partKey TEXT,
                        pageRange TEXT,
                        interactive_path TEXT,
                        printed_page_range TEXT,
                        printed_page_start INTEGER,
                        printed_page_end INTEGER,
                        pdf_page_start INTEGER,
                        pdf_page_end INTEGER,
                        sort_order INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO lessons_new (
                        rowId, workspaceId, grade, rootPath, bookKey, bookTitle, subjectKey,
                        componentKey, unitKey, unitTitle, lessonKey, title, partKey, pageRange,
                        interactive_path, printed_page_range, printed_page_start, printed_page_end,
                        pdf_page_start, pdf_page_end, sort_order
                    )
                    SELECT
                        rowId, workspaceId, grade, rootPath, bookKey, bookTitle, subjectKey,
                        componentKey, unitKey, unitTitle, lessonKey, title, partKey, pageRange,
                        interactive_path, printed_page_range, printed_page_start, printed_page_end,
                        pdf_page_start, pdf_page_end, sort_order
                    FROM lessons
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE lessons")
                db.execSQL("ALTER TABLE lessons_new RENAME TO lessons")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lessons_workspaceId_bookKey ON lessons(workspaceId, bookKey)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_lessons_workspaceId_bookKey_unitKey_lessonKey ON lessons(workspaceId, bookKey, unitKey, lessonKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_lessons_workspace_book_unit_sort ON lessons(workspaceId, bookKey, unitKey, sort_order)")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // These were provisional example links, not verified curriculum facts.
                // Membership is now created explicitly by an administrator in Room.
                db.execSQL("""
                    DELETE FROM curriculum_subject_components
                    WHERE (subject_key = 'SOC' AND component_key IN ('GEO', 'HIST', 'TARBIA'))
                       OR (subject_key = 'ENG' AND component_key IN ('COURSE', 'WORKBOOK'))
                       OR (subject_key = 'SCI' AND component_key = 'COURSE')
                """.trimIndent())
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN tocPdfPageStart INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE books ADD COLUMN tocPdfPageEnd INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS concepts (
                        id TEXT NOT NULL PRIMARY KEY,
                        workspace_id TEXT NOT NULL,
                        concept_key TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        source_evidence TEXT NOT NULL,
                        review_status TEXT NOT NULL DEFAULT 'DRAFT',
                        created_at TEXT NOT NULL,
                        approved_at TEXT,
                        approved_by TEXT
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_concepts_workspace ON concepts(workspace_id)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_concepts_workspace_key ON concepts(workspace_id, concept_key)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS question_concepts (
                        workspace_id TEXT NOT NULL,
                        question_id TEXT NOT NULL,
                        concept_id TEXT NOT NULL,
                        approved_at TEXT NOT NULL,
                        approved_by TEXT NOT NULL,
                        PRIMARY KEY(question_id, concept_id)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_question_concepts_workspace ON question_concepts(workspace_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_question_concepts_concept ON question_concepts(concept_id)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS question_responses (
                        id TEXT NOT NULL PRIMARY KEY,
                        workspace_id TEXT NOT NULL,
                        user_id TEXT NOT NULL,
                        question_id TEXT NOT NULL,
                        attempt_group_id TEXT NOT NULL,
                        assessment_attempt_id TEXT,
                        source_mode TEXT NOT NULL,
                        response_text TEXT NOT NULL,
                        concept_ids_snapshot_json TEXT NOT NULL,
                        concept_tag_snapshot TEXT NOT NULL,
                        max_points REAL NOT NULL,
                        grading_status TEXT NOT NULL,
                        grading_mode TEXT NOT NULL DEFAULT 'MANUAL',
                        ai_suggestion_json TEXT NOT NULL DEFAULT '',
                        ai_suggested_points REAL,
                        ai_requires_manual_review INTEGER NOT NULL DEFAULT 1,
                        awarded_points REAL,
                        feedback TEXT NOT NULL DEFAULT '',
                        graded_by TEXT,
                        graded_at TEXT,
                        override_reason TEXT NOT NULL DEFAULT '',
                        ai_provider TEXT NOT NULL DEFAULT '',
                        ai_model TEXT NOT NULL DEFAULT '',
                        ai_template_version INTEGER NOT NULL DEFAULT 1,
                        submitted_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_question_responses_workspace_status ON question_responses(workspace_id, grading_status, submitted_at)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_question_responses_user ON question_responses(workspace_id, user_id, submitted_at)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_question_responses_assessment ON question_responses(assessment_attempt_id)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_question_responses_attempt_question ON question_responses(attempt_group_id, question_id)")
                db.execSQL("ALTER TABLE assessment_attempts ADD COLUMN grading_status TEXT NOT NULL DEFAULT 'FINALIZED'")
                db.execSQL("ALTER TABLE assessment_attempts ADD COLUMN pending_review_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE assessment_attempts ADD COLUMN pending_earned_xp INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE assessment_attempts ADD COLUMN pass_score_percent INTEGER NOT NULL DEFAULT 60")
            }
        }

        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS user_accounts (
                        user_id TEXT NOT NULL PRIMARY KEY,
                        role TEXT NOT NULL,
                        display_name TEXT NOT NULL,
                        enrolled_grade_key TEXT,
                        cloud_uid TEXT,
                        is_default INTEGER NOT NULL DEFAULT 0,
                        is_active INTEGER NOT NULL DEFAULT 1,
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_user_accounts_role ON user_accounts(role)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_user_accounts_grade ON user_accounts(enrolled_grade_key)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS parent_student_links (
                        parent_user_id TEXT NOT NULL,
                        student_user_id TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        created_by TEXT NOT NULL DEFAULT 'admin',
                        PRIMARY KEY(parent_user_id, student_user_id),
                        FOREIGN KEY(parent_user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE,
                        FOREIGN KEY(student_user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_parent_links_parent ON parent_student_links(parent_user_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_parent_links_student ON parent_student_links(student_user_id)")
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS learning_objectives (
                        id TEXT NOT NULL PRIMARY KEY,
                        workspace_id TEXT NOT NULL,
                        book_key TEXT NOT NULL,
                        unit_key TEXT NOT NULL,
                        lesson_key TEXT NOT NULL,
                        objective_key TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        performance_indicator TEXT NOT NULL,
                        cognitive_level TEXT NOT NULL,
                        source_evidence TEXT NOT NULL,
                        priority TEXT NOT NULL DEFAULT 'CORE',
                        review_status TEXT NOT NULL DEFAULT 'DRAFT',
                        created_at TEXT NOT NULL,
                        approved_at TEXT,
                        approved_by TEXT
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_learning_objectives_lesson ON learning_objectives(workspace_id, book_key, unit_key, lesson_key)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_learning_objectives_lesson_key ON learning_objectives(workspace_id, book_key, unit_key, lesson_key, objective_key)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS objective_concepts (
                        workspace_id TEXT NOT NULL,
                        objective_id TEXT NOT NULL,
                        concept_id TEXT NOT NULL,
                        approved_at TEXT NOT NULL,
                        approved_by TEXT NOT NULL,
                        PRIMARY KEY(objective_id, concept_id)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_objective_concepts_workspace ON objective_concepts(workspace_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_objective_concepts_concept ON objective_concepts(concept_id)")
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE questions ADD COLUMN included_in_lesson_pass_quiz INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE generation_drafts ADD COLUMN target_learner_id TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE questions ADD COLUMN cognitive_level TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE questions ADD COLUMN rubric_json TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN extraction_status TEXT NOT NULL DEFAULT 'COMPLETE'")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN missing_pages_json TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN warnings_json TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN source_type TEXT NOT NULL DEFAULT 'WORKSPACE_IMAGES'")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN chunk_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY'")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN sync_error TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE lesson_texts ADD COLUMN last_synced_at TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lesson_text_chunks (
                        workspace_id TEXT NOT NULL,
                        book_key TEXT NOT NULL,
                        unit_key TEXT NOT NULL,
                        lesson_key TEXT NOT NULL,
                        chunk_index INTEGER NOT NULL,
                        heading TEXT NOT NULL DEFAULT '',
                        content TEXT NOT NULL,
                        content_hash TEXT NOT NULL DEFAULT '',
                        updated_at TEXT NOT NULL,
                        PRIMARY KEY(workspace_id, book_key, unit_key, lesson_key, chunk_index)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_lesson_text_chunks_lesson ON lesson_text_chunks (workspace_id, book_key, unit_key, lesson_key, chunk_index)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_outbox (
                        id TEXT NOT NULL PRIMARY KEY,
                        entity_type TEXT NOT NULL,
                        entity_id TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        workspace_id TEXT NOT NULL DEFAULT '',
                        payload_ref TEXT NOT NULL DEFAULT '',
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        retry_count INTEGER NOT NULL DEFAULT 0,
                        last_error TEXT NOT NULL DEFAULT '',
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_sync_outbox_status ON sync_outbox (status, updated_at)")
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_sync_outbox_entity ON sync_outbox (entity_type, entity_id)")
            }
        }

        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN term_key TEXT DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS curriculum_grade_subjects (
                        grade_key TEXT NOT NULL,
                        subject_key TEXT NOT NULL,
                        PRIMARY KEY(grade_key, subject_key)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_curriculum_grade_subjects_subject ON curriculum_grade_subjects(subject_key)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS curriculum_grade_terms (
                        grade_key TEXT NOT NULL,
                        term_key TEXT NOT NULL,
                        PRIMARY KEY(grade_key, term_key)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS idx_curriculum_grade_terms_term ON curriculum_grade_terms(term_key)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS catalog_seed_state (
                        seed_key TEXT NOT NULL PRIMARY KEY,
                        applied_version INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // Backfill term_key for legacy books using partKey compatibility (P01->TERM_1, P02->TERM_2).
                db.execSQL("UPDATE books SET term_key = 'TERM_1' WHERE UPPER(COALESCE(partKey, '')) = 'P01' AND term_key IS NULL")
                db.execSQL("UPDATE books SET term_key = 'TERM_2' WHERE UPPER(COALESCE(partKey, '')) = 'P02' AND term_key IS NULL")
                // Seed built-in grades, terms, subjects, components, and links once.
                CurriculumCatalogSeedCallback.seedBuiltInCatalog(db)
            }
        }

        @Volatile
        private var instance: EduMiniDatabase? = null

        fun getInstance(context: Context): EduMiniDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EduMiniDatabase::class.java,
                    "edu-mini-local.db"
                )
                    .addMigrations(MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34)
                    // Never wipe user-authored books, drafts, questions, rubrics, or learner progress silently.
                    .addCallback(CurriculumCatalogSeedCallback())
                    .build()
                    .also { instance = it }
            }
        }
    }
}
