package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiModelDefinition
import com.example.model.ProviderConfig
import com.example.model.ProviderType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiModelDetailsBottomSheet(
    model: AiModelDefinition,
    allModels: List<AiModelDefinition>,
    providerKeys: List<ProviderConfig>,
    canManageAiModels: Boolean,
    isTestingProvider: Boolean,
    onDismiss: () -> Unit,
    onTestModel: (AiModelDefinition) -> Unit,
    onSetDefault: (ProviderType, String) -> Unit,
    onToggleEnabled: (AiModelDefinition) -> Unit,
    onEdit: (AiModelDefinition) -> Unit,
    onRequestDelete: (AiModelDefinition) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEligible = AiSettingsUiMapper.isEligibleModel(model)
    val priorityRank = AiSettingsUiMapper.priorityRankFor(model, allModels)
    val hasActiveKey = providerKeys.any {
        it.provider == model.provider && it.enabled && it.apiKey.isNotBlank()
    }
    val isDeprecated = model.lifecycleStatus == AiModelDefinition.STATUS_DEPRECATED

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface
                    )
                    Text(
                        text = model.modelId,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiStatusBadge(
                    text = model.provider.displayName,
                    tone = if (model.provider == ProviderType.GEMINI) AiBadgeTone.PRIMARY else AiBadgeTone.SECONDARY
                )
                if (model.isDefault) {
                    AiStatusBadge(
                        text = "النموذج الافتراضي",
                        tone = AiBadgeTone.PRIMARY,
                        icon = Icons.Rounded.Star
                    )
                } else if (priorityRank != null) {
                    AiStatusBadge(
                        text = "احتياطي • الأولوية #$priorityRank",
                        tone = AiBadgeTone.SECONDARY
                    )
                }
                AiStatusBadge(
                    text = AiSettingsUiMapper.lifecycleLabel(model.lifecycleStatus),
                    tone = when (model.lifecycleStatus) {
                        AiModelDefinition.STATUS_AVAILABLE -> AiBadgeTone.SUCCESS
                        AiModelDefinition.STATUS_PREVIEW, AiModelDefinition.STATUS_ROUTED -> AiBadgeTone.WARNING
                        AiModelDefinition.STATUS_DEPRECATED -> AiBadgeTone.ERROR
                        else -> AiBadgeTone.MUTED
                    }
                )
                AiStatusBadge(
                    text = if (model.isEnabled) "مفعّل" else "معطّل",
                    tone = if (model.isEnabled) AiBadgeTone.SUCCESS else AiBadgeTone.MUTED
                )
            }

            HorizontalDivider(color = colors.outlineVariant)

            DetailRow(label = "دعم التوليد (generateContent)", value = if (model.supportsGenerateContent) "مدعوم" else "غير مدعوم")
            DetailRow(label = "المصدر", value = AiSettingsUiMapper.sourceLabel(model.source))
            DetailRow(
                label = "الترتيب في التوجيه الحالي",
                value = when {
                    model.isDefault && isEligible -> "الأساسي (#1)"
                    priorityRank != null -> "احتياطي تلقائي (#$priorityRank)"
                    model.provider == ProviderType.OPENAI_COMPATIBLE && !model.isDefault ->
                        "متاح للاختيار اليدوي (لا يُستخدم كاحتياطي تلقائي في OpenAI)"
                    else -> "مستبعد من التوجيه (معطّل أو متقاعد أو لا يدعم التوليد)"
                }
            )
            model.replacementModelId?.takeIf { it.isNotBlank() }?.let { replacement ->
                DetailRow(label = "النموذج البديل المقترح", value = replacement)
            }

            if (isDeprecated) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.error.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "هذا النموذج متقاعد (DEPRECATED) ولا يُسمح بإعادة تفعيله تلقائياً أو تعيينه كافتراضي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error
                        )
                    }
                }
            }

            if (!hasActiveKey) {
                Text(
                    text = "ملاحظة: أضف أو فعّل مفتاح API لمزود ${model.provider.displayName} لتتمكن من اختبار هذا النموذج.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = { onTestModel(model) },
                enabled = hasActiveKey && model.supportsGenerateContent && !isTestingProvider,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("detail_test_model_button")
            ) {
                if (isTestingProvider) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isTestingProvider) "جارٍ اختبار النموذج..." else "اختبار النموذج بمفتاح المزود")
            }

            if (canManageAiModels) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!model.isDefault) {
                        Button(
                            onClick = {
                                onSetDefault(model.provider, model.modelId)
                                onDismiss()
                            },
                            enabled = isEligible,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_set_default_model_button")
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تعيين كافتراضي")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEdit(model)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_edit_model_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل")
                    }
                    if (!model.isDefault) {
                        OutlinedButton(
                            onClick = {
                                onToggleEnabled(model)
                                onDismiss()
                            },
                            enabled = !(isDeprecated && !model.isEnabled),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_toggle_model_button")
                        ) {
                            Text(if (model.isEnabled) "تعطيل" else "تفعيل")
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onRequestDelete(model)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.error),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_delete_model_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiModelEditorDialog(
    editingModel: AiModelDefinition?,
    initialProvider: ProviderType,
    existingCatalog: List<AiModelDefinition>,
    providerKeys: List<ProviderConfig>,
    isTestingProvider: Boolean,
    onTestModelCandidate: (ProviderType, String) -> Unit,
    onSave: (originalModelId: String?, model: AiModelDefinition) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var provider by remember(editingModel, initialProvider) {
        mutableStateOf(editingModel?.provider ?: initialProvider)
    }
    var modelId by remember(editingModel) { mutableStateOf(editingModel?.modelId.orEmpty()) }
    var displayName by remember(editingModel) { mutableStateOf(editingModel?.displayName.orEmpty()) }
    var lifecycleStatus by remember(editingModel) {
        mutableStateOf(editingModel?.lifecycleStatus ?: AiModelDefinition.STATUS_AVAILABLE)
    }
    var replacementModelId by remember(editingModel) {
        mutableStateOf(editingModel?.replacementModelId.orEmpty())
    }
    var supportsGenerateContent by remember(editingModel) {
        mutableStateOf(editingModel?.supportsGenerateContent ?: true)
    }

    val validationError = remember(modelId, displayName, existingCatalog, editingModel) {
        if (modelId.isBlank() && displayName.isBlank()) null
        else AiSettingsUiMapper.validateModelInput(
            modelId = modelId,
            displayName = displayName,
            existingCatalog = existingCatalog,
            editingOriginalModelId = editingModel?.modelId
        )
    }
    val hasActiveKey = providerKeys.any {
        it.provider == provider && it.enabled && it.apiKey.isNotBlank()
    }
    val isModelIdSyntaxValid = modelId.trim().matches(Regex("^[A-Za-z0-9._:-]{1,120}$"))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (editingModel == null) "إضافة نموذج ذكاء اصطناعي" else "تعديل بيانات النموذج",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingModel == null) {
                    Text(
                        text = "المزود",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProviderType.entries.forEach { type ->
                            EduPill(
                                text = type.displayName,
                                active = provider == type,
                                onClick = { provider = type },
                                testTag = "editor_provider_${type.id}"
                            )
                        }
                    }
                } else {
                    AiStatusBadge(
                        text = "المزود: ${provider.displayName}",
                        tone = AiBadgeTone.PRIMARY
                    )
                }

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("معرّف النموذج (Model ID)") },
                    placeholder = { Text("مثال: gemini-3.5-flash") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_model_id_input")
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("اسم العرض") },
                    placeholder = { Text("اسم واضح يظهر للمستخدمين") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_model_name_input")
                )

                Text(
                    text = "حالة دورة الحياة",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AiModelDefinition.STATUS_AVAILABLE,
                        AiModelDefinition.STATUS_PREVIEW,
                        AiModelDefinition.STATUS_ROUTED,
                        AiModelDefinition.STATUS_DEPRECATED
                    ).forEach { status ->
                        EduPill(
                            text = AiSettingsUiMapper.lifecycleLabel(status),
                            active = lifecycleStatus == status,
                            onClick = { lifecycleStatus = status },
                            testTag = "editor_status_$status"
                        )
                    }
                }

                if (lifecycleStatus == AiModelDefinition.STATUS_DEPRECATED || replacementModelId.isNotBlank()) {
                    OutlinedTextField(
                        value = replacementModelId,
                        onValueChange = { replacementModelId = it },
                        label = { Text("النموذج البديل (اختياري)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_model_replacement_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "يدعم توليد المحتوى (generateContent)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = supportsGenerateContent,
                        onCheckedChange = { supportsGenerateContent = it },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("editor_supports_generate_switch")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "التحقق من النموذج قبل الاعتماد",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (hasActiveKey) {
                                "يمكنك إرسال طلب اختبار فعلي إلى ${provider.displayName} باستخدام مفتاح API النشط للتحقق من توفر النموذج."
                            } else {
                                "لا يوجد مفتاح API مفعّل لمزود ${provider.displayName} حالياً؛ يتعذر التحقق المباشر عبر الشبكة."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { onTestModelCandidate(provider, modelId.trim()) },
                            enabled = hasActiveKey && isModelIdSyntaxValid && supportsGenerateContent && !isTestingProvider,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("editor_verify_model_button")
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isTestingProvider) "جارٍ التحقق..." else "اختبار النموذج مع المزود")
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = modelId.isNotBlank() && displayName.isNotBlank() && validationError == null,
                onClick = {
                    val isDeprecated = lifecycleStatus == AiModelDefinition.STATUS_DEPRECATED
                    val entry = (editingModel ?: AiModelDefinition(
                        modelId = modelId.trim(),
                        displayName = displayName.trim(),
                        provider = provider,
                        source = AiModelDefinition.SOURCE_SYSTEM_ADMIN
                    )).copy(
                        modelId = modelId.trim(),
                        displayName = displayName.trim(),
                        lifecycleStatus = lifecycleStatus,
                        replacementModelId = replacementModelId.trim().takeIf { it.isNotBlank() },
                        supportsGenerateContent = supportsGenerateContent,
                        isEnabled = if (isDeprecated) false else (editingModel?.isEnabled ?: true),
                        source = editingModel?.source ?: AiModelDefinition.SOURCE_SYSTEM_ADMIN
                    )
                    onSave(editingModel?.modelId, entry)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("editor_save_model_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(if (editingModel == null) "إضافة النموذج" else "حفظ التعديلات", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun AiModelDeleteConfirmDialog(
    model: AiModelDefinition,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("حذف النموذج من الكتالوج") },
        text = {
            Text("هل تريد حذف النموذج «${model.displayName}» (${model.modelId})؟ لا يمكن التراجع عن هذا الإجراء.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_delete_model_button")
            ) {
                Text("حذف")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("إلغاء")
            }
        }
    )
}
