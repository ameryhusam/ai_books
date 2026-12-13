package com.example.data.ai

/**
 * Conservative, prompt-boundary redaction for common direct identifiers.
 * It intentionally avoids deleting unlabelled numeric values because lesson content
 * frequently contains equations, measurements, dates, and other meaningful numbers.
 */
object PromptPrivacySanitizer {
    private val emailPattern = Regex(
        "(?i)(?<![A-Z0-9._%+-])[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}(?![A-Z0-9.-])"
    )
    private val labelledPhonePattern = Regex(
        "(?i)((?:رقم\\s+الهاتف|الهاتف|جوال|موبايل|phone|mobile|tel)\\s*[:：]?\\s*)(?:\\+|00)?[0-9][0-9\\s().-]{5,17}[0-9]"
    )
    private val internationalPhonePattern = Regex(
        "(?<![A-Z0-9])(?:\\+|00)[0-9]{1,3}(?:[\\s().-]*[0-9]){7,12}(?![0-9])",
        RegexOption.IGNORE_CASE
    )
    private val labelledIdPattern = Regex(
        "(?i)((?:رقم\\s+الهوية|الهوية\\s+الوطنية|national\\s+id|identity\\s+number)\\s*[:：]?\\s*)[A-Z0-9-]{6,24}"
    )

    private val labelledPersonPattern = Regex(
        "(?i)((?:اسم\\s+الطالب|اسم\\s+المتعلم|اسم\\s+ولي\\s+الأمر|student\\s+name|learner\\s+name)\\s*[:：]\\s*)([^\\n\\r,;|.\\[\\]]+)"
    )

    private val protectedCurriculumTerms = setOf(
        "الطالب الرئيسي", "ولي الأمر الرئيسي", "المادة", "الدرس", "الوحدة", "الكتاب",
        "الرياضيات", "العلوم", "اللغة العربية", "التربية الإسلامية", "الدراسات الاجتماعية",
        "الفيزياء", "الكيمياء", "الأحياء", "التاريخ", "الجغرافيا", "المفهوم", "النشاط"
    )

    fun sanitize(value: String): String = sanitize(value, emptyList())

    fun sanitize(value: String, knownPersonNames: Collection<String>): String {
        if (value.isBlank()) return value
        var scrubbed = value
            .replace(emailPattern, "[REDACTED_EMAIL]")
            .replace(labelledPhonePattern) { match ->
                match.groupValues[1] + "[REDACTED_PHONE]"
            }
            .replace(internationalPhonePattern, "[REDACTED_PHONE]")
            .replace(labelledIdPattern) { match ->
                match.groupValues[1] + "[REDACTED_ID]"
            }
            .replace(labelledPersonPattern) { match ->
                match.groupValues[1] + "[متعلم]"
            }

        val nameTokens = knownPersonNames
            .asSequence()
            .map { it.trim() }
            .filter { name ->
                name.length >= 3 &&
                    name !in protectedCurriculumTerms &&
                    !name.equals("default", ignoreCase = true)
            }
            .flatMap { fullName ->
                val parts = fullName.split(Regex("\\s+")).filter { part ->
                    part.length >= 4 && part !in protectedCurriculumTerms
                }
                sequenceOf(fullName) + parts.asSequence()
            }
            .distinct()
            .sortedByDescending { it.length }
            .toList()

        for (token in nameTokens) {
            val escaped = Regex.escape(token)
            val tokenRegex = Regex("(?<![\\p{L}\\p{N}_])$escaped(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE)
            scrubbed = scrubbed.replace(tokenRegex, "[متعلم]")
        }
        return scrubbed
    }
}
