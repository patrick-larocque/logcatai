package com.patrick.logcatai.ui.viewmodel

import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PermissionViewModel(application: Application) : AndroidViewModel(application) {

    private val _hasReadLogsPermission = MutableStateFlow(value = false)
    val hasReadLogsPermission: StateFlow<Boolean> = _hasReadLogsPermission.asStateFlow()

    init {
        checkPermission()
    }

    fun checkPermission() {
        val context = getApplication<Application>().applicationContext
        val permission = android.Manifest.permission.READ_LOGS
        val res = context.checkCallingOrSelfPermission(permission)
        _hasReadLogsPermission.value = (res == PackageManager.PERMISSION_GRANTED)
    }

    fun getAdbCommand(): String {
        return "adb shell pm grant ${getApplication<Application>().packageName} android.permission.READ_LOGS"
    }
}
