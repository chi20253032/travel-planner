package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The phone reaches the AI through the app itself; on a computer the family brings a key of its own. */
enum class AiKeyState { NOT_NEEDED, MISSING, KEPT }

internal val NO_AI_KEY_NEEDED: StateFlow<AiKeyState> = MutableStateFlow(AiKeyState.NOT_NEEDED)

/** The page of Google where a key is made. */
const val AI_KEY_PAGE = "https://aistudio.google.com/apikey"
