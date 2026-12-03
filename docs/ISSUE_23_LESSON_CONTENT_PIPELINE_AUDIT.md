# Issue #23 — Lesson Content Pipeline: Baseline Audit

Date: 2026-12-03
Base implementation inspected: `main` at `6a57643619ecdbde6d23f0d6b7c0534fb0c1946b`
Working branch: `feat/issue-23-lesson-content-pipeline`
Depends on the unmerged learning-map work in PR #20.

## Verified existing capabilities

### Generation orchestration
- Generation Studio already has single-lesson and bulk modes, plus GENERATE / UPDATE / REVIEW operation concepts.
- The existing audit document says REVIEW routes through `CONTENT_REVIEW`, while generation outputs are persisted as drafts.
- A prompt registry entry and prompt asset already exist for `CONTENT_REVIEW`.
- Bulk generation has a dependency-oriented order, but durable resumable work-item state and full stale-version protection were previously identified as incomplete.

### Learning map
- PR #20 adds persistent lesson objectives and objective-concept relations.
- It does not yet link questions to objectives or complete the mastery/pass workflow.
- Keep all AI output in draft state until teacher approval.

### Interactive lesson JSON
- `InteractiveLessonParser` already parses the `INTERACTIVE_LESSON` JSON contract into a typed model.
- The current parser accepts unknown JSON keys and does not enforce a robust explicit schema-version migration policy. This needs tightening before the format becomes a public interchange contract.
- Interactive lesson content is stored as a draft artifact and is rendered through the native learner study UI.
- The current typed model includes lesson title/objective/introduction/sections/checkpoints/key points/summary/book-question IDs.
- A full-backup JSON contains lesson text and draft records, but that is not equivalent to a standalone portable interactive-lesson JSON export/import.

### HTML and interactive packages
- `InteractivePackageImporter` accepts standalone HTML and ZIP bundles, stages versions locally, validates archive paths/extensions/sizes and produces a security inspection report.
- `InteractivePackageWebView` renders imported/local HTML in a WebView with file/content access disabled and mixed content blocked; JavaScript is enabled for the existing interactive bridge.
- `InteractiveBundleBuilder` generates a JSON + JS + HTML package for `InteractiveActivityModel` activities.
- This is real HTML rendering support, but it is currently a separate interactive-package/activity path. It does not prove that the typed `INTERACTIVE_LESSON` explanatory lesson can be exported/imported as a standalone JSON artifact or rendered as HTML through the same canonical pipeline.
- Do not route arbitrary AI HTML directly into the privileged bridge. Prefer typed JSON components rendered by the app. Imported HTML remains untrusted and must be isolated and security-reviewed.

### Question duplication
- `QuestionBankService.saveQuestionsWithConceptTags` computes/uses a normalized fingerprint and deduplicates within the same source class (e.g. book-extracted vs AI-generated).
- The inspected implementation does not establish semantic similarity detection across differently worded questions. Existing behavior must be preserved; improve it with a candidate-warning workflow, not silent destructive deletion.
- Exact duplicate and semantic near-duplicate are different cases. Similarity should be scoped by lesson and compared using prompt + normalized options/answer where appropriate, while preserving legitimate questions that test different objectives or cognitive levels.

### Incremental update
- Draft and lesson-text records carry version/provenance fields and the Studio exposes UPDATE.
- The prior audit explicitly flags stale-version / compare-and-swap guarantees as not fully proven. Updating must create a new revision and leave the currently approved/published revision available until the replacement is explicitly approved and published.

## CI baseline observed on PR #20

Workflow run: https://github.com/ameryhusam/ai_books/actions/runs/47147064135
- `:app:testDebugUnitTest`: failed; 301 tests ran, 3 failed.
- Failing tests reported:
  - `BookRegistrationScreenUiTest.compactPhoneLayoutShowsRegistrationSummaryAll4QualityOptionsGroupedMetadataAndConflictFix`
  - `UserLinksLibraryAndStudyUiTest.repositoryMigratesLegacyPrefsToRoomUserAccountsAndLinksAndRoundTripsBackup`
  - `UserLinksLibraryAndStudyUiTest.studentStudyDialogShowsPageViewerAlongsideInteractiveLessonAndTogglesCleanly`
- `:app:assembleDebug`: succeeded.
- The failures appear in tests outside the files changed in PR #20, but this alone does not prove they predate the branch. Establish a main-branch baseline before classifying them as pre-existing. Do not suppress or weaken assertions without identifying the cause.

## Implementation decisions

