package com.example.data.workspace

import java.util.Locale

/**
 * Canonical curriculum metadata defaults and key validation.
 *
 * Keys are identifiers, not display labels. Unknown keys are never guessed,
 * normalized from arbitrary text, or replaced with a default subject/grade.
 * Add built-in keys only when the curriculum model explicitly defines them; administrator aliases
 * are stored separately in Room and never change canonical identifiers.
 */
object BookMetadataMapper {
    const val CATALOG_VERSION = "curriculum-catalog.v3"

    data class BookDisplayMetadata(
        val gradeKey: String?,
        val gradeName: String?,
        val subjectKey: String?,
        val subjectName: String?,
        val componentKey: String?,
        val componentName: String?,
        val isKnown: Boolean
    )

    private val grades = linkedMapOf(
        "G01" to "الصف الأول الأساسي",
        "G02" to "الصف الثاني الأساسي",
        "G03" to "الصف الثالث الأساسي",
        "G04" to "الصف الرابع الأساسي",
        "G05" to "الصف الخامس الأساسي",
        "G06" to "الصف السادس الأساسي",
        "G07" to "الصف السابع الأساسي",
        "G08" to "الصف الثامن الأساسي",
        "G09" to "الصف التاسع الأساسي",
        "G10" to "الصف الأول الثانوي (العاشر)",
        "G11" to "الصف الثاني الثانوي (الحادي عشر)",
        "G12" to "الصف الثالث الثانوي (الثاني عشر)"
    )

    private val subjects = linkedMapOf(
        "ARAB" to "اللغة العربية",
        "ISL" to "التربية الإسلامية",
        "QUR" to "القرآن الكريم وعلومه",
        "MATH" to "الرياضيات",
        "SOC" to "الدراسات الاجتماعية",
        "ENG" to "اللغة الإنجليزية",
        "COMP" to "الحاسوب وتقنية المعلومات",
        "BIO" to "الأحياء",
        "CHEM" to "الكيمياء",
        "PHYS" to "الفيزياء",
        "SCI" to "العلوم"
    )

    // Canonical built-in section keys. Subject membership is seeded into Room below.
    private val components = linkedMapOf(
        "GEO" to "الجغرافيا",
        "HIST" to "التاريخ",
        "TARBIA" to "التربية الوطنية",
        "COURSE" to "كتاب الطالب (Course)",
        "WORKBOOK" to "كتاب الأنشطة (Workbook)"
    )

    // Defaults reflect the supported multi-book curriculum structure:
    // Social Studies has separate geography/history/civics books; English has Course/Workbook.
    // Science remains a single book and deliberately has no COURSE section.
    private val defaultSubjectComponents = mapOf(
        "SOC" to listOf("GEO", "HIST", "TARBIA"),
        "ENG" to listOf("COURSE", "WORKBOOK")
    )

    fun defaultComponentsForSubject(subjectKey: String?): Map<String, String> {
        val subject = normalizeSubjectKey(subjectKey) ?: return emptyMap()
        return defaultSubjectComponents[subject].orEmpty()
            .mapNotNull { key -> components[key]?.let { key to it } }
            .toMap()
    }

    fun isDefaultComponentForSubject(subjectKey: String?, componentKey: String?): Boolean {
        val subject = normalizeSubjectKey(subjectKey) ?: return false
        val component = normalizeComponentKey(componentKey) ?: return false
        return component in defaultSubjectComponents[subject].orEmpty()
    }


    private val terms = linkedMapOf(
        "TERM_1" to "الفصل الدراسي الأول",
        "TERM_2" to "الفصل الدراسي الثاني"
    )

    private val basicGrades = (1..9).map { "G%02d".format(Locale.ROOT, it) }.toSet()
    private val COMPONENT_KEY_REGEX = Regex("^[A-Z][A-Z0-9_]{1,31}$")
    private val secondaryGrades = setOf("G10", "G11", "G12")

    fun allGrades(): Map<String, String> = grades.toMap()
    fun allSubjects(): Map<String, String> = subjects.toMap()
    fun allComponents(): Map<String, String> = components.toMap()
    fun allTerms(): Map<String, String> = terms.toMap()

    fun defaultSubjectsForGrade(gradeKey: String?): List<String> {
        val grade = normalizeGradeKey(gradeKey) ?: return emptyList()
        return subjects.keys.filter { subject ->
            when {
                subject == "SCI" && grade !in basicGrades -> false
                subject in setOf("BIO", "CHEM", "PHYS") && grade !in secondaryGrades -> false
                else -> true
            }
        }
    }

