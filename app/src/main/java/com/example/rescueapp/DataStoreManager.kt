package com.example.rescueapp

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "rescue_prefs")

class DataStoreManager(private val context: Context) {

    companion object {
        private val LATITUDE_KEY = floatPreferencesKey("latitude")
        private val LONGITUDE_KEY = floatPreferencesKey("longitude")
        private val ADDRESS_KEY = stringPreferencesKey("address")
    }

    suspend fun saveLocation(lat: Double, lng: Double, address: String = "") {
        context.dataStore.edit { prefs ->
            prefs[LATITUDE_KEY] = lat.toFloat()
            prefs[LONGITUDE_KEY] = lng.toFloat()
            prefs[ADDRESS_KEY] = address
        }
    }

    val locationFlow: Flow<Triple<Double, Double, String>> = context.dataStore.data
        .map { prefs ->
            val lat = prefs[LATITUDE_KEY]?.toDouble() ?: 0.0
            val lng = prefs[LONGITUDE_KEY]?.toDouble() ?: 0.0
            val address = prefs[ADDRESS_KEY] ?: ""
            Triple(lat, lng, address)
        }

    suspend fun getLocation(): Triple<Double, Double, String> {
        val prefs = context.dataStore.data.first()
        val lat = prefs[LATITUDE_KEY]?.toDouble() ?: 0.0
        val lng = prefs[LONGITUDE_KEY]?.toDouble() ?: 0.0
        val address = prefs[ADDRESS_KEY] ?: ""
        return Triple(lat, lng, address)
    }
}