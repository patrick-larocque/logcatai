package com.patrick.logcatai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.patrick.logcatai.ui.navigation.Route
import com.patrick.logcatai.ui.screens.LogStreamScreen
import com.patrick.logcatai.ui.screens.PermissionGuidanceScreen
import com.patrick.logcatai.ui.theme.LogcatAiTheme
import com.patrick.logcatai.ui.viewmodel.PermissionViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LogcatAiTheme {
                val backStack = rememberNavBackStack(Route.PermissionGuidance)
                
                NavDisplay(
                    backStack = backStack,
                    onBack = { 
                        if (backStack.size > 1) {
                            backStack.removeAt(backStack.size - 1) 
                        }
                    },
                    entryDecorators = listOf(rememberViewModelStoreNavEntryDecorator()),
                    entryProvider = entryProvider {
                        entry<Route.PermissionGuidance> {
                            val viewModel: PermissionViewModel = viewModel()
                            PermissionGuidanceScreen(viewModel = viewModel) {
                                backStack.add(Route.LogStream)
                            }
                        }
                        entry<Route.LogStream> {
                            LogStreamScreen()
                        }
                    }
                )
            }
        }
    }
}
