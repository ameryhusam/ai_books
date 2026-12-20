# Implementation roadmap: provider isolation and local workspace

Base: `main` at `8d1e0377afc1c964fb1259f36a5d2178eabb98ed`.
Working branch: `feat/provider-isolation-local-workspace`.

## Non-negotiable decisions

- Gemini and OpenAI are independent providers. Provider selection is explicit; failure in one provider never invokes the other.
- Provider selection is explicit and isolated. The selected profile/model is the first candidate; configured same-provider fallbacks are allowed under bounded, observable rules: Gemini model fallback after three transient attempts and profile failover on quota/key exhaustion; OpenAI-compatible key/profile failover after bounded transient retries or immediately on quota/key errors. No cross-provider fallback.
- OpenAI remains independently selectable/testable and owns its own model, key, retry, and error policy.
- Legacy fixed-page PDF-slicing UI (`PdfBookSplitterDialog` / `createWorkspaceFromPdfSplits`) is retired. **Approved decision (2026-12-20)**: the book-to-images rendering pipeline (`PdfBookSplitter.splitApprovedBookFromDatabase` -> canonical page PNGs), PDF reading, OCR/text extraction, source attachment, and workspace indexing remain active and supported.
- Local workspace is the source for discovering grade/subject/book/lesson metadata. No persistent lesson JSON snapshot is introduced in this work.

## Phase 0 — Baseline and dependency inventory (P0)

- Confirm branch/base and inspect current provider, workspace, PDF, Room, backup, and test contracts.
- Record all call sites and tests before removing dependencies.
- Do not change Room schema or delete persisted data in this phase.

Exit criteria:
- Current compile/test baseline is recorded from an actual local Gradle run.
- A dependency map identifies provider routing and every PDF splitter call site.

## Phase 1 — Provider isolation (P0)

- Add/retain one explicit selected-provider setting using the existing settings persistence pattern.
- Route each generation request to exactly one provider implementation.
- Gemini: keep key/model candidate iteration inside Gemini only; classify 401/403, 429 quota vs rate-limit, 5xx, network and invalid-request failures; use bounded exponential backoff with jitter and Retry-After; enforce one quota reservation per actual HTTP dispatch.
- OpenAI: separate implementation and settings/test connection path; no Gemini key/model state is read by it.
- A provider switch affects new requests only; in-flight requests retain their selected provider.
- Preserve prompt-template instructions/version, database-derived response contracts for persisted records, attachment semantics and provenance. Legacy template schema/mapping fields must not override the current Room-derived contract.

Exit criteria:
- Tests prove Gemini failure never dispatches OpenAI and vice versa.
- Tests prove the selected provider is never crossed, selected profile/model are attempted first, Gemini fallback order is deterministic, and profile/key failover occurs only for the documented failure classes.
- Test-connection action tests only the selected profile/provider.
- No secrets appear in logs or error messages.

## Phase 1 implementation status — source changes committed; validation pending

Implemented on `feat/provider-isolation-local-workspace`:

- Added a persisted default provider selection (`GEMINI` by default) separate from provider profiles.
- Added a Settings selector for the default provider.
- Captured the selected provider in each generation request. A provider change affects subsequent requests; an in-flight request keeps its captured selection.
- Filtered active provider profiles before generation. Gemini requests can only use Gemini profiles and OpenAI requests can only use OpenAI-compatible profiles.
- Restricted PDF attachment preparation to the selected provider's supported path: native PDF for Gemini; rendered page images for OpenAI-compatible endpoints.
- Added `ProviderRoutingPolicy.orderedProfiles()` and selected-model-first candidate construction for configured same-provider Gemini fallback. OpenAI-compatible model stays fixed while eligible API profiles/keys can fail over.
- Current runtime behavior: Gemini retries each configured model up to three actual dispatches for transient overload/rate-limit/server/network failures, then advances to the next configured Gemini model. Model cooldown is process-local and keyed by profile + model. Confirmed quota exhaustion marks the profile quota-exhausted until its configured quota day resets, then moves to the next enabled Gemini profile. OpenAI-compatible calls retry transient failures up to three dispatches, then move to the next enabled same-provider key/profile; quota exhaustion and invalid credentials skip the current profile.
- Transient non-429 failures use bounded exponential backoff with jitter; every actual dispatch reserves its own request slot.
- Added tests for provider isolation, strict-model behavior, persistence of the selected provider, and model-scoped Gemini cooldown.
- Added the missing `MessageDigest` import in `AiGenerationService.kt`.

