package com.logit.app.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.snackbar.Snackbar
import com.logit.app.R
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility

object ShareLinks {

    fun linkFor(baseUrl: String, log: LogEntry): String {
        return "$baseUrl${log.id}"
    }

    fun share(context: Context, log: LogEntry, anchorView: View? = null) {
        if (log.visibility != Visibility.PUBLIC) {
            val view = anchorView ?: (context as? Activity)?.findViewById(android.R.id.content)
            view?.let {
                Snackbar.make(it, "Only public logs can be shared by link", Snackbar.LENGTH_SHORT)
                    .setBackgroundTint(ContextCompat.getColor(context, R.color.navy))
                    .setTextColor(ContextCompat.getColor(context, R.color.white))
                    .show()
            }
            return
        }
        val baseUrl = context.getString(R.string.share_base_url)
        val link = linkFor(baseUrl, log)
        val text = "${log.title} on logit: $link"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val chooserIntent = Intent.createChooser(sendIntent, "Share log")
        context.startActivity(chooserIntent)
    }
}
