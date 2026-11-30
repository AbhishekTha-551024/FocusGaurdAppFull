package com.focusguard.app.feature.settings.ui

import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.lifecycle.SavedStateHandle
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChangeType
import kotlinx.coroutines.flow.MutableStateFlow

internal class SavedTypingChallengeRequest(private val savedState: SavedStateHandle) {
    val flow = MutableStateFlow(savedState.get<Bundle>(KEY)?.let(::decode))

    var value: ActiveChallengeState?
        get() = flow.value
        set(request) {
            savedState[KEY] = request?.let {
                bundleOf(
                    "type" to it.changeType.name,
                    "id" to it.targetId,
                    "name" to it.targetName,
                    "payload" to it.targetPayload,
                    "description" to it.description
                )
            }
            flow.value = request
        }

    private fun decode(bundle: Bundle): ActiveChallengeState? {
        val type = ChangeType.entries.firstOrNull { it.name == bundle.getString("type") } ?: return null
        return ActiveChallengeState(
            changeType = type,
            targetId = bundle.getString("id") ?: return null,
            targetName = bundle.getString("name") ?: return null,
            targetPayload = bundle.getString("payload"),
            description = bundle.getString("description") ?: return null
        )
    }

    private companion object {
        const val KEY = "settings_challenge_request"
    }
}
