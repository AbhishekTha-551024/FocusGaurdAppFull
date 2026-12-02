package com.focusguard.app.feature.mindful.ui

sealed interface MindfulDurationTarget {
    data object Breath : MindfulDurationTarget
}
