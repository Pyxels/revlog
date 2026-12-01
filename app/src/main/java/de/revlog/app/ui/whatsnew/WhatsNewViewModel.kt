package de.revlog.app.ui.whatsnew

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.revlog.app.AppContainer
import de.revlog.app.whatsnew.Release
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The notes not seen yet, for the overview's card; OK puts them away for good. */
class WhatsNewViewModel(
    private val container: AppContainer,
) : ViewModel() {
    val unseen: StateFlow<List<Release>> =
        container.whatsNew.unseen.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun ok() {
        viewModelScope.launch { container.whatsNew.markSeen() }
    }
}

/** Settings, About: the app's version and every version's notes. */
class AboutViewModel(
    container: AppContainer,
) : ViewModel() {
    val appVersion: String = container.appVersion

    /** Newest first; null until read. */
    var releases by mutableStateOf<List<Release>?>(null)
        private set

    init {
        viewModelScope.launch { releases = container.whatsNew.past() }
    }
}
