package com.example.android_client.friction

/** Rotate one short cognitive task per opening so the gate cannot become a single memorized tap. */
enum class ChallengeKind {
    QUOTE,
    OPPOSITE_ARROW,
    COLOR_WORD,
    SMALL_MATHS,
    PATTERN_MEMORY,
    SHORT_QUESTIONNAIRE;

    companion object {
        fun at(index: Int) = entries[Math.floorMod(index, entries.size)]
    }
}
