package com.example.android_client.core

import com.example.android_client.apps.AppRepository
import com.example.android_client.apps.RoomAppRepository
import com.example.android_client.core.database.ClementineDatabase
import com.example.android_client.dashboard.ProgressActionRepository
import com.example.android_client.dashboard.RoomProgressActionRepository
import com.example.android_client.dashboard.TimedSwapHistory
import com.example.android_client.demo.AccountDemoSeeder
import com.example.android_client.detection.AppSessionRepository
import com.example.android_client.detection.RoomAppSessionRepository
import com.example.android_client.patterns.PatternEventRepository
import com.example.android_client.patterns.RoomPatternEventRepository
import com.example.android_client.reflection.CheckInRepository
import com.example.android_client.reflection.JournalRepository
import com.example.android_client.reflection.RoomCheckInRepository
import com.example.android_client.reflection.RoomJournalRepository
import com.example.android_client.settings.RoomSettingsRepository
import com.example.android_client.settings.SettingsRepository
import com.example.android_client.swaps.SwapCompletions

/** Everything stored for one signed-in account. */
class AccountData(database: ClementineDatabase) {
    val demoSeed = AccountDemoSeeder(database)
    val relayInbox = database.relayInbox()
    val apps: AppRepository = RoomAppRepository(database.apps())
    val patternEvents: PatternEventRepository = RoomPatternEventRepository(database.patternEvents())
    val checkIns: CheckInRepository = RoomCheckInRepository(database.checkIns())
    val journal: JournalRepository = RoomJournalRepository(database.journal())
    val settings: SettingsRepository = RoomSettingsRepository(database.settings())
    val progressActions: ProgressActionRepository = RoomProgressActionRepository(database.progressActions())
    val timedSwapHistory = TimedSwapHistory(progressActions)
    val appSessions: AppSessionRepository = RoomAppSessionRepository(database.appSessions())
    val swapCompletions = SwapCompletions(database.swapCompletions())
}
