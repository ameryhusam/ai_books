# Issue #22 — Phase 2: Lesson Pass Quiz Membership & Room Schema 30

Status: **Phase 2 Implemented** (Issue #22 remains **OPEN**; Phases 3–5 are not implemented in this change).

## Summary of Implemented Changes

1. **Domain & Model (`includedInLessonPassQuiz`)**:
   - Added `includedInLessonPassQuiz: Boolean = false` to `QuestionItem` (`app/src/main/java/com/example/model/Models.kt`).
   - Kept existing `LessonQuizSourcePolicy.resolveLessonPassQuizQuestions` behavior unchanged so Phase 1 student behavior remains intact until Phase 3.
   - Added `LessonQuizSourcePolicy.lessonPassQuizIneligibilityReasonAr`, `isEligibleForLessonPassQuiz`, and `filterSelectedLessonPassQuizQuestions` (`app/src/main/java/com/example/domain/quiz/LessonQuizSourcePolicy.kt`).
   - Eligibility requires: `reviewed == true`, matching `targetLesson` (when scoped), `type in {MCQ, TRUE_FALSE}` and `!QuestionGradingEngine.requiresTeacherReview(type)`, non-interactive checkpoint (`sourceType != INTERACTIVE_CHECKPOINT` and `!id.startsWith("q-int-")`), and non-blank `correctAnswer`.
   - `filterSelectedLessonPassQuizQuestions` strictly selects eligible questions with `includedInLessonPassQuiz == true` with **no fallback** to unselected book questions.

2. **Room Schema 30 & Migration 29 → 30**:
   - Added `@ColumnInfo(name = "included_in_lesson_pass_quiz", defaultValue = "0") val includedInLessonPassQuiz: Boolean = false` to `QuestionEntity` (`app/src/main/java/com/example/data/local/EduMiniDatabase.kt`).
   - Added `EduMiniDao.updateQuestionLessonPassQuizMembership(questionId, included)`.
   - Bumped `EduMiniDatabase` `@Database(version = 30, exportSchema = true)` and registered non-destructive `MIGRATION_29_30`:
     `ALTER TABLE questions ADD COLUMN included_in_lesson_pass_quiz INTEGER NOT NULL DEFAULT 0`.
   - Generated `app/schemas/com.example.data.local.EduMiniDatabase/30.json` via Room KSP.

3. **Repository, Service & Serialization**:
   - Mapped `includedInLessonPassQuiz` in `EduMiniRepository` and `QuestionBankService`.
   - Added `EduMiniRepository.setQuestionIncludedInLessonPassQuiz(questionId, included, targetLesson)` enforcing `LessonQuizSourcePolicy` before enabling.
   - `EduMiniRepository.updateQuestion` calls `updateQuestionDetails`, preserving `included_in_lesson_pass_quiz` across edits.
   - `WorkspaceExporter` (`BackupQuestionDto`, `serializeFullBackup`, `exportLegacyWorkspaceZip`) and `QuestionBankEngine.tryParseJsonQuestions` preserve `includedInLessonPassQuiz` while deserializing legacy backups/JSON without the field as `false`.

4. **Teacher Selection UI (`QuestionBankScreen` + `MainViewModel`)**:
   - Added `MainViewModel.setQuestionIncludedInLessonPassQuiz` and wired `onSetLessonPassQuizMembership` in `EduMiniApp`.
   - Added pass-quiz summary card (`lesson_pass_quiz_summary_card`), count (`lesson_pass_quiz_selected_count`), explicit empty state (`lesson_pass_quiz_empty_state`), filter pill (`qb_filter_pass_quiz_only`), status badge (`pass_quiz_badge_<id>`), and eligibility-gated switch (`toggle_pass_quiz_<id>`) with Arabic ineligibility reason (`pass_quiz_ineligible_reason_<id>`).

## Test Coverage (Groups A–E)

- `EduMiniDatabaseFreshSchemaTest` (Group B): verifies fresh Schema 30, `included_in_lesson_pass_quiz` column, and `MIGRATION_29_30` against exported `29.json` and `30.json` schemas.
- `LessonPassQuizMembershipTest` (Groups A, C, D): verifies entity/model defaults, mapping round-trips, edit preservation, backup/JSON compatibility (including missing field defaulting to `false`), eligibility rules, no fallback, and repository rejection of ineligible updates.
- `QuestionBankPassQuizUiTest` (Group E): Robolectric Compose UI tests verifying empty state without auto-enabling on open, Room persistence on toggle, count/badge updates, and disabled toggles for ineligible questions.
- Also fixed a pre-existing unit test compile error in `app/src/test/java/com/example/EduMiniCoreTest.kt` (`boundScience.workspace.errors` -> `bookKeys`).

## Status Update (Verified Against Disk — Room Schema 32)

- **Student & UI resolution migrated**: `LessonQuizSourcePolicy.filterSelectedLessonPassQuizQuestions` is wired into all production callers (`EduMiniRepository.kt:4525`, `QuestionBankScreen.kt`, `StudentStudyDialog.kt:218`, and `EduMiniApp.kt:1003`).
- **Empty/unready UI state present**: `StudentLessonQuizTab` (`StudentStudyDialog.kt:1256–1320`) renders completed-empty, safeguard, and teacher shortcut states when no pass-quiz questions are selected.
- **Legacy helper deprecated**: `LessonQuizSourcePolicy.resolveLessonPassQuizQuestions` has zero production callers and is now marked `@Deprecated`.
- **Schema evolution**: `included_in_lesson_pass_quiz` (added in Schema 30 via `MIGRATION_29_30`) is preserved through `MIGRATION_30_31` (`generation_drafts.target_learner_id`) and `MIGRATION_31_32` (`questions.cognitive_level` and `questions.rubric_json`). Current Room version is **32** (`32.json` exported) and backup format is **`edu-mini-backup-1.7`**.

