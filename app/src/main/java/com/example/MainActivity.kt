package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.WorkbenchScreen
import com.example.ui.theme.DroidDockTheme
import com.example.ui.viewmodel.WorkbenchViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: WorkbenchViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingApkIntent(intent)

        setContent {
            val isDark by viewModel.isDarkWorkbench.collectAsStateWithLifecycle()
            DroidDockTheme(darkTheme = isDark) {
                WorkbenchScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingApkIntent(intent)
    }

    private fun handleIncomingApkIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importDroppedUri(uri)
            }
        }
    }
}
