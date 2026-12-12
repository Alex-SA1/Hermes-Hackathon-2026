package com.example.android_client.apps

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant

class AppClassesTest {

    @Test
    fun `syncs installed phone apps when demo mode is off and preserves user overrides`() = runBlocking {
        val realRepo = FakeAppRepository()
        val demoRepo = FakeAppRepository()
        val instagram = TrackedApp(AppPlatform.ANDROID, "com.instagram.android", "Instagram")
        val maps = TrackedApp(AppPlatform.ANDROID, "com.google.android.apps.maps", "Maps")

        // User previously marked Maps as compulsive.
        realRepo.save(maps)
        realRepo.setUserClass(maps.id, RiskLevel.HIGH, AppCategories.OTHER)

        val catalog = DeviceAppCatalog {
            listOf(
                DeviceApp(instagram, DefaultClass(RiskLevel.HIGH, AppCategories.SOCIAL)),
                DeviceApp(maps, DefaultClass(RiskLevel.SAFE, AppCategories.OTHER)),
            )
        }

        val loaded = observeClassifiedApps(
            repositoryForMode = { demo -> if (demo) demoRepo else realRepo },
            demoEnabled = flowOf(false),
            deviceApps = catalog,
            ioDispatcher = Dispatchers.Unconfined,
        ).first()

        assertEquals(2, loaded.size)
        assertEquals(RiskLevel.HIGH, loaded.first { it.app.id == instagram.id }.appClass?.riskLevel)
        assertEquals(ClassificationSource.DEFAULT, loaded.first { it.app.id == instagram.id }.appClass?.source)
        assertEquals(RiskLevel.HIGH, loaded.first { it.app.id == maps.id }.appClass?.riskLevel)
        assertEquals(ClassificationSource.USER, loaded.first { it.app.id == maps.id }.appClass?.source)
    }

    @Test
    fun `does not sync phone apps while demo mode is enabled`() = runBlocking {
        val realRepo = FakeAppRepository()
        val demoRepo = FakeAppRepository()
        val sampleApp = TrackedApp(AppPlatform.ANDROID, "com.example.sample", "Sample")
        demoRepo.save(sampleApp)
        demoRepo.setDefaultClass(sampleApp.id, RiskLevel.MEDIUM, AppCategories.WORK)

        var catalogQueried = false
        val catalog = DeviceAppCatalog {
            catalogQueried = true
            emptyList()
        }

        val loaded = observeClassifiedApps(
            repositoryForMode = { demo -> if (demo) demoRepo else realRepo },
            demoEnabled = flowOf(true),
            deviceApps = catalog,
            ioDispatcher = Dispatchers.Unconfined,
        ).first()

        assertFalse(catalogQueried)
        assertEquals(listOf(sampleApp.id), loaded.map { it.app.id })
    }

    @Test
    fun `updating risk saves user choice and keeps existing category`() = runBlocking {
        val repo = FakeAppRepository()
        val gmail = TrackedApp(AppPlatform.ANDROID, "com.google.android.gm", "Gmail")
        repo.save(gmail)
        repo.setDefaultClass(gmail.id, RiskLevel.MEDIUM, AppCategories.WORK)

        val initial = repo.observeAll().first().single()
        updateAppRisk(repo, initial, RiskLevel.SAFE)

        val updated = repo.observeAll().first().single()
        assertEquals(RiskLevel.SAFE, updated.appClass?.riskLevel)
        assertEquals(AppCategories.WORK, updated.appClass?.categoryCode)
        assertEquals(ClassificationSource.USER, updated.appClass?.source)
    }

