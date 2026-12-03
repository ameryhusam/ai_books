package com.example.data.repository

import com.example.model.TaskType
import org.junit.Assert.assertThrows
import org.junit.Test

class DraftLifecyclePolicyTest {
    @Test
    fun contentReviewReportCannotBeApproved() {
        assertThrows(IllegalArgumentException::class.java) {
            DraftLifecyclePolicy.requireApprovable(TaskType.CONTENT_REVIEW)
        }
    }

    @Test
    fun contentReviewReportCannotBePublished() {
        assertThrows(IllegalArgumentException::class.java) {
            DraftLifecyclePolicy.requirePublishable(TaskType.CONTENT_REVIEW)
        }
    }

    @Test
    fun instructionalDraftTasksRemainEligibleForLifecycleReview() {
        DraftLifecyclePolicy.requireApprovable(TaskType.EXPLANATION)
        DraftLifecyclePolicy.requirePublishable(TaskType.EXPLANATION)
        DraftLifecyclePolicy.requireApprovable(TaskType.INTERACTIVE_LESSON)
        DraftLifecyclePolicy.requirePublishable(TaskType.INTERACTIVE_LESSON)
    }
}
