package com.example.andriod_realrun.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Settings Page", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        // Example settings
        ListItem(
            headlineContent = { Text("Update Interval") },
            supportingContent = { Text("Set how often location updates are sent") },
            trailingContent = { Text("1000ms") }
        )
        HorizontalDivider()
        ListItem(
            headlineContent = { Text("Auto-start") },
            supportingContent = { Text("Start running when app opens") },
            trailingContent = { Switch(checked = false, onCheckedChange = {}) }
        )
    }
}