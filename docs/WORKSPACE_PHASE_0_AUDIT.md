# Phase 0 — Workspace and Curriculum Catalog Audit

**Branch:** `feat/workspace-catalog-path-contract`  
**Audited revision:** `9a9138a3f47706533d382a1b3ccb84dd35b7af6f`  
**Scope:** Room curriculum catalog, canonical book identity, PDF intake/rendering, Workspace binding/import/export, and all legacy file-based index consumers.  
**Status:** Inventory recorded; Phase 0 is complete as an audit artifact, while Phase 1 implementation remains in progress.

## 1. Authoritative product contract

The canonical logical book path is:

`<gradeKey>/<editionKey>/<subjectKey>/[<componentKey>/]<partKey>`

Examples:

- `G07/2026/SCI/P01`
- `G07/2026/SCI/BOTH`
- `G07/2026/ENG/COURSE/P01`
- `G07/2026/ENG/WORKBOOK/P01`
- `G07/2026/ARAB/P01`

Rules:

1. `editionKey` is the publication year entered by the reviewer (four digits, ASCII-normalized); it is not inferred by AI and is not an academic-year key.
2. The component segment is optional. Arabic has no synthetic `COURSE` component.
3. `BOTH` identifies one merged source PDF. P01/P02 unit assignment belongs to Room; it does not create P01/P02 image folders.
4. Room is the sole source of truth for book identity, index, units, lessons, page ranges, and part assignments.
5. Workspace is a portable image-file store. Per book it contains only `images/cover.png` (optional) and numbered page images `images/1.png`, `images/2.png`, etc.
6. PDF page 1 is the optional cover. PDF page 2 maps to image 1, page 3 to image 2. Missing cover or a missing numbered image must never shift later numbering.
7. No Room row is created per image. Image paths are derived from `BookEntity.relativePath` and the physical PDF page number.
8. Whole-book PDF is an intake/preprocessing input. It is not a permanent Workspace asset. Do not preserve lesson-PDF/TXT/extraction-sidecar trees as a second content store.
9. ZIP export/import and direct binding must preserve the canonical relative path and image tree. No `index.json` or `book_manifest.json` is required in Workspace.

## 2. Component inventory and decisions

| Component | Current responsibility observed | Decision |
|---|---|---|
| `EduMiniDatabase.kt` | Room entities, DAOs, database declaration; version 22 | Keep as persistence authority; audit entities/DAO for redundant file-index metadata and stale legacy fallbacks |
| `CurriculumCatalogStore.kt` | Room-backed curriculum catalog access and path parsing | Keep; ensure it delegates to the canonical path contract |
| `WorkspacePathContract.kt` | Normalize/parse canonical grade/year/subject/optional-component/part path; PDF image numbering | Keep as the single path contract |
| `RoomBookIndexProjection.kt` | Canonical identity plus JSON index/manifest serialization and image path projection | Split responsibilities: retain identity + image path projection; remove file-based index/manifest serialization after all consumers are removed |
| `BookIndexIntakeWorkflow.kt` | Intake draft, page coordinate and approval validation | Keep; Room projection is the persistence target |
| `BookIndexDraftEditor.kt` | Merge/review draft edits | Keep; ensure reviewer-edited edition and assignments are preserved |
| `BookMetadataMapper.kt` | Grade/subject/component key normalization and built-in metadata | Keep; no external/legacy indexer dependency |
| `PdfBookSplitter.kt` | PDF staging, page-range slicing into lesson PDFs/TXT/metadata, plus page image rendering | Simplify to intake validation and image rendering only; remove lesson file generation and PDFBox slicing dependencies after caller migration |
| `PdfTextExtractor.kt` | Extracts text from PDF | Retain only if AI TOC intake or generation has a live caller; otherwise remove after reference audit |
| `WorkspaceImporter.kt` | ZIP extraction, validates JSON index/manifest, parses lessons and resolves PDF/TXT paths, persists imported records | Replace with image-only archive importer that validates canonical paths and image files, and binds catalog metadata from Room/explicit catalog import; no JSON index parsing |
| `WorkspaceExporter.kt` | Legacy full backup serialization plus workspace ZIP export | Separate app backup from Workspace image ZIP. Workspace ZIP exports only canonical image paths; keep non-Workspace backup only if product backup flow still requires it |
| `DirectWorkspaceBinder.kt` | SAF/local scan, index/manifest parsing, PDF checks, Room binding | Replace JSON/PDF discovery with image-only folder validation and canonical path matching; no inferred metadata from filenames |
| `WorkspaceContractValidator.kt` | Validates index/manifest schema, part assignment, lesson PDFs and page ranges | Replace with path/image-tree validator; index/lesson semantic validation belongs to Room intake validation |
| `EduMiniRepository.kt` | Coordinates intake, Room persistence, staged JSON files, splitter, import/export, lesson PDF generation | Refactor to persist approved index in Room, render images under canonical path, and export/import image Workspace only |
| `BookIndexPromptRegistry.kt` | AI discovery prompts plus schemas for index.json and book_manifest.json | Keep AI extraction prompt/schema for Room-shaped response; remove Workspace file schema definitions and paths |
| `BookIndexReviewDialog/Screen/MetadataCards/StructureCards` | Reviewer UI for extracted and editable index | Keep; ensure approval persists to Room and selected edition is reviewer-owned |
| `LessonPdfViewer`, `StudentStudyDialog`, `StudioScreen`, generation PDF attachment helpers | Consume `LessonRef.pdfPath` and lesson PDFs | Migration dependency: move lesson display/generation source to page-image ranges or a temporary on-demand PDF assembled outside Workspace; do not delete PDF fields before consumers are migrated |
| `Workspace Quick Tests` and index pipeline tests | Include JSON/manifest/PDF-centric legacy assumptions | Replace/add tests for Room-first catalog and image-only Workspace contract |

