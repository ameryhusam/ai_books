package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiModelCatalogDefaults
import com.example.data.ai.AiModelDefinition
import com.example.model.ProviderConfig
import com.example.model.ProviderType
import com.example.ui.components.AiSettingsUiMapper
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProviders(): List<ProviderConfig> = listOf(
        ProviderConfig(
            id = "key-g1",
            provider = ProviderType.GEMINI,
            label = "GEMINI_API_KEY_1",
            model = "",
            baseUrl = "",
            apiKey = "AIzaSyExampleSecretKey1234",
            enabled = true,
            createdAt = 1L,
            priority = 0,
            runtimeStatus = "ACTIVE"
        ),
        ProviderConfig(
            id = "key-g2",
            provider = ProviderType.GEMINI,
            label = "GEMINI_API_KEY_2",
            model = "",
            baseUrl = "",
            apiKey = "AIzaSyBackupSecretKey5678",
            enabled = true,
            createdAt = 2L,
            priority = 1,
            runtimeStatus = "RATE_LIMITED"
        ),
        ProviderConfig(
            id = "key-o1",
            provider = ProviderType.OPENAI_COMPATIBLE,
            label = "OPENAI_API_KEY_1",
            model = "",
            baseUrl = "https://api.openai.com/v1",
            apiKey = "sk-proj-example-secret-9999",
            enabled = true,
            createdAt = 3L,
            priority = 0,
            runtimeStatus = "ACTIVE"
        )
    )

    private fun sampleCatalog(): List<AiModelDefinition> = AiModelCatalogDefaults.entries + listOf(
        AiModelDefinition(
            modelId = "gemini-retired-old",
            displayName = "Gemini Old Retired",
            provider = ProviderType.GEMINI,
            lifecycleStatus = AiModelDefinition.STATUS_DEPRECATED,
            isDefault = false,
            isEnabled = false,
            supportsGenerateContent = true
        ),
        AiModelDefinition(
            modelId = "gpt-4.1-mini",
            displayName = "GPT-4.1 Mini",
            provider = ProviderType.OPENAI_COMPATIBLE,
            lifecycleStatus = AiModelDefinition.STATUS_AVAILABLE,
            isDefault = true,
            isEnabled = true,
            supportsGenerateContent = true
        )
    )

    private fun scrollSettingsToTag(tag: String) {
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performScrollTo()
    }

    private fun scrollSettingsToDescendantTag(tag: String) {
        composeRule.onNodeWithTag("settings_lazy_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag(tag)))
        composeRule.onNodeWithTag(tag).performScrollTo()
    }

    private fun openSettingsGroup(groupTag: String) {
        scrollSettingsToTag(groupTag)
        composeRule.onNodeWithTag(groupTag).performClick()
        composeRule.waitForIdle()
    }

    private fun returnToSettingsHub() {
        composeRule.onNodeWithTag("settings_subscreen_back_button").performClick()
        composeRule.waitForIdle()
    }

    private fun scrollCatalogToTag(tag: String) {
        composeRule.onNodeWithTag("catalog_lazy_list")
            .performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performScrollTo()
    }

    @Test
    fun mapperComputesDeterministicFallbackOrderMasksKeysAndValidatesModelInput() {
        val catalog = sampleCatalog()
        val geminiFallbacks = AiSettingsUiMapper.fallbackChainFor(catalog, ProviderType.GEMINI)
        assertEquals(
            listOf("gemini-3.6-flash", "gemini-3.7-flash", "gemini-3.8-flash"),
            geminiFallbacks.map { it.modelId }
        )
        assertTrue(AiSettingsUiMapper.fallbackChainFor(catalog, ProviderType.OPENAI_COMPATIBLE).isEmpty())
        assertEquals(1, AiSettingsUiMapper.priorityRankFor(catalog.first { it.modelId == "gemini-3.5-flash" }, catalog))
        assertEquals(2, AiSettingsUiMapper.priorityRankFor(catalog.first { it.modelId == "gemini-3.6-flash" }, catalog))
        assertNull(AiSettingsUiMapper.priorityRankFor(catalog.first { it.modelId == "gemini-retired-old" }, catalog))

        assertEquals("••••••••••••1234", AiSettingsUiMapper.maskApiKey("AIzaSyExampleSecretKey1234"))
        assertEquals("••••••••", AiSettingsUiMapper.maskApiKey("short"))

        assertNull(AiSettingsUiMapper.validateModelInput("gemini-new-1", "Gemini New", catalog, null))
        assertTrue(AiSettingsUiMapper.validateModelInput("gemini-3.5-flash", "Dup", catalog, null) != null)
        assertTrue(AiSettingsUiMapper.validateModelInput("invalid id!", "Bad", catalog, null) != null)
    }

    @Test
    fun settingsHubDisplaysProviderSelectionCatalogSummaryAndApiKeysWithoutLosingOtherProviderKeys() {
        var selectedProvider by mutableStateOf(ProviderType.GEMINI)
        var providers by mutableStateOf(sampleProviders())
        var form by mutableStateOf(ProviderFormState())

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SettingsScreen(
                        form = form,
                        providers = providers,
                        selectedProvider = selectedProvider,
                        modelCatalog = sampleCatalog(),
                        canManageAiModels = true,
                        onSelectDefaultProvider = { selectedProvider = it },
                        recentRuns = emptyList(),
                        onBackToLibrary = {},
                        onSelectProviderType = { form = form.copy(provider = it) },
                        onBaseUrlChange = { form = form.copy(baseUrl = it) },
                        onApiKeyChange = { form = form.copy(apiKey = it) },
                        onAddOrUpdateProvider = {
                            providers = providers + ProviderConfig(
                                id = "key-g3",
                                provider = form.provider,
                                label = "GEMINI_API_KEY_3",
                                model = "",
                                baseUrl = form.baseUrl,
                                apiKey = form.apiKey,
                                enabled = true,
                                createdAt = 4L,
                                priority = 2
                            )
                            form = ProviderFormState()
                        },
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        openSettingsGroup("settings_group_ai_providers")
        scrollSettingsToDescendantTag("default_provider_gemini")
        composeRule.onNodeWithTag("default_provider_gemini").assertIsDisplayed()
        composeRule.onNodeWithTag("default_provider_openai-compatible").assertIsDisplayed()

        // Switch default provider to OpenAI and ensure Gemini & OpenAI keys remain intact
        composeRule.onNodeWithTag("default_provider_openai-compatible").performClick()
        composeRule.waitForIdle()
        assertEquals(ProviderType.OPENAI_COMPATIBLE, selectedProvider)

        scrollSettingsToTag("ai_model_catalog_summary_card")
        composeRule.onNodeWithTag("ai_model_catalog_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("قائمة نماذج الذكاء الاصطناعي", substring = true).assertIsDisplayed()

        // API keys are separated and masked by default, with reveal toggle
        scrollSettingsToTag("api_key_card_GEMINI_API_KEY_1")
        composeRule.onNodeWithTag("api_key_card_GEMINI_API_KEY_1").assertIsDisplayed()
        composeRule.onNodeWithTag("api_key_value_key-g1").assertTextContains("••••••••••••1234")
        composeRule.onNodeWithTag("toggle_reveal_key_key-g1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("api_key_value_key-g1").assertTextContains("AIzaSyExampleSecretKey1234")

        scrollSettingsToTag("api_key_card_GEMINI_API_KEY_2")
        composeRule.onNodeWithTag("api_key_card_GEMINI_API_KEY_2").assertIsDisplayed()
        scrollSettingsToTag("api_key_card_OPENAI_API_KEY_1")
        composeRule.onNodeWithTag("api_key_card_OPENAI_API_KEY_1").assertIsDisplayed()

        // Add a new API key without losing existing keys
        scrollSettingsToDescendantTag("open_add_api_key_button")
        composeRule.onNodeWithTag("open_add_api_key_button").performClick()
        composeRule.waitForIdle()
        scrollSettingsToDescendantTag("provider_apikey_input")
        composeRule.onNodeWithTag("provider_apikey_input").performTextInput("AIzaSyThirdKey9876")
        composeRule.onNodeWithTag("add_provider_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(4, providers.size)
        assertTrue(providers.any { it.label == "GEMINI_API_KEY_3" })
    }

    @Test
    fun catalogSubScreenShowsDefaultSelectorFallbackChainAndInvokesSetDefaultCallback() {
        var catalog by mutableStateOf(sampleCatalog())
        var defaultChangedTo: Pair<ProviderType, String>? = null

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SettingsScreen(
                        form = ProviderFormState(),
                        providers = sampleProviders(),
                        selectedProvider = ProviderType.GEMINI,
                        modelCatalog = catalog,
                        canManageAiModels = true,
                        onSetDefaultAiModel = { provider, modelId ->
                            defaultChangedTo = provider to modelId
                            catalog = catalog.map {
                                if (it.provider == provider) it.copy(isDefault = it.modelId == modelId) else it
                            }
                        },
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        onBackToLibrary = {},
                        onSelectProviderType = {},
                        onBaseUrlChange = {},
                        onApiKeyChange = {},
                        onAddOrUpdateProvider = {},
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        openSettingsGroup("settings_group_ai_catalog")

        composeRule.onNodeWithTag("ai_model_catalog_screen").assertIsDisplayed()
        scrollCatalogToTag("default_model_selector_card")
        composeRule.onNodeWithTag("default_model_selector_card").assertIsDisplayed()
        scrollCatalogToTag("fallback_models_section")
        composeRule.onNodeWithTag("fallback_models_section").assertIsDisplayed()
        scrollCatalogToTag("catalog_model_card_gemini-3.5-flash")
        composeRule.onNodeWithTag("catalog_model_card_gemini-3.5-flash").assertIsDisplayed()
        scrollCatalogToTag("catalog_model_card_gemini-3.6-flash")
        composeRule.onNodeWithTag("catalog_model_card_gemini-3.6-flash").assertIsDisplayed()

        // Deprecated retired model toggle must stay disabled (cannot auto-enable DEPRECATED models)
        scrollCatalogToTag("catalog_model_card_gemini-retired-old")
        composeRule.onNodeWithTag("model_enable_switch_gemini-retired-old").assertIsNotEnabled()

        // Change default model via ExposedDropdownMenu
        scrollCatalogToTag("default_model_selector_card")
        composeRule.onNodeWithTag("default_model_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("default_model_option_gemini-3.6-flash").performClick()
        composeRule.waitForIdle()

        assertEquals(ProviderType.GEMINI to "gemini-3.6-flash", defaultChangedTo)

        // Open details bottom sheet on a model card
        scrollCatalogToTag("catalog_model_card_gemini-3.5-flash")
        composeRule.onNodeWithTag("model_details_button_gemini-3.5-flash").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("الترتيب في التوجيه الحالي", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsRendersCleanlyInCompactWidthRtlAndShowsEmptyHistoryCard() {
        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.width(320.dp)) {
                        SettingsScreen(
                            form = ProviderFormState(),
                            providers = sampleProviders(),
                            selectedProvider = ProviderType.GEMINI,
                            modelCatalog = emptyList(),
                            canManageAiModels = false,
                            onSelectDefaultProvider = {},
                            recentRuns = emptyList(),
                            onBackToLibrary = {},
                            onSelectProviderType = {},
                            onBaseUrlChange = {},
                            onApiKeyChange = {},
                            onAddOrUpdateProvider = {},
                            onToggleProvider = {},
                            onMoveProvider = { _, _ -> },
                            onDeleteProvider = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        openSettingsGroup("settings_group_ai_providers")
        scrollSettingsToDescendantTag("default_provider_gemini")
        composeRule.onNodeWithTag("default_provider_gemini").assertIsDisplayed()
        scrollSettingsToDescendantTag("ai_catalog_empty_summary")
        composeRule.onNodeWithTag("ai_catalog_empty_summary").assertIsDisplayed()
        scrollSettingsToDescendantTag("open_ai_model_catalog_button")
        composeRule.onNodeWithTag("open_ai_model_catalog_button").assertIsDisplayed()
        returnToSettingsHub()
        openSettingsGroup("settings_group_recent_runs")
        scrollSettingsToTag("recent_runs_section")
        composeRule.onNodeWithTag("recent_runs_section").assertIsDisplayed()
    }

    @Test
    fun lessonPassPercentCardUpdatesPresetsSteppersResetsAndRespectsReadOnlyRole() {
        var passPercent by mutableIntStateOf(90)
        var canManage by mutableStateOf(true)

        composeRule.setContent {
            EduMiniTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SettingsScreen(
                        form = ProviderFormState(),
                        providers = sampleProviders(),
                        selectedProvider = ProviderType.GEMINI,
                        modelCatalog = emptyList(),
                        canManageAiModels = canManage,
                        lessonQuizPassPercent = passPercent,
                        canManageLearningSettings = canManage,
                        onUpdateLessonQuizPassPercent = { passPercent = it },
                        onSelectDefaultProvider = {},
                        recentRuns = emptyList(),
                        onBackToLibrary = {},
                        onSelectProviderType = {},
                        onBaseUrlChange = {},
                        onApiKeyChange = {},
                        onAddOrUpdateProvider = {},
                        onToggleProvider = {},
                        onMoveProvider = { _, _ -> },
                        onDeleteProvider = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        openSettingsGroup("settings_group_learning")
        scrollSettingsToTag("lesson_pass_percent_card")
        composeRule.onNodeWithTag("lesson_pass_percent_value").assertTextContains("90%")

        composeRule.onNodeWithTag("pass_percent_preset_70").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(70, passPercent)
        composeRule.onNodeWithTag("lesson_pass_percent_value").assertTextContains("70%")

        composeRule.onNodeWithTag("pass_percent_increase_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(75, passPercent)
        composeRule.onNodeWithTag("lesson_pass_percent_value").assertTextContains("75%")

        composeRule.onNodeWithTag("pass_percent_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(90, passPercent)

        // Read-only for non-admin learners/parents
        canManage = false
        composeRule.waitForIdle()
        scrollSettingsToDescendantTag("lesson_pass_percent_readonly_badge")
        composeRule.onNodeWithTag("lesson_pass_percent_readonly_badge").assertIsDisplayed()
        composeRule.onAllNodesWithTag("pass_percent_preset_70").assertCountEquals(0)
    }
}
