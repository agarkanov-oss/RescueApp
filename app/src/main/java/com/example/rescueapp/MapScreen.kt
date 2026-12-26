package com.example.rescueapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    dataStoreManager: DataStoreManager,
    onLocationSaved: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var currentLocation by remember { mutableStateOf<LatLng?>(null) }
    var manualLocation by remember { mutableStateOf<LatLng?>(null) }
    var cameraPositionState by remember { mutableStateOf<CameraPositionState?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedLocation = manualLocation ?: currentLocation

    fun isGpsEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }

    fun getCurrentLocation(
        context: Context,
        onSuccess: (LatLng) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!hasLocationPermission) {
            onError("Нет разрешения")
            return
        }
        if (!isGpsEnabled()) {
            onError("📍 GPS отключён.\nВключите GPS или установите маркер вручную.")
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

        coroutineScope.launch {
            try {
                val location = withContext(Dispatchers.IO) {
                    fusedLocationClient.lastLocation.await()
                }
                if (location != null) {
                    onSuccess(LatLng(location.latitude, location.longitude))
                } else {
                    onError("⏳ Не удалось определить местоположение.\nПопробуйте снова или установите маркер вручную.")
                }
            } catch (e: Exception) {
                onError("⚠️ Ошибка GPS: ${e.message}\nУстановите маркер вручную.")
            }
        }
    }

    fun saveLocation() {
        if (selectedLocation == null) {
            errorMessage = "⚠️ Установите маркер на карте"
            return
        }
        isSaving = true
        coroutineScope.launch {
            try {
                dataStoreManager.saveLocation(
                    lat = selectedLocation.latitude,
                    lng = selectedLocation.longitude
                )
                isSaving = false
                onLocationSaved()
            } catch (e: Exception) {
                isSaving = false
                errorMessage = "Ошибка сохранения: ${e.message}"
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasLocationPermission = isGranted
        if (isGranted) {
            getCurrentLocation(
                context = context,
                onSuccess = { location ->
                    currentLocation = location
                    errorMessage = null
                },
                onError = { error -> errorMessage = error }
            )
        } else {
            errorMessage = "❌ Нет разрешения на геолокацию.\nУстановите маркер вручную."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            getCurrentLocation(
                context = context,
                onSuccess = { location ->
                    currentLocation = location
                    errorMessage = null
                },
                onError = { error -> errorMessage = error }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("📍 Место происшествия", fontSize = 20.sp) },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primary,
                titleContentColor = MaterialTheme.colorScheme.onPrimary
            ),
            navigationIcon = {
                IconButton(onClick = {
                    android.os.Process.killProcess(android.os.Process.myPid())
                }) {
                    Text("✕", color = MaterialTheme.colorScheme.onPrimary, fontSize = 24.sp)
                }
            }
        )

        Box(modifier = Modifier.weight(1f)) {
            if (hasLocationPermission && selectedLocation != null) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState?.let { it }
                        ?: run {
                            CameraPositionState(
                                position = CameraPosition.fromLatLngZoom(
                                    selectedLocation, 15f
                                )
                            )
                        },
                    onMapClick = { latLng ->
                        manualLocation = latLng
                        errorMessage = null
                        coroutineScope.launch {
                            cameraPositionState?.animate(
                                CameraUpdateFactory.newLatLngZoom(latLng, 15f)
                            )
                        }
                    }
                ) {
                    Marker(
                        state = MarkerState(position = selectedLocation),
                        title = "📍 Место происшествия",
                        snippet = if (manualLocation != null) "Установлено вручную" else "Определено GPS"
                    )
                    Circle(
                        center = selectedLocation,
                        radius = 50.0,
                        strokeColor = androidx.compose.ui.graphics.Color.Red.copy(alpha = 0.5f),
                        fillColor = androidx.compose.ui.graphics.Color.Red.copy(alpha = 0.1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (errorMessage != null) "🚫 $errorMessage" else "⏳ Определение местоположения...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            errorMessage = null
                            if (!hasLocationPermission) {
                                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            } else {
                                getCurrentLocation(
                                    context = context,
                                    onSuccess = { location ->
                                        currentLocation = location
                                        errorMessage = null
                                    },
                                    onError = { error -> errorMessage = error }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🔄 Попробовать снова")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "💡 Нажмите на карту, чтобы установить маркер вручную",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                if (selectedLocation != null) {
                    Text("📍 Координаты:", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Широта: ${String.format(Locale.US, "%.6f", selectedLocation.latitude)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Долгота: ${String.format(Locale.US, "%.6f", selectedLocation.longitude)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (manualLocation != null) {
                        Text(
                            "✋ Установлено вручную",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            "🛰️ Определено GPS",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Text("⏳ Ожидание координат...", style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            manualLocation = null
                            getCurrentLocation(
                                context = context,
                                onSuccess = { location ->
                                    currentLocation = location
                                    errorMessage = null
                                },
                                onError = { error -> errorMessage = error }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        enabled = hasLocationPermission && !isSaving
                    ) { Text("🛰️ Я здесь") }
                    Button(
                        onClick = {
                            selectedLocation?.let { loc ->
                                val text = "Координаты места происшествия:\n" +
                                        "Широта: ${String.format(Locale.US, "%.6f", loc.latitude)}\n" +
                                        "Долгота: ${String.format(Locale.US, "%.6f", loc.longitude)}\n" +
                                        "https://www.google.com/maps?q=${loc.latitude},${loc.longitude}"
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, "Отправить координаты"))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedLocation != null && !isSaving
                    ) { Text("📤 Поделиться") }

                    Button(
                        onClick = { saveLocation() },
                        modifier = Modifier.weight(1f),
                        enabled = selectedLocation != null && !isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (isSaving) Text("⏳") else Text("✅ Далее")
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    text = "👆 Нажмите на карту, чтобы установить маркер вручную",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}