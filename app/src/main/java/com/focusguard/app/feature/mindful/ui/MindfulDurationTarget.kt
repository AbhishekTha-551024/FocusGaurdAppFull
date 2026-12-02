package com.focusguard.app.feature.mindful.ui

sealed interface MindfulDurationTarget {
    data object Breath : MindfulDurationTarget
    data class Allowance(val packageName: String, val appName: String) : MindfulDurationTarget
}
