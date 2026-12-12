package dev.eightsix.opencode.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.data.update.UpdateManager
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.model.AppPrefs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val store: AppPrefsStore,
        private val updates: UpdateManager,
    ) : ViewModel() {
        val updateState = updates.state
        val updatesEnabled = updates.enabled

        fun checkForUpdates() = updates.check(silent = false)

        val prefs: StateFlow<AppPrefs> = store.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPrefs())

        fun update(transform: (AppPrefs) -> AppPrefs) {
            viewModelScope.launch { store.update(transform) }
        }
    }
