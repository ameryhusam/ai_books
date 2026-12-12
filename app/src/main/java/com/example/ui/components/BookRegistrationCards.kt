package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.workspace.BookFileNameSuggestion
import com.example.data.workspace.BookIndexIntakeDraft
import com.example.data.workspace.BookMetadataMapper
import com.example.data.workspace.PdfBoxBookImageRenderer
import com.example.data.workspace.PdfConversionFailureKind
import com.example.data.workspace.PdfImageRenderProfile
import com.example.model.PdfBookInfo
import com.example.ui.BookConversionOutcomeUiState
import com.example.ui.ResumableConversionUiSummary
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import com.example.ui.theme.EduWhite
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfSourceSummaryCard(
    pdfInfo: PdfBookInfo,
    draft: BookIndexIntakeDraft,
    coverPreviewPath: String?,
    selectedProfile: PdfImageRenderProfile,
    availableComponentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    fileSuggestion: BookFileNameSuggestion?,
    onApplySuggestion: (BookFileNameSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    val coverBitmap = remember(coverPreviewPath) { coverPreviewPath?.let { BitmapFactory.decodeFile(it) } }
    val selectedAssessment = remember(pdfInfo, selectedProfile) {
        PdfBoxBookImageRenderer.assessProfileForPdf(pdfInfo, selectedProfile)
    }
    val contentPages = (pdfInfo.totalPages - 1).coerceAtLeast(0)
    val widthMm = if (pdfInfo.pageWidthPoints > 0f) (pdfInfo.pageWidthPoints * 25.4 / 72.0).roundToInt() else 0
    val heightMm = if (pdfInfo.pageHeightPoints > 0f) (pdfInfo.pageHeightPoints * 25.4 / 72.0).roundToInt() else 0

    val hasUnappliedSuggestion = remember(fileSuggestion, draft) {
        fileSuggestion != null && (
            (fileSuggestion.gradeKey != null && !draft.gradeKey.equals(fileSuggestion.gradeKey, ignoreCase = true)) ||
                (fileSuggestion.subjectKey != null && !draft.subjectKey.equals(fileSuggestion.subjectKey, ignoreCase = true)) ||
                (fileSuggestion.partKey != null && draft.partKey != fileSuggestion.partKey) ||
                (!fileSuggestion.editionKey.isNullOrBlank() && draft.editionKey != fileSuggestion.editionKey) ||
                (draft.sourceLayoutEvidence.isBlank() && !fileSuggestion.sourceLayoutEvidence.isNullOrBlank())
            )
    }

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pdf_source_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "معلومات الملف والتحويل",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(width = 132.dp, height = 184.dp).testTag("book_cover_large_preview"),
                shape = RoundedCornerShape(10.dp),
                color = EduFieldBg,
                border = BorderStroke(1.dp, EduLine)
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = "معاينة غلاف الكتاب",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "دون معاينة",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = pdfInfo.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${pdfInfo.totalPages} صفحة (1 غلاف + $contentPages صفحة محتوى)",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pdfInfo.fileSizeBytes > 0L) {
                        SourceMetricChip("الحجم: ${formatReadableSize(pdfInfo.fileSizeBytes)}")
                    }
                    if (widthMm > 0 && heightMm > 0) {
                        SourceMetricChip("الأبعاد: $widthMm × $heightMm مم")
                    }
                    SourceMetricChip("الدقة المختارة: ${selectedProfile.labelAr} (${selectedProfile.maxDpi.toInt()} DPI)")
                    SourceMetricChip("الحجم التقديري للصور: ~${selectedAssessment.estimatedMinMb}–${selectedAssessment.estimatedMaxMb} م.ب")
                }
            }
        }

        // Explicit metadata summary keeps the cover-derived book identity readable
        // before the administrator commits the registration.
        Column(
            modifier = Modifier.fillMaxWidth().testTag("book_cover_metadata_summary"),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = draft.bookTitle.ifBlank { "اسم الكتاب غير محدد" },
                style = MaterialTheme.typography.titleMedium,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
            val gradeName = BookMetadataMapper.gradeDisplayName(draft.gradeKey, draft.gradeName)
            val subjectName = BookMetadataMapper.subjectDisplayName(draft.subjectKey, draft.subjectName)
            val componentName = draft.componentKey?.let { key ->
                availableComponentsBySubject[draft.subjectKey]?.get(key)
                    ?: BookMetadataMapper.componentDisplayName(key)
            }
            listOfNotNull(
                gradeName?.let { "الصف: $it" },
                subjectName?.let { "المادة: $it" },
                componentName?.let { "القسم: $it" },
                draft.editionKey.takeIf { it.isNotBlank() }?.let { "الطبعة: $it" },
                when (draft.partKey) {
                    "P01" -> "الجزء: الأول"
                    "P02" -> "الجزء: الثاني"
                    "BOTH" -> "الجزء: الكتاب كاملاً"
                    else -> null
                }
            ).forEach { value ->
                Text(value, style = MaterialTheme.typography.bodyMedium, color = EduInk)
            }
        }

        if (pdfInfo.hasMixedPageSizes) {
            Surface(
                color = EduSecurityBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = EduOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "أبعاد الصفحات داخل هذا الملف متفاوتة؛ سيُضبط التحويل تلقائياً لكل صفحة ضمن حدود الذاكرة الآمنة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduSecurityText
                    )
                }
            }
        }

        if (fileSuggestion != null && hasUnappliedSuggestion) {
            val suggestionParts = buildList {
                fileSuggestion.gradeName?.let { add(it) }
                fileSuggestion.subjectName?.let { add(it) }
                when (fileSuggestion.partKey) {
                    "P01" -> add("الجزء الأول")
                    "P02" -> add("الجزء الثاني")
                    "BOTH" -> add("كتاب كامل (الجزأين)")
                }
                fileSuggestion.editionKey?.let { add("طبعة $it") }
            }
            if (suggestionParts.isNotEmpty()) {
                Surface(
                    color = EduMint,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filename_suggestion_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "اقتراح ذكي من اسم الملف",
                                style = MaterialTheme.typography.labelLarge,
                                color = EduGreenDark,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = suggestionParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = EduInk,
                            fontWeight = FontWeight.Medium
                        )
                        OutlinedButton(
                            onClick = { onApplySuggestion(fileSuggestion) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, EduGreen),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("apply_filename_suggestion_button")
                        ) {
                            Text(
                                text = "تطبيق الاقتراح التلقائي",
                                color = EduGreenDark,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfRenderSettingsCard(
    pdfInfo: PdfBookInfo,
    selectedProfile: PdfImageRenderProfile,
    isBusy: Boolean,
    resumableSummary: ResumableConversionUiSummary?,
    onSelectProfile: (PdfImageRenderProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val assessments = remember(pdfInfo) {
        PdfImageRenderProfile.entries.map { profile ->
            PdfBoxBookImageRenderer.assessProfileForPdf(pdfInfo, profile)
        }
    }
    val selectedAssessment = assessments.first { it.profile == selectedProfile }
    var profileExpanded by remember { mutableStateOf(false) }

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pdf_render_settings_card")
    ) {
        Text(
            text = "جودة تحويل صفحات الكتاب",
            style = MaterialTheme.typography.titleSmall,
            color = EduInk,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "اختر الجودة من القائمة لضبط وضوح النصوص، حجم الصور، واستهلاك الذاكرة.",
            style = MaterialTheme.typography.bodySmall,
            color = EduMuted
        )

        ExposedDropdownMenuBox(
            expanded = profileExpanded,
            onExpandedChange = { if (!isBusy) profileExpanded = !profileExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = "${selectedProfile.labelAr} (${selectedProfile.maxDpi.toInt()} DPI) • ~${selectedAssessment.estimatedMinMb}–${selectedAssessment.estimatedMaxMb} م.ب",
                onValueChange = {},
                readOnly = true,
                enabled = !isBusy,
                singleLine = true,
                label = { Text("دقة التحويل المطلوبة", style = MaterialTheme.typography.labelSmall, color = EduMuted) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = profileExpanded) },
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
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = !isBusy)
                    .fillMaxWidth()
                    .testTag("pdf_render_profile_dropdown")
            )
            ExposedDropdownMenu(
                expanded = profileExpanded,
                onDismissRequest = { profileExpanded = false }
            ) {
                assessments.forEach { assessment ->
                    val profile = assessment.profile
                    val active = profile == selectedProfile
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${profile.labelAr} (${profile.maxDpi.toInt()} DPI)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) EduGreenDark else EduInk
                                    )
                                    Text(
                                        text = " ~${assessment.estimatedMinMb}–${assessment.estimatedMaxMb} م.ب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${profile.claritySummaryAr} • ${profile.resourceImpactAr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        trailingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                            profileExpanded = false
                            onSelectProfile(profile)
                        },
                        modifier = Modifier.testTag("pdf_render_profile_${profile.name.lowercase()}")
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = EduMint.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_render_selected_summary")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = selectedProfile.claritySummaryAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${selectedProfile.resourceImpactAr} • أقصى بُعد ${selectedProfile.maxDimensionPx} بكسل • الحجم المتوقع ~${selectedAssessment.estimatedMinMb}–${selectedAssessment.estimatedMaxMb} م.ب",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduGreenDark
                )
            }
        }

        if (selectedAssessment.cappedByPixelOrDimensionLimit) {
            Surface(
                color = EduSecurityBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduOrange.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_render_cap_warning")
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
                        text = "تنبيه الحد الأقصى للصورة: أبعاد هذا الملف ستُقلّص تلقائياً إلى ${selectedAssessment.effectiveDpi.roundToInt()} DPI لحفظ الصور ضمن حد 12 مليون بكسل ومنع نفاد الذاكرة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EduSecurityText
                    )
                }
            }
        }

        if (resumableSummary != null && resumableSummary.validImagesCount > 0) {
            Surface(
                color = EduMint,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_resumable_checkpoint_banner")
            ) {
                Text(
                    text = "تتوفر نقطة استئناف محفوظة: ${resumableSummary.validImagesCount} من أصل ${resumableSummary.totalPages} صفحة سليمة بجودة «${resumableSummary.profile.labelAr}»؛ لن يُعاد تحويلها عند الضغط على استكمال.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookConversionOutcomeCard(
    outcome: BookConversionOutcomeUiState,
    resumableSummary: ResumableConversionUiSummary?,
    isBusy: Boolean,
    onRetryOrResume: () -> Unit,
    onDismissOutcome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showDetails by remember(outcome.technicalDetails) { mutableStateOf(false) }
    var copiedFeedback by remember(outcome.technicalDetails) { mutableStateOf(false) }

    val isPartial = outcome.failureKind == PdfConversionFailureKind.PARTIAL_CONVERSION ||
        outcome.failureKind == PdfConversionFailureKind.ROOM_SAVE_FAILED
    val borderColor = if (isPartial) EduOrange else EduRed
    val accentColor = if (isPartial) EduSecurityText else EduRed
    val bgColor = if (isPartial) EduSecurityBg else EduRed.copy(alpha = 0.08f)

    val retryLabel = when {
        outcome.failureKind == PdfConversionFailureKind.ROOM_SAVE_FAILED -> "إعادة حفظ السجل في Room"
        resumableSummary != null && resumableSummary.validImagesCount > 0 ->
            "استكمال التحويل (${resumableSummary.validImagesCount}/${resumableSummary.totalPages})"
        else -> "إعادة المحاولة"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("book_conversion_outcome_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isPartial) Icons.Rounded.WarningAmber else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = outcome.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = outcome.summary,
                style = MaterialTheme.typography.bodySmall,
                color = EduInk
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourceMetricChip("تمت معالجة: ${outcome.completedPages}")
                SourceMetricChip("المتبقي: ${outcome.remainingPages}")
                outcome.failedPdfPage?.let { page ->
                    SourceMetricChip("صفحة التوقف: $page من ${outcome.totalPages}")
                }
            }

            Text(
                text = outcome.nextActionHint,
                style = MaterialTheme.typography.bodySmall,
                color = EduGreenDark,
                fontWeight = FontWeight.Medium
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRetryOrResume,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EduGreen,
                        contentColor = EduWhite
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("book_conversion_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(retryLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText("error_details", outcome.technicalDetails))
                            )
                        }
                        copiedFeedback = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("book_conversion_copy_details_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (copiedFeedback) "تم نسخ التفاصيل" else "نسخ تفاصيل الخطأ",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                TextButton(
                    onClick = onDismissOutcome,
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("book_conversion_dismiss_button")
                ) {
                    Text("إخفاء", color = EduMuted)
                }
            }

            if (outcome.technicalDetails.isNotBlank()) {
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("book_conversion_toggle_details_button")
                ) {
                    Text(
                        text = if (showDetails) "إخفاء التفاصيل التقنية" else "عرض التفاصيل التقنية",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduMuted
                    )
                }
                if (showDetails) {
                    Surface(
                        color = EduWhite,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = outcome.technicalDetails,
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceMetricChip(label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = EduFieldBg,
        border = BorderStroke(1.dp, EduLine)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = EduInk,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

private fun formatReadableSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes بايت"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt()} ك.ب"
    val mb = kb / 1024.0
    return "%.1f م.ب".format(mb)
}
