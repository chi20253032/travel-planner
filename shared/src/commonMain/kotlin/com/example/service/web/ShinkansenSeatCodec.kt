package com.example.service.web

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

object ShinkansenSeatCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseSeats(routeJson: String): Map<String, String> {
        val trimmed = routeJson.trim()
        if (!trimmed.startsWith("{")) return emptyMap()
        return runCatching {
            val root = json.parseToJsonElement(trimmed).jsonObject
            val seatsObj = root["shinkansenSeats"] as? JsonObject ?: return@runCatching emptyMap()
            val out = linkedMapOf<String, String>()
            seatsObj.entries.forEach { (k, el) ->
                val v = (el as? JsonPrimitive)?.content?.trim().orEmpty()
                if (v.isNotEmpty()) out[k] = v
            }
            out
        }.getOrDefault(emptyMap())
    }

    data class Seat(val car: Int, val row: Int, val letter: String, val person: String) {
        override fun toString() = "$person：${car}号車 ${row}番$letter"
    }

    private val PLACE = Regex("""(\d{1,2})\D+(\d{1,2})([A-E])$""")

    /** Who sits where, by car and row. The keys come from the app ("11_3A") and from the shared page ("11号車-3A"). */
    fun places(seats: Map<String, String>): List<Seat> = seats.mapNotNull { (key, person) ->
        PLACE.find(key)?.destructured?.let { (car, row, letter) -> Seat(car.toInt(), row.toInt(), letter, person) }
    }.distinct().sortedWith(compareBy({ it.car }, { it.row }, { it.letter }))

    fun isGreenCar(car: Int): Boolean = car in 8..10

    fun withSeats(routeJson: String, seats: Map<String, String>): String {
        val trimmed = routeJson.trim()
        val existingObj = if (trimmed.startsWith("{")) {
            runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
        } else null

        val seatsObj = buildJsonObject {
            seats.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) put(k, v)
            }
        }

        val updated = buildJsonObject {
            if (existingObj != null) {
                existingObj.entries.forEach { (k, v) ->
                    if (k != "shinkansenSeats") put(k, v)
                }
            } else if (trimmed.isNotBlank()) {
                put("legacyRoute", trimmed)
            }
            put("shinkansenSeats", seatsObj)
        }
        return updated.toString()
    }
}