## 3. Confirmed legacy coupling found

The audited source still has these direct couplings to the retired file-based contract:

- `PdfBookSplitter.kt` writes per-lesson `.pdf`, `.txt`, and `.extraction.json` files in addition to page images.
- `RoomBookIndexProjection.kt` serializes Room data to `index.json` and `book_manifest.json`.
- `EduMiniRepository.kt` stages and validates those JSON files during book approval and uses lesson PDF paths downstream.
- `WorkspaceImporter.kt` requires `index.json`, reads `book_manifest.json`, resolves lesson PDFs/TXT/HTML, and maps those files into Room.
- `DirectWorkspaceBinder.kt` scans for JSON index/manifest and validates lesson PDF availability.
- `WorkspaceContractValidator.kt` requires index/manifest schemas, assignment evidence and lesson PDF files.
- `BookIndexPromptRegistry.kt` still publishes JSON file paths and schemas as Workspace artifacts.
- README and Workspace design documents still describe JSON manifests and lesson PDFs as Workspace assets.
- Student study and Studio/generation code consume `LessonRef.pdfPath`; this is a real runtime dependency and must be migrated before deleting the field or PDF rendering/attachment functionality.

These findings mean that changing only the splitter output would leave the app unable to import, bind, display or generate from its lesson content. The migration must update the complete producer/consumer chain.

## 4. Room schema finding

The source declares Room database version **22**, but the schema directory at the audited revision contains only:

- `app/schemas/com.example.data.local.EduMiniDatabase/17.json`
- `app/schemas/com.example.data.local.EduMiniDatabase/19.json`

There is no committed `22.json` at the audited revision. Therefore schema 22 is not yet reproducibly captured in source control. Generate it from the actual Room compiler output after the entity/DAO contract is finalized; do not hand-author it.

The current PR removes migration-chain code and old migration tests in favor of the explicitly chosen fresh-schema development approach. Preserve this only with a clear product warning that destructive fallback erases local DB data. Do not add historical migrations merely to recreate obsolete development versions.

## 5. Specific contract inconsistencies to resolve

1. `RoomBookIndexProjection` emits/normalizes assignment-source values differently from the validator's accepted values. The reviewer is a valid assignment source and must be represented consistently in Room, response contract, and UI.
2. `coverPath` currently stores an absolute filesystem path while page-image paths are derived as relative paths. This is a transitional UI compatibility field, not the canonical reference. Replace it with a relative path or resolve the path through the Workspace root before final completion.
3. Legacy importer/binder fallback paths still accept multiple historical locations and aliases. Remove them from the final path after the image-only importer/binder is proven.
4. Existing tests assert index/manifest and lesson-PDF package behavior. Those tests must be rewritten rather than weakened or left testing a retired contract.
5. ZIP import/export and direct SAF binding must not invent missing metadata from folder names beyond the explicit canonical path segments; ambiguous component/part assignment must be rejected for review.

## 6. Phase 0 exit criteria

- [x] Record authoritative Workspace and Room contract.
- [x] Inventory current persistence, intake, splitting, import/export, binder, validator, UI and generation consumers.
- [x] Identify legacy file-based dependencies and migration order.
- [x] Record missing Room schema artifact and schema risk.
- [x] Record contract inconsistencies that Phase 1 must resolve.
- [ ] Verify every runtime reference after Phase 1 migration; this is a Phase 1 exit gate, not an audit-only claim.

## 7. Phase 1 implementation sequence

1. Finalize Room entities and index approval persistence as the only catalog write path.
2. Simplify PDF processing to validate the source and render the optional cover and numbered page images.
3. Introduce one image-only Workspace validator, importer, exporter and direct binder.
4. Migrate lesson reading and AI source attachment away from permanent lesson PDFs; resolve page images from Room page ranges.
5. Remove JSON index/manifest serialization, lesson PDF/TXT/extraction output, legacy path fallbacks, and now-unused PDFBox/text extraction code.
6. Generate and commit Room schema 22 from the compiler; add fresh-schema and catalog round-trip tests.
7. Replace legacy package tests with end-to-end image-only ZIP/SAF/Room contract tests.
8. Update README and architecture docs to describe only the final contract.

## 8. Non-goals and safety constraints

- No per-page Room entities or image BLOBs.
- No indexer2 references or compatibility adapters.
- No invented default part assignment.
- No P01/P02 image folders for a `BOTH` source.
- No APK build or repeated CI run while refactoring is in progress.
- No merge to `main` without explicit instruction.
