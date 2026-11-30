# Canonical Curriculum Metadata Catalog

## 1. Purpose and authority

This catalog defines the stable curriculum identity keys used by the Android application to register, validate, and browse Workspaces. It is an application-owned reference catalog seeded into Room. It is not inferred at runtime from translated folder names and is not delegated to an external service.

The catalog covers:
- grades (`gradeKey`);
- subjects (`subjectKey`);
- optional subject components (`componentKey`);
- aliases for legacy or alternative folder labels;
- canonical display names and administrator-managed display overrides.

The catalog validates path identity. Workspace paths and catalog keys establish identity; display labels are presentation values.

## 2. Stable key model

| Key | Meaning | Example |
|---|---|---|
| `gradeKey` | Curriculum grade | `G04` |
| `editionKey` | Edition of the textbook | `EDITION_2026` |
| `subjectKey` | Subject identity | `MATH`, `ARAB`, `ENG` |
| `componentKey` | Optional subject component | `COURSE`, `WORKBOOK` |
| `partKey` | Source archive part | `P01`, `P02`, `BOTH` |

`editionKey` is distinct from `academicYearKey`. Do not use academic year as a substitute for book edition. Avoid duplicating an edition display label as a second identity field when it can be resolved from the catalog/UI metadata.

## 3. Built-in catalog values

The following keys are the currently documented baseline. The exact grade/subject availability must remain consistent with the current Android mapper and approved curriculum data.

### Grades

| Key | Arabic display fallback |
|---|---|
| G01–G09 | الصف الأول إلى التاسع الأساسي |
| G10 | الصف الأول الثانوي (العاشر) |
| G11 | الصف الثاني الثانوي (الحادي عشر) |
| G12 | الصف الثالث الثانوي (الثاني عشر) |

### Subjects

| Key | Arabic display fallback | Grade range |
|---|---|---|
| ARAB | اللغة العربية | G01–G12 |
| ISL | التربية الإسلامية | G01–G12 |
| QUR | القرآن الكريم وعلومه | G01–G12 |
| MATH | الرياضيات | G01–G12 |
| SOC | الدراسات الاجتماعية | G01–G12 |
| ENG | اللغة الإنجليزية | G01–G12 |
| COMP | الحاسوب وتقنية المعلومات | G01–G12 |
| BIO | الأحياء | G10–G12 |
| CHEM | الكيمياء | G10–G12 |
| PHYS | الفيزياء | G10–G12 |
| SCI | العلوم | G01–G09 |

### Optional components

| Parent subject | Component key | Arabic display fallback |
|---|---|---|
| SOC | GEO | الجغرافيا |
| SOC | HIST | التاريخ |
| SOC | TARBIA | التربية الوطنية |
| ENG | COURSE | كتاب الطالب |
| ENG | WORKBOOK | كتاب الأنشطة |

A component is present only if the subject's curriculum definition requires it. Arabic has no COURSE component. Never add an empty, default, or synthetic component segment to a subject that does not define components.

These values are the documented baseline, not a claim that every grade/subject/component combination has been verified against every textbook edition. The live Room seed and mapper remain subject to Phase 0 audit.

## 4. Seed, overrides, and aliases

Built-in defaults must be seeded idempotently:
- repeated initialization must not duplicate catalog entries;
- app restart, database reopen, and upgrade must not reset administrator edits;
- stable keys must not change when display labels change;
- canonical built-in defaults must remain recoverable;
- administrator overrides and aliases must be stored distinctly from immutable built-in identity values, or through an equivalent model that preserves both baseline and override;
- disabling/hiding a catalog item must not invalidate existing Workspace references.

Aliases map alternative or historical folder labels to one canonical key. An alias must be explicit, scoped to the appropriate catalog level/parent where necessary, and unambiguous. Do not create aliases automatically from arbitrary fuzzy text.

## 5. Path parsing contract

Canonical Workspace layout:

```text
<workspace-root>/<gradeKey>/<editionKey>/<subjectKey>/[<componentKey>/]<partKey>/
```

The parser must support both:
- no component: `G04/EDITION_2026/ARAB/P01/`;
- component present: `G04/EDITION_2026/ENG/COURSE/P01/`.

It must recognize `P01`, `P02`, and `BOTH` as source-part values. The component segment is optional based on the catalog, not based on guessing from arbitrary folder depth.

Unknown or ambiguous segments require explicit administrator mapping. The importer must not create arbitrary grade/subject/component keys or guess that an unknown folder means COURSE. Persist normalized paths relative to the Workspace root; never persist an absolute device path as portable identity.

## 6. Source part versus educational assignment

`partKey` at the source archive level and a unit/lesson's educational part assignment are related but distinct.

- P01 and P02 can represent independent source archives.
- BOTH represents one merged source containing both educational parts.
- Images for a merged source remain in the BOTH source directory.
- Units from a BOTH source are assigned to P01 or P02 only after evidence/reviewer confirmation.
- Do not copy the same image archive into P01 and P02 to represent lesson assignment.
- Where the curriculum maps P01 to TERM_1 and P02 to TERM_2, derive the term from the confirmed assigned part where possible rather than persisting redundant term metadata.

## 7. Validation and display

- Validate stable keys against the catalog and parent/grade constraints.
- Use a non-empty administrator override or canonical display label for UI presentation.
- Never derive or replace a canonical key from an Arabic/English display string.
- Unknown identity keys remain review/blocking conditions; a plausible display label does not repair them.
- The AI index extractor may propose display text and curriculum content, but cannot overwrite the identity established by the Workspace/catalog.

## 8. Test requirements

- Seed creates each built-in key exactly once.
- Repeated seed is idempotent.
- Administrator display overrides survive reinitialization and upgrade.
- Aliases survive reinitialization and resolve only within their configured scope.
- Changing a display name does not change the stable key.
- No-component and component paths parse correctly.
- Arabic path does not acquire a COURSE segment.
- Unknown/ambiguous segments require review and never create guessed keys.
- Existing Workspace references remain valid when a catalog item is hidden or deprecated.
