# Concept Mastery and Error-Analysis Questions — Implementation Contract

Status: implementation specification for `feat/lesson-concepts-critical-thinking-cycle`. This document is an implementation contract; code delivery is tracked separately and any implemented subset must be stated explicitly.

## Implementation status on this branch

Implemented in the current code slice:
- Added `FIND_ERROR` and `CORRECT_ERROR` to the existing `QuestionType` enum; the persisted Room question row continues to store the type as text, so this addition does not require a schema migration.
- Extended the existing AI question contract automatically through the enum-derived schema and added prompt rules for one source-grounded error, a correction, and a rationale.
- Added parser checks that error-analysis questions have no multiple-choice options and include a non-empty rationale.
- Added learner input guidance and teacher-editor support; AI-generated questions remain unreviewed drafts.
- Added focused unit tests for type/schema recognition, parsing, validation, and normalized written-answer matching.

Not implemented yet; these remain merge blockers for the complete concept-mastery feature:
- Stable Room concept records and reviewed many-to-many question mappings.
- Per-question exam answer persistence and concept snapshots for exam evidence.
- A structured partial-credit rubric separating error detection, explanation, and correction. Current scoring reuses normalized short-answer matching and must not be represented as semantic or partial-credit grading.
- Evidence-backed recommendation lifecycle/history and its reporting integration.
- End-to-end migration, backup/restore, and UI tests for the new concept/assessment data.

## 1. Existing baseline verified on main

- Room database version is **26**. New schema work must be a forward migration from 26; older notes referring to version 19 are stale.
- `TaskType.CONCEPTS`, the concept-extraction prompt asset, and the shared AI execution path already exist.
- `QuestionEntity.conceptTag` is a legacy free-text field. It is not a stable concept identity or a safe relational link.
- `ConceptMasteryEngine` currently derives summaries from question tags and question attempts.
- `AssessmentAttemptEntity` stores aggregate score/count/pass/duration data. It does not persist a normalized per-question answer record, so aggregate attempts cannot support reliable concept-level exam analysis by themselves.
- README explicitly states that concepts are not normalized into stable relational IDs.
- Existing question review and approval must remain in force. AI output must not be inserted into official questions or published question content before human approval.

## 2. Design principles

1. Room remains the source of truth for structured concepts, mappings, review state, assessment answers, question attempts, and recommendation history.
2. Lesson text already stored in `lesson_texts` is the source for extraction. Do not duplicate full lesson text into concept rows.
3. A concept is scoped to a workspace, book, unit, and lesson and has an immutable stable ID. Display names are not IDs.
4. AI extraction creates drafts only. A teacher reviews, edits, merges duplicates, and approves. Only approved concepts can be mapped into official assessment content or used as canonical mastery dimensions.
5. Preserve `conceptTag` as a backward-compatibility hint. New mappings use IDs and can support many-to-many relationships.
6. Keep existing question attempts and assessment attempts readable. Add detailed records alongside them; do not destructively reinterpret historical aggregates.
7. Recommendation generation must be evidence-backed and auditable. A recommendation is not considered an intervention until assigned, and an intervention is not considered effective until a follow-up measurement exists.
9. All workflows must work offline after content has been generated, reviewed, and published. AI generation itself requires connectivity/provider access.
10. Keep interactive package storage unchanged.

## 3. Proposed Room model (next schema version)

### 3.1 Canonical concepts

`lesson_concepts`
- `concept_id` primary key (UUID/string, never derived from mutable display text)
- `workspace_id`, `book_key`, `unit_key`, `lesson_key`
- optional `parent_concept_id`
- `name`, normalized `canonical_name`, `definition`, `learning_objective`
- `source_pages`, `source_evidence` (short evidence excerpts/anchors, not copied lesson bodies)
- `status`: DRAFT / NEEDS_REVIEW / APPROVED / ARCHIVED
- `source_text_hash`, `prompt_template_id`, `prompt_template_version`, `provider`, `model`
- `created_at`, `updated_at`, optional `reviewed_at`, `reviewed_by`
- unique/deduplication index scoped to lesson + canonical name, with explicit merge handling rather than silent destructive deduplication.

`concept_relations`
- stable relation ID, workspace ID, from/to concept IDs, relation type (PREREQUISITE / PART_OF / EXPLAINS / APPLIES_TO / RELATED_TO), evidence, review status.
- Prevent self-relations and duplicate directed edges.

### 3.2 Curriculum and assessment links

`question_concepts`
- question ID + concept ID + relation role/weight + source (teacher/AI/import) + reviewed flag.
- Composite uniqueness prevents duplicate links.
- Only reviewed/approved questions are eligible for student assessment; mappings to draft concepts remain draft.

`assessment_answer_attempts`
- one row per question answered in an assessment attempt
- assessment attempt ID, assessment ID, question ID, learner ID, workspace ID
- selected answer / normalized response, correctness, awarded score, max score, duration/answer timestamp
- immutable snapshot of the question's concept IDs (or a child mapping table) at answer time, so later teacher edits to question mappings do not rewrite historical mastery evidence.
- Preserve existing aggregate `assessment_attempts`; derive/check aggregates from detail rows for new attempts and compare them in tests.

