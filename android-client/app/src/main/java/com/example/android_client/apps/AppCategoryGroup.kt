package com.example.android_client.apps

/** A titled section in Apps to watch. */
data class AppCategoryGroup(
    val code: String,
    val title: String,
    val apps: List<ClassifiedApp>,
)

private val CATEGORY_ORDER = listOf(
    AppCategories.SOCIAL to "Social media",
    AppCategories.VIDEO to "Video",
    AppCategories.MESSAGING to "Messaging",
    AppCategories.WORK to "Work",
    AppCategories.MONEY to "Money",
    AppCategories.BROWSER to "Browsers",
    AppCategories.GAME to "Games",
    AppCategories.NEWS to "News",
    AppCategories.SHOPPING to "Shopping",
    AppCategories.OTHER to "Other",
)

private val CATEGORY_TITLES = CATEGORY_ORDER.toMap()
private val CATEGORY_RANK = CATEGORY_ORDER.mapIndexed { index, (code, _) -> code to index }.toMap()

internal fun categoryTitle(code: String?): String =
    CATEGORY_TITLES[code] ?: CATEGORY_TITLES.getValue(AppCategories.OTHER)

/** Groups apps by category in a fixed order, with higher-risk apps first inside each category. */
internal fun groupAppsByCategory(apps: List<ClassifiedApp>): List<AppCategoryGroup> {
    if (apps.isEmpty()) return emptyList()
    return apps
        .groupBy { app ->
            val code = app.appClass?.categoryCode
            if (code in CATEGORY_TITLES) code!! else AppCategories.OTHER
        }
        .entries
        .sortedBy { (code, _) -> CATEGORY_RANK[code] ?: Int.MAX_VALUE }
        .map { (code, group) ->
            AppCategoryGroup(
                code = code,
                title = categoryTitle(code),
                apps = group.sortedWith(
                    compareBy<ClassifiedApp> { it.appClass?.riskLevel ?: RiskLevel.SAFE }
                        .thenBy { it.app.displayName.lowercase() }
                ),
            )
        }
}
