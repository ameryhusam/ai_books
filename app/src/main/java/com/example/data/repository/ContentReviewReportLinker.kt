package com.example.data.repository

import com.example.model.TaskType
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Adds app-owned provenance to an AI review report after provider output validation.
 * The model must not be trusted to invent or echo database identifiers.
 */
object ContentReviewReportLinker {
    fun attachTarget(
        reportJson: String,
        reviewedTask: TaskType,
        reviewedDraftId: String?,
        reviewedDraftVersion: Int?,
        reviewedContent: String
    ): String {
        val report = Json.parseToJsonElement(reportJson) as? JsonObject
            ?: throw IllegalArgumentException("تقرير المراجعة يجب أن يكون كائن JSON.")
        require(report["artifactType"]?.jsonPrimitive?.content == "EDUMIN_CONTENT_REVIEW") {
            "نوع مخرج المراجعة غير صالح."
        }
        require(report["schemaVersion"]?.jsonPrimitive?.content == "1") {
            "إصدار مخطط تقرير المراجعة غير مدعوم."
        }
        require(report["reviewedTask"]?.jsonPrimitive?.content == reviewedTask.id) {
            "نوع المحتوى في تقرير المراجعة لا يطابق العنصر الذي تمت مراجعته."
        }
        val target = buildJsonObject {
            put("taskId", reviewedTask.id)
            put("draftId", reviewedDraftId?.takeIf { it.isNotBlank() }.orEmpty())
            put("draftVersion", reviewedDraftVersion?.let(::kotlinx.serialization.json.JsonPrimitive) ?: JsonNull)
            put("contentSha256", contentSha256(reviewedContent))
        }
        return JsonObject(report + ("reviewedArtifact" to target)).toString()
    }

    fun contentSha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
