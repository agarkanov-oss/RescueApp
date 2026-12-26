package com.example.rescueapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    dataStoreManager: DataStoreManager,
    onReportSaved: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var incidentType by remember { mutableStateOf("") }
    var incidentExpanded by remember { mutableStateOf(false) }
    val incidentOptions = listOf("Пожар", "ДТП", "Потеря человека", "Травма", "Инфаркт", "Другое")

    var fullName by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var extraInfo by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var savedLocation by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }

    LaunchedEffect(Unit) {
        savedLocation = dataStoreManager.getLocation()
        if (savedLocation!!.third.isNotEmpty()) {
            address = savedLocation!!.third
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("📋 Отчёт о происшествии", fontSize = 20.sp) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            savedLocation?.let { loc ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("📍 Координаты происшествия", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Широта: ${String.format(Locale.US, "%.6f", loc.first)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Долгота: ${String.format(Locale.US, "%.6f", loc.second)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = incidentExpanded,
                onExpandedChange = { incidentExpanded = it }
            ) {
                OutlinedTextField(
                    value = incidentType,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Что случилось? *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = incidentExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                )
                ExposedDropdownMenu(
                    expanded = incidentExpanded,
                    onDismissRequest = { incidentExpanded = false }
                ) {
                    incidentOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                incidentType = option
                                incidentExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("ФИО пострадавшего") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = birthDate,
                onValueChange = { birthDate = it },
                label = { Text("Дата рождения (дд.мм.гггг)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Адрес происшествия *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = extraInfo,
                onValueChange = { extraInfo = it },
                label = { Text("Дополнительная информация") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                maxLines = 5
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (incidentType.isBlank()) {
                        errorMessage = "⚠️ Выберите, что случилось"
                        return@Button
                    }
                    if (address.isBlank()) {
                        errorMessage = "⚠️ Введите адрес происшествия"
                        return@Button
                    }

                    isSaving = true
                    coroutineScope.launch {
                        try {
                            savedLocation?.let { loc ->
                                dataStoreManager.saveLocation(loc.first, loc.second, address)
                            }
                            isSaving = false
                            onReportSaved()
                        } catch (e: Exception) {
                            isSaving = false
                            errorMessage = "Ошибка сохранения: ${e.message}"
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                enabled = !isSaving
            ) {
                if (isSaving) Text("⏳ Сохранение...") else Text("✅ Сохранить отчёт", fontSize = 18.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}