package com.example.data.ai

import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.BookIndexSchemaSpec
import com.example.model.LessonRef
import com.example.model.PromptBlueprintSpec
import com.example.model.TaskType

object BookIndexPromptRegistry {

    val blueprints: List<PromptBlueprintSpec> = listOf(
        PromptBlueprintSpec(
            id = "prompt_explanation",
            task = TaskType.EXPLANATION,
            titleAr = "مخطط شرح الدرس المنهجي",
            subtitleAr = "تهيئة المفاهيم، خطوات الشرح، أمثلة محلولة، وملخص ختامي مرتبط بالصفحات",
            sourcePath = "prompts/book_indexing/lesson_explanation.prompt.md",
            roleInstruction = "شرح مبسط ومنظم مع أمثلة محلولة وملخص ختامي",
            outputContract = "عناوين رئيسية واضحة + خطوات مرقمة + مثال تطبيقي + قاعدة ذهبية في الختام",
            quickInstructions = "قسّم الشرح إلى 3 خطوات متدرجة، وأضف مثالاً من الحياة اليومية مع خلاصة مركزة في النهاية."
        ),
        PromptBlueprintSpec(
            id = "prompt_summary",
            task = TaskType.SUMMARY,
            titleAr = "مخطط التلخيص المركّز",
            subtitleAr = "تقطير المفاهيم والقوانين الأساسية في نقاط منظمة وسريعة المراجعة",
            sourcePath = "prompts/book_indexing/lesson_summary.prompt.md",
            roleInstruction = "ملخص مركز ومنظم لأهم أفكار ومفاهيم الدرس في نقاط واضحة",
            outputContract = "الفكرة المحورية + 4 إلى 6 نقاط مركزة + تذكير بصري/مقارنة سريعة",
            quickInstructions = "اعرض الفكرة الرئيسية أولاً ثم لخّص المفاهيم الأساسية في نقاط قصيرة مع جدول مقارنة إن أمكن."
        ),
        PromptBlueprintSpec(
            id = "prompt_objectives",
            task = TaskType.OBJECTIVES,
            titleAr = "مخطط الأهداف السلوكية ومؤشرات الأداء",
            subtitleAr = "صياغة أهداف قابلة للقياس ومؤشرات تحقق ومفردات مفتاحية",
            sourcePath = "prompts/book_indexing/learning_objectives.prompt.md",
            roleInstruction = "أهداف تعلم سلوكية قابلة للقياس ومفردات مفتاحية مع تعريفاتها",
            outputContract = "JSON: objectives[] مع key, title, description, performanceIndicator, cognitiveLevel, sourceEvidence, priority",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "objectives": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "key": { "type": "STRING" },
                          "title": { "type": "STRING" },
                          "description": { "type": "STRING" },
                          "performanceIndicator": { "type": "STRING" },
                          "cognitiveLevel": { "type": "STRING", "enum": ["remember", "understand", "apply", "analyze", "evaluate", "create"] },
                          "sourceEvidence": { "type": "STRING" },
                          "priority": { "type": "STRING", "enum": ["CORE", "ENRICHMENT"] }
                        },
                        "required": ["key", "title", "performanceIndicator", "cognitiveLevel", "sourceEvidence"],
                        "additionalProperties": false
                      }
                    }
                  },
                  "required": ["objectives"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = "صُغ أهدافاً سلوكية قابلة للقياس، وحدّد مستوى بلوم المعدّل لكل هدف من (remember, understand, apply, analyze, evaluate, create) دون إجبار الدرس على تغطية المستويات الستة. أرفق مؤشر تحقق ودليل مصدر وأخرج JSON فقط."
        ),
        PromptBlueprintSpec(
            id = "prompt_vocabulary",
            task = TaskType.VOCABULARY,
            titleAr = "مخطط باني المفردات السياقي",
            subtitleAr = "استخراج المصطلحات والمفاهيم مع التعريف الميسر والمثال النصي",
            sourcePath = "prompts/book_indexing/vocabulary_builder.prompt.md",
            roleInstruction = "مسرد مفردات ومصطلحات الدرس الأساسية مع التعريف المبسط ومثال سياقي لكل مصطلح",
            outputContract = "المصطلح • المعنى المبسط • مثال سياقي من الدرس • تنبيه لعدم الخلط",
            quickInstructions = "استخرج 6 مصطلحات رئيسية من الدرس، وعرّف كل منها بلغة مبسطة مع مثال سياقي دقيق."
        ),
        PromptBlueprintSpec(
            id = "prompt_worked_examples",
            task = TaskType.WORKED_EXAMPLES,
            titleAr = "مخطط الأمثلة المحلولة خطوة بخطوة",
            subtitleAr = "حل نموذجي مشروح السبب لكل خطوة مع تمرين تحقّق فوري",
            sourcePath = "prompts/book_indexing/worked_examples.prompt.md",
            roleInstruction = "سلسلة أمثلة محلولة خطوة بخطوة مع توضيح سبب كل خطوة وتدريب مماثل للطالب",
            outputContract = "المعطيات -> الخطوة 1 (مع التعليل) -> النتيجة النهائية -> تدريب تطبيقي مماثل",
            quickInstructions = "قدّم مثالين محلولين بتسلسل الخطوات مع تعليل كل خطوة، واختم بتمرين موجّه للطالب."
        ),
        PromptBlueprintSpec(
            id = "prompt_review",
            task = TaskType.LESSON_REVIEW,
            titleAr = "مخطط المراجعة الشاملة وتصحيح المفاهيم",
            subtitleAr = "خريطة أفكار، الأخطاء الشائعة وتصحيحها، وقائمة استذكار نهائية",
            sourcePath = "prompts/book_indexing/lesson_review.prompt.md",
            roleInstruction = "مراجعة شاملة مركزة للدرس تشمل خريطة الأفكار وأبرز الأخطاء الشائعة ونقاط الاستذكار السريع",
            outputContract = "ملخص هرمي + 3 أخطاء شائعة وتصويبها + قائمة تحقق قبل الاختبار",
            quickInstructions = "اجمع نقاط الدرس في خريطة ذهنية نصية وحدد أبرز 3 أخطاء يقع فيها الطلاب مع تصحيحها."
        ),
        PromptBlueprintSpec(
            id = "prompt_difficulty_adapter",
            task = TaskType.DIFFICULTY_ADAPTER,
            titleAr = "مخطط مواءمة المستويات (3 مسارات)",
            subtitleAr = "تفريق المحتوى إلى: ميسر للمبتدئ، قياسي، وإثرائي للمتقدم",
            sourcePath = "prompts/book_indexing/difficulty_adapter.prompt.md",
            roleInstruction = "إعادة صياغة متدرجة لمحتوى الدرس في ثلاثة مستويات (مبسط للمبتدئ، قياسي، وإثرائي للمتقدم)",
            outputContract = "مسار تأسيسي ميسر + مسار صفي قياسي + تحدٍّ إثرائي متعمق",
            quickInstructions = "أعد صياغة المفهوم الرئيسي في ثلاثة مستويات متدرجة مع نشاط قصير لكل مستوى."
        ),
        PromptBlueprintSpec(
            id = "prompt_questions",
            task = TaskType.QUESTIONS,
            titleAr = "مخطط بنك الأسئلة القياسي",
            subtitleAr = "أسئلة متعددة الأنماط مع الإجابة والتفسير والصعوبة وربط الصفحة المرجعية",
            sourcePath = "prompts/book_indexing/question_bank.prompt.md",
            roleInstruction = "بنك أسئلة مع الخيارات والإجابة الصحيحة والتفسير ومستوى الصعوبة وربط كل سؤال بالصفحة المرجعية",
            outputContract = "رقم السؤال + الخيارات أو صيغة التوصيل/الترتيب + الإجابة: + التفسير: + الصعوبة: أو مصفوفة JSON",
            schemaSnippet = QuestionResponseContract.schemaJson,
            quickInstructions = "نوّع الأسئلة بين الأنواع المطلوبة وحدّد conceptTag، وأدرج cognitiveLevel من (remember, understand, apply, analyze, evaluate, create) بما يطابق الأهداف المعتمدة للدرس دون اختراع مستويات غير مدعومة."
        ),
        PromptBlueprintSpec(
            id = "prompt_concepts",
            task = TaskType.CONCEPTS,
            titleAr = "استخراج المفاهيم والأهداف",
            subtitleAr = "تحديد المفاهيم الفعلية وعلاقاتها وأدلتها من نص الدرس",
            sourcePath = "prompts/book_indexing/concept_extraction.prompt.md",
            roleInstruction = "استخراج مفاهيم تعليمية محددة ومستندة إلى المصدر",
            outputContract = "JSON: concepts[] مع key, title, description, sourceEvidence, objectiveKeys",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "concepts": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "key": { "type": "STRING" },
                          "title": { "type": "STRING" },
                          "description": { "type": "STRING" },
                          "sourceEvidence": { "type": "STRING" },
                          "objectiveKeys": { "type": "ARRAY", "items": { "type": "STRING" } }
                        },
                        "required": ["key", "title", "description", "sourceEvidence", "objectiveKeys"],
                        "additionalProperties": false
                      }
                    }
                  },
                  "required": ["concepts"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = "استخرج المفاهيم التعليمية واربط كل مفهوم بمفتاح هدف أو أكثر من قائمة الأهداف المعتمدة. أخرج JSON فقط."
        ),
        PromptBlueprintSpec(
            id = "prompt_source_questions",
            task = TaskType.SOURCE_QUESTIONS,
            titleAr = "استخراج أسئلة الكتاب",
            subtitleAr = "استخراج حرفي للأسئلة مع الصفحة وتصنيف نوع المصدر عندما يدل عليه عنوان الصفحة",
            sourcePath = "prompts/book_indexing/source_question_extraction.prompt.md",
            roleInstruction = "استخراج حرفي لأسئلة المصدر مع وسم نوعها الظاهر دون تخمين",
            outputContract = "JSON: questions[] مع type, prompt, options, correctAnswer, sourcePages, classification, sourceCategory؛ لا تضع إجابة غير ظاهرة في المصدر",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "questions": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "type": { "type": "STRING" },
                          "prompt": { "type": "STRING" },
                          "options": { "type": "ARRAY", "items": { "type": "STRING" } },
                          "correctAnswer": { "type": "STRING" },
                          "sourcePages": { "type": "STRING" },
                          "classification": { "type": "STRING" },
                          "sourceCategory": {
                            "type": "STRING",
                            "enum": ["book_question", "self_test", "exercise", "lesson_question", "general", "unknown"]
                          }
                        },
                        "required": ["prompt", "sourceCategory"],
                        "additionalProperties": false
                      }
                    }
                  },
                  "required": ["questions"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = "انقل نصوص الأسئلة والخيارات حرفياً وبالترتيب. صنّف المصدر في sourceCategory فقط عندما يدل عليه عنوان أو تنسيق واضح: book_question أو self_test أو exercise أو lesson_question أو general؛ وإلا استخدم unknown. أضف تصنيف الموضوع في classification دون تعديل نص السؤال. لا تضف إجابات غير ظاهرة، وأخرج JSON فقط."
        ),
        PromptBlueprintSpec(
            id = "prompt_interactive_lesson",
            task = TaskType.INTERACTIVE_LESSON,
            titleAr = "تصميم درس تفاعلي شارح",
            subtitleAr = "شرح مرئي متدرج باستخدام النصوص والمخططات والعمليات والمقارنات ونقاط التحقق",
            sourcePath = "prompts/book_indexing/interactive_lesson.prompt.md",
            roleInstruction = "تصميم درس شارح موجز وعالي الوضوح، يركز حصراً على المعلومات والمفاهيم التي تحقق أهداف الدرس، ويعرضها في وحدات تعلم قصيرة متسلسلة بصيغة JSON، مع وسيلة بصرية نصية عند الحاجة ونقاط تحقق قليلة مرتبطة ببنك الأسئلة المعتمد.",
            outputContract = "JSON version 1: title, objective, introduction, sections[3..6], keyPoints[3..5], summary, bookQuestionIds[], lessonPassQuizProposal؛ الدرس الشارح واقتراح أسئلة الاجتياز مخرجان في استدعاء واحد.",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "schemaVersion": { "type": "INTEGER" },
                    "title": { "type": "STRING" },
                    "objective": { "type": "STRING" },
                    "introduction": { "type": "STRING" },
                    "sections": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "id": { "type": "STRING" },
                          "title": { "type": "STRING" },
                          "conceptTag": { "type": "STRING" },
                          "explanation": { "type": "STRING" },
                          "visualType": { "type": "STRING", "enum": ["none", "diagram", "table", "process", "comparison", "timeline", "formula"] },
                          "visualDescription": { "type": "STRING" },
                          "workedExample": { "type": "STRING" },
                          "checkpoint": {
                            "type": "OBJECT",
                            "properties": {
                              "question": { "type": "STRING" },
                              "options": { "type": "ARRAY", "items": { "type": "STRING" } },
                              "answer": { "type": "STRING" }
                            },
                            "required": ["question", "options", "answer"],
                            "additionalProperties": false
                          }
                        },
                        "required": ["id", "title", "explanation"],
                        "additionalProperties": false
                      }
                    },
                    "keyPoints": { "type": "ARRAY", "items": { "type": "STRING" } },
                    "summary": { "type": "STRING" },
                    "bookQuestionIds": { "type": "ARRAY", "items": { "type": "STRING" } },
                    "lessonPassQuizProposal": {
                      "type": "OBJECT",
                      "properties": {
                        "recommendedQuestionRefs": { "type": "ARRAY", "items": { "type": "STRING" } },
                        "pendingReviewRefs": { "type": "ARRAY", "items": { "type": "STRING" } },
                        "selectionRationale": { "type": "STRING" },
                        "coverageNotes": { "type": "ARRAY", "items": { "type": "STRING" } }
                      },
                      "required": ["recommendedQuestionRefs", "pendingReviewRefs", "selectionRationale", "coverageNotes"],
                      "additionalProperties": false
                    }
                  },
                  "required": ["schemaVersion", "title", "objective", "introduction", "sections", "keyPoints", "summary", "bookQuestionIds", "lessonPassQuizProposal"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = """
                أنشئ درساً تعليمياً احترافياً موجهاً للطالب، لا مقالة مطولة ولا مجموعة أنشطة.
                الأولوية: أهداف الدرس المعتمدة ثم المفاهيم المرتبطة بها ثم المعلومات الضرورية لإتقانها.
                استخدم 3 إلى 6 أقسام قصيرة مرتبة من الأساس إلى التطبيق؛ يعالج كل قسم مفهوماً واحداً فقط.
                اجعل الشرح مباشراً ومناسباً للمرحلة الدراسية، وتجنب التكرار والمقدمات الإنشائية والمعلومات الخارجة عن المصدر.
                لا تضع أكثر من فكرة رئيسية في الفقرة. استخدم نقاطاً قصيرة عند تعداد الحقائق أو الخطوات.
                أضف visualDescription فقط عندما يوضح علاقة أو تسلسلاً أو مقارنة؛ اختر visualType من القيم المحددة، ولا تصف رسماً لا يستطيع التطبيق عرضه.
                أضف مثالاً محلولاً فقط للمفهوم الذي يحتاج تطبيقاً، واجعله قصيراً ومتدرجاً.
                اجعل نقاط التحقق قليلة ومحددة، تقيس فهماً أو تطبيقاً لهدف فعلي؛ لا تكرر سؤالاً موجوداً في بنك الأسئلة.
                اجعل keyPoints من 3 إلى 5 نقاط لا غير، واكتب summary موجزاً يراجع ما يجب أن يتقنه الطالب.
                اربط bookQuestionIds بمعرفات أسئلة الكتاب المعتمدة الواردة في السياق فقط؛ لا تخترع معرفات ولا تنسخ نصوص الأسئلة.
                أخرج أيضاً lessonPassQuizProposal وفق المخطط: recommendedQuestionRefs من مراجع question: ذات state=READY فقط، وpendingReviewRefs من مراجع question: أو source: أو generated: ذات state=PENDING_REVIEW فقط.
                اختر من المرشحين المرسلين حرفياً؛ لا تخترع مرجعاً، ولا تخلط هذه المجموعة مع bookQuestionIds.
                لا تجعل الترشيح اعتماداً أو عضوية فعلية؛ التطبيق والمعلم يحسمان الأهلية والاختيار النهائي.
                التزم حرفياً بمخطط JSON، schemaVersion=1، ولا تضف حقولاً أو HTML أو Markdown خارج JSON.
            """.trimIndent()
        ),
        PromptBlueprintSpec(
            id = "prompt_educational_activities",
            task = TaskType.EDUCATIONAL_ACTIVITIES,
            titleAr = "استخراج وابتكار الأنشطة",
            subtitleAr = "تمييز أنشطة الكتاب الأصلية عن الأنشطة الجديدة المصممة للتعلم",
            sourcePath = "prompts/book_indexing/educational_activities.prompt.md",
            roleInstruction = "إنشاء أنشطة تعليمية منظمة بصيغة JSON آمنة تشمل التجارب والمحاكاة والألعاب والتطبيقات، مع تمييز المستخرج من الكتاب عن المبتكر",
            outputContract = "JSON: schemaVersion, title, objective, steps, ordering, matching؛ وكل خطوة تصف نوع النشاط والمواد والإجراء والمخرج ومتطلبات السلامة داخل body",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "schemaVersion": { "type": "INTEGER" },
                    "title": { "type": "STRING" },
                    "objective": { "type": "STRING" },
                    "steps": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "title": { "type": "STRING" },
                          "activityType": { "type": "STRING", "enum": ["experiment", "simulation", "game", "application", "exploration"] },
                          "sourceType": { "type": "STRING", "enum": ["BOOK_EXTRACTED", "AI_CREATED"] },
                          "sourcePages": { "type": "STRING" },
                          "conceptTag": { "type": "STRING" },
                          "cognitiveLevel": { "type": "STRING", "enum": ["remember", "understand", "apply", "analyze", "evaluate", "create"] },
                          "objectiveKeys": { "type": "ARRAY", "items": { "type": "STRING" } },
                          "body": { "type": "STRING" },
                          "checkpoint": {
                            "type": "OBJECT",
                            "properties": {
                              "conceptTag": { "type": "STRING" },
                              "question": { "type": "STRING" },
                              "options": { "type": "ARRAY", "items": { "type": "STRING" } },
                              "answer": { "type": "STRING" }
                            },
                            "required": ["question", "options", "answer"],
                            "additionalProperties": false
                          }
                        },
                        "required": ["title", "body", "activityType", "sourceType", "sourcePages"],
                        "additionalProperties": false
                      }
                    },
                    "ordering": { "type": "ARRAY", "items": { "type": "STRING" } },
                    "matching": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": { "left": { "type": "STRING" }, "right": { "type": "STRING" } },
                        "required": ["left", "right"],
                        "additionalProperties": false
                      }
                    }
                  },
                  "required": ["title", "steps"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = "استخرج أنشطة الكتاب كما هي مع الصفحة والمصدر، ثم اقترح أنشطة جديدة منفصلة بوسم AI_CREATED وحدد cognitiveLevel وobjectiveKeys لكل خطوة بحسب أهداف الدرس دون إجبار تغطية المستويات الستة. أخرج JSON صالحاً وفق المخطط ولا تنشئ أسئلة بنك جديدة."
        ),
        PromptBlueprintSpec(
            id = "prompt_assessment",
            task = TaskType.ASSESSMENT,
            titleAr = "بناء تقييم الدرس",
            subtitleAr = "إعداد أداة تقييم مرتبطة بالمفاهيم والأهداف ومستويات بلوم وسلالم التقدير",
            sourcePath = "prompts/book_indexing/assessment_builder.prompt.md",
            roleInstruction = "بناء أداة تقييم متوازنة مرتبطة بأهداف الدرس ومستويات بلوم المعدّل",
            outputContract = "جدول مواصفات (الهدف × مستوى بلوم × عدد الأسئلة × الوزن)، أسئلة متنوعة، مفاتيح الإجابة ومعايير سلم تقدير (Rubric) للأسئلة المفتوحة",
            quickInstructions = "أنشئ تقييماً يقيس الأهداف والمفاهيم ولا يختبر معلومات خارج الدرس. أضف جدول مواصفات مبسطاً حسب مستوى بلوم المعدّل (دون إجبار تغطية المستويات الستة) وسلالم تقدير واضحة قابلة للقياس للأسئلة المفتوحة."
        ),
        PromptBlueprintSpec(
            id = "prompt_remediation",
            task = TaskType.REMEDIATION,
            titleAr = "بناء المحتوى العلاجي",
            subtitleAr = "تقوية مخصّصة مبنية حصرياً على مؤشرات تقييم المتعلّم المجهّلة وأخطائه في الدرس",
            sourcePath = "prompts/book_indexing/remediation_content.prompt.md",
            roleInstruction = "إعداد محتوى علاجي مخصّص مبني حصرياً على مؤشرات التقييم المجهّلة ونقاط الضعف المسجلة دون ذكر بيانات طلبة",
            outputContract = "المفهوم المستهدف، تشخيص مواضع الالتباس وفق المؤشرات، الشرح البديل، مثال محلول، تدريب متدرج وأسئلة تحقق",
            quickInstructions = "حلّل مؤشرات التقييم المجهّلة وأخطاء الأداء المرفقة ووجّه الشرح البديل والأمثلة المحلولة والتدريب المتدرج لمعالجتها بدقة دون أي أسماء أو بيانات شخصية."
        ),
        PromptBlueprintSpec(
            id = "prompt_content_review",
            task = TaskType.CONTENT_REVIEW,
            titleAr = "مراجعة صحة المحتوى",
            subtitleAr = "تدقيق علمي وتربوي ومصدري دون تعديل المحتوى الأصلي",
            sourcePath = "prompts/book_indexing/content_review.prompt.md",
            roleInstruction = "مراجع تربوي وعلمي يفحص المحتوى بالأدلة",
            outputContract = "JSON منظم: verdict, findings[], strengths[], coverage[], unresolvedQuestions[], limitations[]",
            schemaSnippet = """
                {
                  "type": "OBJECT",
                  "properties": {
                    "artifactType": { "type": "STRING", "enum": ["EDUMIN_CONTENT_REVIEW"] },
                    "schemaVersion": { "type": "STRING", "enum": ["1"] },
                    "reviewedTask": { "type": "STRING", "enum": ["explanation", "summary", "objectives", "vocabulary", "worked_examples", "lesson_review", "difficulty_adapter", "questions", "lesson_text", "concepts", "source_questions", "interactive_lesson", "educational_activities", "assessment", "remediation"] },
                    "reviewedArtifact": {
                      "type": "OBJECT",
                      "properties": {
                        "taskId": { "type": "STRING" },
                        "draftId": { "type": "STRING" },
                        "draftVersion": { "type": "INTEGER" },
                        "contentSha256": { "type": "STRING" }
                      },
                      "required": ["taskId", "draftId", "draftVersion", "contentSha256"],
                      "additionalProperties": false
                    },
                    "verdict": { "type": "STRING", "enum": ["BLOCKED", "NEEDS_TEACHER_REVIEW", "NO_BLOCKERS_FOUND"] },
                    "findings": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "id": { "type": "STRING" },
                          "category": { "type": "STRING", "enum": ["FACTUAL_ERROR", "SOURCE_MISMATCH", "MISSING_COVERAGE", "CONTRADICTION", "AMBIGUITY", "PEDAGOGICAL_QUALITY", "SCHEMA_VIOLATION", "DUPLICATION", "UNSUPPORTED_CLAIM"] },
                          "location": { "type": "STRING" },
                          "evidence": { "type": "STRING" },
                          "severity": { "type": "STRING", "enum": ["BLOCKER", "MAJOR", "MINOR", "SUGGESTION"] },
                          "rationale": { "type": "STRING" },
                          "recommendation": { "type": "STRING" }
                        },
                        "required": ["id", "category", "location", "evidence", "severity", "rationale", "recommendation"],
                        "additionalProperties": false
                      }
                    },
                    "strengths": { "type": "ARRAY", "items": { "type": "STRING" } },
                    "questionAlignment": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "questionId": { "type": "STRING" },
                          "objectiveKey": { "type": "STRING" },
                          "conceptKey": { "type": "STRING" },
                          "status": { "type": "STRING", "enum": ["ALIGNED", "PARTIAL", "MISALIGNED", "NOT_VERIFIABLE"] },
                          "evidence": { "type": "STRING" }
                        },
                        "required": ["questionId", "objectiveKey", "conceptKey", "status", "evidence"],
                        "additionalProperties": false
                      }
                    },
                    "duplicateCandidates": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "candidateId": { "type": "STRING" },
                          "comparedWith": { "type": "STRING" },
                          "similarityBasis": { "type": "STRING" },
                          "decisionRequired": { "type": "STRING" }
                        },
                        "required": ["candidateId", "comparedWith", "similarityBasis", "decisionRequired"],
                        "additionalProperties": false
                      }
                    },
                    "coverage": {
                      "type": "ARRAY",
                      "items": {
                        "type": "OBJECT",
                        "properties": {
                          "objectiveKey": { "type": "STRING" },
                          "conceptKey": { "type": "STRING" },
                          "status": { "type": "STRING", "enum": ["COVERED", "PARTIAL", "NOT_COVERED", "NOT_VERIFIABLE"] },
                          "evidence": { "type": "STRING" }
                        },
                        "required": ["objectiveKey", "conceptKey", "status", "evidence"],
                        "additionalProperties": false
                      }
                    },
                    "unresolvedQuestions": { "type": "ARRAY", "items": { "type": "STRING" } },
                    "limitations": { "type": "ARRAY", "items": { "type": "STRING" } }
                  },
                  "required": ["artifactType", "schemaVersion", "reviewedTask", "verdict", "findings", "strengths", "questionAlignment", "duplicateCandidates", "coverage", "unresolvedQuestions", "limitations"],
                  "additionalProperties": false
                }
            """.trimIndent(),
            quickInstructions = "راجع المحتوى مقابل المصدر وخريطة التعلم والأسئلة؛ تحقّق من اتساق المستوى المعرفي (تصنيف بلوم المعدّل) بين الأسئلة والأهداف دون إجبار كل درس على المستويات الستة، ونبّه فقط عند تركّز الأسئلة في التذكر رغم وجود أهداف عليا. أخرج تقرير JSON وفق المخطط فقط، ولا تعدّل المحتوى أو تعتمد أو تنشر."
        ),
        PromptBlueprintSpec(
            id = "prompt_learner_report",
            task = TaskType.LEARNER_REPORT,
            titleAr = "تقرير حالة المتعلم",
            subtitleAr = "تفسير بيانات المحاولات والإتقان ونقاط القوة والتوصيات",
            sourcePath = "prompts/book_indexing/learner_report.prompt.md",
            roleInstruction = "تحليل أدلة أداء المتعلم دون استنتاجات غير مدعومة",
            outputContract = "الأدلة، نقاط القوة، المفاهيم التي تحتاج دعماً، التوصيات وحدود البيانات",
            quickInstructions = "استخدم سجل محاولات حقيقياً فقط؛ لا تنشئ تقريراً شخصياً من محتوى الكتاب وحده."
        ),
        PromptBlueprintSpec(
            id = "prompt_lesson_text",
            task = TaskType.LESSON_TEXT,
            titleAr = "مخطط استخراج وحفظ المحتوى النصي للدرس",
            subtitleAr = "استخراج أمين لنص الدرس من ملف PDF وحفظه في قاعدة البيانات مرتبطاً بالفهرس",
            sourcePath = "prompts/book_indexing/lesson_text.prompt.md",
            roleInstruction = "استخراج المحتوى النصي الكامل للدرس من نسخة ملف PDF المرفقة بأمانة وتنظيمه في أقسام واضحة لحفظه كمرجع للدرس",
            outputContract = "JSON يحتوي title, sourcePages, sections[](heading, body), plainText",
            schemaSnippet = """
                {
                  "title": "عنوان الدرس",
                  "sourcePages": "5–8",
                  "sections": [
                    {
                      "heading": "عنوان القسم أو الفكرة",
                      "body": "النص الكامل المستخرج من صفحات الدرس"
                    }
                  ],
                  "plainText": "النص الكامل المتصل للدرس كما ورد في المصدر"
                }
            """.trimIndent(),
            quickInstructions = "استخرج كامل نص الدرس من ملف PDF المرفق بدقة مع الحفاظ على العناوين والتعاريف والأمثلة والرموز، وأخرجه وفق المخطط المتوقع."
        )
    )

    val schemas: List<BookIndexSchemaSpec> = listOf(
        BookIndexSchemaSpec(
            id = "schema_index",
            fileName = "workspace/Gxx/<SUBJECT>/index.json",
            titleAr = "مخطط الفهرس المرجعي للكتاب (index.json)",
            descriptionAr = "مخطط الفهرس المعتمد داخل التطبيق لتعريف الوحدات والدروس وأرقام الصفحات في الكتاب المدرسي.",
            schemaJson = """
                {
                  "schemaVersion": "edu.book_index.v3",
                  "gradeKey": "G04",
                  "gradeName": "الصف الرابع",
                  "subjectKey": "ARAB",
                  "subjectName": "اللغة العربية",
                  "title": "كتاب اللغة العربية",
                  "sourceLayout": "SINGLE_PART_FILE",
                  "sourceLayoutEvidence": "الغلاف يحدد الكتاب باعتباره الجزء الأول",
                  "partKey": "P01",
                  "pageNumberingMode": "DIRECT_IMAGE_NUMBERING",
                  "approvalStatus": "APPROVED",
                  "requiresReview": false,
                  "units": [
                    {
                      "unitKey": "unit_01",
                      "title": "الوحدة الأولى",
                      "partKey": "P01",
                      "assignmentStatus": "assigned",
                      "assignmentSource": "INDEX_EVIDENCE",
                      "assignmentEvidence": "دليل واضح من فهرس المحتويات",
                      "lessons": [
                        {
                          "lessonKey": "lesson_01",
                          "title": "عنوان الدرس الأول",
                          "printedPageStart": 1,
                          "printedPageEnd": 6
                        }
                      ]
                    }
                  ]
                }
            """.trimIndent()
        ),
        BookIndexSchemaSpec(
            id = "schema_manifest",
            fileName = "workspace/Gxx/<SUBJECT>/book_manifest.json",
            titleAr = "مخطط بطاقة الكتاب والغلاف (book_manifest.json)",
            descriptionAr = "بيانات الكتاب المرجعية ومسار الغلاف cover.png ومصدر PDF الأصلي.",
            schemaJson = """
                {
                  "manifestVersion": "edu.book_manifest.v2",
                  "gradeKey": "G04",
                  "subjectKey": "ARAB",
                  "componentKey": null,
                  "partKey": "P01",
                  "sourceLayout": "SINGLE_PART_FILE",
                  "sourceReviewStatus": "VERIFIED",
                  "sourceFileName": "science_part_1.pdf",
                  "sourceSha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                  "canonicalIndexPath": "P01/index.json",
                  "canonicalIndexSha256": "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                  "indexSha256": "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                  "partIndexes": [],
                  "totalPages": 120,
                  "pageNumberingMode": "DIRECT_IMAGE_NUMBERING",
                  "cover": "P01/cover.png",
                  "sourceMetadata": {
                    "sourceRequiresReview": false,
                    "partEvidence": "The uploaded PDF explicitly identifies itself as the standalone first part."
                  }
                }
            """.trimIndent()
        ),
        BookIndexSchemaSpec(
            id = "schema_source_questions",
            fileName = "questions/<unit>/<lesson>/book_extracted.json",
            titleAr = "مخطط أسئلة الكتاب الأصلية",
            descriptionAr = "نقل حرفي للأسئلة والخيارات مع الصفحة، دون توليد أو إعادة صياغة.",
            schemaJson = blueprints.first { it.task == TaskType.SOURCE_QUESTIONS }.schemaSnippet
        ),
        BookIndexSchemaSpec(
            id = "schema_questions",
            fileName = "questions/<unit>/<lesson>/ai_generated.json",
            titleAr = "مخطط بنك الأسئلة التفاعلي (questions.json)",
            descriptionAr = "يدعم 6 أنماط: mcq, true_false, fill_blank, ordering, matching, short_answer مع تصنيف المفهوم conceptTag.",
            schemaJson = QuestionResponseContract.schemaJson
        ),
        BookIndexSchemaSpec(
            id = "schema_interactive_lesson",
            fileName = "interactive_lessons/<unit>/<lesson>/lesson.json",
            titleAr = "مخطط الدرس التفاعلي الكامل",
            descriptionAr = "شرح الدرس وأمثلته ونقاط المذاكرة والملخص ومراجع أسئلة الكتاب المعتمدة.",
            schemaJson = blueprints.first { it.task == TaskType.INTERACTIVE_LESSON }.schemaSnippet
        ),
        BookIndexSchemaSpec(
            id = "schema_educational_activities",
            fileName = "educational_activities/<unit>/<lesson>/activities.json",
            titleAr = "مخطط الأنشطة التعليمية",
            descriptionAr = "مخطط موحد للتجارب والمحاكاة والألعاب والتطبيقات التعليمية، مع تمييز مصدر النشاط.",
            schemaJson = blueprints.first { it.task == TaskType.EDUCATIONAL_ACTIVITIES }.schemaSnippet
        ),
        BookIndexSchemaSpec(
            id = "schema_educational_activities_bundle",
            fileName = "educational_activities/<book>/<unit>/<lesson>/{index.html, interactive-engine.js, lesson.interactive.json}",
            titleAr = "مخطط تخزين حزمة الأنشطة التعليمية (HTML + JS + JSON + Room DB)",
            descriptionAr = "يخزّن مجموعة الأنشطة التعليمية في ملفات مترابطة (HTML عارض + محرك JavaScript + بيانات JSON) ويربط نقاط التحقق بسجل محاولات المتعلم.",
            schemaJson = """
                {
                  "storageLayout": {
                    "packageRoot": "edumini/packages/<grade>_<book>_<unit>_<lesson>/v<N>/",
                    "files": [
                      "index.html",
                      "interactive-engine.js",
                      "lesson.interactive.json"
                    ]
                  },
                  "databaseSync": {
                    "questionsTable": "id, workspace_id, lesson_key, concept_tag, prompt, options_json, correct_answer",
                    "questionAttemptsTable": "id, workspace_id, user_id, question_id, concept_tag, selected_answer, is_correct, source_mode"
                  },
                  "jsBridgeContract": {
                    "recordAttempt": "window.EduMiniBridge.recordQuestionAttempt(prompt, conceptTag, selected, correct, isCorrect)",
                    "complete": "window.EduMiniBridge.completeInteractive(scorePercent, earnedXp)"
                  }
                }
            """.trimIndent()
        ),
        BookIndexSchemaSpec(
            id = "schema_export_manifest",
            fileName = "manifest.json",
            titleAr = "مخطط حزمة التصدير القديمة",
            descriptionAr = "صيغة توافق قديمة لحزمة مساحة العمل؛ تحتوي بصمات SHA-256 للملفات المصدّرة.",
            schemaJson = """
                {
                  "format": "edu-mini-indexer2-1.0",
                  "workspaceId": "import-...",
                  "gradeKey": "G04",
                  "exportedAt": "2026-11-24T00:00:00Z",
                  "draftsCount": 4,
                  "questionsCount": 18,
                  "assessmentsCount": 2,
                  "files": [
                    { "path": "questions/unit_01/lesson_01/ai_generated.json", "sha256": "...", "bytes": 1420 }
                  ]
                }
            """.trimIndent()
        )
    )

    fun blueprintFor(task: TaskType): PromptBlueprintSpec {
        return blueprints.firstOrNull { it.task == task } ?: blueprints.first()
    }

    fun assemblePrompt(
        lesson: LessonRef,
        task: TaskType,
        source: String,
        extra: String,
        questionCount: Int = 5,
        questionTypeIds: List<String> = emptyList(),
        questionLanguage: String = "ar",
        attachedPdfPagesCount: Int = 0,
        questionStyleHint: String = "",
        difficultyHint: String = "",
        promptTemplate: String = "",
        responseSchemaJson: String = "",
        responseFormat: String = "text"
    ): String {
        val safeCount = questionCount.coerceIn(1, 30)
        val blueprint = blueprintFor(task)
        val taskInstruction = task.labelAr
        val requestedQuestionTypes = QuestionResponseContract.effectiveTypes(questionTypeIds)
        val typeDistribution = if (task == TaskType.QUESTIONS) {
            QuestionResponseContract.expectedDistribution(safeCount, questionTypeIds)
        } else {
            emptyMap()
        }
        val languageInstruction = when (questionLanguage.trim().lowercase()) {
            "en" -> "English"
            "ar_en" -> "Arabic and English (bilingual question and answer text)"
            else -> "Arabic"
        }
        return buildString {
            append("أنت مساعد إعداد محتوى تعليمي. أنشئ ")
            append(taskInstruction)
            append(" للصف ")
            append(CurriculumDisplayFormatter.gradeDisplayName(lesson.grade))
            append("، الكتاب ")
            append(lesson.bookTitle)
            append("، الوحدة ")
            append(lesson.unitTitle)
            append("، الدرس ")
            append(lesson.title)
            if (!lesson.pageRange.isNullOrBlank()) {
                append(" (الصفحات المرجعية: ")
                append(lesson.pageRange)
                append(")")
            }
            append(".\n")
            append("التزم بالمصدر ولا تخترع معلومات أو صفحات. اجعل المحتوى منظمًا وقابلاً للتحرير.\n")
            append("مخطط المهمة المرجعي: ${blueprint.sourcePath}\n")
            if (blueprint.outputContract.isNotBlank()) {
                append("مخطط الخرج المتوقع: ${blueprint.outputContract}\n")
            }
            if (task == TaskType.QUESTIONS) {
                append("العدد الإجمالي المطلوب من الأسئلة: $safeCount، وليس العدد لكل نوع.\n")
            } else if (task == TaskType.EDUCATIONAL_ACTIVITIES) {
                append("عدد الأنشطة المستهدف: $safeCount، مع تنويع الأنواع عند ملاءمتها للدرس.\n")
            }
            if (task == TaskType.QUESTIONS) {
                append("لغة نص السؤال والخيارات والإجابة والتفسير: $languageInstruction.\n")
                append("أنواع الأسئلة المسموح بها حصراً: ${requestedQuestionTypes.joinToString(", ") { "${it.id} (${it.labelAr})" }}. لا تنتج أي نوع خارج هذه القائمة.\n")
                append("التوزيع المطلوب للعدد الإجمالي حسب النوع: ${typeDistribution.entries.joinToString(", ") { "${it.key}=${it.value}" }}. التزم بالأعداد المحددة لكل نوع.\n")
            }
            if (questionStyleHint.isNotBlank()) append("تنسيق/تنويع العناصر المطلوب: $questionStyleHint.\n")
            if (difficultyHint.isNotBlank()) append("مستوى الصعوبة المطلوب (قيمة difficulty في JSON): $difficultyHint. استخدم هذه القيمة المعيارية كما هي.\n")
            if (promptTemplate.isNotBlank()) {
                append("\nتعليمات المهمة المرجعية من ملف ${blueprint.sourcePath}:\n")
                append(promptTemplate.trim())
                append("\n")
            }
            if (responseFormat.equals("json", ignoreCase = true) || responseSchemaJson.isNotBlank()) {
                append("أخرج استجابة منظمة وفق مخطط الاستجابة المرفق، دون Markdown أو نص خارج البنية المطلوبة.\n")
            }
            if (responseSchemaJson.isNotBlank()) {
                append("\nمخطط الاستجابة المعتمد من القالب (لا تغيّر أسماء الحقول أو أنواعها):\n")
                append(responseSchemaJson.trim())
                append("\n")
            }
            if (attachedPdfPagesCount > 0) {
                append("ملاحظة: ملف PDF الأصلي للدرس مرفق مع البرومبت كمدخل متعدد الوسائط؛ استخدم محتواه والصفحات المرجعية المحددة.\n")
            }
            if (source.isNotBlank()) {
                append("المصدر النصي:\n")
                append(source)
            } else {
                append("المصدر النصي: اعتمد على صفحات PDF المرفقة وبيانات الدرس.\n")
            }
            if (extra.isNotBlank()) {
                append("\nتوجيه إضافي:\n")
                append(extra)
            }
            when (task) {
                TaskType.SOURCE_QUESTIONS -> append("\nقيد إلزامي: انقل السؤال والخيارات كما وردت حرفياً. صنّف نوع المصدر في sourceCategory فقط إذا ظهر عنوان أو تنسيق صريح؛ القيم: book_question, self_test, exercise, lesson_question, general, unknown. لا تخمّن التصنيف ولا تضف إجابة أو صفحة غير ظاهرة. أخرج JSON فقط.")
                TaskType.INTERACTIVE_LESSON -> append("\nقيد إلزامي (المحتوى التفاعلي واختبار الاجتياز): أنشئ الدرس واقتراح مجموعة اجتياز ضمن الاستجابة نفسها. اختر recommendedQuestionRefs من المرشحين question: ذات state=READY فقط، وpendingReviewRefs من مرشحي pending فقط. لا تخترع مراجع ولا تنسخ نصوص الأسئلة في الدرس. هذا اقتراح للمعلم وليس اعتماداً أو تفعيلًا لعضوية الاجتياز.")
                TaskType.EDUCATIONAL_ACTIVITIES -> append("\nقيد إلزامي (الأنشطة التفاعلية): ميّز BOOK_EXTRACTED عن AI_CREATED، ولا تنشئ أسئلة بنك أسئلة أو تقارير علاجية ضمن الأنشطة. أخرج JSON متوافقاً مع المخطط فقط.")
                TaskType.QUESTIONS -> append("\nقيد إلزامي (بنك الأسئلة): أنتج أسئلة تقويمية صالحة لبنك الأسئلة وبوابة الاجتياز مرتبطة بالمفاهيم المعتمدة ووفق مخطط JSON المعتمد فقط؛ لا تخلطها بشرح درس طويل أو بخطط تقوية علاجية.")
                TaskType.REMEDIATION -> append("\nقيد إلزامي (المحتوى العلاجي): ركّز على علاج المفاهيم الضعيفة عبر تفسير بديل وتفكيك الخطأ الشائع وتدرّج مبسّط دون أي أسماء أو بيانات شخصية للطلبة، ودون إنشاء عناصر بنك أسئلة رسمي أو التعديل على نص الدرس المرجعي.")
                TaskType.DIFFICULTY_ADAPTER -> append("\nقيد إلزامي (تكييف المستويات): أعد صياغة الشرح في 3 مسارات متدرجة (تأسيسي/قياسي/إثرائي) لمعالجة الفروق دون تعديل نص الدرس المرجعي أو توليد عناصر لبنك الأسئلة.")
                TaskType.LESSON_TEXT -> append("\nقيد إلزامي (مرجع نص الدرس): استخرج أو نظّم نص الدرس الأصلي بأمانة ليكون مرجعاً أساسياً محفوظاً للدرس دون إضافة أسئلة تقييمية أو إجابات من خارج المصدر.")
                else -> Unit
            }
        }
    }
}
