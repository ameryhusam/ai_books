package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiModelDefinition
import com.example.data.repository.EduMiniRepository
import com.example.model.CloudDraft
import com.example.model.GenerationRunRecord
import com.example.model.LearnerProfile
import com.example.model.LessonProgress
import com.example.model.ParentProfile
import com.example.model.PromptTemplateRecord
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.model.SyncUiState
import com.example.model.TaskType
import com.example.ui.ProviderFormState
import com.example.ui.components.AiBadgeTone
import com.example.ui.components.AiCatalogSummaryCard
import com.example.ui.components.AiProviderHeroSelector
import com.example.ui.components.AiSettingsCard
import com.example.ui.components.AiSettingsUiMapper
import com.example.ui.components.AiStatusBadge
import com.example.ui.components.ApiKeyCard
import com.example.ui.components.ApiKeyManagementHeaderAndForm
import com.example.ui.components.ApiKeysEmptyStateCard
import com.example.ui.components.EduPill
import com.example.ui.components.SettingsBackupAndDataCard
import com.example.ui.components.SettingsUsersManagementCard
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduHeroSub
import com.example.ui.theme.EduSecurityBg
import com.example.ui.theme.EduSecurityText
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FilterList
import com.example.model.TaskCategory
import com.example.ui.components.EduDropdownOption
import com.example.ui.components.EduOrderedFilterDropdown
import com.example.ui.components.EduSectionHeader
import com.example.ui.components.icon
import com.example.ui.theme.EduWhite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

