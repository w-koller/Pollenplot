package io.github.wkoller.pollenplot.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.computeWindowSizeClass

/**
 * The window's size class from Material's breakpoints: compact under 600 dp wide (a phone held upright), medium to
 * 840 dp (a phone on its side, a small tablet or an unfolded phone) and expanded beyond (a tablet).
 */
@Composable
fun windowSizeClass(): WindowSizeClass {
    val size = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        WindowSizeClass.BREAKPOINTS_V1.computeWindowSizeClass(size.width.toDp().value, size.height.toDp().value)
    }
}

/** Whether the window is medium or wider, where the tabs move to a rail at the side. */
@Composable
fun mediumWindow(): Boolean = windowSizeClass().isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/** Whether the window is expanded, where the rail has room to show its labels beside its icons and screens can use two panes. */
@Composable
fun expandedWindow(): Boolean = windowSizeClass().isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

/**
 * A side-by-side layout on expanded windows (840 dp and wider), showing [primary] on the left and [secondary] on the
 * right with a hairline divider between them. On compact and medium windows only [primary] is shown. Each pane is told
 * its own width, so a list in it takes its margins from the pane and not from the window.
 */
@Composable
fun TwoPane(
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    primaryWeight: Float = 0.45f,
) {
    if (!expandedWindow()) {
        primary()
        return
    }
    Row(modifier.fillMaxSize()) {
        Pane(Modifier.weight(primaryWeight).fillMaxHeight(), primary)
        VerticalDivider()
        Pane(Modifier.weight(1f - primaryWeight).fillMaxHeight(), secondary)
    }
}

@Composable
private fun Pane(modifier: Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        CompositionLocalProvider(LocalPaneWidth provides maxWidth, content = content)
    }
}
