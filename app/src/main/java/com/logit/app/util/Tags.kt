package com.logit.app.util

import android.content.Context
import com.logit.app.R

object Tags {

    val ALL_KEYS = listOf(
        "Food",
        "Cafe",
        "Nature",
        "Heritage",
        "Night",
        "Rainy day",
    )

    private val KEY_TO_STRING_RES = mapOf(
        "Food" to R.string.tag_food,
        "Cafe" to R.string.tag_cafe,
        "Nature" to R.string.tag_nature,
        "Heritage" to R.string.tag_heritage,
        "Night" to R.string.tag_night,
        "Rainy day" to R.string.tag_rainy_day
    )

    private val STRING_TO_KEY = mapOf(
        "Food" to "Food",
        "food" to "Food",
        "음식" to "Food",

        "Cafe" to "Cafe",
        "cafe" to "Cafe",
        "카페" to "Cafe",

        "Nature" to "Nature",
        "nature" to "Nature",
        "자연" to "Nature",

        "Heritage" to "Heritage",
        "heritage" to "Heritage",
        "문화유산" to "Heritage",
        "유적" to "Heritage",

        "Night" to "Night",
        "night" to "Night",
        "야경" to "Night",
        "밤" to "Night",

        "Rainy day" to "Rainy day",
        "rainy day" to "Rainy day",
        "Rainy Day" to "Rainy day",
        "비 오는 날" to "Rainy day"
    )

    /**
     * Maps old Korean values (음식, 카페, 자연, 유적/문화유산, 밤/야경, 비 오는 날) or case variations back to standard English key.
     * Returns original tag if not recognized.
     */
    fun normalizeTag(tag: String): String {
        val trimmed = tag.trim()
        return STRING_TO_KEY[trimmed] ?: trimmed
    }

    /**
     * Returns resource ID for tag key if known.
     */
    fun getLabelRes(key: String): Int? {
        val normalized = normalizeTag(key)
        return KEY_TO_STRING_RES[normalized]
    }

    /**
     * Returns translated label for display.
     * If the tag is a known key (or normalizable to a known key), fetches the translated string resource.
     * Otherwise returns the original tag.
     */
    fun getDisplayLabel(context: Context, tag: String): String {
        val resId = getLabelRes(tag)
        return if (resId != null) {
            context.getString(resId)
        } else {
            tag
        }
    }
}
