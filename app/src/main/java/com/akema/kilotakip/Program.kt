package com.akema.kilotakip

/** Set ve tekrar sayıları programın önerisi, uygulamada değişmez; yapılan kilo ve tekrar ayrıca kaydedilir. */
data class Exercise(
    val name: String,
    val sets: Int,
    val reps: String,
    val note: String,
    val superset: Boolean = false,
) {
    val label: String
        get() = listOfNotNull("$sets set × $reps tekrar", note, if (superset) "Süper set" else null)
            .joinToString(" · ")

    val repLow: Int get() = reps.substringBefore('-').toInt()
    val repHigh: Int get() = reps.substringAfter('-').toInt()

    /** Set bittiğinde yapılabilecek tekrar sayısının hedefi: RIR1 = 1, Failure = 0. */
    val rir: IntRange get() = (if ("Failure" in note) 0 else 1)..(if ("RIR1" in note) 1 else 0)
}

/** Haftanın gününe bağlı değil; hafta içinde herhangi bir gün yapılabilir. */
data class Workout(val name: String, val focus: String, val exercises: List<Exercise>) {
    val letter: String get() = name.takeLast(1)
}

const val WEEKLY_TARGET = 4

/** Kilo düğmelerinin ve "kiloyu artır" önerisinin adımı. */
const val STEP = 2.5

/** Kardiyonun atlanan hareketler arasındaki adı. */
const val CARDIO = "Kardiyo"

/** Boy girilene kadar kullanılan değer. */
const val HEIGHT_CM = 172.0

// Ağırlık çalışan, fit bir erkek için yaklaşık hedefler: BMI 24 ve bel/boy oranı 0.47 (170 cm → 69 kg, 80 cm).
const val IDEAL_BMI = 24.0
const val IDEAL_WAIST_RATIO = 0.47

/** Haftalık set sayımı için kas grupları; her hareket tek gruba yazılır. */
val MUSCLES = listOf(
    "Göğüs" to setOf("Plate Loaded Chest Press", "Smith Machine Low Incline Press", "Chest Fly Machine"),
    "Sırt" to setOf("Lat Pulldown", "Plate Loaded Wide Grip Row", "Cable Row"),
    "Omuz" to setOf("Shoulder Press Machine", "Lateral Raise", "Cable Rear Delt Fly"),
    "Ön kol" to setOf("Incline Dumbbell Curl", "Cable Curl", "Hammer Curl", "Reverse Barbell Curl"),
    "Arka kol" to setOf("Triceps Pushdown", "Overhead Rope Extension"),
)

val PROGRAM = listOf(
    Workout(
        "Antrenman A", "Göğüs · Omuz · Arka kol", listOf(
            Exercise("Plate Loaded Chest Press", 2, "5-6", "RIR1"),
            Exercise("Smith Machine Low Incline Press", 2, "5-6", "RIR1"),
            Exercise("Chest Fly Machine", 1, "6-8", "Failure"),
            Exercise("Shoulder Press Machine", 2, "6-8", "RIR1"),
            Exercise("Lateral Raise", 3, "8-10", "Failure"),
            Exercise("Triceps Pushdown", 2, "6-8", "Failure"),
            Exercise("Overhead Rope Extension", 2, "8-10", "Failure"),
        )
    ),
    Workout(
        "Antrenman B", "Sırt · Ön kol", listOf(
            Exercise("Lat Pulldown", 2, "6-8", "RIR1-Failure"),
            Exercise("Plate Loaded Wide Grip Row", 3, "6-8", "RIR1-Failure"),
            Exercise("Cable Row", 1, "8-10", "Failure"),
            Exercise("Incline Dumbbell Curl", 2, "6-8", "Failure"),
            Exercise("Cable Curl", 2, "6-8", "Failure"),
            Exercise("Hammer Curl", 2, "8-10", "Failure", superset = true),
            Exercise("Reverse Barbell Curl", 2, "8-10", "Failure", superset = true),
        )
    ),
    Workout(
        "Antrenman C", "Omuz · Göğüs · Arka kol", listOf(
            Exercise("Shoulder Press Machine", 2, "6-8", "RIR1"),
            Exercise("Lateral Raise", 3, "8-10", "Failure"),
            Exercise("Smith Machine Low Incline Press", 2, "5-6", "RIR1"),
            Exercise("Chest Fly Machine", 2, "6-8", "Failure"),
            Exercise("Cable Rear Delt Fly", 2, "8-10", "Failure"),
            Exercise("Triceps Pushdown", 2, "6-8", "Failure"),
            Exercise("Overhead Rope Extension", 2, "8-10", "Failure"),
        )
    ),
    Workout(
        "Antrenman D", "Sırt · Ön kol", listOf(
            Exercise("Plate Loaded Wide Grip Row", 3, "6-8", "RIR1-Failure"),
            Exercise("Lat Pulldown", 3, "6-8", "RIR1-Failure"),
            Exercise("Cable Curl", 2, "6-8", "Failure"),
            Exercise("Hammer Curl", 2, "8-10", "Failure", superset = true),
            Exercise("Reverse Barbell Curl", 2, "8-10", "Failure", superset = true),
        )
    ),
)
