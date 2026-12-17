package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.ElectricCyan

/**
 * Adds an unmistakable high-contrast focus ring and subtle scale boost
 * for Google TV D-pad remote navigation across all buttons, chips, and cards.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape = RoundedCornerShape(12.dp),
    borderWidth: Dp = 2.5.dp,
    scaleOnFocus: Float = 1.04f,
    onFocused: (() -> Unit)? = null
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) ElectricCyan else Color.Transparent,
        label = "tvFocusBorder"
    )
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleOnFocus else 1f,
        animationSpec = spring(),
        label = "tvFocusScale"
    )

    this
        .scale(scale)
        .border(width = borderWidth, color = borderColor, shape = shape)
        .onFocusChanged { state ->
            isFocused = state.isFocused
            if (state.isFocused) {
                onFocused?.invoke()
            }
        }
}
