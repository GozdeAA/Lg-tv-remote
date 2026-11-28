package com.bbsh.mylgremote.ui.remote

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bbsh.mylgremote.data.tv.TvButton
import com.bbsh.mylgremote.data.tv.TvRepository
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Touchpad gestures:
 *  - one finger drag  → move pointer
 *  - tap              → click
 *  - two finger drag  → scroll
 *  - long press       → OK (ENTER)
 */
@Composable
fun TouchPad(repo: TvRepository, sensitivity: Float, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val sens = rememberUpdatedState(sensitivity)
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, shape)
            .pointerInput(repo) {
                val slop = viewConfiguration.touchSlop
                val longPressMs = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val startTime = System.currentTimeMillis()
                    var moved = false
                    var multiTouch = false
                    var longPressed = false
                    var total = 0f
                    var remX = 0f
                    var remY = 0f
                    var scrollRem = 0f

                    while (true) {
                        val undecided = !moved && !multiTouch && !longPressed
                        val event = if (undecided) {
                            val elapsed = System.currentTimeMillis() - startTime
                            withTimeoutOrNull((longPressMs - elapsed).coerceAtLeast(1)) {
                                awaitPointerEvent(PointerEventPass.Main)
                            }
                        } else {
                            awaitPointerEvent(PointerEventPass.Main)
                        }
                        if (event == null) {
                            longPressed = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            repo.button(TvButton.ENTER)
                            continue
                        }
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) multiTouch = true

                        val dx = pressed.map { it.positionChange().x }.average().toFloat()
                        val dy = pressed.map { it.positionChange().y }.average().toFloat()
                        total += abs(dx) + abs(dy)
                        if (total > slop) moved = true

                        if (moved) {
                            if (multiTouch) {
                                scrollRem += dy / 4f
                                val s = scrollRem.toInt()
                                if (s != 0) { repo.scroll(s); scrollRem -= s }
                            } else {
                                remX += dx * sens.value / 2f
                                remY += dy * sens.value / 2f
                                val mx = remX.roundToInt()
                                val my = remY.roundToInt()
                                if (mx != 0 || my != 0) {
                                    repo.move(mx, my)
                                    remX -= mx; remY -= my
                                }
                            }
                        }
                        event.changes.forEach { it.consume() }
                    }

                    if (!moved && !longPressed && !multiTouch) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        repo.click()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Drag: move pointer • Tap: click\nTwo fingers: scroll • Hold: OK",
            Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}
