package com.example.ui.foldable

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.catch

enum class DevicePosture {
    FLAT,
    BOOK,
    TABLETOP
}

@Composable
fun rememberDevicePosture(): State<DevicePosture> {
    val context = LocalContext.current
    val activity = context as? Activity
    return produceState(initialValue = DevicePosture.FLAT, key1 = activity) {
        if (activity == null) {
            value = DevicePosture.FLAT
            return@produceState
        }
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .catch {
                value = DevicePosture.FLAT
            }
            .collect { layoutInfo ->
                val folding = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                value = when {
                    folding == null -> DevicePosture.FLAT
                    folding.state == FoldingFeature.State.HALF_OPENED &&
                        folding.orientation == FoldingFeature.Orientation.HORIZONTAL -> DevicePosture.TABLETOP
                    folding.state == FoldingFeature.State.HALF_OPENED &&
                        folding.orientation == FoldingFeature.Orientation.VERTICAL -> DevicePosture.BOOK
                    else -> DevicePosture.FLAT
                }
            }
    }
}
