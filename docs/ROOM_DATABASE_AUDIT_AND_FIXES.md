# Room Database Audit and Learning Loop Fixes

Date: 2026-11-27
Branch: `refactor/extract-ui-state-models`

## Architecture constraints preserved

- Firebase Authentication and the existing Firestore integration remain active.
- No Firestore collection, document shape, or authentication contract was changed. The client now sends account-scoped progress only for the legacy `learner_default` profile; progress belonging to additional local learner profiles stays local until a profile-aware Firestore contract is designed. Draft sync and Firebase sign-in remain active.
- Room remains the local operational database on each device.
- Lesson PDFs and interactive assets remain files in the local Workspace; Room stores stable identities, metadata, and resolvable relative references, not large PDF BLOBs.
- Local learner profile IDs remain distinct from Firebase Authentication UIDs.
- Administrator-to-student distribution is a grade-scoped content ZIP; learner performance sync is a separate reverse-direction data flow.

## Changes completed

### 1. Database identity and migrations

- Version 13 to 14 enforces unique workspace/book and workspace/book/unit/lesson identities.
- Version 14 to 15 isolates local learner learning records.
- `MIGRATION_14_15` rebuilds `lesson_progress` with a composite key including `user_id`, rebuilds `study_days` with `(activity_date, user_id)` as its key, and adds `user_id` to `assessment_attempts`.
- Existing rows are preserved under `learner_default`. They are not assigned to another learner because the old records contain no evidence identifying their owner.
- Both migrations are registered. No destructive migration fallback was added.

### 2. Learner-scoped repository and UI

- Lesson completion and earned points are stored and queried by workspace, lesson identity, and local learner ID.
- Study-day activity and streak queries are scoped to the active local learner.
- Composite indexes support workspace/learner progress lookups, learner/date study-day lookups, and learner-scoped assessment history.
- Assessment attempt history and dashboard assessment metrics are scoped to the active local learner.
- Question attempts were already learner-scoped; the active learner continues to drive mastery and concept summaries.
- The ViewModel switches assessment history when the active learner changes and passes the active local learner ID when recording assessments.
- Student assessment, lesson quiz, practice, and interactive-checkpoint activity is recorded against the local learner. Content-authoring actions no longer inflate learner study streaks.

### 3. Targeted concept remediation

The dashboard identifies weak concepts from the active learner's question attempts and offers practice using existing questions. It now also offers two targeted generation actions for each weak concept:

- **شرح تقوية:** generates a focused remedial explanation using the affected questions, approved answers, rationales, and recorded incorrect responses as diagnostic evidence.
- **أسئلة تكيفية:** generates graduated questions with distractors informed by the recorded misconceptions.

Generated material is saved as a draft. Adaptive questions are added to the question bank with the target concept tag and remain unreviewed (`reviewed = false`), so generated content is not silently treated as teacher-approved assessment material. Generation requires recorded wrong-answer evidence; it does not invent a misconception when evidence is absent.

This is evidence-guided generation, not a trained predictive ML model. Mastery recommendations are based on observed attempt patterns; AI generation is explicit and uses the configured provider.

### 4. Stable Workspace catalog refresh

`syncDirectWorkspaceCatalog` now reconciles the incoming catalog against existing stable identities instead of deleting all books and lessons first:

- Existing book and lesson `rowId` values are retained when their identities remain present.
- Updated metadata replaces the existing row using its preserved `rowId`.
- Removed catalog rows are deleted, while progress, questions, drafts, and attempts are retained because no cascading foreign keys were introduced.
- Incoming duplicate identities are collapsed before insertion.

### 5. Learner-aware backup

- Full backups now serialize progress and assessment attempts with their local `user_id`.
- Study-day backups include date, action count, last update, and learner ID in `studyDayRecords`.
- The backup format is now `edu-mini-backup-1.2`; the legacy date-only `studyDays` field remains for compatibility.
- Import accepts old backups without learner fields (defaulting to `learner_default`) and restores the new learner-aware records without merging different learners.

### 6. Regression coverage

- `roomEnforcesStableBookAndLessonIdentityWithinWorkspace` verifies stable book and lesson uniqueness.
- `learnerProgressStudyDaysAndAssessmentAttemptsAreIsolated` verifies independent learner progress, study-day counts, and assessment results.
- `fullBackupPreservesLocalLearnerOwnership` verifies learner ownership survives backup serialization.
- `directWorkspaceCatalogSyncUpdatesIndexAndUnitRowsWithoutDuplicates` now also verifies that catalog refresh preserves stable book and lesson row IDs.

