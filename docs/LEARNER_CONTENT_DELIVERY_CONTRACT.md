# Learner Content Delivery Contract

**Status:** Structured interactive lesson, book-question provenance/linking, and educational-activities presentation implemented; focused CI validation is in progress. APK assembly and full end-to-end device validation are not claimed.
**Related:** Architecture Issue #9; Learner feature Issue #10.

## 1. Source artifacts are not learner content

- The lesson text file and its extracted text are authoring/source artifacts.
- Teachers and Studio may use this text for quick review, adding content, and AI-assisted generation.
- Selecting the text source must allow AI preparation without attaching the lesson PDF.
- PDF remains an optional alternative input. The source-selection decision must be explicit.
- The raw source text must never be rendered in the learner experience.

## 2. Learner presentation decision

| Lesson resources | Learner initial view | Forbidden fallback |
|---|---|---|
| PDF exists | PDF viewer | Raw source text or combined PDF + raw text |
| No PDF; published interactive lesson exists | Open interactive lesson directly | Raw source text |
| No PDF; no published interactive lesson | Interactive tab with preparation/unavailable message | Blank PDF viewer or raw source text |
| Interactive draft exists but is not published | Do not expose draft | Any preview of draft content to learner |

Approved explanation/summary and quiz are separate learner features and do not turn the raw source file into learner content.

## 3. Interactive lesson contract

- `EDUCATIONAL_ACTIVITIES` is the single task for independent lesson activities (experiments, simulations, games, challenges and applications). The old persisted task ID `interactive` is accepted only as a compatibility alias and resolves to `EDUCATIONAL_ACTIVITIES`.
- `INTERACTIVE_LESSON` is the complete explanatory lesson, not an activity list. It includes an objective, introduction, ordered explanation sections, worked examples/visual descriptions, interactive checkpoints, key study points and a final summary.
- `SOURCE_QUESTIONS` extracts the book's questions and adds them to the Question Bank with `sourceType = BOOK_EXTRACTED` and the source page when known. The original question prompt and options are preserved and made read-only in the editor.
- A source question is inserted as unreviewed. If the source does not provide an answer key, the teacher must add the answer key as grading metadata before marking it reviewed. The app does not invent an answer.
- The interactive lesson stores only IDs in `bookQuestionIds`; the learner resolves those IDs to the approved `BOOK_EXTRACTED` records in the Question Bank. Question text/options are not copied into the lesson JSON and no duplicate question record is created by lesson generation.
- Interactive lesson checkpoints and educational-activity checkpoints remain separate from official Question Bank rows.
- All AI outputs remain drafts until validation and teacher approval. Activity packages are published only through the explicit approval/publish flow.
- All AI outputs remain drafts until validation, teacher review, explicit approval and publication.

## 4. Source selection and provenance

- Studio passes the selected lesson text as source text. The explicit PDF attachment checkbox controls whether PDF pages are also attached; when unchecked, the request is text-only, and when checked the author explicitly requests text plus PDF pages.
- PDF attachment is optional; an available PDF is not a prerequisite for text-based generation.
- Draft provenance retains the source index/PDF hashes and the prompt/request evidence available to the existing draft contract. A dedicated persisted source-mode enum is still a possible follow-up if audit reporting needs to distinguish text-only from text-plus-PDF independently of the request evidence.
- The learner UI must not request or load raw lesson text.

## 5. Current implementation

Implemented in learner presentation:
- Removed raw lesson text state loading and reader from StudentStudyDialog's source-content tab.
- Removed source-text state collection and callback wiring from the learner composition path.
- PDF is the only content displayed in the PDF tab.
- When no PDF exists, the PDF tab is omitted and the interactive tab is selected.
- If no published interactive package is available, the interactive tab displays a preparation message.
- Published package visibility and existing draft approval/publication gates remain in place.

Implemented in Studio, repository and learner presentation:
- `SOURCE_QUESTIONS` uses a fixed JSON contract and a read-only preview. Approval imports the verbatim question text/options as `BOOK_EXTRACTED` Question Bank records; duplicate detection is source-aware so an identical AI-generated question does not erase the book provenance.
- Book-question text/options and rationale are locked in the Question Bank editor. The source label and source page are visible. A missing answer key blocks review for graded quizzes.
- `INTERACTIVE_LESSON` uses a fixed JSON schema and strict parser. Generation receives only approved book-question IDs for the selected lesson; the parser and approval path reject unknown or unapproved IDs.
- The learner's interactive lesson view renders explanation sections, examples, study points, summary and checkpoint controls. Linked book questions are resolved from the Question Bank and the quiz action submits those same bank records.
- `EDUCATIONAL_ACTIVITIES` replaces the old task choice. It produces structured activity packages with activity kind and `BOOK_EXTRACTED`/`AI_CREATED` provenance labels. Published activities appear under «أنشطة تعليمية» as a supplement to the complete lesson.
- The legacy direct-file `lesson.interactivePath` fallback is no longer treated as a published lesson in the learner view. Only an approved `INTERACTIVE_LESSON` draft is used as the no-PDF lesson fallback; published activity packages remain supplementary.
- No Room entity, migration or database version change was made.

Remaining validation/limitations:
- Focused GitHub CI must pass before this implementation is accepted. The current workflow does not assemble an APK; no APK build is claimed.
- A full Android device/UI run from generation through approval and learner rendering remains a separate validation step.
- Visual descriptions are currently rendered as lesson text/Markdown; this slice does not create real 3D/glTF simulations. Activity games and simulations use the existing checkpoint, ordering and matching interaction engine rather than a general-purpose physics simulator.
- Text preservation is enforced by the extraction contract, parser, provenance and read-only source fields. OCR-to-source character-by-character comparison is not implemented; teacher review remains mandatory.

See Issue #10 for the implementation plan and acceptance tests.
