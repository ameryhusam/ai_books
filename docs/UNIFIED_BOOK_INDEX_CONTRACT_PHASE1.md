# Unified Book Index Contract (Phase 1)

Status: implementation specification for `feat/unified-book-index-contract`. This document is not evidence that the Android serializer or indexer2 importer has already been changed.

## 1. Ownership and compatibility boundary

- Room remains the canonical source of truth in ai_books.
- `index.json` is the canonical portable projection of approved Room rows.
- `book_manifest.json` describes the same book/edition/source and binds the exact canonical index bytes by SHA-256.
- indexer2 compatibility is provided by an explicit export/import adapter. Android storage names must not be forced to mirror indexer2 database table names.
- Never infer academic numbering from list position or `sortOrder`. `unitNumber` is the explicit academic number (1, 2, 13, ...), extracted from a visible numeric/ordinal label in the TOC or entered/confirmed by the reviewer.

## 2. Field mapping matrix

| Semantic field | ai_books Room / intake | Canonical index.json | book_manifest.json | indexer2 import mapping |
|---|---|---|---|---|
| Contract version | Book.schemaVersion | schemaVersion = edu.book_index.v2 | manifestVersion = edu.book_manifest.v2 | adapter declares sourceContract |
| Grade identity | Workspace.gradeKey | gradeKey | gradeKey | gradeKey |
| Grade label | Book.gradeName | gradeName | gradeName | gradeName |
| Subject identity | Book.subjectKey | subjectKey | subjectKey | subjectKey |
| Subject label | Book.subjectName | subjectName | subjectName | subjectName |
| Component | Book.componentKey? | componentKey? | componentKey? | componentKey? |
| Stable textbook identity | explicit stableBookKey (to add) | stableBookKey | stableBookKey | stableBookKey |
| Edition identity | explicit editionKey (to add) | editionKey | editionKey | editionKey |
| Edition label | optional editionLabel (to add) | editionLabel? | editionLabel? | editionLabel? |
| Display title | Book.title | title | title / displayName | bookTitle |
| Source part/layout | Book.partKey, Book.sourceLayout | partKey, sourceLayout | partKey, sourceLayout | sourceLayout + part records |
| Source review | Book.sourceReviewStatus | sourceReviewStatus | sourceReviewStatus | sourceReviewStatus |
| Source file | Book.sourceFileName | sourceFileName? | sourceFileName? | sourceFileName? |
| Source digest | Book.sourceSha256 | sourceSha256? | sourceSha256? | sourceFileSha256? |
| PDF page count | Book.totalPdfPages | totalPdfPages | totalPdfPages (legacy totalPages alias may be read) | source metadata |
| Page offset | Book.offset | offset | offset | adapter preserves signed offset |
| Canonical index path | WorkspaceIndex.indexRelativePath | not duplicated | canonicalIndexPath | workspaceRelPath |
| Canonical index digest | WorkspaceIndex.indexSha256 | not self-embedded | canonicalIndexSha256 and legacy indexSha256 alias | sourceContract/hash validation |
| Derived part indexes | generated index files | part-filtered views | partIndexes[path, partKey, sha256] | part/edition adapter |
| Unit key | WorkspaceUnit.unitKey | units[].unitKey | not duplicated | unitKey |
| Academic unit number | explicit nullable unitNumber (to add) | units[].unitNumber? | not duplicated | Unit.number / unitNumber |
| Unit title | WorkspaceUnit.title | units[].title | not duplicated | title |
| Unit part | WorkspaceUnit.partKey | units[].partKey | not duplicated | partKey |
| Assignment status/source/evidence | WorkspaceUnit assignment fields | units[] assignmentStatus/assignmentSource/assignmentEvidence | not duplicated | assignment fields |
| Unit ordering | WorkspaceUnit.sortOrder | units[].sortOrder | not duplicated | sortOrder |
| Lesson key/title | Lesson.lessonKey/title | lessons[].lessonKey/title | not duplicated | lessonKey/title |
| Printed pages | Lesson.printedPageStart/End | same names | offset at book level | printedPageStart/End |
| Physical PDF pages | Lesson.pdfPageStart/End | same names | offset at book level | pdfPageStart/End |
| Slice reference | Lesson.sourceTextPath / generated slice path | lessons[].sliceFile.workspaceUri + relativePath | workspace root / path contract | workspaceRelPath |

