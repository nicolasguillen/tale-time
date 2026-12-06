package com.nicolasguillen.taletime.domain

import kotlinx.coroutines.flow.Flow

enum class TextSize(
    val scale: Float,
) {
    SMALL(0.85f),
    MEDIUM(1f),
    LARGE(1.2f),
}

/**
 * The parents area's settings, kept on the device.
 *
 * @property chosenLanguage the language a grown-up picked: at the first launch (feature/welcome), then in the parents
 *   area. Null until then: the app asks before it shows the shelf.
 */
data class Settings(
    val textSize: TextSize = TextSize.MEDIUM,
    val chosenLanguage: Language? = null,
) {
    /** The language the app and its stories speak: the one picked, or [Language.DEFAULT] until then. */
    val language: Language get() = chosenLanguage ?: Language.DEFAULT
}

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun update(transform: (Settings) -> Settings)
}
