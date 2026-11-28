package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.repository.EduMiniRepository
import com.example.model.CloudDraft
import com.example.model.DraftRecord
import com.example.model.DraftStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ContentPublishViewModel(
    private val repository: EduMiniRepository,
    private val firestoreSync: FirestoreSyncRepository,
    private val currentUserId: String,
    private val isCloudAuthenticated: Boolean
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun publishDraft(draftId: String) {
        viewModelScope.launch {
            runCatching {
                repository.publishDraft(draftId)
                if (isCloudAuthenticated) {
                    val draft = repository.getDraft(draftId)
                    if (draft != null) {
                        firestoreSync.upsertDraft(currentUserId, draft)
                    }
                }
                _toastMessage.value = "تم نشر المحتوى للطالب بنجاح"
            }.onFailure { e ->
                _toastMessage.value = "فشل نشر المحتوى: ${e.localizedMessage}"
            }
        }
    }

    fun publishCloudDraft(cloudDraft: CloudDraft) {
        viewModelScope.launch {
            runCatching {
                val existing = repository.getDraft(cloudDraft.id)
                if (existing != null) {
                    repository.publishDraft(existing.id)
                    val updated = repository.getDraft(existing.id)
                    if (updated != null && isCloudAuthenticated) {
                        firestoreSync.upsertDraft(currentUserId, updated)
                    }
                } else {
                    val draftRecord = DraftRecord(
                        id = cloudDraft.id,
                        workspaceId = cloudDraft.workspaceId,
                        grade = cloudDraft.grade,
                        bookKey = cloudDraft.bookKey,
                        unitKey = cloudDraft.unitKey,
                        lessonKey = cloudDraft.lessonKey,
                        task = cloudDraft.taskTypeOrDefault(),
                        title = cloudDraft.title,
                        provider = cloudDraft.provider,
                        model = cloudDraft.model,
                        content = cloudDraft.content,
                        status = DraftStatus.PUBLISHED.id,
                        version = cloudDraft.version.toInt(),
                        createdAt = cloudDraft.createdAt?.toDate()?.toString() ?: java.time.Instant.now().toString()
                    )
                    repository.saveDraft(draftRecord)
                    if (isCloudAuthenticated) {
                        firestoreSync.upsertDraft(currentUserId, draftRecord)
                    }
                }
                _toastMessage.value = "تم نشر المسودة السحابية للطالب"
            }.onFailure { e ->
                _toastMessage.value = "فشل نشر المسودة السحابية: ${e.localizedMessage}"
            }
        }
    }
}
