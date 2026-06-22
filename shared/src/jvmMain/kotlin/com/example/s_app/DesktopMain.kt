package com.example.s_app

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.compose.resources.painterResource
import sapp.shared.generated.resources.Res
import sapp.shared.generated.resources.app_icon

fun desktopMain() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "S-app",
        state = rememberWindowState(width = 1280.dp, height = 840.dp),
        icon = painterResource(Res.drawable.app_icon),
    ) {
        App()
    }
}
