package com.bbsh.mylgremote.ui.remote

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Returns a click wrapper that also gives a short haptic tick. */
@Composable
fun rememberHaptic(): (() -> Unit) -> () -> Unit {
    val view = LocalView.current
    return remember(view) {
        { action -> { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); action() } }
    }
}

@Composable
fun RemoteKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    label: String? = null,
    size: Dp = 56.dp,
    shape: Shape = CircleShape,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface,
    contentDescription: String? = label,
) {
    val haptic = rememberHaptic()
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(container)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = haptic(onClick),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) Icon(icon, contentDescription, tint = content)
            if (label != null && icon == null) {
                Text(label, color = content, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun PillKey(onClick: () -> Unit, label: String, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    RemoteKey(
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        label = label,
        size = 52.dp,
        shape = RoundedCornerShape(16.dp),
    )
