package com.example.data.ai

import com.example.model.TaskType

/**
 * Canonical task ordering for lesson authoring. Execution and persistence remain owned by
 * Generation Studio; this class defines stage order and prerequisite planning only.
 */
object LessonAuthoringOrchestrator {
    const val MASTER_CONTRACT_VERSION = "1"

    fun masterContext(task: TaskType): String = """
        عقد التأليف الموحد EDUMIN_LESSON_AUTHORING_MASTER_V$MASTER_CONTRACT_VERSION
        المهمة الحالية: ${task.id}. اتبع مخطط الاستجابة الخاص بهذه المهمة حرفياً ولا تخلط مخرجات المهام المختلفة.
        استخدم مفاتيح الكتاب والوحدة والدرس والأهداف والمفاهيم كما وردت في السياق؛ لا تخترع معرفات أو أدلة أو أرقام صفحات.
        اعتبر خريطة التعلم والمحتوى السابق سياقاً متاحاً لا اعتماداً نهائياً، وحافظ على المعرفات المستقرة عند التحديث.
        لا تستبدل محتوى منشوراً ولا تغيّر حالة الاعتماد؛ كل مخرج جديد مسودة حتى يراجعه ويعتمده المعلم المخوّل.
        المراجعة المستقلة تقدم أدلة ومرشحين وتوصيات فقط، ولا تعدّل الأصل ولا تحذف أو تدمج أسئلة تلقائياً.
    """.trimIndent()

    fun fullLessonPlan(): List<TaskType> = listOf(
        TaskType.LESSON_TEXT,
        TaskType.OBJECTIVES,
        TaskType.CONCEPTS,
        TaskType.EXPLANATION,
        TaskType.VOCABULARY,
        TaskType.WORKED_EXAMPLES,
        TaskType.SUMMARY,
        TaskType.SOURCE_QUESTIONS,
        TaskType.LESSON_REVIEW,
        TaskType.DIFFICULTY_ADAPTER,
        TaskType.QUESTIONS,
        TaskType.INTERACTIVE_LESSON,
        TaskType.EDUCATIONAL_ACTIVITIES,
        TaskType.ASSESSMENT,
        TaskType.REMEDIATION
    )

    fun questionBankPlan(
        hasStoredLessonText: Boolean,
        hasObjectiveDraft: Boolean
    ): List<TaskType> = buildList {
        if (!hasStoredLessonText) add(TaskType.LESSON_TEXT)
        if (!hasObjectiveDraft) add(TaskType.OBJECTIVES)
        // Concepts are a separate teacher-reviewed stage. Never generate an unapproved
        // concept draft and immediately treat it as a question-generation prerequisite.
        add(TaskType.QUESTIONS)
    }

    /**
     * Resume contract: persisted task drafts are completed checkpoints. Keep the original
     * task order and execute only missing stages; do not rewrite or re-approve saved drafts.
     */
    fun remainingTasks(plan: List<TaskType>, persistedTasks: Set<TaskType>): List<TaskType> =
        plan.filterNot { it in persistedTasks }

    fun dependencies(task: TaskType): Set<TaskType> = when (task) {
        TaskType.CONCEPTS -> setOf(TaskType.OBJECTIVES)
        TaskType.QUESTIONS -> setOf(TaskType.OBJECTIVES)
        TaskType.EXPLANATION,
        TaskType.SUMMARY,
        TaskType.VOCABULARY,
        TaskType.WORKED_EXAMPLES,
        TaskType.LESSON_REVIEW,
        TaskType.DIFFICULTY_ADAPTER,
        TaskType.INTERACTIVE_LESSON,
        TaskType.EDUCATIONAL_ACTIVITIES,
        TaskType.ASSESSMENT,
        TaskType.REMEDIATION -> setOf(TaskType.OBJECTIVES, TaskType.CONCEPTS)
        else -> emptySet()
    }
}
