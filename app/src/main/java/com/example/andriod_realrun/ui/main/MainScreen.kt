package com.example.andriod_realrun.ui.main

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.andriod_realrun.routes.RouteViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: RouteViewModel) {
    val routes by viewModel.routes.collectAsState()
    val selectedRouteFile by viewModel.selectedRouteFile.collectAsState()
    val isMocking by viewModel.isMocking.collectAsState()
    var expanded by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.addRoute(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // File Selection (Add new)
        OutlinedButton(
            onClick = { filePickerLauncher.launch("application/json") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import New Route JSON")
        }

        // Route Selection
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedRouteFile?.route?.name ?: "Select a Route",
                onValueChange = {},
                readOnly = true,
                label = { Text("Active Route") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                routes.forEach { routeFile ->
                    DropdownMenuItem(
                        text = { Text(routeFile.route.name) },
                        onClick = {
                            viewModel.selectRoute(routeFile)
                            expanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Big Circle Start/Stop Button
        Button(
            onClick = { viewModel.toggleMocking() },
            shape = CircleShape,
            enabled = selectedRouteFile != null,
            modifier = Modifier.size(200.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMocking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = if (isMocking) "STOP" else "START",
                fontSize = 32.sp
            )
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}
