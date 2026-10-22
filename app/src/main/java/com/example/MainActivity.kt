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

        handleIncomingIntent(intent)

        setContent {
            CampusFlowTheme {
                CampusFlowApp(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val route = intent?.getStringExtra("navigate_to")
        if (!route.isNullOrBlank()) {
            viewModel.setTargetNavigationRoute(route)
            return
        }

        val data = intent?.data
        if (data != null) {
            val scheme = data.scheme
            val host = data.host
            val path = data.path ?: ""
            // Deep link format: https://campusflow.app/join/group/:inviteToken
            if (path.startsWith("/join/group/")) {
                val token = path.removePrefix("/join/group/").trim()
                if (token.isNotEmpty()) {
                    viewModel.setPendingInviteToken(token)
                    viewModel.setTargetNavigationRoute("join/group/$token")
                }
            } else if (scheme == "campusflow" && host == "join" && path.startsWith("/group/")) {
                // Custom scheme format: campusflow://join/group/:inviteToken
                val token = path.removePrefix("/group/").trim()
                if (token.isNotEmpty()) {
                    viewModel.setPendingInviteToken(token)
                    viewModel.setTargetNavigationRoute("join/group/$token")
                }
            }
        }
    }
}
