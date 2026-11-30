# Edu Mini (Android Kotlin + Jetpack Compose)

Offline-first Android educational application for preparing curriculum workspaces, reviewing book indexes, authoring lesson content, managing question banks, and tracking learner progress.

## Workspace and book lifecycle

> **Implementation status:** The sections below define the target Workspace/indexing contract tracked in [Issue #13](https://github.com/ameryhusam/ai_books/issues/13). They are not a claim that every image-import, image-viewer, selected-page indexing, or lesson-source attachment UI is already implemented. Check the issue and implementation reports for completion status.

A book Workspace is an image-backed source archive. It can be imported from a folder/archive or linked from user-selected storage. Workspace registration and image browsing do not require an AI index, a book manifest, or lesson PDFs.

Canonical logical layout:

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

- `componentKey` is optional. Subjects without components (including Arabic) must not receive a synthetic `COURSE` folder.
- `partKey` identifies the source archive location: `P01`, `P02`, or `BOTH`. A merged source remains under `BOTH`; its images are not duplicated into P01/P02.
- `editionKey` identifies the book edition and is distinct from the academic year.
- `cover.png` is a preview asset. Numbered images start at `1.png`, without zero padding.
- Image sequence numbers are not printed textbook page numbers.
- Room stores canonical curriculum/index data and the minimum source registration metadata. Page images remain files; there is no Room row or BLOB per page.

## Independent preparation stages

1. **Register Workspace:** import or link the image archive, resolve its path segments against the curriculum catalog, validate files, and register the source. This works without an index or lesson PDFs.
2. **Browse and select pages:** preview the cover and source images; select non-contiguous pages where required, such as `1, 4-6, 12, 15-18`.
3. **Discover the book index:** send only explicitly selected index images to the shared AI execution service. The result is an editable draft; the user reviews and approves it before canonical index records are persisted in Room.
4. **Assign lesson ranges:** after index approval, assign a contiguous image-sequence range to each lesson in the first implementation. Keep image sequence, printed page numbers, and any derivative-PDF page numbers distinct.
5. **Prepare lesson sources:** when a lesson-generation task is requested, resolve the approved lesson range and supply its pages to the existing AI Generation flow either as individual image attachments or as one PDF assembled from exactly those pages.
6. **Optional lesson PDF:** a lesson PDF may also be generated as a durable viewer derivative when required by the current learner-viewer contract. It is not a prerequisite for Workspace registration or index discovery.
7. **Export and restore:** package image assets and the minimum portable metadata, preserving stable identities and relative paths. External SAF URIs are not portable between devices.

## Lesson content generation

Lesson explanation/content and question generation can use the same approved lesson-page source. The source-preparation adapter supports two attachment forms:

- the selected page images attached directly; or
- one PDF assembled in source order from exactly the lesson's assigned pages.

Both modes feed the existing task-specific AI Generation/Generation Studio workflow. Existing task types, prompts, response schemas, validation, provider/model/key handling, retry behavior, draft/review lifecycle, and question-bank approval rules remain owned by the current implementation. This Workspace work adds source resolution and attachment preparation; it does not introduce a parallel generation service or rewrite the working Studio pipeline. Generation remains an explicit action, not an automatic side effect of indexing or page assignment.

## Curriculum identity and catalog

Stable keys (`gradeKey`, `editionKey`, `subjectKey`, optional `componentKey`) define identity; translated display names do not. Built-in grade/subject/component catalog entries are seeded idempotently. Administrator display-name overrides and aliases must survive restarts and upgrades. Unknown path segments require explicit mapping/review; import must not invent keys.

## AI execution boundary

The shared AI execution service transports a feature-prepared prompt, attachments, and expected response configuration, then returns provider output and execution metadata. The calling feature owns parsing, contract/domain validation, review, and persistence. Index discovery uses an index-specific prompt/response projection; lesson explanation and question generation retain their existing task-specific contracts and processing.

## Generation Studio

Generation Studio continues to support its existing task-specific draft and review lifecycle. Question generation, lesson authoring, interactive activities, assessment, review, and remediation remain separate feature tasks. Generated content is not written into official question-bank records before the existing validation and approval requirements are satisfied.

## Build and test

- Build debug APK: `gradle assembleDebug`
- Run unit tests: `gradle :app:testDebugUnitTest`
- Run Firestore Security Rules tests (with Firebase Emulator): `node --test firestore.test.js`

Run focused tests for the changed module first. Run the full unit suite and Android build after the related stages are integrated; do not use repeated APK builds as the feedback loop for small documentation or unit-level changes.

## Architecture and learner content contracts

- [Book indexing and Workspace lifecycle](docs/BOOK_INDEXING_ALGORITHM.md)
- [Curriculum metadata catalog](docs/CURRICULUM_METADATA_CATALOG.md)
- [Workspace structure and schema](docs/WORKSPACE_INDEX_SCHEMA_AND_DIAGRAMS.md)
- [Workspace binding and import contract](docs/WORKSPACE_BINDING_AND_IMPORT_CONTRACT.md)
- [Generation Studio provider API](docs/GENERATION_STUDIO_PROVIDER_API.md)
- [Learner content delivery contract](docs/LEARNER_CONTENT_DELIVERY_CONTRACT.md)
