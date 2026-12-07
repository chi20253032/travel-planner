package com.example.service.web

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
