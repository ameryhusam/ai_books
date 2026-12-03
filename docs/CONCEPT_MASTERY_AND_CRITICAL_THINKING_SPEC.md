# Concept Mastery and Error-Analysis Questions — Implementation Contract

Status: active implementation contract aligned with current `main` and the Issue #20 stage-1 branch. The branch is not merged; its tests must pass before the implementation is considered complete.

## Implementation status

Verified on `main` at Room version 28:
- `ConceptEntity` already stores stable workspace-scoped concept records with review state and source evidence.
- `QuestionConceptEntity` already stores reviewed many-to-many question-to-concept mappings.
- `QuestionResponseEntity` already stores per-response concept ID snapshots.
- `TaskType.OBJECTIVES` and `TaskType.CONCEPTS` and their prompt assets already exist, but generic draft approval did not persist a structured learning map.

Added on the unmerged branch `feat/issue-20-stage-1-learning-map`:
- `LearningObjectiveEntity` stores lesson-scoped objectives, measurable performance indicators, cognitive level, source evidence, priority and approval state.
- `ObjectiveConceptEntity` links objectives and existing concepts many-to-many without duplicating concept records.
- Room migration 28→29, DAO persistence, structured JSON contracts/parsing, objective-before-concept generation order, draft approval validation, and backup/restore support.
- Focused parser, Room schema/migration and backup serialization tests have been added. CI is still the authority for whether they pass.

Remaining for the full learning-map and mastery workflow:
- Link questions to approved objectives as well as concepts.
- Build explicit lesson pass membership and the 90% pass policy.
- Connect objective-level diagnostic results to approved remediation resources.
- Add immutable objective snapshots to attempts when objective-question mapping is introduced.
- Complete learner-facing and teacher-facing review workflows and full offline end-to-end coverage.
- Keep recommendation history and critical-thinking grading separate from this first stage.

## 1. Existing baseline verified on main

- Room database version is **28**; the stage-1 branch adds the forward migration to version **29**.
- Concepts and question-to-concept mappings are already normalized in Room; do not create another concept table or duplicate question-concept relation.
- `QuestionEntity.conceptTag` remains a legacy free-text compatibility field, not a stable concept identity.
- `QuestionResponseEntity.conceptIdsSnapshotJson` preserves the concept mapping used for a response at the time it was recorded.
- `TaskType.OBJECTIVES` and `TaskType.CONCEPTS` exist, but on main their generic approval path only changed the draft status; it did not persist objective records or objective-concept links.
- `AssessmentAttemptEntity` stores aggregate score/count/pass/duration data; aggregate attempts alone do not support reliable concept-level exam analysis.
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

## 3. Current Room model and learning-map contract

### 3.1 Existing canonical concepts and question links

- Reuse `ConceptEntity` (`concepts`) as the canonical concept record. It is workspace-scoped and has a stable ID, title, description, source evidence and review state.
- Reuse `QuestionConceptEntity` (`question_concepts`) for the many-to-many relationship between approved questions and approved concepts.
- Reuse `QuestionResponseEntity.conceptIdsSnapshotJson` for the concept IDs that applied when the learner submitted the response.
- Keep `QuestionEntity.conceptTag` only for legacy compatibility and gradual reconciliation. Do not treat it as a canonical foreign key.
- Do not add a second `lesson_concepts` table or another `question_concepts` table.

### 3.2 Lesson objectives and objective-concept mapping

The Issue #20 stage-1 branch adds:

`LearningObjectiveEntity` (`learning_objectives`)
- Stable objective ID and workspace/book/unit/lesson scope.
- Stable objective key, title, description and measurable performance indicator.
- Cognitive level, source evidence and CORE/ENRICHMENT priority.
- DRAFT/APPROVED review state with approval timestamp and actor.
- Unique objective key within the lesson.

`ObjectiveConceptEntity` (`objective_concepts`)
- Workspace ID, objective ID and concept ID.
- Approval timestamp and actor.
- Composite uniqueness prevents duplicate objective-concept links.
- A concept can support multiple objectives, and an objective can be supported by multiple concepts. Existing concept records are reused across lessons where the concept identity is the same.

Approval contract:
1. The teacher reviews and approves the structured objectives draft first.
2. Concept extraction receives the objective keys and returns one or more objective keys for each concept.
3. Concept approval is rejected if the lesson has no approved objectives or if a referenced objective key is missing/unapproved.
4. Existing approved objectives/concepts are not silently overwritten by regenerated content.
5. AI responses remain drafts until the teacher invokes the existing approval workflow.

