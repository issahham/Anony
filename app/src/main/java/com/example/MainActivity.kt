package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MarketViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CustomerScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val viewModel: MarketViewModel = viewModel()
                    val currentUser by viewModel.currentUser.collectAsState()

                    // Crossfade provides high-fidelity, fluid transitions under 300ms
                    Crossfade(
                        targetState = currentUser,
                        animationSpec = tween(durationMillis = 300),
                        label = "root_navigation_fade"
                    ) { user ->
                        when {
                            user == null -> {
                                LoginScreen(viewModel = viewModel)
                            }
                            user.role == "ADMIN" || user.role == "VENDOR" -> {
                                AdminScreen(viewModel = viewModel)
                            }
                            else -> {
                                CustomerScreen(viewModel = viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}
