package com.example.s_app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import sapp.shared.generated.resources.Res
import sapp.shared.generated.resources.app_icon

@Composable
fun AppIcon(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    Image(
        painter = painterResource(Res.drawable.app_icon),
        contentDescription = "S-app",
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f)),
    )
}
