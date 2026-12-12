package com.example.android_client.apps

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.Instant

enum class AppPlatform { ANDROID, CHROME_EXTENSION }
enum class RiskLevel { HIGH, MONEY, MEDIUM, WORK, SAFE }
enum class ClassificationSource { DEFAULT, USER }

/**
 * An Android app or a website the user spends time in.
 *
 * The ID is built from the platform and the package or site name, so the phone and the Chrome
 * extension give the same app the same ID without asking each other.
 */
@Entity(tableName = "apps")
data class TrackedApp(
    @PrimaryKey val id: String,
    val platform: AppPlatform,
    val externalAppId: String,
    val displayName: String,
) {
    constructor(platform: AppPlatform, externalAppId: String, displayName: String) :
        this("${platform.name}:$externalAppId", platform, externalAppId, displayName)
}

/** How risky an app is for this user, and whether that came from us or from them. */
@Entity(
    tableName = "app_classes",
    foreignKeys = [ForeignKey(
        entity = TrackedApp::class, parentColumns = ["id"], childColumns = ["appId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class AppClass(
    @PrimaryKey val appId: String,
    val riskLevel: RiskLevel,
    /** Open-ended label such as WORK or MONEY. */
    val categoryCode: String,
    val source: ClassificationSource,
    val updatedAt: Instant,
)

/** An app with its class, or null when nobody has classified it yet. */
data class ClassifiedApp(
    @Embedded val app: TrackedApp,
    @Relation(parentColumn = "id", entityColumn = "appId") val appClass: AppClass?,
)
