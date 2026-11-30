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
            assertEquals(22, sqlite.version)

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
            assertTrue(tables.contains("lessons"))
            assertTrue(tables.contains("curriculum_catalog_entries"))
            assertTrue(tables.contains("curriculum_catalog_aliases"))

            val math = database.curriculumCatalogDao().getEntry("SUBJECT", "MATH")
            assertNotNull(math)
            assertEquals("الرياضيات", math?.canonicalName)
        } finally {
            database.close()
        }
    }
}
