package dev.eightsix.opencode.core.data.update

import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.ApplicationScope
import dev.eightsix.opencode.core.common.OcResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data class Available(
        val info: UpdateInfo,
    ) : UpdateState

    data class Downloading(
        val info: UpdateInfo,
        val bytes: Long,
        val total: Long,
    ) : UpdateState

    data class Ready(
        val info: UpdateInfo,
        val file: File,
    ) : UpdateState

    data class Failed(
        val error: AppError?,
    ) : UpdateState
}

/** App-wide update state machine shared by the start-up prompt and Settings → About. */
@Singleton
class UpdateManager
    @Inject
    constructor(
        private val repository: UpdateRepository,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
        val state: StateFlow<UpdateState> = _state.asStateFlow()

        val enabled: Boolean get() = repository.channel != UpdateChannel.Disabled

        private var job: Job? = null

        /** [silent] checks (at start-up) stay quiet when there is nothing new or the lookup fails. */
        fun check(silent: Boolean) {
            if (!enabled || job?.isActive == true || _state.value is UpdateState.Available || _state.value is UpdateState.Ready) return
            _state.value = if (silent) UpdateState.Idle else UpdateState.Checking
            job =
                scope.launch {
                    _state.value =
                        when (val r = repository.check()) {
                            is OcResult.Success -> {
                                r.value?.let(UpdateState::Available)
                                    ?: if (silent) UpdateState.Idle else UpdateState.UpToDate
                            }

                            is OcResult.Failure -> {
                                if (silent) UpdateState.Idle else UpdateState.Failed(r.error)
                            }
                        }
                }
        }

        fun download() {
            val info = (_state.value as? UpdateState.Available)?.info ?: return
            job?.cancel()
            _state.value = UpdateState.Downloading(info, 0, info.sizeBytes)
            job =
                scope.launch {
                    try {
                        repository.download(info).collect { s ->
                            _state.value =
                                when (s) {
                                    is DownloadState.Progress -> UpdateState.Downloading(info, s.bytes, s.total)
                                    is DownloadState.Done -> UpdateState.Ready(info, s.file)
                                }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: java.io.IOException) {
                        _state.value = UpdateState.Failed(AppError.Network(e))
                    } catch (e: AppError) {
                        _state.value = UpdateState.Failed(e)
                    }
                }
        }

        fun install() {
            val ready = _state.value as? UpdateState.Ready ?: return
            repository.install(ready.file)
        }

        /** Dismisses the prompt without losing the ability to re-check from Settings. */
        fun dismiss() {
            job?.cancel()
            _state.value = UpdateState.Idle
        }
    }