## Additional learning workflow changes (2026-11-25)

- Added a role-aware learning progress report with first-attempt accuracy, latest accuracy, stable-concept evidence, delayed recall, recall gap, repeated wrong answers, recurring concepts, and weekly assessment trend.
- Added a Markdown export through Android's document picker.
- Added a learner-facing summary card that avoids showing individual wrong answers and misconception details. The detailed report remains in the current adult `ADMIN` view.
- Replaced the learner mastery screen's concept-by-concept diagnostic list with a concise progress summary.
- Added sequential lesson gating: a learner cannot open a later lesson in a book until all earlier lessons have passed their quizzes.
- A failed retake no longer changes a previously completed lesson to incomplete in the returned completion state.
- Lesson progress is no longer pushed to account-wide Firestore for non-default local learner profiles. The cloud contract remains unchanged.
- Added per-book progress badges at 25%, 50%, 75%, and 100%.
- Prevented unreviewed AI-generated questions from entering learner reinforcement practice, bank quizzes, flashcards, or new assessments. Existing timed assessments are blocked if one of their questions loses approval.
- Added regression tests for report metrics, sequential lesson gates, badge thresholds, and question review safeguards.

## Offline content and learner-data inventory (audit baseline)

The current Room schema already contains most of the records needed for offline learning. The following is a capability classification, not a claim that the complete grade-package exporter/importer is already implemented.

| Existing table / entity | Local role | Offline learner use | Distribution / update rule |
|---|---|---|---|
| `workspaces` | Imported grade/workspace identity and local root locator | Read-only curriculum context | Create/update when a validated grade package is installed; do not copy administrator absolute paths |
| `books`, `lessons` | Book, unit, lesson metadata and lesson file references | Read lesson catalog and resolve local PDF | Import/upsert by stable identities; paths must be rewritten to app-managed local relative paths |
| `workspace_indexes`, `workspace_units` | Index/manifest provenance and unit ordering | Needed for catalog structure and sequential lesson gating | Carry only required portable metadata; never treat a device URI as portable |
| `lesson_texts` | Full lesson text in Room `content` | Can be read offline | Include only approved/published learner-facing text; use content hash/version to detect changes |
| `questions` | Question bank, options, answers, rationale and review state | Can be queried offline; learner selection must exclude unreviewed questions | Export only reviewed/approved questions; keep stable question IDs and source/version fingerprints |
| `assessments` | Assessment definition and ordered question IDs | Can run offline if all referenced questions are installed | Export only explicitly approved assessments; validate every question ID before activation |
| `interactive_packages` | Metadata and entry points for interactive lessons | Can launch offline only when the referenced bundle is fully local | `published_for_students=true` is an existing publication signal; bundle files/assets remain in app-managed storage, not in this table |
| `lesson_progress`, `question_attempts`, `assessment_attempts`, `study_days` | Learner-owned outcomes and activity history | Read/write offline under the active local learner ID | Never ship these records in a grade content package; sync separately in the reverse direction |
| `teacher_notes` | Adult annotations/bookmarks | Not part of the default learner content package | Keep private to the authoring/adult workflow unless a separate sharing rule is defined |
| `generation_drafts`, `generation_runs`, `prompt_templates` | Authoring and AI-generation provenance/configuration | Not required for ordinary learner operation | Exclude from student grade packages |
 
Important distinctions:

- PDF files and interactive HTML/assets are file payloads, not Room BLOBs. Room stores their metadata and local references.
- Room `Flow`/observable DAO queries can refresh screens when a local transaction changes rows. This is **local database reactivity**, not automatic download/synchronization from the administrator device or cloud.
- A package update must validate and stage all changed content, then update metadata and file references atomically. It must preserve learner-owned tables and stable IDs for unchanged content.
- The current `questions.reviewed` flag is a usable approval gate. `interactive_packages.published_for_students` is a publication flag. The current `assessments` entity has no equivalent explicit publication flag; an assessment export policy must be defined before including assessments in student packages.
- Learner profile names/list are still outside Room in SharedPreferences. The existing `user_id` columns isolate progress records, but profile metadata and identity provisioning remain separate work.
- Do not add a new Room entity merely to duplicate file metadata until the PDF/interactive bundle lifecycle and package importer are audited end-to-end.

## Deliberately deferred

