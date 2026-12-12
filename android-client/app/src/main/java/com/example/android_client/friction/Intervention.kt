package com.example.android_client.friction

import java.time.Duration
import java.time.Instant

/** One app's intervention. Deadlines are wall-clock times so rotation never resets a timer. */
data class Intervention(
    val appId: String,
    val appName: String,
    val stage: Stage,
    val lastEventId: String,
    val visible: Boolean = true,
    val deadline: Instant? = null,
    val isReminder: Boolean = false,
    val intendedMinutes: Int = 5,
    val challengeIndex: Int = 0,
) {
    enum class Stage { INTENTION, WAITING, CHALLENGE, FIRST_WARNING, FINAL_WARNING, PAUSE }

    fun onPattern(eventId: String, appId: String, appName: String, now: Instant): Intervention {
        // A batch of detector rules must never skip the user's chance to read and dismiss a step.
        if (eventId == lastEventId || visible || stage == Stage.PAUSE || stage == Stage.FINAL_WARNING ||
            stage == Stage.WAITING || stage == Stage.CHALLENGE) return this
        if (appId != this.appId) return start(eventId, appId, appName)
        return when (stage) {
            Stage.INTENTION -> copy(stage = Stage.FIRST_WARNING, lastEventId = eventId,
                visible = true, deadline = null, isReminder = false)
            Stage.FIRST_WARNING -> copy(
                stage = Stage.FINAL_WARNING, lastEventId = eventId, visible = true,
                deadline = now.plus(FINAL_WARNING_DURATION),
            )
            else -> this
        }
    }

    fun beginWaiting(now: Instant, minutes: Int, openingNumber: Int, challenge: Int): Intervention {
        require(stage == Stage.INTENTION && !isReminder)
        require(minutes in listOf(5, 10, 15) && openingNumber > 0)
        return copy(stage = Stage.WAITING, deadline = now.plusSeconds(30L * openingNumber),
            intendedMinutes = minutes, challengeIndex = challenge)
    }

    fun continueAfterWait(now: Instant): Intervention {
        require(stage == Stage.WAITING && deadline != null && !now.isBefore(deadline))
        return copy(stage = Stage.CHALLENGE, deadline = null)
    }

    fun completeChallenge(now: Instant): Intervention {
        require(stage == Stage.CHALLENGE)
        return copy(stage = Stage.INTENTION, isReminder = true, visible = false,
            deadline = now.plus(Duration.ofMinutes(intendedMinutes.toLong())))
    }

    /** A final warning becomes a pause only while the same app is still in front. */
    fun tick(now: Instant, activeAppId: String?): Intervention? = when {
        stage == Stage.INTENTION && deadline != null && !now.isBefore(deadline) ->
            if (activeAppId == appId) copy(visible = true, deadline = null, isReminder = true) else null
        stage == Stage.FINAL_WARNING && deadline != null && !now.isBefore(deadline) ->
            if (activeAppId == appId) copy(stage = Stage.PAUSE, visible = true,
                deadline = now.plus(PAUSE_DURATION)) else null
        stage == Stage.PAUSE && deadline != null && !now.isBefore(deadline) -> null
        else -> this
    }

    fun dismiss(now: Instant = Instant.now(), intendedMinutes: Int = 5) =
        if (stage == Stage.INTENTION) copy(visible = false,
            deadline = now.plus(Duration.ofMinutes(intendedMinutes.toLong())), isReminder = false)
        else copy(visible = false)

    companion object {
        val FINAL_WARNING_DURATION: Duration = Duration.ofMinutes(2)
        val PAUSE_DURATION: Duration = Duration.ofMinutes(15)

        fun start(eventId: String, appId: String, appName: String) =
            Intervention(appId, appName, Stage.INTENTION, eventId)
    }
}
