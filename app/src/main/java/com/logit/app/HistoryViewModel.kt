package com.logit.app

import androidx.lifecycle.ViewModel
import com.logit.app.data.model.Visibility

class HistoryViewModel : ViewModel() {
    var visibility: Visibility = Visibility.FOLLOWERS
    var title: String = ""
    var selectedDayIndex: Int = 1
    var startHour: Int = 13
    var startMinute: Int = 0
    var endHour: Int = 17
    var endMinute: Int = 30
    var isTitleManuallyEdited: Boolean = false
    var lastDayText: String = "Yesterday"
}
