package com.example.myapplication10

import android.Manifest
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Bundle
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import java.io.IOException
import java.util.*

class MainActivity : ComponentActivity() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LocationScreen()
                }
            }
        }
    }

    @Composable
    fun LocationScreen() {
        var isLoading by remember { mutableStateOf(false) }
        var addressText by remember { mutableStateOf("") }
        var coordinatesText by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf("") }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                getCurrentLocation { address, coordinates ->
                    addressText = address
                    coordinatesText = coordinates
                    errorText = ""
                }
            } else {
                errorText = "Разрешение на доступ к местоположению отклонено"
                Toast.makeText(
                    this@MainActivity,
                    "Для работы приложения требуется разрешение на доступ к местоположению",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        getCurrentLocation { address, coordinates ->
                            addressText = address
                            coordinatesText = coordinates
                            errorText = ""
                        }
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(0.7f)
            ) {
                Text(
                    if (isLoading) "Загрузка..." else "Получить адрес",
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            if (errorText.isNotEmpty()) {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (addressText.isNotEmpty()) {
                    Text(
                        text = "Адрес:\n$addressText",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                if (coordinatesText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Координаты:\n$coordinatesText",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }

    private fun getCurrentLocation(onResult: (address: String, coordinates: String) -> Unit) {
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            10000
        )
            .setMinUpdateIntervalMillis(5000)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }

                val location = locationResult.lastLocation
                if (location != null) {
                    val lat = location.latitude
                    val lng = location.longitude
                    val coordinates =
                        String.format(Locale.getDefault(), "lat: %.6f\nlng: %.6f", lat, lng)

                    val geocoder = Geocoder(this@MainActivity, Locale.getDefault())
                    try {
                        val addresses: List<Address>? = geocoder.getFromLocation(lat, lng, 1)
                        val address = if (!addresses.isNullOrEmpty()) {
                            buildAddressString(addresses[0])
                        } else {
                            "Не удалось определить адрес"
                        }
                        onResult(address, coordinates)
                    } catch (e: IOException) {
                        onResult("Ошибка геокодера: ${e.message}", coordinates)
                    }
                } else {
                    onResult("Не удалось определить местоположение", "")
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback as LocationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            Toast.makeText(
                this,
                "Разрешение на доступ к местоположению отклонено",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun buildAddressString(address: Address): String {
        val sb = StringBuilder()
        address.thoroughfare?.let {
            sb.append(it)
            address.featureName?.takeIf { f -> f != it }?.let { f -> sb.append(" $f") }
            sb.append("\n")
        }
        address.locality?.let {
            sb.append(it)
            address.postalCode?.let { code -> sb.append(", $code") }
            sb.append("\n")
        }
        address.adminArea?.let {
            sb.append(it)
            if (address.countryName != null) sb.append(", ")
        }
        address.countryName?.let { sb.append(it) }
        return sb.toString().trim()
    }

    override fun onDestroy() {
        super.onDestroy()
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
    }
}