Fields marked “to add” are intentional schema work, not values to be fabricated by the serializer. Legacy rows without those values remain null/needs-review until explicitly reviewed or matched to an authoritative catalogue.

## 3. Identity and source-layout rules

1. `stableBookKey` identifies the textbook independently of a particular PDF byte revision.
2. `editionKey` identifies a specific edition/revision. `sourceSha256` identifies exact PDF bytes; it is not an edition identifier.
3. `sourceLayout` describes the physical PDF package, not the part assigned to an individual unit:
   - `SINGLE_PART_FILE`: one PDF representing one confirmed standalone part (P01 or P02). Its source-level `partKey` must be P01 or P02, and all approved units in that source must match it.
   - `MERGED_PARTS_FILE`: one PDF containing both P01 and P02. Its source-level `partKey` is `BOTH`; keep one textbook/source identity and one canonical root index. Units are assigned individually to P01 or P02.
   - `UNKNOWN_REVIEW`: intake/review state only, not a third final layout value. In the canonical contract, unresolved layout is null/omitted and `sourceReviewStatus=NEEDS_REVIEW`. It cannot be approved/exported as a final source.
4. `BOTH` is a `PartKey` for the merged source, not a `SourceLayout`. `P01` and `P02` are part keys, not source layouts. There is no `MULTIPLE_PART_FILE` enum in the indexer2 contract; the exact value is `MERGED_PARTS_FILE`.
5. A cover label P01/P02 is evidence of a candidate part, not proof that the PDF contains only that part. Confirm `SINGLE_PART_FILE` only when the cover, PDF structure, TOC, or reviewer explicitly establishes a standalone one-part source. Evidence that both parts are present establishes `MERGED_PARTS_FILE`.
6. If the book has no term/part label on its cover or in its TOC, do not let AI invent a source layout. Keep layout unresolved until the reviewer confirms what the uploaded PDF represents. The review UI may prefill a *proposal* of P01 for convenience, but this must be represented as `proposedPartKey=P01`, `assignmentSource=DEFAULT_PROPOSAL`, `assignmentStatus=need_review`; it is not a confirmed `partKey`, must not be exported as an approved assignment, and must not enable file generation.
7. The reviewer may change each proposed unit assignment to P01 or P02. On confirmation, persist `partKey`, `assignmentStatus=assigned`, `assignmentSource=REVIEWER`, and non-empty `assignmentEvidence`. The chosen assignments must also be consistent with the confirmed source layout. If units are intentionally split across P01/P02, the source must be confirmed as a merged source; do not call a single-part source merged merely to bypass validation.
8. If a book truly has no academic part distinction, do not fabricate P02. The reviewer should confirm the one-part representation and P01 assignment, with evidence that the PDF is a single standalone book. If this cannot be established, keep it in review.
9. For `SINGLE_PART_FILE`, P01 and P02 are separate source packages with separate identities, manifests, and source hashes. For `MERGED_PARTS_FILE`, use one source identity and one edition; represent P01/P02 at unit level. Do not create duplicate textbook identities for derived part views.
10. Never derive `editionKey` from a guessed year. Missing edition identity remains unresolved until explicitly reviewed or matched to a trusted catalogue.

## 4. Canonical enums, unit numbering, and nullability

- `sourceLayout`: final values are exactly `SINGLE_PART_FILE` and `MERGED_PARTS_FILE`. An unresolved value is null/omitted with `sourceReviewStatus=NEEDS_REVIEW`. `UNKNOWN_REVIEW` may be used internally as a transient review state only; it is not serialized as a final layout.
- `PartKey`: source-level `P01`, `P02`, or `BOTH` (BOTH only for a merged source); unit-level `P01` or `P02`. An unresolved unit assignment is null/unknown, optionally accompanied by `proposedPartKey`.
- `sourceReviewStatus`: `NEEDS_REVIEW`, `VERIFIED`, or `REJECTED`.
- `assignmentStatus`: `assigned` or `need_review`.
- `assignmentSource`: `INDEX_EVIDENCE`, `REVIEWER`, `DEFAULT_PROPOSAL`, or `LEGACY_UNVERIFIED`; a default proposal can never be treated as an approved assignment.
- `unitNumber`: nullable positive integer representing the actual academic unit number. Examples: “الوحدة الأولى” → 1, “الوحدة الثانية” → 2, “الوحدة الثالثة عشرة” → 13. Extract it only when the TOC explicitly supplies the number as a numeral or an unambiguous written ordinal, or when the reviewer/catalogue supplies it. Do not derive it from array position, `sortOrder`, `unitKey`, or lesson count. If the source says only “الوحدة” without a number, keep it null and request review.
- `sortOrder`: presentation order only; it is independent from `unitNumber`. A book may have unitNumber 13 at sortOrder 4.
- Optional metadata remains absent/null when unknown. Do not substitute empty strings or fabricated identifiers.

