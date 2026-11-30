# Book Indexing and Workspace Preparation Algorithm

## 1. Purpose and responsibility boundaries

This document defines the image-first book lifecycle owned by the Android application. It separates five responsibilities that must not be coupled:

1. receiving or creating the source image archive;
2. registering/linking a Workspace and resolving curriculum identity;
3. discovering, reviewing, and approving the book index;
4. assigning image-page ranges to lessons;
5. optionally deriving lesson PDFs and preparing source attachments for lesson-content generation.

Room is the canonical store for approved curriculum/index records. Workspace holds source files and portable relative-path metadata. A book may be registered and browsed before an index exists. Index discovery does not create lesson PDFs, and lesson conversion does not need to rerun index discovery.

## 2. Canonical Workspace path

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

- `gradeKey`, `editionKey`, and `subjectKey` are required path identity segments.
- `componentKey` is optional and appears only when the subject defines a component. Arabic has no COURSE component; do not synthesize one.
- `partKey` is one of `P01`, `P02`, or `BOTH`.
- `P01` and `P02` identify separate source parts. `BOTH` identifies one merged source archive. Images under BOTH stay there and are not copied into P01/P02.
- `editionKey` is not an academic-year key.
- Persist Workspace-relative normalized paths, not absolute device paths or temporary content URIs.

## 3. Source images and page coordinates

The cover is named `cover.png` and is not part of the numbered page sequence. Source images are named `1.png`, `2.png`, … without zero padding. PNG is the default; JPEG may be accepted as an explicit supported format. Preserve Arabic text, diacritics, tables, diagrams, and page orientation.

Keep these coordinates separate:

| Coordinate | Meaning | Example |
|---|---|---|
| Image sequence | Position of an image in the source archive | `14.png` |
| Printed page | Number printed in the textbook or TOC | 11 |
| Derivative PDF page | Position inside a generated lesson PDF | 3 |

These values are not interchangeable. Do not apply a printed-page offset to image sequence numbers. Any mapping between printed pages and image sequence must be explicit and reviewable. A cover image must never shift or renumber source pages.

## 4. Workspace registration before indexing

The app supports:
- importing a folder/archive into app-managed storage; and
- linking a user-selected folder tree through Android SAF with persistable permissions where available.

Registration validates the hierarchy and image archive, resolves path segments through the seeded curriculum catalog, and stores the minimum book/source identity plus a relative `workspacePath`. A Workspace is valid for registration and browsing without `index.json`, `book_manifest.json`, an original PDF, lesson PDFs, or AI output.

Validation reports unsupported/corrupt files, duplicate sequence numbers, gaps, missing images, unsafe paths, and unknown/ambiguous catalog segments. A partial archive may be staged for review but must not be presented as complete. Failed replacement imports must not corrupt an already-active Workspace.

Do not create a Room row for each page and do not store page images as Room BLOBs. Resolve image files from the Workspace path and sequence.

## 5. Curriculum catalog and identity

Stable keys identify grade, edition, subject, and optional component. Display labels are presentation data. Built-in catalog entries are seeded idempotently; administrator overrides and aliases survive app restarts and upgrades. Unknown path segments require explicit administrator mapping. Never derive canonical keys from translated names or invent arbitrary keys during import.

The identity resolved from the Workspace path/catalog is authoritative. AI may extract index content and page evidence, but it must not replace the registered book identity.

## 6. AI index discovery

Index discovery is an explicit action on a registered Workspace book.

### 6.1 Page selection

The user selects the actual image pages containing the table of contents or relevant index evidence. Selection may be non-contiguous, for example:

```text
1, 4-6, 12, 15-18
```

Only those selected image files are attached. Do not send the whole archive, the original PDF, or an arbitrary first-N fallback when the selection is absent. If the selected pages are insufficient, explain what is missing and let the user add pages. Enforce provider attachment and request-size limits without silently truncating or substituting pages.

### 6.2 Shared AI execution boundary

Use the existing task-neutral AI execution service. The index feature supplies its own concise discovery prompt, selected image attachments, and response projection/schema. The shared service transports the request and returns raw provider output and execution metadata. It does not parse index JSON, decide part assignment, apply page mapping, or write Room index records.

Keep provider/transport errors separate from response parsing, contract validation, and Room mapping errors.

### 6.3 Draft, review, and approval

```text
Registered Workspace
       ↓
Explicit image selection
       ↓
Shared AI execution
       ↓
Index response parsing and validation
       ↓
Editable index draft
       ↓
Reviewer confirmation
       ↓
Canonical Room index
```

The response is a draft, not an approved index. The reviewer can edit unit/lesson names, ordering, page evidence, and assignments. Application-owned IDs, Workspace references, hashes, approval state, and other internal metadata are supplied by the app. Persist canonical index records only after explicit approval. A failed AI request must not damage the registered Workspace or its source images.

## 7. Part and unit assignment

