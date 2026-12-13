package com.example.ui.components

import androidx.activity.compose.BackHandler
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.data.workspace.BookIndexDraftEditor
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookMetadataMapper
import com.example.data.workspace.BookIndexTemplate
import com.example.data.workspace.IndexAssignmentStatus
import com.example.data.workspace.IndexDiscoveryMethod
import com.example.data.workspace.IndexSourceLayout
import com.example.data.workspace.PdfImageRenderProfile
import com.example.ui.BookIndexReviewUiState
import com.example.ui.WorkspaceOperationProgress
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import kotlin.math.roundToInt

/**
 * Reusable Review and Edit Jetpack Compose screen component for modifying an indexed PDF
 * workspace's metadata (book title, grade/subject/component, parts, offset, units, and lessons)
 * prior to canonical Room persistence and PDF slicing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookIndexReviewScreen(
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
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    applySystemBarsPadding: Boolean = false
) {
    BackHandler(enabled = !isBusy) { onClose() }

    val draft = state.draft
    val fileSuggestion = remember(state.pdfInfo.fileName, availableGrades, availableSubjects) {
        if (state.isRegistrationStage) {
            BookIndexDraftEditor.suggestFromFileName(
                fileName = state.pdfInfo.fileName,
                availableGrades = availableGrades,
                availableSubjects = availableSubjects
            )
        } else null
    }
    val registeredBookRelativePath = remember(
        draft.gradeKey, draft.editionKey, draft.subjectKey, draft.componentKey,
        draft.sourceLayout, draft.partKey, state.isRegistered
    ) {
        if (!state.isRegistered) null else runCatching {
            com.example.data.workspace.RoomBookIndexProjection.canonicalBookIdentity(
                gradeKey = draft.gradeKey,
                editionKey = draft.editionKey,
                subjectKey = draft.subjectKey,
                componentKey = draft.componentKey,
                sourceLayout = draft.sourceLayout,
                partKey = draft.partKey
            ).canonicalBookRel
        }.getOrNull()
    }
    val validationErrors = remember(draft) { draft.validationErrors() }
    val coverageSummary = remember(draft) { BookIndexDraftEditor.summarize(draft) }
    val awaitingArchiveViewer = state.isRegistered && draft.units.isEmpty()
    val canApprove = validationErrors.isEmpty() && !isBusy && !state.isDiscovering &&
        !awaitingArchiveViewer && draft.units.isNotEmpty()
    val registrationErrors = remember(
        draft, state.coverPreviewPath, availableGrades, availableSubjects, availableComponentsBySubject
    ) {
        buildList {
            val canonicalSubjectName = availableSubjects[draft.subjectKey.uppercase()]
            if (canonicalSubjectName.isNullOrBlank()) add("اختر المادة من القائمة")
            else if (draft.bookTitle != canonicalSubjectName) add("عنوان الكتاب يجب أن يطابق اسم المادة المختارة")
            if (draft.gradeKey.uppercase() !in availableGrades) add("اختر الصف الدراسي")
            if (com.example.data.workspace.WorkspacePathContract.normalizeEditionYear(draft.editionKey) == null) add("أدخل سنة الطبعة (4 أرقام)")
            if (!draft.componentKey.isNullOrBlank() &&
                draft.componentKey.uppercase() !in availableComponentsBySubject[draft.subjectKey.uppercase()].orEmpty()
            ) add("القسم المحدد غير مرتبط بالمادة")
            if (draft.sourceLayout == IndexSourceLayout.UNKNOWN) add("حدد بنية ملف الكتاب")
            if (draft.sourceLayoutEvidence.isBlank()) add("أدخل سبب تصنيف بنية الملف")
            if (draft.sourceLayout == IndexSourceLayout.SINGLE_PART_FILE && draft.partKey !in setOf("P01", "P02")) add("حدد الجزء الأول أو الثاني")
            if (draft.sourceLayout == IndexSourceLayout.MERGED_PARTS_FILE && draft.partKey != "BOTH") add("الكتاب الكامل يتطلب اختيار الجزأين معاً")
            if (state.coverPreviewPath.isNullOrBlank()) add("معاينة الغلاف غير متاحة")
        }
    }
    val canRegister = registrationErrors.isEmpty() && !isBusy
    val expandedUnits = remember { mutableStateMapOf<Int, Boolean>() }

    fun swapExpandedIndices(a: Int, b: Int) {
        val currentA = expandedUnits[a]
        val currentB = expandedUnits[b]
        if (currentB != null) expandedUnits[a] = currentB else expandedUnits.remove(a)
        if (currentA != null) expandedUnits[b] = currentA else expandedUnits.remove(b)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("book_index_review_screen")
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (applySystemBarsPadding) Modifier.statusBarsPadding() else Modifier)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (state.isRegistrationStage) R.string.registration_screen_title
                            else R.string.review_screen_title
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    val confidenceBadge = draft.discoveryConfidence?.let {
                        " • ثقة ${(it * 100).roundToInt()}%"
                    }.orEmpty()
                    val methodLabel = when (draft.discoveryMethod) {
                        IndexDiscoveryMethod.AI_PROMPT -> "الذكاء الاصطناعي"
                        IndexDiscoveryMethod.BUILT_IN_TEMPLATE -> "التحليل المحلي"
                    }
                    val headerSubtitle = if (state.isRegistrationStage) {
                        "${state.pdfInfo.fileName} • ${state.pdfInfo.totalPages} صفحة • إعداد وتحويل الصفحات"
                    } else {
                        "${state.pdfInfo.fileName} • ${state.pdfInfo.totalPages} صفحة • ${state.aiModel ?: methodLabel}$confidenceBadge"
                    }
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                    )
                }
                IconButton(
                    onClick = { if (!isBusy) onClose() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("book_index_review_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.review_screen_close_cd),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        if (isBusy || state.isDiscovering) {
            val activeStage = operationProgress?.stage?.takeIf { it.isNotBlank() }
                ?: progressStage?.takeIf { it.isNotBlank() }
                ?: if (state.isDiscovering) {
                    stringResource(R.string.review_discovering_stage)
                } else {
                    stringResource(R.string.review_splitting_stage)
                }
            val pct = operationProgress?.percent ?: progressPercent
            Surface(color = EduWhite, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            operationProgress?.phaseLabel?.takeIf { it.isNotBlank() }?.let { phase ->
                                Text(
                                    text = phase,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = activeStage,
                                style = MaterialTheme.typography.bodySmall,
                                color = EduGreenDark,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (operationProgress?.canCancel == true) {
                            OutlinedButton(
                                onClick = onCancelRegistration,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, EduRed),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("book_registration_cancel_button")
                            ) {
                                Text("إيقاف", color = EduRed, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (pct != null && pct in 0..100) {
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = EduGreen,
                            trackColor = EduLine
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = EduGreen,
                            trackColor = EduLine
                        )
                    }
                    val completed = operationProgress?.completedCount
                    val total = operationProgress?.totalCount
                    val remaining = operationProgress?.remainingCount
                    if (completed != null && total != null && total > 0) {
                        Text(
                            text = "الصفحات: $completed من $total • المتبقي: ${remaining ?: 0}" +
                                (pct?.let { " • $it%" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = EduInk
                        )
                    }
                    operationProgress?.verificationStatus?.takeIf { it.isNotBlank() }?.let { verification ->
                        Text(
                            text = verification,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted
                        )
                    }
                }
            }
        }

        // Responsive editor body: 2-pane on wide screens, unified scroll on compact/medium
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val useTwoPaneLayout = maxWidth >= 840.dp
            if (useTwoPaneLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.isRegistrationStage) {
                            PdfSourceSummaryCard(
                                pdfInfo = state.pdfInfo,
                                draft = draft,
                                coverPreviewPath = state.coverPreviewPath,
                                selectedProfile = state.renderProfile,
                                availableComponentsBySubject = availableComponentsBySubject,
                                fileSuggestion = fileSuggestion,
                                onApplySuggestion = { suggestion ->
                                    onUpdateDraft { BookIndexDraftEditor.applyFileNameSuggestion(it, suggestion) }
                                }
                            )
                        } else {
                            CoverPreviewCard(state.coverPreviewPath, draft, availableComponentsBySubject)
                        }
                        if (state.isRegistered && !awaitingArchiveViewer && !workspaceRoot.isNullOrBlank() && registeredBookRelativePath != null) {
                            BookTocImageSelector(
                                workspaceRoot = workspaceRoot,
                                bookRelativePath = registeredBookRelativePath,
                                totalPdfPages = state.pdfInfo.totalPages,
                                startPage = state.tocPageStartInput,
                                endPage = state.tocPageEndInput,
                                onRangeChanged = onUpdateTocPageRange
                            )
                        }
                        if (!state.isRegistrationStage && !awaitingArchiveViewer) {
                            ReviewQuickToolsPanel(
                                state = state,
                                draft = draft,
                                isBusy = isBusy,
                                onPreviewPdf = onPreviewPdf,
                                showPdfPreview = !state.isRegistered,
                                onSelectTemplate = onSelectTemplate,
                                onUpdateDiscoveryHints = onUpdateDiscoveryHints,
                                onUpdateTocPageRange = onUpdateTocPageRange,
                                onTogglePreserveConfirmed = onTogglePreserveConfirmed,
                                onRunSelectedTemplate = onRunSelectedTemplate,
                                onRetryAiDiscovery = onRetryAiDiscovery
                            )
                            BookIndexCoverageSummaryCard(
                                draft = draft,
                                summary = coverageSummary,
                                onConfirmAll = {
                                    onUpdateDraft { BookIndexDraftEditor.confirmAllUnitsAndLessons(it) }
                                }
                            )
                        }
                        if (!awaitingArchiveViewer) {
                            BookMetadataReviewCard(
                                draft = draft,
                                onUpdateDraft = onUpdateDraft,
                                availableGrades = availableGrades,
                                availableSubjects = availableSubjects,
                                availableComponentsBySubject = availableComponentsBySubject
                            )
                            SourceLayoutAndPartsCard(draft = draft, onUpdateDraft = onUpdateDraft)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (state.isRegistrationStage) {
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            state.conversionOutcome?.let { outcome ->
                                BookConversionOutcomeCard(
                                    outcome = outcome,
                                    resumableSummary = state.resumableSummary,
                                    isBusy = isBusy,
                                    onRetryOrResume = onRegisterBookOnly,
                                    onDismissOutcome = onClearConversionOutcome
                                )
                            }
                            PdfRenderSettingsCard(
                                pdfInfo = state.pdfInfo,
                                selectedProfile = state.renderProfile,
                                isBusy = isBusy,
                                resumableSummary = state.resumableSummary,
                                onSelectProfile = onSelectRenderProfile
                            )
                        }
                    } else if (awaitingArchiveViewer) {
                        Column(
                            modifier = Modifier.weight(0.57f).fillMaxHeight().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RegistrationCompleteNotice(totalPdfPages = state.pdfInfo.totalPages)
                        }
                    } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "units_header") {
                            UnitsSectionHeader(
                                draft = draft,
                                onAddUnit = {
                                    onUpdateDraft { current ->
                                        val nextIndex = current.units.size
                                        val (updated, _) = BookIndexDraftEditor.addUnit(current)
                                        expandedUnits[nextIndex] = true
                                        updated
                                    }
                                }
                            )
                        }
                        if (draft.units.isEmpty()) {
                            item(key = "empty_units") { EmptyUnitsNoticeCard() }
                        }
                        itemsIndexed(
                            items = draft.units,
                            key = { index, unit -> "${unit.unitKey}_$index" }
                        ) { unitIndex, unit ->
                            val isExpanded = expandedUnits[unitIndex]
                                ?: (unitIndex == 0 || unit.assignmentStatus == IndexAssignmentStatus.NEEDS_REVIEW)
                            UnitReviewCard(
                                unitIndex = unitIndex,
                                unitCount = draft.units.size,
                                unit = unit,
                                draft = draft,
                                expanded = isExpanded,
                                onToggleExpand = { expandedUnits[unitIndex] = !isExpanded },
                                onMoveUp = {
                                    if (unitIndex > 0) {
                                        swapExpandedIndices(unitIndex, unitIndex - 1)
                                        onUpdateDraft { BookIndexDraftEditor.moveUnit(it, unitIndex, unitIndex - 1) }
                                    }
                                },
                                onMoveDown = {
                                    if (unitIndex < draft.units.lastIndex) {
                                        swapExpandedIndices(unitIndex, unitIndex + 1)
                                        onUpdateDraft { BookIndexDraftEditor.moveUnit(it, unitIndex, unitIndex + 1) }
                                    }
                                },
                                onUpdateDraft = onUpdateDraft,
                                onRemoveUnit = {
                                    expandedUnits.remove(unitIndex)
                                    onUpdateDraft { BookIndexDraftEditor.removeUnit(it, unitIndex) }
                                }
                            )
                        }
                        if (validationErrors.isNotEmpty()) {
                            item(key = "validation_errors_card") {
                                ValidationErrorsSummaryCard(validationErrors)
                            }
                        }
                    }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .testTag("book_index_review_lazy_list"),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.isRegistrationStage) {
                            state.conversionOutcome?.let { outcome ->
                                item(key = "conversion_outcome") {
                                    BookConversionOutcomeCard(
                                        outcome = outcome,
                                        resumableSummary = state.resumableSummary,
                                        isBusy = isBusy,
                                        onRetryOrResume = onRegisterBookOnly,
                                        onDismissOutcome = onClearConversionOutcome
                                    )
                                }
                            }
                            item(key = "pdf_source_summary") {
                                PdfSourceSummaryCard(
                                    pdfInfo = state.pdfInfo,
                                    draft = draft,
                                    coverPreviewPath = state.coverPreviewPath,
                                    selectedProfile = state.renderProfile,
                                    availableComponentsBySubject = availableComponentsBySubject,
                                    fileSuggestion = fileSuggestion,
                                    onApplySuggestion = { suggestion ->
                                        onUpdateDraft { BookIndexDraftEditor.applyFileNameSuggestion(it, suggestion) }
                                    }
                                )
                            }
                            item(key = "pdf_render_settings") {
                                PdfRenderSettingsCard(
                                    pdfInfo = state.pdfInfo,
                                    selectedProfile = state.renderProfile,
                                    isBusy = isBusy,
                                    resumableSummary = state.resumableSummary,
                                    onSelectProfile = onSelectRenderProfile
                                )
                            }
                        } else {
                            item(key = "cover_preview") { CoverPreviewCard(state.coverPreviewPath, draft, availableComponentsBySubject) }
                        }
                        if (state.isRegistered && !awaitingArchiveViewer && !workspaceRoot.isNullOrBlank() && registeredBookRelativePath != null) {
                            item(key = "book_toc_image_selector") {
                                BookTocImageSelector(
                                    workspaceRoot = workspaceRoot,
                                    bookRelativePath = registeredBookRelativePath,
                                    totalPdfPages = state.pdfInfo.totalPages,
                                    startPage = state.tocPageStartInput,
                                    endPage = state.tocPageEndInput,
                                    onRangeChanged = onUpdateTocPageRange
                                )
                            }
                        }
                        if (!state.isRegistrationStage && !awaitingArchiveViewer) item(key = "tools_bar") {
                            ReviewQuickToolsPanel(
                                state = state,
                                draft = draft,
                                isBusy = isBusy,
                                onPreviewPdf = onPreviewPdf,
                                showPdfPreview = !state.isRegistered,
                                onSelectTemplate = onSelectTemplate,
                                onUpdateDiscoveryHints = onUpdateDiscoveryHints,
                                onUpdateTocPageRange = onUpdateTocPageRange,
                                onTogglePreserveConfirmed = onTogglePreserveConfirmed,
                                onRunSelectedTemplate = onRunSelectedTemplate,
                                onRetryAiDiscovery = onRetryAiDiscovery
                            )
                        }
                        if (!state.isRegistrationStage && !awaitingArchiveViewer) item(key = "coverage_summary") {
                            BookIndexCoverageSummaryCard(
                                draft = draft,
                                summary = coverageSummary,
                                onConfirmAll = {
                                    onUpdateDraft { BookIndexDraftEditor.confirmAllUnitsAndLessons(it) }
                                }
                            )
                        }
                        if (!awaitingArchiveViewer) {
                            item(key = "book_metadata_editor") {
                                BookMetadataReviewCard(
                                    draft = draft,
                                    onUpdateDraft = onUpdateDraft,
                                    availableGrades = availableGrades,
                                    availableSubjects = availableSubjects,
                                    availableComponentsBySubject = availableComponentsBySubject
                                )
                            }
                            item(key = "layout_offset_editor") {
                                SourceLayoutAndPartsCard(draft = draft, onUpdateDraft = onUpdateDraft)
                            }
                        } else {
                            item(key = "registration_complete_notice") {
                                RegistrationCompleteNotice(totalPdfPages = state.pdfInfo.totalPages)
                            }
                        }
                        if (!state.isRegistrationStage && !awaitingArchiveViewer) {
                        item(key = "units_header") {
                            UnitsSectionHeader(
                                draft = draft,
                                onAddUnit = {
                                    onUpdateDraft { current ->
                                        val nextIndex = current.units.size
                                        val (updated, _) = BookIndexDraftEditor.addUnit(current)
                                        expandedUnits[nextIndex] = true
                                        updated
                                    }
                                }
                            )
                        }
                        if (draft.units.isEmpty()) {
                            item(key = "empty_units") { EmptyUnitsNoticeCard() }
                        }
                        itemsIndexed(
                            items = draft.units,
                            key = { index, unit -> "${unit.unitKey}_$index" }
                        ) { unitIndex, unit ->
                            val isExpanded = expandedUnits[unitIndex]
                                ?: (unitIndex == 0 || unit.assignmentStatus == IndexAssignmentStatus.NEEDS_REVIEW)
                            UnitReviewCard(
                                unitIndex = unitIndex,
                                unitCount = draft.units.size,
                                unit = unit,
                                draft = draft,
                                expanded = isExpanded,
                                onToggleExpand = { expandedUnits[unitIndex] = !isExpanded },
                                onMoveUp = {
                                    if (unitIndex > 0) {
                                        swapExpandedIndices(unitIndex, unitIndex - 1)
                                        onUpdateDraft { BookIndexDraftEditor.moveUnit(it, unitIndex, unitIndex - 1) }
                                    }
                                },
                                onMoveDown = {
                                    if (unitIndex < draft.units.lastIndex) {
                                        swapExpandedIndices(unitIndex, unitIndex + 1)
                                        onUpdateDraft { BookIndexDraftEditor.moveUnit(it, unitIndex, unitIndex + 1) }
                                    }
                                },
                                onUpdateDraft = onUpdateDraft,
                                onRemoveUnit = {
                                    expandedUnits.remove(unitIndex)
                                    onUpdateDraft { BookIndexDraftEditor.removeUnit(it, unitIndex) }
                                }
                            )
                        }
                        if (validationErrors.isNotEmpty()) {
                            item(key = "validation_errors_card") {
                                ValidationErrorsSummaryCard(validationErrors)
                            }
                        }
                        }
                    }
                }
            }
        }

        // Registration is a separate first step; index approval is available only after images are registered.
        Surface(
            color = EduWhite,
            border = BorderStroke(1.dp, EduLine),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applySystemBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                .imePadding()
        ) {
            if (state.isRegistrationStage) {
                val resumable = state.resumableSummary
                val registerCtaText = when {
                    isBusy -> "جارٍ تحويل الصور وتسجيل الكتاب..."
                    resumable != null && resumable.validImagesCount > 0 ->
                        "استكمال التحويل (${resumable.validImagesCount}/${resumable.totalPages})"
                    else -> "تسجيل الكتاب وحفظ الصور"
                }
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "سيتم حفظ الغلاف و${(state.pdfInfo.totalPages - 1).coerceAtLeast(0)} صفحة محتوى داخل مساحة الكتاب دون إنشاء فهرس أو دروس الآن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                    registrationErrors.forEach {
                        Text("• $it", style = MaterialTheme.typography.bodySmall, color = EduRed)
                    }
                    EduYellowButton(
                        text = registerCtaText,
                        onClick = onRegisterBookOnly,
                        enabled = canRegister,
                        icon = Icons.Rounded.Verified,
                        testTag = "book_register_images_only_button"
                    )
                }
            } else if (awaitingArchiveViewer) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (state.isDiscovering) {
                            "تم تسجيل الكتاب. يجري الآن تحليل صور نطاق الفهرس المحفوظ بالذكاء الاصطناعي."
                        } else {
                            "الكتاب مسجل. لم تُنشأ مسودة فهرس بعد؛ يمكنك إعادة محاولة الاستخراج من صور الأرشيف."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EduMuted
                    )
                    state.discoveryError?.takeIf { it.isNotBlank() }?.let { error ->
                        Text(error, style = MaterialTheme.typography.bodySmall, color = EduRed)
                    }
                    state.discoveryValidationIssues.forEach { issue ->
                        Text("• " + issue, style = MaterialTheme.typography.bodySmall, color = EduOrange)
                    }
                    EduYellowButton(
                        text = if (isBusy) "جارٍ استخراج الفهرس..." else "إعادة محاولة استخراج الفهرس بالذكاء الاصطناعي",
                        onClick = onRetryAiDiscovery,
                        enabled = !isBusy && !state.isDiscovering &&
                            state.tocPageStartInput.toIntOrNull()?.let { it >= 2 } == true &&
                            state.tocPageEndInput.toIntOrNull()?.let { it >= (state.tocPageStartInput.toIntOrNull() ?: Int.MAX_VALUE) } == true,
                        icon = Icons.Rounded.AutoAwesome,
                        testTag = "registered_book_retry_ai_index_button"
                    )
                    OutlinedButton(
                        onClick = onClose,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().testTag("book_registration_complete_close_button")
                    ) {
                        Text("إغلاق")
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReviewTextField(
                        label = stringResource(R.string.review_reviewer_id_label),
                        value = draft.reviewerId.orEmpty(),
                        onValueChange = { value -> onUpdateDraft { it.copy(reviewerId = value) } },
                        modifier = Modifier.fillMaxWidth().testTag("review_reviewer_id_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable {
                            onUpdateDraft { current ->
                                val nextConfirmed = !current.reviewerConfirmed
                                current.copy(
                                    reviewerConfirmed = nextConfirmed,
                                    reviewerId = current.reviewerId?.takeIf { it.isNotBlank() } ?: "admin_reviewer"
                                )
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = draft.reviewerConfirmed,
                            onCheckedChange = { checked ->
                                onUpdateDraft { current ->
                                    current.copy(
                                        reviewerConfirmed = checked,
                                        reviewerId = current.reviewerId?.takeIf { it.isNotBlank() } ?: "admin_reviewer"
                                    )
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = EduGreen),
                            modifier = Modifier.testTag("review_confirm_checkbox")
                        )
                        Text(
                            text = stringResource(R.string.review_confirm_checkbox_label),
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    val ctaText = when {
                        isBusy -> stringResource(R.string.review_approving_cta)
                        validationErrors.isNotEmpty() -> "أكمل " + validationErrors.size + " متطلبات للاعتماد"
                        state.isRegistered -> "اعتماد الفهرس وحفظه في Room"
                        else -> stringResource(R.string.review_approve_split_cta)
                    }
                    EduYellowButton(
                        text = ctaText,
                        onClick = onApproveAndSplit,
                        enabled = canApprove,
                        icon = if (canApprove) Icons.Rounded.Verified else Icons.Rounded.AutoAwesome,
                        testTag = "review_approve_and_split_button"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewQuickToolsPanel(
    state: BookIndexReviewUiState,
    draft: BookIndexIntakeDraft,
    isBusy: Boolean,
    onPreviewPdf: () -> Unit,
    showPdfPreview: Boolean,
    onSelectTemplate: (String) -> Unit,
    onUpdateDiscoveryHints: (String) -> Unit,
    onUpdateTocPageRange: (String, String) -> Unit,
    onTogglePreserveConfirmed: (Boolean) -> Unit,
    onRunSelectedTemplate: (() -> Unit)?,
    onRetryAiDiscovery: () -> Unit
) {
    val activeTemplate = remember(state.selectedTemplateId, draft.selectedTemplateId) {
        val targetId = state.selectedTemplateId.ifBlank { draft.selectedTemplateId }
        BookIndexTemplate.BUILT_INS.firstOrNull { it.id == targetId }
            ?: BookIndexTemplate.BUILT_INS.last()
    }
    val isAiTemplate = activeTemplate.discoveryMethod == IndexDiscoveryMethod.AI_PROMPT

    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.review_template_section_title),
            style = MaterialTheme.typography.labelLarge,
            color = EduInk,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BookIndexTemplate.BUILT_INS.forEach { template ->
                EduPill(
                    text = template.title,
                    active = template.id == activeTemplate.id,
                    onClick = { if (!isBusy && !state.isDiscovering) onSelectTemplate(template.id) },
                    testTag = "review_template_pill_${template.id}"
                )
            }
        }
        Text(
            text = activeTemplate.description,
            style = MaterialTheme.typography.bodySmall,
            color = EduMuted
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.tocPageStartInput,
                onValueChange = { start -> onUpdateTocPageRange(start, state.tocPageEndInput) },
                label = { Text(stringResource(R.string.review_toc_start_label), style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                placeholder = { Text("1", style = MaterialTheme.typography.bodySmall, color = EduMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduWhite,
                    unfocusedContainerColor = EduWhite,
                    focusedBorderColor = EduGreen,
                    unfocusedBorderColor = EduLine,
                    focusedTextColor = EduInk,
                    unfocusedTextColor = EduInk
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("review_toc_start_input")
            )
            OutlinedTextField(
                value = state.tocPageEndInput,
                onValueChange = { end -> onUpdateTocPageRange(state.tocPageStartInput, end) },
                label = { Text(stringResource(R.string.review_toc_end_label), style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                placeholder = { Text("${state.pdfInfo.totalPages}", style = MaterialTheme.typography.bodySmall, color = EduMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = EduWhite,
                    unfocusedContainerColor = EduWhite,
                    focusedBorderColor = EduGreen,
                    unfocusedBorderColor = EduLine,
                    focusedTextColor = EduInk,
                    unfocusedTextColor = EduInk
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("review_toc_end_input")
            )
        }

        if (isAiTemplate) {
            ReviewTextField(
                label = stringResource(R.string.review_discovery_hints_label),
                value = state.discoveryHints,
                onValueChange = onUpdateDiscoveryHints,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_discovery_hints_input")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(enabled = !isBusy && !state.isDiscovering) {
                    onTogglePreserveConfirmed(!state.preserveConfirmedOnRegenerate)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = state.preserveConfirmedOnRegenerate,
                onCheckedChange = { if (!isBusy && !state.isDiscovering) onTogglePreserveConfirmed(it) },
                colors = CheckboxDefaults.colors(checkedColor = EduGreen),
                modifier = Modifier.testTag("review_preserve_confirmed_checkbox")
            )
            Text(
                text = stringResource(R.string.review_preserve_confirmed_label),
                style = MaterialTheme.typography.bodySmall,
                color = EduInk
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showPdfPreview) {
                OutlinedButton(
                    onClick = onPreviewPdf,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EduGreen),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("review_preview_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = EduGreenDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.review_preview_pdf_cta), color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedButton(
                onClick = { onRunSelectedTemplate?.invoke() ?: onRetryAiDiscovery() },
                enabled = !isBusy && !state.isDiscovering,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("review_run_template_button")
            ) {
                Icon(
                    imageVector = if (isAiTemplate) Icons.Rounded.Refresh else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (isAiTemplate) R.string.review_run_ai_template_cta
                        else R.string.review_run_local_template_cta
                    ),
                    color = EduGreenDark,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        if (state.lastAuditReportPath != null) {
            Text(
                text = "• ${stringResource(R.string.review_audit_saved_badge)}",
                style = MaterialTheme.typography.labelSmall,
                color = EduGreenDark,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag("review_audit_badge")
            )
        }
        if (state.discoveryValidationIssues.isNotEmpty()) {
            Surface(
                color = EduOrange.copy(alpha = 0.10f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_discovery_validation_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "ملاحظات التحقق من مخطط الاستجابة (${state.discoveryValidationIssues.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EduInk,
                        fontWeight = FontWeight.Bold
                    )
                    state.discoveryValidationIssues.take(5).forEach { issue ->
                        Text(
                            text = "• $issue",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk
                        )
                    }
                }
            }
        }
        if (state.discoveryError != null) {
            Surface(
                color = EduOrange.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("review_discovery_error_card")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = EduOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = state.discoveryError,
                        style = MaterialTheme.typography.bodySmall,
                        color = EduInk
                    )
                }
            }
        }
        if (draft.reviewNotes.isNotBlank()) {
            Text(
                text = "ملاحظات الاكتشاف: ${draft.reviewNotes}",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}

@Composable
private fun UnitsSectionHeader(
    draft: BookIndexIntakeDraft,
    onAddUnit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "الوحدات والدروس (${draft.units.size} وحدة • ${draft.units.sumOf { it.lessons.size }} درس)",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "راجع إسناد الجزء الدراسي والترتيب وأرقام الصفحات المطبوعة أو المرجعية لكل درس",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
            onClick = onAddUnit,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, EduGreen),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("review_add_unit_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.review_add_unit_cta), color = EduGreenDark, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun EmptyUnitsNoticeCard() {
    EduPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "لم تُكتشف وحدات بعد. حدد نطاق صفحات الفهرس لتشغيل التحليل المحلي/OCR أو استخدم اكتشاف الذكاء الاصطناعي.",
            style = MaterialTheme.typography.bodyMedium,
            color = EduMuted
        )
    }
}

@Composable
private fun ValidationErrorsSummaryCard(validationErrors: List<String>) {
    Surface(
        color = EduRed.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EduRed.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_validation_errors_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "متطلبات الاعتماد المتبقية (${validationErrors.size})",
                style = MaterialTheme.typography.titleSmall,
                color = EduRed,
                fontWeight = FontWeight.Bold
            )
            validationErrors.take(8).forEach { err ->
                Text(
                    text = "• $err",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }
            if (validationErrors.size > 8) {
                Text(
                    text = "... و${validationErrors.size - 8} ملاحظات أخرى",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduMuted
                )
            }
        }
    }
}

@Composable
private fun CoverPreviewCard(path: String?, draft: BookIndexIntakeDraft, availableComponentsBySubject: Map<String, Map<String, String>>) {
    val bitmap = remember(path) { path?.let { BitmapFactory.decodeFile(it) } }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = EduWhite,
        border = BorderStroke(1.dp, EduLine)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("معاينة غلاف الكتاب — صفحة PDF الأولى", style = MaterialTheme.typography.titleMedium, color = EduInk, fontWeight = FontWeight.Bold)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "معاينة غلاف الكتاب",
                    modifier = Modifier.fillMaxWidth().height(300.dp).testTag("registered_book_cover_preview"),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("لم تتوفر معاينة الغلاف.", style = MaterialTheme.typography.bodySmall, color = EduRed)
            }
            Column(
                modifier = Modifier.fillMaxWidth().testTag("registered_book_cover_metadata"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(draft.bookTitle.ifBlank { "اسم الكتاب غير محدد" }, style = MaterialTheme.typography.titleMedium, color = EduInk, fontWeight = FontWeight.Bold)
                BookMetadataMapper.gradeDisplayName(draft.gradeKey, draft.gradeName)?.let {
                    Text("الصف: $it", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                }
                BookMetadataMapper.subjectDisplayName(draft.subjectKey, draft.subjectName)?.let {
                    Text("المادة: $it", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                }
                draft.componentKey?.let { key ->
                    val name = availableComponentsBySubject[draft.subjectKey]?.get(key)
                        ?: BookMetadataMapper.componentDisplayName(key)
                    name?.let { Text("القسم: $it", style = MaterialTheme.typography.bodyMedium, color = EduInk) }
                }
                draft.editionKey.takeIf { it.isNotBlank() }?.let {
                    Text("الطبعة: $it", style = MaterialTheme.typography.bodyMedium, color = EduInk)
                }
            }
        }
    }
}

@Composable
private fun RegistrationCompleteNotice(totalPdfPages: Int) {
    Surface(
        color = EduWhite,
        border = BorderStroke(1.dp, EduLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "تم تسجيل الكتاب بنجاح",
                style = MaterialTheme.typography.titleMedium,
                color = EduGreenDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                "تم حفظ الغلاف و" + (totalPdfPages - 1).coerceAtLeast(0) + " صورة محتوى في مساحة العمل، والتحقق من سلامتها.",
                style = MaterialTheme.typography.bodyMedium,
                color = EduInk
            )
            Text(
                "حُذف ملف PDF الأصلي بعد اكتمال التسجيل. لا يوجد فهرس أو دروس حتى الآن.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
            Text(
                "الخطوة التالية ستكون عرض أرشيف صور الكتاب واختيار صفحات الفهرس، ثم استخراج الفهرس بصورة مستقلة.",
                style = MaterialTheme.typography.bodySmall,
                color = EduMuted
            )
        }
    }
}


