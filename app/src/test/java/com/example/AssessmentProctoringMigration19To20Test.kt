package com.example.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssessmentProctoringMigration19To20Test {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "assessment-proctoring-migration-19-20-test.db"

    @After
    fun cleanup() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationAddsProctoringColumnsAndPreservesExistingAssessmentsAndAttempts() {
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(19) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE assessments (
                            id TEXT NOT NULL PRIMARY KEY,
                            workspace_id TEXT NOT NULL,
                            title TEXT NOT NULL,
                            kind TEXT NOT NULL,
                            question_ids_json TEXT NOT NULL,
                            time_limit_minutes INTEGER NOT NULL,
                            pass_score_percent INTEGER NOT NULL,
                            created_at TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE assessment_attempts (
                            id TEXT NOT NULL PRIMARY KEY,
                            assessment_id TEXT NOT NULL,
                            assessment_title TEXT NOT NULL,
                            workspace_id TEXT NOT NULL,
                            user_id TEXT NOT NULL,
                            correct_count INTEGER NOT NULL,
                            total_questions INTEGER NOT NULL,
                            score_percent INTEGER NOT NULL,
                            passed INTEGER NOT NULL,
                            duration_seconds INTEGER NOT NULL,
                            earned_xp INTEGER NOT NULL,
                            completed_at TEXT NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO assessments (id, workspace_id, title, kind, question_ids_json, time_limit_minutes, pass_score_percent, created_at) " +
                            "VALUES ('asm-legacy', 'ws-1', 'تقييم قديم', 'quiz', '[\"q1\"]', 10, 60, '2026-01-01')"
                    )
                    db.execSQL(
                        "INSERT INTO assessment_attempts (id, assessment_id, assessment_title, workspace_id, user_id, correct_count, total_questions, score_percent, passed, duration_seconds, earned_xp, completed_at) " +
                            "VALUES ('att-legacy', 'asm-legacy', 'تقييم قديم', 'ws-1', 'learner_default', 8, 10, 80, 1, 120, 80, '2026-01-01')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)

        try {
            val db = helper.writableDatabase
            EduMiniDatabase.MIGRATION_19_20.migrate(db)

            db.query("SELECT proctored, ai_questions_only FROM assessments WHERE id = 'asm-legacy'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(1, cursor.getInt(1))
            }

            db.query("SELECT proctored, focus_loss_count, proctoring_status, proctoring_notes FROM assessment_attempts WHERE id = 'att-legacy'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(0, cursor.getInt(1))
                assertEquals("UNPROCTORED", cursor.getString(2))
                assertEquals("", cursor.getString(3))
            }
        } finally {
            helper.close()
        }
    }
}
