package com.logit.app.util

import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.logit.app.R

fun showLoadErrorSnackbar(
    view: View,
    message: String = "Couldn't load logs. Check your connection.",
    anchorView: View? = null,
    onRetry: (() -> Unit)? = null
): Snackbar {
    val context = view.context
    val snackbar = Snackbar.make(view, message, Snackbar.LENGTH_INDEFINITE)
        .setBackgroundTint(ContextCompat.getColor(context, R.color.navy))
        .setTextColor(ContextCompat.getColor(context, R.color.white))
    if (onRetry != null) {
        snackbar.setActionTextColor(ContextCompat.getColor(context, R.color.amber))
            .setAction("Retry") {
                if (view.isAttachedToWindow) {
                    onRetry()
                }
            }
    }
    if (anchorView != null) {
        snackbar.anchorView = anchorView
    }
    snackbar.show()
    return snackbar
}
