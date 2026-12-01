package com.example.data.local

import androidx.room.Room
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
            val disabled = CurriculumCatalogPathResolver(reopenedDao).parse("G07/2026/MATH/P01")
            assertTrue(disabled is WorkspacePathContract.ParseResult.NeedsMapping)
            db.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
