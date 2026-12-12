package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiModelDefinition
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.ui.components.AiBadgeTone
import com.example.ui.components.AiModelDeleteConfirmDialog
import com.example.ui.components.AiModelDetailsBottomSheet
import com.example.ui.components.AiModelEditorDialog
import com.example.ui.components.AiSettingsCard
import com.example.ui.components.AiSettingsUiMapper
import com.example.ui.components.AiStatusBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiModelCatalogScreen(
    selectedProvider: ProviderType,
    modelCatalog: List<AiModelDefinition>,
    providers: List<ProviderConfig>,
    canManageAiModels: Boolean,
    isTestingProvider: Boolean,
    onBack: () -> Unit,
    onAddAiModel: (AiModelDefinition) -> Unit,
    onUpdateAiModel: (String, AiModelDefinition) -> Unit,
    onDeleteAiModel: (String) -> Unit,
    onSetDefaultAiModel: (ProviderType, String) -> Unit,
    onTestSavedProvider: (ProviderConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    var activeTabId by rememberSaveable(selectedProvider) { mutableStateOf(selectedProvider.id) }
    val activeProvider = ProviderType.fromId(activeTabId)

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingModel by remember { mutableStateOf<AiModelDefinition?>(null) }
    var inspectingModel by remember { mutableStateOf<AiModelDefinition?>(null) }
    var deletingModel by remember { mutableStateOf<AiModelDefinition?>(null) }
    var defaultDropdownExpanded by remember { mutableStateOf(false) }

    val providerModels = remember(modelCatalog, activeProvider) {
        AiSettingsUiMapper.modelsForProvider(modelCatalog, activeProvider)
    }
    val eligibleModels = remember(providerModels) {
        providerModels.filter { AiSettingsUiMapper.isEligibleModel(it) }
    }
    val defaultModel = remember(modelCatalog, activeProvider) {
        AiSettingsUiMapper.defaultModelFor(modelCatalog, activeProvider)
    }
    val fallbackChain = remember(modelCatalog, activeProvider) {
        AiSettingsUiMapper.fallbackChainFor(modelCatalog, activeProvider)
    }

    val findTestProfileFor: (ProviderType, String) -> ProviderConfig? = { provider, modelId ->
        providers
            .filter { it.provider == provider && it.enabled && it.apiKey.isNotBlank() }
            .minWithOrNull(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
            ?.copy(model = modelId)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_model_catalog_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxSize()
                .testTag("catalog_lazy_list"),
            contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "catalog_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("catalog_back_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.ai_settings_catalog_back_cd),
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.nav_settings),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                    AiStatusBadge(
                        text = if (canManageAiModels) "مدير النظام • تحرير مفعّل" else "عرض فقط",
                        tone = if (canManageAiModels) AiBadgeTone.PRIMARY else AiBadgeTone.MUTED
                    )
                }
            }

            item(key = "catalog_hero") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.ai_settings_catalog_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.onPrimaryContainer
                            )
                            Surface(
                                shape = CircleShape,
                                color = colors.primary.copy(alpha = 0.16f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Text(
                            text = "إدارة النماذج المعتمدة لكل مزود، اختيار النموذج الافتراضي، ومتابعة ترتيب النماذج الاحتياطية المستخدم في التوليد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onPrimaryContainer.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            item(key = "catalog_provider_tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ProviderType.entries.forEachIndexed { index, type ->
                        val count = modelCatalog.count { it.provider == type }
                        SegmentedButton(
                            selected = activeProvider == type,
                            onClick = { activeTabId = type.id },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ProviderType.entries.size
                            ),
                            modifier = Modifier.testTag("catalog_provider_tab_${type.id}")
                        ) {
                            Text(
                                text = "${type.displayName} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "default_model_card") {
                AiSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("default_model_selector_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "النموذج الافتراضي لمزود ${activeProvider.displayName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = "مستقل تماماً عن مفاتيح API ولا يرتبط بمفتاح محدد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    if (eligibleModels.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا يوجد نموذج مفعّل ومؤهل حالياً لتعيينه كنموذج افتراضي لهذا المزود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else if (canManageAiModels) {
                        ExposedDropdownMenuBox(
                            expanded = defaultDropdownExpanded,
                            onExpandedChange = { defaultDropdownExpanded = !defaultDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = defaultModel?.let { "${it.displayName} (${it.modelId})" } ?: "اختر النموذج الافتراضي",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("اختيار النموذج الافتراضي") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = defaultDropdownExpanded)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.primary,
                                    unfocusedBorderColor = colors.outlineVariant
                                ),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                    .fillMaxWidth()
                                    .testTag("default_model_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = defaultDropdownExpanded,
                                onDismissRequest = { defaultDropdownExpanded = false }
                            ) {
                                eligibleModels.forEach { candidate ->
                                    val isCurrent = candidate.isDefault
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = candidate.displayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                                )
                                                Text(
                                                    text = "${candidate.modelId} • ${AiSettingsUiMapper.lifecycleLabel(candidate.lifecycleStatus)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            if (isCurrent) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary)
                                            } else {
                                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.onSurfaceVariant)
                                            }
                                        },
                                        onClick = {
                                            defaultDropdownExpanded = false
                                            if (!isCurrent) {
                                                onSetDefaultAiModel(activeProvider, candidate.modelId)
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("default_model_option_${candidate.modelId}")
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = defaultModel?.displayName ?: "غير محدد",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                defaultModel?.let {
                                    Text(
                                        text = it.modelId,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "تغيير النموذج الافتراضي المركزي متاح لحساب مدير النظام فقط.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item(key = "fallback_order_card") {
                AiSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fallback_models_section")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ai_settings_fallback_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (activeProvider == ProviderType.GEMINI) {
                                    "تُرتب النماذج الاحتياطية تلقائياً وفق سياسة التوجيه الحالية: النموذج الافتراضي أولاً ثم النماذج المفعّلة أبجدياً."
                                } else {
                                    "آلية التوجيه الحالية لـ OpenAI تنفّذ النموذج المختار مباشرة دون تبديل تلقائي بين النماذج."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    if (activeProvider == ProviderType.GEMINI) {
                        val orderedChain = listOfNotNull(defaultModel?.takeIf { AiSettingsUiMapper.isEligibleModel(it) }) + fallbackChain
                        if (orderedChain.isEmpty()) {
                            Text(
                                text = "لا توجد نماذج مفعّلة ضمن سلسلة التوجيه حالياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                orderedChain.forEachIndexed { idx, item ->
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = if (idx == 0) colors.primaryContainer.copy(alpha = 0.4f) else colors.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (idx == 0) colors.primary else colors.secondary,
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (idx == 0) colors.onPrimary else colors.onSecondary
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.displayName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.modelId,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = colors.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            AiStatusBadge(
                                                text = if (idx == 0) "أساسي" else "احتياطي #$idx",
                                                tone = if (idx == 0) AiBadgeTone.PRIMARY else AiBadgeTone.SECONDARY
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "catalog_actions_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "قائمة نماذج ${activeProvider.displayName} (${providerModels.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    if (canManageAiModels) {
                        Button(
                            onClick = {
                                editingModel = null
                                showEditorDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_add_model_dialog_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة نموذج")
                        }
                    }
                }
            }

            if (providerModels.isEmpty()) {
                item(key = "catalog_empty_provider") {
                    AiSettingsCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalog_empty_state"),
                        containerColor = colors.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "لا توجد نماذج مسجلة لمزود ${activeProvider.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (canManageAiModels) {
                                    "أضف نموذجاً يدوياً مع التحقق من معرّف النموذج ليظهر للمستخدمين في قائمة التوليد."
                                } else {
                                    "لا تتوفر نماذج منشورة لهذا المزود حالياً. يضيف مدير النظام النماذج إلى الكتالوج المركزي."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(providerModels, key = { "${it.provider.id}:${it.modelId}" }) { model ->
                    val rank = AiSettingsUiMapper.priorityRankFor(model, modelCatalog)
                    val isDeprecated = model.lifecycleStatus == AiModelDefinition.STATUS_DEPRECATED
                    val hasActiveKey = providers.any {
                        it.provider == model.provider && it.enabled && it.apiKey.isNotBlank()
                    }
                    AiCatalogModelCard(
                        model = model,
                        priorityRank = rank,
                        canManageAiModels = canManageAiModels,
                        hasActiveKey = hasActiveKey,
                        isTestingProvider = isTestingProvider,
                        onOpenDetails = { inspectingModel = model },
                        onTestModel = {
                            findTestProfileFor(model.provider, model.modelId)?.let(onTestSavedProvider)
                        },
                        onSetDefault = { onSetDefaultAiModel(model.provider, model.modelId) },
                        onToggleEnabled = {
                            if (!(isDeprecated && !model.isEnabled)) {
                                onUpdateAiModel(model.modelId, model.copy(isEnabled = !model.isEnabled))
                            }
                        }
                    )
                }
            }
        }
    }

    inspectingModel?.let { currentModel ->
        val latest = modelCatalog.firstOrNull { it.modelId == currentModel.modelId } ?: currentModel
        AiModelDetailsBottomSheet(
            model = latest,
            allModels = modelCatalog,
            providerKeys = providers,
            canManageAiModels = canManageAiModels,
            isTestingProvider = isTestingProvider,
            onDismiss = { inspectingModel = null },
            onTestModel = { m ->
                findTestProfileFor(m.provider, m.modelId)?.let(onTestSavedProvider)
            },
            onSetDefault = onSetDefaultAiModel,
            onToggleEnabled = { m ->
                onUpdateAiModel(m.modelId, m.copy(isEnabled = !m.isEnabled))
            },
            onEdit = { m ->
                editingModel = m
                showEditorDialog = true
            },
            onRequestDelete = { m -> deletingModel = m }
        )
    }

    if (showEditorDialog) {
        AiModelEditorDialog(
            editingModel = editingModel,
            initialProvider = activeProvider,
            existingCatalog = modelCatalog,
            providerKeys = providers,
            isTestingProvider = isTestingProvider,
            onTestModelCandidate = { p, candidateId ->
                findTestProfileFor(p, candidateId)?.let(onTestSavedProvider)
            },
            onSave = { originalId, entry ->
                if (originalId == null) onAddAiModel(entry)
                else onUpdateAiModel(originalId, entry)
                showEditorDialog = false
                editingModel = null
            },
            onDismiss = {
                showEditorDialog = false
                editingModel = null
            }
        )
    }

    deletingModel?.let { target ->
        AiModelDeleteConfirmDialog(
            model = target,
            onConfirm = {
                onDeleteAiModel(target.modelId)
                deletingModel = null
            },
            onDismiss = { deletingModel = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiCatalogModelCard(
    model: AiModelDefinition,
    priorityRank: Int?,
    canManageAiModels: Boolean,
    hasActiveKey: Boolean,
    isTestingProvider: Boolean,
    onOpenDetails: () -> Unit,
    onTestModel: () -> Unit,
    onSetDefault: () -> Unit,
    onToggleEnabled: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isEligible = AiSettingsUiMapper.isEligibleModel(model)
    val isDeprecated = model.lifecycleStatus == AiModelDefinition.STATUS_DEPRECATED

    AiSettingsCard(
        containerColor = if (model.isDefault) colors.primaryContainer.copy(alpha = 0.28f) else colors.surface,
        borderColor = if (model.isDefault) colors.primary.copy(alpha = 0.55f) else colors.outlineVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_model_card_${model.modelId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${model.modelId} • ${model.provider.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canManageAiModels) {
                Switch(
                    checked = model.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !model.isDefault && !(isDeprecated && !model.isEnabled),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onPrimary,
                        checkedTrackColor = colors.primary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("model_enable_switch_${model.modelId}")
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (model.isDefault) {
                AiStatusBadge(
                    text = "النموذج الافتراضي",
                    tone = AiBadgeTone.PRIMARY,
                    icon = Icons.Rounded.Star
                )
            } else if (priorityRank != null) {
                AiStatusBadge(
                    text = "احتياطي • #$priorityRank",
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
            if (!model.supportsGenerateContent) {
                AiStatusBadge(
                    text = "لا يدعم التوليد",
                    tone = AiBadgeTone.ERROR
                )
            }
            if (!model.isEnabled) {
                AiStatusBadge(
                    text = "معطّل",
                    tone = AiBadgeTone.MUTED
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedButton(
                onClick = onOpenDetails,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("model_details_button_${model.modelId}")
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("التفاصيل")
            }
            TextButton(
                onClick = onTestModel,
                enabled = hasActiveKey && model.supportsGenerateContent && !isTestingProvider,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("model_test_button_${model.modelId}")
            ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("اختبار")
            }
            if (canManageAiModels && !model.isDefault) {
                TextButton(
                    onClick = onSetDefault,
                    enabled = isEligible,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("model_set_default_button_${model.modelId}")
                ) {
                    Text("تعيين كافتراضي")
                }
            }
        }
    }
}
