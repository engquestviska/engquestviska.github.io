package com.engquest.app.domain

import kotlin.random.Random

/** The four kinds of Daily Quest. An app that does not know a kind shows no quest. */
enum class QuestGame(val id: String, val title: String) {
    PAIRS("pairs", "Match the pairs"),
    SENTENCES("sentences", "Build the sentence"),
    BATTLE("battle", "Monster battle"),
    BOSS("boss", "Boss battle"),
}

/** The first of [options] is right; the screen mixes them. */
data class QuestQuestion(val text: String, val options: List<String>) {
    val right get() = options.first()
}

/** [meaning] in Indonesian, and the English word orders that are right (most often one). */
data class QuestSentence(val meaning: String, val orders: List<List<String>>)

/** Today's quest from the server. [day] goes back with the finish, so it counts for the right day. */
data class Quest(
    val day: String,
    val game: QuestGame,
    val points: Int,
    val done: Boolean,
    val lives: Int = 0,
    val pairs: List<Pair<String, String>> = emptyList(),
    val sentences: List<QuestSentence> = emptyList(),
    val questions: List<QuestQuestion> = emptyList(),
) {
    val about get() = when (game) {
        QuestGame.PAIRS -> "Match ${pairs.size} words with their meanings."
        QuestGame.SENTENCES -> "Put the words of ${sentences.size} sentences in order."
        QuestGame.BATTLE -> "Answer ${questions.size} questions to beat the monster."
        QuestGame.BOSS -> "Answer ${questions.size} questions to beat the boss."
    }
}

/** A battle: a right answer hits the monster, a wrong one costs a life and the question comes back later. */
data class Battle(val queue: List<QuestQuestion>, val lives: Int, val total: Int) {
    val won get() = queue.isEmpty()
    val lost get() = lives <= 0 && !won
    fun hit() = copy(queue = queue.drop(1))
    fun miss() = copy(queue = queue.drop(1) + queue.first(), lives = lives - 1)

    companion object {
        fun of(q: Quest, random: Random = Random.Default) = Battle(q.questions.shuffled(random), q.lives, q.questions.size)
    }
}

/** One word of a sentence. The same word can be in it twice, so each has its own [id]. */
data class WordTile(val id: Int, val text: String)

/** Building one sentence: words move between [bank] and [placed]. */
data class SentenceBuild(val orders: List<List<String>>, val bank: List<WordTile>, val placed: List<WordTile> = emptyList()) {
    val right get() = bank.isEmpty() && placed.map { it.text } in orders

    fun move(t: WordTile) = if (t in bank) copy(bank = bank - t, placed = placed + t) else copy(bank = bank + t, placed = placed - t)

    /** Keeps the words that are right from the start and adds the next right one. */
    fun help(): SentenceBuild {
        val texts = placed.map { it.text }
        fun rightStart(order: List<String>) = order.zip(texts).takeWhile { (a, b) -> a == b }.size
        val order = orders.maxBy(::rightStart)
        val keep = placed.take(rightStart(order))
        if (keep.size == order.size) return this
        val rest = bank + placed.drop(keep.size)
        val next = rest.first { it.text == order[keep.size] }
        return copy(bank = rest - next, placed = keep + next)
    }

    companion object {
        fun of(s: QuestSentence, random: Random = Random.Default): SentenceBuild {
            val tiles = s.orders.first().mapIndexed { i, w -> WordTile(i, w) }
            // Never hand it over already solved.
            val mixed = generateSequence { tiles.shuffled(random) }.take(20).firstOrNull { t -> t.map { it.text } !in s.orders } ?: tiles.reversed()
            return SentenceBuild(s.orders, mixed)
        }
    }
}
