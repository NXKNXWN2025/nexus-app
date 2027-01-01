package com.example.clinical

import com.example.models.Demographics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatedScalesEngineTest {

    private val demo = Demographics(name = "Paciente", surname = "Prueba", age = 30, sex = "F", id = "P001")

    private fun mapAnswers(values: List<Int>): Map<String, Int> =
        values.mapIndexed { idx, v -> (idx + 1).toString() to v }.toMap()

    @Test
    fun phq9_cutoffs_and_item9_suicide_alert() {
        val minimal = ValidatedScalesEngine.score("PHQ-9", demo, mapAnswers(List(9) { 0 }))
        assertNotNull(minimal)
        assertEquals(0, minimal!!.rawScore)
        assertFalse(minimal.hasCriticalRiskAlert)

        val severeWithItem9 = ValidatedScalesEngine.score("PHQ-9", demo, mapAnswers(listOf(3, 3, 3, 3, 3, 2, 2, 1, 2)))
        assertNotNull(severeWithItem9)
        assertEquals(22, severeWithItem9!!.rawScore)
        assertTrue(severeWithItem9.hasCriticalRiskAlert)
        assertTrue(severeWithItem9.isClinicallySignificant)
    }

    @Test
    fun gad7_cutoffs_are_accurate() {
        val mild = ValidatedScalesEngine.score("GAD-7", demo, mapAnswers(listOf(1, 1, 1, 1, 1, 0, 0)))
        assertNotNull(mild)
        assertEquals(5, mild!!.rawScore)

        val severe = ValidatedScalesEngine.score("GAD-7", demo, mapAnswers(List(7) { 3 }))
        assertNotNull(severe)
        assertEquals(21, severe!!.rawScore)
        assertTrue(severe.isClinicallySignificant)
    }

    @Test
    fun cssrs_flags_high_risk_when_plan_or_intent_present() {
        val noRisk = ValidatedScalesEngine.score("C-SSRS", demo, mapAnswers(List(6) { 0 }))
        assertNotNull(noRisk)
        assertFalse(noRisk!!.hasCriticalRiskAlert)

        val highRisk = ValidatedScalesEngine.score("C-SSRS", demo, mapAnswers(listOf(1, 1, 1, 1, 1, 0)))
        assertNotNull(highRisk)
        assertTrue(highRisk!!.hasCriticalRiskAlert)
    }

    @Test
    fun isi_audit_and_asrs_score_properly() {
        val isiSevere = ValidatedScalesEngine.score("ISI", demo, mapAnswers(List(7) { 4 }))
        assertNotNull(isiSevere)
        assertEquals(28, isiSevere!!.rawScore)
        assertTrue(isiSevere.isClinicallySignificant)

        val auditHigh = ValidatedScalesEngine.score("AUDIT", demo, mapAnswers(listOf(3, 3, 3, 3, 3, 3, 3, 3, 2, 2)))
        assertNotNull(auditHigh)
        assertEquals(32, auditHigh!!.rawScore)
        assertTrue(auditHigh.isClinicallySignificant)

        val asrsPositive = ValidatedScalesEngine.score("ASRS", demo, mapAnswers(listOf(3, 3, 3, 4, 4, 4)))
        assertNotNull(asrsPositive)
        assertTrue(asrsPositive!!.isClinicallySignificant)
    }
}
