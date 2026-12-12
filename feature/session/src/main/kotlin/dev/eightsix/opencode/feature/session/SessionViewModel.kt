package dev.eightsix.opencode.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.session.SessionController
import dev.eightsix.opencode.core.data.session.TranscriptState
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.model.AppPrefs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = SessionViewModel.Factory::class)
class SessionViewModel
    @AssistedInject
    constructor(
        @Assisted("server") private val serverId: String,
        @Assisted("session") private val sessionId: String,
        private val manager: ConnectionManager,
        private val prefsStore: AppPrefsStore,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("server") serverId: String,
                @Assisted("session") sessionId: String,
            ): SessionViewModel
        }

        private val controller = MutableStateFlow<SessionController?>(null)
        val actionError = MutableStateFlow<AppError?>(null)

        init {
            viewModelScope.launch {
                val conn = manager.connection(serverId) ?: return@launch
                conn.start()
                controller.value = SessionController(conn, sessionId, viewModelScope).also { it.start() }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<TranscriptState> =
            controller
                .flatMapLatest { it?.state ?: flowOf(TranscriptState()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranscriptState())

        fun send(text: String) {
            val c = controller.value ?: return
            viewModelScope.launch {
                val prefs: AppPrefs = prefsStore.prefs.first()
                report(c.send(text.trim(), prefs.busyDelivery.wire))
            }
        }

        fun stop() {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.interrupt()) }
        }

        fun reply(
            requestId: String,
            decision: String,
        ) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.replyPermission(requestId, decision)) }
        }

        fun cancelQueued(inboxId: String) {
            val c = controller.value ?: return
            viewModelScope.launch { report(c.cancelInbox(inboxId)) }
        }

        fun loadOlder() {
            val c = controller.value ?: return
            viewModelScope.launch { c.loadOlder() }
        }

        fun retry() {
            val c = controller.value ?: return
            viewModelScope.launch { c.load() }
        }

        private fun report(result: OcResult<Unit>) {
            actionError.value = (result as? OcResult.Failure)?.error
        }

        override fun onCleared() {
            controller.value?.stop()
        }
    }
