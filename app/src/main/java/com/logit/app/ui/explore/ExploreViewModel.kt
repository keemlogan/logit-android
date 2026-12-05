package com.logit.app.ui.explore

import android.view.View
import androidx.lifecycle.ViewModel

class ExploreViewModel : ViewModel() {
    var selectedTag: String? = null
    var currentCountryCode: String = "KR"
    var userPickedCountry: Boolean = false
    private val tagIds = mutableMapOf<String, Int>()

    fun getTagId(tag: String): Int {
        return tagIds.getOrPut(tag) { View.generateViewId() }
    }
}
