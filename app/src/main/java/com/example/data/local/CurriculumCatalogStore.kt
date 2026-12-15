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

    @Query("SELECT subject_key FROM curriculum_subject_components WHERE component_key = :componentKey")
    suspend fun getSubjectsForComponent(componentKey: String): List<String>

    @Update
    suspend fun updateEntry(entry: CurriculumCatalogEntryEntity)

    /** Register a component and bind it to the selected subject in one transaction. */
    @Transaction
    suspend fun registerCustomComponent(subjectKey: String, key: String, displayName: String) {
        val normalizedSubject = subjectKey.trim().uppercase(java.util.Locale.ROOT)
        val normalizedKey = key.trim().uppercase(java.util.Locale.ROOT)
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
        val kind = alias.kind.trim().uppercase(java.util.Locale.ROOT)
        require(kind in setOf("GRADE", "SUBJECT", "COMPONENT")) { "Unsupported catalog kind" }
        val normalized = alias.normalizedAlias.trim().uppercase(java.util.Locale.ROOT)
        require(normalized.isNotBlank()) { "Alias cannot be blank" }
        val target = getEntry(kind, alias.targetKey.trim().uppercase(java.util.Locale.ROOT))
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
        // Repeating the same mapping is a successful no-op; redirects are rejected above.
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
 * Seeds only missing built-in keys. INSERT OR IGNORE is intentional: administrator
 * display-name overrides and enabled/hidden state must survive every database open.
 */
class CurriculumCatalogSeedCallback : androidx.room.RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seed(db)
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        seed(db)
    }

    private fun seed(db: SupportSQLiteDatabase) {
        fun insert(kind: String, values: Map<String, String>) {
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
        insert("GRADE", BookMetadataMapper.allGrades())
        insert("SUBJECT", BookMetadataMapper.allSubjects())
        insert("COMPONENT", BookMetadataMapper.allComponents())

        // Seed default subject-section links as well as catalog entries. INSERT OR IGNORE
        // preserves administrator-created associations and avoids duplicate rows on reopen.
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
    }
}

/** Loads Room's enabled keys and explicit aliases before resolving a Workspace path. */
class CurriculumCatalogPathResolver(private val dao: CurriculumCatalogDao) {
    suspend fun parse(relativePath: String): com.example.data.workspace.WorkspacePathContract.ParseResult {
        val kinds = listOf("GRADE", "SUBJECT", "COMPONENT")
        val aliases = mutableMapOf<String, Map<String, String>>()
        val enabled = mutableMapOf<String, Set<String>>()
        val known = mutableMapOf<String, Set<String>>()
        kinds.forEach { kind ->
            val entries = dao.getEntries(kind)
            enabled[kind] = entries.filter { it.isEnabled }.map { it.catalogKey }.toSet()
            known[kind] = entries.map { it.catalogKey }.toSet()
            // Existing aliases remain valid for already-registered Workspace paths even if
            // an administrator later hides their canonical target from new selections.
            aliases[kind] = dao.getAliases(kind)
                .associate { it.normalizedAlias.trim().uppercase(java.util.Locale.ROOT) to it.targetKey }
        }
        val subjectComponents = dao.getEntries("SUBJECT").associate { subject ->
            subject.catalogKey to dao.getAllComponentsForSubject(subject.catalogKey).map { it.catalogKey }.toSet()
        }
        return com.example.data.workspace.WorkspacePathContract.parse(
            relativePath,
            com.example.data.workspace.WorkspacePathContract.CatalogSnapshot(
                aliasesByKind = aliases,
                enabledKeysByKind = enabled,
                knownKeysByKind = known,
                componentKeysBySubject = subjectComponents
            )
        )
    }
}
