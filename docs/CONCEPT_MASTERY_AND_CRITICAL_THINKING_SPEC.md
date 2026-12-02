# Concept Mastery and Critical-Thinking Challenge — Implementation Contract

Status: implementation specification for `feat/lesson-concepts-critical-thinking-cycle`. This document does not claim that the feature is implemented.

## 1. Existing baseline verified on main

- Room database version is **26**. New schema work must be a forward migration from 26; older notes referring to version 19 are stale.
- `TaskType.CONCEPTS`, the concept-extraction prompt asset, and the shared AI execution path already exist.
- `QuestionEntity.conceptTag` is a legacy free-text field. It is not a stable concept identity or a safe relational link.
- `ConceptMasteryEngine` currently derives summaries from question tags and question attempts.
- `AssessmentAttemptEntity` stores aggregate score/count/pass/duration data. It does not persist a normalized per-question answer record, so aggregate attempts cannot support reliable concept-level exam analysis by themselves.
- README explicitly states that concepts are not normalized into stable relational IDs.
- Existing question review and approval must remain in force. AI output must not be inserted into official questions or published challenge content before human approval.

## 2. Design principles

1. Room remains the source of truth for structured concepts, mappings, review state, assessment answers, challenge attempts, and recommendation history.
2. Lesson text already stored in `lesson_texts` is the source for extraction. Do not duplicate full lesson text into concept rows.
3. A concept is scoped to a workspace, book, unit, and lesson and has an immutable stable ID. Display names are not IDs.
4. AI extraction creates drafts only. A teacher reviews, edits, merges duplicates, and approves. Only approved concepts can be mapped into official assessment content or used as canonical mastery dimensions.
5. Preserve `conceptTag` as a backward-compatibility hint. New mappings use IDs and can support many-to-many relationships.
6. Keep existing question attempts and assessment attempts readable. Add detailed records alongside them; do not destructively reinterpret historical aggregates.
7. Recommendation generation must be evidence-backed and auditable. A recommendation is not considered an intervention until assigned, and an intervention is not considered effective until a follow-up measurement exists.
8. Challenge content is not a normal quiz question. It is a structured critical-thinking activity with a hidden correction and a staged hint sequence.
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

### 3.3 Fuben-eki-style challenge lifecycle

`critical_thinking_challenges`
- challenge ID, workspace/book/unit/lesson, title/instructions, source pages, concept IDs
- difficulty level, estimated duration (default 20 minutes), scheduled week/date or assignment window
- AI provider/model/template provenance and source text hash
- `flawed_analysis` (student-visible), `intended_error` (teacher-only), `corrected_analysis` (teacher-only until reveal), `error_explanation`, evidence/ground-truth references
- staged hints JSON (ordered, progressively more explicit), scoring rubric JSON (analysis, verification, reasoning, correction)
- status DRAFT / NEEDS_REVIEW / APPROVED / PUBLISHED / ARCHIVED
- reviewed_by/reviewed_at and published_at.
- The intended error and correction must never be sent to the learner UI before an attempt/reveal policy permits it.

`critical_thinking_attempts`
- challenge ID, workspace ID, learner ID, started/completed timestamps, elapsed seconds
- learner's identified error, explanation, proposed correction
- separate rubric scores for detecting, explaining, verifying, and correcting
- hint count/level, reveal state, difficulty, result, feedback, attempt number.
- Link each attempt to concept IDs through a child table or immutable concept snapshot.

`critical_thinking_hint_events`
- attempt ID, hint index, timestamp, hint shown; append-only audit of staged help.

Weekly delivery should use a configurable assignment/window, not hard-code Friday. The existing school calendar may default the activity to the weekly assessment day, but the teacher/admin must be able to change the day and cohort. A 20-minute duration is a default target and not a forced timeout. Difficulty advances based on demonstrated performance, not merely the number of completed weeks.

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

