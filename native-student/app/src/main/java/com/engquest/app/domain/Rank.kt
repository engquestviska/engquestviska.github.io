package com.engquest.app.domain

/**
 * "#n of N" for one student. Uses the server's own count when it sent one (a logged-in student gets
 * only their own row); an old server sends the whole class, so the place is counted here instead.
 * Ties share a place, the same as the server.
 */
object Rank {
    fun xp(list: ActivenessList, myNo: Int): RankInfo? = list.rank ?: list.rows.firstOrNull { it.no == myNo }?.let { me ->
        RankInfo(1 + list.rows.count { it.total > me.total }, list.rows.size, list.rows.size)
    }

    fun finalScore(f: FinalScores, myNo: Int): RankInfo? = f.rank ?: counted(f.rows.map { it.no to it.calc["Final Score"]?.toDoubleOrNull() }, myNo)

    fun chapter(c: ChapterScores, myNo: Int): RankInfo? = c.rank ?: counted(c.rows.map { it.no to it.average }, myNo)

    private fun counted(scores: List<Pair<Int, Double?>>, myNo: Int): RankInfo? {
        val have = scores.mapNotNull { (no, s) -> s?.let { no to it } }
        if (scores.isEmpty()) return null
        val mine = have.firstOrNull { it.first == myNo }?.second
        return RankInfo(mine?.let { m -> 1 + have.count { it.second > m } }, have.size, scores.size)
    }
}