1. Use one Master Prompt / orchestration contract for shared lesson context and quality criteria, then specialized stage prompts:
   - `LEARNING_MAP`: objectives, concepts, evidence and relationships.
   - `LESSON_CONTENT`: explanation, worked examples and educational activities.
   - `QUESTION_BANK`: questions, answer keys, rationales, scoring rubrics and objective/concept links.
   - `CONTENT_REVIEW`: an independent audit report.
2. Each stage receives validated outputs and stable IDs from prior stages. Do not regenerate approved upstream records unnecessarily.
3. AI review is advisory and produces a separate structured report. It never changes approval state. Teacher/admin approval remains the publication gate.
4. Partial updates create a new revision for only the selected artifact family. Preserve prior versions and published output until the new revision passes validation and human approval.
5. Duplicate detection has two layers:
   - Exact normalized fingerprint: deterministic blocking or explicit merge/skip handling.
   - Near-duplicate similarity: candidate warning with explanation and teacher decision; never auto-delete.
6. Define a standalone, versioned interactive lesson JSON interchange format with stable IDs, schema validation, asset manifest, relative asset paths and hashes. Import into staging first; validate all references and compatibility before saving.
7. Reuse the existing HTML package/WebView infrastructure where appropriate, but explicitly separate:
   - typed interactive lesson JSON renderer;
   - imported HTML/ZIP package viewer;
   - interactive activity package builder.
8. Keep the shared AI transport service task-neutral. Task adapters own prompt construction, parsing, validation and persistence.

## Next work sequence

1. Reproduce/classify the three CI failures against the main baseline.
2. Audit update/version persistence and the exact review-report provenance path.
3. Add the orchestration contracts and typed JSON response schemas; wire only after parser and domain validation exist.
4. Add standalone interactive lesson JSON export/import with round-trip and compatibility tests.
5. Add candidate near-duplicate detection without breaking existing source-aware exact deduplication.
6. Add safe rendering of the typed interactive lesson through the existing offline presentation layer.
7. Complete tests for AI review vs teacher approval, update rollback/published revision retention, offline JSON round-trip, RTL rendering and package security.
## Verified follow-up implementation on PR #24

After the baseline audit, the branch was extended with the following changes:

- The CONTENT_REVIEW blueprint now declares a strict JSON response schema with a versioned report identity, bounded verdict values, evidence-bearing findings, objective/concept coverage entries, strengths, unresolved questions and limitations.
- The review prompt now requires JSON only, forbids invented references and unsupported numeric scores, distinguishes unverified claims from confirmed errors, and explicitly states that a clean report is not teacher approval or publication permission.
- EduMiniRepository.generateContent now selects the built-in review schema for CONTENT_REVIEW, forces JSON response mode and disables editable response-field mapping for this contract. The existing schema/output validator therefore rejects malformed review responses and records validation issues rather than silently adapting them.
- Bulk authoring now passes the available objective and concept map context to explanation, summary, vocabulary, worked examples, lesson review, difficulty adaptation, questions, interactive lessons, activities, assessment and remediation. Concept extraction continues to receive objective context. This is context propagation, not a claim that the map is approved; teacher approval remains separate.
- Added ContentReviewContractTest for schema validity, valid structured reports, rejection of an approval-like verdict, malformed Markdown and unknown fields.

### Current validation caveat

The prior Android CI run on 6602e8582f913e45fb2ac81c53c97ddf86a598cb completed with 308 tests and the same three failures listed above; the Debug APK build succeeded. The corresponding test source files on the PR branch are byte-identical to main, but this does not prove the failures are pre-existing because implementation dependencies (including repository/backup code) differ. A full Android test run on the main baseline is still required before classification.

Do not mark this issue complete based on this follow-up slice. The master orchestration contract, lifecycle/revision safety, semantic duplicate candidate flow, complete portable asset manifest/reference remapping, typed offline renderer and end-to-end acceptance tests remain open.


## Verified continuation work on PR #24

### Shared learning-map context
- Added `LearningMapContextBuilder` as the single routing policy for learning-map context.
- Single-lesson generation now loads the latest lesson-scoped OBJECTIVES and CONCEPTS draft artifacts from Room before dispatching downstream generation.
- Bulk generation now uses the same builder. CONCEPTS receives objective context; downstream lesson-content tasks and CONTENT_REVIEW receive available objective and concept context.
- The context is explicitly described as available draft material, not teacher-approved material. Tests cover concept extraction, downstream authoring, independent review and unrelated task isolation.

