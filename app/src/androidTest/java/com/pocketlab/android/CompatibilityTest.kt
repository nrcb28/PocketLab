package com.pocketlab.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.pm.PackageManager
import android.os.Build
import com.pocketlab.android.engine.AndroidSensorEngine
import com.pocketlab.domain.Instrument
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompatibilityTest {
    @Test fun apiAndDiscovery(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(Build.VERSION.SDK_INT>=29)
        val instruments=AndroidSensorEngine(context).discover()
        assertEquals(Instrument.entries.size,instruments.size)
        assertEquals(Instrument.entries.toSet(),instruments.map{it.instrument}.toSet())
    }
    @Test fun diagnosticPermissionAndOptionalHardware(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val info=context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_PERMISSIONS or PackageManager.GET_CONFIGURATIONS)
        assertTrue(info.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
        assertTrue(info.reqFeatures.orEmpty().none{it.name?.startsWith("android.hardware.sensor.")==true && it.flags and android.content.pm.FeatureInfo.FLAG_REQUIRED != 0})
    }
}
