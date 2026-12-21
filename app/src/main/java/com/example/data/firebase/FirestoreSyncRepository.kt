package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.model.AuthRoleDestination
import com.example.data.ai.AiModelDefinition
import com.example.model.CloudDraft
import com.example.model.CloudLessonText
import com.example.model.CloudLessonTextChunk
import com.example.model.CloudUserAccount
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import com.example.model.LessonProgress
import com.example.model.LessonRef
import com.example.model.LessonTextChunkRecord
import com.example.model.LessonTextRecord
import com.example.model.TaskType
import com.example.model.UserRole
import com.example.model.UserRoleResolution
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class FirestoreSyncRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()
) {
    constructor(context: Context) : this(
        db = safeFirestore(context),
        auth = safeAuth(context)
    )

    private fun requireFirestore(): FirebaseFirestore {
        return db ?: throw IllegalStateException("خدمة Firebase Firestore غير مهيأة في هذا البناء.")
    }

    private fun normalizeSha256(value: String, fieldName: String): String {
        val normalized = value.trim().lowercase()
        require(normalized.isEmpty() || normalized.matches(Regex("^[a-f0-9]{64}$"))) {
            "$fieldName must be empty or a 64-character SHA-256 hex digest."
        }
        return normalized
    }

    private fun requireUserId(): String {
        val firebaseAuth = auth
            ?: throw IllegalStateException("خدمة Firebase Auth غير مهيأة في هذا البناء (أضف google-services.json).")
        return firebaseAuth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل المزامنة مع السحابة.")
    }

    suspend fun resolveUserRole(
        userId: String,
        defaultDisplayName: String? = null
    ): Result<UserRoleResolution> {
        var docPath = "users/$userId"
        var currentOp = OperationType.GET
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تم تبديل الحساب؛ تم رفض قراءة صلاحية مستخدم آخر." }
            val docRef = requireFirestore().collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val linkedStudentIds = (snapshot.get("linkedStudentIds") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.distinct()
                    .orEmpty()
                val resolution = resolveUserRoleFromDocument(
                    roleValue = snapshot.getString("role"),
                    enrolledGradeKey = snapshot.getString("enrolledGradeKey"),
                    displayName = snapshot.getString("displayName") ?: defaultDisplayName,
                    documentExists = true,
                    linkedStudentIds = linkedStudentIds
                )
                Result.success(resolution)
            } else {
                currentOp = OperationType.CREATE
                val cleanDisplayName = defaultDisplayName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
                val createPayload = mapOf(
                    "userId" to uid,
                    "role" to CloudUserAccount.ROLE_STUDENT,
                    "displayName" to cleanDisplayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
                Result.success(
                    resolveUserRoleFromDocument(
                        roleValue = CloudUserAccount.ROLE_STUDENT,
                        enrolledGradeKey = null,
                        displayName = cleanDisplayName,
                        documentExists = false
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, currentOp, docPath)
            Result.failure(e)
        }
    }

    fun observeDrafts(userId: String): Flow<List<CloudDraft>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تم تبديل الحساب؛ تم رفض قراءة مسودات مستخدم آخر." }
        val firestore = requireFirestore()
        val path = "users/$uid/drafts"
        emitAll(
            firestore.collection("users")
                .document(uid)
                .collection("drafts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudDraft::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchDraftsSnapshot(userId: String): Result<List<CloudDraft>> {
        val path = "users/$userId/drafts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تم تبديل الحساب؛ تم رفض قراءة مسودات مستخدم آخر." }
            val snap = requireFirestore().collection("users")
                .document(uid)
                .collection("drafts")
                .get()
                .await()
            val items = snap.toObjects(
                CloudDraft::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchProgressSnapshot(userId: String): Result<List<LessonProgress>> {
        val path = "users/$userId/progress"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تم تبديل الحساب؛ تم رفض قراءة تقدم مستخدم آخر." }
            val snap = requireFirestore().collection("users")
                .document(uid)
                .collection("progress")
                .get()
                .await()
            val items = snap.toObjects(
                LessonProgress::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeProgress(userId: String): Flow<List<LessonProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "تم تبديل الحساب؛ تم رفض قراءة تقدم مستخدم آخر." }
        val firestore = requireFirestore()
        val path = "users/$uid/progress"
        emitAll(
            firestore.collection("users")
                .document(uid)
                .collection("progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LessonProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertDraft(
        userId: String,
        draft: DraftRecord
    ): Result<String> {
        val docId = draftDocId(draft.id)
        var docPath = "users/$userId/drafts/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeWorkspace = draft.workspaceId.trim().ifBlank { "default_ws" }.take(128)
            val safeGrade = draft.grade.trim().ifBlank { "G00" }.take(32)
            val safeBook = draft.bookKey.trim().ifBlank { "BOOK" }.take(64)
            val safeUnit = draft.unitKey.trim().ifBlank { "unit_01" }.take(64)
            val safeLesson = draft.lessonKey.trim().ifBlank { "lesson_01" }.take(64)
            val safeTitle = draft.title.trim().ifBlank { safeLesson }.take(200)
            val safeProvider = draft.provider.trim().ifBlank { "local" }.take(100)
            val safeModel = draft.model.trim().ifBlank { "local" }.take(120)
            val rawContent = draft.content.trim()
            require(rawContent.isNotEmpty()) { "محتوى المسودة فارغ ولا يمكن مزامنته." }
            require(rawContent.length <= MAX_DRAFT_CONTENT_CHARS) {
                "حجم محتوى المسودة (${rawContent.length} حرفاً) يتجاوز حد المستند السحابي ($MAX_DRAFT_CONTENT_CHARS). احفظ النص الطويل كمقاطع درس (`lesson_texts`) لمنع فقدان أجزاء منه."
            }
            val safeContent = rawContent
            val safeStatus = when (draft.status.uppercase()) {
                DraftStatus.APPROVED.id, DraftStatus.PUBLISHED.id, DraftStatus.ARCHIVED.id, DraftStatus.DRAFT.id ->
                    draft.status.uppercase()
                else -> DraftStatus.DRAFT.id
            }
            val safeVersion = draft.version.coerceIn(1, 10_000).toLong()
            val safeTemplateId = draft.templateId.trim().take(160)
            val safeTemplateVersion = draft.templateVersion.coerceIn(1, 10_000).toLong()
            val safeResponseSchemaHash = normalizeSha256(draft.responseSchemaHash, "responseSchemaHash")
            val safeRequestFingerprint = normalizeSha256(draft.requestFingerprint, "requestFingerprint")
            val safeContentHash = normalizeSha256(draft.contentHash, "contentHash")
            val safeSourcePdfHash = normalizeSha256(draft.sourcePdfHash, "sourcePdfHash")
            val safePromptUsed = draft.promptUsed.take(100_000)
            val safeResponseSchemaJson = draft.responseSchemaJson.take(100_000)
            val safeSourceIndexSha256 = normalizeSha256(draft.sourceIndexSha256, "sourceIndexSha256")
            val safeTargetLearnerId = if (draft.task == TaskType.REMEDIATION) {
                draft.targetLearnerId.trim().take(96)
            } else ""

            val docRef = requireFirestore().collection("users")
                .document(uid)
                .collection("drafts")
                .document(docId)
            docPath = docRef.path

            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "templateId" to safeTemplateId,
                        "templateVersion" to safeTemplateVersion,
                        "responseSchemaHash" to safeResponseSchemaHash,
                        "requestFingerprint" to safeRequestFingerprint,
                        "contentHash" to safeContentHash,
                        "sourcePdfHash" to safeSourcePdfHash,
                        "promptUsed" to safePromptUsed,
                        "responseSchemaJson" to safeResponseSchemaJson,
                        "sourceIndexSha256" to safeSourceIndexSha256,
                        "targetLearnerId" to safeTargetLearnerId,
                        "status" to safeStatus,
                        "version" to safeVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "workspaceId" to safeWorkspace,
                        "grade" to safeGrade,
                        "bookKey" to safeBook,
                        "unitKey" to safeUnit,
                        "lessonKey" to safeLesson,
                        "task" to draft.task.id,
                        "title" to safeTitle,
                        "provider" to safeProvider,
                        "model" to safeModel,
                        "content" to safeContent,
                        "templateId" to safeTemplateId,
                        "templateVersion" to safeTemplateVersion,
                        "responseSchemaHash" to safeResponseSchemaHash,
                        "requestFingerprint" to safeRequestFingerprint,
                        "contentHash" to safeContentHash,
                        "sourcePdfHash" to safeSourcePdfHash,
                        "promptUsed" to safePromptUsed,
                        "responseSchemaJson" to safeResponseSchemaJson,
                        "sourceIndexSha256" to safeSourceIndexSha256,
                        "targetLearnerId" to safeTargetLearnerId,
                        "status" to safeStatus,
                        "version" to safeVersion,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDraftStatus(
        userId: String,
        draftId: String,
        status: DraftStatus
    ): Result<Unit> {
        val validId = draftDocId(draftId)
        var docPath = "users/$userId/drafts/$validId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            val docRef = requireFirestore().collection("users")
                .document(uid)
                .collection("drafts")
                .document(validId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDraft(userId: String, draftId: String): Result<Unit> {
        val validId = draftDocId(draftId)
        var docPath = "users/$userId/drafts/$validId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            val docRef = requireFirestore().collection("users")
                .document(uid)
                .collection("drafts")
                .document(validId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertLessonProgress(
        userId: String,
        workspaceId: String,
        lesson: LessonRef,
        completed: Boolean,
        xpEarned: Int,
        scorePercent: Int,
        notes: String? = null,
        localLearnerId: String = com.example.model.LearnerProfile.DEFAULT_USER_ID
    ): Result<Unit> {
        val safeLearnerId = localLearnerId.trim().ifBlank { com.example.model.LearnerProfile.DEFAULT_USER_ID }.take(96)
        val docId = progressDocId(workspaceId, lesson.bookKey, lesson.unitKey, lesson.lessonKey, safeLearnerId)
        var docPath = "users/$userId/progress/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeWorkspace = workspaceId.trim().ifBlank { lesson.workspaceId }.ifBlank { "default_ws" }.take(128)
            val safeBook = lesson.bookKey.trim().ifBlank { "BOOK" }.take(64)
            val safeUnit = lesson.unitKey.trim().ifBlank { "unit_01" }.take(64)
            val safeLesson = lesson.lessonKey.trim().ifBlank { "lesson_01" }.take(64)
            val safeTitle = lesson.title.trim().ifBlank { safeLesson }.take(200)
            val safeXp = xpEarned.coerceIn(0, 100_000).toLong()
            val safeScore = scorePercent.coerceIn(0, 100).toLong()
            val cleanNotes = notes?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }

            val docRef = requireFirestore().collection("users")
                .document(uid)
                .collection("progress")
                .document(docId)
            docPath = docRef.path

            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "learnerId" to safeLearnerId,
                    "completed" to completed,
                    "xpEarned" to safeXp,
                    "scorePercent" to safeScore,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanNotes != null) {
                    updatePayload["notes"] = cleanNotes
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "learnerId" to safeLearnerId,
                    "workspaceId" to safeWorkspace,
                    "bookKey" to safeBook,
                    "unitKey" to safeUnit,
                    "lessonKey" to safeLesson,
                    "lessonTitle" to safeTitle,
                    "completed" to completed,
                    "xpEarned" to safeXp,
                    "scorePercent" to safeScore,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertLessonTextWithChunks(
        userId: String,
        record: LessonTextRecord,
        chunks: List<LessonTextChunkRecord>
    ): Result<String> {
        val docId = lessonTextDocId(record.workspaceId, record.bookKey, record.unitKey, record.lessonKey)
        var docPath = "users/$userId/lesson_texts/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user lesson text write." }
            val safeWorkspace = record.workspaceId.trim().ifBlank { "default_ws" }.take(128)
            val safeGrade = record.gradeKey.trim().ifBlank { "G00" }.take(32)
            val safeBook = record.bookKey.trim().ifBlank { "BOOK" }.take(64)
            val safeUnit = record.unitKey.trim().ifBlank { "unit_01" }.take(64)
            val safeLesson = record.lessonKey.trim().ifBlank { "lesson_01" }.take(64)
            val safeTitle = record.lessonTitle.trim().ifBlank { safeLesson }.take(200)
            val safePdfHash = normalizeSha256(record.sourcePdfHash, "sourcePdfHash")
            val safeIndexSha = normalizeSha256(record.sourceIndexSha256, "sourceIndexSha256")
            val safeContentHash = normalizeSha256(record.contentHash, "contentHash")
            val orderedChunks = chunks.sortedBy { it.chunkIndex }
            require(orderedChunks.all { it.content.length <= MAX_CHUNK_CONTENT_CHARS }) {
                "أحد مقاطع نص الدرس يتجاوز الحد المسموح للمستند السحابي ($MAX_CHUNK_CONTENT_CHARS حرفاً)."
            }

            val firestore = requireFirestore()
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("lesson_texts")
                .document(docId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            val remoteVersion = existingSnap.getLong("version") ?: 0L
            val remoteHash = existingSnap.getString("contentHash").orEmpty()
            if (existingSnap.exists() && remoteVersion > record.version.toLong() && remoteHash != safeContentHash) {
                return Result.failure(
                    LessonTextSyncConflictException(
                        "توجد نسخة سحابية أحدث (الإصدار $remoteVersion مقابل المحلي ${record.version})."
                    )
                )
            }

            val metadata = mutableMapOf<String, Any>(
                "userId" to uid,
                "workspaceId" to safeWorkspace,
                "gradeKey" to safeGrade,
                "bookKey" to safeBook,
                "unitKey" to safeUnit,
                "lessonKey" to safeLesson,
                "lessonTitle" to safeTitle,
                "extractionMethod" to record.extractionMethod.trim().ifBlank { "ai_approved" }.take(40),
                "extractionStatus" to record.extractionStatus.trim().ifBlank { "COMPLETE" }.take(24),
                "sourceType" to record.sourceType.trim().ifBlank { "WORKSPACE_IMAGES" }.take(32),
                "sourcePdfHash" to safePdfHash,
                "sourceIndexSha256" to safeIndexSha,
                "contentHash" to safeContentHash,
                "missingPagesJson" to record.missingPagesJson.take(4_000),
                "warningsJson" to record.warningsJson.take(8_000),
                "chunkCount" to orderedChunks.size.toLong(),
                "version" to record.version.coerceIn(1, 10_000).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.sourcePages?.trim()?.take(64)?.takeIf { it.isNotEmpty() }?.let {
                metadata["sourcePages"] = it
            }
            if (!existingSnap.exists()) {
                metadata["createdAt"] = FieldValue.serverTimestamp()
            }

            val chunksCol = docRef.collection("chunks")
            val existingChunkDocs = chunksCol.get().await().documents
            val batch = firestore.batch()
            if (existingSnap.exists()) {
                metadata.remove("userId")
                metadata.remove("workspaceId")
                metadata.remove("bookKey")
                metadata.remove("unitKey")
                metadata.remove("lessonKey")
                metadata.remove("gradeKey")
                batch.update(docRef, metadata)
            } else {
                batch.set(docRef, metadata)
            }
            val newChunkIds = mutableSetOf<String>()
            orderedChunks.forEach { chunk ->
                val chunkDocId = chunk.chunkIndex.toString().padStart(5, '0')
                newChunkIds += chunkDocId
                batch.set(
                    chunksCol.document(chunkDocId),
                    mapOf(
                        "chunkIndex" to chunk.chunkIndex.toLong(),
                        "heading" to chunk.heading.take(200),
                        "content" to chunk.content,
                        "contentHash" to normalizeSha256(chunk.contentHash, "chunkContentHash"),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            existingChunkDocs.filter { it.id !in newChunkIds }.forEach { stale ->
                batch.delete(stale.reference)
            }
            batch.commit().await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchLessonTextsWithChunks(
        userId: String
    ): Result<List<Pair<CloudLessonText, List<CloudLessonTextChunk>>>> {
        val path = "users/$userId/lesson_texts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user lesson text read." }
            val col = requireFirestore().collection("users")
                .document(uid)
                .collection("lesson_texts")
            val snap = col.get().await()
            val items = snap.documents.mapNotNull { doc ->
                val meta = doc.toObject(CloudLessonText::class.java) ?: return@mapNotNull null
                val chunkSnap = doc.reference.collection("chunks")
                    .orderBy("chunkIndex")
                    .get()
                    .await()
                val chunks = chunkSnap.toObjects(CloudLessonTextChunk::class.java)
                meta to chunks
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLessonTextWithChunks(
        userId: String,
        workspaceId: String,
        bookKey: String,
        unitKey: String,
        lessonKey: String
    ): Result<Unit> {
        val docId = lessonTextDocId(workspaceId, bookKey, unitKey, lessonKey)
        var docPath = "users/$userId/lesson_texts/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user lesson text delete." }
            val docRef = requireFirestore().collection("users")
                .document(uid)
                .collection("lesson_texts")
                .document(docId)
            docPath = docRef.path
            val chunkDocs = docRef.collection("chunks").get().await().documents
            val batch = requireFirestore().batch()
            chunkDocs.forEach { batch.delete(it.reference) }
            batch.delete(docRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchLinkedStudentProgress(studentUserId: String): Result<List<LessonProgress>> {
        val cleanStudent = studentUserId.trim()
        val path = "users/$cleanStudent/progress"
        return try {
            requireUserId()
            require(cleanStudent.isNotEmpty() && VALID_ID_REGEX.matches(cleanStudent)) {
                "معرّف الطالب غير صالح."
            }
            val snap = requireFirestore().collection("users")
                .document(cleanStudent)
                .collection("progress")
                .get()
                .await()
            Result.success(
                snap.toObjects(
                    LessonProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    class LessonTextSyncConflictException(message: String) : IllegalStateException(message)

    /**
     * System-wide catalogue. All signed-in users can read; Firestore rules
     * restrict every mutation to accounts whose users/{uid}.role is admin.
     */
    /**
     * System-administrator access is provisioned out-of-band in
     * system_admins/{uid}; normal teacher/admin role documents do not grant it.
     */
    suspend fun isSystemAdmin(): Boolean {
        val uid = requireUserId()
        val firestore = requireFirestore()
        val user = firestore.collection("users").document(uid).get().await()
        if (user.getString("role") != "admin") return false
        val access = firestore.collection("system_admins").document(uid).get().await()
        val permissions = access.get("permissions") as? List<*>
        return access.exists() &&
            access.getBoolean("enabled") == true &&
            permissions?.contains("manage_ai_models") == true
    }

    suspend fun fetchAiModelCatalog(): List<AiModelDefinition> {
        requireUserId()
        return requireFirestore().collection("ai_model_catalog").get().await().documents.mapNotNull { document ->
            val modelId = document.getString("modelId") ?: document.id
            val providerId = document.getString("provider") ?: return@mapNotNull null
            AiModelDefinition(
                modelId = modelId,
                displayName = document.getString("displayName") ?: modelId,
                provider = com.example.model.ProviderType.fromId(providerId),
                lifecycleStatus = document.getString("lifecycleStatus") ?: AiModelDefinition.STATUS_AVAILABLE,
                replacementModelId = document.getString("replacementModelId"),
                isDefault = document.getBoolean("isDefault") ?: false,
                isEnabled = document.getBoolean("isEnabled") ?: true,
                supportsGenerateContent = document.getBoolean("supportsGenerateContent") ?: true,
                source = document.getString("source") ?: AiModelDefinition.SOURCE_USER
            )
        }.sortedWith(compareBy<AiModelDefinition> { it.provider.id }.thenByDescending { it.isDefault }.thenBy { it.displayName })
    }

    fun observeAiModelCatalog(): Flow<List<AiModelDefinition>> = flow {
        requireUserId()
        emitAll(
            requireFirestore().collection("ai_model_catalog")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { document ->
                        val modelId = document.getString("modelId") ?: document.id
                        val providerId = document.getString("provider") ?: return@mapNotNull null
                        AiModelDefinition(
                            modelId = modelId,
                            displayName = document.getString("displayName") ?: modelId,
                            provider = com.example.model.ProviderType.fromId(providerId),
                            lifecycleStatus = document.getString("lifecycleStatus") ?: AiModelDefinition.STATUS_AVAILABLE,
                            replacementModelId = document.getString("replacementModelId"),
                            isDefault = document.getBoolean("isDefault") ?: false,
                            isEnabled = document.getBoolean("isEnabled") ?: true,
                            supportsGenerateContent = document.getBoolean("supportsGenerateContent") ?: true,
                            source = document.getString("source") ?: AiModelDefinition.SOURCE_USER
                        )
                    }.sortedWith(compareBy<AiModelDefinition> { it.provider.id }.thenByDescending { it.isDefault }.thenBy { it.displayName })
                }
        )
    }

    suspend fun upsertAiModelDefinition(model: AiModelDefinition) {
        requireUserId()
        val normalized = model.copy(
            modelId = model.modelId.trim(),
            displayName = model.displayName.trim()
        )
        require(normalized.modelId.matches(Regex("^[A-Za-z0-9._:-]{1,120}$"))) { "معرّف النموذج غير صالح." }
        require(normalized.displayName.isNotBlank() && normalized.displayName.length <= 120) { "اسم النموذج مطلوب وبحد أقصى 120 حرفاً." }
        require(!normalized.isDefault || (normalized.isEnabled && normalized.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED)) {
            "لا يمكن جعل نموذج معطّل أو متقاعد هو النموذج الافتراضي."
        }
        val payload = mutableMapOf<String, Any>(
            "modelId" to normalized.modelId,
            "displayName" to normalized.displayName,
            "provider" to normalized.provider.id,
            "lifecycleStatus" to normalized.lifecycleStatus,
            "isDefault" to normalized.isDefault,
            "isEnabled" to normalized.isEnabled,
            "supportsGenerateContent" to normalized.supportsGenerateContent,
            "source" to normalized.source,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        normalized.replacementModelId?.takeIf { it.isNotBlank() }?.let { payload["replacementModelId"] = it }
        requireFirestore().collection("ai_model_catalog").document(normalized.modelId)
            .set(payload).await()
    }

    suspend fun renameAiModelDefinition(originalModelId: String, model: AiModelDefinition) {
        requireUserId()
        val firestore = requireFirestore()
        val collection = firestore.collection("ai_model_catalog")
        val oldRef = collection.document(originalModelId)
        val newModelId = model.modelId.trim()
        require(newModelId.matches(Regex("^[A-Za-z0-9._:-]{1,120}$"))) { "معرّف النموذج الجديد غير صالح." }
        if (newModelId == originalModelId) {
            upsertAiModelDefinition(model)
            return
        }
        val oldSnapshot = oldRef.get().await()
        require(oldSnapshot.exists()) { "النموذج الأصلي غير موجود في الكتالوج المركزي." }
        require(!collection.document(newModelId).get().await().exists()) { "معرّف النموذج الجديد مستخدم بالفعل." }
        val normalized = model.copy(modelId = newModelId, displayName = model.displayName.trim())
        require(normalized.displayName.isNotBlank() && normalized.displayName.length <= 120) { "اسم النموذج مطلوب وبحد أقصى 120 حرفاً." }
        require(!normalized.isDefault || (normalized.isEnabled && normalized.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED)) {
            "لا يمكن جعل نموذج معطّل أو متقاعد هو النموذج الافتراضي."
        }
        val payload = mutableMapOf<String, Any>(
            "modelId" to normalized.modelId,
            "displayName" to normalized.displayName,
            "provider" to normalized.provider.id,
            "lifecycleStatus" to normalized.lifecycleStatus,
            "isDefault" to normalized.isDefault,
            "isEnabled" to normalized.isEnabled,
            "supportsGenerateContent" to normalized.supportsGenerateContent,
            "source" to normalized.source,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        normalized.replacementModelId?.takeIf { it.isNotBlank() }?.let { payload["replacementModelId"] = it }
        val batch = firestore.batch()
        batch.set(collection.document(newModelId), payload)
        if (oldSnapshot.getBoolean("isDefault") == true) {
            batch.update(oldRef, "isDefault", false)
        }
        batch.commit().await()
        oldRef.delete().await()
    }

    suspend fun deleteAiModelDefinition(modelId: String) {
        requireUserId()
        val ref = requireFirestore().collection("ai_model_catalog").document(modelId)
        val snapshot = ref.get().await()
        require(snapshot.exists()) { "النموذج غير موجود في الكتالوج المركزي." }
        require(snapshot.getBoolean("isDefault") != true) { "عيّن نموذجاً افتراضياً بديلاً قبل حذف النموذج." }
        ref.delete().await()
    }

    suspend fun setDefaultAiModel(provider: com.example.model.ProviderType, modelId: String) {
        requireUserId()
        val collection = requireFirestore().collection("ai_model_catalog")
        val target = collection.document(modelId).get().await()
        require(target.exists()) { "النموذج المحدد غير موجود في الكتالوج المركزي." }
        require(target.getString("provider") == provider.id && target.getBoolean("isEnabled") != false &&
            target.getBoolean("supportsGenerateContent") != false &&
            target.getString("lifecycleStatus") != AiModelDefinition.STATUS_DEPRECATED) {
            "النموذج المحدد غير متاح لمزود الخدمة."
        }
        val providerModels = collection.whereEqualTo("provider", provider.id).get().await()
        val batch = requireFirestore().batch()
        providerModels.documents.forEach { document ->
            batch.update(document.reference, "isDefault", document.id == modelId)
        }
        batch.commit().await()
    }

    companion object {
        const val MAX_DRAFT_CONTENT_CHARS = 200_000
        const val MAX_CHUNK_CONTENT_CHARS = 60_000
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

        fun lessonTextDocId(
            workspaceId: String,
            bookKey: String,
            unitKey: String,
            lessonKey: String
        ): String = sanitizeId("ltext", workspaceId, bookKey, unitKey, lessonKey)

        fun resolveUserRoleFromDocument(
            roleValue: String?,
            enrolledGradeKey: String? = null,
            displayName: String? = null,
            documentExists: Boolean = true,
            linkedStudentIds: List<String> = emptyList()
        ): UserRoleResolution {
            val normalizedRole = roleValue?.trim()?.lowercase().orEmpty()
            val cleanDisplayName = displayName?.trim()?.takeIf { it.isNotBlank() }
            val cleanLinks = linkedStudentIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return when (normalizedRole) {
                CloudUserAccount.ROLE_ADMIN -> UserRoleResolution(
                    rawRole = CloudUserAccount.ROLE_ADMIN,
                    resolvedRole = UserRole.ADMIN,
                    destination = AuthRoleDestination.ADMIN_DASHBOARD,
                    enrolledGradeKey = null,
                    displayName = cleanDisplayName,
                    documentExists = documentExists
                )
                CloudUserAccount.ROLE_PARENT, "guardian" -> UserRoleResolution(
                    rawRole = CloudUserAccount.ROLE_PARENT,
                    resolvedRole = UserRole.PARENT,
                    destination = AuthRoleDestination.PARENT_DASHBOARD,
                    enrolledGradeKey = enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
                    displayName = cleanDisplayName,
                    documentExists = documentExists,
                    linkedStudentIds = cleanLinks
                )
                else -> UserRoleResolution(
                    rawRole = CloudUserAccount.ROLE_STUDENT,
                    resolvedRole = UserRole.LEARNER,
                    destination = AuthRoleDestination.STUDENT_VIEW,
                    enrolledGradeKey = enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() },
                    displayName = cleanDisplayName,
                    documentExists = documentExists
                )
            }
        }

        fun draftDocId(rawDraftId: String): String {
            val trimmed = rawDraftId.trim()
            return if (VALID_ID_REGEX.matches(trimmed)) trimmed else sanitizeId("draft", trimmed)
        }

        fun progressDocId(
            workspaceId: String,
            bookKey: String,
            unitKey: String,
            lessonKey: String,
            localLearnerId: String = com.example.model.LearnerProfile.DEFAULT_USER_ID
        ): String {
            val normalizedLearner = localLearnerId.trim().ifBlank { com.example.model.LearnerProfile.DEFAULT_USER_ID }
            return if (normalizedLearner == com.example.model.LearnerProfile.DEFAULT_USER_ID) {
                sanitizeId("prog", workspaceId, bookKey, unitKey, lessonKey)
            } else {
                sanitizeId("prog", workspaceId, normalizedLearner, bookKey, unitKey, lessonKey)
            }
        }

        private fun sanitizeId(prefix: String, vararg parts: String): String {
            val joined = parts.joinToString("_") { it.trim() }
            val cleaned = joined.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
            val hash = sha1Short(joined)
            val base = if (cleaned.isEmpty()) prefix else "${prefix}_${cleaned}"
            val maxBaseLen = 128 - hash.length - 1
            return "${base.take(maxBaseLen)}_$hash"
        }

        private fun sha1Short(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.take(6).joinToString("") { "%02x".format(it) }
        }

        private fun safeFirestore(context: Context): FirebaseFirestore? {
            if (!com.example.EduMiniApplication.ensureFirebaseInitialized(context)) return null
            return try {
                val dbId = context.applicationContext.getString(R.string.firestore_database_id).trim()
                if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
            } catch (_: Exception) {
                null
            }
        }

        private fun safeAuth(context: Context): FirebaseAuth? {
            if (!com.example.EduMiniApplication.ensureFirebaseInitialized(context)) return null
            return try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
        }
    }
}
