package com.example.optimize

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.uikit.ExpressiveTonalButton
import com.example.core.uikit.StyledSurface
import com.example.core.uikit.UiActivity
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.delay

private const val SECONDS_TO_OBJECT = 8

/**
 * Compiles the app once it is [ready] and has come to rest, and then starts it anew at a moment when that
 * disturbs nobody. Returns the notice to show meanwhile, or null.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberOptimization(viewModel: TravelViewModel, ready: Boolean): (@Composable () -> Unit)? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val typing by rememberUpdatedState(WindowInsets.isImeVisible)
    var secondsLeft by remember { mutableIntStateOf(0) }

    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        delay(12_000L)
        AppOptimizer.run(context.applicationContext)
        AppOptimizer.restartWanted.collect { wanted ->
            while (wanted && AppOptimizer.restartWanted.value) {
                delay(1_000L)
                val free = viewModel.restartConditions(typing).mayRestart
                val visible = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                when {
                    !free -> secondsLeft = 0
                    !visible -> if (viewModel.flushEverything()) AppOptimizer.endInBackground(context.applicationContext)
                    secondsLeft == 0 -> secondsLeft = SECONDS_TO_OBJECT
                    secondsLeft > 1 -> secondsLeft--
                    else -> {
                        val saved = viewModel.flushEverything()
                        // Something may have begun while the last of it was being written.
                        if (saved && viewModel.restartConditions(typing).mayRestart && AppOptimizer.restartWanted.value) {
                            AppOptimizer.restart(context, UiActivity.tabRoute)
                        }
                        secondsLeft = 0
                    }
                }
            }
            secondsLeft = 0
        }
    }
    if (secondsLeft == 0) return null
    return { RestartNotice(secondsLeft, onLater = AppOptimizer::postpone) }
}

@Composable
fun RestartNotice(secondsLeft: Int, onLater: () -> Unit) {
    val ja = AppLanguage.resolveEffective(LocalAppStrings.current.language) == AppLanguage.JA
    StyledSurface(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 520.dp).fillMaxWidth().testTag("restart_notice"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        floating = true
    ) {
        Row(
            Modifier.padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (ja) "最適化が完了しました" else "The app has been optimized",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                )
                Text(
                    if (ja) "${secondsLeft}秒後に再起動します" else "Restarting in $secondsLeft s",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            ExpressiveTonalButton(if (ja) "あとで" else "Later", onClick = onLater, modifier = Modifier.testTag("restart_later"))
        }
    }
}

@Composable
fun optimizeStateText(state: OptimizeState): String {
    val ja = AppLanguage.resolveEffective(LocalAppStrings.current.language) == AppLanguage.JA
    return when (state) {
        OptimizeState.UNKNOWN -> if (ja) "機械語への変換: 確認前" else "Machine code: not checked yet"
        OptimizeState.RUNNING -> if (ja) "機械語への変換: 変換中" else "Machine code: compiling"
        OptimizeState.WAITING_FOR_ANDROID -> if (ja) "機械語への変換: Android待ち" else "Machine code: waiting for Android"
        OptimizeState.DONE -> if (ja) "機械語への変換: 完了" else "Machine code: done"
        OptimizeState.FAILED -> if (ja) "機械語への変換: 失敗" else "Machine code: failed"
    }
}
