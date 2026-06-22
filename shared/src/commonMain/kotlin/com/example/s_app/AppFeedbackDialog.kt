package com.example.s_app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class FeedbackKind {
    Success,
    NonCriticalError,
    CriticalError,
}

data class AppFeedbackState(
    val kind: FeedbackKind,
    val title: String,
    val message: String,
)

fun classifyErrorMessage(message: String): FeedbackKind {
    val critical = listOf(
        "Не удалось",
        "Не найден",
        "ошибка базы",
        "база данных",
        "SQLException",
        "системн",
    )
    return if (critical.any { message.contains(it, ignoreCase = true) }) {
        FeedbackKind.CriticalError
    } else {
        FeedbackKind.NonCriticalError
    }
}

fun successFeedback(message: String, title: String = "Успешно") =
    AppFeedbackState(FeedbackKind.Success, title, message)

fun errorFeedback(message: String, title: String? = null): AppFeedbackState {
    val kind = classifyErrorMessage(message)
    val defaultTitle = when (kind) {
        FeedbackKind.CriticalError -> "Критическая ошибка"
        FeedbackKind.NonCriticalError -> "Внимание"
        FeedbackKind.Success -> "Успешно"
    }
    return AppFeedbackState(kind, title ?: defaultTitle, message)
}

enum class DirectorySaveAction { Create, Update, Delete }

fun directorySuccessFeedback(action: DirectorySaveAction, entityLabel: String): AppFeedbackState {
    val message = when (action) {
        DirectorySaveAction.Create -> "$entityLabel успешно создан(а)."
        DirectorySaveAction.Update -> "Изменения в записи «$entityLabel» сохранены."
        DirectorySaveAction.Delete -> "Запись «$entityLabel» удалена."
    }
    return successFeedback(message)
}

@Composable
fun AppFeedbackDialog(
    feedback: AppFeedbackState?,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val state = feedback ?: return

    val accent = when (state.kind) {
        FeedbackKind.Success -> palette.accentGreen
        FeedbackKind.NonCriticalError -> palette.accentOrange
        FeedbackKind.CriticalError -> palette.accentRed
    }
    val icon = when (state.kind) {
        FeedbackKind.Success -> "✓"
        FeedbackKind.NonCriticalError -> "!"
        FeedbackKind.CriticalError -> "✕"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        icon = {
            Text(
                text = icon,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.size(40.dp),
                textAlign = TextAlign.Center,
            )
        },
        title = {
            Text(
                text = state.title,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column {
                Text(
                    text = state.message,
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (state.kind == FeedbackKind.NonCriticalError) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Исправьте данные и повторите попытку.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
                if (state.kind == FeedbackKind.CriticalError) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Обратитесь к администратору или перезапустите приложение.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.White,
                ),
            ) {
                Text("OK")
            }
        },
    )
}
