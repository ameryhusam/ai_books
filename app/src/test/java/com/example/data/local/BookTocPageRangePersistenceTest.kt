package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BookTocPageRangePersistenceTest {

    @Test
    fun tocPageRangeSurvivesClosingAndReopeningFileBackedRoomDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "toc-range-persistence-${System.nanoTime()}.db"

        try {
            val firstOpen = Room.databaseBuilder(
                context,
                EduMiniDatabase::class.java,
                databaseName
            ).build()

            firstOpen.eduMiniDao().insertWorkspace(
                WorkspaceEntity(
                    workspaceId = "workspace-toc-test",
                    gradeKey = "G07",
                    rootPath = "/workspace",
                    title = "الصف السابع",
                    filesCount = 3,
                    warningsJson = "[]",
                    importedAt = 1L
                )
            )
            firstOpen.eduMiniDao().insertBooks(
                listOf(
                    BookEntity(
                        workspaceId = "workspace-toc-test",
                        bookKey = "SCI_P01",
                        editionKey = "2026",
                        title = "العلوم",
                        subjectKey = "SCI",
                        componentKey = null,
                        relativePath = "G07/2026/SCI/P01",
                        lessonsCount = 0,
                        totalPdfPages = 120
                    )
                )
            )

            assertEquals(
                1,
                firstOpen.eduMiniDao().updateBookTocPageRange(
                    workspaceId = "workspace-toc-test",
                    bookKey = "SCI_P01",
                    startPage = 2,
                    endPage = 4
                )
            )
            firstOpen.close()

            // Reopen the same on-disk database: this is deliberately not an in-memory test.
            val reopened = Room.databaseBuilder(
                context,
                EduMiniDatabase::class.java,
                databaseName
            ).build()

            try {
                val persistedBook = reopened.eduMiniDao().getBookSnapshot(
                    workspaceId = "workspace-toc-test",
                    bookKey = "SCI_P01"
                )

                assertNotNull(persistedBook)
                assertEquals(2, persistedBook?.tocPdfPageStart)
                assertEquals(4, persistedBook?.tocPdfPageEnd)
                assertEquals(120, persistedBook?.totalPdfPages)
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
