package com.example.data

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val progressLabel: String,
    val progressFraction: Float,
    val unlocked: Boolean
)

object AchievementsEvaluator {
    fun evaluate(
        profile: PlayerProfile?,
        matches: List<MatchRecord>,
        savedThemesCount: Int,
        friendsCount: Int
    ): List<AchievementBadge> {
        val wins = profile?.wins ?: 0
        val points = profile?.points ?: 0
        val streak = profile?.winStreak ?: 0
        val total: Int = maxOf(profile?.totalMatches?.toInt() ?: 0, matches.size)
        val ultimateMatches = matches.count { GameMode.fromRaw(it.mode) == GameMode.ULTIMATE }

        return listOf(
            AchievementBadge(
                id = "first_win",
                title = "First Crown",
                description = "Win your very first Tic Tac Toe Royale match",
                progressLabel = "${wins.coerceAtMost(1)} / 1 win",
                progressFraction = (wins / 1f).coerceIn(0f, 1f),
                unlocked = wins >= 1
            ),
            AchievementBadge(
                id = "tactician_5",
                title = "Rising Tactician",
                description = "Achieve 5 total victories across any mode",
                progressLabel = "${wins.coerceAtMost(5)} / 5 wins",
                progressFraction = (wins / 5f).coerceIn(0f, 1f),
                unlocked = wins >= 5
            ),
            AchievementBadge(
                id = "champion_15",
                title = "Royal Champion",
                description = "Claim 15 total victories in the arena",
                progressLabel = "${wins.coerceAtMost(15)} / 15 wins",
                progressFraction = (wins / 15f).coerceIn(0f, 1f),
                unlocked = wins >= 15
            ),
            AchievementBadge(
                id = "streak_3",
                title = "Unstoppable Streak",
                description = "Reach a 3-game winning streak",
                progressLabel = "${streak.coerceAtMost(3)} / 3 streak",
                progressFraction = (streak / 3f).coerceIn(0f, 1f),
                unlocked = streak >= 3
            ),
            AchievementBadge(
                id = "reward_100",
                title = "VIP Collector",
                description = "Gather 100+ total VIP Rewards",
                progressLabel = "${points.coerceAtMost(100)} / 100 pts",
                progressFraction = (points / 100f).coerceIn(0f, 1f),
                unlocked = points >= 100
            ),
            AchievementBadge(
                id = "ultimate_player",
                title = "Ultimate Strategist",
                description = "Finish a 9×9 Ultimate Tic Tac Toe match",
                progressLabel = "${ultimateMatches.coerceAtMost(1)} / 1 match",
                progressFraction = (ultimateMatches / 1f).coerceIn(0f, 1f),
                unlocked = ultimateMatches >= 1
            ),
            AchievementBadge(
                id = "theme_creator",
                title = "World Designer",
                description = "Save a custom or Gemini AI-generated theme",
                progressLabel = "${savedThemesCount.coerceAtMost(1)} / 1 theme",
                progressFraction = (savedThemesCount / 1f).coerceIn(0f, 1f),
                unlocked = savedThemesCount >= 1
            ),
            AchievementBadge(
                id = "social_rival",
                title = "Social Challenger",
                description = "Connect with a real friend inside DG Royale",
                progressLabel = "${friendsCount.coerceAtMost(1)} / 1 friend",
                progressFraction = (friendsCount / 1f).coerceIn(0f, 1f),
                unlocked = friendsCount >= 1
            ),
            AchievementBadge(
                id = "veteran_10",
                title = "Arena Veteran",
                description = "Play 10 matches in DG Tic Tac Toe Royale",
                progressLabel = "${total.coerceAtMost(10)} / 10 played",
                progressFraction = (total / 10f).coerceIn(0f, 1f),
                unlocked = total >= 10
            )
        )
    }
}