private enum class SettingsSubScreen(val titleAr: String) {
    HUB("الإعدادات"),
    CLOUD_SYNC("الحساب والمزامنة السحابية"),
    LEARNING("معايير اجتياز الدرس والتصحيح"),
    BACKUP("النسخ الاحتياطي والاستعادة"),
    USERS("إدارة الطلاب وأولياء الأمور"),
    AI_PROVIDERS("المزود ومفاتيح الاتصال"),
    PROMPT_TEMPLATES("قوالب الأوامر والـ Schemas"),
    RECENT_RUNS("سجل التشغيلات الأخيرة")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    form: ProviderFormState,
    providers: List<ProviderConfig>,
    selectedProvider: ProviderType,
    isTestingProvider: Boolean = false,
    modelCatalog: List<AiModelDefinition> = emptyList(),
    canManageAiModels: Boolean = false,
    lessonQuizPassPercent: Int = EduMiniRepository.LESSON_QUIZ_PASS_PERCENT,
    canManageLearningSettings: Boolean = canManageAiModels,
    onUpdateLessonQuizPassPercent: (Int) -> Unit = {},
    onAddAiModel: (AiModelDefinition) -> Unit = {},
    onUpdateAiModel: (String, AiModelDefinition) -> Unit = { _, _ -> },
    onDeleteAiModel: (String) -> Unit = {},
    onSetDefaultAiModel: (ProviderType, String) -> Unit = { _, _ -> },
    onSelectDefaultProvider: (ProviderType) -> Unit,
    recentRuns: List<GenerationRunRecord>,
    promptTemplates: List<PromptTemplateRecord> = emptyList(),
    userEmail: String? = null,
    userDisplayName: String? = null,
    isCloudAuthenticated: Boolean = false,
    cloudDraftsState: SyncUiState<List<CloudDraft>> = SyncUiState.Loading,
    cloudProgressState: SyncUiState<List<LessonProgress>> = SyncUiState.Loading,
    onSyncWorkspaceToCloud: () -> Unit = {},
    onPullWorkspaceFromCloud: (() -> Unit)? = null,
    onOpenGoogleAuth: (() -> Unit)? = null,
    onSignOut: () -> Unit = {},
    onBackToLibrary: () -> Unit = {},
    onOpenAdminUsers: (() -> Unit)? = null,
    onSelectProviderType: (ProviderType) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onAddOrUpdateProvider: () -> Unit,
    onCancelEditProvider: () -> Unit = {},
    onEditProvider: (ProviderConfig) -> Unit = {},
    onTestFormProvider: () -> Unit = {},
    onTestSavedProvider: (ProviderConfig) -> Unit = {},
    onToggleProvider: (String) -> Unit,
    onReactivateProvider: (String) -> Unit = {},
    onMoveProvider: (String, Int) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onClearRecentRuns: () -> Unit = {},
    onSavePromptTemplate: (String, TaskType, String, String, String, String?) -> Unit = { _, _, _, _, _, _ -> },
    onDeletePromptTemplate: (String) -> Unit = {},
    onUseTemplateInStudio: (PromptTemplateRecord) -> Unit = {},
    availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableParents: List<ParentProfile> = listOf(ParentProfile.DEFAULT),
    activeParent: ParentProfile = ParentProfile.DEFAULT,
    parentLinksByParentId: Map<String, List<String>> = emptyMap(),
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onAddLearner: (String, String?) -> Unit = { _, _ -> },
    onSelectLearner: (String) -> Unit = {},
    onUpdateLearnerGrade: (String, String?) -> Unit = { _, _ -> },
    onDeleteLearner: (String) -> Unit = {},
    onAddParent: (String) -> Unit = {},
    onSelectParent: (String) -> Unit = {},
    onDeleteParent: (String) -> Unit = {},
    onToggleParentStudentLink: (String, String) -> Unit = { _, _ -> },
    hasWorkspace: Boolean = false,
    workspaceLabel: String? = null,
    onExportBackupJson: () -> Unit = {},
    onRestoreBackupJson: () -> Unit = {},
    onExportWorkspaceZip: () -> Unit = {},
    onImportWorkspacePackageZip: () -> Unit = {},
    initialSubScreenName: String? = null,
    modifier: Modifier = Modifier
) {
    var showModelCatalogSubScreen by rememberSaveable { mutableStateOf(false) }

    AnimatedContent(
        targetState = showModelCatalogSubScreen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier.fillMaxSize(),
        label = "settingsSubScreenTransition"
    ) { inCatalog ->
        if (inCatalog) {
            AiModelCatalogScreen(
                selectedProvider = selectedProvider,
                modelCatalog = modelCatalog,
                providers = providers,
                canManageAiModels = canManageAiModels,
                isTestingProvider = isTestingProvider,
                onBack = { showModelCatalogSubScreen = false },
                onAddAiModel = onAddAiModel,
                onUpdateAiModel = onUpdateAiModel,
                onDeleteAiModel = onDeleteAiModel,
                onSetDefaultAiModel = onSetDefaultAiModel,
                onTestSavedProvider = onTestSavedProvider
            )
        } else {
            SettingsHubContent(
                form = form,
                providers = providers,
                selectedProvider = selectedProvider,
                isTestingProvider = isTestingProvider,
                modelCatalog = modelCatalog,
                canManageAiModels = canManageAiModels,
                lessonQuizPassPercent = lessonQuizPassPercent,
                canManageLearningSettings = canManageLearningSettings,
                onUpdateLessonQuizPassPercent = onUpdateLessonQuizPassPercent,
                onOpenModelCatalog = { showModelCatalogSubScreen = true },
                onSelectDefaultProvider = onSelectDefaultProvider,
                recentRuns = recentRuns,
                promptTemplates = promptTemplates,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                isCloudAuthenticated = isCloudAuthenticated,
                cloudDraftsState = cloudDraftsState,
                cloudProgressState = cloudProgressState,
                onSyncWorkspaceToCloud = onSyncWorkspaceToCloud,
                onPullWorkspaceFromCloud = onPullWorkspaceFromCloud,
                onOpenGoogleAuth = onOpenGoogleAuth,
                onSignOut = onSignOut,
                onOpenAdminUsers = onOpenAdminUsers,
                onSelectProviderType = onSelectProviderType,
                onBaseUrlChange = onBaseUrlChange,
                onApiKeyChange = onApiKeyChange,
                onAddOrUpdateProvider = onAddOrUpdateProvider,
                onCancelEditProvider = onCancelEditProvider,
                onEditProvider = onEditProvider,
                onTestFormProvider = onTestFormProvider,
                onTestSavedProvider = onTestSavedProvider,
                onToggleProvider = onToggleProvider,
                onReactivateProvider = onReactivateProvider,
                onMoveProvider = onMoveProvider,
                onDeleteProvider = onDeleteProvider,
                onClearRecentRuns = onClearRecentRuns,
                onSavePromptTemplate = onSavePromptTemplate,
                onDeletePromptTemplate = onDeletePromptTemplate,
                onUseTemplateInStudio = onUseTemplateInStudio,
                availableLearners = availableLearners,
                activeLearner = activeLearner,
                availableParents = availableParents,
                activeParent = activeParent,
                parentLinksByParentId = parentLinksByParentId,
                gradeNamesByKey = gradeNamesByKey,
                onAddLearner = onAddLearner,
                onSelectLearner = onSelectLearner,
                onUpdateLearnerGrade = onUpdateLearnerGrade,
                onDeleteLearner = onDeleteLearner,
                onAddParent = onAddParent,
                onSelectParent = onSelectParent,
                onDeleteParent = onDeleteParent,
                onToggleParentStudentLink = onToggleParentStudentLink,
                hasWorkspace = hasWorkspace,
                workspaceLabel = workspaceLabel,
                onExportBackupJson = onExportBackupJson,
                onRestoreBackupJson = onRestoreBackupJson,
                onExportWorkspaceZip = onExportWorkspaceZip,
                onImportWorkspacePackageZip = onImportWorkspacePackageZip,
                initialSubScreenName = initialSubScreenName
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsHubContent(
    form: ProviderFormState,
    providers: List<ProviderConfig>,
    selectedProvider: ProviderType,
    isTestingProvider: Boolean,
    modelCatalog: List<AiModelDefinition>,
    canManageAiModels: Boolean,
    lessonQuizPassPercent: Int,
    canManageLearningSettings: Boolean,
    onUpdateLessonQuizPassPercent: (Int) -> Unit,
    onOpenModelCatalog: () -> Unit,
    onSelectDefaultProvider: (ProviderType) -> Unit,
    recentRuns: List<GenerationRunRecord>,
    promptTemplates: List<PromptTemplateRecord>,
    userEmail: String?,
    userDisplayName: String?,
    isCloudAuthenticated: Boolean,
    cloudDraftsState: SyncUiState<List<CloudDraft>>,
    cloudProgressState: SyncUiState<List<LessonProgress>>,
    onSyncWorkspaceToCloud: () -> Unit,
    onPullWorkspaceFromCloud: (() -> Unit)?,
    onOpenGoogleAuth: (() -> Unit)?,
    onSignOut: () -> Unit,
    onOpenAdminUsers: (() -> Unit)?,
    onSelectProviderType: (ProviderType) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onAddOrUpdateProvider: () -> Unit,
    onCancelEditProvider: () -> Unit,
    onEditProvider: (ProviderConfig) -> Unit,
    onTestFormProvider: () -> Unit,
    onTestSavedProvider: (ProviderConfig) -> Unit,
    onToggleProvider: (String) -> Unit,
    onReactivateProvider: (String) -> Unit,
    onMoveProvider: (String, Int) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onClearRecentRuns: () -> Unit,
    onSavePromptTemplate: (String, TaskType, String, String, String, String?) -> Unit,
    onDeletePromptTemplate: (String) -> Unit,
    onUseTemplateInStudio: (PromptTemplateRecord) -> Unit,
    availableLearners: List<LearnerProfile>,
    activeLearner: LearnerProfile,
    availableParents: List<ParentProfile>,
    activeParent: ParentProfile,
    parentLinksByParentId: Map<String, List<String>>,
    gradeNamesByKey: Map<String, String>,
    onAddLearner: (String, String?) -> Unit,
    onSelectLearner: (String) -> Unit,
    onUpdateLearnerGrade: (String, String?) -> Unit,
    onDeleteLearner: (String) -> Unit,
    onAddParent: (String) -> Unit,
    onSelectParent: (String) -> Unit,
    onDeleteParent: (String) -> Unit,
    onToggleParentStudentLink: (String, String) -> Unit,
    hasWorkspace: Boolean,
    workspaceLabel: String?,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onImportWorkspacePackageZip: () -> Unit,
    initialSubScreenName: String? = null
) {
    var activeSubScreenName by rememberSaveable(initialSubScreenName) {
        val initial = initialSubScreenName?.let { raw ->
            runCatching { SettingsSubScreen.valueOf(raw) }.getOrNull()
        } ?: SettingsSubScreen.HUB
        mutableStateOf(initial.name)
    }
    val activeSubScreen = remember(activeSubScreenName) {
        runCatching { SettingsSubScreen.valueOf(activeSubScreenName) }.getOrDefault(SettingsSubScreen.HUB)
    }

    BackHandler(enabled = activeSubScreen != SettingsSubScreen.HUB) {
        activeSubScreenName = SettingsSubScreen.HUB.name
    }

    val colors = MaterialTheme.colorScheme
    var templatesExpanded by rememberSaveable { mutableStateOf(true) }
    var runsExpanded by rememberSaveable { mutableStateOf(true) }
    var apiKeyFilter by rememberSaveable { mutableStateOf("ALL") }
    var isAddApiKeyExpanded by rememberSaveable { mutableStateOf(false) }

    var newTplTitle by remember { mutableStateOf("") }
    var newTplCategory by remember { mutableStateOf(TaskType.EXPLANATION.category) }
    var newTplTask by remember { mutableStateOf(TaskType.EXPLANATION) }
    var templateCategoryFilter by rememberSaveable { mutableStateOf("ALL") }
    var newTplInstructions by remember { mutableStateOf("") }
    var newTplSchema by remember { mutableStateOf("") }
    var newTplMapping by remember { mutableStateOf("") }
    var editingTemplateId by remember { mutableStateOf<String?>(null) }
    var templateValidationError by remember { mutableStateOf<String?>(null) }

    val activeProviderDefaultModel = remember(modelCatalog, selectedProvider) {
        AiSettingsUiMapper.defaultModelFor(modelCatalog, selectedProvider)
    }
    val activeKeysForSelected = remember(providers, selectedProvider) {
        providers.count { it.provider == selectedProvider && it.enabled && it.apiKey.isNotBlank() }
    }
    val filteredProviders = remember(providers, apiKeyFilter) {
        providers
            .filter { apiKeyFilter == "ALL" || it.provider.id == apiKeyFilter }
            .sortedWith(
                compareBy<ProviderConfig> { it.provider.id }
                    .thenBy { it.priority }
                    .thenBy { it.createdAt }
            )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxSize()
        ) {
            if (activeSubScreen != SettingsSubScreen.HUB) {
                Surface(
                    color = colors.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { activeSubScreenName = SettingsSubScreen.HUB.name }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("settings_subscreen_back_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "العودة للإعدادات",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = activeSubScreen.titleAr,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                }
            }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("settings_lazy_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeSubScreen == SettingsSubScreen.HUB) {
            item(key = "settings_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = EduGreenDark
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(EduGreenDark, EduGreen)
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    text = stringResource(R.string.settings_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = EduWhite
                                )
                                Text(
                                    text = stringResource(R.string.settings_sub),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EduHeroSub
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EduWhite.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = EduWhite,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeroPill(text = "المزود: ${selectedProvider.displayName}")
                            HeroPill(text = "الافتراضي: ${activeProviderDefaultModel?.displayName ?: "غير محدد"}")
                            HeroPill(text = "مفاتيح فعّالة: $activeKeysForSelected")
                        }
                    }
                }
            }

            item(key = "settings_group_account") {
                val accountSubtitle = if (isCloudAuthenticated) {
                    userEmail?.takeIf { it.isNotBlank() } ?: "متصل بحساب Google"
                } else {
                    "الوضع المحلي نشط — سجّل الدخول للمزامنة"
                }
                SettingsGroupContainer(title = "الحساب والمزامنة") {
                    SettingsGroupRow(
                        icon = if (isCloudAuthenticated) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        title = stringResource(R.string.cloud_sync_heading),
                        subtitle = accountSubtitle,
                        onClick = { activeSubScreenName = SettingsSubScreen.CLOUD_SYNC.name },
                        testTag = "settings_group_cloud_sync"
                    )
                }
            }

            item(key = "settings_group_learning_data") {
                SettingsGroupContainer(title = "التعلم والبيانات") {
                    SettingsGroupRow(
                        icon = Icons.Rounded.CheckCircle,
                        title = "معايير اجتياز الدرس",
                        subtitle = "النسبة المعتمدة حالياً: ${lessonQuizPassPercent}%",
                        onClick = { activeSubScreenName = SettingsSubScreen.LEARNING.name },
                        testTag = "settings_group_learning"
                    )
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsGroupRow(
                        icon = Icons.Rounded.Backup,
                        title = "النسخ الاحتياطي والبيانات",
                        subtitle = "تصدير واستعادة JSON وحزم ZIP",
                        onClick = { activeSubScreenName = SettingsSubScreen.BACKUP.name },
                        testTag = "settings_group_backup"
                    )
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsGroupRow(
                        icon = Icons.Rounded.People,
                        title = "الطلاب وأولياء الأمور",
                        subtitle = if (onOpenAdminUsers != null) {
                            "${availableLearners.size} طالب • ${availableParents.size} ولي أمر (الانتقال للوحة الإدارة)"
                        } else {
                            "${availableLearners.size} طالب • ${availableParents.size} ولي أمر"
                        },
                        onClick = {
                            if (onOpenAdminUsers != null) onOpenAdminUsers()
                            else activeSubScreenName = SettingsSubScreen.USERS.name
                        },
                        testTag = "settings_group_users"
                    )
                }
            }

            item(key = "settings_group_ai") {
                SettingsGroupContainer(title = "الذكاء الاصطناعي والمطور") {
                    SettingsGroupRow(
                        icon = Icons.Rounded.Tune,
                        title = "كتالوج النماذج الذكية",
                        subtitle = "الافتراضي: ${activeProviderDefaultModel?.displayName ?: "غير محدد"}",
                        onClick = onOpenModelCatalog,
                        testTag = "settings_group_ai_catalog"
                    )
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsGroupRow(
                        icon = Icons.Rounded.VpnKey,
                        title = "المزود ومفاتيح الاتصال (API Keys)",
                        subtitle = "${selectedProvider.displayName} • $activeKeysForSelected مفاتيح فعّالة",
                        onClick = { activeSubScreenName = SettingsSubScreen.AI_PROVIDERS.name },
                        testTag = "settings_group_ai_providers"
                    )
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsGroupRow(
                        icon = Icons.Rounded.Description,
                        title = "قوالب التعليمات والـ Schemas",
                        subtitle = "${promptTemplates.size} قالب محفوظ",
                        onClick = { activeSubScreenName = SettingsSubScreen.PROMPT_TEMPLATES.name },
                        testTag = "settings_group_prompt_templates"
                    )
                    HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsGroupRow(
                        icon = Icons.Rounded.History,
                        title = "سجل التشغيلات الأخيرة",
                        subtitle = "${recentRuns.size} عملية مسجلة",
                        onClick = { activeSubScreenName = SettingsSubScreen.RECENT_RUNS.name },
                        testTag = "settings_group_recent_runs"
                    )
                }
            }

            } // End HUB

            if (activeSubScreen == SettingsSubScreen.CLOUD_SYNC) {
            item(key = "cloud_sync_account") {
                val hasCloudError = cloudDraftsState is SyncUiState.Error || cloudProgressState is SyncUiState.Error
                val isCloudLoading = cloudDraftsState is SyncUiState.Loading || cloudProgressState is SyncUiState.Loading
                AiSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_sync_account")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (hasCloudError) colors.error.copy(alpha = 0.14f) else colors.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                if (isCloudLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.padding(8.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimaryContainer
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (hasCloudError) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = if (hasCloudError) colors.error else colors.onPrimaryContainer,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.cloud_sync_heading),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = if (isCloudAuthenticated) {
                                        listOfNotNull(
                                            userDisplayName?.takeIf { it.isNotBlank() },
                                            userEmail?.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ").ifBlank { "حساب Google موثّق" }
                                    } else {
                                        "الوضع المحلي نشط (سجّل بحساب Google لتفعيل المزامنة السحابية)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        if (isCloudAuthenticated) {
                            TextButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.auth_sign_out_cta),
                                    color = colors.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val syncSummaryText = when {
                        cloudDraftsState is SyncUiState.Error -> "تعذر الاتصال بالسحابة: ${cloudDraftsState.message}"
                        cloudProgressState is SyncUiState.Error -> "تعذر مزامنة التقدم: ${cloudProgressState.message}"
                        cloudDraftsState is SyncUiState.Success && cloudProgressState is SyncUiState.Success ->
                            "متصل • ${cloudDraftsState.data.size} مسودة • ${cloudProgressState.data.size} سجل تقدم"
                        else -> "جارٍ الاتصال بالسحابة التعليمية..."
                    }
                    AiStatusBadge(
                        text = syncSummaryText,
                        tone = when {
                            hasCloudError -> AiBadgeTone.ERROR
                            isCloudLoading -> AiBadgeTone.MUTED
                            else -> AiBadgeTone.SUCCESS
                        }
                    )

                    if (!isCloudAuthenticated && onOpenGoogleAuth != null) {
                        OutlinedButton(
                            onClick = onOpenGoogleAuth,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_google_sign_in_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تسجيل الدخول بحساب Google للمزامنة",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSyncWorkspaceToCloud,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_sync_cloud_button")
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.cloud_sync_now_cta),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (isCloudAuthenticated && onPullWorkspaceFromCloud != null) {
                            OutlinedButton(
                                onClick = onPullWorkspaceFromCloud,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.secondary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.secondary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_pull_cloud_button")
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "استيراد المسودات والتقدم من السحابة",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            } // End CLOUD_SYNC

            if (activeSubScreen == SettingsSubScreen.USERS) {
            item(key = "settings_users_management") {
                SettingsUsersManagementCard(
                    availableLearners = availableLearners,
                    activeLearner = activeLearner,
                    availableParents = availableParents,
                    activeParent = activeParent,
                    parentLinksByParentId = parentLinksByParentId,
                    gradeNamesByKey = gradeNamesByKey,
                    onAddLearner = onAddLearner,
                    onSelectLearner = onSelectLearner,
                    onUpdateLearnerGrade = onUpdateLearnerGrade,
                    onDeleteLearner = onDeleteLearner,
                    onAddParent = onAddParent,
                    onSelectParent = onSelectParent,
                    onDeleteParent = onDeleteParent,
                    onToggleParentStudentLink = onToggleParentStudentLink
                )
            }
            } // End USERS

            if (activeSubScreen == SettingsSubScreen.BACKUP) {
            item(key = "settings_backup_management") {
                SettingsBackupAndDataCard(
                    hasWorkspace = hasWorkspace,
                    workspaceLabel = workspaceLabel,
                    onExportBackupJson = onExportBackupJson,
                    onRestoreBackupJson = onRestoreBackupJson,
                    onExportWorkspaceZip = onExportWorkspaceZip,
                    onImportWorkspacePackageZip = onImportWorkspacePackageZip
                )
            }
            } // End BACKUP

            if (activeSubScreen == SettingsSubScreen.LEARNING) {
            item(key = "lesson_pass_threshold_section") {
                val presets = listOf(70, 80, 90, 100)
                AiSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lesson_pass_percent_card")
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
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "معايير اجتياز الدرس والتصحيح",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.primaryContainer
                        ) {
                            Text(
                                text = "${lessonQuizPassPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("lesson_pass_percent_value")
                            )
                        }
                    }

                    Text(
                        text = "الافتراضي 90%. تُطبَّق هذه النسبة على اختبار اجتياز الدرس (الأسئلة الموضوعية المحددة للبوابة)، بينما تُصحَّح الأسئلة المفتوحة (الإجابة القصيرة، إكمال الفراغ، اكتشف الخطأ، وصحّح الخطأ) يدوياً من المعلم في الامتحانات والأنشطة دون تعطيل إكمال الدرس ذاتياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )

                    if (canManageLearningSettings) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { preset ->
                                EduPill(
                                    text = "$preset%",
                                    active = lessonQuizPassPercent == preset,
                                    onClick = { onUpdateLessonQuizPassPercent(preset) },
                                    testTag = "pass_percent_preset_$preset"
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onUpdateLessonQuizPassPercent(
                                        (lessonQuizPassPercent - 5).coerceIn(
                                            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
                                        )
                                    )
                                },
                                enabled = lessonQuizPassPercent > EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pass_percent_decrease_button")
                            ) {
                                Text("-5%", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateLessonQuizPassPercent(
                                        (lessonQuizPassPercent - 1).coerceIn(
                                            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
                                        )
                                    )
                                },
                                enabled = lessonQuizPassPercent > EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pass_percent_step_down_button")
                            ) {
                                Text("-1%", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateLessonQuizPassPercent(
                                        (lessonQuizPassPercent + 1).coerceIn(
                                            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
                                        )
                                    )
                                },
                                enabled = lessonQuizPassPercent < EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pass_percent_step_up_button")
                            ) {
                                Text("+1%", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateLessonQuizPassPercent(
                                        (lessonQuizPassPercent + 5).coerceIn(
                                            EduMiniRepository.MIN_LESSON_QUIZ_PASS_PERCENT,
                                            EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT
                                        )
                                    )
                                },
                                enabled = lessonQuizPassPercent < EduMiniRepository.MAX_LESSON_QUIZ_PASS_PERCENT,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pass_percent_increase_button")
                            ) {
                                Text("+5%", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (lessonQuizPassPercent != EduMiniRepository.LESSON_QUIZ_PASS_PERCENT) {
                            TextButton(
                                onClick = {
                                    onUpdateLessonQuizPassPercent(EduMiniRepository.LESSON_QUIZ_PASS_PERCENT)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pass_percent_reset_button")
                            ) {
                                Text(
                                    text = "استعادة الافتراضي (${EduMiniRepository.LESSON_QUIZ_PASS_PERCENT}%)",
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        AiStatusBadge(
                            text = "عرض فقط — يتطلب صلاحية المدير أو المعلم للتعديل",
                            tone = AiBadgeTone.MUTED,
                            modifier = Modifier.testTag("lesson_pass_percent_readonly_badge")
                        )
                    }
                }
            }
            } // End LEARNING

            if (activeSubScreen == SettingsSubScreen.AI_PROVIDERS) {
            item(key = "default_provider_section") {
                AiProviderHeroSelector(
                    selectedProvider = selectedProvider,
                    providers = providers,
                    modelCatalog = modelCatalog,
                    onSelectDefaultProvider = onSelectDefaultProvider
                )
            }

            item(key = "ai_model_catalog_summary") {
                AiCatalogSummaryCard(
                    selectedProvider = selectedProvider,
                    modelCatalog = modelCatalog,
                    canManageAiModels = canManageAiModels,
                    onOpenCatalogScreen = onOpenModelCatalog
                )
            }

            item(key = "api_key_header_and_form") {
                ApiKeyManagementHeaderAndForm(
                    form = form,
                    providers = providers,
                    filterProvider = apiKeyFilter,
                    onFilterChange = { apiKeyFilter = it },
                    isAddFormExpanded = isAddApiKeyExpanded,
                    onSetAddFormExpanded = { isAddApiKeyExpanded = it },
                    isTestingProvider = isTestingProvider,
                    onSelectProviderType = onSelectProviderType,
                    onBaseUrlChange = onBaseUrlChange,
                    onApiKeyChange = onApiKeyChange,
                    onAddOrUpdateProvider = onAddOrUpdateProvider,
                    onCancelEditProvider = onCancelEditProvider,
                    onTestFormProvider = onTestFormProvider
                )
            }

            if (filteredProviders.isEmpty()) {
                item(key = "api_keys_empty") {
                    ApiKeysEmptyStateCard()
                }
            } else {
                items(
                    items = filteredProviders,
                    key = { "api_key_${it.id}" }
                ) { profile ->
                    val providerKeys = remember(providers, profile.provider) {
                        providers
                            .filter { it.provider == profile.provider }
                            .sortedWith(compareBy<ProviderConfig> { it.priority }.thenBy { it.createdAt })
                    }
                    val providerIndex = providerKeys.indexOfFirst { it.id == profile.id }.coerceAtLeast(0)
                    ApiKeyCard(
                        profile = profile,
                        priorityRank = providerIndex + 1,
                        canMoveUp = providerIndex > 0,
                        canMoveDown = providerIndex < providerKeys.lastIndex,
                        isTestingProvider = isTestingProvider,
                        onTest = { onTestSavedProvider(profile) },
                        onEdit = {
                            isAddApiKeyExpanded = true
                            onEditProvider(profile)
                        },
                        onToggle = { onToggleProvider(profile.id) },
                        onReactivate = { onReactivateProvider(profile.id) },
                        onMoveUp = { onMoveProvider(profile.id, -1) },
                        onMoveDown = { onMoveProvider(profile.id, 1) },
                        onDelete = { onDeleteProvider(profile.id) }
                    )
                }
            }
            } // End AI_PROVIDERS

            if (activeSubScreen == SettingsSubScreen.PROMPT_TEMPLATES) {
            item(key = "prompt_templates_section") {
                AiSettingsCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { templatesExpanded = !templatesExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "مكتبة قوالب الأوامر (${promptTemplates.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (templatesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (templatesExpanded) "طي قوالب الأوامر" else "توسيع قوالب الأوامر",
                            tint = colors.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = templatesExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val groupedTasks = remember { TaskType.groupedByCategory() }
                            val formCategoryOptions = remember(groupedTasks) {
                                TaskCategory.entries.sortedBy { it.sortOrder }.map { cat ->
                                    EduDropdownOption(
                                        value = cat,
                                        label = cat.labelAr,
                                        count = groupedTasks[cat]?.size ?: 0,
                                        subtitle = cat.subtitleAr
                                    )
                                }
                            }
                            val formTaskOptions = remember(newTplCategory, groupedTasks) {
                                groupedTasks[newTplCategory].orEmpty().map { t ->
                                    EduDropdownOption(
                                        value = t,
                                        label = t.labelAr,
                                        subtitle = t.id
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EduOrderedFilterDropdown(
                                    label = "المرحلة / التصنيف",
                                    options = formCategoryOptions,
                                    selectedValue = newTplCategory,
                                    onSelect = { cat ->
                                        newTplCategory = cat
                                        val firstTask = groupedTasks[cat]?.firstOrNull()
                                        if (firstTask != null && newTplTask.category != cat) {
                                            newTplTask = firstTask
                                            if (firstTask.isContractLocked) {
                                                newTplSchema = ""
                                                newTplMapping = ""
                                            }
                                        }
                                    },
                                    icon = Icons.Rounded.Category,
                                    modifier = Modifier.weight(1f),
                                    testTag = "template_task_category_dropdown"
                                )
                                EduOrderedFilterDropdown(
                                    label = "المهمة المستهدفة",
                                    options = formTaskOptions,
                                    selectedValue = newTplTask,
                                    onSelect = { t ->
                                        newTplTask = t
                                        if (t.isContractLocked) {
                                            newTplSchema = ""
                                            newTplMapping = ""
                                        }
                                    },
                                    icon = Icons.Rounded.Description,
                                    modifier = Modifier.weight(1f),
                                    testTag = "template_task_dropdown"
                                )
                            }
                            OutlinedTextField(
                                value = newTplTitle,
                                onValueChange = { newTplTitle = it },
                                label = { Text("عنوان القالب") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_template_title_input")
                            )
                            OutlinedTextField(
                                value = newTplInstructions,
                                onValueChange = { newTplInstructions = it },
                                placeholder = { Text("اكتب نص التوجيه المخصص...") },
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_template_instructions_input")
                            )
                            if (newTplTask.isContractLocked) {
                                Text(
                                    text = "مخطط هذه المهمة مقفل ومُدار تلقائياً من عقد النظام المعتمد لضمان دقة البنية.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primary
                                )
                            } else {
                                OutlinedTextField(
                                    value = newTplSchema,
                                    onValueChange = { newTplSchema = it },
                                    label = { Text("مخطط الاستجابة (JSON Schema)") },
                                    minLines = 3,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("new_template_response_schema_input")
                                )
                                OutlinedTextField(
                                    value = newTplMapping,
                                    onValueChange = { newTplMapping = it },
                                    label = { Text("خريطة توافق الحقول (اختيارية)") },
                                    minLines = 2,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("new_template_response_mapping_input")
                                )
                                templateValidationError?.let { error ->
                                    Text(error, style = MaterialTheme.typography.bodySmall, color = colors.error)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    if (newTplTitle.isNotBlank() && newTplInstructions.isNotBlank()) {
                                        val schemaValid = newTplSchema.isBlank() || runCatching { Json.parseToJsonElement(newTplSchema).jsonObject }.isSuccess
                                        val mappingValid = newTplMapping.isBlank() || runCatching { Json.parseToJsonElement(newTplMapping).jsonObject }.isSuccess
                                        if (!schemaValid || !mappingValid) {
                                            templateValidationError = "مخطط الاستجابة وخريطة الحقول يجب أن يكونا JSON object صالحين."
                                        } else {
                                            templateValidationError = null
                                            onSavePromptTemplate(newTplTitle, newTplTask, newTplInstructions, newTplSchema, newTplMapping, editingTemplateId)
                                            newTplTitle = ""
                                            newTplInstructions = ""
                                            newTplSchema = ""
                                            newTplMapping = ""
                                            editingTemplateId = null
                                        }
                                    }
                                },
                                enabled = newTplTitle.isNotBlank() && newTplInstructions.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("save_prompt_template_button")
                            ) {
                                Text(if (editingTemplateId == null) "إضافة قالب جديد" else "حفظ تعديلات القالب", fontWeight = FontWeight.Bold)
                            }
                            if (editingTemplateId != null) {
                                TextButton(onClick = {
                                    editingTemplateId = null
                                    newTplTitle = ""
                                    newTplInstructions = ""
                                    newTplSchema = ""
                                    newTplMapping = ""
                                }) { Text("إلغاء التعديل") }
                            }

                            val tplFilterOptions = remember(promptTemplates) {
                                buildList {
                                    add(
                                        EduDropdownOption(
                                            value = "ALL",
                                            label = "كل قوالب الأوامر",
                                            count = promptTemplates.size
                                        )
                                    )
                                    TaskCategory.entries.sortedBy { it.sortOrder }.forEach { cat ->
                                        val count = promptTemplates.count { it.task.category == cat }
                                        if (count > 0) {
                                            add(
                                                EduDropdownOption(
                                                    value = cat.id,
                                                    label = cat.labelAr,
                                                    count = count,
                                                    subtitle = cat.subtitleAr
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            if (promptTemplates.isNotEmpty()) {
                                EduOrderedFilterDropdown(
                                    label = "تصفية القوالب حسب المرحلة",
                                    options = tplFilterOptions,
                                    selectedValue = templateCategoryFilter,
                                    onSelect = { templateCategoryFilter = it },
                                    icon = Icons.Rounded.FilterList,
                                    activeHighlight = templateCategoryFilter != "ALL",
                                    testTag = "settings_template_filter_dropdown"
                                )
                            }
                            val groupedTemplates = remember(promptTemplates, templateCategoryFilter) {
                                promptTemplates
                                    .filter { templateCategoryFilter == "ALL" || it.task.category.id == templateCategoryFilter }
                                    .groupBy { it.task.category }
                                    .entries
                                    .sortedBy { it.key.sortOrder }
                            }
                            groupedTemplates.forEach { (category, templatesInCat) ->
                                EduSectionHeader(
                                    title = category.labelAr,
                                    subtitle = category.subtitleAr,
                                    icon = category.icon(),
                                    trailing = {
                                        com.example.ui.components.EduStatusBadge(label = "${templatesInCat.size}")
                                    }
                                )
                                templatesInCat.forEach { tpl ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tpl.title} • ${tpl.task.labelAr}", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                            Text(tpl.instructions, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2)
                                            if (tpl.responseSchemaJson.isNotBlank()) {
                                                Text("مخطط محفوظ • ${tpl.responseFormat}", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                                            }
                                        }
                                        TextButton(onClick = {
                                            editingTemplateId = tpl.id
                                            newTplTitle = tpl.title
                                            newTplCategory = tpl.task.category
                                            newTplTask = tpl.task
                                            newTplInstructions = tpl.instructions
                                            newTplSchema = if (tpl.task.isContractLocked) "" else tpl.responseSchemaJson
                                            newTplMapping = if (tpl.task.isContractLocked) "" else tpl.responseMappingJson
                                        }) { Text("تعديل") }
                                        TextButton(onClick = { onUseTemplateInStudio(tpl) }) { Text("تطبيق") }
                                        if (!tpl.isBuiltIn) {
                                            IconButton(
                                                onClick = { onDeletePromptTemplate(tpl.id) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف القالب", tint = colors.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            } // End PROMPT_TEMPLATES

            if (activeSubScreen == SettingsSubScreen.RECENT_RUNS) {
            item(key = "recent_runs_section") {
                AiSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recent_runs_section")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { runsExpanded = !runsExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.settings_recent_runs_heading)} (${recentRuns.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (runsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (runsExpanded) "طي سجل المحاولات" else "توسيع سجل المحاولات",
                            tint = colors.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = runsExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (recentRuns.isEmpty()) {
                                Text(
                                    text = "لا توجد محاولات توليد مسجلة بعد. تُحفظ محاولات التوليد وتاريخ الاستخدام محلياً هنا تلقائياً في الوضع التجريبي والسحابي.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                TextButton(
                                    onClick = onClearRecentRuns,
                                    modifier = Modifier.testTag("clear_recent_runs_button")
                                ) {
                                    Text("مسح السجل", color = colors.error)
                                }
                                recentRuns.take(8).forEach { run ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            val runOk = run.status == "SUCCESS"
                                            Text(
                                                text = "${run.providerLabel} • ${if (runOk) "تم بنجاح" else "تعذر الإتمام"}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (runOk) colors.primary else colors.error
                                            )
                                            Text(
                                                text = run.task.labelAr +
                                                    (run.errorSummary?.let { " • $it" } ?: ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            } // End RECENT_RUNS

            if (activeSubScreen == SettingsSubScreen.HUB || activeSubScreen == SettingsSubScreen.AI_PROVIDERS) {
            item(key = "security_note") {
                AiSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = EduSecurityBg,
                    borderColor = EduSecurityText.copy(alpha = 0.2f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EduSecurityText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_security_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = EduSecurityText
                        )
                    }
                }
            }
            }
        }
        }
    }
}

@Composable
private fun SettingsGroupContainer(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsGroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.primaryContainer,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HeroPill(text: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EduWhite.copy(alpha = 0.18f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = EduWhite,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