Source layout and lesson/unit assignment are separate concepts.

- A standalone source under P01 or P02 identifies its source part.
- A merged source under BOTH remains one source identity.
- A unit in a merged source receives its own confirmed educational part assignment, P01 or P02.
- A proposed assignment is not a confirmed assignment. Keep unresolved values in review state until the reviewer explicitly confirms or changes them.
- Do not infer part assignment from unit number or array position alone.

Where the current curriculum model associates P01 with TERM_1 and P02 with TERM_2, derive the term from the confirmed educational part rather than duplicating a term field without need.

## 8. Lesson page-range assignment

After index approval, the administrator assigns a source-image range to each lesson. For the first implementation, one contiguous range is sufficient:

```text
lesson.pageStart = 12
lesson.pageEnd   = 18
```

Use the existing lesson/index model where possible. Do not add a page entity/table. Validate that the range is ordered and every referenced image exists and is readable. The range refers to image sequence positions, not printed textbook page numbers. Multiple disjoint ranges are out of scope unless the current schema already supports them.

The page-range assignment is independent of AI index discovery and does not trigger generation automatically.

## 9. Optional lesson PDF derivation

If the current learner viewer still requires PDFs, the app may create a lesson PDF from exactly the assigned source images, in source order. Store the derivative under a safe Workspace-relative path and link it to the stable `lessonId`. Verify page count, order, readability, and file hash.

The PDF is a derived artifact. It does not replace the source images, become the canonical index, or become a prerequisite for Workspace registration/indexing. Failure to create a PDF must not remove the approved index or source archive. Preserve existing PDF-based learner viewing during migration until image-based viewing is verified.

Legacy PDF intake and existing lesson-PDF workspaces remain supported during a defined compatibility period. For legacy PDF sources, keep printed-page, physical source-PDF-page, and split-PDF-page coordinates distinct; apply an offset only when deriving a physical PDF page from a printed page and never apply it twice.

## 10. Supplying lesson pages to the existing AI Generation workflow

After a lesson has an approved page range, the administrator may explicitly request lesson explanation/content or question generation.

The source-preparation layer supports two modes:

1. **Direct images:** attach exactly the images in the lesson's assigned range, in source order.
2. **One combined PDF:** assemble exactly those images, in source order, into one PDF and attach that single PDF.

Both modes pass source attachments into the existing AI Generation/Generation Studio task path. The task selection, task prompt, response schema, provider/model/key selection, retries, response parsing, validators, draft/review lifecycle, and question-bank approval rules remain owned by the current working implementation. This feature adds only lesson-page resolution and attachment preparation. It must not create a second AI service, duplicate prompt registry, alternate response parser, or parallel persistence path.

The user chooses the task (lesson explanation/content or question generation) and explicitly initiates generation. Index approval and page-range assignment do not automatically generate content. If a page is missing/corrupt, the PDF cannot be assembled, or provider limits prevent attachment, show a source-preparation diagnostic; do not silently truncate the range or substitute another lesson. Temporary request PDFs must not overwrite source images or canonical lesson/index data.

## 11. Export, import, and portability

A portable package includes the image archive and minimum metadata needed to restore stable identity and relative paths. A live SAF folder binding is not portable: a receiving device must import/copy the assets or ask the user to relink a folder. Never export an absolute path or source-device URI as a portable reference.

Keep student grade-content packages separate from administrator full backups and learner-progress data. Stage and validate imports before activation. Preserve stable book/unit/lesson identities and learner progress for unchanged lessons. Define explicit retention behavior for removed or changed lessons.

## 12. Compatibility and non-goals

- Retain legacy index/manifest/lesson-PDF import while the compatibility policy is active.
- Do not require a manifest or index for image-only Workspace registration.
- Do not create per-page Room entities or image BLOBs.
- Do not force a COURSE component.
- Do not guess unknown curriculum keys or part assignments.
- Do not attach unselected book pages to index discovery.
- Do not make lesson PDF creation mandatory.
- Do not rewrite the working Generation Studio or AI Generation pipeline as part of Workspace/indexing work.

## 13. Validation sequence

1. Catalog seed, alias, and administrator-override tests.
2. Path parsing: optional component, edition, and P01/P02/BOTH.
3. Image archive validation, SAF binding, import staging, and rollback.
4. Image viewer ordering, cover handling, and non-contiguous selection.
5. AI index request attachment selection and payload-limit behavior.
6. Index response parsing, identity preservation, draft editing, and approval.
7. Lesson image-range validation and printed-page/image-sequence separation.
8. Direct-image and combined-PDF lesson-source attachment tests.
9. Regression tests proving existing AI Generation response handling and Generation Studio behavior remain unchanged.
10. Optional lesson-PDF derivation, export/import round-trip, and legacy compatibility.
11. Full unit suite and Android build after focused tests pass.

Room migrations are introduced only if the read-only schema audit proves they are necessary.
