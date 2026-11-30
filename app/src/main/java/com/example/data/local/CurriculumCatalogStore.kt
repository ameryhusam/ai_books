package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAlias(alias: CurriculumCatalogAliasEntity)

    @Query("SELECT * FROM curriculum_catalog_aliases WHERE kind = :kind AND normalized_alias = :alias LIMIT 1")
    suspend fun findAlias(kind: String, alias: String): CurriculumCatalogAliasEntity?

    @Query("DELETE FROM curriculum_catalog_aliases WHERE kind = :kind AND normalized_alias = :alias AND is_built_in = 0")
    suspend fun deleteCustomAlias(kind: String, alias: String)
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
    }
}
