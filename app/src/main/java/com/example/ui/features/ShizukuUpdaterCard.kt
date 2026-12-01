package com.example.ui.features

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.core.uikit.ShizukuPowerUpdaterCard
import com.example.ui.viewmodel.TravelViewModel

@Composable
fun ShizukuUpdaterCard(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) = ShizukuPowerUpdaterCard(
    viewModel = viewModel,
    modifier = modifier
)
