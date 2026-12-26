package com.attendx.nova.ui.components

import java.util.concurrent.atomic.AtomicLong

/** Severity level shared across toasts, snackbars, banners, inline errors, and modals. */
enum class FeedbackSeverity(val label: String) {
    SUCCESS("Success"),
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info")
}

/** Where a transient notification should appear to avoid covering navigation or inputs. */
enum class FeedbackPresentation {
    /** Compact glassmorphic card near the top, clear of the dock, keyboard, and Nova FAB. */
    TOAST,
    /** Actionable rounded bar above the bottom dock and keyboard. */
    SNACKBAR
}

/** Real, wired action types that a notification can execute safely across configuration changes. */
enum class FeedbackActionType {
    NONE,
    UNDO_HOLIDAY,
    UNDO_STUDENT,
    UNDO_FACULTY,
    UNDO_ATTENDANCE,
    RETRY_NETWORK,
    OPEN_EXPORT
}

/** Immutable notification payload produced by ViewModel actions and rendered by shared hosts. */
data class FeedbackMessage(
    val id: Long = nextFeedbackId(),
    val text: String,
    val severity: FeedbackSeverity = FeedbackSeverity.INFO,
    val presentation: FeedbackPresentation = FeedbackPresentation.TOAST,
    val actionLabel: String? = null,
    val actionType: FeedbackActionType = FeedbackActionType.NONE,
    val durationMs: Long = FeedbackTiming.defaultDurationMs(severity, presentation, actionLabel != null),
    val dismissible: Boolean = severity == FeedbackSeverity.ERROR || actionLabel != null,
    val dedupeKey: String = ""
) {
    val hasAction: Boolean get() = !actionLabel.isNullOrBlank() && actionType != FeedbackActionType.NONE
}

private val feedbackIdCounter = AtomicLong(1L)

fun nextFeedbackId(): Long = feedbackIdCounter.incrementAndGet()

/**
 * Pure-JVM timeout rules ensuring ordinary feedback clears briskly while errors and
 * actionable prompts stay readable (including accessibility timeout scaling).
 */
object FeedbackTiming {
    const val TOAST_SUCCESS_MS = 2_800L
    const val TOAST_INFO_MS = 3_000L
    const val TOAST_WARNING_MS = 4_200L
    const val TOAST_ERROR_MS = 5_200L

    const val SNACKBAR_DEFAULT_MS = 3_600L
    const val SNACKBAR_ACTION_MS = 6_000L
    const val SNACKBAR_ERROR_MS = 6_500L

    fun defaultDurationMs(
        severity: FeedbackSeverity,
        presentation: FeedbackPresentation,
        hasAction: Boolean
    ): Long = when (presentation) {
        FeedbackPresentation.TOAST -> when (severity) {
            FeedbackSeverity.SUCCESS -> TOAST_SUCCESS_MS
            FeedbackSeverity.INFO -> TOAST_INFO_MS
            FeedbackSeverity.WARNING -> TOAST_WARNING_MS
            FeedbackSeverity.ERROR -> TOAST_ERROR_MS
        }
        FeedbackPresentation.SNACKBAR -> when {
            severity == FeedbackSeverity.ERROR -> SNACKBAR_ERROR_MS
            hasAction -> SNACKBAR_ACTION_MS
            severity == FeedbackSeverity.WARNING -> TOAST_WARNING_MS
            else -> SNACKBAR_DEFAULT_MS
        }
    }

    /**
     * Scales duration upward when Android reports a longer accessibility recommended timeout,
     * never shortening below [baseMs].
     */
    fun adjustedDurationMs(baseMs: Long, accessibilityRecommendedMs: Long): Long =
        maxOf(baseMs, accessibilityRecommendedMs.coerceAtMost(15_000L))
}

/**
 * Pure-JVM notification queue that prevents overlapping stacks by deduplicating/replacing
 * identical or matching-key messages and capping pending items during rapid repeated taps.
 */
class FeedbackQueuePolicy(private val maxPending: Int = 3) {
    private val queue = ArrayDeque<FeedbackMessage>()
    var current: FeedbackMessage? = null
        private set

    val pendingCount: Int get() = queue.size

    fun enqueue(message: FeedbackMessage): FeedbackMessage {
        val active = current
        val matchesActive = active != null && isSameMessage(active, message)
        if (matchesActive) {
            current = message
            return message
        }

        // Remove older duplicate entries in queue before inserting latest
        queue.removeAll { isSameMessage(it, message) }

        if (active == null) {
            current = message
        } else if (message.severity == FeedbackSeverity.ERROR && active.severity != FeedbackSeverity.ERROR) {
            // Errors preempt non-error messages immediately so users see critical failures promptly
            if (queue.size >= maxPending) queue.removeLast()
            queue.addFirst(active)
            current = message
        } else {
            if (queue.size >= maxPending) {
                queue.removeFirst()
            }
            queue.addLast(message)
        }
        return current!!
    }

    fun dismissCurrent(): FeedbackMessage? {
        current = if (queue.isNotEmpty()) queue.removeFirst() else null
        return current
    }

    fun clearAll() {
        queue.clear()
        current = null
    }

    private fun isSameMessage(a: FeedbackMessage, b: FeedbackMessage): Boolean {
        if (a.dedupeKey.isNotBlank() && a.dedupeKey == b.dedupeKey) return true
        return a.text == b.text && a.severity == b.severity && a.presentation == b.presentation
    }
}

/**
 * Tracks banners dismissed during the current session. A dismissed banner remains hidden
 * until its underlying [conditionSignature] meaningfully changes.
 */
class DismissedBannersState {
    private val dismissedSignatures = mutableMapOf<String, String>()

    fun isVisible(bannerId: String, conditionActive: Boolean, conditionSignature: String): Boolean {
        if (!conditionActive) {
            dismissedSignatures.remove(bannerId)
            return false
        }
        return dismissedSignatures[bannerId] != conditionSignature
    }

    fun dismiss(bannerId: String, conditionSignature: String) {
        dismissedSignatures[bannerId] = conditionSignature
    }

    fun reset() {
        dismissedSignatures.clear()
    }
}

/** Pure-JVM helper to infer the most honest feedback severity when mapping legacy text messages. */
object FeedbackSeverityMapper {
    fun fromMessageText(message: String): FeedbackSeverity {
        val m = message.lowercase()
        return when {
            m.contains("fail") || m.contains("error") || m.contains("invalid") ||
                m.contains("unable") || m.contains("could not") || m.contains("cannot") -> FeedbackSeverity.ERROR
            m.contains("warning") || m.contains("locked") || m.contains("no share app") ||
                m.contains("no app available") || m.contains("accept terms") ||
                m.contains("complete required") || m.contains("unsaved") -> FeedbackSeverity.WARNING
            m.contains("saved") || m.contains("updated") || m.contains("added") ||
                m.contains("restored") || m.contains("enabled") || m.contains("cleared") ||
                m.contains("loaded") || m.contains("ready") || m.contains("removed") ||
                m.contains("deleted") -> FeedbackSeverity.SUCCESS
            else -> FeedbackSeverity.INFO
        }
    }
}
