package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiModelDefinition
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.ui.ProviderFormState

enum class AiBadgeTone {
    PRIMARY,
    SECONDARY,
    SUCCESS,
    WARNING,
    ERROR,
    MUTED
}

data class RuntimeStatusMeta(
    val label: String,
    val tone: AiBadgeTone
)

object AiSettingsUiMapper {
    private val modelIdRegex = Regex("^[A-Za-z0-9._:-]{1,120}$")

    fun isEligibleModel(model: AiModelDefinition): Boolean =
        model.isEnabled &&
            model.supportsGenerateContent &&
            model.lifecycleStatus != AiModelDefinition.STATUS_DEPRECATED

    fun modelsForProvider(
        models: List<AiModelDefinition>,
        provider: ProviderType
    ): List<AiModelDefinition> = models
        .filter { it.provider == provider }
        .sortedWith(
            compareBy<AiModelDefinition> { !it.isDefault }
                .thenBy { !isEligibleModel(it) }
                .thenBy { it.modelId }
                .thenBy { it.displayName }
        )

    fun defaultModelFor(
        models: List<AiModelDefinition>,
        provider: ProviderType
    ): AiModelDefinition? =
        models.firstOrNull { it.provider == provider && it.isDefault && isEligibleModel(it) }
            ?: models.firstOrNull { it.provider == provider && it.isDefault }
            ?: models.firstOrNull { it.provider == provider && isEligibleModel(it) }

    /**
     * Mirrors the exact fallback candidate resolution used in EduMiniRepository + AiGenerationService.execute().
     * Gemini rotates through enabled, generateContent-capable, non-deprecated models sorted by (!isDefault, modelId, displayName).
     * OpenAI-compatible profiles execute the selected model directly without cross-model fallback.
     */
    fun fallbackChainFor(
        models: List<AiModelDefinition>,
        provider: ProviderType
    ): List<AiModelDefinition> {
        if (provider != ProviderType.GEMINI) return emptyList()
        val primaryId = defaultModelFor(models, provider)?.modelId
        return models
            .filter {
                it.provider == provider &&
                    it.modelId != primaryId &&
                    isEligibleModel(it)
            }
            .sortedWith(
                compareBy<AiModelDefinition> { !it.isDefault }
                    .thenBy { it.modelId }
                    .thenBy { it.displayName }
            )
    }

    fun priorityRankFor(
        model: AiModelDefinition,
        models: List<AiModelDefinition>
    ): Int? {
        val defaultModel = defaultModelFor(models, model.provider)
        if (defaultModel?.modelId == model.modelId && isEligibleModel(model)) return 1
        val fallbackIndex = fallbackChainFor(models, model.provider)
            .indexOfFirst { it.modelId == model.modelId }
        return if (fallbackIndex >= 0) fallbackIndex + 2 else null
    }

    fun maskApiKey(apiKey: String): String {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return "غير مضبوط"
        return if (trimmed.length >= 8) {
            "••••••••••••${trimmed.takeLast(4)}"
        } else {
            "••••••••"
        }
    }

    fun runtimeStatusInfo(status: String, enabled: Boolean = true): RuntimeStatusMeta {
        if (!enabled) return RuntimeStatusMeta("معطّل", AiBadgeTone.MUTED)
        return when (status.uppercase()) {
            "ACTIVE" -> RuntimeStatusMeta("نشط وجاهز", AiBadgeTone.SUCCESS)
            "DISABLED" -> RuntimeStatusMeta("معطّل", AiBadgeTone.MUTED)
            "QUOTA_EXHAUSTED" -> RuntimeStatusMeta("الحصة مستنفدة", AiBadgeTone.ERROR)
            "RATE_LIMITED" -> RuntimeStatusMeta("تهدئة مؤقتة (Rate Limit)", AiBadgeTone.WARNING)
            "INVALID_KEY" -> RuntimeStatusMeta("مفتاح غير صالح", AiBadgeTone.ERROR)
            "NETWORK_ERROR" -> RuntimeStatusMeta("خطأ شبكة", AiBadgeTone.WARNING)
            else -> RuntimeStatusMeta("خطأ مؤقت", AiBadgeTone.ERROR)
        }
    }

    fun lifecycleLabel(status: String): String = when (status.uppercase()) {
        AiModelDefinition.STATUS_AVAILABLE -> "متاح (AVAILABLE)"
        AiModelDefinition.STATUS_PREVIEW -> "معاينة (PREVIEW)"
        AiModelDefinition.STATUS_ROUTED -> "موجّه (ROUTED)"
        AiModelDefinition.STATUS_DEPRECATED -> "متقاعد (DEPRECATED)"
        else -> status
    }

