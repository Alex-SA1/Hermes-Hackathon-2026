package com.example.android_client.detection

import java.time.Instant

/** One visit to a package, as rebuilt from Android's events. */
data class Visit(val packageName: String, val start: Instant, val end: Instant, val isOpen: Boolean)

/**
 * Turns "this screen opened, that screen closed" into visits.
 *
 * Moving between screens of the same app is one visit. It ends when another app opens or the phone
 * locks, so the last one is still open.
 */
fun buildVisits(events: List<PhoneEvent>, now: Instant): List<Visit> {
    val finished = mutableListOf<Visit>()
    var current: OpenVisit? = null

    for (event in events) {
        val visit = current
        current = when (event) {
            is PhoneEvent.ScreenOpened ->
                if (visit?.packageName == event.packageName) visit.copy(screen = event.screen, leftAt = null)
                else {
                    visit?.let { finished += it.endedBy(event.at) }
                    OpenVisit(event.packageName, event.screen, event.at)
                }
            // Android may report an older screen of the same app late. Only the one in front counts.
            is PhoneEvent.ScreenLeft ->
                if (visit?.packageName == event.packageName && visit.screen == event.screen) visit.copy(leftAt = event.at)
                else visit
            is PhoneEvent.Locked -> {
                visit?.let { finished += it.endedBy(event.at) }
                null
            }
            is PhoneEvent.Unlocked -> visit
        }
    }
    return finished + listOfNotNull(current?.endedBy(now)?.copy(isOpen = true))
}

private data class OpenVisit(
    val packageName: String,
    val screen: String,
    val start: Instant,
    val leftAt: Instant? = null,
) {
    fun endedBy(at: Instant) = Visit(packageName, start, leftAt ?: at, isOpen = false)
}
