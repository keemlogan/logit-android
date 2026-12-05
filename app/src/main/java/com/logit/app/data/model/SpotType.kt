package com.logit.app.data.model

import androidx.annotation.StringRes
import com.logit.app.R

enum class SpotType {
    EAT,
    CAFE,
    DO,
    SPOT;

    val labelRes: Int
        @StringRes get() = when (this) {
            EAT -> R.string.spot_type_eat
            CAFE -> R.string.spot_type_cafe
            DO -> R.string.spot_type_do
            SPOT -> R.string.spot_type_spot
        }
}