Validation limitations:
- Source changes and call-site wiring were inspected through the repository.
- A local clone/build attempt could not start because this execution environment could not resolve `github.com`; Java 21 is available, but Gradle is not installed in the environment. The feature-branch CI run (`45713201220`) failed in approximately four seconds with no recorded steps and no retrievable job log (`BlobNotFound`), so there is no evidence that a runner or Gradle started. This is an infrastructure/runner failure signal, not a confirmed Kotlin compilation failure.
- The CI workflow has been updated to run on pushes to `main` and `feat/**` branches, and on pull requests targeting `main`. No completed workflow result has been observed yet, so no Gradle result or APK is claimed.
- Before declaring Phase 1 complete, run `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, and `:app:assembleDebug` in an Android/Gradle environment. Resolve any compiler/test failures before beginning Phase 2.



**Current policy clarification (2026-11-27):** `AiGenerationService.execute(AiExecutionRequest)` is the task-neutral provider execution entry point. `generate(lesson, task, ...)` remains a compatibility adapter. The service returns raw provider content; feature layers own JSON/domain validation, mapping, persistence and UI delivery. Same-provider retries/failover follow the policy in this roadmap; cross-provider fallback is prohibited.
## Phase 2 — Book-to-images pipeline & legacy UI retirement (P0 — Approved)

- **Approved policy update (2026-12-20)**: Rely on splitting/rendering approved books into canonical page images (`PdfBookSplitter.splitApprovedBookFromDatabase` -> PNG pages per book/part in Room-indexed workspace storage).
- Legacy fixed-page PDF-slicing UI (`PdfBookSplitterDialog`), `PdfSplitterUiState`, and `createWorkspaceFromPdfSplits()` remain retired so intake always flows through Room-first review and approval.
- Keep PDF open/read, book-to-images rendering, original-PDF attachment, OCR/text extraction, and source references.
- No Room migration is required for this policy decision.

Exit criteria:
- No legacy fixed-page PDF-slicing UI entry point remains active.
- Approved books convert reliably into canonical page images linked in Room.
- Existing PDF reading, image rendering, and attachment tests pass.

## Phase 3 — Local workspace scanner and curriculum index (P1)

- Scan user-selected local workspace directories through Android Storage Access Framework; do not assume arbitrary filesystem paths.
- Discover existing grade/subject/book structures and canonical index/manifest files.
- Resolve metadata by priority: explicit metadata, folder structure, index/manifest, then content/OCR inference; ask for confirmation when ambiguous.
- Build/update the existing workspace index and reuse current entities/repositories where possible.
- Track file identity/metadata and changed files; avoid duplicate imports and destructive overwrite.
- Keep ZIP import compatibility unless explicitly retired in a separate decision.

Exit criteria:
- Existing local workspace can be scanned without PDF splitting.
- Grade/subject/book/lesson index is reproducible and validates file references.
- Re-scan is idempotent and preserves user data.

## Phase 4 — Regression, migration and release validation (P1)

- Run unit tests, Room migration tests from supported historical versions, backup round-trip tests, and provider contract tests.
- Run `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, and `:app:assembleDebug`.
- Inspect APK output and document remaining limitations.

## Explicitly deferred

- Persistent lesson JSON snapshots.
- Automatic cross-provider fallback.
- New Room tables unless the existing schema cannot represent a demonstrated requirement.
- Reworking curriculum content extraction beyond what is necessary for local workspace indexing.
- New AI features unrelated to provider isolation and workspace discovery.
