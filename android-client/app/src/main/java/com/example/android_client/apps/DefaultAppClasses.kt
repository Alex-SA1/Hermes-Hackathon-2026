package com.example.android_client.apps

import android.content.pm.ApplicationInfo

/** Category codes the detection rules look for. Others are only labels. */
object AppCategories {
    const val SOCIAL = "SOCIAL"
    const val VIDEO = "VIDEO"
    const val GAME = "GAME"
    const val NEWS = "NEWS"
    const val BROWSER = "BROWSER"
    const val MESSAGING = "MESSAGING"
    const val WORK = "WORK"
    const val MONEY = "MONEY"
    const val OTHER = "OTHER"
}

data class DefaultClass(val riskLevel: RiskLevel, val categoryCode: String)

private val SAFE_DEFAULT = DefaultClass(RiskLevel.SAFE, AppCategories.OTHER)

/**
 * Our first guess for an app. The user can always change it.
 *
 * Endless feeds are high risk. Messaging, work, money and browsers are medium: often useful, sometimes a
 * habit. Everything we don't know is safe, so we never nag about an app without a reason. Banking,
 * maps, clocks, calls, music and meditation are safe for the same reason.
 */
fun defaultClassOf(packageName: String, systemCategory: Int): DefaultClass =
    knownApps[packageName] ?: when (systemCategory) {
        ApplicationInfo.CATEGORY_SOCIAL -> DefaultClass(RiskLevel.MEDIUM, AppCategories.SOCIAL)
        ApplicationInfo.CATEGORY_VIDEO -> DefaultClass(RiskLevel.MEDIUM, AppCategories.VIDEO)
        ApplicationInfo.CATEGORY_GAME -> DefaultClass(RiskLevel.MEDIUM, AppCategories.GAME)
        ApplicationInfo.CATEGORY_NEWS -> DefaultClass(RiskLevel.MEDIUM, AppCategories.NEWS)
        else -> SAFE_DEFAULT
    }

private val knownApps: Map<String, DefaultClass> = buildMap {
    fun add(riskLevel: RiskLevel, categoryCode: String, vararg packages: String) =
        packages.forEach { put(it, DefaultClass(riskLevel, categoryCode)) }

    add(RiskLevel.HIGH, AppCategories.SOCIAL,
        "com.instagram.android", "com.instagram.barcelona", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.facebook.katana", "com.facebook.lite", "com.twitter.android", "com.snapchat.android",
        "com.reddit.frontpage", "com.pinterest", "com.tumblr")
    add(RiskLevel.HIGH, AppCategories.VIDEO, "com.google.android.youtube", "tv.twitch.android.app")
    add(RiskLevel.MEDIUM, AppCategories.VIDEO, "com.netflix.mediaclient")
    add(RiskLevel.MEDIUM, AppCategories.MESSAGING,
        "com.whatsapp", "com.facebook.orca", "org.telegram.messenger", "com.discord",
        "org.thoughtcrime.securesms", "com.google.android.apps.messaging")
    add(RiskLevel.MEDIUM, AppCategories.WORK,
        "com.google.android.gm", "com.microsoft.office.outlook", "com.microsoft.teams", "com.Slack",
        "com.google.android.apps.dynamite", "us.zoom.videomeetings", "com.linkedin.android")
    add(RiskLevel.MEDIUM, AppCategories.MONEY,
        "com.robinhood.android", "com.coinbase.android", "com.binance.dev", "com.etoro.openbook",
        "com.avuscapital.trading212", "co.mona.android")
    add(RiskLevel.MEDIUM, AppCategories.BROWSER,
        "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser")
}
