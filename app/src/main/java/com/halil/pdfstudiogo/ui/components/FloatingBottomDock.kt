package com.halil.pdfstudiogo.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DockTab(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    TOOLS("tools", R.string.dock_tools, Icons.Rounded.GridView),
    RECENT("recent", R.string.dock_recent, Icons.Rounded.History),
    SETTINGS("settings", R.string.dock_settings, Icons.Rounded.Tune)
}

/**
 * Battery-optimized iOS Liquid Glass frosted floating dock.
 *
 * - Pure neutral translucent white / light-slate frosted glass with bright specular edge
 *   (zero red tint or glow).
 * - Press-and-hold / drag smoothly magnifies the active frosted-glass pill (~1.10f–1.12f)
 *   with a spring animation, returning cleanly to 1.0f and sleeping idle on release.
 * - Zero HapticFeedback vibration and zero RenderEffect blur shaders.
 * - All scale & translation updates execute strictly inside [graphicsLayer] draw phase.
 */
@Composable
fun FloatingBottomDock(
    currentRoute: String?,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    val tabs = DockTab.entries
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    val scope = rememberCoroutineScope()
    val pillPosition = remember { Animatable(selectedIndex.toFloat()) }
    val pillScaleX = remember { Animatable(1f) }
    val pillScaleY = remember { Animatable(1f) }
    val dockScale = remember { Animatable(1f) }
    var visualHighlightIndex by remember { mutableIntStateOf(selectedIndex) }
    val currentOnSelect by rememberUpdatedState(onSelectTab)

    val snapSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val magnifySpring = remember {
        spring<Float>(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    LaunchedEffect(selectedIndex) {
        visualHighlightIndex = selectedIndex
        if (!pillPosition.isRunning && pillPosition.value != selectedIndex.toFloat()) {
            pillPosition.animateTo(selectedIndex.toFloat(), animationSpec = snapSpring)
        }
    }

    val dockShape = RoundedCornerShape(32.dp)
    val pillShape = RoundedCornerShape(26.dp)

    // Pure neutral clear frosted glass for both dock and active selection pill
    val dockFill = if (ext.isDark) Color(0xB81E2430) else Color(0xD8F8FAFC)
    val dockSheenBrush = remember(ext.isDark) {
        Brush.verticalGradient(
            colors = if (ext.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.13f),
                    Color(0x0CCBD5E1),
                    Color.Transparent
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.72f),
                    Color(0x1494A3B8),
                    Color.White.copy(alpha = 0.25f)
                )
            }
        )
    }
    val dockSpecularBorderBrush = remember(ext.isDark) {
        Brush.verticalGradient(
            colors = if (ext.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.10f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0x3064748B)
                )
            }
        )
    }

    val pillBrush = remember(ext.isDark) {
        Brush.verticalGradient(
            colors = if (ext.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    Color(0x2ACBD5E1),
                    Color.White.copy(alpha = 0.12f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color(0xC8E2E8F0)
                )
            }
        )
    }
    val pillSpecularBorderBrush = remember(ext.isDark) {
        Brush.verticalGradient(
            colors = if (ext.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.56f),
                    Color.White.copy(alpha = 0.18f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    Color(0x3864748B)
                )
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .graphicsLayer {
                    scaleX = dockScale.value
                    scaleY = dockScale.value
                }
        ) {
            // Frosted glass dock backdrop (drawn separately so magnified pill can expand cleanly)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = if (ext.isDark) 16.dp else 10.dp,
                        shape = dockShape,
                        ambientColor = Color.Black.copy(alpha = 0.36f),
                        spotColor = Color.Black.copy(alpha = 0.36f)
                    )
                    .clip(dockShape)
                    .background(dockFill)
                    .background(dockSheenBrush)
                    .border(0.85.dp, dockSpecularBorderBrush, dockShape)
            )

            // Inner interactive track + Liquid Glass active pill
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val density = LocalDensity.current
                val innerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val slotWidthDp = maxWidth / tabs.size
                val slotWidthPx = innerWidthPx / tabs.size

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(tabs.size, slotWidthPx) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downX = down.position.x
                                val downIndex = (downX / slotWidthPx)
                                    .toInt()
                                    .coerceIn(0, tabs.lastIndex)

                                var isDragging = false
                                var lastX = downX
                                var resolvedTargetIdx = downIndex

                                // Immediate Liquid Glass press-and-hold magnification
                                scope.launch {
                                    pillScaleX.animateTo(1.12f, animationSpec = magnifySpring)
                                }
                                scope.launch {
                                    pillScaleY.animateTo(1.10f, animationSpec = magnifySpring)
                                }
                                scope.launch {
                                    dockScale.animateTo(1.018f, animationSpec = magnifySpring)
                                }

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            resolvedTargetIdx = if (isDragging) {
                                                pillPosition.value.roundToInt().coerceIn(0, tabs.lastIndex)
                                            } else {
                                                downIndex
                                            }
                                            visualHighlightIndex = resolvedTargetIdx
                                            currentOnSelect(tabs[resolvedTargetIdx])
                                            break
                                        }

                                        val currentX = change.position.x
                                        if (!isDragging && abs(currentX - downX) > slop * 0.55f) {
                                            isDragging = true
                                        }

                                        if (isDragging) {
                                            change.consume()
                                            val fractionalIdx = ((currentX / slotWidthPx) - 0.5f)
                                                .coerceIn(0f, tabs.lastIndex.toFloat())
                                            scope.launch {
                                                pillPosition.snapTo(fractionalIdx)
                                            }
                                            val nearest = fractionalIdx.roundToInt().coerceIn(0, tabs.lastIndex)
                                            if (nearest != visualHighlightIndex) {
                                                visualHighlightIndex = nearest
                                            }
                                            lastX = currentX
                                        } else if (change.uptimeMillis - down.uptimeMillis > 120L) {
                                            isDragging = true
                                            val fractionalIdx = ((lastX / slotWidthPx) - 0.5f)
                                                .coerceIn(0f, tabs.lastIndex.toFloat())
                                            val nearest = fractionalIdx.roundToInt().coerceIn(0, tabs.lastIndex)
                                            visualHighlightIndex = nearest
                                            scope.launch {
                                                pillPosition.animateTo(fractionalIdx, animationSpec = snapSpring)
                                            }
                                        }
                                    }
                                } finally {
                                    // Always spring smoothly back to 1.0f and sleep idle
                                    val snapIdx = if (isDragging) {
                                        pillPosition.value.roundToInt().coerceIn(0, tabs.lastIndex)
                                    } else {
                                        resolvedTargetIdx
                                    }
                                    scope.launch {
                                        pillScaleX.animateTo(1f, animationSpec = snapSpring)
                                    }
                                    scope.launch {
                                        pillScaleY.animateTo(1f, animationSpec = snapSpring)
                                    }
                                    scope.launch {
                                        dockScale.animateTo(1f, animationSpec = snapSpring)
                                    }
                                    scope.launch {
                                        pillPosition.animateTo(
                                            targetValue = snapIdx.toFloat(),
                                            animationSpec = snapSpring
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    // Pure neutral frosted-glass active selection pill
                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = pillPosition.value * slotWidthPx
                                scaleX = pillScaleX.value
                                scaleY = pillScaleY.value
                            }
                            .clip(pillShape)
                            .background(pillBrush)
                            .border(1.dp, pillSpecularBorderBrush, pillShape)
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val active = visualHighlightIndex == index
                            val tint = if (active) {
                                if (ext.isDark) Color.White else ext.textPrimary
                            } else {
                                ext.textSecondary
                            }
                            val label = stringResource(tab.labelRes)

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics {
                                        role = Role.Tab
                                        selected = active
                                    }
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
