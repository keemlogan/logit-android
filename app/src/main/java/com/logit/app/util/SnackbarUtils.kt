package com.logit.app.util

import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.logit.app.R

fun showLoadErrorSnackbar(
    view: View,
    message: String = view.context.getString(R.string.explore_error_load_failed),
    anchorView: View? = null,
    onRetry: (() -> Unit)? = null
): Snackbar {
    val context = view.context
    val snackbar = Snackbar.make(view, message, Snackbar.LENGTH_INDEFINITE)
        .setBackgroundTint(ContextCompat.getColor(context, R.color.navy))
        .setTextColor(ContextCompat.getColor(context, R.color.white))
    if (onRetry != null) {
        snackbar.setActionTextColor(ContextCompat.getColor(context, R.color.amber))
            .setAction(context.getString(R.string.retry)) {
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
