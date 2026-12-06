package com.nicolasguillen.taletime.domain

/**
 * The languages Tale Time speaks: its own words (`i18n/`) and the stories' texts. A grown-up picks one at the first
 * launch (feature/welcome) and can change it in the parents area. A story that isn't in the chosen language yet shows
 * in its first language ([com.nicolasguillen.taletime.story.Story.languageFor]).
 *
 * @property code the language code the stories use (docs/story-format.md). Spanish is Latin American Spanish, English
 *   American English, German as Germany writes it.
 * @property nativeName how the language calls itself: the language pickers show each one in its own words.
 * @property flag the flag the pickers and a book's cover show for it, as an emoji: the United States for English,
 *   Mexico for Latin American Spanish, Germany for German.
 */
enum class Language(
    val code: String,
    val nativeName: String,
    val flag: String,
) {
    ENGLISH("en", "English", "🇺🇸"),
    SPANISH("es", "Español", "🇲🇽"),
    GERMAN("de", "Deutsch", "🇩🇪"),
    ;

    companion object {
        /**
         * The language until a grown-up picks one at the first launch: only what the app falls back on before then
         * (the intro story's first language, RevenueCat's first words), since the stories are published in Spanish first.
         */
        val DEFAULT = SPANISH

        /**
         * The language for a code like "es", "es-MX", "es_419" or "de-CH", or null if Tale Time doesn't speak it. Only
         * the language counts, never the region: a Swiss or Austrian device reads German.
         */
        fun of(code: String?): Language? {
            val base = code?.substringBefore('-')?.substringBefore('_')?.lowercase() ?: return null
            return entries.firstOrNull { it.code == base }
        }

        /**
         * The first of the device's languages ([device], most preferred first) that Tale Time speaks, or English: the
         * words the first launch asks in, before a grown-up has picked a language.
         */
        fun ofDevice(device: List<String>): Language = device.firstNotNullOfOrNull(::of) ?: ENGLISH
    }
}
