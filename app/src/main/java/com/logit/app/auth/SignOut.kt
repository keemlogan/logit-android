package com.logit.app.auth

import android.app.NotificationManager
import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.SavedLogs
import com.logit.app.data.sample.SampleUsers
import com.logit.app.log.HistoryService
import com.logit.app.log.LocationHistoryPreferences
import com.logit.app.log.LocationService
import com.logit.app.log.LogSession
import com.logit.app.log.db.LogDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

fun signOutAndClear(context: Context) {
    val appContext = context.applicationContext

    // 1. Stop LocationService and HistoryService
    LocationService.stop(appContext)
    HistoryService.stop(appContext)

    runBlocking {
        withContext(Dispatchers.IO) {
            // 2. Discard running and finished Log in LogSession (Room rows and finished_log.json)
            LogSession.clear(appContext)

            // 3. Turn the history pref off and delete the history points
            LocationHistoryPreferences.setEnabled(appContext, false)
            LogDatabase.getInstance(appContext).historyPointDao().deleteAll()
        }
    }

    // 4. Clear SavedLogs
    SavedLogs.clear()

    // 5. Cancel all app notifications
    val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.cancelAll()

    // 6. Reset SampleUsers.ME
    SampleUsers.resetMe()

    // 7. Then call FirebaseAuth.signOut()
    FirebaseAuth.getInstance().signOut()
}
