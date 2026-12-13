package com.example.android_client.nudges

import android.app.Activity
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.example.android_client.ClemenTimeApplication
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.reflection.CheckIn
import com.example.android_client.reflection.CheckInOutcome
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant

/** The one-tap answers on the nudge. Each is saved as a check-in linked to the pattern. */
internal enum class NudgeAnswer(val label: String) {
    JUST_BORED("Just bored"), WILL_STOP("I'll stop"), WAS_FINE("This was fine")
}

internal const val EXTRA_ANSWER = "nudge_answer"

private val answerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun saveAnswer(context: Context, intent: Intent, onDone: () -> Unit = {}) {
    context.getSystemService(NotificationManager::class.java).cancel(PatternNudges.NOTIFICATION_ID)
    val nudge = Nudge.from(intent)
    val answer = NudgeAnswer.entries.find { it.name == intent.getStringExtra(EXTRA_ANSWER) }
    if (nudge == null || answer == null) return onDone()
    val container = (context.applicationContext as ClemenTimeApplication).container
    answerScope.launch {
        try {
            val now = Instant.now()
            val data = container.visibleData(nudge.userId).first()
            val outcome = when (answer) {
                NudgeAnswer.WILL_STOP -> CheckInOutcome.CLOSED
                NudgeAnswer.WAS_FINE -> CheckInOutcome.FINE
                NudgeAnswer.JUST_BORED -> null
            }
            data.checkIns.save(
                CheckIn(promptCode = "NUDGE", patternEventId = nudge.eventId,
                    answerText = answer.label, outcomeCode = outcome, occurredAt = now),
            )
            if (answer == NudgeAnswer.WILL_STOP) {
                data.progressActions.record(
                    ProgressAction(
                        type = ProgressActionType.URGE_RESISTED,
                        occurredAt = now,
                        patternEventId = nudge.eventId,
                    )
                )
            }
            runCatching { SyncScheduler.signal(context.applicationContext) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // The pattern can be gone, for example after demo mode was switched.
            Log.w("ClemNudge", "Could not save the nudge answer", error)
        } finally {
            onDone()
        }
    }
}

/** Saves an answer without opening anything, so the user stays where they are. */
class NudgeAnswerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        saveAnswer(context, intent, pending::finish)
    }
}

/** "I'll stop" also leaves the app, which Android only allows from an activity. It draws nothing. */
class NudgeStopActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saveAnswer(this, intent)
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
