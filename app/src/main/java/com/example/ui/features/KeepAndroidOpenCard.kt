package com.example.ui.features

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.core.uikit.KeepAndroidOpenBanner as UiKitKeepAndroidOpenBanner
import com.example.core.uikit.KeepAndroidOpenCampaign as UiKitKeepAndroidOpenCampaign
import com.example.core.uikit.KeepAndroidOpenCard as UiKitKeepAndroidOpenCard

typealias KeepAndroidOpenCampaign = UiKitKeepAndroidOpenCampaign

@Composable
fun KeepAndroidOpenBanner(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) = UiKitKeepAndroidOpenBanner(
    onShowToast = onShowToast,
    modifier = modifier
)

@Composable
fun KeepAndroidOpenCard(
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) = UiKitKeepAndroidOpenCard(
    onShowToast = onShowToast,
    modifier = modifier
)