    fun normalizeTermKey(raw: String?): String? {
        val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (clean.isEmpty() || clean == "NONE") return null
        return when (clean) {
            "P01", "TERM1", "TERM_1", "S01", "SEM1" -> "TERM_1"
            "P02", "TERM2", "TERM_2", "S02", "SEM2" -> "TERM_2"
            else -> clean.takeIf { COMPONENT_KEY_REGEX.matches(it) }
        }
    }

    fun termDisplayName(termKey: String?, declaredTermName: String? = null): String? {
        val normalized = normalizeTermKey(termKey) ?: return null
        return declaredTermName?.trim()?.takeIf { it.isNotEmpty() } ?: terms[normalized]
    }

    /** Accept canonical G01..G12 and compact G1..G9 forms only. Unknown input returns null. */
    fun normalizeGradeKey(raw: String?): String? {
        val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (clean.isEmpty()) return null
        val canonical = when {
            Regex("^G\\d{2}$").matches(clean) -> clean
            Regex("^G[1-9]$").matches(clean) -> "G0${clean.last()}"
            else -> return null
        }
        return canonical.takeIf { grades.containsKey(it) }
    }

    fun normalizeSubjectKey(raw: String?): String? {
        val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return clean.takeIf { subjects.containsKey(it) }
    }

    fun normalizeComponentKey(raw: String?): String? {
        val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (clean.isEmpty() || clean == "NONE") return null
        return clean.takeIf { COMPONENT_KEY_REGEX.matches(it) }
    }

    fun gradeDisplayName(gradeKey: String?, declaredGradeName: String? = null): String? {
        val normalized = normalizeGradeKey(gradeKey) ?: return null
        return declaredGradeName?.trim()?.takeIf { it.isNotEmpty() } ?: grades[normalized]
    }

    fun gradeBadgeLabel(gradeKey: String?, declaredGradeName: String? = null): String {
        val normalized = normalizeGradeKey(gradeKey) ?: return ""
        val label = gradeDisplayName(normalized, declaredGradeName) ?: return normalized
        return "$normalized • $label"
    }

    fun subjectDisplayName(subjectKey: String?, declaredSubjectName: String? = null): String? {
        val normalized = normalizeSubjectKey(subjectKey) ?: return null
        return declaredSubjectName?.trim()?.takeIf { it.isNotEmpty() } ?: subjects[normalized]
    }

    fun subjectDisplayWithComponent(
        subjectKey: String?,
        componentKey: String? = null,
        declaredSubjectName: String? = null,
        declaredComponentName: String? = null
    ): String {
        val subject = subjectDisplayName(subjectKey, declaredSubjectName).orEmpty()
        val component = componentDisplayName(componentKey, declaredComponentName)
        return if (component != null && subject.isNotBlank()) "$subject • $component" else subject.ifBlank { component.orEmpty() }
    }

    fun componentDisplayName(componentKey: String?, declaredComponentName: String? = null): String? {
        val normalized = normalizeComponentKey(componentKey) ?: return null
        return declaredComponentName?.trim()?.takeIf { it.isNotEmpty() } ?: components[normalized]
    }

    fun isValidBookIdentity(gradeKey: String?, subjectKey: String?, componentKey: String?): Boolean {
        val grade = normalizeGradeKey(gradeKey) ?: return false
        val subject = normalizeSubjectKey(subjectKey) ?: return false
        val rawComponent = componentKey?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val component = if (rawComponent.isEmpty() || rawComponent == "NONE") null
            else normalizeComponentKey(rawComponent) ?: return false

        if (subject == "SCI" && grade !in basicGrades) return false
        if (subject in setOf("BIO", "CHEM", "PHYS") && grade !in secondaryGrades) return false
        return true
    }

    fun mapBookMetadata(
        gradeKey: String?,
        subjectKey: String?,
        componentKey: String?,
        declaredGradeName: String? = null,
        declaredSubjectName: String? = null,
        declaredComponentName: String? = null
    ): BookDisplayMetadata {
        val grade = normalizeGradeKey(gradeKey)
        val subject = normalizeSubjectKey(subjectKey)
        val rawComponent = componentKey?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val component = if (rawComponent.isEmpty() || rawComponent == "NONE") null
            else normalizeComponentKey(rawComponent)
        val valid = isValidBookIdentity(grade, subject, componentKey)
        return BookDisplayMetadata(
            gradeKey = grade,
            gradeName = gradeDisplayName(grade, declaredGradeName),
            subjectKey = subject,
            subjectName = subjectDisplayName(subject, declaredSubjectName),
            componentKey = component,
            componentName = componentDisplayName(component, declaredComponentName),
            isKnown = valid
        )
    }
}
