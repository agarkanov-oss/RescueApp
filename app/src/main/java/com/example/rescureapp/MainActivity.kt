package com.example.rescueapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.rescureapp.ui.theme.RescueAppTheme
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.edit

// --- НАСТРОЙКА ХРАНИЛИЩА ДАННЫХ (DataStore) ---
val Context.dataStore by preferencesDataStore(name = "rescue_prefs")
val LATITUDE_KEY = floatPreferencesKey("latitude")
val LONGITUDE_KEY = floatPreferencesKey("longitude")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RescueAppTheme {
                // Управляем тем, какой экран показывать (Главный или Карта)
                var showMap by remember { mutableStateOf(false) }

                if (showMap) {
                    MapScreen(onBack = { showMap = false })
                } else {
                    MainScreen(onStartClick = { showMap = true })
                }
            }
        }
    }
}

// --- ГЛАВНЫЙ ЭКРАН (Кнопка "Начать работу") ---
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
                color = Color.Gray
            )
            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onStartClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
            ) {
                Text(text = "🚀 Начать работу", fontSize = 22.sp)
            }
        }
    }
}

// --- ЭКРАН КАРТЫ И ГЕОЛОКАЦИИ ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Переменные для хранения координат
    var currentLocation by remember { mutableStateOf<LatLng?>(null) }
    var manualLocation by remember { mutableStateOf<LatLng?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    // Выбираем локацию: если вручную поставили - берем её, иначе GPS
    val selectedLocation = manualLocation ?: currentLocation

    // Запрос разрешения на GPS
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            getCurrentLocation(context, coroutineScope,
                onSuccess = { currentLocation = it; errorMessage = null },
                onError = { errorMessage = it }
            )
        } else {
            errorMessage = "❌ Нет разрешения. Поставьте маркер вручную."
        }
    }

    // При запуске экрана запрашиваем GPS
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            getCurrentLocation(context, coroutineScope,
                onSuccess = { currentLocation = it; errorMessage = null },
                onError = { errorMessage = it }
            )
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("📍 Место происшествия") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Text("←", fontSize = 24.sp)
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            if (selectedLocation != null) {
                val camState = remember { CameraPositionState(
                    position = CameraPosition.fromLatLngZoom(selectedLocation, 15f)
                ) }

                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = camState,
                    onMapClick = { latLng ->
                        manualLocation = latLng
                        errorMessage = null
                    }
                ) {
                    Marker(
                        state = rememberMarkerState(position = selectedLocation),
                        title = "Место происшествия"
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = errorMessage ?: "⏳ Определение местоположения...")
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = {
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }) {
                        Text("🔄 Попробовать снова")
                    }
                }
            }
        }

        // Нижняя панель с кнопками
        Surface(shadowElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Координаты: ${selectedLocation?.latitude ?: "--"}, ${selectedLocation?.longitude ?: "--"}")

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Кнопка "Открыть в Google Картах"
                    Button(
                        onClick = {
                            selectedLocation?.let {
                                val uri = "https://www.google.com/maps?q=${it.latitude},${it.longitude}"
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedLocation != null
                    ) { Text("🗺️ Карты") }

                    // Кнопка "Сохранить"
                    Button(
                        onClick = {
                            if (selectedLocation == null) return@Button
                            isSaving = true
                            coroutineScope.launch {
                                try {
                                    // Сохраняем в DataStore
                                    context.dataStore.edit { prefs ->
                                        prefs[LATITUDE_KEY] = selectedLocation.latitude.toFloat()
                                        prefs[LONGITUDE_KEY] = selectedLocation.longitude.toFloat()
                                    }
                                    isSaving = false
                                    onBack() // Возвращаемся назад (в будущем откроем форму)
                                } catch (_: Exception) {
                                    isSaving = false
                                    errorMessage = "Ошибка сохранения"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedLocation != null && !isSaving
                    ) { Text(if (isSaving) "⏳" else "✅ ОК") }
                }
            }
        }
    }
}

// --- ВСПОМОГАТЕЛЬНАЯ ФУНКЦИЯ ДЛЯ GPS ---
private fun getCurrentLocation(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    onSuccess: (LatLng) -> Unit,
    onError: (String) -> Unit
) {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
        onError("📍 GPS отключён. Поставьте маркер вручную.")
        return
    }
    val client = LocationServices.getFusedLocationProviderClient(context)
    scope.launch {
        try {
            val loc = withContext(Dispatchers.IO) { client.lastLocation.await() }
            if (loc != null) onSuccess(LatLng(loc.latitude, loc.longitude))
            else onError("⏳ Не удалось определить. Поставьте маркер вручную.")
        } catch (_: Exception) {
            onError("⚠️ Ошибка GPS")
        }
    }
}