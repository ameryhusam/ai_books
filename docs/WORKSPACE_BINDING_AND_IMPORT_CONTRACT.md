# Workspace Binding and Import Contract

## 1. Responsibility boundary

The administrator app owns local curriculum preparation and Workspace management. Student devices consume validated grade-scoped content packages. Room is the canonical store for approved curriculum/index records; Workspace stores images and files with portable relative paths.

Workspace registration, index discovery, lesson-range assignment, optional PDF derivation, and lesson-content generation are separate operations. A valid image archive can be imported or linked and browsed before an index or lesson PDF exists.

## 2. Canonical path and identity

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

- gradeKey, editionKey, and subjectKey are required.
- componentKey is optional and only exists for subjects that define components. Arabic does not have COURSE.
- partKey is P01, P02, or BOTH.
- editionKey is distinct from academicYearKey.
- The catalog defines stable keys and explicit aliases. Unknown/ambiguous segments require administrator mapping; never guess or create arbitrary keys.
- Display names are presentation values and cannot replace canonical keys.

## 3. Import and folder linking

Support both:
1. import a folder/archive into app-managed storage;
2. link a selected folder tree using Android SAF and retain persistable permissions where available.

Inspect the hierarchy, resolve catalog keys, identify the source directory, and validate images. Store the minimum book/source identity plus a normalized Workspace-relative path. Never persist an absolute device path or transient URI as portable identity.

An image-only Workspace must register without:
- index.json;
- book_manifest.json;
- an original source PDF;
- lesson PDFs;
- AI index output.

The importer must validate archive traversal, path containment, supported image formats, naming, readability, duplicate sequence values, gaps, and missing/corrupt images. A partial archive may be staged for review but cannot be marked complete. Import should be staged and activated only after validation; a failed replacement must preserve the previous active Workspace.

Do not create per-page Room records or image BLOBs. Do not create a synthetic component folder. Do not duplicate BOTH source images under P01/P02.

## 4. Image sequence and cover

- cover.png is preview-only and does not consume a page sequence number.
- Source images are named 1.png, 2.png, ... without zero padding.
- PNG is the default; JPEG may be supported explicitly.
- Image sequence is not the printed page number.
- Paths are resolved under the selected Workspace root and must not escape it.

## 5. Catalog initialization and unknown segments

Seed built-in grade, subject, and applicable component keys idempotently. Administrator display overrides and aliases must survive restart and upgrade. Keep built-in defaults recoverable. Disabling a catalog item must not invalidate existing references.

Unknown or ambiguous path segments are shown for explicit mapping/review. Import must not infer a new canonical key from arbitrary text or guess that a folder means COURSE.

## 6. Image-only registration and index discovery

Registration does not inspect or require an index. After registration, the user may start index discovery from the selected book.

The user explicitly selects the TOC/index images. Non-contiguous selections are supported. Only selected images are attached to the shared task-neutral AI execution service. Do not attach the full archive or silently fall back to the first N pages. If the provider limit is exceeded, ask the user to revise the selection; do not silently truncate it.

AI output is parsed into an editable draft. Workspace/catalog identity remains authoritative. The reviewer confirms the book/unit/lesson data and page evidence. Canonical index records are persisted to Room only after explicit approval. Provider/transport errors, response parsing/contract errors, and Room mapping/persistence errors must be reported separately.

## 7. Lesson ranges and optional derivatives

After index approval, assign each lesson a contiguous image sequence range in the first implementation. Validate that all images exist and are readable. Keep printed page numbers separate. Do not add a page entity/table.

An optional lesson PDF may be generated from exactly the assigned images in source order if the current learner viewer requires it. Link the derivative to the stable lessonId using a safe relative path. It is not required for registration or indexing, and failure must not affect the source archive or approved index.

Legacy PDF-based workspaces and lesson-PDF references remain supported during the migration/compatibility period. Do not reinterpret an old layout as an image archive without explicit validation.

## 8. Supplying lesson pages to the existing AI Generation workflow

The administrator may explicitly request lesson explanation/content or question generation for an approved lesson.

The source adapter resolves the lesson's assigned image range and supplies it in one of two forms:
- individual image attachments, in source order; or
- one PDF assembled from exactly those images, in source order.

Both modes call the existing AI Generation/Generation Studio task path. This is an attachment-source integration only. Preserve the current task types, prompts, response schemas, validators, provider/model/key selection, retries, raw-response handling, draft/review behavior, persistence, and question-bank approval rules. Do not create a second AI service, parallel Studio, duplicate prompt registry, alternate response parser, or new save pipeline.

Generation is user-initiated. Index approval and lesson-range assignment do not trigger it automatically. If source preparation fails or request limits prevent attachment, report the issue before dispatch. Do not silently drop pages or substitute a different lesson. Temporary request PDFs must not overwrite Workspace images or canonical lesson data.

## 9. Multi-grade import and update behavior

A folder/archive may contain multiple grades. The inspection step lists discovered grades and their content. The administrator chooses which grades to import.

For each selected grade:
- create a new Workspace when none exists;
- update the existing Workspace while preserving its stable identity when exactly one exists;
- stop for reconciliation if multiple competing Workspaces exist for the same grade.

Stage files before catalog mutation. Commit related Room changes transactionally where the current schema permits. Do not delete external source folders during rebind. Preserve learner progress for unchanged stable lesson identities.

## 10. Export, portability, and student packages

A portable package includes the image archive and minimum metadata needed to restore stable keys and relative paths. An external SAF binding is not portable; a receiving device must import/copy the files or relink its own folder.

Keep grade-scoped learner content packages separate from administrator full backups and learner-progress data. Do not include provider credentials or private AI drafts in student packages. Validate paths, hashes, sizes, required assets, and schema version before activation. Failed imports must leave the previously active package intact.

## 11. Legacy compatibility

During the defined transition:
- continue reading valid legacy index/manifest/lesson-PDF workspaces;
- preserve explicit lesson file references and hash validation for those packages;
- do not require new image-only Workspaces to contain legacy index/manifest files;
- do not silently reinterpret legacy source layouts or invent missing paths/identity;
- retain the working learner PDF viewer until the image-based lesson reader is verified.

## 12. Diagnostics

Report the source root and exact failing path/field. Distinguish:
- unknown or inconsistent catalog identity;
- ambiguous component/part path;
- unsafe path or archive traversal;
- missing, duplicate, corrupt, unreadable, or unsupported image;
- lost SAF permission;
- incomplete/partial archive;
- selected page not found;
- provider attachment/request-size limit;
- lesson PDF assembly failure;
- AI provider/transport failure;
- response parsing/contract validation failure;
- Room mapping/transaction failure.

Never repair an invalid package by guessing a grade, subject, component, part, page range, lesson, or file path.
