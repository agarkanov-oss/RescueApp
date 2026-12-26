package com.example.rescueapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rescueapp.ui.theme.RescueAppTheme

class MainActivity : ComponentActivity() {

    private lateinit var dataStoreManager: DataStoreManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dataStoreManager = DataStoreManager(applicationContext)

        setContent {
            RescueAppTheme {
                var screen by remember { mutableStateOf("main") }

                when (screen) {
                    "main" -> MainScreen(
                        onStartClick = { screen = "address" }
                    )
                    "address" -> AddressScreen(
                        onArrived = { screen = "map" }
                    )
                    "map" -> MapScreen(
                        dataStoreManager = dataStoreManager,
                        onLocationSaved = { screen = "report" }
                    )
                    "report" -> ReportScreen(
                        dataStoreManager = dataStoreManager,
                        onReportSaved = { screen = "main" }
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(onStartClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "🚑", fontSize = 80.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Спасатель.Отчёт",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Система сбора данных на месте происшествия",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onStartClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(text = "🚀 Начать работу", fontSize = 22.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "v1.0 • Работает без интернета",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}