    fun sourceLabel(source: String): String = when (source.uppercase()) {
        AiModelDefinition.SOURCE_GOOGLE -> "كتالوج Google"
        AiModelDefinition.SOURCE_SYSTEM_ADMIN -> "مدير النظام"
        AiModelDefinition.SOURCE_USER -> "تعريف مستخدم"
        else -> source
    }

    fun validateModelInput(
        modelId: String,
        displayName: String,
        existingCatalog: List<AiModelDefinition>,
        editingOriginalModelId: String? = null
    ): String? {
        val cleanId = modelId.trim()
        val cleanName = displayName.trim()
        if (cleanId.isBlank()) return "أدخل معرّف النموذج (Model ID)."
        if (!modelIdRegex.matches(cleanId)) {
            return "معرّف النموذج يجب أن يحتوي أحرفاً إنجليزية أو أرقاماً أو (. _ : -) فقط وبحد أقصى 120 حرفاً."
        }
        if (cleanName.isBlank()) return "أدخل اسم العرض للنموذج."
        if (cleanName.length > 120) return "اسم العرض يجب ألا يتجاوز 120 حرفاً."
        val duplicate = existingCatalog.any {
            it.modelId != editingOriginalModelId && it.modelId.equals(cleanId, ignoreCase = true)
        }
        if (duplicate) return "معرّف النموذج موجود مسبقاً في الكتالوج."
        return null
    }
}

