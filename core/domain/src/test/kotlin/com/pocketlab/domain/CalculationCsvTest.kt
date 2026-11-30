package com.pocketlab.domain
import org.junit.Assert.*
import org.junit.Test
class CalculationCsvTest{
 @Test fun escapesQuotesAndSpreadsheetFormulas(){
   assertEquals("result\r\n\"a,\"\"b\"\"\"\r\n\"'=1+1\"\r\n\"ordinary\"\r\n",CalculationCsv.encode("a,\"b\"\n=1+1\nordinary"))
 }
 @Test fun bounded(){assertThrows(IllegalArgumentException::class.java){CalculationCsv.encode("x".repeat(120001))}}
}
