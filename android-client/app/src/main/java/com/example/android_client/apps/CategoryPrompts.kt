package com.example.android_client.apps

/**
 * Words on the pause screen that fit what the app is for. "Reply to someone" makes sense for
 * WhatsApp, not for YouTube, so every category gets its own reasons and fallback swap.
 */
object CategoryPrompts {

    /** Reasons offered for "Why are you opening this app?". The last one is always an honest "not sure". */
    fun intentionReasons(categoryCode: String?): List<String> = when (categoryCode) {
        AppCategories.SOCIAL -> listOf("Check notifications", "Post something", "Just scrolling", "Not sure")
        AppCategories.VIDEO -> listOf("Watch one thing", "Look something up", "Just bored", "Not sure")
        AppCategories.MESSAGING -> listOf("Reply to someone", "Check a group chat", "Just checking", "Not sure")
        AppCategories.WORK -> listOf("Answer something urgent", "Check one thing", "Can't switch off", "Not sure")
        AppCategories.MONEY -> listOf("Check a price", "Make a planned trade", "Worried about it", "Not sure")
        AppCategories.BROWSER -> listOf("Look something up", "Finish a task", "Just browsing", "Not sure")
        AppCategories.GAME -> listOf("One quick round", "Collect a reward", "Just bored", "Not sure")
        AppCategories.NEWS -> listOf("Read one story", "Check the headlines", "Feeling anxious", "Not sure")
        AppCategories.SHOPPING -> listOf("Buy something I need", "Track an order", "Just browsing", "Not sure")
        else -> listOf("Do one specific thing", "Just checking", "Just bored", "Not sure")
    }

    /** Swap offered on the pause screen when the user has no swap history and no goal yet. */
    fun fallbackSwap(categoryCode: String?): Pair<String, Int> = when (categoryCode) {
        AppCategories.SOCIAL, AppCategories.MESSAGING -> "calling someone you like" to 10
        AppCategories.VIDEO -> "a short walk" to 15
        AppCategories.GAME -> "a puzzle on paper" to 10
        AppCategories.NEWS -> "reading 10 pages of a book" to 10
        AppCategories.WORK -> "stretching away from the screen" to 5
        AppCategories.MONEY -> "a glass of water and three slow breaths" to 5
        AppCategories.SHOPPING -> "writing down what you actually need" to 5
        else -> "a short walk" to 15
    }

    /** Category for an app we have no class for yet, from its Android ID such as ANDROID:com.whatsapp. */
    fun fallbackCategory(appId: String): String =
        defaultClassOf(appId.substringAfter(':'), -1).categoryCode
}
