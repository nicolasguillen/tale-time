package com.nicolasguillen.taletime.feature.welcome

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.feature.StateViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * @property asksIn the language the question is asked in: the device's when Tale Time speaks it, else English.
 * @property picked the language just picked, shown as picked while the shelf comes in.
 */
data class WelcomeUiState(
    val asksIn: Language = Language.ENGLISH,
    val picked: Language? = null,
)

sealed interface WelcomeEvent {
    /** The app and its stories speak this language from now on. */
    data class Pick(
        val language: Language,
    ) : WelcomeEvent
}

/**
 * The first launch's question, before the shelf: which language the stories are read in. A grown-up picks it, since a
 * child may listen in another language than the device's; the parents area changes it later.
 *
 * @param device the device's languages, most preferred first (platform/deviceLanguages): only for the words it asks in.
 */
class WelcomeViewModel(
    private val settings: SettingsRepository,
    private val library: StoryLibrary,
    device: List<String>,
) : StateViewModel<WelcomeUiState, WelcomeEvent>(WelcomeUiState(asksIn = Language.ofDevice(device))) {
    override fun onEvent(event: WelcomeEvent) {
        when (event) {
            is WelcomeEvent.Pick -> {
                if (currentState.picked != null) return
                setState { copy(picked = event.language) }
                viewModelScope.launch {
                    // The stories on the device already (the intro story inside the app, put there before anyone picked)
                    // are read in it too, when they have it. Then the shelf comes in.
                    val code = event.language.code
                    library.state
                        .first { it.ready }
                        .installed
                        .filter { (_, story) -> code in story.languages && story.reading != code }
                        .forEach { (id, _) -> library.download(id, code) }
                    settings.update { it.copy(chosenLanguage = event.language) }
                }
            }
        }
    }
}