@Composable
fun AiSettingsCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun AiStatusBadge(
    text: String,
    tone: AiBadgeTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val colors = MaterialTheme.colorScheme
    val (bg, fg) = when (tone) {
        AiBadgeTone.PRIMARY -> colors.primaryContainer to colors.onPrimaryContainer
        AiBadgeTone.SECONDARY -> colors.secondaryContainer to colors.onSecondaryContainer
        AiBadgeTone.SUCCESS -> colors.primaryContainer to colors.onPrimaryContainer
        AiBadgeTone.WARNING -> colors.tertiary.copy(alpha = 0.22f) to colors.onSurface
        AiBadgeTone.ERROR -> colors.error.copy(alpha = 0.14f) to colors.error
        AiBadgeTone.MUTED -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AiProviderHeroSelector(
    selectedProvider: ProviderType,
    providers: List<ProviderConfig>,
    modelCatalog: List<AiModelDefinition>,
    onSelectDefaultProvider: (ProviderType) -> Unit,
    modifier: Modifier = Modifier
) {
    AiSettingsCard(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hub,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(7.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ai_settings_default_provider_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.ai_settings_default_provider_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useColumn = maxWidth < 340.dp
            if (useColumn) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProviderType.entries.forEach { type ->
                        ProviderSelectionCard(
                            providerType = type,
                            isSelected = selectedProvider == type,
                            activeKeysCount = providers.count { it.provider == type && it.enabled && it.apiKey.isNotBlank() },
                            defaultModelName = AiSettingsUiMapper.defaultModelFor(modelCatalog, type)?.displayName,
                            onClick = { onSelectDefaultProvider(type) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProviderType.entries.forEach { type ->
                        ProviderSelectionCard(
                            providerType = type,
                            isSelected = selectedProvider == type,
                            activeKeysCount = providers.count { it.provider == type && it.enabled && it.apiKey.isNotBlank() },
                            defaultModelName = AiSettingsUiMapper.defaultModelFor(modelCatalog, type)?.displayName,
                            onClick = { onSelectDefaultProvider(type) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderSelectionCard(
    providerType: ProviderType,
    isSelected: Boolean,
    activeKeysCount: Int,
    defaultModelName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isGemini = providerType == ProviderType.GEMINI
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected && isGemini -> colors.primaryContainer.copy(alpha = 0.55f)
            isSelected && !isGemini -> colors.secondaryContainer.copy(alpha = 0.65f)
            else -> colors.surfaceVariant
        },
        animationSpec = spring(),
        label = "providerCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected && isGemini -> colors.primary
            isSelected && !isGemini -> colors.secondary
            else -> colors.outlineVariant
        },
        animationSpec = spring(),
        label = "providerCardBorder"
    )
    val accent = if (isGemini) colors.primary else colors.secondary
    val icon = if (isGemini) Icons.Rounded.AutoAwesome else Icons.Rounded.Hub

    Surface(
        modifier = modifier
            .testTag("default_provider_${providerType.id}")
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = providerType.displayName,
                        tint = accent,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                if (isSelected) {
                    AiStatusBadge(
                        text = "المزود الافتراضي",
                        tone = if (isGemini) AiBadgeTone.PRIMARY else AiBadgeTone.SECONDARY,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }
            Text(
                text = providerType.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (isGemini) "نماذج Google • تحويل احتياطي تلقائي" else "واجهة OpenAI المتوافقة • نموذج محدد",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
            Text(
                text = defaultModelName?.let { "الافتراضي: $it" } ?: "لم يُعيّن نموذج افتراضي",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (activeKeysCount > 0) "$activeKeysCount مفتاح API فعّال" else "لا يوجد مفتاح فعّال",
                style = MaterialTheme.typography.labelSmall,
                color = if (activeKeysCount > 0) colors.primary else colors.error
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCatalogSummaryCard(
    selectedProvider: ProviderType,
    modelCatalog: List<AiModelDefinition>,
    canManageAiModels: Boolean,
    onOpenCatalogScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val providerModels = remember(modelCatalog, selectedProvider) {
        AiSettingsUiMapper.modelsForProvider(modelCatalog, selectedProvider)
    }
    val defaultModel = remember(modelCatalog, selectedProvider) {
        AiSettingsUiMapper.defaultModelFor(modelCatalog, selectedProvider)
    }
    val fallbackModels = remember(modelCatalog, selectedProvider) {
        AiSettingsUiMapper.fallbackChainFor(modelCatalog, selectedProvider)
    }

    AiSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_model_catalog_summary_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.secondaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.ai_settings_catalog_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ai_settings_catalog_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            AiStatusBadge(
                text = if (canManageAiModels) "إدارة مفعّلة" else "عرض فقط",
                tone = if (canManageAiModels) AiBadgeTone.PRIMARY else AiBadgeTone.MUTED
            )
        }

        if (providerModels.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_catalog_empty_summary")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "لا توجد نماذج منشورة لمزود ${selectedProvider.displayName} حالياً",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = if (canManageAiModels) {
                            "افتح كتالوج النماذج لإضافة نموذج جديد وتعيين النموذج الافتراضي."
                        } else {
                            "تُنشر النماذج من الكتالوج المركزي عند تسجيل الدخول بحساب سحابي، أو يضيفها مدير النظام."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.primaryContainer.copy(alpha = 0.36f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "النموذج الافتراضي الحالي (${selectedProvider.displayName})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimaryContainer
                        )
                        AiStatusBadge(
                            text = "الأولوية #1",
                            tone = AiBadgeTone.PRIMARY,
                            icon = Icons.Rounded.Star
                        )
                    }
                    Text(
                        text = defaultModel?.displayName ?: "غير محدد",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.ExtraBold
                    )
                    defaultModel?.let {
                        Text(
                            text = "${it.modelId} • ${AiSettingsUiMapper.lifecycleLabel(it.lifecycleStatus)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (selectedProvider == ProviderType.GEMINI) {
                        "سلسلة النماذج الاحتياطية (${fallbackModels.size})"
                    } else {
                        "سياسة التوجيه لـ OpenAI"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface
                )
                if (selectedProvider == ProviderType.OPENAI_COMPATIBLE) {
                    Text(
                        text = "ينفّذ مسار التوليد الحالي النموذج المختار لـ OpenAI مباشرة دون انتقال تلقائي بين النماذج.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                } else if (fallbackModels.isEmpty()) {
                    Text(
                        text = "لا توجد نماذج احتياطية إضافية مفعّلة لـ Gemini حالياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fallbackModels.forEachIndexed { idx, model ->
                            AiStatusBadge(
                                text = "#${idx + 2} ${model.displayName}",
                                tone = AiBadgeTone.SECONDARY
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onOpenCatalogScreen,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_ai_model_catalog_button")
        ) {
            Text(
                text = "${stringResource(R.string.ai_settings_open_catalog_cta)} (${modelCatalog.size})",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun ApiKeyManagementHeaderAndForm(
    form: ProviderFormState,
    providers: List<ProviderConfig>,
    filterProvider: String,
    onFilterChange: (String) -> Unit,
    isAddFormExpanded: Boolean,
    onSetAddFormExpanded: (Boolean) -> Unit,
    isTestingProvider: Boolean,
    onSelectProviderType: (ProviderType) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onAddOrUpdateProvider: () -> Unit,
    onCancelEditProvider: () -> Unit,
    onTestFormProvider: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var showFormApiKey by remember { mutableStateOf(false) }
    var validationAttempted by remember(isAddFormExpanded, form.editingProviderId, form.provider) { mutableStateOf(false) }
    val trimmedApiKey = form.apiKey.trim()
    val trimmedBaseUrl = form.baseUrl.trim()
    val isApiKeyValid = trimmedApiKey.isNotEmpty()
    val isBaseUrlValid = form.provider != ProviderType.OPENAI_COMPATIBLE ||
        com.example.data.ai.OpenAiEndpointPolicy.isAllowed(trimmedBaseUrl)
    val formVisible = isAddFormExpanded || form.editingProviderId != null

    AiSettingsCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.ai_settings_keys_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ai_settings_keys_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val tabs = listOf(
                "ALL" to "الكل (${providers.size})",
                ProviderType.GEMINI.id to "Gemini (${providers.count { it.provider == ProviderType.GEMINI }})",
                ProviderType.OPENAI_COMPATIBLE.id to "OpenAI (${providers.count { it.provider == ProviderType.OPENAI_COMPATIBLE }})"
            )
            tabs.forEachIndexed { index, (key, label) ->
                SegmentedButton(
                    selected = filterProvider == key,
                    onClick = { onFilterChange(key) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                    modifier = Modifier.testTag("api_key_filter_$key")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!formVisible) {
            OutlinedButton(
                onClick = { onSetAddFormExpanded(true) },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_add_api_key_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ai_settings_add_key_cta),
                    color = colors.primary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        AnimatedVisibility(
            visible = formVisible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val editingAlias = providers.firstOrNull { it.id == form.editingProviderId }?.label
                        Text(
                            text = if (form.editingProviderId != null) {
                                "تعديل ${editingAlias ?: "مفتاح API"}"
                            } else {
                                stringResource(R.string.ai_settings_add_key_cta)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        IconButton(
                            onClick = {
                                onSetAddFormExpanded(false)
                                if (form.editingProviderId != null) onCancelEditProvider()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق النموذج",
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }

                    if (form.editingProviderId == null) {
                        Text(
                            text = stringResource(R.string.settings_provider_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProviderType.entries.forEach { type ->
                                val selected = form.provider == type
                                Surface(
                                    selected = selected,
                                    onClick = { onSelectProviderType(type) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) colors.primaryContainer else colors.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) colors.primary else colors.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("provider_type_${type.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = colors.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = type.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        AiStatusBadge(
                            text = form.provider.displayName,
                            tone = AiBadgeTone.PRIMARY
                        )
                    }

                    if (form.provider == ProviderType.OPENAI_COMPATIBLE) {
                        Text(
                            text = stringResource(R.string.settings_base_url_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface
                        )
                        OutlinedTextField(
                            value = form.baseUrl,
                            onValueChange = onBaseUrlChange,
                            singleLine = true,
                            isError = validationAttempted && !isBaseUrlValid,
                            supportingText = when {
                                validationAttempted && !isBaseUrlValid -> {
                                    { Text(com.example.data.ai.OpenAiEndpointPolicy.VALIDATION_MESSAGE_AR) }
                                }
                                com.example.data.ai.OpenAiEndpointPolicy.isLocalHttpEndpoint(trimmedBaseUrl) -> {
                                    { Text("اتصال محلي غير مشفر؛ يُسمح به فقط للخوادم على نفس الجهاز.") }
                                }
                                else -> null
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.surface,
                                unfocusedContainerColor = colors.surface,
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("provider_baseurl_input")
                        )
                    }

                    Text(
                        text = stringResource(R.string.settings_api_key_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface
                    )
                    OutlinedTextField(
                        value = form.apiKey,
                        onValueChange = onApiKeyChange,
                        singleLine = true,
                        isError = validationAttempted && !isApiKeyValid,
                        supportingText = if (validationAttempted && !isApiKeyValid) {
                            { Text("مفتاح API مطلوب ولا يمكن تركه فارغاً.") }
                        } else null,
                        visualTransformation = if (showFormApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showFormApiKey = !showFormApiKey },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showFormApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showFormApiKey) {
                                        stringResource(R.string.ai_settings_hide_key_cd)
                                    } else {
                                        stringResource(R.string.ai_settings_reveal_key_cd)
                                    },
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surface,
                            unfocusedContainerColor = colors.surface,
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_apikey_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestFormProvider,
                            enabled = !isTestingProvider,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_form_provider_button")
                        ) {
                            if (isTestingProvider) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.NetworkCheck,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTestingProvider) "جارٍ الاختبار..." else "اختبار الاتصال",
                                color = colors.primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (form.editingProviderId != null) {
                            OutlinedButton(
                                onClick = {
                                    validationAttempted = false
                                    onSetAddFormExpanded(false)
                                    onCancelEditProvider()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("إلغاء", color = colors.onSurfaceVariant)
                            }
                        }
                    }

                    EduYellowButton(
                        text = if (form.editingProviderId != null) "حفظ المفتاح" else stringResource(R.string.settings_add_api_cta),
                        onClick = {
                            if (isApiKeyValid && isBaseUrlValid) {
                                validationAttempted = false
                                onAddOrUpdateProvider()
                                onSetAddFormExpanded(false)
                            } else {
                                validationAttempted = true
                            }
                        },
                        icon = Icons.Rounded.Add,
                        testTag = "add_provider_button"
                    )
                }
            }
        }
    }
}

@Composable
fun ApiKeysEmptyStateCard(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    AiSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("api_keys_empty_state"),
        containerColor = colors.surfaceVariant
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = "لا توجد مفاتيح API محفوظة لهذا التصنيف",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface
                )
                Text(
                    text = "أضف مفتاحاً واحداً على الأقل لبدء اختبار الاتصال والتوليد مع المزود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiKeyCard(
    profile: ProviderConfig,
    priorityRank: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isTestingProvider: Boolean,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onReactivate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var revealKey by remember(profile.id) { mutableStateOf(false) }
    val statusMeta = AiSettingsUiMapper.runtimeStatusInfo(profile.runtimeStatus, profile.enabled)
    val statusIcon = when (statusMeta.tone) {
        AiBadgeTone.SUCCESS -> Icons.Rounded.CheckCircle
        AiBadgeTone.WARNING -> Icons.Rounded.WarningAmber
        AiBadgeTone.ERROR -> Icons.Rounded.ErrorOutline
        else -> null
    }

    AiSettingsCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("api_key_card_${profile.label}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AiStatusBadge(
                        text = profile.provider.displayName,
                        tone = if (profile.provider == ProviderType.GEMINI) AiBadgeTone.PRIMARY else AiBadgeTone.SECONDARY
                    )
                    AiStatusBadge(
                        text = "الأولوية #$priorityRank",
                        tone = AiBadgeTone.MUTED
                    )
                    AiStatusBadge(
                        text = statusMeta.label,
                        tone = statusMeta.tone,
                        icon = statusIcon
                    )
                }
            }
            Switch(
                checked = profile.enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onPrimary,
                    checkedTrackColor = colors.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_provider_${profile.id}")
            )
        }

        Surface(
            shape = RoundedCornerShape(11.dp),
            color = colors.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (revealKey) profile.apiKey else AiSettingsUiMapper.maskApiKey(profile.apiKey),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("api_key_value_${profile.id}")
                    )
                    if (profile.provider == ProviderType.OPENAI_COMPATIBLE && profile.baseUrl.isNotBlank()) {
                        Text(
                            text = profile.baseUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${profile.dailyRequestsUsed} محاولة مسجلة اليوم",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { revealKey = !revealKey },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_reveal_key_${profile.id}")
                ) {
                    Icon(
                        imageVector = if (revealKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (revealKey) {
                            stringResource(R.string.ai_settings_hide_key_cd)
                        } else {
                            stringResource(R.string.ai_settings_reveal_key_cd)
                        },
                        tint = colors.onSurfaceVariant
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(
                onClick = onTest,
                enabled = !isTestingProvider,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("اختبار")
            }
            TextButton(
                onClick = onEdit,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تعديل")
            }
            if (profile.runtimeStatus != "ACTIVE" && profile.enabled) {
                TextButton(
                    onClick = onReactivate,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تنشيط")
                }
            }
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "رفع الأولوية",
                    tint = if (canMoveUp) colors.primary else colors.outline
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "خفض الأولوية",
                    tint = if (canMoveDown) colors.primary else colors.outline
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_provider_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_provider),
                    tint = colors.error
                )
            }
        }
    }
}

