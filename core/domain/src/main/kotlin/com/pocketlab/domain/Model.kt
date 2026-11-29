package com.pocketlab.domain

import kotlinx.coroutines.flow.Flow

enum class SampleQuality { HIGH, MEDIUM, LOW, UNRELIABLE, UNKNOWN }
enum class SensorStatus { AVAILABLE, UNAVAILABLE, ACTIVE, PERMISSION_REQUIRED, ERROR }
enum class Instrument(val label: String, val unit: String, val rate: Int?, val dimensions: Int) {
    ACCELEROMETER("Acelerómetro", "m/s²", 100, 3),
    GYROSCOPE("Giroscopio", "rad/s", 100, 3),
    MAGNETOMETER("Magnetómetro", "µT", 50, 3),
    LIGHT("Luxómetro", "lx", null, 1),
    PRESSURE("Barómetro", "hPa", 10, 1),
    VIBRATION("Vibrómetro", "m/s²", 100, 3),
    AUDIO_LEVEL("Sonómetro", "dBFS", null, 1),
    AUDIO_SPECTRUM("FFT", "dBFS", null, 513),
    INCLINATION("Inclinómetro", "°", 50, 2),
    COMPASS("Brújula", "°", 20, 1),
    PROXIMITY("Proximidad", "cm", null, 1),
    ALTITUDE("Altímetro", "m", 10, 1),
    GPS("GPS", "m (precisión)", 1, 3),
    WIFI("Wi-Fi RSSI", "dBm", 1, 1),
    TEMPERATURE("Temperatura ambiente", "°C", null, 1),
    HUMIDITY("Humedad relativa", "%", null, 1),
    COLOR("Colorímetro", "RGB", 10, 3),
    BLE("Sensor BLE externo", "u.a.", null, 1)
}
data class SensorDescriptor(val instrument: Instrument, val available: Boolean, val vendor: String = "", val name: String = "", val resolution: Float? = null)
data class SensorSample(val instrument: Instrument, val timestampNs: Long, val values: List<Float>, val quality: SampleQuality, val sequence: Long, val audioSampleRateHz: Int? = null, val clipped: Boolean = false, val timestampEstimated: Boolean = false)
interface SensorEngine {
    fun discover(): List<SensorDescriptor>
    fun observe(instrument: Instrument): Flow<SensorSample>
}
enum class SessionState { IDLE, PREPARING, RECORDING, PAUSED, STOPPING, SAVING, COMPLETED, ERROR }
data class SignalStatistics(val min: Double, val max: Double, val mean: Double, val rms: Double, val standardDeviation: Double, val count: Long)
