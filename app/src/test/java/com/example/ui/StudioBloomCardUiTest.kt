package com.example.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.local.LearningObjectiveEntity
import com.example.ui.components.StudioApprovedObjectivesBloomCard
import com.example.ui.theme.EduMiniTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudioBloomCardUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun studioApprovedObjectivesBloomCardDisplaysSummaryCountsAndHandlesClick() {
        var manageClicks = 0
        val objectives = listOf(
            LearningObjectiveEntity(
                id = "obj-1",
                workspaceId = "ws-1",
                bookKey = "book-1",
                unitKey = "u1",
                lessonKey = "l1",
                objectiveKey = "o1",
                title = "يتذكر الطالب مفهوم الكسر",
                description = "",
                performanceIndicator = "",
                cognitiveLevel = "remember",
                sourceEvidence = "ص 10",
                reviewStatus = "APPROVED",
                createdAt = "2026-12-20T12:00:00Z"
            ),
            LearningObjectiveEntity(
                id = "obj-2",
                workspaceId = "ws-1",
                bookKey = "book-1",
                unitKey = "u1",
                lessonKey = "l1",
                objectiveKey = "o2",
                title = "يحلل الطالب مقارنة الكسور",
                description = "",
                performanceIndicator = "",
                cognitiveLevel = "analyze",
                sourceEvidence = "ص 12",
                reviewStatus = "APPROVED",
                createdAt = "2026-12-20T12:00:00Z"
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduMiniTheme {
                    StudioApprovedObjectivesBloomCard(
                        objectives = objectives,
                        onManageObjectives = { manageClicks++ }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("studio_approved_objectives_bloom_card").assertIsDisplayed()
        composeRule.onNodeWithText("2 أهداف مرتبطة بهذا الدرس").assertIsDisplayed()
        composeRule.onNodeWithText("تذكّر: 1").assertIsDisplayed()
        composeRule.onNodeWithText("تحليل: 1").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_open_objectives_button").performClick()
        assertEquals(1, manageClicks)
    }
}
