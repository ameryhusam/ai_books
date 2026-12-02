# Canonical Curriculum Metadata Catalog

## 1. Purpose and authority

This catalog defines the canonical grade, subject and component keys consumed by Edu Mini. It is owned by the Android application and seeded into Room as stable reference data; workspace paths and explicit administrator review provide identity evidence.

Room is the canonical catalog source for grade, subject and subject-owned component keys. The approved index may provide display labels, but it cannot create or replace canonical identity keys.

## 2. Canonical keys

The current Android mapper recognizes these grades:

| Key | Arabic fallback label |
|---|---|
| G01–G09 | الصف الأول إلى التاسع الأساسي |
| G10 | الصف الأول الثانوي (العاشر) |
| G11 | الصف الثاني الثانوي (الحادي عشر) |
| G12 | الصف الثالث الثانوي (الثاني عشر) |

Recognized subject keys:

| Key | Arabic fallback label | Grade rule |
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

Component keys do not replace their parent subject:

| Parent subject | Component | Arabic fallback label |
|---|---|---|
| SOC | GEO | الجغرافيا |
| SOC | HIST | التاريخ |
| SOC | TARBIA | التربية الوطنية |
| ENG | COURSE | كتاب الطالب (Course) |

The tables above are fallback labels and key constraints, not a promise that every grade/subject combination has a registered book.

## 3. Validation and display are separate

- `gradeKey`, `subjectKey`, and `componentKey` are identifiers and must be validated against supported keys and parent/grade constraints.
- Approved-index `gradeName`, `subjectName`, `componentName`, `displayName`, or equivalent explicit display fields are presentation values and should be preferred when non-empty.
- If a display field is absent, use the mapper's Arabic fallback label.
- Never infer a key from an Arabic display string.
- Never accept an unknown key merely because its display string looks familiar.

This separation allows display terminology to evolve without changing stable Room keys or duplicating identity detection in multiple layers.

## 4. Workspace path and index precedence

The active image-first Workspace path is `<gradeKey>/<editionKey>/<subjectKey>/[<componentKey>/]<partKey>/`. The component segment is omitted when the subject does not define one. A standalone source uses P01 or P02; a merged source uses BOTH. Room owns book identity and approved index metadata; page images remain files under this relative Workspace path.

The approved Room index is authoritative for unit/lesson structure and reviewed page ranges. The registered Room book plus canonical path are authoritative for identity. For image-first books, lesson ranges resolve to numbered page images; an optional derived lesson PDF is not the source of truth.

## Current registration and review rules

- Catalog seeding is idempotent. Built-in keys are stable; administrator display-name overrides and aliases must survive reopen and upgrade.
- ZIP/SAF import must not invent grade, subject or component keys from unknown path segments. Unknown or ambiguous segments require explicit mapping/review.
- No synthetic component folder is created for subjects without components.
- The image archive contains `cover.png` plus numbered content images directly under the part directory. Room does not store one record or BLOB per page.
- The first PDF page is cover-only. Physical PDF page 2 maps to image `1.png`; AI index v3 lesson ranges use direct image-sequence coordinates, while legacy physical PDF ranges retain their legacy mapping.

## 5. Mapper change policy

A new key may be added only when the application-owned curriculum definition or a canonical template establishes it. A coordinated change must update:
1. approved built-in curriculum catalog or an explicitly reviewed administrator catalog change;
2. this catalog;
3. `BookMetadataMapper`;
4. mapper and workspace-binding tests.

Do not introduce a second key to accommodate a display-name variation.
