package sk.cvicko.domain

import sk.cvicko.data.Kind
import sk.cvicko.data.Seed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SeedTest {
    private val seed = Seed.build()
    private fun training(name: String) = seed.trainings.first { it.name == name }
    private fun itemsOf(name: String) = seed.items.filter { it.trainingId == training(name).id }.sortedBy { it.position }
        .map { i -> seed.activities.first { it.id == i.activityId } }

    @Test
    fun strengthTrainingsAreWeightedWithoutCoreOrDeadlift() {
        assertEquals(
            listOf("Goblet drep", "Tlak s jednoručkami na lavičke", "Hip thrust s jednoručkou",
                "Tlak jednoručiek nad hlavu v stoji", "Výpady s jednoručkami", "Francúzsky tlak s jednoručkou"),
            itemsOf("Sila A").map { it.name },
        )
        assertEquals(
            listOf("Step-up na lavičku s jednoručkami", "Príťah jednoručky v predklone jednou rukou",
                "Bulharský drep s jednoručkami", "Rozpažovanie v predklone s jednoručkami",
                "Výpony na lýtka s jednoručkami", "Bicepsový zdvih s jednoručkami"),
            itemsOf("Sila B").map { it.name },
        )
        val strength = seed.activities.filter { it.kind == Kind.STRENGTH }
        assertEquals(12, strength.size)
        assertTrue(strength.all { it.increment > 0 && it.defaultTarget == "3×8–12" })
        val banned = listOf("plank", "dead bug", "pallof", "mŕtv")
        assertTrue(seed.activities.none { a -> banned.any { a.name.lowercase().contains(it) } })
        assertTrue(seed.items.all { it.target.isEmpty() || it.target == "3×8–12" || seed.activities.first { a -> a.id == it.activityId }.kind != Kind.STRENGTH })
    }

    @Test
    fun planKeepsStrengthOnMondayAndThursday() {
        val byDay = seed.plan.associate { it.day to seed.trainings.firstOrNull { t -> t.id == it.trainingId }?.name }
        assertEquals("Sila A", byDay[0])
        assertEquals("Sila B", byDay[3])
        assertEquals(null, byDay[4])
        assertEquals(6, byDay.values.count { it != null })
    }
}
