package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.EduMiniRepository
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentKind
import com.example.model.AssessmentRecord
import com.example.model.QuestionItem
import com.example.model.QuestionSourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class QuestionBankExamViewModel(
    private val repository: EduMiniRepository
) : ViewModel() {

    private val _launchBlockedReason = MutableStateFlow<String?>(null)
    val launchBlockedReason: StateFlow<String?> = _launchBlockedReason.asStateFlow()

    private val _alertMessage = MutableStateFlow<String?>(null)
    val alertMessage: StateFlow<String?> = _alertMessage.asStateFlow()

    fun dismissLaunchBlocked() {
        _launchBlockedReason.value = null
    }

    fun dismissAlert() {
        _alertMessage.value = null
    }

    fun validateAndPrepareExamLaunch(
        assessment: AssessmentRecord,
        questions: List<QuestionItem>,
        onLaunchApproved: (AssessmentRecord) -> Unit
    ) {
        viewModelScope.launch {
            val byId = questions.associateBy { it.id }
            val validation = LessonQuizSourcePolicy.validateAssessmentForLaunch(assessment, byId)
            if (!validation.isValid) {
                _launchBlockedReason.value = validation.failureReasonAr.ifBlank { "تعذر بدء الامتحان لعدم استيفاء الشروط المعتمدة." }
            } else {
                val repoValidation = repository.validateAssessmentForLaunch(assessment)
                if (!repoValidation.isValid) {
                    _launchBlockedReason.value = repoValidation.failureReasonAr.ifBlank { "تعذر بدء الامتحان." }
                } else {
                    onLaunchApproved(assessment)
                }
            }
        }
    }

    fun createAssessment(
        workspaceId: String,
        title: String,
        kind: AssessmentKind,
        questionIds: List<String>,
        timeLimitMinutes: Int,
        passScorePercent: Int,
        proctored: Boolean,
        aiQuestionsOnly: Boolean,
        allQuestions: List<QuestionItem>
    ) {
        viewModelScope.launch {
            runCatching {
                val byId = allQuestions.associateBy { it.id }
                val candidateIds = if (aiQuestionsOnly) {
                    questionIds.filter { id ->
                        val q = byId[id]
                        q != null && q.reviewed && (q.sourceType == QuestionSourceType.AI_GENERATED || q.id.startsWith("qai-") || q.sourceType == QuestionSourceType.BOOK_EXTRACTED)
                    }
                } else {
                    questionIds
                }
                require(candidateIds.isNotEmpty()) { "يجب اختيار أسئلة معتمدة مطابقة لسياسة التقييم." }
                repository.createAssessment(
                    workspaceId = workspaceId,
                    title = title,
                    kind = kind,
                    questionIds = candidateIds,
                    timeLimitMinutes = timeLimitMinutes,
                    passScorePercent = passScorePercent,
                    proctored = proctored,
                    aiQuestionsOnly = aiQuestionsOnly
                )
                _alertMessage.value = "تم إنشاء التقييم بنجاح"
            }.onFailure { e ->
                _alertMessage.value = "فشل إنشاء التقييم: ${e.localizedMessage}"
            }
        }
    }

    fun recordValidatedAttempt(
        assessment: AssessmentRecord,
        correctCount: Int,
        totalQuestions: Int,
        scorePercent: Int,
        durationSeconds: Int,
        earnedXp: Int,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) {
        viewModelScope.launch {
            runCatching {
                repository.recordValidatedAssessmentAttempt(
                    assessment = assessment,
                    correctCount = correctCount,
                    totalQuestions = totalQuestions,
                    scorePercent = scorePercent,
                    durationSeconds = durationSeconds,
                    earnedXp = earnedXp,
                    proctored = proctored,
                    focusLossCount = focusLossCount,
                    proctoringStatus = proctoringStatus,
                    proctoringNotes = proctoringNotes
                )
            }.onFailure { e ->
                _alertMessage.value = "فشل تسجيل نتيجة الامتحان: ${e.localizedMessage}"
            }
        }
    }
}
