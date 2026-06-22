package com.example.s_app.sync

import com.example.s_app.AppFeedbackState
import com.example.s_app.FeedbackKind
import com.example.s_app.errorFeedback
import com.example.s_app.successFeedback

fun syncResultToFeedback(result: SyncResult): AppFeedbackState {
    val details = buildString {
        append(result.message)
        if (result.conflicts.isNotEmpty()) {
            append("\n\nКонфликты (")
            append(result.conflicts.size)
            append("):")
            result.conflicts.take(3).forEach { conflict ->
                append("\n• ")
                append(conflict.entityType.firestoreKey)
                append(" #")
                append(conflict.entityId)
                append(": локально — ")
                append(conflict.localSummary)
                append("; сервер — ")
                append(conflict.remoteSummary)
            }
            if (result.conflicts.size > 3) {
                append("\n… и ещё ")
                append(result.conflicts.size - 3)
            }
        }
        if (result.errors.isNotEmpty() && result.conflicts.isEmpty()) {
            result.errors.drop(1).take(2).forEach { append("\n• ").append(it) }
        }
    }
    return when {
        result.success && result.conflicts.isEmpty() ->
            successFeedback(details, title = "Синхронизация")
        result.success && result.conflicts.isNotEmpty() ->
            AppFeedbackState(FeedbackKind.NonCriticalError, "Синхронизация с предупреждениями", details)
        else -> errorFeedback(details, title = "Ошибка синхронизации")
    }
}
