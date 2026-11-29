package com.pocketlab.android.engine

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.pocketlab.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@SuppressLint("MissingPermission")
class BleEngine(private val context:Context){
    data class Device(val address:String,val name:String,val rssi:Int)
    private val adapter get()=(context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    fun scan():Flow<Device> = callbackFlow{
        val scanner=adapter?.takeIf{it.isEnabled}?.bluetoothLeScanner
        if(scanner==null){close(IllegalStateException("Bluetooth no disponible o apagado"));return@callbackFlow}
        val callback=object:ScanCallback(){
            override fun onScanResult(callbackType:Int,result:ScanResult){
                trySend(Device(result.device.address,result.scanRecord?.deviceName?:"PocketLab BLE",result.rssi))
            }
            override fun onScanFailed(errorCode:Int){close(IllegalStateException("BLE scan: "+errorCode))}
        }
        scanner.startScan(listOf(ScanFilter.Builder().setServiceUuid(android.os.ParcelUuid(BleProtocol.service)).build()),ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build(),callback)
        val timeout=launch{delay(12_000);close()}
        awaitClose{timeout.cancel();runCatching{scanner.stopScan(callback)}}
    }.buffer(64)
    fun observe(address:String):Flow<SensorSample> = callbackFlow{
        val device=adapter?.takeIf{it.isEnabled}?.getRemoteDevice(address)
        if(device==null){close(IllegalStateException("E003 Bluetooth apagado"));return@callbackFlow}
        val sequence=BleProtocol.Sequence()
        val ready=AtomicBoolean(false)
        val lastPacket=AtomicLong(SystemClock.elapsedRealtimeNanos())
        val callback=object:BluetoothGattCallback(){
            override fun onConnectionStateChange(gatt:BluetoothGatt,status:Int,newState:Int){
                if(status!=BluetoothGatt.GATT_SUCCESS||newState==BluetoothProfile.STATE_DISCONNECTED){close(IllegalStateException("E003 BLE desconectado: "+status));return}
                if(newState==BluetoothProfile.STATE_CONNECTED&&!gatt.discoverServices())close(IllegalStateException("E003 BLE discovery"))
            }
            override fun onServicesDiscovered(gatt:BluetoothGatt,status:Int){
                val c=gatt.getService(BleProtocol.service)?.getCharacteristic(BleProtocol.measurement)
                val d=c?.getDescriptor(BleProtocol.cccd)
                if(status!=BluetoothGatt.GATT_SUCCESS||c==null||d==null||(c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY)==0||!gatt.setCharacteristicNotification(c,true)){
                    close(IllegalStateException("E003 Servicio PocketLab BLE v1 no disponible"));return
                }
                val accepted=if(Build.VERSION.SDK_INT>=33)gatt.writeDescriptor(d,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)==BluetoothStatusCodes.SUCCESS
                else{ @Suppress("DEPRECATION") d.value=BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION") gatt.writeDescriptor(d) }
                if(!accepted)close(IllegalStateException("E003 BLE CCCD"))
            }
            override fun onDescriptorWrite(gatt:BluetoothGatt,descriptor:BluetoothGattDescriptor,status:Int){
                if(descriptor.uuid==BleProtocol.cccd){
                    if(status==BluetoothGatt.GATT_SUCCESS){lastPacket.set(SystemClock.elapsedRealtimeNanos());ready.set(true)} else close(IllegalStateException("E003 BLE CCCD: "+status))
                }
            }
            private fun sample(characteristic:BluetoothGattCharacteristic,value:ByteArray){
                if(characteristic.uuid!=BleProtocol.measurement||!ready.get())return
                val m=BleProtocol.parse(value)?:return
                val seq=synchronized(sequence){sequence.accept(m.sequence)}?:return
                lastPacket.set(SystemClock.elapsedRealtimeNanos())
                trySend(SensorSample(Instrument.BLE,SystemClock.elapsedRealtimeNanos(),listOf(m.value),SampleQuality.UNKNOWN,seq,timestampEstimated=true))
            }
            override fun onCharacteristicChanged(gatt:BluetoothGatt,characteristic:BluetoothGattCharacteristic,value:ByteArray){sample(characteristic,value)}
            @Deprecated("API 32 callback") override fun onCharacteristicChanged(gatt:BluetoothGatt,characteristic:BluetoothGattCharacteristic){
                if(Build.VERSION.SDK_INT<33){@Suppress("DEPRECATION") val v=characteristic.value; if(v!=null)sample(characteristic,v)}
            }
        }
        val gatt=device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE)
        if(gatt==null){close(IllegalStateException("E003 BLE conexión fallida"));return@callbackFlow}
        val timeout=launch{delay(15_000);if(!ready.get())close(IllegalStateException("E003 BLE connection timeout"))
            else while(isActive){if(SystemClock.elapsedRealtimeNanos()-lastPacket.get()>15_000_000_000L){close(IllegalStateException("E003 BLE measurement timeout"));break};delay(2000)}}
        awaitClose{timeout.cancel();runCatching{gatt.disconnect()};runCatching{gatt.close()}}
    }.buffer(128)
}
