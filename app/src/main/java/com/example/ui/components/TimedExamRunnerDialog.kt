package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.QuestionBankEngine
import com.example.data.repository.QuestionGradingEngine
import com.example.domain.exam.ExamProctoringReport
import com.example.domain.exam.ExamProctoringStatus
import com.example.domain.exam.ExamProctoringTracker
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentRecord
import com.example.model.QuestionItem
import com.example.model.QuestionMasteryStats
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import kotlinx.coroutines.delay

@Composable
fun AssessmentLaunchGuardAndRunner(
    assessment: AssessmentRecord,
    allQuestions: List<QuestionItem>,
    questionStats: Map<String, QuestionMasteryStats>,
    onDismiss: () -> Unit,
    onRecordAssessmentAttempt: (
        assessment: AssessmentRecord,
        examQuestions: List<QuestionItem>,
        answers: Map<String, String>,
        correctCount: Int,
        totalCount: Int,
        scorePercent: Int,
        elapsedSeconds: Int,
        earnedXp: Int,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) -> Unit
) {
    val byId = remember(allQuestions) { allQuestions.associateBy { it.id } }
    val launchValidation = remember(assessment, byId) {
        LessonQuizSourcePolicy.validateAssessmentForLaunch(assessment, byId)
    }
    if (!launchValidation.isValid) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = EduWhite,
            title = { Text("تعذر بدء التقييم", color = EduInk) },
            text = {
                Text(
                    text = launchValidation.failureReasonAr.ifBlank {
                        "تعذر تشغيل التقييم لعدم مطابقة الأسئلة لسياسة الامتحان المعتمدة."
                    },
                    color = EduInk,
                    modifier = Modifier.testTag("assessment_launch_blocked_reason")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("assessment_launch_blocked_confirm")
                ) {
                    Text("حسناً", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            },
            modifier = Modifier.testTag("assessment_launch_blocked_dialog")
        )
    } else {
        val examQuestions = launchValidation.eligibleQuestions
        TimedExamRunnerDialog(
            assessment = assessment,
            questions = examQuestions,
            questionStats = questionStats,
            onDismiss = onDismiss,
            onCompleted = { correct, total, percent, elapsedSec, xp, recordedAnswers, proctored, focusLossCount, proctoringStatus, proctoringNotes ->
                onRecordAssessmentAttempt(
                    assessment,
                    examQuestions,
                    recordedAnswers,
                    correct,
                    total,
                    percent,
                    elapsedSec,
                    xp,
                    proctored,
                    focusLossCount,
                    proctoringStatus,
                    proctoringNotes
                )
            }
        )
    }
}

