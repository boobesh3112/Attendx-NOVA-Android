package com.attendx.nova

import com.attendx.nova.ui.components.DismissedBannersState
import com.attendx.nova.ui.components.FeedbackActionType
import com.attendx.nova.ui.components.FeedbackMessage
import com.attendx.nova.ui.components.FeedbackPresentation
import com.attendx.nova.ui.components.FeedbackQueuePolicy
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.FeedbackSeverityMapper
import com.attendx.nova.ui.components.FeedbackTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackSystemTest {

    @Test
    fun timing_defaultsGiveLongerDurationToErrorsAndActions() {
        val successToast = FeedbackTiming.defaultDurationMs(
            FeedbackSeverity.SUCCESS,
            FeedbackPresentation.TOAST,
            hasAction = false
        )
        val warningToast = FeedbackTiming.defaultDurationMs(
            FeedbackSeverity.WARNING,
            FeedbackPresentation.TOAST,
            hasAction = false
        )
        val errorToast = FeedbackTiming.defaultDurationMs(
            FeedbackSeverity.ERROR,
            FeedbackPresentation.TOAST,
            hasAction = false
        )
        val actionSnackbar = FeedbackTiming.defaultDurationMs(
            FeedbackSeverity.SUCCESS,
            FeedbackPresentation.SNACKBAR,
            hasAction = true
        )
        val plainSnackbar = FeedbackTiming.defaultDurationMs(
            FeedbackSeverity.INFO,
            FeedbackPresentation.SNACKBAR,
            hasAction = false
        )

        assertTrue(warningToast > successToast)
        assertTrue(errorToast > warningToast)
        assertTrue(actionSnackbar > plainSnackbar)
    }

    @Test
    fun timing_adjustedDurationNeverShortensAndCapsAtFifteenSeconds() {
        assertEquals(3_000L, FeedbackTiming.adjustedDurationMs(3_000L, 1_000L))
        assertEquals(8_500L, FeedbackTiming.adjustedDurationMs(3_000L, 8_500L))
        assertEquals(15_000L, FeedbackTiming.adjustedDurationMs(3_000L, 45_000L))
    }

    @Test
    fun queuePolicy_deduplicatesMatchingActiveMessageAndReplacesByKey() {
        val policy = FeedbackQueuePolicy(maxPending = 3)
        val first = FeedbackMessage(
            text = "Attendance saved",
            severity = FeedbackSeverity.SUCCESS,
            presentation = FeedbackPresentation.SNACKBAR,
            dedupeKey = "attendance_save"
        )
        val second = FeedbackMessage(
            text = "Attendance updated",
            severity = FeedbackSeverity.SUCCESS,
            presentation = FeedbackPresentation.SNACKBAR,
            dedupeKey = "attendance_save",
            actionLabel = "Undo",
            actionType = FeedbackActionType.UNDO_ATTENDANCE
        )

        policy.enqueue(first)
        val active = policy.enqueue(second)

        assertEquals("Attendance updated", active.text)
        assertTrue(active.hasAction)
        assertEquals(0, policy.pendingCount)
    }

    @Test
    fun queuePolicy_errorPreemptsNonErrorAndCapsPendingQueue() {
        val policy = FeedbackQueuePolicy(maxPending = 3)
        policy.enqueue(FeedbackMessage(text = "Saved 1", severity = FeedbackSeverity.SUCCESS))
        policy.enqueue(FeedbackMessage(text = "Saved 2", severity = FeedbackSeverity.SUCCESS))
        policy.enqueue(FeedbackMessage(text = "Saved 3", severity = FeedbackSeverity.SUCCESS))
        policy.enqueue(FeedbackMessage(text = "Saved 4", severity = FeedbackSeverity.SUCCESS))
        policy.enqueue(FeedbackMessage(text = "Saved 5", severity = FeedbackSeverity.SUCCESS))

        assertEquals(3, policy.pendingCount)

        val err = policy.enqueue(FeedbackMessage(text = "Restore failed", severity = FeedbackSeverity.ERROR))
        assertEquals("Restore failed", err.text)
        assertEquals("Restore failed", policy.current?.text)
        assertEquals(3, policy.pendingCount)

        val next = policy.dismissCurrent()
        assertEquals("Saved 1", next?.text)
    }

    @Test
    fun queuePolicy_dismissAllClearsQueue() {
        val policy = FeedbackQueuePolicy()
        policy.enqueue(FeedbackMessage(text = "Info 1", severity = FeedbackSeverity.INFO))
        policy.enqueue(FeedbackMessage(text = "Info 2", severity = FeedbackSeverity.INFO))
        policy.dismissCurrent()
        assertEquals("Info 2", policy.current?.text)
        assertNull(policy.dismissCurrent())
    }

    @Test
    fun dismissedBanners_staysHiddenForSameSignatureAndReappearsWhenChangedOrReset() {
        val banners = DismissedBannersState()
        assertTrue(banners.isVisible("backup_due", conditionActive = true, conditionSignature = "WEEKLY:0"))

        banners.dismiss("backup_due", "WEEKLY:0")
        assertFalse(banners.isVisible("backup_due", conditionActive = true, conditionSignature = "WEEKLY:0"))

        // Reappears when underlying condition signature changes
        assertTrue(banners.isVisible("backup_due", conditionActive = true, conditionSignature = "DAILY:0"))

        // Dismiss again, clear condition, then reactivate same signature -> visible again
        banners.dismiss("backup_due", "DAILY:0")
        assertFalse(banners.isVisible("backup_due", conditionActive = false, conditionSignature = "DAILY:0"))
        assertTrue(banners.isVisible("backup_due", conditionActive = true, conditionSignature = "DAILY:0"))
    }

    @Test
    fun severityMapper_classifiesLegacyMessagesAccurately() {
        assertEquals(FeedbackSeverity.SUCCESS, FeedbackSeverityMapper.fromMessageText("Profile updated"))
        assertEquals(FeedbackSeverity.SUCCESS, FeedbackSeverityMapper.fromMessageText("Attendance saved"))
        assertEquals(FeedbackSeverity.ERROR, FeedbackSeverityMapper.fromMessageText("Unable to open backup file"))
        assertEquals(FeedbackSeverity.ERROR, FeedbackSeverityMapper.fromMessageText("Invalid email address"))
        assertEquals(FeedbackSeverity.WARNING, FeedbackSeverityMapper.fromMessageText("Please accept Terms & Privacy Policy before finishing."))
        assertEquals(FeedbackSeverity.WARNING, FeedbackSeverityMapper.fromMessageText("No app available to share."))
        assertEquals(FeedbackSeverity.INFO, FeedbackSeverityMapper.fromMessageText("Checking network connection"))
    }

    @Test
    fun feedbackMessage_hasActionRequiresBothLabelAndRealActionType() {
        val noAction = FeedbackMessage(text = "Saved", actionLabel = "Undo", actionType = FeedbackActionType.NONE)
        val noLabel = FeedbackMessage(text = "Saved", actionLabel = null, actionType = FeedbackActionType.UNDO_STUDENT)
        val valid = FeedbackMessage(text = "Removed", actionLabel = "Undo", actionType = FeedbackActionType.UNDO_STUDENT)

        assertFalse(noAction.hasAction)
        assertFalse(noLabel.hasAction)
        assertTrue(valid.hasAction)
    }
}
