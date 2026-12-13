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
    const val SHOPPING = "SHOPPING"
    const val OTHER = "OTHER"
}

data class DefaultClass(val riskLevel: RiskLevel, val categoryCode: String)

private val SAFE_DEFAULT = DefaultClass(RiskLevel.SAFE, AppCategories.OTHER)

/**
 * Our first guess for an app. The user can always change it.
 *
 * Endless feeds and dating apps are high risk. Defaults for the most-downloaded Play apps come from
 * docs/play-top-apps-audit.json. Messaging, work, money and browsers are medium: often useful, sometimes a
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

    // Generated from docs/play-top-apps-audit.json. Apps there marked OTHER fall through to SAFE.
    add(RiskLevel.HIGH, AppCategories.VIDEO,
        "com.google.android.youtube", "tv.twitch.android.app", "com.google.android.youtube.tv")
    add(RiskLevel.HIGH, AppCategories.SOCIAL,
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.instagram.android",
        "com.instagram.barcelona", "com.facebook.katana", "com.facebook.lite", "com.twitter.android",
        "com.snapchat.android", "com.reddit.frontpage", "com.pinterest", "com.tumblr", "com.bereal.ft",
        "com.tinder", "com.bumble.app")
    add(RiskLevel.MEDIUM, AppCategories.VIDEO,
        "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus",
        "com.wbd.stream", "com.hulu.plus", "com.vimeo.android.videoapp")
    add(RiskLevel.MEDIUM, AppCategories.MESSAGING,
        "com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "com.facebook.mlite",
        "org.telegram.messenger", "com.discord", "org.thoughtcrime.securesms",
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.viber.voip",
        "jp.naver.line.android", "com.tencent.mm", "com.skype.raider")
    add(RiskLevel.WORK, AppCategories.WORK,
        "com.google.android.gm", "com.microsoft.office.outlook", "com.microsoft.teams", "com.Slack",
        "com.google.android.apps.dynamite", "us.zoom.videomeetings", "com.google.android.apps.meetings",
        "com.linkedin.android", "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
        "com.google.android.apps.docs.editors.sheets", "com.microsoft.office.officehubrow", "notion.id",
        "com.trello", "com.atlassian.android.jira.core")
    add(RiskLevel.MONEY, AppCategories.MONEY,
        "com.robinhood.android", "com.coinbase.android", "com.binance.dev", "com.etoro.openbook",
        "com.avuscapital.trading212", "co.mona.android", "com.revolut.revolut")
    add(RiskLevel.MEDIUM, AppCategories.BROWSER,
        "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser", "com.opera.browser",
        "com.brave.browser", "com.microsoft.emmx", "com.duckduckgo.mobile.android",
        "com.google.android.googlequicksearchbox")
    add(RiskLevel.MEDIUM, AppCategories.GAME,
        "com.roblox.client", "com.king.candycrushsaga", "com.kiloo.subwaysurf", "com.supercell.clashofclans",
        "com.supercell.clashroyale", "com.supercell.brawlstars", "com.mojang.minecraftpe",
        "com.dts.freefireth", "com.tencent.ig", "com.activision.callofduty.shooter",
        "com.innersloth.spacemafia", "com.miHoYo.GenshinImpact", "com.outfit7.mytalkingtomfree",
        "com.imangi.templerun2", "com.moonactive.coinmaster", "com.playrix.township", "com.chess")
    add(RiskLevel.MEDIUM, AppCategories.NEWS,
        "com.google.android.apps.magazines", "flipboard.app", "bbc.mobile.news.ww",
        "com.cnn.mobile.android.phone", "com.nytimes.android", "com.microsoft.amp.apps.bingnews")
    add(RiskLevel.MEDIUM, AppCategories.SHOPPING,
        "com.amazon.mShop.android.shopping", "com.einnovation.temu", "com.zzkko", "com.alibaba.aliexpresshd",
        "com.ebay.mobile", "fr.vinted")
}
