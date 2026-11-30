package com.logit.app.util

import android.content.Context
import android.content.Intent
import com.logit.app.R
import com.logit.app.data.model.LogEntry

object ShareLinks {

    fun linkFor(context: Context, log: LogEntry): String {
        val baseUrl = context.getString(R.string.share_base_url)
        return "$baseUrl${log.id}"
    }

    fun linkFor(log: LogEntry): String {
        return "https://logit-jet.vercel.app/l/${log.id}"
    }

    fun share(context: Context, log: LogEntry) {
        val link = linkFor(context, log)
        val text = "${log.title} on logit: $link"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val chooserIntent = Intent.createChooser(sendIntent, "Share log")
        context.startActivity(chooserIntent)
    }
}

fun linkFor(context: Context, log: LogEntry): String = ShareLinks.linkFor(context, log)
fun linkFor(log: LogEntry): String = ShareLinks.linkFor(log)
fun share(context: Context, log: LogEntry) = ShareLinks.share(context, log)