Question-to-objective mapping is not included in stage 1; it belongs to the next stage. Do not infer it from concept mappings.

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
- Open-text answers for `FIND_ERROR` and `CORRECT_ERROR` use a teacher-review workflow by default; they are not automatically marked wrong merely because they differ textually from `correctAnswer`.
- Manual grading must be available offline. The teacher can inspect the question, learner response, answer key, rationale, source evidence, and rubric, then set awarded marks and feedback.
- AI-assisted grading is an optional action available only in the authorized admin/teacher workspace. It must not run in the learner app or expose provider credentials to learner devices.
- AI grading returns a *suggested* score, rubric breakdown, explanation, and confidence/needs-review flag. It must never publish a final score, change mastery, or trigger recommendations until an authorized teacher explicitly accepts or edits the suggestion.
- The AI request uses the existing shared AI service and includes the question, learner response, approved answer key/rationale, source evidence, rubric, and maximum score. It returns a structured result; the caller validates and stores it. Provider errors remain distinct from invalid grading output.
- The teacher may accept the suggestion, edit the score/feedback, reject it, or grade manually instead. Low-confidence, ambiguous, unsupported, or contradictory responses must be routed to manual review rather than guessed.
- Keep an audit trail for grading mode (MANUAL / AI_ASSISTED), proposed score, final score, rubric breakdown, feedback, grader identity, provider/model/template provenance when AI was used, timestamps, and any teacher override. Do not overwrite the original AI suggestion when a teacher edits it.
- A simple rubric may allocate marks for identifying the error, explaining why it is wrong, and/or supplying the correction. Rubric criteria and weights are defined per question or assessment, and their maximum must equal the question's maximum score.
- Existing automatic exact/normalized scoring remains available for objective/simple answer types. It must not be silently used as final grading for analytical free-text responses.
- AI may generate candidate items from approved lesson text, but generated items remain drafts until teacher review. The teacher verifies that there is one clear error, that the answer key is correct, and that source evidence supports the correction.
- Do not expose `correctAnswer`, `rationale`, or private error metadata to the learner before submission. Reuse the existing question delivery/answer checking boundary.
- No weekly schedule, fixed 20-minute session, staged hint engine, adaptive challenge sequence, or separate challenge attempt table is required in this phase.

### 3.4 Manual and AI-assisted grading

The default authority for open-ended analytical answers is the teacher, not the AI model.

1. New written responses are persisted as `PENDING_REVIEW` when the question is configured for manual/AI-assisted grading. The learner sees a submission confirmation, not a provisional correctness judgment.
2. An authorized teacher/admin opens the response in the workspace and can grade it manually, or request an AI suggestion.
3. AI-assisted grading is performed through the existing shared AI service from the teacher/admin side. It receives only the minimum necessary context: question prompt/type, learner response, approved answer key, rationale, source evidence, rubric, and maximum score.
4. The AI returns a structured proposal, not a final grade. The proposal includes criterion-level marks, total suggested score, concise rationale, feedback draft, confidence/ambiguity indicator, and any unsupported-evidence warning.
5. The teacher can accept, edit, or reject the proposal. Only explicit teacher approval finalizes the grade.
6. If AI is unavailable, the teacher can grade manually. If the answer is ambiguous or the model cannot justify its score from the rubric/source, it must abstain and request manual review.
7. Before finalization, the response must not affect mastery calculations, exam pass/fail decisions, points/badges, or recommendations. After finalization, the approved score and concept snapshot become eligible evidence.
8. Store the original AI proposal separately from the teacher-approved result, including actor, timestamps, model/provider/template provenance, rubric breakdown, override reason when edited, and final feedback.
9. Learners see the final score and teacher-approved feedback only after publication. Never send API keys or privileged provider configuration to student devices.

Suggested grading states: `PENDING_REVIEW`, `AI_SUGGESTED`, `GRADED_MANUAL`, `GRADED_AI_APPROVED`, `RETURNED_FOR_REVIEW`. The persisted state model should be minimal and should not duplicate the existing assessment-attempt lifecycle.

### 3.5 Recommendations and interventions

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

### 4.5 Critical-thinking question authoring and delivery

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
- 28→29 migration preserves all existing rows and creates the lesson objective and objective-concept tables.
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

1. Reuse existing concept entities and question-concept mappings; persist lesson objectives and objective-concept links with migration and backup/restore support.
2. Add repository APIs and pure domain logic for concept identity, mastery evidence, and recommendation lifecycle.
3. Extend AI response contracts and parsing for concept extraction and the two error-analysis question types; retain the shared AI service.
4. Complete teacher review for objectives/concepts, then add approved question-to-objective mappings without duplicating question-concept links.
5. Add per-question exam answer persistence and update exam completion transaction.
6. Connect concept-aware analytics, evidence-backed recommendation history, and parent/admin reports.
7. Complete learner scoring/feedback for the two question types using existing quiz/exam flows.
8. Run focused unit tests, Room migration tests, backup/restore tests, then full unit tests and Android build.

## 8. Reference: Fuben-eki / NUS

The NUS article describes a recurring classroom exercise in which students identify and correct a deliberate error in AI-generated analysis. For this project, adopt only the core question pattern as two ordinary question types (`FIND_ERROR` and `CORRECT_ERROR`). Do not reproduce a separate weekly challenge session or claim to reproduce the study or its measured outcome.

Source: https://news.nus.edu.sg/the-joy-of-learning-nus-educators-reimagine-teaching-with-ai/