1. **Foreign keys and deletion policy:** curriculum refreshes must not accidentally cascade-delete drafts, questions, attempts, or progress. Define archival/retention behavior before adding foreign keys.
2. **Schema export:** `exportSchema = false` remains unchanged. Enable it only with KSP schema-location configuration, committed schema snapshots, and migration tests.
3. **Learner profile metadata and device identity:** learning records retain local learner IDs, but profile names/list are currently stored separately in SharedPreferences and are not included in the workspace backup. A grade content package must not be used as a learner-data backup. The Android-tablet onboarding flow must bind the installed content package to the correct child identity (or a deliberately provisioned local identity for offline-only use). Profile metadata and learner records need their own secure backup/sync policy.
4. **Book file registry:** PDF, extracted text, and related file references remain distributed across existing entities. A dedicated `BookFile` entity should follow the finalized PDF/OCR/splitting lifecycle, not be introduced speculatively.
5. **Cloud learner separation:** the current client syncs progress only for the legacy `learner_default`; additional local profiles remain local-only. This is a known limitation, not the target behavior. The intended parent dashboard needs authenticated per-child identity and a versioned Firestore/backend contract keyed by learner identity, with explicit parent-child authorization. Do not merge multiple children's records into one account-wide progress document.
6. **Adult-role authorization:** the detailed report is hidden in the learner UI, but `ADMIN` / `LEARNER` is currently a local UI role choice, not a server-enforced permission boundary. Do not treat this as secure protection for sensitive child records. Add authenticated parent/teacher permissions before shared-device or cloud deployment.

## Target deployment flow (not yet implemented)

1. Parent/administrator prepares and approves content on the authoring device.
2. The app exports a grade-scoped content ZIP containing lesson PDFs, required assets, stable lesson keys, and a manifest. It excludes private authoring drafts, API secrets, unrelated grades, and student performance.
3. Each child's Android tablet imports the package and stores its files locally for offline viewing.
4. The child completes lessons, quizzes, and assessments. Room records attempts, scores, completion, and timestamps under that child's identity.
5. When connectivity is available, a separately authenticated sync sends learner performance to the parent-owned account/service. The parent dashboard aggregates per-child results.
6. Package updates preserve records for unchanged stable lesson identities; conflicts between content versions and learner attempts are surfaced rather than silently overwritten.

This is a target architecture. The current implementation does not yet provide the complete grade-package distribution, child-device enrollment, or per-child cloud synchronization flow.

## Verification status

The source and regression-test changes have been committed to `main`. This environment has not run Gradle, Room schema validation, the 14-to-15 migration on an existing device database, or Android assembly. A commit is not evidence that these checks passed.

The progress report uses question-attempt and assessment-attempt history already stored in Room; no new Room entity or migration was introduced for the report. The learner progression policy is implemented in the ViewModel and tested as a pure policy, but a full UI/device test is still required to confirm every navigation entry point respects the gate.

Run the focused and full commands in `docs/LOCAL_ANDROID_TESTING.md`. Before release, back up a real version-14 database and verify upgrade to version 15 while retaining existing records under `learner_default`.

## Issue #22 Phase 2 update (Schema 29 -> 30)

- Room `EduMiniDatabase` added `included_in_lesson_pass_quiz` in version `30` via `MIGRATION_29_30` (`ALTER TABLE questions ADD COLUMN included_in_lesson_pass_quiz INTEGER NOT NULL DEFAULT 0`) with `exportSchema = true` and snapshot `app/schemas/com.example.data.local.EduMiniDatabase/30.json`.
- See `docs/ISSUE_22_PHASE_2_LESSON_PASS_QUIZ_MEMBERSHIP.md` for full Phase 2 details and verified production migration status.

## Current state note (supersedes older sections above)

- **Room database version**: `32` (`exportSchema = true`, snapshots `17, 19, 22, 26, 29, 30, 31, 32` exported under `app/schemas/com.example.data.local.EduMiniDatabase/`).
- **Additional migrations after 30**: `MIGRATION_30_31` (`generation_drafts.target_learner_id`) and `MIGRATION_31_32` (`questions.cognitive_level`, `questions.rubric_json`).
- **Backup format**: `edu-mini-backup-1.7` (superseding the historical `edu-mini-backup-1.2` note on line 59). Legacy backup import remains backward-compatible.
- The historical statement "`exportSchema = false` remains unchanged" (line 111) is superseded by `exportSchema = true`.


