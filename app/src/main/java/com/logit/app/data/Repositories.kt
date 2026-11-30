package com.logit.app.data

import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.firestore.FirestoreLogRepository
import com.logit.app.data.sample.SampleLogRepository

object Repositories {

    var logsOverride: LogRepository? = null

    val logs: LogRepository
        get() {
            logsOverride?.let { return it }
            return try {
                val user = FirebaseAuth.getInstance().currentUser
                if (user != null) {
                    FirestoreLogRepository()
                } else {
                    SampleLogRepository()
                }
            } catch (_: Exception) {
                SampleLogRepository()
            }
        }
}
