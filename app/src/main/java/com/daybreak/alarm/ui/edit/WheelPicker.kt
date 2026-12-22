package com.daybreak.alarm.ui.edit

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daybreak.alarm.ui.theme.ClockStyle
import kotlin.math.abs

/**
 * 3D drum picker: items tilt away on a cylinder, snap into place and tick with a light
 * haptic as they pass the centre. Loops "forever" in both directions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    count: Int,
    initialIndex: Int,
    label: (Int) -> String,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemHeight = 56.dp
    val visible = 3
    val density = LocalDensity.current
    val itemPx = with(density) { itemHeight.toPx() }
    val total = count * 400
    val state = rememberLazyListState(initialFirstVisibleItemIndex = count * 200 + initialIndex - 1)
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val center by remember {
        derivedStateOf {
            state.firstVisibleItemIndex + (if (state.firstVisibleItemScrollOffset > itemPx / 2f) 1 else 0) + 1
        }
    }
    val latest by rememberUpdatedState(onSelected)
    val view = LocalView.current

    LaunchedEffect(state) {
        var first = true
        snapshotFlow { center }.collect {
            if (!first) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            first = false
        }
    }
    LaunchedEffect(state.isScrollInProgress) {
        if (!state.isScrollInProgress) latest(Math.floorMod(center, count))
    }

    Box(modifier.height(itemHeight * visible)) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(total) { i ->
                val d = i - center
                Box(
                    Modifier
                        .height(itemHeight)
                        .fillMaxWidth()
                        .graphicsLayer {
                            rotationX = (d * -30f).coerceIn(-75f, 75f)
                            alpha = if (d == 0) 1f else (0.45f - 0.1f * (abs(d) - 1)).coerceAtLeast(0.1f)
                            cameraDistance = 10f * this.density
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(Math.floorMod(i, count)),
                        style = ClockStyle.copy(fontSize = if (d == 0) 42.sp else 30.sp),
                    )
                }
            }
        }
    }
}
