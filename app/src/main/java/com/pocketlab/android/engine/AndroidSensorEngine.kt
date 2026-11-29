package com.pocketlab.android.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.content.pm.PackageManager
import com.pocketlab.domain.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.util.concurrent.atomic.AtomicLong

class AndroidSensorEngine(private val context: Context) : SensorEngine {
    val ble=BleEngine(context)
    var bleAddress:String?=null
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val workerLock=Any()
    private var worker:HandlerThread?=null
    private var users=0
    private fun acquireWorker():Handler=synchronized(workerLock){
        val t=worker?:HandlerThread("PocketLab-Sensors").apply{start()}.also{worker=it}
        users++;Handler(t.looper)
    }
    private fun releaseWorker()=synchronized(workerLock){
        check(users>0);users--
        if(users==0){worker?.quitSafely();worker=null}
    }
    private fun type(i: Instrument) = when(i) {
        Instrument.ACCELEROMETER -> Sensor.TYPE_ACCELEROMETER
        Instrument.GYROSCOPE -> Sensor.TYPE_GYROSCOPE
        Instrument.MAGNETOMETER -> Sensor.TYPE_MAGNETIC_FIELD
        Instrument.LIGHT -> Sensor.TYPE_LIGHT
        Instrument.PRESSURE, Instrument.ALTITUDE -> Sensor.TYPE_PRESSURE
        Instrument.VIBRATION -> Sensor.TYPE_LINEAR_ACCELERATION
        Instrument.INCLINATION, Instrument.COMPASS -> Sensor.TYPE_ROTATION_VECTOR
        Instrument.PROXIMITY -> Sensor.TYPE_PROXIMITY
        Instrument.TEMPERATURE -> Sensor.TYPE_AMBIENT_TEMPERATURE
        Instrument.HUMIDITY -> Sensor.TYPE_RELATIVE_HUMIDITY
        else -> null
    }
    override fun discover() = Instrument.entries.map { i ->
        val s = type(i)?.let(manager::getDefaultSensor)
        if(i==Instrument.GPS) SensorDescriptor(i,context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS),"","GNSS")
        else if(i==Instrument.WIFI) SensorDescriptor(i,context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI),"","Wi-Fi activo")
        else if(i==Instrument.COLOR) SensorDescriptor(i,context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA),"","Cámara trasera")
        else if(i==Instrument.BLE) SensorDescriptor(i,context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE),"","Bluetooth LE")
        else if (type(i)==null) SensorDescriptor(i,context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE),"","Micrófono")
        else SensorDescriptor(i,s!=null,s?.vendor.orEmpty(),s?.name.orEmpty(),s?.resolution)
    }
    override fun observe(instrument: Instrument): Flow<SensorSample> = observe(instrument, AcquisitionSettings())
    fun observe(instrument: Instrument, settings: AcquisitionSettings): Flow<SensorSample> {
        if(instrument==Instrument.GPS)return ExternalSensors.gps(context)
        if(instrument==Instrument.WIFI)return ExternalSensors.wifi(context)
        if(instrument==Instrument.COLOR)return CameraColorEngine.observe(context)
        if(instrument==Instrument.BLE)return ble.observe(bleAddress?:error("Selecciona un dispositivo BLE"))
        if (type(instrument)==null) return AudioEngine.observe(setOf(instrument),settings)
        return callbackFlow {
            val sensor = type(instrument)?.let(manager::getDefaultSensor)
                ?: run { close(IllegalStateException("E001 Sensor ausente")); return@callbackFlow }
            val seq = AtomicLong()
            val handler=acquireWorker()
            val matrix=FloatArray(9);val orientation=FloatArray(3)
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                override fun onSensorChanged(e: SensorEvent) {
                    val sequence=seq.getAndIncrement()
                    val q=when(e.accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> SampleQuality.HIGH
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> SampleQuality.MEDIUM
                        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> SampleQuality.LOW
                        SensorManager.SENSOR_STATUS_UNRELIABLE -> SampleQuality.UNRELIABLE
                        else -> SampleQuality.UNKNOWN
                    }
                    val v=when(instrument) {
                        Instrument.INCLINATION, Instrument.COMPASS -> {
                            SensorManager.getRotationMatrixFromVector(matrix,e.values)
                            SensorManager.getOrientation(matrix,orientation)
                            fun deg(index:Int)=Math.toDegrees(orientation[index].toDouble()).toFloat()
                            if(instrument==Instrument.COMPASS) listOf((deg(0)+360f)%360f) else listOf(deg(1),deg(2))
                        }
                        Instrument.ALTITUDE -> if(e.values[0].isFinite()&&e.values[0]>0) listOf(Dsp.altitude(e.values[0].toDouble(),settings.pressureReference).toFloat()) else return
                        else -> e.values.take(instrument.dimensions)
                    }
                    if(v.size==instrument.dimensions && v.all { it.isFinite() }) trySend(SensorSample(instrument,e.timestamp,v,q,sequence))
                }
            }
            val period=instrument.rate?.let { 1_000_000/it } ?: SensorManager.SENSOR_DELAY_NORMAL
            val registered = try { manager.registerListener(listener,sensor,period,handler) } catch (e: Exception) { releaseWorker(); close(e); return@callbackFlow }
            if(!registered) {
                releaseWorker(); close(IllegalStateException("E003 Registro fallido")); return@callbackFlow
            }
            awaitClose { try{manager.unregisterListener(listener)}finally{releaseWorker()} }
        }.buffer(1024)
    }
}
