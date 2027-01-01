package com.example.clinical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class NexusCoreUnitTest {

    @Test
    fun crisisDetectorMatchesAllSixLanguages() {
        assertTrue(CrisisSupportHelper.containsCrisisSignal("Ya no quiero vivir más"))
        assertTrue(CrisisSupportHelper.containsCrisisSignal("I feel like I want to end my life"))
        assertTrue(CrisisSupportHelper.containsCrisisSignal("Ich will nicht mehr leben"))
        assertTrue(CrisisSupportHelper.containsCrisisSignal("Je n'ai plus envie de vivre"))
        assertTrue(CrisisSupportHelper.containsCrisisSignal("Não quero mais viver"))
        assertTrue(CrisisSupportHelper.containsCrisisSignal("Non voglio più vivere"))
    }

    @Test
    fun crisisDetectorIgnoresNormalMessages() {
        assertFalse(CrisisSupportHelper.containsCrisisSignal("Hola, hoy me siento un poco cansado del trabajo"))
        assertFalse(CrisisSupportHelper.containsCrisisSignal("Can you help me organize my study plan?"))
        assertFalse(CrisisSupportHelper.containsCrisisSignal("ok"))
    }

    @Test
    fun hotlineLookupReturnsKnownCountriesAndFallback() {
        assertEquals("024", CrisisSupportHelper.hotlineFor("ES").number)
        assertEquals("988", CrisisSupportHelper.hotlineFor("US").number)
        assertEquals("106", CrisisSupportHelper.hotlineFor("CO").number)
        assertEquals("911", CrisisSupportHelper.hotlineFor("ZZ").number)
    }

    @Test
    fun habitsStreakCountsConsecutiveDaysAccurately() {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val today = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val twoDaysAgo = fmt.format(cal.time)

        val habit = DailyHabit(
            title = "Hidratación",
            completedDates = listOf(today, yesterday, twoDaysAgo)
        )
        assertEquals(3, HabitsStore.streakDays(habit))

        val emptyHabit = DailyHabit(title = "Lectura", completedDates = emptyList())
        assertEquals(0, HabitsStore.streakDays(emptyHabit))
    }
}
