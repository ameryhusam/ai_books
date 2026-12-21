package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.domain.curriculum.SubjectCatalogNormalizer
import com.example.domain.quiz.LessonQuizSourcePolicy
import com.example.model.AssessmentAttemptRecord
import com.example.model.AssessmentRecord
import com.example.model.BookProgressSummary
import com.example.model.BookRef
import com.example.model.QuestionItem
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduWhite

@Composable
fun StudentBooksShowcaseSection(
    bookProgress: List<BookProgressSummary>,
    bookCoversByKey: Map<String, String?>,
    workspaceRootPath: String?,
    selectedSubjectKey: String,
    selectedBookKey: String,
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap(),
    onSelectSubject: (String) -> Unit,
    onSelectBook: (String) -> Unit,
    onClearFilters: () -> Unit,
    onCollapseShowcase: (() -> Unit)? = null
) {
    val subjects = remember(bookProgress, subjectNamesByKey) {
        SubjectCatalogNormalizer.deduplicateSubjects(
            books = bookProgress.map { it.book },
            subjectNamesByKey = subjectNamesByKey
        )
    }
    val filteredBooks = remember(bookProgress, selectedSubjectKey, subjectNamesByKey) {
        if (selectedSubjectKey.isBlank()) {
            bookProgress
        } else {
            bookProgress.filter { bp ->
                SubjectCatalogNormalizer.matchesSubject(
                    book = bp.book,
                    selectedSubjectFilterKey = selectedSubjectKey,
                    subjectNamesByKey = subjectNamesByKey
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_books_showcase_section"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = EduGreenDark,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "كتبي الدراسية",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EduMint
                ) {
                    Text(
                        text = "${filteredBooks.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectedBookKey.isNotBlank() || selectedSubjectKey.isNotBlank()) {
                    TextButton(
                        onClick = onClearFilters,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("student_books_clear_filter_button")
                    ) {
                        Text(
                            text = "عرض كل الكتب",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduGreenDark,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onCollapseShowcase != null) {
                    TextButton(
                        onClick = onCollapseShowcase,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("student_content_toggle_books_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandLess,
                            contentDescription = "طي قائمة الكتب",
                            tint = EduMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "طي",
                            style = MaterialTheme.typography.labelMedium,
                            color = EduMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (subjects.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_subject_filter_strip"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item(key = "sub_all") {
                    EduPill(
                        text = "كل المواد (${bookProgress.size})",
                        active = selectedSubjectKey.isBlank(),
                        onClick = { onSelectSubject("") },
                        testTag = "student_subject_filter_all"
                    )
                }
                items(
                    items = subjects,
                    key = { "sub_${it.canonicalKey}" }
                ) { sub ->
                    val active = selectedSubjectKey.equals(sub.canonicalKey, ignoreCase = true) ||
                        selectedSubjectKey.equals(sub.filterKey, ignoreCase = true)
                    EduPill(
                        text = "${sub.displayName} (${sub.bookCount})",
                        active = active,
                        onClick = {
                            onSelectSubject(if (active) "" else sub.canonicalKey)
                        },
                        testTag = "student_subject_filter_${sub.canonicalKey}"
                    )
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("student_books_carousel"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 1.dp)
        ) {
            items(
                items = filteredBooks,
                key = { "student_book_${it.book.bookKey}" }
            ) { bp ->
                val book = bp.book
                val isSelected = selectedBookKey == book.bookKey
                val coverPath = bookCoversByKey[book.bookKey] ?: book.coverPath
                val hierarchySubtitle = CurriculumDisplayFormatter.bookHierarchySubtitle(
                    book = book,
                    subjectNamesByKey = subjectNamesByKey,
                    componentsBySubject = componentsBySubject
                )
                val shape = RoundedCornerShape(16.dp)
                Surface(
                    shape = shape,
                    color = if (isSelected) EduMint.copy(alpha = 0.55f) else EduWhite,
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) EduGreen else EduLine),
                    modifier = Modifier
                        .width(214.dp)
                        .clip(shape)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectBook(book.bookKey) }
                        .testTag("student_book_card_${book.bookKey}")
                ) {
                    Row(
                        modifier = Modifier.padding(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BookCoverImage(
                            coverPath = coverPath,
                            bookTitle = book.title,
                            subjectKey = book.subjectKey,
                            workspaceRootPath = workspaceRootPath,
                            cornerRadius = 10.dp,
                            targetWidthPx = 240,
                            modifier = Modifier.size(width = 36.dp, height = 46.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (bp.completionPercent >= 100) EduGreen else EduInk.copy(alpha = 0.82f)
                                ) {
                                    Text(
                                        text = "${bp.completionPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduWhite,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (hierarchySubtitle.isNotBlank()) {
                                Text(
                                    text = hierarchySubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) EduGreenDark else EduPurple,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${bp.completedLessons}/${bp.totalLessons} درس مكتمل",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) EduGreenDark else EduMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentPathBookGroupHeader(
    book: BookRef,
    completedLessons: Int,
    totalLessons: Int,
    subjectNamesByKey: Map<String, String> = emptyMap(),
    componentsBySubject: Map<String, Map<String, String>> = emptyMap()
) {
    val hierarchy = CurriculumDisplayFormatter.bookHierarchySubtitle(
        book = book,
        subjectNamesByKey = subjectNamesByKey,
        componentsBySubject = componentsBySubject
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EduBg,
        border = BorderStroke(1.dp, EduLine),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("student_path_book_header_${book.bookKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = EduInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hierarchy.isNotBlank()) {
                    Text(
                        text = hierarchy,
                        style = MaterialTheme.typography.labelSmall,
                        color = EduMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = EduMint
            ) {
                Text(
                    text = "$completedLessons/$totalLessons درس",
                    style = MaterialTheme.typography.labelSmall,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentPublishedAssessmentsCard(
    assessments: List<AssessmentRecord>,
    attempts: List<AssessmentAttemptRecord>,
    allQuestionsById: Map<String, QuestionItem>,
    onStartAssessment: (AssessmentRecord) -> Unit,
    testTagPrefix: String = "student"
) {
    val launchableAssessments = remember(assessments, allQuestionsById) {
        assessments.filter { asm ->
            LessonQuizSourcePolicy.validateAssessmentForLaunch(asm, allQuestionsById).isValid
        }
    }
    if (launchableAssessments.isEmpty()) return

    val latestAttemptByAssessment = remember(attempts) {
        attempts.groupBy { it.assessmentId }
            .mapValues { (_, list) -> list.maxByOrNull { it.completedAt } }
    }

    EduPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_assessments_card"),
        borderColor = EduPurple.copy(alpha = 0.35f),
        containerColor = EduWhite
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Quiz,
                contentDescription = null,
                tint = EduPurple,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "الاختبارات والتقييمات المعتمدة (${launchableAssessments.size})",
                style = MaterialTheme.typography.titleSmall,
                color = EduInk,
                fontWeight = FontWeight.Bold
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            launchableAssessments.forEach { asm ->
                val latestAttempt = latestAttemptByAssessment[asm.id]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EduBg,
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = asm.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = EduInk,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EduLilac
                                ) {
                                    Text(
                                        text = asm.kind.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EduPurple,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${asm.questionIds.size} سؤال • ${asm.timeLimitMinutes} د • نجاح ${asm.passScorePercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EduMuted
                                )
                                if (asm.proctored) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EduMint
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Security,
                                                contentDescription = null,
                                                tint = EduGreenDark,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "مراقب",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduGreenDark
                                            )
                                        }
                                    }
                                }
                                if (latestAttempt != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (latestAttempt.passed) EduMint else EduOrange.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = if (latestAttempt.passed) {
                                                "اجتزت: ${latestAttempt.scorePercent}%"
                                            } else {
                                                "آخر نتيجة: ${latestAttempt.scorePercent}%"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (latestAttempt.passed) EduGreenDark else EduOrange,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { onStartAssessment(asm) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduGreen,
                                contentColor = EduWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_start_assessment_${asm.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (latestAttempt != null) "إعادة" else "بدء التقييم",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
