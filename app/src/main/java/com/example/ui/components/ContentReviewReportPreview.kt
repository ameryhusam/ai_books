package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.DraftRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ContentReviewFindingPreview(
    val id: String,
    val category: String,
    val severity: String,
    val location: String,
    val evidence: String,
    val rationale: String,
    val recommendation: String
)

data class ContentReviewDuplicatePreview(
    val candidateId: String,
    val comparedWith: String,
    val similarityBasis: String,
    val decisionRequired: String
)

data class ContentReviewReportPreviewModel(
    val reviewedTask: String,
    val verdict: String,
    val reviewedDraftId: String,
    val reviewedDraftVersion: Int,
    val reviewedContentHash: String,
    val findings: List<ContentReviewFindingPreview>,
    val strengths: List<String>,
    val duplicateCandidates: List<ContentReviewDuplicatePreview>,
    val coverage: List<String>,
    val questionAlignment: List<String>,
    val unresolvedQuestions: List<String>,
    val limitations: List<String>
)

object ContentReviewReportPreviewParser {
    fun parse(rawJson: String): ContentReviewReportPreviewModel? = runCatching {
        val root = Json.parseToJsonElement(rawJson).jsonObject
        require(root.string("artifactType") == "EDUMIN_CONTENT_REVIEW")
        require(root.string("schemaVersion") == "1")
        val target = root["reviewedArtifact"]?.jsonObject
        val findings = root.array("findings").map { element ->
            val item = element.jsonObject
            ContentReviewFindingPreview(
                id = item.string("id"),
                category = item.string("category"),
                severity = item.string("severity"),
                location = item.string("location"),
                evidence = item.string("evidence"),
                rationale = item.string("rationale"),
                recommendation = item.string("recommendation")
            )
        }
        val duplicates = root.array("duplicateCandidates").map { element ->
            val item = element.jsonObject
            ContentReviewDuplicatePreview(
                candidateId = item.string("candidateId"),
                comparedWith = item.string("comparedWith"),
                similarityBasis = item.string("similarityBasis"),
                decisionRequired = item.string("decisionRequired")
            )
        }
        ContentReviewReportPreviewModel(
            reviewedTask = root.string("reviewedTask"),
            verdict = root.string("verdict"),
            reviewedDraftId = target?.string("draftId").orEmpty(),
            reviewedDraftVersion = target?.get("draftVersion")?.jsonPrimitive?.intOrNull ?: 0,
            reviewedContentHash = target?.string("contentSha256").orEmpty(),
            findings = findings,
            strengths = root.stringArray("strengths"),
            duplicateCandidates = duplicates,
            coverage = root.array("coverage").map { it.jsonObject.let { item ->
                "${item.string("objectiveKey")} / ${item.string("conceptKey")}: ${item.string("status")} — ${item.string("evidence")}"
            } },
            questionAlignment = root.array("questionAlignment").map { it.jsonObject.let { item ->
                "${item.string("questionId")}: ${item.string("status")} — ${item.string("evidence")}"
            } },
            unresolvedQuestions = root.stringArray("unresolvedQuestions"),
            limitations = root.stringArray("limitations")
        )
    }.getOrNull()

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull.orEmpty()

    private fun JsonObject.array(key: String): JsonArray =
        this[key] as? JsonArray ?: JsonArray(emptyList())

    private fun JsonObject.stringArray(key: String): List<String> =
        array(key).mapNotNull { (it as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull }
}

@Composable
fun ContentReviewReportPreview(
    model: ContentReviewReportPreviewModel,
    reviewedDraft: DraftRecord?,
    onOpenReviewedDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("تقرير مراجعة المحتوى", style = MaterialTheme.typography.titleMedium)
            Text("النتيجة: ${verdictLabel(model.verdict)}", style = MaterialTheme.typography.titleSmall)
            Text("المهمة التي تمت مراجعتها: ${model.reviewedTask}", style = MaterialTheme.typography.bodySmall)
            if (model.reviewedDraftId.isNotBlank() && model.reviewedDraftVersion > 0) {
                Text("المسودة المرجعية: ${model.reviewedDraftId} • الإصدار ${model.reviewedDraftVersion}", style = MaterialTheme.typography.bodySmall)
                if (reviewedDraft != null) {
                    Button(onClick = onOpenReviewedDraft, modifier = Modifier.fillMaxWidth()) {
                        Text("فتح المسودة التي تمت مراجعتها")
                    }
                } else {
                    Text("المسودة المرجعية غير متاحة ضمن المسودات المحمّلة حالياً.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("تمت مراجعة نص غير مرتبط بمعرف مسودة محفوظة؛ بصمة النص محفوظة للتحقق.", style = MaterialTheme.typography.bodySmall)
            }
            if (model.reviewedContentHash.isNotBlank()) {
                Text("SHA-256: ${model.reviewedContentHash}", style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
            Section("الملاحظات", model.findings.map {
                "${it.severity} • ${it.category} • ${it.location}\nالدليل: ${it.evidence}\nالتفسير: ${it.rationale}\nالتوصية: ${it.recommendation}"
            })
            Section("مرشحو تشابه الأسئلة — قرار المعلم مطلوب", model.duplicateCandidates.map {
                "${it.candidateId} ↔ ${it.comparedWith}\nأساس التشابه: ${it.similarityBasis}\nالقرار المطلوب: ${it.decisionRequired}"
            })
            Section("تغطية الأهداف والمفاهيم", model.coverage)
            Section("مواءمة الأسئلة", model.questionAlignment)
            Section("نقاط القوة", model.strengths)
            Section("أسئلة غير محسومة", model.unresolvedQuestions)
            Section("حدود المراجعة", model.limitations)
            Text(
                "هذا التقرير استشاري فقط. لا يعتمد المحتوى ولا ينشره؛ قرار الاعتماد يبقى للمعلم المخوّل.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun Section(title: String, items: List<String>) {
    if (items.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            items.forEach { item ->
                Text("• $item", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun verdictLabel(verdict: String): String = when (verdict) {
    "BLOCKED" -> "يتطلب إيقاف الاعتماد"
    "NEEDS_TEACHER_REVIEW" -> "يحتاج مراجعة المعلم"
    "NO_BLOCKERS_FOUND" -> "لم تُرصد موانع ضمن الأدلة المتاحة"
    else -> verdict
}
