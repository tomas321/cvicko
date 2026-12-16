package sk.cvicko.domain

import sk.cvicko.data.Activity
import sk.cvicko.data.Kind
import sk.cvicko.data.Muscle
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

    @Test
    fun libraryAddsCommonExercisesWithoutDuplicatesOrDeadlift() {
        val lib = Seed.libraryActivities(seed.activities.map { it.name })
        assertEquals(Seed.library.size, lib.size)
        assertTrue(lib.size in 10..40)
        assertEquals(lib.size, lib.map { it.name.lowercase() }.toSet().size)
        assertEquals(Seed.library.size, Seed.library.map { it.key }.toSet().size)
        assertTrue(lib.all { it.description.isNotBlank() && it.defaultTarget.isNotBlank() })
        assertTrue(lib.none { it.name.lowercase().contains("mŕtv") })
        // silové s opakovaniami a váhou majú prírastok, s vlastnou váhou nie
        assertTrue(lib.filter { it.kind == Kind.STRENGTH }.all { it.increment >= 0.0 })
        assertTrue(lib.filter { it.kind != Kind.STRENGTH }.all { it.increment == 0.0 })
    }

    @Test
    fun everyBuiltInActivityHasMuscles() {
        val keys = (Seed.activities + Seed.library).map { it.key }.toSet()
        assertEquals(keys, Seed.muscles.keys)
        assertTrue(Seed.muscles.values.all { it.isNotEmpty() })
        assertTrue((seed.activities + Seed.libraryActivities()).all { it.muscles.isNotEmpty() })
        assertEquals(setOf(Muscle.CORE), Seed.libraryActivities().first { it.name == "Plank (doska)" }.muscles)
    }

    @Test
    fun musclesRoundTripThroughDbFormat() {
        val m = setOf(Muscle.TRICEPS, Muscle.CHEST)
        assertEquals("chest,triceps", Muscle.format(m))
        assertEquals(m, Muscle.parse("chest,triceps"))
        assertEquals(emptySet(), Muscle.parse(""))
        assertEquals(setOf(Muscle.BACK), Muscle.parse("back,unknown"))
    }

    @Test
    fun existingInstallGetsMusclesOnlyForUntaggedBuiltIns() {
        val existing = listOf(
            Activity(name = "Goblet drep"),
            Activity(name = "Kľuky", muscles = setOf(Muscle.CORE)),
            Activity(name = "Môj cvik"),
        )
        val updated = Seed.musclesForExisting(existing, now = 42)
        assertEquals(listOf("Goblet drep"), updated.map { it.name })
        assertEquals(setOf(Muscle.QUADS, Muscle.GLUTES), updated.single().muscles)
        assertEquals(42, updated.single().updatedAt)
        assertEquals(existing[0].id, updated.single().id)
    }

    @Test
    fun existingInstallSplitsBackOnlyWhereUntouched() {
        val existing = listOf(
            Activity(name = "Zhyby na hrazde", muscles = setOf(Muscle.BACK, Muscle.BICEPS, Muscle.FOREARMS)),
            Activity(name = "Pokrčenie ramien s jednoručkami", muscles = setOf(Muscle.BACK)), // upravené používateľom
            Activity(name = "Môj príťah", muscles = setOf(Muscle.BACK)),
            Activity(name = "Kľuky", muscles = setOf(Muscle.CHEST, Muscle.TRICEPS, Muscle.SHOULDERS)),
        )
        val updated = Seed.musclesForExisting(existing, now = 42)
        assertEquals(listOf("Zhyby na hrazde"), updated.map { it.name })
        assertEquals(setOf(Muscle.LATS, Muscle.BICEPS, Muscle.FOREARMS), updated.single().muscles)
    }

    @Test
    fun everyMuscleAreaHasAtLeastThreeStrengthExercises() {
        val strength = (Seed.activities + Seed.library).filter { it.kind == Kind.STRENGTH }
        for (m in BODY_MUSCLES) {
            val names = strength.filter { m in Muscle.expand(Seed.muscles[it.key].orEmpty()) }.map { it.name }
            assertTrue(names.size >= 3, "${m.label}: $names")
        }
    }

    @Test
    fun noBuiltInUsesWholeBack() {
        assertTrue(Seed.muscles.values.none { Muscle.BACK in it })
    }

    @Test
    fun librarySkipsActivitiesTheUserAlreadyHas() {
        val lib = Seed.libraryActivities(listOf("kľuky", " Beh ", "Môj cvik"))
        assertEquals(Seed.library.size - 2, lib.size)
        assertTrue(lib.none { it.name == "Kľuky" || it.name == "Beh" })
    }
}
