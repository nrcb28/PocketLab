package com.pocketlab.android.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.pocketlab.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Context.settingsDataStore by preferencesDataStore("acquisition")
class SettingsStore(private val context:Context){
    private val size=intPreferencesKey("fft_size")
    private val window=stringPreferencesKey("window")
    private val pressure=doublePreferencesKey("pressure_reference")
    private val spl=doublePreferencesKey("spl_offset")
    private val filter=stringPreferencesKey("display_filter")
    private val db=LabDatabase.get(context)
    // Reserved row key ignored by older readers; preserve the existing table and schema.
    private val scaleKey="scale:ACCELEROMETER"
    suspend fun load():AcquisitionSettings=withContext(Dispatchers.IO){
        val prefs=context.settingsDataStore.data.first()
        val rows=db.dao().calibrations()
        val offsets=rows.mapNotNull{row->
            runCatching{Instrument.valueOf(row.instrument) to row.offsets.split(",").map{it.toFloat()}}.getOrNull()
        }.toMap()
        val scale=rows.firstOrNull{it.instrument==scaleKey}?.let{row->runCatching{row.offsets.split(",").map{it.toFloat()}}.getOrNull()}?.takeIf{Instrument.ACCELEROMETER in offsets&&it.size==3&&it.all{v->v.isFinite()&&v in .85f..1.15f}}
        AcquisitionSettings(prefs[size]?:1024,prefs[window]?.let{runCatching{Dsp.Window.valueOf(it)}.getOrNull()}?:Dsp.Window.HANN,prefs[pressure]?:1013.25,offsets,prefs[spl],prefs[filter]?.let{runCatching{DisplayFilter.valueOf(it)}.getOrNull()}?:DisplayFilter.NONE,scale)
    }
    suspend fun save(value:AcquisitionSettings)=withContext(Dispatchers.IO){
        context.settingsDataStore.edit{ p->
            p[filter]=value.displayFilter.name;p[size]=value.fftSize;p[window]=value.window.name;p[pressure]=value.pressureReference
            val offset=value.splOffset
            if(offset==null)p.remove(spl)else p[spl]=offset
        }
        db.runInTransaction{
            val dao=db.dao()
            val keys=value.offsets.keys.map{it.name}.toSet()+if(value.accelerometerScale!=null)setOf(scaleKey)else emptySet()
            dao.calibrations().filter{it.instrument !in keys}.forEach{dao.deleteCalibration(it.instrument)}
            value.offsets.forEach{(i,v)->dao.saveCalibration(CalibrationEntity(i.name,v.joinToString(",")))}
            value.accelerometerScale?.let{dao.saveCalibration(CalibrationEntity(scaleKey,it.joinToString(",")))}
        }
    }
}
