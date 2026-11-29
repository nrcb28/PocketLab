package com.pocketlab.android.data

import android.content.Context
import androidx.room.*

@Entity(tableName="sessions")
data class SessionIndex(@PrimaryKey val id:String,val title:String,val complete:Boolean,val sampleCount:Long,val updatedAt:Long)
@Entity(tableName="calibration_profiles")
data class CalibrationEntity(@PrimaryKey val instrument:String,val offsets:String)
@Dao interface LabDao {
    @Query("SELECT * FROM sessions ORDER BY updatedAt DESC") fun sessions():List<SessionIndex>
    @Insert(onConflict=OnConflictStrategy.REPLACE) fun upsertSessions(items:List<SessionIndex>)
    @Query("DELETE FROM sessions") fun clearSessions()
    @Query("SELECT * FROM calibration_profiles") fun calibrations():List<CalibrationEntity>
    @Insert(onConflict=OnConflictStrategy.REPLACE) fun saveCalibration(value:CalibrationEntity)
    @Query("DELETE FROM calibration_profiles WHERE instrument = :id") fun deleteCalibration(id:String)
}
@Database(entities=[SessionIndex::class,CalibrationEntity::class],version=1,exportSchema=false)
abstract class LabDatabase:RoomDatabase(){
    abstract fun dao():LabDao
    companion object{
        @Volatile private var instance:LabDatabase?=null
        fun get(context:Context):LabDatabase=instance ?: synchronized(this){
            instance ?: Room.databaseBuilder(context.applicationContext,LabDatabase::class.java,"pocketlab.db").build().also{instance=it}
        }
    }
}
