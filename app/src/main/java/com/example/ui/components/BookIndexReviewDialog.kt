package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookMetadataMapper
import com.example.data.workspace.PdfImageRenderProfile
import com.example.ui.BookIndexReviewUiState
import com.example.ui.WorkspaceOperationProgress
import com.example.ui.theme.EduBg

/**
 * Full-screen dialog wrapper hosting the modular [BookIndexReviewScreen] component.
 */
@Composable
fun BookIndexReviewDialog(
    state: BookIndexReviewUiState,
    isBusy: Boolean,
    progressStage: String? = null,
    progressPercent: Int? = null,
    operationProgress: WorkspaceOperationProgress? = null,
    onUpdateDraft: ((BookIndexIntakeDraft) -> BookIndexIntakeDraft) -> Unit,
    onSelectTemplate: (String) -> Unit = {},
    onUpdateDiscoveryHints: (String) -> Unit = {},
    onUpdateTocPageRange: (String, String) -> Unit = { _, _ -> },
    onTogglePreserveConfirmed: (Boolean) -> Unit = {},
    onRunSelectedTemplate: (() -> Unit)? = null,
    onRetryAiDiscovery: () -> Unit,
    onPreviewPdf: () -> Unit,
    onApproveAndSplit: () -> Unit,
    onRegisterBookOnly: () -> Unit = {},
    onCancelRegistration: () -> Unit = {},
    onClearConversionOutcome: () -> Unit = {},
    onSelectRenderProfile: (PdfImageRenderProfile) -> Unit = {},
    availableGrades: Map<String, String> = BookMetadataMapper.allGrades(),
    availableSubjects: Map<String, String> = BookMetadataMapper.allSubjects(),
    availableComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    workspaceRoot: String? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(22.dp),
            color = EduBg
        ) {
            BookIndexReviewScreen(
                state = state,
                isBusy = isBusy,
                progressStage = progressStage,
                progressPercent = progressPercent,
                operationProgress = operationProgress,
                onUpdateDraft = onUpdateDraft,
                onSelectTemplate = onSelectTemplate,
                onUpdateDiscoveryHints = onUpdateDiscoveryHints,
                onUpdateTocPageRange = onUpdateTocPageRange,
                onTogglePreserveConfirmed = onTogglePreserveConfirmed,
                onRunSelectedTemplate = onRunSelectedTemplate,
                onRetryAiDiscovery = onRetryAiDiscovery,
                onPreviewPdf = onPreviewPdf,
                onApproveAndSplit = onApproveAndSplit,
                onRegisterBookOnly = onRegisterBookOnly,
                onCancelRegistration = onCancelRegistration,
                onClearConversionOutcome = onClearConversionOutcome,
                onSelectRenderProfile = onSelectRenderProfile,
                availableGrades = availableGrades,
                availableSubjects = availableSubjects,
                availableComponentsBySubject = availableComponentsBySubject,
                workspaceRoot = workspaceRoot,
                onClose = onDismiss,
                applySystemBarsPadding = true
            )
        }
    }
}
