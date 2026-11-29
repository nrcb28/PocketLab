package com.pocketlab.android.data

import android.content.Context
import com.pocketlab.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** Bounded, local backup history. Active settings remain authoritative. */
internal class CalibrationHistory(context:Context){
    data class Entry(val time:Long,val offsets:Map<Instrument,List<Float>>,val scale:List<Float>?=null)
    private val prefs=context.getSharedPreferences("calibration_history_v1",Context.MODE_PRIVATE)
    fun read():List<Entry> = runCatching{
        val a=JSONArray(prefs.getString("history","[]")?:"[]")
        (0 until minOf(a.length(),20)).mapNotNull{index->runCatching{
            val row=a.getJSONObject(index);val objectOffsets=row.getJSONObject("offsets")
            val offsets=objectOffsets.keys().asSequence().associate{key->
                val values=objectOffsets.getJSONArray(key)
                Instrument.valueOf(key) to List(values.length()){values.getDouble(it).toFloat()}
            }
            val scale=row.optJSONArray("scale")?.let{v->List(v.length()){v.getDouble(it).toFloat()}}
            AcquisitionSettings(offsets=offsets,accelerometerScale=scale)
            Entry(row.getLong("time"),offsets,scale)
        }.getOrNull()}
    }.getOrDefault(emptyList())
    fun record(previous:Map<Instrument,List<Float>>,time:Long,scale:List<Float>?=null){
        val rows=(listOf(Entry(time,previous,scale))+read()).take(20)
        val a=JSONArray()
        rows.forEach{row->
            val o=JSONObject()
            row.offsets.forEach{(i,v)->o.put(i.name,JSONArray(v.map{it.toDouble()}))}
            a.put(JSONObject().put("time",row.time).put("offsets",o).put("scale",row.scale?.let{JSONArray(it.map{v->v.toDouble()})}?:JSONObject.NULL))
        }
        prefs.edit().putString("history",a.toString()).putLong("last",time).apply()
    }
    fun lastChanged()=prefs.getLong("last",0L)
    fun markVerified(i:Instrument,time:Long){prefs.edit().putLong("verified_"+i.name,time).apply()}
    fun verificationDates():Map<Instrument,Long> = Instrument.entries.mapNotNull{i->prefs.getLong("verified_"+i.name,0L).takeIf{it>0}?.let{i to it}}.toMap()
}
