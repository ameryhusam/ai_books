# Workspace Index Schema and Structural Diagrams

## 1. Contract overview

Room is the canonical source for the approved curriculum index and stable book/unit/lesson identities. Workspace stores source files, generated derivatives, and portable relative-path metadata. A Workspace can be registered and browsed before an index exists.

The lifecycle is intentionally separated:

```mermaid
flowchart TD
  A[Receive or create image archive] --> B[Register or link Workspace]
  B --> C[Browse images and select TOC pages]
  C --> D[AI index discovery]
  D --> E[Review and approve index in Room]
  E --> F[Assign image ranges to lessons]
  F --> G[Optional lesson PDF derivative]
  F --> H[Optional lesson source attachments]
  H --> I[Existing AI Generation flow]
  G --> J[Existing learner viewer when PDF is required]
```

No stage should be made a prerequisite for an earlier independent stage.

## 2. Canonical directory layout

```text
<workspace-root>/
  <gradeKey>/
    <editionKey>/
      <subjectKey>/
        [<componentKey>/]
          <partKey>/
            cover.png
            1.png
            2.png
            ...
```

| Segment | Required? | Meaning |
|---|---|---|
| gradeKey | Yes | Stable grade identity |
| editionKey | Yes | Textbook edition, not academic year |
| subjectKey | Yes | Stable subject identity |
| componentKey | Optional | Only for subjects that define components |
| partKey | Yes | P01, P02, or BOTH |

Arabic does not have a COURSE component. Do not synthesize component folders. Unknown path segments must be explicitly mapped by an administrator.

## 3. Source archive semantics

- `cover.png` is a preview asset and is not numbered as a source page.
- Page images are `1.png`, `2.png`, … without zero padding.
- PNG is the default; JPEG is allowed only as an explicitly supported input/option.
- Preserve image readability, Arabic diacritics, tables, diagrams, and orientation.
- A source archive under BOTH is one merged source. Do not duplicate its images into P01/P02.
- Do not store page images as Room BLOBs or create a Room row/entity per page.

Three page coordinate systems must remain distinct:

| Coordinate | Meaning |
|---|---|
| Image sequence | Image position in the Workspace archive |
| Printed page | Number printed in the textbook/TOC |
| Derivative PDF page | Position inside an assembled lesson PDF |

An image sequence is not a printed page number. Do not apply a printed-page offset to image sequence values.

## 4. Room registration and catalog identity

Room stores the minimum source registration metadata required to resolve the archive, including stable grade, edition, subject, optional component, source part, and normalized relative Workspace path, plus only fields justified by the audited current schema.

The catalog is seeded idempotently. Built-in keys remain stable; administrator display overrides and aliases survive restart and upgrades. Display labels never replace keys. Unknown/ambiguous folder names require review and cannot generate arbitrary keys.

A manifest or index may be generated later for export/compatibility, but neither is required to register or browse an image-only Workspace. Neither becomes a second editable source of truth.

## 5. Index ownership and approval

The approved index is persisted in Room. An index export is a transport/backup projection.

AI discovery uses explicitly selected TOC/index images, including non-contiguous selections. It must not attach the full archive, an original full-book PDF, or an arbitrary first-N pages as an implicit fallback. If more evidence is needed, the user selects more images.

The discovery response is parsed into an editable draft. The Workspace/catalog identity cannot be overwritten by AI. Application-owned IDs, paths, hashes, and approval state are added by the app. Only explicit reviewer approval promotes the draft to canonical Room records.

## 6. Unit and lesson model

Use stable unit/lesson identities. Array position is not identity. A unit's academic part assignment is separate from the source archive's part:

- source P01 or P02 may contain one part;
- source BOTH contains both parts in one archive;
- each unit from BOTH receives a confirmed P01/P02 assignment based on evidence or reviewer action;
- unresolved/proposed assignments remain review state.

Keep the existing lesson/index model wherever possible. For the first implementation, a lesson may reference one contiguous image range:

```text
pageStart = 12
pageEnd   = 18
```

The range indexes source images, not printed page numbers. Multiple disjoint ranges are out of scope unless the existing model already supports them. Do not add a page table.

## 7. Optional lesson PDF

A lesson PDF may be assembled from exactly the lesson's assigned images, in source order, when required by the existing learner viewer. It is a derivative, not the source archive or canonical index. Store a normalized relative path and link it to the stable lesson identity. Validate page count, order, readability, and hash.

PDF generation is not required for Workspace registration, image browsing, or index discovery. A failure must not remove source images or an approved index. Preserve the current PDF viewer behavior until an image-based viewer is verified.

Legacy PDF/index/manifest workspaces remain readable during the compatibility period. Their source-PDF physical page numbers and printed textbook page numbers remain separate; apply legacy offsets only once when deriving physical PDF positions.

## 8. Lesson-page source attachments for AI Generation

An explicit lesson explanation/content or question-generation request may use the lesson's approved image range in either of two forms:

1. Attach the selected page images directly, in source order.
2. Assemble those exact pages into one PDF and attach that single PDF.

Both forms are source attachments to the existing AI Generation workflow. The feature that resolves/assembles source pages must not replace the existing task prompt, response schema, provider configuration, response parsing, validation, review, persistence, or question-bank approval behavior.

The combined PDF is a request artifact unless the existing product contract separately requires retention. It must not overwrite source images or become a second canonical lesson file. Do not silently omit pages when attachment limits are reached. Return a source-preparation error with a clear action.

## 9. Manifest and package semantics

Keep these concepts distinct:

- A book-level manifest, when present, describes one source archive/index projection and integrity metadata.
- A grade package manifest describes a portable student content package and its included files.
- Room remains canonical for the approved index.
- A package or manifest is not a second editable index.

A portable package includes the image archive and minimum metadata needed to restore stable identities and relative paths. SAF URIs and absolute paths from the source device are not portable. A receiving device imports the assets or asks the user to relink an external folder.

Student content packages remain separate from administrator full backups and learner-progress data. Re-import/update must preserve stable identities and progress for unchanged lessons.

## 10. Validation invariants

1. A valid image-only Workspace can be registered without index, manifest, source PDF, lesson PDF, or AI output.
2. Optional component presence is determined by the catalog; no synthetic COURSE is inserted.
3. P01/P02/BOTH source semantics are preserved; BOTH images are not duplicated.
4. Paths are normalized, relative, and constrained to the Workspace root.
5. cover.png never shifts source image sequence.
6. Image sequence, printed page, and derivative PDF page remain distinct.
7. AI index requests attach only selected images.
8. AI output cannot replace Workspace identity or bypass reviewer approval.
9. Lesson ranges resolve to readable images in source order.
10. Lesson PDF and AI request PDF are derivatives and cannot mutate the source archive.
11. Existing Generation Studio response handling remains unchanged.
12. Legacy workspace/PDF reading remains available during migration.

## 11. Test fixtures and validation sequence

Maintain fixtures for:
- no-component subject;
- optional component subject;
- standalone P01 and P02;
- merged BOTH;
- image-only archive without index/manifest/PDF;
- cover plus numbered pages;
- missing, duplicate, corrupt, and unsupported images;
- unknown/ambiguous path segment;
- non-contiguous TOC image selection;
- lesson direct-image attachment;
- one combined lesson PDF attachment;
- legacy index/manifest/lesson-PDF package.

Run focused catalog/path/import/viewer/index/lesson-attachment tests first. Run Room migration tests only if schema changes are justified by the audit. Run the full suite and Android build after the focused integration tests pass.