## 5. Printed-page to PDF-page mapping

The model extracts printed page numbers from the table of contents. It must not calculate the offset, invent physical PDF page numbers, or output an offset as a discovered fact.

The app owns one deterministic mapping:

```
pdfPage = printedPage + offset
```

- Page numbering is 1-based for both printed-page and physical-PDF coordinates.
- `offset` is a signed integer: positive means the PDF physical page is later than the printed page; negative means earlier.
- Apply the offset exactly once, in the app, to each printed start/end page.
- If a reviewer has explicitly verified physical PDF coordinates, preserve them and do not offset them again.
- If both printed and physical coordinates are present, validate that `pdfPage - printedPage = offset`; disagreement blocks approval until corrected.
- Validate mapped pages are within 1..`totalPdfPages`, end >= start, and lesson ranges do not overlap unless an explicit contract rule permits it.
- Never silently substitute the default offset when the source relationship is unknown. The draft may present a configurable initial value, but the review must verify it against a known page anchor before approval.

Example: printed page 25 and physical PDF page 31 imply offset +6. Therefore printed range 25–28 maps to PDF range 31–34.

## 6. AI discovery prompt contract

The prompt/schema must request:
- textbook title, grade/subject display names and catalogue-backed keys;
- evidence describing whether the uploaded PDF is a standalone P01/P02 source or one merged P01+P02 source; a cover part label alone is insufficient to prove a standalone file;
- unit title and explicit academic unit number only when present as a numeral or unambiguous written ordinal (for example “الثالثة عشرة” = 13); never number units from array order;
- unit part evidence and assignment confidence; when no evidence exists, return null partKey and optionally proposedPartKey=P01 with DEFAULT_PROPOSAL + need_review;
- lesson title and exact printed start/end page numbers from all supplied TOC pages;
- evidence and uncertainty for every ambiguous field.

The prompt/schema must NOT ask the model to calculate or return `offset`, `pdfPageStart`, or `pdfPageEnd`. The model extracts printed page coordinates only. The app/reviewer calibrates a signed offset from a verified page anchor and applies `pdfPage = printedPage + offset` exactly once. Existing verified physical PDF coordinates, if ever supplied by a trusted non-AI source, are preserved without re-offsetting. For a TOC spanning pages, inspect all supplied TOC pages and preserve source order. If a lesson has only a start page, do not invent an end page; require an explicit end-page rule or human review.

## 7. User-facing terminology

Do not use the Arabic word “تقطيع” in UI labels, progress messages, dialogs, toasts, or documentation intended for end users. Prefer precise terms:
- “استخراج صفحات الدروس” for creating each lesson's PDF page-range file;
- “تجهيز ملفات الدروس” for the overall operation;
- “حفظ الفهرس وإنشاء ملفات الدروس” for the approval action;
- “جارٍ استخراج صفحات الدروس…” for progress.
Keep internal class/function names such as `PdfBookSplitter` unchanged unless a separate refactor is justified; internal identifiers are not user-facing terminology.


## 7. Acceptance criteria

- Contract tests compare every emitted index and manifest field against this matrix.
- Round-trip fixture tests export canonical Android data, map it through the indexer2 adapter, and assert all identity, unit-number, part, assignment, and page fields.
- Migration tests prove existing rows survive and their new identity/unit-number fields remain null or explicitly review-required.
- Offset tests cover positive, zero, and negative offsets; already-physical coordinates; mismatch; out-of-bounds; and no double application.
- Prompt tests assert that model output is limited to printed page coordinates and does not ask for offset or PDF physical page calculation; tests also cover Arabic ordinal unit numbers and null unit numbers.
- Real PDF validation covers text-based Arabic TOCs, scanned/OCR TOCs, multi-page TOCs, and merged P01/P02 sources.
