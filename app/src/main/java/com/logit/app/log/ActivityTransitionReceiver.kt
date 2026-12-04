package com.logit.app.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.logit.app.data.model.TransportMode

class ActivityTransitionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (ActivityTransitionResult.hasResult(intent)) {
            val result = ActivityTransitionResult.extractResult(intent)
            if (result != null) {
                for (event in result.transitionEvents) {
                    if (event.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                        val mode = when (event.activityType) {
                            DetectedActivity.WALKING -> TransportMode.WALK
                            DetectedActivity.ON_BICYCLE -> TransportMode.BIKE
                            DetectedActivity.IN_VEHICLE -> TransportMode.VEHICLE
                            else -> null
                        }
                        if (mode != null) {
                            LogSession.setActivityRecognitionMode(mode)
                        }
                    }
                }
            }
        }
    }
}
