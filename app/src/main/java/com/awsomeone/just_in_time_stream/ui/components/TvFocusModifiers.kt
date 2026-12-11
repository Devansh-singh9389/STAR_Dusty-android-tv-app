package com.awsomeone.just_in_time_stream.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.ui.theme.LocalDeviceTier
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

/**
 * GPU-only focus transform (zero layout pass) + Ruby-Obsidian focus ring.
 */
fun Modifier.tvFocusScale(
    isFocused: Boolean,
    scaleFactor: Float = 1.06f,
    deviceTier: DeviceTier = DeviceTier.STANDARD
): Modifier = graphicsLayer {
    val s = if (isFocused) scaleFactor else 1.0f
    scaleX = s
    scaleY = s
    if (isFocused && deviceTier != DeviceTier.LOW_RAM) {
        shadowElevation = 12f
    }
}

fun Modifier.tvFocusBorder(
    isFocused: Boolean,
    shape: Shape = RoundedCornerShape(10.dp),
    focusedColor: Color = StardustyColors.AccentRose,
    unfocusedColor: Color = StardustyColors.AccentRose.copy(alpha = 0.16f)
): Modifier = border(
    width = if (isFocused) StardustyDimens.FocusBorderWidth else StardustyDimens.UnfocusedBorderWidth,
    color = if (isFocused) focusedColor else unfocusedColor,
    shape = shape
)

/**
 * Intercepts 450ms long-press on DPAD_CENTER / ENTER without breaking short clicks.
 */
fun Modifier.dpadLongPressHandler(
    onLongPress: () -> Unit
): Modifier = this.let { base ->
    base.onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        val isOkKey = native.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            native.keyCode == KeyEvent.KEYCODE_ENTER ||
            native.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
        if (isOkKey && event.type == KeyEventType.KeyDown && native.isLongPress) {
            onLongPress()
            true
        } else {
            false
        }
    }
}

/**
 * Prevents D-pad key event runaway/backlog on Android TV when holding down directional keys:
 * - Up / Down (vertical shelf movement): 0.5s (500ms) interval
 * - Left / Right (horizontal card movement): 0.3s (300ms) interval
 * - KeyUp is never blocked, ensuring zero key runaway when the finger is lifted.
 */
@Composable
fun Modifier.dpadNavigationThrottle(
    verticalThrottleMs: Long = 500L,
    horizontalThrottleMs: Long = 300L
): Modifier {
    val lastMoveTimes = remember { HashMap<Int, Long>() }

    return this.onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        val keyCode = native.keyCode

        // ALWAYS pass KeyUp so Android OS clears key repeat state instantly
        if (event.type == KeyEventType.KeyUp) {
            lastMoveTimes.remove(keyCode)
            return@onPreviewKeyEvent false
        }

        val isVertical = keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP
        val isHorizontal = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT

        if ((isVertical || isHorizontal) && event.type == KeyEventType.KeyDown) {
            val limitMs = if (isVertical) verticalThrottleMs else horizontalThrottleMs
            val now = System.currentTimeMillis()

            if (native.repeatCount > 0) {
                val lastTime = lastMoveTimes[keyCode] ?: 0L
                if (now - lastTime < limitMs) {
                    return@onPreviewKeyEvent true
                }
                lastMoveTimes[keyCode] = now
            } else {
                lastMoveTimes[keyCode] = now
            }
        }
        false
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun StardustyPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    horizontalPadding: Dp = 18.dp,
    verticalPadding: Dp = 10.dp,
    onFocused: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(24.dp)
    val baseBg = when {
        isPrimary -> StardustyColors.AccentRuby
        isSelected -> StardustyColors.BgElevated
        else -> StardustyColors.BgCard
    }
    val focusedBg = when {
        isPrimary -> StardustyColors.AccentRuby
        else -> StardustyColors.BgCardHover
    }

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { if (it.isFocused) onFocused?.invoke() },
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = baseBg,
            focusedContainerColor = focusedBg,
            pressedContainerColor = StardustyColors.AccentCrimson,
            contentColor = StardustyColors.TextPrimary,
            focusedContentColor = StardustyColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(
                BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.22f)),
                shape = shape
            ),
            focusedBorder = androidx.tv.material3.Border(
                BorderStroke(2.5.dp, StardustyColors.AccentRose),
                shape = shape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = StardustyColors.TextPrimary
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = StardustyType.CardTitle,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MicroBadge(
    text: String,
    containerColor: Color,
    contentColor: Color = StardustyColors.BgCanvas,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = StardustyType.MicroBadge.copy(color = contentColor),
            maxLines = 1
        )
    }
}

fun Modifier.dpadThrottle(throttleMs: Long = 150L): Modifier = composed {
    val lastEventTime = remember { mutableLongStateOf(0L) }
    this.onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            val keyCode = event.nativeKeyEvent.keyCode
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN || 
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                
                val now = SystemClock.uptimeMillis()
                if (now - lastEventTime.longValue < throttleMs) {
                    return@onPreviewKeyEvent true
                }
                lastEventTime.longValue = now
            }
        }
        false
    }
}
