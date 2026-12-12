package com.example.android_client.detection

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import java.time.Instant

/** The few things Android reports that detection cares about. */
sealed interface PhoneEvent {
    val at: Instant

    data class ScreenOpened(override val at: Instant, val packageName: String, val screen: String) : PhoneEvent
    data class ScreenLeft(override val at: Instant, val packageName: String, val screen: String) : PhoneEvent
    data class Locked(override val at: Instant) : PhoneEvent
    data class Unlocked(override val at: Instant) : PhoneEvent
}

fun interface UsageEventSource {
    /** Oldest first. Includes [from], excludes [until]. */
    fun read(from: Instant, until: Instant): List<PhoneEvent>
}

class AndroidUsageEventSource(context: Context) : UsageEventSource {
    private val manager = context.getSystemService(UsageStatsManager::class.java)

    override fun read(from: Instant, until: Instant): List<PhoneEvent> {
        // Null while the phone has not been unlocked since it started.
        val events = manager.queryEvents(from.toEpochMilli(), until.toEpochMilli()) ?: return emptyList()
        val event = UsageEvents.Event()
        return buildList { while (events.getNextEvent(event)) event.toPhoneEvent()?.let(::add) }
    }

    private fun UsageEvents.Event.toPhoneEvent(): PhoneEvent? {
        val at = Instant.ofEpochMilli(timeStamp)
        return when (eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED -> PhoneEvent.ScreenOpened(at, packageName, className.orEmpty())
            UsageEvents.Event.ACTIVITY_PAUSED -> PhoneEvent.ScreenLeft(at, packageName, className.orEmpty())
            UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN -> PhoneEvent.Locked(at)
            UsageEvents.Event.KEYGUARD_HIDDEN -> PhoneEvent.Unlocked(at)
            else -> null
        }
    }
}