@Composable
fun TimedExamRunnerDialog(
    assessment: AssessmentRecord,
    questions: List<QuestionItem>,
    questionStats: Map<String, QuestionMasteryStats>,
    onDismiss: () -> Unit,
    onCompleted: (
        correct: Int,
        total: Int,
        scorePercent: Int,
        elapsedSeconds: Int,
        xp: Int,
        answers: Map<String, String>,
        proctored: Boolean,
        focusLossCount: Int,
        proctoringStatus: String,
        proctoringNotes: String
    ) -> Unit
) {
    val answers = remember(assessment.id) { mutableStateMapOf<String, String>() }
    val totalAllowedSeconds = (assessment.timeLimitMinutes * 60).coerceAtLeast(0)
    var remainingSeconds by remember(assessment.id) { mutableIntStateOf(totalAllowedSeconds) }
    var elapsedSeconds by remember(assessment.id) { mutableIntStateOf(0) }
    var finished by remember(assessment.id) { mutableStateOf(false) }
    var focusLossCount by remember(assessment.id) { mutableIntStateOf(0) }
    var showFocusWarning by remember(assessment.id) { mutableStateOf(false) }
    var finalProctorReport by remember(assessment.id) { mutableStateOf<ExamProctoringReport?>(null) }
    var confirmExitVisible by remember(assessment.id) { mutableStateOf(false) }
    var confirmEarlySubmitVisible by remember(assessment.id) { mutableStateOf(false) }
    val answeredCount = questions.count { answers[it.id]?.isNotBlank() == true }
    val unansweredCount = (questions.size - answeredCount).coerceAtLeast(0)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, assessment.proctored, finished) {
        if (!assessment.proctored || finished) {
            onDispose {}
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE && !finished) {
                    focusLossCount += 1
                    showFocusWarning = true
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    fun finishExam(timedOut: Boolean = false) {
        if (finished) return
        finished = true
        val summary = QuestionBankEngine.gradeQuiz(questions, answers)
        val report = ExamProctoringTracker.evaluate(
            proctored = assessment.proctored,
            focusLossCount = focusLossCount,
            timedOut = timedOut
        )
        finalProctorReport = report
        onCompleted(
            summary.correctCount,
            summary.totalQuestions,
            summary.scorePercent,
            elapsedSeconds,
            summary.earnedXp,
            answers.toMap(),
            report.proctored,
            report.focusLossCount,
            report.status.id,
            report.notes
        )
    }

    LaunchedEffect(assessment.id, finished) {
        while (!finished) {
            delay(1000L)
            elapsedSeconds++
            if (totalAllowedSeconds > 0) {
                remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
                if (remainingSeconds == 0) {
                    finishExam(timedOut = true)
                    break
                }
            }
        }
    }

    fun requestExit() {
        if (finished) onDismiss() else confirmExitVisible = true
    }

    AlertDialog(
        onDismissRequest = { requestExit() },
        containerColor = EduWhite,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = assessment.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = EduInk,
                        modifier = Modifier.weight(1f)
                    )
                    if (totalAllowedSeconds > 0 && !finished) {
                        val mins = remainingSeconds / 60
                        val secs = remainingSeconds % 60
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (remainingSeconds <= 60) EduRed.copy(alpha = 0.14f) else EduMint
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingSeconds <= 60) EduRed else EduGreenDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (!finished && questions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { (answeredCount.toFloat() / questions.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = EduGreen,
                            trackColor = EduBg,
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            text = "$answeredCount/${questions.size} مُجاب",
                            style = MaterialTheme.typography.labelSmall,
                            color = EduMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (assessment.proctored) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (focusLossCount == 0) EduMint else EduOrange.copy(alpha = 0.18f),
                        modifier = Modifier.testTag("exam_proctoring_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (focusLossCount == 0) EduGreenDark else EduOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "مراقب • خروج: $focusLossCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focusLossCount == 0) EduGreenDark else EduOrange,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (finished) {
                    val summary = remember(finished, questions) {
                        QuestionBankEngine.gradeQuiz(questions, answers.toMap())
                    }
                    val pendingReviewCount = remember(questions) {
                        questions.count { QuestionGradingEngine.requiresTeacherReview(it.type) }
                    }
                    val passed = pendingReviewCount == 0 && summary.scorePercent >= assessment.passScorePercent
                    val proctorReport = finalProctorReport
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadialProgressIndicator(
                            percentage = summary.scorePercent,
                            size = 96.dp,
                            strokeWidth = 9.dp,
                            label = when {
                                pendingReviewCount > 0 -> "بانتظار التصحيح"
                                passed -> "ناجح"
                                else -> "لم يجتز"
                            }
                        )
                        Text(
                            text = "${summary.correctCount}/${summary.totalQuestions} إجابة موضوعية صحيحة • الزمن: ${elapsedSeconds}ث",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EduInk
                        )
                        Text(
                            text = if (pendingReviewCount > 0) {
                                "نتيجة مبدئية • بانتظار مراجعة $pendingReviewCount إجابة تحليلية"
                            } else {
                                "نسبة النجاح المطلوبة: ${assessment.passScorePercent}% • +${summary.earnedXp} XP"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (passed) EduGreenDark else EduOrange
                        )
                        if (proctorReport != null && proctorReport.proctored) {
                            val badgeColor = when (proctorReport.status) {
                                ExamProctoringStatus.CLEAN -> EduMint
                                ExamProctoringStatus.WARNING -> EduOrange.copy(alpha = 0.16f)
                                ExamProctoringStatus.FLAGGED -> EduRed.copy(alpha = 0.14f)
                                ExamProctoringStatus.UNPROCTORED -> EduBg
                            }
                            val textColor = when (proctorReport.status) {
                                ExamProctoringStatus.CLEAN -> EduGreenDark
                                ExamProctoringStatus.WARNING -> EduOrange
                                ExamProctoringStatus.FLAGGED -> EduRed
                                ExamProctoringStatus.UNPROCTORED -> EduMuted
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badgeColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = proctorReport.status.labelAr,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = textColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (proctorReport.notes.isNotBlank()) {
                                        Text(
                                            text = proctorReport.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EduInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (assessment.proctored) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (showFocusWarning) EduOrange.copy(alpha = 0.16f) else EduMint.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (showFocusWarning) EduOrange else EduGreen.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_proctoring_banner")
                        ) {
                            Text(
                                text = if (showFocusWarning) {
                                    "تنبيه مراقبة: تم رصد مغادرة شاشة الامتحان ($focusLossCount). يُسجَّل ذلك في تقرير المراقبة لولي الأمر والمعلم."
                                } else {
                                    "هذا الامتحان مراقب: يُرجى البقاء داخل شاشة الامتحان حتى إتمام التسليم."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = EduInk,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    questions.forEachIndexed { idx, q ->
                        val picked = answers[q.id].orEmpty()
                        val stats = questionStats[q.id]
                        EduPanel(modifier = Modifier.fillMaxWidth()) {
                            QuestionMasteryDiagnosticBanner(stats = stats, currentAnswer = picked)
                            Text("${idx + 1}. ${q.prompt}", style = MaterialTheme.typography.titleSmall, color = EduInk)
                            QuestionAnswerInputArea(
                                question = q,
                                currentAnswer = picked,
                                locked = false,
                                previousSelectedAnswer = stats?.lastSelectedAnswer,
                                onAnswerChange = { answers[q.id] = it }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (finished) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("إغلاق", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(
                    onClick = {
                        if (unansweredCount > 0) confirmEarlySubmitVisible = true
                        else finishExam(timedOut = false)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("timed_exam_submit_button")
                ) {
                    Text("تسليم التقييم", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!finished) {
                TextButton(
                    onClick = { requestExit() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("timed_exam_exit_button")
                ) {
                    Text("خروج", color = EduMuted)
                }
            }
        }
    )

    if (confirmExitVisible && !finished) {
        AlertDialog(
            onDismissRequest = { confirmExitVisible = false },
            containerColor = EduWhite,
            title = { Text("الخروج من التقييم؟", color = EduInk) },
            text = {
                Text(
                    text = if (assessment.proctored) {
                        "لا يزال التقييم المراقب جارياً ($answeredCount/${questions.size} مُجاب). يؤدي الخروج الآن إلى فقدان الإجابات غير المسلّمة."
                    } else {
                        "لا يزال التقييم جارياً ($answeredCount/${questions.size} مُجاب). يؤدي الخروج الآن إلى فقدان الإجابات غير المسلّمة."
                    },
                    color = EduInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmExitVisible = false
                        onDismiss()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("تأكيد الخروج", color = EduRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmExitVisible = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("متابعة التقييم", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (confirmEarlySubmitVisible && !finished) {
        AlertDialog(
            onDismissRequest = { confirmEarlySubmitVisible = false },
            containerColor = EduWhite,
            title = { Text("تسليم التقييم الآن؟", color = EduInk) },
            text = {
                Text(
                    text = "لا يزال لديك $unansweredCount سؤال غير مُجاب. هل تريد التسليم الآن أم العودة لإكمال الإجابات؟",
                    color = EduInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEarlySubmitVisible = false
                        finishExam(timedOut = false)
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("تسليم على أي حال", color = EduGreenDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmEarlySubmitVisible = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("العودة للأسئلة", color = EduMuted)
                }
            }
        )
    }
}
