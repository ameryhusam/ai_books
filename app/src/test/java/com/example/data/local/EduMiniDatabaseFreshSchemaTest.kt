package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EduMiniDatabaseFreshSchemaTest {

    @Test
    fun freshDatabaseCreatesCurrentRoomSchemaAndSeedsCurriculumCatalog() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            EduMiniDatabase::class.java
        )
            .addCallback(CurriculumCatalogSeedCallback())
            .allowMainThreadQueries()
            .build()

        try {
            val sqlite = database.openHelper.writableDatabase
            assertEquals(27, sqlite.version)

            val tables = buildSet {
                sqlite.query(
                    "SELECT name FROM sqlite_master WHERE type = 'table'"
                ).use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }

            assertTrue(tables.contains("workspaces"))
            assertTrue(tables.contains("books"))
            val bookColumns = buildSet {
                sqlite.query("PRAGMA table_info(books)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(bookColumns.contains("editionKey"))
            assertTrue(bookColumns.contains("tocPdfPageStart"))
            assertTrue(bookColumns.contains("tocPdfPageEnd"))
            assertTrue(tables.contains("lessons"))
            assertTrue(tables.contains("curriculum_catalog_entries"))
            assertTrue(tables.contains("curriculum_catalog_aliases"))
            assertTrue(tables.contains("curriculum_subject_components"))
            assertTrue(tables.contains("concepts"))
            assertTrue(tables.contains("question_concepts"))
            assertTrue(tables.contains("question_responses"))
            val attemptColumns = buildSet {
                sqlite.query("PRAGMA table_info(assessment_attempts)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(attemptColumns.contains("grading_status"))
            assertTrue(attemptColumns.contains("pending_review_count"))
            assertTrue(attemptColumns.contains("pending_earned_xp"))
            assertTrue(attemptColumns.contains("pass_score_percent"))
            val responseColumns = buildSet {
                sqlite.query("PRAGMA table_info(question_responses)").use { cursor ->
                    while (cursor.moveToNext()) add(cursor.getString(1))
                }
            }
            assertTrue(responseColumns.contains("ai_suggestion_json"))
            assertTrue(responseColumns.contains("ai_requires_manual_review"))
            assertTrue(responseColumns.contains("concept_ids_snapshot_json"))

            val math = database.curriculumCatalogDao().getEntry("SUBJECT", "MATH")
            assertNotNull(math)
            assertEquals("الرياضيات", math?.canonicalName)
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("ENG").isEmpty())
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("SCI").isEmpty())
            database.curriculumCatalogDao().registerCustomComponent("ENG", "COURSE", "كتاب الطالب")
            assertEquals(
                setOf("COURSE"),
                database.curriculumCatalogDao().getComponentsForSubject("ENG").map { it.catalogKey }.toSet()
            )
            assertTrue(database.curriculumCatalogDao().getComponentsForSubject("SCI").isEmpty())
        } finally {
            database.close()
        }
    }
}
