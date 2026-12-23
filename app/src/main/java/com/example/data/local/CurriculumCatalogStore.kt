package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.workspace.BookMetadataMapper
import java.util.Locale

@Entity(
    tableName = "curriculum_catalog_entries",
    primaryKeys = ["kind", "catalog_key"]
)
data class CurriculumCatalogEntryEntity(
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "catalog_key") val catalogKey: String,
    @ColumnInfo(name = "canonical_name") val canonicalName: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "is_enabled", defaultValue = "1") val isEnabled: Boolean = true,
    @ColumnInfo(name = "is_built_in", defaultValue = "1") val isBuiltIn: Boolean = true
)

@Entity(
    tableName = "curriculum_catalog_aliases",
    primaryKeys = ["kind", "normalized_alias"],
    indices = [androidx.room.Index(name = "idx_curriculum_alias_target", value = ["kind", "target_key"])]
)
data class CurriculumCatalogAliasEntity(
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "normalized_alias") val normalizedAlias: String,
    @ColumnInfo(name = "target_key") val targetKey: String,
    @ColumnInfo(name = "is_built_in", defaultValue = "0") val isBuiltIn: Boolean = false
)

@Entity(
    tableName = "curriculum_subject_components",
    primaryKeys = ["subject_key", "component_key"],
    indices = [androidx.room.Index(name = "index_curriculum_subject_components_component_key", value = ["component_key"])]
)
data class CurriculumSubjectComponentEntity(
    @ColumnInfo(name = "subject_key") val subjectKey: String,
    @ColumnInfo(name = "component_key") val componentKey: String
)

@Entity(
    tableName = "curriculum_grade_subjects",
    primaryKeys = ["grade_key", "subject_key"],
    indices = [androidx.room.Index(name = "idx_curriculum_grade_subjects_subject", value = ["subject_key"])]
)
data class CurriculumGradeSubjectEntity(
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "subject_key") val subjectKey: String
)

@Entity(
    tableName = "curriculum_grade_terms",
    primaryKeys = ["grade_key", "term_key"],
    indices = [androidx.room.Index(name = "idx_curriculum_grade_terms_term", value = ["term_key"])]
)
data class CurriculumGradeTermEntity(
    @ColumnInfo(name = "grade_key") val gradeKey: String,
    @ColumnInfo(name = "term_key") val termKey: String
)

@Entity(tableName = "catalog_seed_state")
data class CatalogSeedStateEntity(
    @androidx.room.PrimaryKey
    @ColumnInfo(name = "seed_key") val seedKey: String,
    @ColumnInfo(name = "applied_version") val appliedVersion: Int
)

@Dao
interface CurriculumCatalogDao {
    @Query("SELECT * FROM curriculum_catalog_entries WHERE kind = :kind ORDER BY catalog_key")
    suspend fun getEntries(kind: String): List<CurriculumCatalogEntryEntity>

    @Query("SELECT * FROM curriculum_catalog_entries WHERE kind = :kind AND catalog_key = :key LIMIT 1")
    suspend fun getEntry(kind: String, key: String): CurriculumCatalogEntryEntity?

    @Query("UPDATE curriculum_catalog_entries SET display_name = :displayName WHERE kind = :kind AND catalog_key = :key")
    suspend fun updateDisplayName(kind: String, key: String, displayName: String)

    @Query("UPDATE curriculum_catalog_entries SET is_enabled = :enabled WHERE kind = :kind AND catalog_key = :key")
    suspend fun setEnabled(kind: String, key: String, enabled: Boolean)

    @Query("DELETE FROM curriculum_catalog_entries WHERE kind = :kind AND catalog_key = :key")
    suspend fun deleteEntry(kind: String, key: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: CurriculumCatalogEntryEntity)

    @Query("""
        SELECT entry.* FROM curriculum_catalog_entries AS entry
        INNER JOIN curriculum_subject_components AS link
          ON link.component_key = entry.catalog_key
        WHERE entry.kind = 'COMPONENT'
          AND link.subject_key = :subjectKey
          AND entry.is_enabled = 1
        ORDER BY entry.catalog_key
    """)
    suspend fun getComponentsForSubject(subjectKey: String): List<CurriculumCatalogEntryEntity>

    @Query("""
        SELECT entry.* FROM curriculum_catalog_entries AS entry
        INNER JOIN curriculum_subject_components AS link
          ON link.component_key = entry.catalog_key
        WHERE entry.kind = 'COMPONENT'
          AND link.subject_key = :subjectKey
        ORDER BY entry.catalog_key
    """)
    suspend fun getAllComponentsForSubject(subjectKey: String): List<CurriculumCatalogEntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubjectComponent(link: CurriculumSubjectComponentEntity)

