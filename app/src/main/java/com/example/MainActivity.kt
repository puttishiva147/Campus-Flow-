package com.example

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.ui.CampusFlowApp
import com.example.ui.theme.CampusFlowTheme
import com.example.ui.viewmodel.CampusFlowViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CampusFlowViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val route = intent?.getStringExtra("navigate_to")
        if (!route.isNullOrBlank()) {
            viewModel.setTargetNavigationRoute(route)
        }

        setContent {
            CampusFlowTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    CampusFlowApp(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra("navigate_to")
        if (!route.isNullOrBlank()) {
            viewModel.setTargetNavigationRoute(route)
        }
    }
}
