package com.pocketlab.domain

import org.junit.Assert.*
import org.junit.Test

class MathPracticeTest {
    @Test fun allTopicsAndLevelsAreReproducibleAndGradeExactAnswers(){
        for(topic in MathPractice.Topic.entries)for(level in MathPractice.Level.entries)for(seed in 0L..199L){
            val exercise=MathPractice.generate(topic,level,seed)
            assertEquals(exercise,MathPractice.generate(topic,level,seed))
            assertTrue(exercise.steps.isNotEmpty())
            assertEquals(MathPractice.Verdict.CORRECT,MathPractice.check(exercise,exercise.answer.toString()))
            val wrong=MathPractice.Rational.of(exercise.answer.numerator+exercise.answer.denominator,exercise.answer.denominator)
            assertEquals(MathPractice.Verdict.INCORRECT,MathPractice.check(exercise,wrong.toString()))
        }
    }
    @Test fun rationalParsingIsExactAndBounded(){
        val half=MathPractice.Rational.of(1,2)
        for(s in listOf("1/2","2/4","-1/-2","0.5","0,50",".5","+0.500"," 1 / 2 ")){
            assertEquals(s,half,MathPractice.Rational.parse(s))
        }
        assertEquals(MathPractice.Rational.of(-1,2),MathPractice.Rational.parse("1/-2"))
        for(s in listOf("","NaN","1/0","1e99999","1/2/3","1+1","a","9".repeat(97),"0.12345678901234567890123456789012345678901")){
            assertNull(s,MathPractice.Rational.parse(s))
        }
        assertNotEquals(half,MathPractice.Rational.parse("0.50000000000000000001"))
    }

    @Test fun examIsDeterministicBalancedAndBounded(){
        val topics=MathPractice.Topic.entries.toSet()
        val exam=MathPractice.exam(topics,MathPractice.Level.ADVANCED,20,123L)
        assertEquals(exam,MathPractice.exam(topics,MathPractice.Level.ADVANCED,20,123L))
        assertEquals(topics,exam.take(topics.size).map{it.exercise.topic}.toSet())
        assertEquals(20,exam.size)
        val single=MathPractice.exam(setOf(MathPractice.Topic.TAYLOR),MathPractice.Level.BASIC,5,123L)
        assertTrue(single.all{it.exercise.topic==MathPractice.Topic.TAYLOR})
        for(count in listOf(0,4,21,Int.MAX_VALUE)){
            try{MathPractice.exam(topics,MathPractice.Level.BASIC,count,0);fail("Invalid count accepted")}
            catch(expected:IllegalArgumentException){}
        }
    }

    @Test fun graphAnswersMatchIndependentAffineEvaluation(){
        for(seed in 0L..199L){
            val exercise=MathPractice.generate(MathPractice.Topic.GRAPH,MathPractice.Level.ADVANCED,seed)
            val graph=requireNotNull(exercise.graph)
            val expected=graph.slope*graph.target+graph.intercept
            assertEquals(MathPractice.Rational.of(expected),exercise.answer)
        }
    }
}