    @Query("DELETE FROM curriculum_subject_components WHERE subject_key = :subjectKey AND component_key = :componentKey")
    suspend fun deleteSubjectComponent(subjectKey: String, componentKey: String)

    @Query("DELETE FROM curriculum_subject_components WHERE subject_key = :subjectKey")
    suspend fun deleteAllComponentsForSubject(subjectKey: String)

    @Query("SELECT subject_key FROM curriculum_subject_components WHERE component_key = :componentKey")
    suspend fun getSubjectsForComponent(componentKey: String): List<String>

    @Query("SELECT * FROM curriculum_grade_subjects ORDER BY grade_key, subject_key")
    suspend fun getAllGradeSubjectsSnapshot(): List<CurriculumGradeSubjectEntity>

    @Query("SELECT subject_key FROM curriculum_grade_subjects WHERE grade_key = :gradeKey ORDER BY subject_key")
    suspend fun getSubjectKeysForGrade(gradeKey: String): List<String>

    @Query("SELECT grade_key FROM curriculum_grade_subjects WHERE subject_key = :subjectKey ORDER BY grade_key")
    suspend fun getGradeKeysForSubject(subjectKey: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGradeSubject(link: CurriculumGradeSubjectEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGradeSubjects(links: List<CurriculumGradeSubjectEntity>)

    @Query("DELETE FROM curriculum_grade_subjects WHERE grade_key = :gradeKey AND subject_key = :subjectKey")
    suspend fun deleteGradeSubject(gradeKey: String, subjectKey: String)

    @Query("DELETE FROM curriculum_grade_subjects WHERE subject_key = :subjectKey")
    suspend fun deleteAllGradesForSubject(subjectKey: String)

    @Query("DELETE FROM curriculum_grade_subjects WHERE grade_key = :gradeKey")
    suspend fun deleteAllSubjectsForGrade(gradeKey: String)

    @Query("SELECT * FROM curriculum_grade_terms ORDER BY grade_key, term_key")
    suspend fun getAllGradeTermsSnapshot(): List<CurriculumGradeTermEntity>

    @Query("SELECT term_key FROM curriculum_grade_terms WHERE grade_key = :gradeKey ORDER BY term_key")
    suspend fun getTermKeysForGrade(gradeKey: String): List<String>

    @Query("SELECT grade_key FROM curriculum_grade_terms WHERE term_key = :termKey ORDER BY grade_key")
    suspend fun getGradeKeysForTerm(termKey: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGradeTerm(link: CurriculumGradeTermEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGradeTerms(links: List<CurriculumGradeTermEntity>)

    @Query("DELETE FROM curriculum_grade_terms WHERE grade_key = :gradeKey AND term_key = :termKey")
    suspend fun deleteGradeTerm(gradeKey: String, termKey: String)

    @Query("DELETE FROM curriculum_grade_terms WHERE term_key = :termKey")
    suspend fun deleteAllGradesForTerm(termKey: String)

    @Query("DELETE FROM curriculum_grade_terms WHERE grade_key = :gradeKey")
    suspend fun deleteAllTermsForGrade(gradeKey: String)

    @Query("SELECT * FROM catalog_seed_state WHERE seed_key = :seedKey LIMIT 1")
    suspend fun getSeedState(seedKey: String): CatalogSeedStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeedState(state: CatalogSeedStateEntity)

    @Query("SELECT * FROM catalog_seed_state ORDER BY seed_key")
    suspend fun getAllSeedStatesSnapshot(): List<CatalogSeedStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeedStates(states: List<CatalogSeedStateEntity>)

    @Update
    suspend fun updateEntry(entry: CurriculumCatalogEntryEntity)

    @Transaction
    suspend fun replaceSubjectGrades(subjectKey: String, gradeKeys: Collection<String>) {
        val normalizedSubject = subjectKey.trim().uppercase(Locale.ROOT)
        deleteAllGradesForSubject(normalizedSubject)
        val links = gradeKeys
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .map { CurriculumGradeSubjectEntity(it, normalizedSubject) }
        if (links.isNotEmpty()) insertGradeSubjects(links)
    }

    @Transaction
    suspend fun replaceGradeTerms(gradeKey: String, termKeys: Collection<String>) {
        val normalizedGrade = gradeKey.trim().uppercase(Locale.ROOT)
        deleteAllTermsForGrade(normalizedGrade)
        val links = termKeys
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .map { CurriculumGradeTermEntity(normalizedGrade, it) }
        if (links.isNotEmpty()) insertGradeTerms(links)
    }

    /** Register a component and bind it to the selected subject in one transaction. */
    @Transaction
    suspend fun registerCustomComponent(subjectKey: String, key: String, displayName: String) {
        val normalizedSubject = subjectKey.trim().uppercase(Locale.ROOT)
        val normalizedKey = key.trim().uppercase(Locale.ROOT)
        val normalizedName = displayName.trim()
        require(getEntry("SUBJECT", normalizedSubject)?.isEnabled == true) {
            "Selected subject does not exist or is disabled"
        }
        require(Regex("^[A-Z][A-Z0-9_]{1,31}$").matches(normalizedKey)) {
            "Component key must contain 2–32 uppercase letters, digits or underscores"
        }
        require(normalizedName.isNotBlank()) { "Component display name cannot be blank" }
        val existing = getEntry("COMPONENT", normalizedKey)
        if (existing == null) {
            insertEntry(
                CurriculumCatalogEntryEntity(
                    kind = "COMPONENT",
                    catalogKey = normalizedKey,
                    canonicalName = normalizedName,
                    displayName = normalizedName,
                    isEnabled = true,
                    isBuiltIn = false
                )
            )
        } else {
            val linkedSubjects = getSubjectsForComponent(normalizedKey)
            if (existing.isBuiltIn && linkedSubjects.isEmpty()) {
                // Built-in component keys are suggestions only. Before the first subject
                // association, the administrator may assign the canonical display name.
                updateEntry(
                    existing.copy(
                        canonicalName = normalizedName,
                        displayName = normalizedName,
                        isBuiltIn = false
                    )
                )
            } else {
                require(
                    existing.canonicalName.equals(normalizedName, ignoreCase = true) ||
                        existing.displayName == normalizedName
                ) {
                    "Component key already exists with a different name"
                }
            }
        }
        insertSubjectComponent(CurriculumSubjectComponentEntity(normalizedSubject, normalizedKey))
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlias(alias: CurriculumCatalogAliasEntity)

    /**
     * Aliases are explicit mappings, never blind replacements. A target must exist and be enabled,
     * and an existing alias cannot silently be redirected to a different canonical key.
     */
    @Transaction
    suspend fun putAlias(alias: CurriculumCatalogAliasEntity) {
        val kind = alias.kind.trim().uppercase(Locale.ROOT)
        require(kind in setOf("GRADE", "SUBJECT", "COMPONENT", "TERM")) { "Unsupported catalog kind" }
        val normalized = alias.normalizedAlias.trim().uppercase(Locale.ROOT)
        require(normalized.isNotBlank()) { "Alias cannot be blank" }
        val target = getEntry(kind, alias.targetKey.trim().uppercase(Locale.ROOT))
            ?: throw IllegalArgumentException("Alias target does not exist")
        require(target.isEnabled) { "Alias target is disabled" }
        val existing = findAlias(kind, normalized)
        require(existing == null || existing.targetKey == target.catalogKey) {
            "Alias is already assigned to another canonical key"
        }
        val canonicalCollision = getEntry(kind, normalized)
        require(canonicalCollision == null || canonicalCollision.catalogKey == target.catalogKey) {
            "Alias conflicts with a different canonical key"
        }
        if (existing != null) return
        insertAlias(
            alias.copy(
                kind = kind,
                normalizedAlias = normalized,
                targetKey = target.catalogKey
            )
        )
    }

    @Query("SELECT * FROM curriculum_catalog_aliases WHERE kind = :kind")
    suspend fun getAliases(kind: String): List<CurriculumCatalogAliasEntity>

    @Query("SELECT * FROM curriculum_catalog_aliases WHERE kind = :kind AND normalized_alias = :alias LIMIT 1")
    suspend fun findAlias(kind: String, alias: String): CurriculumCatalogAliasEntity?

    @Query("DELETE FROM curriculum_catalog_aliases WHERE kind = :kind AND normalized_alias = :alias AND is_built_in = 0")
    suspend fun deleteCustomAlias(kind: String, alias: String)

    @Query("DELETE FROM curriculum_catalog_aliases WHERE kind = :kind AND target_key = :targetKey")
    suspend fun deleteAliasesForTarget(kind: String, targetKey: String)

    @Query("SELECT * FROM curriculum_catalog_entries ORDER BY kind, catalog_key")
    suspend fun getAllEntriesSnapshot(): List<CurriculumCatalogEntryEntity>

    @Query("SELECT * FROM curriculum_catalog_aliases ORDER BY kind, normalized_alias")
    suspend fun getAllAliasesSnapshot(): List<CurriculumCatalogAliasEntity>

    @Query("SELECT * FROM curriculum_subject_components ORDER BY subject_key, component_key")
    suspend fun getAllSubjectComponentsSnapshot(): List<CurriculumSubjectComponentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<CurriculumCatalogEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAliasesIgnore(aliases: List<CurriculumCatalogAliasEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubjectComponents(links: List<CurriculumSubjectComponentEntity>)
}

/**
 * Seeds built-in grades, terms, subjects, components, and their default links ONCE per
 * seed version (tracked in `catalog_seed_state`). After seeding completes, administrator
 * renames, disables, unlinks, and deletions persist across every database reopen.
 */
class CurriculumCatalogSeedCallback : androidx.room.RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedIfNeeded(db)
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        seedIfNeeded(db)
    }

    companion object {
        const val SEED_KEY = "builtin_catalog"
        const val SEED_VERSION = 1

        fun seedBuiltInCatalog(db: SupportSQLiteDatabase) {
            fun insertEntry(kind: String, values: Map<String, String>) {
                values.forEach { (key, name) ->
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO curriculum_catalog_entries
                        (kind, catalog_key, canonical_name, display_name, is_enabled, is_built_in)
                        VALUES (?, ?, ?, ?, 1, 1)
                        """.trimIndent(),
                        arrayOf(kind, key, name, name)
                    )
                }
            }
            insertEntry("GRADE", BookMetadataMapper.allGrades())
            insertEntry("SUBJECT", BookMetadataMapper.allSubjects())
            insertEntry("COMPONENT", BookMetadataMapper.allComponents())
            insertEntry("TERM", BookMetadataMapper.allTerms())

            BookMetadataMapper.allSubjects().keys.forEach { subjectKey ->
                BookMetadataMapper.defaultComponentsForSubject(subjectKey).keys.forEach { componentKey ->
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO curriculum_subject_components (subject_key, component_key)
                        VALUES (?, ?)
                        """.trimIndent(),
                        arrayOf(subjectKey, componentKey)
                    )
                }
            }

            BookMetadataMapper.allGrades().keys.forEach { gradeKey ->
                BookMetadataMapper.defaultSubjectsForGrade(gradeKey).forEach { subjectKey ->
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO curriculum_grade_subjects (grade_key, subject_key)
                        VALUES (?, ?)
                        """.trimIndent(),
                        arrayOf(gradeKey, subjectKey)
                    )
                }
                BookMetadataMapper.allTerms().keys.forEach { termKey ->
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO curriculum_grade_terms (grade_key, term_key)
                        VALUES (?, ?)
                        """.trimIndent(),
                        arrayOf(gradeKey, termKey)
                    )
                }
            }

            db.execSQL(
                """
                INSERT OR REPLACE INTO catalog_seed_state (seed_key, applied_version)
                VALUES (?, ?)
                """.trimIndent(),
                arrayOf<Any>(SEED_KEY, SEED_VERSION)
            )
        }
    }

    private fun seedIfNeeded(db: SupportSQLiteDatabase) {
        val currentVersion = runCatching {
            db.query(
                "SELECT applied_version FROM catalog_seed_state WHERE seed_key = ? LIMIT 1",
                arrayOf(SEED_KEY)
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        }.getOrDefault(0)
        if (currentVersion >= SEED_VERSION) return
        seedBuiltInCatalog(db)
    }
}

/** Loads Room's enabled keys, links, and explicit aliases before resolving a Workspace path. */
class CurriculumCatalogPathResolver(private val dao: CurriculumCatalogDao) {
    suspend fun buildSnapshot(): com.example.data.workspace.WorkspacePathContract.CatalogSnapshot {
        val kinds = listOf("GRADE", "SUBJECT", "COMPONENT", "TERM")
        val aliases = mutableMapOf<String, Map<String, String>>()
        val enabled = mutableMapOf<String, Set<String>>()
        val known = mutableMapOf<String, Set<String>>()
        kinds.forEach { kind ->
            val entries = dao.getEntries(kind)
            enabled[kind] = entries.filter { it.isEnabled }.map { it.catalogKey }.toSet()
            known[kind] = entries.map { it.catalogKey }.toSet()
            aliases[kind] = dao.getAliases(kind)
                .associate { it.normalizedAlias.trim().uppercase(Locale.ROOT) to it.targetKey }
        }
        val subjectComponents = dao.getEntries("SUBJECT").associate { subject ->
            subject.catalogKey to dao.getAllComponentsForSubject(subject.catalogKey).map { it.catalogKey }.toSet()
        }
        val subjectsByGrade = dao.getAllGradeSubjectsSnapshot()
            .groupBy { it.gradeKey }
            .mapValues { (_, rows) -> rows.map { it.subjectKey }.toSet() }
        val knownTerms = known["TERM"].orEmpty()
        return com.example.data.workspace.WorkspacePathContract.CatalogSnapshot(
            aliasesByKind = aliases,
            enabledKeysByKind = enabled,
            knownKeysByKind = known,
            componentKeysBySubject = subjectComponents,
            subjectsByGrade = subjectsByGrade,
            knownTermKeys = knownTerms
        )
    }

    suspend fun parse(relativePath: String): com.example.data.workspace.WorkspacePathContract.ParseResult =
        com.example.data.workspace.WorkspacePathContract.parse(relativePath, buildSnapshot())
}
