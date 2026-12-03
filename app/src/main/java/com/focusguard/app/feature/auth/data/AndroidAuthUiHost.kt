package com.focusguard.app.feature.auth.data

import android.content.Context
import com.focusguard.app.feature.auth.domain.repository.AuthUiHost

/**
 * Android [Context] wrapper implementing [AuthUiHost] so the domain contract stays pure Kotlin.
 */
class AndroidAuthUiHost(val context: Context) : AuthUiHost
