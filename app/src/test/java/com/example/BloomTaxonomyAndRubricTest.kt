package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.ai.BookIndexPromptRegistry
import com.example.data.ai.LearningMapContextBuilder
import com.example.data.ai.QuestionResponseContract
import com.example.data.local.LearningObjectiveEntity
import com.example.data.repository.LearningMapParser
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.QuestionGradingEngine
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.BloomLevel
import com.example.model.LessonRef
import com.example.model.ObjectivePriority
import com.example.model.QuestionDifficulty
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.RubricCriterion
import com.example.model.TaskType
import com.example.ui.components.BloomAlignmentAnalyzer
import com.example.ui.components.BloomDistributionCard
import com.example.ui.components.BloomLevelBadge
import com.example.ui.theme.EduMiniTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BloomTaxonomyAndRubricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleLesson = LessonRef(
        grade = "G07",
        rootPath = "ws-bloom",
        bookKey = "SCI",
        bookTitle = "العلوم",
        subjectKey = "SCIENCE",
        unitKey = "u1",
        unitTitle = "الوحدة الأولى",
        lessonKey = "l1",
        title = "الخلية"
    )

    @Test
    fun bloomLevelAndPriorityNormalizeLegacyAndCanonicalValues() {
        assertEquals("remember", BloomLevel.normalize("knowledge"))
        assertEquals("remember", BloomLevel.normalize("تذكر"))
        assertEquals("understand", BloomLevel.normalize("Comprehension"))
        assertEquals("apply", BloomLevel.normalize("فهم وتطبيق"))
        assertEquals("analyze", BloomLevel.normalize("تحليل"))
        assertEquals("evaluate", BloomLevel.normalize("تقويم"))
        assertEquals("create", BloomLevel.normalize("ابتكار"))
        assertEquals("", BloomLevel.normalize("unknown_level"))

        assertEquals("CORE", ObjectivePriority.normalize("HIGH"))
        assertEquals("CORE", ObjectivePriority.normalize("MEDIUM"))
        assertEquals("ENRICHMENT", ObjectivePriority.normalize("LOW"))
        assertEquals("ENRICHMENT", ObjectivePriority.normalize("enrichment"))

        assertEquals("تحليل", CurriculumDisplayFormatter.cognitiveLevelLabel("analyze"))
        assertEquals("أساسي", CurriculumDisplayFormatter.objectivePriorityLabel("MEDIUM"))
        assertEquals("إثرائي", CurriculumDisplayFormatter.objectivePriorityLabel("LOW"))
    }

    @Test
    fun learningMapParserNormalizesValidBloomAndRejectsInvalidLevel() {
        val validJson = """
            {
              "objectives": [
                {
                  "key": "obj_1",
                  "title": "يقارن بين الخلية النباتية والحيوانية",
                  "description": "",
                  "performanceIndicator": "يذكر فرقين صحيحين",
                  "cognitiveLevel": "تحليل",
                  "sourceEvidence": "ص 10",
                  "priority": "CORE"
                }
              ]
            }
        """.trimIndent()
        val parsed = LearningMapParser.parseObjectives(validJson)
        assertEquals("analyze", parsed.single().cognitiveLevel)
        assertEquals("CORE", parsed.single().priority)

        val invalidJson = validJson.replace("تحليل", "level_x")
        val failed = runCatching { LearningMapParser.parseObjectives(invalidJson) }
        assertTrue(failed.isFailure)
    }

    @Test
    fun learningMapContextBuilderFormatsApprovedRoomObjectives() {
        val obj = LearningObjectiveEntity(
            id = "o1",
            workspaceId = "ws-bloom",
            bookKey = "SCI",
            unitKey = "u1",
            lessonKey = "l1",
            objectiveKey = "obj_compare",
            title = "يميز أجزاء الخلية",
            description = "",
            performanceIndicator = "يحدد 3 أجزاء",
            cognitiveLevel = "analyze",
            sourceEvidence = "ص 12",
            priority = "CORE",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-01T00:00:00Z"
        )
        val formatted = LearningMapContextBuilder.formatApprovedObjectives(listOf(obj))
        assertTrue(formatted.contains("obj_compare"))
        assertTrue(formatted.contains("analyze (تحليل)"))
        assertTrue(formatted.contains("CORE"))
    }

    @Test
    fun promptBlueprintsAndQuestionContractExposeCanonicalBloomEnum() {
        val objectivesSchema = BookIndexPromptRegistry.blueprintFor(TaskType.OBJECTIVES).schemaSnippet
        val activitiesSchema = BookIndexPromptRegistry.blueprintFor(TaskType.EDUCATIONAL_ACTIVITIES).schemaSnippet
        assertTrue(objectivesSchema.contains("\"analyze\""))
        assertTrue(activitiesSchema.contains("\"cognitiveLevel\""))
        assertTrue(activitiesSchema.contains("\"objectiveKeys\""))

        val qSchema = Json.parseToJsonElement(
            QuestionResponseContract.schemaFor(listOf("mcq"), "medium")
        ).jsonObject
        val itemsObj = qSchema["properties"]!!.jsonObject["questions"]!!.jsonObject["items"]!!.jsonObject
        val bloomEnum = itemsObj["properties"]!!.jsonObject["cognitiveLevel"]!!.jsonObject["enum"]!!.jsonArray
            .map { it.jsonPrimitive.content }
        assertEquals(BloomLevel.canonicalIds, bloomEnum)
        val required = itemsObj["required"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertFalse("cognitiveLevel must remain optional for backward compatibility", "cognitiveLevel" in required)
    }

    @Test
    fun questionBankEngineAcceptsOptionalBloomAndRejectsUnknownValue() {
        val validWithBloom = """
            {"questions":[{"type":"mcq","prompt":"ما وظيفة الميتوكوندريا؟","options":["إنتاج الطاقة","التخزين"],"correctAnswer":"إنتاج الطاقة","difficulty":"medium","cognitiveLevel":"understand","conceptTag":"الخلية","rationale":"مصدر الطاقة","sourcePages":"12"}]}
        """.trimIndent()
        val parsed = QuestionBankEngine.parseGeneratedQuestions(
            rawText = validWithBloom,
            workspaceId = "ws-bloom",
            lesson = sampleLesson,
            expectedCount = 1,
            selectedTypeIds = listOf("mcq"),
            expectedDifficultyId = "medium"
        )
        assertEquals("understand", parsed.single().cognitiveLevel)

        val validWithoutBloom = """
            {"questions":[{"type":"mcq","prompt":"ما وحدة بناء الكائن الحي؟","options":["الخلية","الحجر"],"correctAnswer":"الخلية","difficulty":"easy","conceptTag":"الخلية","rationale":"تعريف","sourcePages":"10"}]}
        """.trimIndent()
        val legacyParsed = QuestionBankEngine.parseGeneratedQuestions(
            rawText = validWithoutBloom,
            workspaceId = "ws-bloom",
            lesson = sampleLesson,
            expectedCount = 1,
            selectedTypeIds = listOf("mcq"),
            expectedDifficultyId = "easy"
        )
        assertEquals("", legacyParsed.single().cognitiveLevel)

        val invalidBloom = validWithBloom.replace("understand", "super_thinking")
        assertTrue(
            runCatching {
                QuestionBankEngine.parseGeneratedQuestions(
                    rawText = invalidBloom,
                    workspaceId = "ws-bloom",
                    lesson = sampleLesson,
                    expectedCount = 1,
                    selectedTypeIds = listOf("mcq"),
                    expectedDifficultyId = "medium"
                )
            }.isFailure
        )
    }

    @Test
    fun resolveRubricUsesCustomJsonScalesWeightsAndFallsBackSafely() {
        val custom = listOf(
            RubricCriterion("c1", "الفهم", 2.0),
            RubricCriterion("c2", "التعليل", 2.0)
        )
        val resolved = QuestionGradingEngine.resolveRubric(
            rubricJson = Json.encodeToString(custom),
            type = QuestionType.FIND_ERROR,
            maxPoints = 1.0
        )
        assertEquals(2, resolved.size)
        assertEquals(0.5, resolved[0].maxPoints, 0.001)
        assertEquals(0.5, resolved[1].maxPoints, 0.001)

        val fallback = QuestionGradingEngine.resolveRubric("{broken", QuestionType.FIND_ERROR, 1.0)
        assertEquals(listOf("identify_error", "explain_reason", "provide_correction"), fallback.map { it.id })
    }

    @Test
    fun bloomAlignmentAnalyzerDetectsRecallSkewAndMissingHigherOrderObjectives() {
        val recallQuestions = (1..4).map { idx ->
            sampleQuestion("q$idx", "remember")
        }
        val skewSummary = BloomAlignmentAnalyzer.analyze(recallQuestions)
        assertEquals(100, skewSummary.rememberSharePercent)
        assertNotNull(skewSummary.alignmentHint)
        assertTrue(skewSummary.alignmentHint!!.contains("التذكّر"))

        val balanced = listOf(sampleQuestion("a1", "understand"), sampleQuestion("a2", "apply"))
        assertNull(BloomAlignmentAnalyzer.analyze(balanced).alignmentHint)

        val highObj = LearningObjectiveEntity(
            id = "o-eval",
            workspaceId = "ws-bloom",
            bookKey = "SCI",
            unitKey = "u1",
            lessonKey = "l1",
            objectiveKey = "eval_1",
            title = "يقيّم الحلول",
            description = "",
            performanceIndicator = "يبرر حكمه",
            cognitiveLevel = "evaluate",
            sourceEvidence = "ص 15",
            reviewStatus = "APPROVED",
            createdAt = "2026-12-01T00:00:00Z"
        )
        val missingHint = BloomAlignmentAnalyzer.analyze(balanced, listOf(highObj)).alignmentHint
        assertNotNull(missingHint)
        assertTrue(missingHint!!.contains("تقييم"))
    }

    @Test
    fun bloomBadgeAndDistributionCardRenderArabicLabelsAndFilterOnClick() {
        var selectedBloom = ""
        val questions = (1..4).map { sampleQuestion("rq$it", "remember") } +
            listOf(sampleQuestion("aq1", "analyze"))

        composeRule.setContent {
            EduMiniTheme {
                androidx.compose.foundation.layout.Column {
                    BloomLevelBadge(rawLevel = "analyze")
                    BloomDistributionCard(
                        questions = questions,
                        objectives = emptyList(),
                        selectedBloomId = selectedBloom,
                        onSelectBloom = { selectedBloom = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bloom_filter_chip_analyze").assertIsDisplayed()
        composeRule.onNodeWithTag("bloom_alignment_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("bloom_filter_chip_analyze").performClick()
        assertEquals("analyze", selectedBloom)
    }

    @Test
    fun learningObjectivesPromptAssetExampleMatchesParserAndCanonicalBloomIds() {
        val assetFile = java.io.File("src/main/assets/prompts/book_indexing/learning_objectives.prompt.md")
        assertTrue("Expected learning_objectives.prompt.md to exist", assetFile.exists())
        val content = assetFile.readText(Charsets.UTF_8)
        assertTrue(content.contains("remember"))
        assertTrue(content.contains("understand"))
        assertTrue(content.contains("apply"))
        assertTrue(content.contains("analyze"))
        assertTrue(content.contains("evaluate"))
        assertTrue(content.contains("create"))
        assertTrue(content.contains("\"cognitiveLevel\": \"understand\""))

        val jsonStart = content.indexOf('{')
        assertTrue(jsonStart >= 0)
        val exampleJson = content.substring(jsonStart).trim()
        val parsed = LearningMapParser.parseObjectives(exampleJson)
        assertEquals(1, parsed.size)
        assertEquals("understand", parsed.first().cognitiveLevel)
    }

    @Test
    fun questionBankJsonParserPreservesBloomCognitiveLevelAndRubricCriteria() {
        val lesson = LessonRef(
            workspaceId = "ws-bloom",
            grade = "G07",
            subjectKey = "SCI",
            bookKey = "SCI",
            bookTitle = "العلوم",
            unitKey = "u1",
            unitTitle = "الوحدة الأولى",
            lessonKey = "l1",
            title = "الخلية",
            pageRange = "10-12",
            rootPath = "/tmp/ws"
        )
        val rubric = listOf(
            RubricCriterion(id = "c1", title = "تحديد الخطأ", maxPoints = 2.0, description = "يذكر موضع الخطأ"),
            RubricCriterion(id = "c2", title = "التصحيح", maxPoints = 3.0, description = "يصحح العبارة")
        )
        val raw = """
            [
              {
                "type": "FIND_ERROR",
                "prompt": "حدد الخطأ في العبارة",
                "options": [],
                "correctAnswer": "الخطأ في...",
                "rationale": "التفسير",
                "difficulty": "MEDIUM",
                "cognitiveLevel": "تحليل",
                "rubricCriteria": ${Json.encodeToString(rubric)}
              },
              {
                "type": "SHORT_ANSWER",
                "prompt": "فسّر الظاهرة",
                "options": [],
                "correctAnswer": "لأن...",
                "rationale": "التفسير",
                "difficulty": "HARD",
                "cognitiveLevel": "evaluate",
                "rubricJson": ${Json.encodeToString(Json.encodeToString(rubric))}
              }
            ]
        """.trimIndent()

        val parsed = QuestionBankEngine.parseQuestionsFromText(
            rawText = raw,
            workspaceId = "ws-bloom",
            lesson = lesson
        )
        assertEquals(2, parsed.size)
        assertEquals("analyze", parsed[0].cognitiveLevel)
        assertEquals(2, parsed[0].rubricCriteria.size)
        assertEquals("evaluate", parsed[1].cognitiveLevel)
        assertEquals(2, parsed[1].rubricCriteria.size)
    }

    @Test
    fun exportLegacyWorkspaceZipPreservesBloomCognitiveLevelAndRubricJson() {
        val tempDir = kotlin.io.path.createTempDirectory("edu_mini_bloom_zip").toFile()
        try {
            val rubric = listOf(RubricCriterion(id = "r1", title = "وضوح التبرير", maxPoints = 2.0))
            val q = sampleQuestion("q-bloom-zip", "evaluate").copy(rubricCriteria = rubric)
            val ws = com.example.model.ImportedWorkspace(
                workspaceId = "ws-bloom",
                gradeKey = "G07",
                rootPath = tempDir.absolutePath,
                title = "اختبار التصدير",
                books = emptyList(),
                lessons = emptyList(),
                filesCount = 0,
                warnings = emptyList()
            )
            val baos = java.io.ByteArrayOutputStream()
            com.example.data.workspace.WorkspaceExporter.exportLegacyWorkspaceZip(
                outputStream = baos,
                workspace = ws,
                drafts = emptyList(),
                questions = listOf(q)
            )
            val entries = mutableMapOf<String, String>()
            java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(baos.toByteArray())).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
            }
            val qJson = entries["questions/SCI/u1/l1/ai_generated.json"]
            assertNotNull("Expected exported questions JSON in ZIP", qJson)
            val parsedObj = Json.parseToJsonElement(qJson!!).jsonObject
            val exportedQ = parsedObj["questions"]!!.jsonArray.first().jsonObject
            assertEquals("evaluate", exportedQ["cognitiveLevel"]!!.jsonPrimitive.content)
            assertTrue(exportedQ["rubricJson"]!!.jsonPrimitive.content.contains("وضوح التبرير"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun sampleQuestion(id: String, cognitiveLevel: String) = QuestionItem(
        id = id,
        workspaceId = "ws-bloom",
        gradeKey = "G07",
        bookKey = "SCI",
        unitKey = "u1",
        lessonKey = "l1",
        lessonTitle = "الخلية",
        type = QuestionType.MCQ,
        prompt = "سؤال $id",
        options = listOf("أ", "ب"),
        correctAnswer = "أ",
        rationale = "توضيح",
        difficulty = QuestionDifficulty.MEDIUM,
        reviewed = true,
        cognitiveLevel = cognitiveLevel
    )
}
