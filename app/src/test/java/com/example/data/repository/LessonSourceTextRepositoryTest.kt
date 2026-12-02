package com.example.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiGenerationService
import com.example.data.local.EduMiniDatabase
import com.example.data.packageimport.InteractivePackageImporter
import com.example.data.security.ProviderStorage
import com.example.data.workspace.PdfBookSplitter
import com.example.data.workspace.WorkspaceImporter
import com.example.model.LessonRef
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LessonSourceTextRepositoryTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun repository(): EduMiniRepository =
        EduMiniRepository(
            dao = EduMiniDatabase.getInstance(context).eduMiniDao(),
            providerStorage = ProviderStorage(context),
            workspaceImporter = WorkspaceImporter(context),
            aiGenerationService = AiGenerationService(),
            pdfBookSplitter = PdfBookSplitter(context),
            interactivePackageImporter = InteractivePackageImporter(context),
            appContext = context
        )

    @Test
    fun lessonSourceTextIsReadFromRoomAndNotFromWorkspaceSidecars() = runBlocking {
        val workspaceId = "lesson-text-room-test"
        val lesson = LessonRef(
            grade = "G04",
            rootPath = "",
            bookKey = "SCI",
            bookTitle = "العلوم",
            subjectKey = "SCI",
            unitKey = "unit_01",
            unitTitle = "الوحدة الأولى",
            lessonKey = "lesson_01",
            title = "الدرس الأول",
            workspaceId = workspaceId
        )
        val repository = repository()
        repository.saveLessonText(
            workspaceId = workspaceId,
            lesson = lesson,
            content = "  النص المحفوظ في Room  ",
            extractionMethod = "reviewed"
        )

        assertEquals("النص المحفوظ في Room", repository.readLessonSourceText(lesson))
    }
}
