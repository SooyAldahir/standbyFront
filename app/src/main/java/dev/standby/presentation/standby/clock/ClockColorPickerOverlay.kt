package dev.standby.presentation.standby.clock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.standby.R
import dev.standby.domain.model.ThemeOption
import dev.standby.presentation.settings.labelRes
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Outline
import dev.standby.presentation.theme.Surface1
import dev.standby.presentation.theme.TextPrimary
import dev.standby.presentation.theme.TextSecondary
import dev.standby.presentation.theme.accent
import kotlinx.coroutines.launch

private val DISMISS_DRAG_THRESHOLD = 52.dp

/**
 * Dark iOS-style bottom sheet overlay for picking the clock accent color live while Standby
 * stays visible above it. Dismisses on tapping outside, swiping down, or pressing Close.
 */
@Composable
fun ClockColorPickerOverlay(
    visible: Boolean,
    selectedTheme: ThemeOption,
    onSelectTheme: (ThemeOption) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isNightMode = LocalStandbyNightMode.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { DISMISS_DRAG_THRESHOLD.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(visible) {
        if (visible) {
            dragOffsetY.snapTo(0f)
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(animationSpec = tween(durationMillis = 180)),
        exit = fadeOut(animationSpec = tween(durationMillis = 180)),
    ) {
        val dismissDescription = stringResource(R.string.clock_color_picker_dismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Black.copy(alpha = 0.26f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Tapping anywhere outside the bottom sheet dismisses it.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = dismissDescription }
                    .pointerInput(onDismiss) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            )

            val sheetColor = if (isNightMode) Black.copy(alpha = 0.96f) else Surface1.copy(alpha = 0.95f)
            val borderColor = if (isNightMode) NightRedDim.copy(alpha = 0.55f) else Outline.copy(alpha = 0.72f)
            val handleColor = if (isNightMode) NightRedDim else TextSecondary.copy(alpha = 0.5f)
            val titleColor = if (isNightMode) NightRed else TextPrimary
            val subtitleColor = if (isNightMode) NightRedDim else TextSecondary
            val selectedLabel = stringResource(selectedTheme.labelRes())

            Surface(
                modifier = Modifier
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = tween(durationMillis = 240),
                            initialOffsetY = { it },
                        ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                        exit = slideOutVertically(
                            animationSpec = tween(durationMillis = 200),
                            targetOffsetY = { it },
                        ) + fadeOut(animationSpec = tween(durationMillis = 160)),
                    )
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .graphicsLayer { translationY = dragOffsetY.value }
                    .pointerInput(onDismiss, dismissThresholdPx) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY.value >= dismissThresholdPx) {
                                    onDismiss()
                                } else {
                                    coroutineScope.launch {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                change.consume()
                                coroutineScope.launch { dragOffsetY.snapTo(next) }
                            },
                        )
                    },
                shape = RoundedCornerShape(28.dp),
                color = sheetColor,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(handleColor),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.clock_color_picker_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor,
                                maxLines = 1,
                            )
                            val detailText = if (isNightMode) {
                                "$selectedLabel  ·  ${stringResource(R.string.clock_color_picker_night_hint)}"
                            } else {
                                selectedLabel
                            }
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtitleColor,
                                maxLines = 1,
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.action_close),
                                color = titleColor,
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items(ThemeOption.entries, key = { it.name }) { option ->
                            ColorSwatchCircle(
                                option = option,
                                selected = option == selectedTheme,
                                ringColor = if (isNightMode) NightRed else TextPrimary,
                                onClick = { onSelectTheme(option) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchCircle(
    option: ThemeOption,
    selected: Boolean,
    ringColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(option.labelRes())
    val fill = option.accent()

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .then(
                    if (selected) {
                        Modifier.border(width = 2.5.dp, color = ringColor, shape = CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(fill)
                .border(
                    width = 1.dp,
                    color = Black.copy(alpha = 0.25f),
                    shape = CircleShape,
                ),
        )
    }
}
