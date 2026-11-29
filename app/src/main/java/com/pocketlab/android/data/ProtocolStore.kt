package com.pocketlab.android.data

import android.content.Context
import com.pocketlab.domain.*
import org.json.JSONArray
import org.json.JSONObject

internal class ProtocolStore(context:Context){
    private val prefs=context.applicationContext.getSharedPreferences("science_protocols_v1",Context.MODE_PRIVATE)
    fun read():List<UserProtocol> = runCatching{
        val a=JSONArray(prefs.getString("items","[]")?:"[]")
        (0 until minOf(a.length(),30)).mapNotNull{index->runCatching{
            val row=a.getJSONObject(index)
            val ids=row.getJSONArray("instruments")
            val tags=row.getJSONArray("tags")
            UserProtocol(row.getString("id"),row.getString("title"),List(ids.length()){Instrument.valueOf(ids.getString(it))}.toSet(),
                ExperimentPlan(row.getInt("duration"),row.getString("description"),List(tags.length()){tags.getString(it)}))
        }.getOrNull()}.distinctBy{it.id}
    }.getOrDefault(emptyList())
    fun save(items:List<UserProtocol>):Boolean{
        require(items.size<=30&&items.distinctBy{it.id}.size==items.size)
        val a=JSONArray()
        items.forEach{p->a.put(JSONObject().put("id",p.id).put("title",p.title).put("instruments",JSONArray(p.instruments.map{it.name})).put("duration",p.plan.durationSeconds).put("description",p.plan.description).put("tags",JSONArray(p.plan.tags)))}
        return prefs.edit().putString("items",a.toString()).commit()
    }
}
