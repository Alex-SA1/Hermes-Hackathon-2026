package com.example.android_client.reflection

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.android_client.core.AppContainer
import com.example.android_client.dashboard.ProgressAction
import com.example.android_client.dashboard.ProgressActionType
import com.example.android_client.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A check-in the user asked for by tapping a nudge. */
data class CheckInRequest(val patternEventId: String, val appId: String, val appName: String)

private const val LAST_ASKED = "how_are_you"

/**
 * At most once a day, and only for someone who has checked in before and not yet today, so a new user is not
 * interrupted on their first open. A design choice, not a researched number.
 */
internal fun shouldAskHowAreYou(lastAsked: LocalDate?, checkInDays: List<LocalDate>, today: LocalDate) =
    lastAsked != today && checkInDays.isNotEmpty() && today !in checkInDays

internal fun shouldRecordUrgeResisted(outcomeCode: String?): Boolean =
    outcomeCode == CheckInOutcome.CLOSED

/** Shows the quick check-in sheet and the "how are you?" dialog on top of the app. */
@Composable
fun CheckInHost(
    container: AppContainer,
    userId: String,
    request: CheckInRequest?,
    onRequestDone: () -> Unit,
    askNow: Boolean,
    onAskDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var askedByTime by rememberSaveable(userId) { mutableStateOf(false) }

    LaunchedEffect(userId) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val preferences = container.visiblePreferences(userId).first()
            val days = container.visibleData(userId).first().checkIns.observeAll().first()
                .map { it.occurredAt.atZone(ZoneId.systemDefault()).toLocalDate() }
            val today = LocalDate.now()
            if (shouldAskHowAreYou(preferences.date(LAST_ASKED), days, today)) {
                preferences.setDate(LAST_ASKED, today)
                askedByTime = true
            }
        }
    }

    fun save(checkIn: CheckIn) {
        scope.launch {
            try {
                val data = container.visibleData(userId).first()
                data.checkIns.save(checkIn)
                if (shouldRecordUrgeResisted(checkIn.outcomeCode)) {
                    data.progressActions.record(
                        ProgressAction(
                            type = ProgressActionType.URGE_RESISTED,
                            occurredAt = checkIn.occurredAt,
                            patternEventId = checkIn.patternEventId,
                        )
                    )
                }
                runCatching { SyncScheduler.signal(context.applicationContext) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("ClemCheckIn", "Could not save the check-in", error)
            }
        }
    }

    if (request != null) {
        fun finish(answers: QuickAnswers, outcome: String, leave: (Context) -> Unit) {
            save(CheckIn(
                promptCode = "QUICK", patternEventId = request.patternEventId, contextCode = answers.contextCode,
                moodCode = answers.moodCode, answerText = answers.answerText, outcomeCode = outcome,
                occurredAt = Instant.now(),
            ))
            onRequestDone()
            leave(context)
        }
        QuickCheckInSheet(
            appName = request.appName,
            onBackToApp = { finish(it, CheckInOutcome.KEPT_GOING) { context -> openApp(context, request.appId) } },
            onCloseApp = { finish(it, CheckInOutcome.CLOSED, ::goHome) },
            onDismiss = onRequestDone,
        )
    } else if (askedByTime || askNow) {
        val close = {
            askedByTime = false
            onAskDone()
        }
        HowAreYouDialog(
            onSave = { mood ->
                save(CheckIn(promptCode = "RANDOM", moodCode = mood.code, occurredAt = Instant.now()))
                close()
            },
            onDismiss = close,
        )
    }
}

/** Sample apps are usually not installed; then the sheet just closes. */
private fun openApp(context: Context, appId: String) {
    context.packageManager.getLaunchIntentForPackage(appId.removePrefix("ANDROID:"))?.let(context::startActivity)
}

private fun goHome(context: Context) = context.startActivity(
    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)