    @Test
    fun `groups apps by category in fixed order with higher risk first`() {
        val teams = ClassifiedApp(
            TrackedApp(AppPlatform.ANDROID, "com.microsoft.teams", "Microsoft Teams"),
            AppClass("ANDROID:com.microsoft.teams", RiskLevel.MEDIUM, AppCategories.WORK, ClassificationSource.DEFAULT, Instant.EPOCH),
        )
        val instagram = ClassifiedApp(
            TrackedApp(AppPlatform.ANDROID, "com.instagram.android", "Instagram"),
            AppClass("ANDROID:com.instagram.android", RiskLevel.HIGH, AppCategories.SOCIAL, ClassificationSource.DEFAULT, Instant.EPOCH),
        )
        val pinterest = ClassifiedApp(
            TrackedApp(AppPlatform.ANDROID, "com.pinterest", "Pinterest"),
            AppClass("ANDROID:com.pinterest", RiskLevel.SAFE, AppCategories.SOCIAL, ClassificationSource.USER, Instant.EPOCH),
        )
        val calculator = ClassifiedApp(
            TrackedApp(AppPlatform.ANDROID, "com.google.android.calculator", "Calculator"),
            null,
        )

        val groups = groupAppsByCategory(listOf(calculator, teams, pinterest, instagram))

        assertEquals(listOf("Social media", "Work", "Other"), groups.map { it.title })
        assertEquals(listOf("Instagram", "Pinterest"), groups[0].apps.map { it.app.displayName })
        assertEquals(listOf("Microsoft Teams"), groups[1].apps.map { it.app.displayName })
        assertEquals(listOf("Calculator"), groups[2].apps.map { it.app.displayName })
    }

    @Test
    fun `models Money and Work as first-class RiskLevel values`() {
        assertEquals(
            listOf(RiskLevel.HIGH, RiskLevel.MONEY, RiskLevel.MEDIUM, RiskLevel.WORK, RiskLevel.SAFE),
            RiskLevel.entries,
        )
        assertEquals(listOf("High", "Money", "Medium", "Work", "Safe"), RiskLevel.entries.map { it.label })
        assertEquals(RiskLevel.MONEY, defaultClassOf("com.binance.dev", -1).riskLevel)
        assertEquals(RiskLevel.WORK, defaultClassOf("com.Slack", -1).riskLevel)
    }

    private class FakeAppRepository : AppRepository {
        private val apps = linkedMapOf<String, TrackedApp>()
        private val classes = linkedMapOf<String, AppClass>()
        private val state = MutableStateFlow<List<ClassifiedApp>>(emptyList())

        override fun observeAll(): Flow<List<ClassifiedApp>> = state

        override suspend fun findClass(appId: String): AppClass? = classes[appId]

        override suspend fun save(app: TrackedApp) {
            apps[app.id] = app
            publish()
        }

        override suspend fun setDefaultClass(appId: String, riskLevel: RiskLevel, categoryCode: String) {
            if (classes[appId]?.source != ClassificationSource.USER) {
                classes[appId] = AppClass(appId, riskLevel, categoryCode, ClassificationSource.DEFAULT, Instant.EPOCH)
                publish()
            }
        }

        override suspend fun setUserClass(appId: String, riskLevel: RiskLevel, categoryCode: String) {
            classes[appId] = AppClass(appId, riskLevel, categoryCode, ClassificationSource.USER, Instant.EPOCH)
            publish()
        }

        override suspend fun syncInstalled(apps: List<DeviceApp>) {
            for (deviceApp in apps) {
                this.apps[deviceApp.app.id] = deviceApp.app
                if (classes[deviceApp.app.id]?.source != ClassificationSource.USER) {
                    classes[deviceApp.app.id] = AppClass(
                        appId = deviceApp.app.id,
                        riskLevel = deviceApp.defaultClass.riskLevel,
                        categoryCode = deviceApp.defaultClass.categoryCode,
                        source = ClassificationSource.DEFAULT,
                        updatedAt = Instant.EPOCH,
                    )
                }
            }
            publish()
        }

        private fun publish() {
            state.value = apps.values
                .sortedBy { it.displayName.lowercase() }
                .map { ClassifiedApp(it, classes[it.id]) }
        }
    }
}
