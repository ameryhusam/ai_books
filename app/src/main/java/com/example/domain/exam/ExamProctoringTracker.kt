package com.example.domain.exam

enum class ExamProctoringStatus(val id: String, val labelAr: String) {
    UNPROCTORED("UNPROCTORED", "غير مراقب"),
    CLEAN("CLEAN", "مراقبة مكتملة • سليم"),
    WARNING("WARNING", "تنبيه تركيز"),
    FLAGGED("FLAGGED", "مخالفات مراقبة");

    companion object {
        fun fromId(id: String): ExamProctoringStatus =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: UNPROCTORED
    }
}

data class ExamProctoringReport(
    val proctored: Boolean,
    val focusLossCount: Int,
    val status: ExamProctoringStatus,
    val notes: String
)

/**
 * Tracks focus/app-switch events during a proctored exam session and computes integrity classification.
 */
object ExamProctoringTracker {

    fun evaluate(
        proctored: Boolean,
        focusLossCount: Int,
        timedOut: Boolean = false
    ): ExamProctoringReport {
        if (!proctored) {
            return ExamProctoringReport(
                proctored = false,
                focusLossCount = 0,
                status = ExamProctoringStatus.UNPROCTORED,
                notes = if (timedOut) "انتهى وقت التقييم" else ""
            )
        }
        val cleanCount = focusLossCount.coerceAtLeast(0)
        val status = when {
            cleanCount == 0 -> ExamProctoringStatus.CLEAN
            cleanCount <= 2 -> ExamProctoringStatus.WARNING
            else -> ExamProctoringStatus.FLAGGED
        }
        val notes = buildList {
            if (cleanCount == 0) {
                add("لم يُسجَّل أي خروج من شاشة الامتحان")
            } else {
                add("تم رصد الخروج من شاشة الامتحان $cleanCount مرة")
            }
            if (timedOut) {
                add("تم التسليم التلقائي عند انتهاء الوقت")
            }
        }.joinToString(" • ")

        return ExamProctoringReport(
            proctored = true,
            focusLossCount = cleanCount,
            status = status,
            notes = notes
        )
    }
}