### Review-report provenance
- Added an app-owned `reviewedArtifact` object to the structured review-report contract. It records the reviewed task ID, saved draft ID/version when identifiable, and SHA-256 of the exact content submitted for review.
- The application attaches this object after provider output validation. The prompt tells the model not to invent or emit database identifiers.
- If the reviewed text is not tied to a saved draft, the report records an empty draft ID and version 0 while preserving the exact content hash. This avoids falsely claiming a saved revision exists.
- Added tests for persisted-draft linkage, unsaved edited text, hash integrity and invalid report rejection. No Room migration was needed for this report-embedded provenance.

### CI failure diagnosis and test corrections
- On commit `bbe7eb85e38de62d8713d3c9617168a7159d9c23`, Android CI completed 315 tests with the same three failures; the CONTENT_REVIEW task-ID fixture was corrected from the enum name to the canonical task ID.
- JUnit XML identified the other failures precisely:
  - The legacy parent-link test used a SharedPreferences key/value shape that production code does not write or read. The fixture now uses `links_parent_local` with a JSON string, matching the repository's actual persisted contract.
  - The study dialog test used stale tag `study_tab_1`; production exposes `student_study_tab_1`. The test now targets the current tag.
  - The grouped secondary-grade heading was below the dropdown viewport. The test now scrolls the menu item into view before asserting visibility; the visibility assertion is retained rather than weakened.
- The test files and relevant UI components were byte-identical between main and this branch before the corrections. The legacy migration method was also identical. These comparisons explain the observed mismatches but do not replace a full test run against main. No main-branch workflow dispatch capability was available through the connected GitHub actions, so the baseline remains formally unverified.

### Current verification
- New tests cover the shared learning-map context builder and review-report provenance linker.
- Latest changes have triggered a fresh CI cycle; record the final run IDs and outcomes here only after all four workflows complete.
- PR #24 remains Draft and Issue #23 remains open. The remaining work includes revision compare-and-swap protection, semantic near-duplicate candidate review, import-time cross-workspace question-reference validation, safe typed offline lesson rendering, orchestration/resumability, and end-to-end acceptance coverage.


### Draft revision compare-and-swap
- `persistDraft` now accepts an optional expected latest version and checks it inside a Room transaction, serialized by a repository mutex.
- Single and bulk Studio generation pass the version observed before dispatch. If another writer saves a newer revision while AI is running, the late response is rejected rather than being persisted as if it were current.
- Added a repository integration assertion that a matching expected version advances the revision and a stale expected version throws `StaleDraftRevisionException`.
- This guard is wired to the primary single/bulk Studio authoring paths. Other legacy/manual callers that omit `expectedLatestVersion` retain the compatibility behavior and should be audited before being treated as concurrency-safe.


### Typed lesson validation and semantic question candidates
- Tightened `InteractiveLessonParser`: it validates schemaVersion when present, rejects unknown nested section/checkpoint keys, rejects invalid checkpoint option sets, rejects duplicate question references and non-string list values, while retaining a legacy path for older drafts that omitted schemaVersion.
- New generation prompts and the provider schema now require integer `schemaVersion = 1`. Standalone exchange JSON remains independently versioned and strict.
- The typed lesson continues to render through the app's native Compose learner UI from local draft data; this is the offline typed renderer. It remains deliberately separate from imported HTML/ZIP packages and their isolated WebView.
- Added `QuestionReviewContextBuilder` to supply only same-lesson bank records (stable existing IDs, prompt/options/answer, concept, difficulty and source metadata) to CONTENT_REVIEW when reviewing a question draft.
- The review prompt now instructs the model to return candidate question ordinals as `draft-question-NNN`, pair them only with exact existing bank IDs, explain semantic similarities and meaningful differences, and leave merge/keep decisions to the teacher. No question is automatically removed or merged.
- Tests cover lesson scoping and context content. A dedicated teacher-facing structured report panel and explicit accept/reject actions for individual duplicate candidates are still not complete; the JSON report remains advisory.


### Central stage planning and teacher-facing review presentation
- Added `LessonAuthoringOrchestrator` as the canonical plan for full lesson authoring and question-bank prerequisites. It preserves the existing source-question extraction stage and orders learning-map creation before dependent content.
- Generation Studio now consumes that shared plan instead of maintaining a second inline task list. The orchestrator defines ordering/dependency metadata; durable resumable work-item state is still outstanding.
- Added a structured CONTENT_REVIEW preview in Studio. It renders verdict, findings with evidence/rationale/recommendation, coverage, question alignment, strengths, limitations and duplicate candidates.
- When the report points to a saved draft, the preview resolves the exact task + draft ID + version and provides an action to reopen that reviewed draft. This keeps the report advisory and returns the teacher to the source content for correction.
- Added parser tests for the review preview. Per-candidate accept/reject decisions are not yet persisted; the teacher must still decide manually and no automatic merge/delete occurs.
