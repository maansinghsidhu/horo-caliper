package com.northfield.horocaliper

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import com.northfield.horocaliper.ui.HoroCaliperRoot
import com.northfield.horocaliper.ui.state.HoroViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: HoroViewModel by viewModels {
        HoroViewModel.Factory(application as HoroCaliperApp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleShortcutAction(intent?.action)

        setContent {
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeLifecycle()
            }
            HoroCaliperRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleShortcutAction(intent.action)
    }
}
