package com.logit.app.ui.explore

import java.util.Locale

data class Country(
    val code: String,
    val english: String,
    val korean: String
) {
    override fun toString(): String {
        return if (english == korean) english else "$english · $korean"
    }
}

object Countries {
    val all: List<Country> by lazy {
        Locale.getISOCountries()
            .mapNotNull { code ->
                val locale = Locale.Builder().setRegion(code).build()
                val english = locale.getDisplayCountry(Locale.ENGLISH)
                val korean = locale.getDisplayCountry(Locale.KOREAN)
                if (english.isBlank() || korean.isBlank()) {
                    null
                } else {
                    Country(code, english, korean)
                }
            }
            .sortedBy { it.english }
    }

    fun byCode(code: String): Country? {
        return all.find { it.code.equals(code, ignoreCase = true) }
    }

    fun search(query: String, from: List<Country> = all): List<Country> {
        val q = query.trim()
        if (q.isEmpty()) return from
        return from.filter { country ->
            country.code.equals(q, ignoreCase = true) ||
            country.english.startsWith(q, ignoreCase = true) ||
            country.english.split(Regex("[ \\-(]"))
                .filter { it.isNotEmpty() }
                .any { word -> word.startsWith(q, ignoreCase = true) } ||
            country.korean.startsWith(q, ignoreCase = true)
        }
    }
}
