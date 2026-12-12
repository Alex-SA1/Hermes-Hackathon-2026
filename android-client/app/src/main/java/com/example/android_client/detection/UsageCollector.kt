package com.example.android_client.detection

import com.example.android_client.apps.RiskLevel
import com.example.android_client.core.AccountData
import com.example.android_client.detection.rules.appSwitching
import com.example.android_client.detection.rules.checkAndClose
import com.example.android_client.detection.rules.lateNight
import com.example.android_client.detection.rules.longScroll
import com.example.android_client.detection.rules.moneyApps
import com.example.android_client.detection.rules.wakeUpCheck
import com.example.android_client.detection.rules.workAfterHours
import com.example.android_client.patterns.PatternEvent
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val rules: List<(Usage) -> List<PatternEvent>> =
    listOf(::checkAndClose, ::longScroll, ::wakeUpCheck, ::lateNight, ::appSwitching, ::workAfterHours, ::moneyApps)

/** Turns what Android reports into saved visits, then lets every rule look at them. */
class UsageCollector(
    private val events: UsageEventSource,
    private val installedApps: InstalledApps,
    private val data: AccountData,
) {
    private val appsByPackage = mutableMapOf<String, InstalledApp?>()

    /** True when a previously unseen pattern was saved, so sync can publish fresh badge progress. */
    suspend fun collect(now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val openVisit = saveNewVisits(now)
        val usage = currentUsage(openVisit, now, zone)
        val detected = rules.flatMap { it(usage) }.distinctBy { it.id }
        var savedAny = false
        detected.forEach { if (data.patternEvents.record(it)) savedAny = true }
        return savedAny
    }

    /**
     * Starts reading at the last saved visit, so a visit that was still open gets its real end. The first
     * time, that is everything Android still remembers. Returns the visit going on right now, if any.
     */
    private suspend fun saveNewVisits(now: Instant): AppSession? {
        val oldest = now.minus(KEEP_DAYS, ChronoUnit.DAYS)
        val from = data.appSessions.latest()?.startedAt ?: oldest
        val visits = buildVisits(events.read(from, now), now).mapNotNull { visit ->
            findApp(visit.packageName)?.let { visit to AppSession(it.app.id, visit.start, visit.end) }
        }
        data.appSessions.save(visits.map { (_, session) -> session })
        data.appSessions.forgetBefore(oldest)
        return visits.lastOrNull { (visit, _) -> visit.isOpen }?.second
    }

    /** Looks an app up once, and saves it before its visits, which point to it. */
    private suspend fun findApp(packageName: String): InstalledApp? {
        if (packageName !in appsByPackage) {
            val found = installedApps.find(packageName)
            if (found != null) {
                data.apps.save(found.app)
                data.apps.setDefaultClass(found.app.id, found.defaultClass.riskLevel, found.defaultClass.categoryCode)
            }
            appsByPackage[packageName] = found
        }
        return appsByPackage[packageName]
    }

    private suspend fun currentUsage(openVisit: AppSession?, now: Instant, zone: ZoneId): Usage {
        val classes = data.apps.observeAll().first().associate { it.app.id to it.appClass }
        val sessions = data.appSessions.all().map { session ->
            val appClass = classes[session.appId]
            Session(
                appId = session.appId,
                start = session.startedAt,
                end = session.endedAt,
                risk = appClass?.riskLevel ?: RiskLevel.SAFE,
                category = appClass?.categoryCode.orEmpty(),
                // Not the end time: the database rounds it to milliseconds.
                isOpen = session.appId == openVisit?.appId && session.startedAt == openVisit.startedAt,
            )
        }
        return Usage(
            now = now,
            zone = zone,
            settings = data.settings.observe().first(),
            sessions = sessions,
            recentEvents = data.patternEvents
                .observeBetween(now.minus(1, ChronoUnit.DAYS), now.plusMillis(1)).first(),
            unlocksSince = { since -> events.read(since, now).filterIsInstance<PhoneEvent.Unlocked>().map { it.at } },
        )
    }

    private companion object {
        /** Two weeks for comparing one week with the one before, plus a day of slack. */
        const val KEEP_DAYS = 15L
    }
}
