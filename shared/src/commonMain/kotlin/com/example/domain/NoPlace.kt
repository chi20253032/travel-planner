package com.example.domain

/**
 * What the app itself writes where no place has been chosen yet, in every language. Somewhere in the world there is a
 * house or a street with each of these names, and its weather would pass for that of the trip.
 */
internal val NOT_A_PLACE = setOf(
    "未定", "Undecided", "待定", "미정", "Por definir", "À définir", "Offen", "A definir",
    "未設定", "Not set", "未设置", "미설정", "Sin definir", "Non défini", "Nicht festgelegt", "Não definido"
)

/** The place that was typed, or nothing when there is none yet. */
fun String?.asPlace(): String = this?.trim()?.takeUnless { it in NOT_A_PLACE }.orEmpty()
