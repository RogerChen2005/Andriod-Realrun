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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.andriod_realrun.routes.RouteFile
import com.example.andriod_realrun.routes.RouteViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreenContent(
    routes: List<RouteFile>,
    selectedRouteFile: RouteFile?,
    isMocking: Boolean,
    onImportClick: () -> Unit,
    onRouteSelect: (RouteFile) -> Unit,
    onToggleMocking: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // 导入新路线按钮
        OutlinedButton(
            onClick = onImportClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import New Route")
        }

        // 路线下拉选择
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
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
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
                            onRouteSelect(routeFile)
                            expanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.7f))

        // 开始 / 停止 圆形大按钮
        Button(
            onClick = onToggleMocking,
            shape = CircleShape,
            enabled = selectedRouteFile != null,
            modifier = Modifier.size(200.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMocking) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = if (isMocking) "STOP" else "START",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

// ── ViewModel ────────────────────────────────────────────────
@Composable
fun MainScreen(viewModel: RouteViewModel) {
    val routes by viewModel.routes.collectAsState()
    val selectedRouteFile by viewModel.selectedRouteFile.collectAsState()
    val isMocking by viewModel.isMocking.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.addRoute(it) }
    }

    MainScreenContent(
        routes = routes,
        selectedRouteFile = selectedRouteFile,
        isMocking = isMocking,
        onImportClick = { filePickerLauncher.launch("application/json") },
        onRouteSelect = { viewModel.selectRoute(it) },
        onToggleMocking = { viewModel.toggleMocking() }
    )
}

// ── Preview ───────────────────────────────────────────────────────────────────
@Preview(showBackground = true, name = "Empty")
@Composable
fun PreviewEmpty() {
    MainScreenContent(
        routes = emptyList(),
        selectedRouteFile = null,
        isMocking = false,
        onImportClick = {},
        onRouteSelect = {},
        onToggleMocking = {}
    )
}