### 4.4 Critical-thinking challenge authoring and delivery
1. AI receives approved lesson content and generates exactly one intentional, explainable factual/logical error in an otherwise sound analysis.
2. The AI response must include the visible flawed analysis, private intended error, corrected version, explanation, supporting source evidence, progressive hints, difficulty, concept IDs, and rubric.
3. Automated validation checks structure, exactly-one-error claims, and evidence coverage; these checks are not a substitute for teacher review.
4. Teacher verifies the error is real, singular, age-appropriate, and supported by the source, then approves/publishes.
5. Learner sees only the challenge and first instruction. The answer and intended error remain hidden.
6. Hints unlock progressively on learner request or configured inactivity/teacher policy. Do not expose all hints at once.
7. Student submits detection, reasoning, verification, and correction. Record hint use and time.
8. Reveal the correction only after submission or explicit teacher reveal. Give feedback across the rubric.
9. Adapt the next challenge difficulty using rubric evidence and hint dependence. A single score should not determine advancement.
10. Feed the resulting concept evidence into mastery and recommendation logic, but retain its distinct assessment modality.

## 5. Safety and quality gates

- Never ask the model to invent a misleading statement without requiring a source-grounded error specification and teacher review.
- Reject a challenge if no single intended error can be pointed to, if the correction is not supported by lesson evidence, or if the generated analysis contains additional unacknowledged errors.
- Keep teacher-only answer fields out of learner DTOs, student queries, exports intended for students, and logs.
- Use stable IDs and workspace/learner scoping in all DAO queries. Do not rely on display names or `learner_default` for real learner identity.
- Ensure exports/backups include all workspace-owned concepts, mappings, challenge content, and learning records with dependency-safe restore ordering. Do not report success if Room records restore but referenced resources or links do not.
- All state changes and attempt writes must be idempotent; repeated import/restore must not duplicate stable IDs or attempts.
- Store timestamps in a consistent UTC/ISO representation and calculate weekly windows using the configured school timezone/calendar.

## 6. Required test matrix

### Migration and backup
- 26→next migration preserves all existing rows and indexes.
- Fresh database schema matches exported Room schema.
- Full backup export/restore round-trip preserves concepts, links, challenge assignments, attempts, answer details, recommendations, and events.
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
- Recommendation thresholds are tested against mixed lesson, exam, and challenge evidence.

### Critical-thinking
- Generated challenge has one declared error and a source-backed correction.
- Extra/unverifiable errors fail validation or require teacher correction.
- Student APIs/UI never expose correction or private error metadata before reveal.
- Hints appear in order and each reveal is logged once.
- Timer is advisory/default 20 minutes and survives app pause/restart.
- Difficulty progression uses rubric scores and hint usage; weak performance does not force escalation.
- Teacher can reject/edit/approve/archive and learner sees only published challenges.
- Attempt persistence is idempotent and scoped by learner + challenge + attempt number.

## 7. Implementation order

1. Add entities, DAOs, migration, schema export, and backup/restore support.
2. Add repository APIs and pure domain logic for concept identity, mastery evidence, and recommendation lifecycle.
3. Extend AI response contracts and parsing for concept extraction and challenge generation; retain the shared AI service.
4. Add teacher review/mapping workflows for concepts and challenges.
5. Add exam answer-detail persistence and update exam completion transaction.
6. Connect concept-aware analytics, recommendation history, and parent/admin reports.
7. Add learner challenge session, hint progression, feedback, and weekly assignment delivery.
8. Run focused unit tests, Room migration tests, backup/restore tests, then full unit tests and Android build.

## 8. Reference: Fuben-eki / NUS

The NUS article describes students spending 20 minutes each week reviewing an analysis containing one mistake, explaining why it is misleading, correcting it, and reviewing other analyses; the mistakes become subtler over time. It reports that 55% of project teams documented their AI-output checking process, compared with 18% the previous year. This product should adapt the pedagogy, not claim to reproduce the study or its measured outcome.

Source: https://news.nus.edu.sg/the-joy-of-learning-nus-educators-reimagine-teaching-with-ai/
