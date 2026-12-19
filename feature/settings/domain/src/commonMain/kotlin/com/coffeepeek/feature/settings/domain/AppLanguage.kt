package com.coffeepeek.feature.settings.domain

/** Supported application languages; the tags are also the persisted values. */
enum class AppLanguage(val languageTag: String) {
    ENGLISH("en"),
    RUSSIAN("ru"),
    BELARUSIAN("be");

    companion object {
        /** Resolves the first supported language from OS preferred language tags, falling back to English. */
        fun fromPreferredTags(tags: Iterable<String>): AppLanguage {
            for (raw in tags) {
                val primary = raw.trim().lowercase().replace('_', '-').substringBefore('-')
                val matched = entries.firstOrNull { it.languageTag == primary }
                if (matched != null) return matched
            }
            return ENGLISH
        }
    }
}
