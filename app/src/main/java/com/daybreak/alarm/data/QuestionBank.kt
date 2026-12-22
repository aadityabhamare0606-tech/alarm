package com.daybreak.alarm.data

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import kotlin.random.Random

data class Question(
    val id: Int,
    val category: String,
    val text: String,
    val options: List<String>,
    val answer: Int,
    val fact: String,
    val level: Int,
)

/** Day 1 of the shared Daily Question. Everyone in the world gets the same question per date. */
private val DAILY_EPOCH: Long = LocalDate.of(2026, 12, 1).toEpochDay()

fun dailyNumber(day: Long): Long = (day - DAILY_EPOCH + 1).coerceAtLeast(1)

class QuestionBank(private val context: Context) {

    private val all: List<Question> by lazy { load() }

    private fun load(): List<Question> = runCatching {
        val text = context.assets.open("questions.json").bufferedReader().use { it.readText() }
        val arr = JSONArray(text)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val opts = o.getJSONArray("o")
            Question(
                id = o.getInt("id"),
                category = o.getString("c"),
                text = o.getString("q"),
                options = (0 until opts.length()).map { opts.getString(it) },
                answer = o.getInt("a"),
                fact = o.optString("f", ""),
                level = o.optInt("l", 1),
            )
        }
    }.getOrDefault(emptyList())

    /** Same question for every user on the same date (ignores topic filters on purpose). */
    fun daily(day: Long): Question? {
        if (all.isEmpty()) return null
        val idx = Math.floorMod(day * 7919L + 13L, all.size.toLong()).toInt()
        return all[idx]
    }

    fun random(categories: Set<String>, level: Int, exclude: Set<Int>): Question? {
        val pool = all.filter { it.category in categories && it.id !in exclude && it.level <= level + 1 }
            .ifEmpty { all.filter { it.id !in exclude } }
            .ifEmpty { all }
        return pool.randomOrNull()
    }
}

/** Generated arithmetic missions. Level 0 easy, 1 normal, 2 hard. */
object MathMission {
    fun make(level: Int, rnd: Random = Random.Default): Question {
        val (text, ans) = when (level) {
            0 -> {
                val a = rnd.nextInt(11, 50); val b = rnd.nextInt(11, 50)
                "$a + $b" to (a + b)
            }
            1 -> {
                val a = rnd.nextInt(6, 13); val b = rnd.nextInt(6, 13); val c = rnd.nextInt(5, 40)
                "$a × $b + $c" to (a * b + c)
            }
            else -> {
                val a = rnd.nextInt(12, 25); val b = rnd.nextInt(6, 13); val c = rnd.nextInt(10, 60)
                "$a × $b − $c" to (a * b - c)
            }
        }
        val options = linkedSetOf(ans)
        val offsets = listOf(1, -1, 2, -2, 10, -10, 9, 11, -9, 3)
        for (o in offsets.shuffled(rnd)) {
            if (options.size == 4) break
            options.add(ans + o)
        }
        val list = options.toList().shuffled(rnd)
        return Question(
            id = -1 - rnd.nextInt(1_000_000),
            category = "math",
            text = "$text = ?",
            options = list.map { it.toString() },
            answer = list.indexOf(ans),
            fact = "",
            level = level,
        )
    }
}
