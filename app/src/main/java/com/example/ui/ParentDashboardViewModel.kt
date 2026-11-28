package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.repository.EduMiniRepository
import com.example.domain.progress.ParentProgressAnalyzer
import com.example.model.AssessmentAttemptRecord
import com.example.model.ConceptMasterySummary
import com.example.model.DashboardSummary
import com.example.model.LearnerProfile
import com.example.model.LearningProgressReport
import com.example.model.ParentProgressSummary
import com.example.model.QuestionItem
import com.example.model.QuestionAttemptRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ParentDashboardViewModel(
    private val repository: EduMiniRepository,
    private val firestoreSync: FirestoreSyncRepository,
    private val currentUserId: String,
    private val isCloudAuthenticated: Boolean
) : ViewModel() {

    private val _accessDeniedMessage = MutableStateFlow<String?>(null)
    val accessDeniedMessage: StateFlow<String?> = _accessDeniedMessage.asStateFlow()

    private val _linkedStudentIds = MutableStateFlow<Set<String>>(emptySet())
    val linkedStudentIds: StateFlow<Set<String>> = _linkedStudentIds.asStateFlow()

    private val _selectedLearnerId = MutableStateFlow<String?>(null)
    val selectedLearnerId: StateFlow<String?> = _selectedLearnerId.asStateFlow()

    private val _authorizedLearners = MutableStateFlow<List<LearnerProfile>>(emptyList())
    val authorizedLearners: StateFlow<List<LearnerProfile>> = _authorizedLearners.asStateFlow()

    private val _parentSummary = MutableStateFlow<ParentProgressSummary?>(null)
    val parentSummary: StateFlow<ParentProgressSummary?> = _parentSummary.asStateFlow()

    init {
        loadParentLinks()
    }

    fun dismissAccessDenied() {
        _accessDeniedMessage.value = null
    }

    fun loadParentLinks() {
        viewModelScope.launch {
            val links = repository.getLinkedStudentIds(currentUserId)
            _linkedStudentIds.value = links.toSet()
        }
    }

    fun toggleLocalParentLink(studentUserId: String) {
        viewModelScope.launch {
            val current = _linkedStudentIds.value.toMutableSet()
            if (current.contains(studentUserId)) {
                current.remove(studentUserId)
            } else {
                current.add(studentUserId)
            }
            repository.setLinkedStudentIds(currentUserId, current.toList())
            _linkedStudentIds.value = current
        }
    }

    fun updateContext(
        allLearners: List<LearnerProfile>,
        workspaceSummary: DashboardSummary,
        learningReport: LearningProgressReport,
        conceptSummaries: List<ConceptMasterySummary>,
        questions: List<QuestionItem>,
        questionAttempts: List<QuestionAttemptRecord>,
        assessmentAttempts: List<AssessmentAttemptRecord>
    ) {
        val links = _linkedStudentIds.value
        val authorized = if (links.isNotEmpty()) {
            allLearners.filter { it.userId in links }
        } else {
            allLearners
        }
        _authorizedLearners.value = authorized

        var currentSelected = _selectedLearnerId.value
        if (currentSelected == null || authorized.none { it.userId == currentSelected }) {
            currentSelected = authorized.firstOrNull()?.userId ?: allLearners.firstOrNull()?.userId
            _selectedLearnerId.value = currentSelected
        }

        val activeLearner = authorized.firstOrNull { it.userId == currentSelected }
            ?: allLearners.firstOrNull { it.userId == currentSelected }
            ?: allLearners.firstOrNull()
            ?: LearnerProfile.DEFAULT

        if (links.isNotEmpty() && activeLearner.userId !in links && activeLearner.userId != LearnerProfile.DEFAULT_USER_ID) {
            _accessDeniedMessage.value = "تم رفض الوصول: حساب ولي الأمر غير مرتبط بهذا الطالب."
        }

        val summary = ParentProgressAnalyzer.analyze(
            learner = activeLearner,
            dashboardSummary = workspaceSummary,
            learningReport = learningReport,
            conceptSummaries = conceptSummaries,
            questions = questions,
            questionAttempts = questionAttempts,
            assessmentAttempts = assessmentAttempts
        )
        _parentSummary.value = summary
    }

    fun selectLearner(learnerId: String) {
        val links = _linkedStudentIds.value
        if (links.isNotEmpty() && learnerId !in links && learnerId != LearnerProfile.DEFAULT_USER_ID) {
            _accessDeniedMessage.value = "لا تملك صلاحية متابعة هذا الطالب غير المرتبط."
            return
        }
        _selectedLearnerId.value = learnerId
    }
}
