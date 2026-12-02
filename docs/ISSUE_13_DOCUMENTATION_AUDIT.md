# Issue #13 documentation audit

**Audit basis:** image-first registration, registered-image import, TOC discovery/approval, approved lesson source attachments, and Room-backed grade ZIP export/import.

## Authoritative documents reviewed

- `README.md`: feature overview, Room/Workspace source-of-truth boundaries, grade ZIP scope, and active Issue #13 lifecycle.
- `BOOK_INDEXING_ALGORITHM.md`: current registered-image discovery flow, exact TOC image selection, explicit Room approval, v3 image coordinates, deferred OCR boundary, and lesson attachment modes.
- `GENERATION_STUDIO_PROVIDER_API.md`: task-neutral AI transport boundary, current image/PDF attachment modes, provider restrictions, and draft/approval behavior.
- `WORKSPACE_INDEX_SCHEMA_AND_DIAGRAMS.md`: image archive path, numbering, and canonical Room/Workspace ownership.
- `WORKSPACE_BINDING_AND_IMPORT_CONTRACT.md`: Room-backed catalog identity, staged ZIP/SAF import, legacy compatibility boundaries, and grade isolation.
- `CURRICULUM_METADATA_CATALOG.md`: app-owned Room catalog, stable keys, optional component segments, and approved display labels.

## Required statements checked

- Room owns book/unit/lesson/index metadata and stable identity; Workspace owns page-image and other binary files.
- Physical PDF page 1 is preview-only `cover.png`; physical page 2 maps to image `1.png`.
- ZIP/SAF image imports update a book already registered in Room and do not create a book identity.
- TOC discovery uses only the administrator-selected contiguous registered images; no original-PDF or OCR fallback is implied.
- AI discovery output remains unapproved until the administrator reviews and explicitly approves it.
- v3 direct image coordinates are not confused with legacy physical-PDF coordinates; offsets are not applied twice.
- Lesson source modes are explicit: direct images or a temporary bounded PDF built from those same images. PDF mode is Gemini-only.
- Temporary lesson PDFs are request artifacts only; they are not written into Workspace.
- Grade ZIP exports include canonical images and the Room workspace snapshot, exclude unlinked source PDFs and device-specific absolute paths, and keep device-global learner data out of grade packages.
- Interactive package file storage is unchanged and is not falsely claimed as part of the grade ZIP restore contract.

## Deferred and compatibility boundaries

- Phase 4A OCR over registered image archives remains deferred by the approved project decision. It is not described as completed and is not used as an implicit fallback.
- Legacy index/manifest/lesson-PDF parsing remains a compatibility path. It must not override the new Room-backed image-first contract.
- Room database restore is atomic: `commitStagedWorkspaces()` wraps catalog writes and every selected grade's `full_backup.json` restore in one `RoomDatabase.withTransaction` boundary. `importFullBackupJson()` is transactional on its own, and `importWorkspaceZip()` wraps workspace save plus optional backup restore in the same Room transaction.
- Workspace ZIP restore always suppresses device-global learner state. A SQLite trigger test injects a failure after catalog writes and proves the Room transaction rolls back to the original workspace state. Repeated backup restore is checked for stable, non-duplicated assessment, attempt, progress and lesson-text records.
- Filesystem staging and SQLite cannot form a single OS-level transaction. On handled import failures, staged/promoted workspace directories are removed; crash recovery across the filesystem/Room boundary remains distinct from Room transaction atomicity.

## Final acceptance evidence

- PR #15 current head passed all four applicable workflows; its focused workspace suite reported 123 tests, 0 failures.
- PR #16 exact code head passed the focused workspace suite with 133 tests, 0 failures, 0 skipped.
- PR #17 current implementation passed the focused workspace suite with 145 tests, 0 failures, 0 skipped. The report includes the live Room rollback test `stagedWorkspaceRestoreRollsBackCatalogWhenBackupWriteFails` and repeated-import idempotency assertions.
- The focused CI coverage includes registered-image pipeline, ZIP/SAF image import, TOC selector, approved Room index, lesson image attachment, temporary PDF conversion, Room-backed ZIP export, image archive round-trip, and live Room restore/rollback.

Issue #13 is administratively closed; these results document the technical acceptance evidence without reopening it.
