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
