package com.example.data.local

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.data.workspace.WorkspacePathContract
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CurriculumCatalogRoomTest {
    @Test fun seedsDefaultsAndPreservesOverridesAndAliasesAcrossReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "curriculum-catalog-test-${System.nanoTime()}.db"
        try {
            var db = Room.databaseBuilder(context, EduMiniDatabase::class.java, databaseName)
                .addCallback(CurriculumCatalogSeedCallback())
                .allowMainThreadQueries()
                .build()
            val dao = db.curriculumCatalogDao()
            assertEquals("الرياضيات", dao.getEntry("SUBJECT", "MATH")?.canonicalName)
            assertEquals("الرياضيات", dao.getEntry("SUBJECT", "MATH")?.displayName)
            dao.updateDisplayName("SUBJECT", "MATH", "الرياضيات (مخصص)")
            dao.setEnabled("SUBJECT", "MATH", false)
            dao.putAlias(CurriculumCatalogAliasEntity("SUBJECT", "SCIENCE", "SCI"))
            // Re-registering the same mapping must be idempotent.
            dao.putAlias(CurriculumCatalogAliasEntity("SUBJECT", "SCIENCE", "SCI"))
            assertEquals(1, dao.getAliases("SUBJECT").count { it.normalizedAlias == "SCIENCE" })
            // An existing alias cannot be silently redirected to another enabled subject.
            assertFalse(
                runCatching {
                    dao.putAlias(CurriculumCatalogAliasEntity("SUBJECT", "SCIENCE", "ENG"))
                }.isSuccess
            )
            assertEquals("SCI", dao.findAlias("SUBJECT", "SCIENCE")?.targetKey)
            assertFalse(
                runCatching {
                    dao.putAlias(CurriculumCatalogAliasEntity("SUBJECT", "MISSING", "UNKNOWN"))
                }.isSuccess
            )
            db.close()

            db = Room.databaseBuilder(context, EduMiniDatabase::class.java, databaseName)
                .addCallback(CurriculumCatalogSeedCallback())
                .allowMainThreadQueries()
                .build()
            val reopenedDao = db.curriculumCatalogDao()
            val math = reopenedDao.getEntry("SUBJECT", "MATH")!!
            assertEquals("الرياضيات", math.canonicalName)
            assertEquals("الرياضيات (مخصص)", math.displayName)
            assertFalse(math.isEnabled)
            assertTrue(reopenedDao.getAliases("SUBJECT").any { it.normalizedAlias == "SCIENCE" && it.targetKey == "SCI" })

            reopenedDao.registerCustomComponent("ARAB", "grammar", "النحو")
            val arabicSection = CurriculumCatalogPathResolver(reopenedDao).parse("G07/2026/ARAB/GRAMMAR/P01")
            assertTrue(arabicSection is WorkspacePathContract.ParseResult.Resolved)
            assertEquals("GRAMMAR", (arabicSection as WorkspacePathContract.ParseResult.Resolved).value.componentKey)
            assertTrue(WorkspacePathContract.parse("G07/2026/ARAB/GRAMMAR/P01") is WorkspacePathContract.ParseResult.NeedsMapping)
            val wrongSubject = CurriculumCatalogPathResolver(reopenedDao).parse("G07/2026/ENG/GRAMMAR/P01")
            assertTrue(wrongSubject is WorkspacePathContract.ParseResult.Invalid)

            val resolved = CurriculumCatalogPathResolver(reopenedDao).parse("G07/2026/SCIENCE/P01")
            assertTrue(resolved is WorkspacePathContract.ParseResult.Resolved)
            assertEquals("2026", (resolved as WorkspacePathContract.ParseResult.Resolved).value.editionKey)
            assertTrue(WorkspacePathContract.parse("G07/ED2026/SCIENCE/P01") is WorkspacePathContract.ParseResult.Invalid)
            // Disabling a subject removes it from new selectors, but must not invalidate existing paths.
            val disabled = CurriculumCatalogPathResolver(reopenedDao).parse("G07/2026/MATH/P01")
            assertTrue(disabled is WorkspacePathContract.ParseResult.Resolved)
            db.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
    @Test fun componentCanBelongToMultipleSubjectsAndOnlyLinkedEnabledComponentsAreReturned() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "curriculum-component-links-${System.nanoTime()}.db"
        try {
            val db = Room.databaseBuilder(context, EduMiniDatabase::class.java, databaseName)
                .addCallback(CurriculumCatalogSeedCallback())
                .allowMainThreadQueries()
                .build()
            val dao = db.curriculumCatalogDao()

            dao.registerCustomComponent("ARAB", "GRAMMAR", "النحو")
            dao.registerCustomComponent("ENG", "GRAMMAR", "النحو")
            dao.registerCustomComponent("SCI", "LAB", "المختبر")
            dao.registerCustomComponent("MATH", "EXTRA", "إثراء")
            dao.setEnabled("COMPONENT", "EXTRA", false)
            dao.insertEntry(CurriculumCatalogEntryEntity("COMPONENT", "ORPHAN", "غير مرتبط", "غير مرتبط"))

            assertEquals(setOf("ARAB", "ENG"), dao.getSubjectsForComponent("GRAMMAR").toSet())
            assertEquals(setOf("GRAMMAR"), dao.getComponentsForSubject("ARAB").map { it.catalogKey }.toSet())
            assertTrue(dao.getComponentsForSubject("ENG").map { it.catalogKey }.toSet().containsAll(setOf("GRAMMAR", "COURSE", "WORKBOOK")))
            assertEquals(setOf("LAB"), dao.getComponentsForSubject("SCI").map { it.catalogKey }.toSet())
            assertEquals(setOf("GEO", "HIST", "TARBIA"), dao.getComponentsForSubject("SOC").map { it.catalogKey }.filter { it in setOf("GEO", "HIST", "TARBIA") }.toSet())
            assertTrue(dao.getComponentsForSubject("ENG").map { it.catalogKey }.containsAll(listOf("COURSE", "WORKBOOK")))
            assertTrue(dao.getComponentsForSubject("ENG").none { it.catalogKey == "ORPHAN" })
            assertTrue(dao.getComponentsForSubject("MATH").isEmpty())

            val resolver = CurriculumCatalogPathResolver(dao)
            assertTrue(resolver.parse("G07/2026/ARAB/GRAMMAR/P01") is WorkspacePathContract.ParseResult.Resolved)
            assertTrue(resolver.parse("G07/2026/ENG/GRAMMAR/P01") is WorkspacePathContract.ParseResult.Resolved)
            assertTrue(resolver.parse("G07/2026/SCI/GRAMMAR/P01") is WorkspacePathContract.ParseResult.Invalid)
            assertTrue(resolver.parse("G07/2026/SCI/ORPHAN/P01") is WorkspacePathContract.ParseResult.Invalid)
            assertTrue(resolver.parse("G07/2026/MATH/EXTRA/P01") is WorkspacePathContract.ParseResult.Resolved)
            assertTrue(resolver.parse("G07/2026/ENG/P01") is WorkspacePathContract.ParseResult.Resolved)
            db.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migrationRemovesOnlyProvisionalExampleLinksAndPreservesExplicitAssociations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(24) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE curriculum_subject_components (subject_key TEXT NOT NULL, component_key TEXT NOT NULL, PRIMARY KEY(subject_key, component_key))"
                        )
                        db.execSQL("INSERT INTO curriculum_subject_components VALUES ('SOC', 'HIST')")
                        db.execSQL("INSERT INTO curriculum_subject_components VALUES ('ENG', 'COURSE')")
                        db.execSQL("INSERT INTO curriculum_subject_components VALUES ('ARAB', 'GRAMMAR')")
                        db.execSQL("INSERT INTO curriculum_subject_components VALUES ('ENG', 'CUSTOM_READER')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val database = helper.writableDatabase
            EduMiniDatabase.MIGRATION_24_25.migrate(database)
            val associations = buildSet {
                database.query("SELECT subject_key, component_key FROM curriculum_subject_components").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1))
                }
            }
            assertEquals(setOf("ARAB" to "GRAMMAR", "ENG" to "CUSTOM_READER"), associations)
        } finally {
            helper.close()
        }
    }

}
