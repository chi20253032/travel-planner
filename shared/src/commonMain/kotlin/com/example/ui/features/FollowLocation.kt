package com.example.ui.features

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.example.ui.state.TravelPlannerController

/** While this is on screen the position moves along: a speed, an arrow or a dot on a map that stands still is wrong. */
@Composable
fun FollowLocation(controller: TravelPlannerController) {
    DisposableEffect(controller) {
        controller.followLocation(true)
        onDispose { controller.followLocation(false) }
    }
}
