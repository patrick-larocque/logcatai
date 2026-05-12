package com.patrick.logcatai.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object PermissionGuidance : Route

    @Serializable
    data object LogStream : Route
}
