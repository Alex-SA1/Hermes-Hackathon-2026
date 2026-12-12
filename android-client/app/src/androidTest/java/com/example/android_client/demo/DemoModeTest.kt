package com.example.android_client.demo

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.core.AppContainer
import com.example.android_client.core.AccountData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DemoModeTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = AppContainer(context)
    private val userId = UUID.randomUUID().toString()

    @After
    fun cleanUp() {
        container.demoMode.turnOff()
        context.deleteDatabase("clementine-$userId.db")
    }

    private suspend fun AccountData.events() =
        patternEvents.observeBetween(Instant.EPOCH, Instant.now().plusSeconds(60)).first()

    @Test
    fun sampleDataIsShownWithoutTouchingRealData() = runBlocking {
        container.demoMode.turnOn()
        val seeded = container.visibleData(userId).first().events().size
        assertTrue(seeded > 0)

        container.demoMode.trigger(DemoTrigger.LOOP)
        assertEquals(seeded + 1, container.visibleData(userId).first().events().size)
        assertTrue(container.accountData(userId).events().isEmpty())

        container.demoMode.turnOff()
        assertTrue(container.visibleData(userId).first().events().isEmpty())
    }

    @Test
    fun turningItOnAgainStartsOver() = runBlocking {
        container.demoMode.turnOn()
        val seeded = container.demoMode.data.events().size
        container.demoMode.trigger(DemoTrigger.LATE_NIGHT)
        container.demoMode.turnOn()
        assertEquals(seeded, container.demoMode.data.events().size)
    }
}
