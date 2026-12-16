package sk.cvicko.ui

import sk.cvicko.data.Muscle

/**
 * Jednoduchá postava z oválov a zaoblených obdĺžnikov v súradniciach 100 × 200
 * (x zľava, y zhora). Žiadne detaily, len aby bolo jasné, ktorá partia je kde.
 */
data class BodyShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val oval: Boolean = false,
    /** null = obrys postavy (hlava, ruky, chodidlá…), inak plocha partie. */
    val muscle: Muscle? = null,
)

const val BODY_W = 100f
const val BODY_H = 200f

private fun mirror(s: BodyShape) = s.copy(left = BODY_W - s.right, right = BODY_W - s.left)

/** Ľavý tvar a jeho zrkadlový obraz napravo. */
private fun pair(s: BodyShape) = listOf(s, mirror(s))

/** Obrys je rovnaký spredu aj zozadu. */
val BODY_OUTLINE: List<BodyShape> = listOf(
    BodyShape(39f, 4f, 61f, 28f, oval = true), // hlava
    BodyShape(45f, 25f, 55f, 34f), // krk
    BodyShape(29f, 31f, 71f, 100f), // trup
    BodyShape(31f, 94f, 69f, 114f), // panva
) + pair(BodyShape(17f, 34f, 30f, 76f)) + // nadlaktie
    pair(BodyShape(13f, 74f, 26f, 114f)) + // predlaktie
    pair(BodyShape(12f, 112f, 25f, 126f, oval = true)) + // dlaň
    pair(BodyShape(31f, 106f, 49.5f, 156f)) + // stehno
    pair(BodyShape(33f, 152f, 48f, 190f)) + // predkolenie
    pair(BodyShape(32f, 186f, 47f, 196f, oval = true)) // chodidlo

/** Predné a bočné ramená sú spredu, zadné ramená zozadu (časť chrbta). */
val BODY_FRONT: List<BodyShape> =
    pair(BodyShape(20f, 31f, 36f, 47f, oval = true, muscle = Muscle.SHOULDERS)) +
        pair(BodyShape(35f, 38f, 49f, 56f, muscle = Muscle.CHEST)) +
        pair(BodyShape(19f, 48f, 28.5f, 73f, oval = true, muscle = Muscle.BICEPS)) +
        pair(BodyShape(15f, 78f, 24.5f, 110f, oval = true, muscle = Muscle.FOREARMS)) +
        listOf(BodyShape(38f, 59f, 62f, 96f, muscle = Muscle.CORE)) +
        pair(BodyShape(33f, 112f, 48f, 151f, oval = true, muscle = Muscle.QUADS))

val BODY_BACK: List<BodyShape> =
    pair(BodyShape(20f, 31f, 36f, 47f, oval = true, muscle = Muscle.REAR_DELTS)) +
        listOf(BodyShape(37f, 34f, 63f, 52f, muscle = Muscle.TRAPS)) +
        pair(BodyShape(31f, 51f, 49f, 80f, oval = true, muscle = Muscle.LATS)) +
        listOf(BodyShape(42f, 78f, 58f, 92f, muscle = Muscle.LOWER_BACK)) +
        pair(BodyShape(19f, 48f, 28.5f, 73f, oval = true, muscle = Muscle.TRICEPS)) +
        pair(BodyShape(15f, 78f, 24.5f, 110f, oval = true, muscle = Muscle.FOREARMS)) +
        pair(BodyShape(32f, 95f, 49f, 116f, oval = true, muscle = Muscle.GLUTES)) +
        pair(BodyShape(33f, 118f, 48f, 152f, oval = true, muscle = Muscle.HAMSTRINGS)) +
        pair(BodyShape(34f, 156f, 47f, 184f, oval = true, muscle = Muscle.CALVES))
