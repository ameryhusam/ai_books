# Unified Book Index Contract (Phase 1)

Status: implementation specification for `feat/unified-book-index-contract`. This document is not evidence that the Android serializer or indexer2 importer has already been changed.

## 1. Ownership and compatibility boundary

- Room remains the canonical source of truth in ai_books.
- `index.json` is the canonical portable projection of approved Room rows.
- `book_manifest.json` describes the same book/edition/source and binds the exact canonical index bytes by SHA-256.
- indexer2 compatibility is provided by an explicit export/import adapter. Android storage names must not be forced to mirror indexer2 database table names.
- Never infer academic numbering from list position or `sortOrder`.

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

## 3. Identity rules

1. `stableBookKey` identifies the textbook independent of a particular source PDF revision.
2. `editionKey` identifies a specific edition/revision of that textbook. A source PDF SHA-256 identifies file bytes, not an edition.
3. For `SINGLE_PART_FILE`, the part is part of the source/book representation identity; P01 and P02 must not collide.
4. For `MERGED_PARTS_FILE`, keep one stable book and one edition for the merged source; represent P01/P02 at unit/part level. Do not create a second textbook merely because the merged index contains two parts.
5. Do not generate edition identity from a guessed year. Missing edition identity remains unresolved and requires review or a stable explicit user/catalogue value.

## 4. Canonical enums and nullability

- `sourceLayout`: only `SINGLE_PART_FILE` or `MERGED_PARTS_FILE` is a resolved value. Unknown is represented as JSON null/omitted with `sourceReviewStatus=NEEDS_REVIEW`; do not serialize Android's `UNKNOWN` as a final indexer2 source layout.
- `sourceReviewStatus`: `NEEDS_REVIEW`, `VERIFIED`, or `REJECTED`.
- `partKey`: `P01`, `P02`, `BOTH` at source level; unit-level part is `P01` or `P02`. An unknown unit part remains null and needs review.
- `assignmentStatus`: `assigned` or `need_review`.
- `assignmentSource`: preserve only canonical evidence values supported by both contracts; map app-only reviewer/default/legacy values through a documented adapter. Never convert a proposal or legacy unknown into confirmed evidence.
- Optional metadata stays absent/null when unknown. Do not emit empty strings as substitutes for unknown canonical identifiers.
- `unitNumber` is nullable and is populated only from an explicit TOC number, reviewed user input, or trusted curriculum catalogue. It is never computed from `sortOrder`, array position, or a generated key.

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
- source-layout/part evidence, not unsupported guesses;
- unit title, explicit unit number only if visibly printed, unit-to-part evidence;
- lesson title and exact printed start/end page numbers from the TOC;
- evidence and uncertainty for every ambiguous field.

The prompt/schema must not request model-computed physical PDF pages or a guessed offset. App code applies the selected offset after parsing. For a TOC spanning pages, inspect all supplied TOC pages and preserve source order. If a lesson has only a start page, do not invent an end page; require an explicit end-page rule or human review.

## 7. Acceptance criteria

- Contract tests compare every emitted index and manifest field against this matrix.
- Round-trip fixture tests export canonical Android data, map it through the indexer2 adapter, and assert all identity, unit-number, part, assignment, and page fields.
- Migration tests prove existing rows survive and their new identity/unit-number fields remain null or explicitly review-required.
- Offset tests cover positive, zero, and negative offsets; already-physical coordinates; mismatch; out-of-bounds; and no double application.
- Prompt tests assert that model output is limited to printed page coordinates and does not ask for offset or PDF physical page calculation.
- Real PDF validation covers text-based Arabic TOCs, scanned/OCR TOCs, multi-page TOCs, and merged P01/P02 sources.
