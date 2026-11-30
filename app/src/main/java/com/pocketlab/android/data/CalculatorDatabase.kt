package com.pocketlab.android.data

import android.content.Context
import androidx.room.*

@Entity(tableName="calculations")
data class CalculationRecord(@PrimaryKey(autoGenerate=true) val id:Long=0,val expression:String,val x:String,val y:String,val result:String,val createdAt:Long)
@Entity(tableName="formulas")
data class FormulaRecord(@PrimaryKey(autoGenerate=true) val id:Long=0,val title:String,val expression:String)
@Dao
interface CalculatorDao {
    @Query("SELECT * FROM calculations ORDER BY id DESC LIMIT 100") suspend fun history():List<CalculationRecord>
    @Insert suspend fun insertHistory(record:CalculationRecord)
    @Query("DELETE FROM calculations WHERE id NOT IN (SELECT id FROM calculations ORDER BY id DESC LIMIT 100)") suspend fun trimHistory()
    @Query("DELETE FROM calculations") suspend fun clearHistory()
    @Query("DELETE FROM calculations WHERE id=:id") suspend fun removeHistory(id:Long)
    @Transaction suspend fun record(row:CalculationRecord){require(row.expression.length in 1..240&&row.x.length<=80&&row.y.length<=80&&row.result.length in 1..12000);insertHistory(row);trimHistory()}
    @Query("SELECT * FROM formulas ORDER BY id DESC LIMIT 50") suspend fun formulas():List<FormulaRecord>
    @Query("SELECT COUNT(*) FROM formulas") suspend fun formulaCount():Int
    @Insert suspend fun insertFormula(record:FormulaRecord)
    @Query("DELETE FROM formulas WHERE id=:id") suspend fun removeFormula(id:Long)
    @Transaction suspend fun saveFormula(row:FormulaRecord){require(row.title.isNotBlank()&&row.title.length<=80&&row.expression.isNotBlank()&&row.expression.length<=240);require(formulaCount()<50);insertFormula(row)}
}
// Independent database leaves sensor-session schema and existing data untouched.
@Database(entities=[CalculationRecord::class,FormulaRecord::class],version=1,exportSchema=false)
abstract class CalculatorDatabase:RoomDatabase(){
    abstract fun dao():CalculatorDao
    companion object{
        @Volatile private var instance:CalculatorDatabase?=null
        fun get(context:Context):CalculatorDatabase=instance?:synchronized(this){
            instance?:Room.databaseBuilder(context.applicationContext,CalculatorDatabase::class.java,"pocketlab-calculator.db").build().also{instance=it}
        }
    }
}