The assessment-to-concept relationship should normally be derived through its included approved questions. Add a direct `assessment_concepts` table only if the product later needs explicit blueprint weights or required concept coverage independent of questions.

### 3.3 Critical-thinking question types (simplified)

Do not create a separate challenge/session/scheduling subsystem. Critical thinking is assessed through ordinary question-bank items and participates in the existing quiz, assessment, exam, attempt-history, mastery, and recommendation flows.

Extend the existing `QuestionType` with two types:

- `FIND_ERROR` (Arabic label: "اكتشف الخطأ"): show a short statement, worked solution, explanation, or reasoning that contains one intentional error. Ask the learner to identify the exact incorrect part and explain why it is wrong.
- `CORRECT_ERROR` (Arabic label: "صحّح الخطأ"): show an incorrect statement, calculation, or explanation and ask the learner to provide the corrected version. The prompt may optionally ask for a brief reason.

Keep the distinction useful but lightweight. Both types may share a data contract and UI renderer where appropriate; do not introduce a new activity engine.

Question payload requirements:
- `prompt`: student-facing task and flawed content.
- `correctAnswer`: expected correction / identified error, teacher-only answer key.
- `rationale`: explanation of why the content is wrong and why the correction is valid; teacher/review use and post-submission feedback.
- Optional structured metadata in a backward-compatible field (e.g. `errorMetadataJson`) may specify `errorText` or `errorLocation`, `expectedCorrection`, and `sourceEvidence`. Add this only if the current question model cannot reliably represent the expected answer; avoid duplicating existing fields.
- `conceptTag` initially remains supported; new concept IDs are linked through `question_concepts` once canonical concepts are approved.
- Difficulty uses the existing `QuestionDifficulty` (EASY / MEDIUM / HARD`).

Answer and scoring:
- For `FIND_ERROR`, assess whether the learner identifies the erroneous part and explains the reason. A correct location without reasoning should receive partial credit where the rubric supports it.
- For `CORRECT_ERROR`, assess the semantic correctness of the correction; do not rely only on exact string equality. For mathematical answers, normalize equivalent expressions where existing validation permits; otherwise route to teacher review/manual rubric.
- A small rubric may allocate points for detection, explanation, and correction. Keep the existing total question score contract and persist rubric breakdown only if required by the current attempt model.
- AI may generate candidate items from approved lesson text, but generated items remain drafts until teacher review. The teacher verifies that there is one clear error, that the answer key is correct, and that source evidence supports the correction.
- Do not expose `correctAnswer`, `rationale`, or private error metadata to the learner before submission. Reuse the existing question delivery/answer checking boundary.
- No weekly schedule, fixed 20-minute session, staged hint engine, adaptive challenge sequence, or separate challenge attempt table is required in this phase.

### 3.4 Recommendations and interventions

`learning_recommendations`
- recommendation ID, workspace/learner, concept ID(s), priority, reason/evidence snapshot, suggested strategy, linked remedial resource/activity, generated_at, status.
- lifecycle: PROPOSED / APPROVED / ASSIGNED / IN_PROGRESS / COMPLETED / FOLLOW_UP_DUE / VERIFIED_EFFECTIVE / NOT_EFFECTIVE / DISMISSED.

`recommendation_events`
- recommendation ID, event type (APPROVED, ASSIGNED, OPENED, READ, COMPLETED, FOLLOW_UP_ASSESSED, CLOSED), timestamp, actor, optional evidence/assessment attempt ID.
- Keep history append-only; do not overwrite the state transition trail.

## 4. End-to-end workflow

### 4.1 Lesson concept extraction
1. Teacher confirms a lesson text is the current approved source.
2. The existing shared AI service runs the concept-extraction task using the lesson text and source pages.
3. Parse against a schema derived from the Room-facing projection; reject missing source evidence, invalid relations, and unsupported concepts.
4. Save results as concept drafts with provider/model/template/source fingerprint provenance.
5. Teacher reviews definitions, evidence, learning objectives, parent-child structure, and possible duplicates.
6. Teacher approves/merges. Only then are canonical IDs available for official mappings and analytics.
7. If lesson text changes, mark affected extraction as stale; do not silently overwrite approved concepts.

### 4.2 Question bank and exam linkage
1. During question review, map each question to one or more approved concepts; AI may suggest mappings but cannot approve them.
2. Preserve legacy `conceptTag` for old content and provide a gradual reconciliation path.
3. Assessment builder can show concept coverage and missing concepts.
4. At exam completion, persist a per-question answer record and concept snapshot, then persist/update the aggregate attempt in the same Room transaction.
5. Never infer per-question correctness from aggregate score or question order after the fact.

### 4.3 Mastery and recommendations
1. Combine lesson quiz attempts, detailed exam answers, and critical-thinking attempts by stable concept ID.
2. Keep evidence types distinguishable; a correct MCQ alone is not equivalent to explaining/validating a claim.
3. Calculate mastery with recency, repeated errors, delayed retrieval, and evidence confidence. Do not label a misconception as a diagnosis.
4. Create evidence-backed recommendations for concepts below threshold or showing repeated misconceptions.
5. Track assignment, opening, reading, completion, and a follow-up assessment. Only then evaluate intervention effectiveness.
6. Parent/admin dashboards can show detailed concept evidence; student UI should show concise, actionable next steps.

### 4.4 Critical-thinking question authoring and delivery

1. AI generates candidate `FIND_ERROR` or `CORRECT_ERROR` items from approved lesson text using the existing shared AI service and question-generation/review pipeline.
2. Each item contains one deliberate, source-grounded error and a clear correction/answer key.
3. The teacher reviews the error, correction, explanation, age appropriateness, concept mapping, and difficulty before approval.
4. Approved items enter the existing question bank and can be selected for quizzes, formative assessments, and exams.
5. Learner answers are stored through the existing question-attempt and assessment-attempt paths. For exams, retain per-question answer detail as a separate prerequisite for reliable concept-level exam analytics.
6. Mastery analysis distinguishes detection, explanation, and correction evidence when available; do not equate a guess with demonstrated understanding.
7. Repeated failure on the same approved concept can contribute to an evidence-backed recommendation and remedial practice.
8. Use the existing question UI and feedback patterns; only add the minimum type-specific input needed (e.g. identify + explain, or corrected answer).

## 5. Safety and quality gates

- Never ask the model to invent a misleading statement without requiring a source-grounded error specification and teacher review.
- Reject an error-analysis question if no single intended error can be pointed to, if the correction is not supported by lesson evidence, or if the generated analysis contains additional unacknowledged errors.
- Keep teacher-only answer fields out of learner DTOs, student queries, exports intended for students, and logs.
- Use stable IDs and workspace/learner scoping in all DAO queries. Do not rely on display names or `learner_default` for real learner identity.
- Ensure exports/backups include all workspace-owned concepts, mappings, question content, and learning records with dependency-safe restore ordering. Do not report success if Room records restore but referenced resources or links do not.
- All state changes and attempt writes must be idempotent; repeated import/restore must not duplicate stable IDs or attempts.
- Store timestamps in a consistent UTC/ISO representation and calculate weekly windows using the configured school timezone/calendar.

## 6. Required test matrix

### Migration and backup
- 26→next migration preserves all existing rows and indexes.
- Fresh database schema matches exported Room schema.
- Full backup export/restore round-trip preserves concepts, links, question approvals, mappings, attempts, and answer details, recommendations, and events.
- Re-import is idempotent and does not duplicate canonical IDs or append duplicate events.
- Workspace ZIP restore excludes device-global data and preserves workspace-owned links without dangling foreign keys.

### Concepts and mapping
- Duplicate extraction creates reviewable duplicate candidates, not duplicate approved concepts.
- Rename does not change concept ID.
- Merge preserves question/assessment/attempt references.
- Draft/unapproved concepts cannot become official mastery dimensions.
- Multi-concept questions produce correct weighted concept evidence.
- Legacy concept tags remain readable and can be reconciled without losing history.

### Exams and analytics
- Per-question answer rows match aggregate count, score, and pass result.
- Partial/incomplete attempts do not count as completed mastery evidence.
- Historical aggregate-only attempts remain visible but are marked as lacking item-level evidence.
- Question mapping edits do not rewrite historical concept snapshots.
- Recommendation thresholds are tested against mixed lesson, exam, and error-analysis evidence.

### Error-analysis questions
- Generated `FIND_ERROR` and `CORRECT_ERROR` items contain one intended error and a source-backed correction.
- Extra/unverifiable errors fail validation or require teacher correction.
- Student UI never exposes the answer key or rationale before submission.
- Teacher can reject/edit/approve/archive; only approved questions are eligible for assessments.
- Attempts are recorded through existing question/assessment flows without a separate challenge-attempt model.

## 7. Implementation order

1. Add stable concept entities, mappings, DAOs, migration, schema export, and backup/restore support.
2. Add repository APIs and pure domain logic for concept identity, mastery evidence, and recommendation lifecycle.
3. Extend AI response contracts and parsing for concept extraction and the two error-analysis question types; retain the shared AI service.
4. Add teacher review and approved-concept mapping workflows.
5. Add per-question exam answer persistence and update exam completion transaction.
6. Connect concept-aware analytics, evidence-backed recommendation history, and parent/admin reports.
7. Complete learner scoring/feedback for the two question types using existing quiz/exam flows.
8. Run focused unit tests, Room migration tests, backup/restore tests, then full unit tests and Android build.

## 8. Reference: Fuben-eki / NUS

The NUS article describes a recurring classroom exercise in which students identify and correct a deliberate error in AI-generated analysis. For this project, adopt only the core question pattern as two ordinary question types (`FIND_ERROR` and `CORRECT_ERROR`). Do not reproduce a separate weekly challenge session or claim to reproduce the study or its measured outcome.

Source: https://news.nus.edu.sg/the-joy-of-learning-nus-educators-reimagine-teaching-with-ai/
