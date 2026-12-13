package com.example.android_client.sync

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.apps.AppPlatform
import com.example.android_client.apps.RoomAppRepository
import com.example.android_client.apps.TrackedApp
import com.example.android_client.core.database.ClemenTimeDatabase
import com.example.android_client.patterns.RoomPatternEventRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PatternEventInboxHandlerTest {
    @Test
    fun markedBrowserDemoEventReachesRoom() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, ClemenTimeDatabase::class.java).build()
        try {
            val id = UUID.randomUUID().toString()
            val payload = """{"version":1,"type":"PATTERN_EVENT","id":"$id","app":{"site":"instagram.com","riskLevel":"HIGH","categoryCode":"SOCIAL"},"patternCode":"LONG_BROWSE","occurredAt":"2026-12-13T10:00:00Z","severity":1,"ruleVersion":"chrome-demo-1","evidence":{"activeMinutes":15}}"""
            database.relayInbox().insert(RelayInbox(UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                1L, payload, Instant.now()))
            PatternEventInboxHandler(database.relayInbox(), RoomAppRepository(database.apps()),
                RoomPatternEventRepository(database.patternEvents())).applyAvailable()

            val saved = database.patternEvents().find(id)
            assertNotNull(saved)
            assertEquals("chrome-demo-1", saved?.ruleVersion)
            assertEquals(TrackedApp(AppPlatform.CHROME_EXTENSION, "instagram.com", "instagram.com").id, saved?.appId)
            assertEquals(emptyList<RelayInbox>(), database.relayInbox().pending(0, 10))
        } finally {
            database.close()
        }
    }
}
