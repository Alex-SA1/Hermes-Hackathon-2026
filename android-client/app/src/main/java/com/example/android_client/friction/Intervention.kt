package com.example.android_client.friction

import com.example.android_client.apps.AppCategories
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
    val loopCount: Int = 1,
    val maxLoops: Int = DEFAULT_MAX_LOOPS,
    val waitingDurationSeconds: Int = 30,
    /** The app's category, so the pause screen can ask questions that fit it. */
    val categoryCode: String = AppCategories.OTHER,
) {
    enum class Stage { INTENTION, WAITING, CHALLENGE, FIRST_WARNING, FINAL_WARNING, PAUSE }

    /** Number of filled segments in the 3-segment escalation meter (2 for W1, 3 for W2/Pause). */
    val warningSegmentsFilled: Int
        get() = when (stage) {
            Stage.FIRST_WARNING -> 2
            Stage.FINAL_WARNING, Stage.PAUSE -> 3
            else -> 1
        }

    fun onPattern(
        eventId: String,
        appId: String,
        appName: String,
        now: Instant,
        categoryCode: String = this.categoryCode,
        demo: Boolean = false,
        carryOver: Boolean = false,
    ): Intervention {
        // A batch of detector rules must never skip the user's chance to read and dismiss a step.
        if (eventId == lastEventId || visible || stage == Stage.PAUSE || stage == Stage.FINAL_WARNING ||
            stage == Stage.WAITING || stage == Stage.CHALLENGE) return this
        // Only the demo's app hopping takes the warning level to the next app; other apps start at the gate.
        if (appId != this.appId && !carryOver) return start(eventId, appId, appName, categoryCode)
        val here = if (appId == this.appId) this
            else copy(appId = appId, appName = appName, categoryCode = categoryCode)
        val countdown = if (demo) DEMO_WARNING_DURATION else FINAL_WARNING_DURATION
        return when (stage) {
            Stage.INTENTION -> here.copy(
                stage = Stage.FIRST_WARNING,
                lastEventId = eventId,
                visible = true,
                deadline = null,
                isReminder = false,
                loopCount = maxOf(loopCount + 1, 3).coerceAtMost(maxLoops),
            )
            Stage.FIRST_WARNING -> here.copy(
                stage = Stage.FINAL_WARNING,
                lastEventId = eventId,
                visible = true,
                deadline = now.plus(countdown),
                loopCount = maxOf(loopCount + 1, 4).coerceAtMost(maxLoops),
            )
            else -> here
        }
    }

    /** Demo only: straight to the pause, without the steps before it. */
    fun pauseNow(now: Instant) = copy(
        stage = Stage.PAUSE,
        visible = true,
        deadline = now.plus(PAUSE_DURATION),
        loopCount = maxLoops,
    )

    /** Demo only: straight to a challenge. */
    fun challengeNow(challenge: Int) = copy(stage = Stage.CHALLENGE, visible = true, deadline = null, challengeIndex = challenge)

    fun beginWaiting(now: Instant, minutes: Int, openingNumber: Int, challenge: Int): Intervention {
        require(stage == Stage.INTENTION && !isReminder)
        require(minutes in listOf(5, 10, 15) && openingNumber > 0)
        val waitSeconds = 30 * openingNumber
        return copy(
            stage = Stage.WAITING,
            deadline = now.plusSeconds(waitSeconds.toLong()),
            intendedMinutes = minutes,
            challengeIndex = challenge,
            waitingDurationSeconds = waitSeconds,
        )
    }

    fun continueAfterWait(now: Instant): Intervention {
        require(stage == Stage.WAITING && deadline != null && !now.isBefore(deadline))
        return copy(stage = Stage.CHALLENGE, deadline = null)
    }

    fun completeChallenge(now: Instant): Intervention {
        require(stage == Stage.CHALLENGE)
        return copy(
            stage = Stage.INTENTION,
            isReminder = true,
            visible = false,
            deadline = now.plus(Duration.ofMinutes(intendedMinutes.toLong())),
        )
    }

    /** A final warning becomes a pause only while the same app is still in front. */
    fun tick(now: Instant, activeAppId: String?): Intervention? = when {
        stage == Stage.INTENTION && deadline != null && !now.isBefore(deadline) ->
            if (activeAppId == appId) copy(visible = true, deadline = null, isReminder = true) else null
        stage == Stage.FINAL_WARNING && deadline != null && !now.isBefore(deadline) ->
            if (activeAppId == appId) copy(
                stage = Stage.PAUSE,
                visible = true,
                deadline = now.plus(PAUSE_DURATION),
                loopCount = maxLoops,
            ) else null
        stage == Stage.PAUSE && deadline != null && !now.isBefore(deadline) -> null
        else -> this
    }

    fun dismiss(now: Instant = Instant.now(), intendedMinutes: Int = 5) =
        if (stage == Stage.INTENTION) copy(
            visible = false,
            deadline = now.plus(Duration.ofMinutes(intendedMinutes.toLong())),
            isReminder = false,
        ) else copy(visible = false)

    companion object {
        const val DEFAULT_MAX_LOOPS = 5
        val FINAL_WARNING_DURATION: Duration = Duration.ofMinutes(2)
        val DEMO_WARNING_DURATION: Duration = Duration.ofSeconds(10)
        val PAUSE_DURATION: Duration = Duration.ofMinutes(15)

        fun start(eventId: String, appId: String, appName: String, categoryCode: String = AppCategories.OTHER) =
            Intervention(appId, appName, Stage.INTENTION, eventId, categoryCode = categoryCode)
    }
}
