package com.example.data.prefs

/** What the window behind the Liquid Glass shows: the weather there is, or one of the person's own choice. */
enum class WindowWeather(val label: String, internal val weatherCode: Int?) {
    AUTO("実際の天気", null),
    CLEAR("晴れ", 0),
    RAIN("雨", 63),
    SNOW("雪", 73),
    FOG("くもった窓", 45);

    companion object {
        fun fromCode(raw: String?): WindowWeather = entries.firstOrNull { it.name == raw } ?: AUTO
    }
}
