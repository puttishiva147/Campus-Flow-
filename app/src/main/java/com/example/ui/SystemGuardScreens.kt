package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun SuspensionScreen(onLogout: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(AppleBackground).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AppleSurface),
            modifier = Modifier.fillMaxWidth().border(1.dp, ColorError, RoundedCornerShape(16.dp)).padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Gavel, contentDescription = "Suspended", tint = ColorError, modifier = Modifier.size(64.dp))
                Text("Account Suspended", color = ColorError, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                Text(
                    "Your account has been suspended by an administrator due to security policy violations.\n\nIf you believe this is an error, please contact the campus registrar or support office.",
                    color = AppleTextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onLogout, colors = ButtonDefaults.buttonColors(containerColor = ColorError), modifier = Modifier.fillMaxWidth()) {
                    Text("Log Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MaintenanceScreen(onLogout: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(AppleBackground).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AppleSurface),
            modifier = Modifier.fillMaxWidth().border(1.dp, AppleBorderLight, RoundedCornerShape(16.dp)).padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AutoMode, contentDescription = "Maintenance", tint = ApplePrimary, modifier = Modifier.size(64.dp))
                Text("System Under Maintenance", color = ApplePrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                Text(
                    "CampusFlow is currently performing system maintenance and structural updates.\n\nPlease check back in a few minutes. Thank you for your patience!",
                    color = AppleTextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = AppleSystemGray),
                    modifier = Modifier.fillMaxWidth().border(1.dp, AppleBorderLight, RoundedCornerShape(8.dp))
                ) {
                    Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
