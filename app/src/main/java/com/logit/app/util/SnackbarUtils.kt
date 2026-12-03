package com.logit.app.util

import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.logit.app.R

fun showLoadErrorSnackbar(
    view: View,
    message: String = "Couldn't load logs. Check your connection.",
    onRetry: () -> Unit
): Snackbar {
    val context = view.context
    val snackbar = Snackbar.make(view, message, Snackbar.LENGTH_INDEFINITE)
        .setBackgroundTint(ContextCompat.getColor(context, R.color.navy))
        .setTextColor(ContextCompat.getColor(context, R.color.white))
        .setActionTextColor(ContextCompat.getColor(context, R.color.amber))
        .setAction("Retry") {
            onRetry()
        }
    snackbar.show()
    return snackbar
}
