package dev.eightsix.opencode.feature.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.eightsix.opencode.core.data.update.UpdateManager
import javax.inject.Inject

@HiltViewModel
class UpdatePromptViewModel
    @Inject
    constructor(
        private val updates: UpdateManager,
    ) : ViewModel() {
        val state = updates.state

        fun checkSilently() = updates.check(silent = true)

        fun download() = updates.download()

        fun install() = updates.install()

        fun dismiss() = updates.dismiss()
    }
