package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.AccountViewModel

@Composable
fun AuthScreen(
    viewModel: AccountViewModel,
    onBackClick: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    MgAtmosphericBackground {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = onBackClick, modifier = Modifier.align(Alignment.Start)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MgTextPrimary)
            }
            Image(
                painter = painterResource(id = R.drawable.mg_launcher_icon_fg),
                contentDescription = "M.G STREAMING",
                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(20.dp))
            )
            Spacer(Modifier.height(18.dp))
            Text("Welcome to M.G STREAMING", style = MaterialTheme.typography.headlineMedium, color = MgTextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(
                "This version works without online accounts. Your watchlist, history, and preferences are saved on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MgTextSecondary
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { viewModel.continueAsGuest(onAuthSuccess) },
                colors = ButtonDefaults.buttonColors(containerColor = MgNeonRed),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Continue as Guest") }
        }
    }
}
