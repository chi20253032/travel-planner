package com.example.domain

import com.example.data.models.TravelPlan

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

/** Where the family sets out from: as in the trip that is open, or else in the latest one that says so. Nobody is taken to live in Tokyo. */
fun homeOf(plans: List<TravelPlan>, openTrip: Int? = null): String =
    (listOfNotNull(plans.find { it.id == openTrip }) + plans.sortedByDescending { it.id }).firstNotNullOfOrNull { it.homeLocation.asPlace().ifEmpty { null } }.orEmpty()
