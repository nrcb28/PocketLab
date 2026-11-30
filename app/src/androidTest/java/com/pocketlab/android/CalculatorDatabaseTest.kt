package com.pocketlab.android

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pocketlab.android.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalculatorDatabaseTest{
    @Test fun historyLimitAndFavorites()=runBlocking{
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val db=Room.inMemoryDatabaseBuilder(context,CalculatorDatabase::class.java).build()
        try{
            val dao=db.dao()
            repeat(102){i->dao.record(CalculationRecord(expression="x+$i",x="2",y="0",result=i.toString(),createdAt=i.toLong()))}
            val history=dao.history()
            assertEquals(100,history.size);assertEquals("101",history.first().result);assertEquals("2",history.last().result)
            dao.saveFormula(FormulaRecord(title="Area",expression="pi*x^2"))
            val f=dao.formulas().single()
            assertEquals("pi*x^2",f.expression)
            dao.removeHistory(history.first().id);assertEquals(99,dao.history().size);assertEquals("100",dao.history().first().result)
            dao.clearHistory();assertTrue(dao.history().isEmpty());assertEquals(1,dao.formulas().size)
            dao.removeFormula(f.id);assertTrue(dao.formulas().isEmpty())
        }finally{db.close()}
    }
}
