package com.awsomeone.just_in_time_stream.ui.components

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
