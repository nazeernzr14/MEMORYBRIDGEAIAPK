package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

enum class GameDifficulty(
    val label: String,
    val gentleHint: String
) {
    EASY("Gentle", "Relaxed pace with fewer items"),
    MEDIUM("Balanced", "Moderate challenge with friendly hints"),
    HARD("Challenging", "Extra items for deeper focus");

    companion object {
        fun fromWire(value: String?): GameDifficulty =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: EASY
    }
}

enum class GameCompletionStatus(val label: String) {
    COMPLETED("Completed"),
    IN_PROGRESS("In Progress"),
    STOPPED("Paused Early");

    companion object {
        fun fromWire(value: String?): GameCompletionStatus =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: COMPLETED
    }
}

enum class GameId(
    val id: String,
    val gameName: String,
    val shortTitle: String,
    val description: String,
    val category: String,
    val iconKey: String,
    val instructions: String
) {
    MEMORY_CARD_MATCHING(
        id = "memory_card_matching",
        gameName = "Memory Card Matching",
        shortTitle = "Memory Cards",
        description = "Flip two cards at a time to find matching everyday pictures.",
        category = "Memory",
        iconKey = "memory_cards",
        instructions = "Tap any two face-down cards to turn them over. When two pictures match, they stay open. Take your time and find every pair."
    ),
    PICTURE_RECOGNITION(
        id = "picture_recognition",
        gameName = "Picture Recognition",
        shortTitle = "Picture Quiz",
        description = "Spot familiar everyday objects from clear pictures and friendly choices.",
        category = "Recognition",
        iconKey = "picture_recognition",
        instructions = "Look at the picture prompt or name shown at the top, then tap the matching everyday object below. Every try helps keep your mind active."
    ),
    NUMBER_SEQUENCE(
        id = "number_sequence",
        gameName = "Number Sequence",
        shortTitle = "Numbers",
        description = "Find the next number in calm, step-by-step number sequences.",
        category = "Logic",
        iconKey = "number_sequence",
        instructions = "Look at the order of numbers and pick which number comes next. Tap Hint anytime if you would like a gentle clue."
    ),
    WORD_PUZZLE(
        id = "word_puzzle",
        gameName = "Word Puzzle",
        shortTitle = "Word Puzzle",
        description = "Arrange friendly letter tiles to spell familiar everyday words.",
        category = "Language",
        iconKey = "word_puzzle",
        instructions = "Tap the scrambled letter tiles in order to spell a familiar word. Tap a placed letter to move it back, or use Hint whenever you like."
    ),
    JIGSAW_PUZZLE(
        id = "jigsaw_puzzle",
        gameName = "Jigsaw Puzzle",
        shortTitle = "Jigsaw",
        description = "Swap photo pieces to restore calm garden and tea-table scenes.",
        category = "Visual",
        iconKey = "jigsaw_puzzle",
        instructions = "Tap one puzzle tile and then tap another tile to swap their places. Use Preview anytime to peek at the finished photograph."
    ),
    FIND_THE_DIFFERENCE(
        id = "find_the_difference",
        gameName = "Find the Difference",
        shortTitle = "Differences",
        description = "Compare two warm illustrations and tap the small differences between them.",
        category = "Attention",
        iconKey = "find_difference",
        instructions = "Look closely at the top and bottom scenes. Tap anywhere you spot a difference on either picture. Tap Hint for a gentle spotlight."
    ),
    COMPLETE_THE_PATTERN(
        id = "complete_the_pattern",
        gameName = "Complete the Pattern",
        shortTitle = "Patterns",
        description = "Look at visual and number patterns and pick the missing piece.",
        category = "Reasoning",
        iconKey = "complete_pattern",
        instructions = "Follow the repeating colors, icons, or numbers from left to right and tap the option that fits into the empty box."
    ),
    REMEMBER_THE_OBJECTS(
        id = "remember_the_objects",
        gameName = "Remember the Objects",
        shortTitle = "Recall Objects",
        description = "Study a set of familiar objects at your own pace, then recall them.",
        category = "Recall",
        iconKey = "remember_objects",
        instructions = "Take as long as you need to look at the objects shown. When you feel ready, tap Hide Objects and select the ones you remember."
    ),
    FAMILY_PHOTO_QUIZ(
        id = "family_photo_quiz",
        gameName = "Family Photo Quiz",
        shortTitle = "Family Quiz",
        description = "Reconnect with your saved Memory Book photos and Important People.",
        category = "Personal",
        iconKey = "family_quiz",
        instructions = "View a photo or prompt from your Memory Book and Important People, and choose the matching name, relationship, or place."
    ),
    DAILY_BRAIN_CHALLENGE(
        id = "daily_brain_challenge",
        gameName = "Daily Brain Challenge",
        shortTitle = "Daily Challenge",
        description = "Today's gentle 3-part mix of numbers, words, patterns, and recall.",
        category = "Daily Mix",
        iconKey = "daily_challenge",
        instructions = "Complete 3 short, friendly mini-activities selected fresh for today. Move at your own comfortable pace."
    );

    companion object {
        fun fromId(id: String?): GameId? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

        val standardGames: List<GameId>
            get() = entries.filter { it != DAILY_BRAIN_CHALLENGE }
    }
}

@Keep
@IgnoreExtraProperties
data class GameCatalogItem(
    @DocumentId
    val gameId: String = "",
    val gameName: String = "",
    val description: String = "",
    val category: String = "",
    val difficultyLevels: List<String> = listOf("EASY", "MEDIUM", "HARD"),
    val iconKey: String = "",
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val isActive: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class GameSession(
    @DocumentId
    val sessionId: String = "",
    val patientUid: String = "",
    val gameId: String = "",
    val gameName: String = "",
    val difficulty: String = GameDifficulty.EASY.name,
    val score: Int = 0,
    val maxScore: Int = 100,
    val attempts: Int = 0,
    val durationSeconds: Int = 0,
    val completionStatus: String = GameCompletionStatus.COMPLETED.name,
    val playedAt: Long = 0L,
    val dateKey: String = "",
    val updatedAt: Long = 0L
) {
    val difficultyEnum: GameDifficulty
        get() = GameDifficulty.fromWire(difficulty)

    val statusEnum: GameCompletionStatus
        get() = GameCompletionStatus.fromWire(completionStatus)

    val gameEnum: GameId?
        get() = GameId.fromId(gameId)
}

@Keep
@IgnoreExtraProperties
data class GamePreferences(
    @DocumentId
    val patientUid: String = "",
    val favouriteGameIds: List<String> = emptyList(),
    val preferredDifficulty: String = GameDifficulty.EASY.name,
    val shareProgressWithCaregivers: Boolean = true,
    val updatedAt: Long = 0L
) {
    val preferredDifficultyEnum: GameDifficulty
        get() = GameDifficulty.fromWire(preferredDifficulty)
}

data class DailyGameActivityPoint(
    val dateKey: String,
    val shortDayLabel: String,
    val sessionsCount: Int,
    val completedCount: Int
)

data class GamePlayCount(
    val gameId: GameId,
    val plays: Int,
    val bestScore: Int
)

data class GameProgressSummary(
    val todayDateKey: String = "",
    val dailySessionsCount: Int = 0,
    val dailyCompletedCount: Int = 0,
    val dailyChallengeCompletedToday: Boolean = false,
    val weeklySessionsCount: Int = 0,
    val weeklyCompletedCount: Int = 0,
    val totalGamesPlayed: Int = 0,
    val totalGamesCompleted: Int = 0,
    val totalMinutesPlayed: Int = 0,
    val activeDaysThisWeek: Int = 0,
    val sevenDayActivity: List<DailyGameActivityPoint> = emptyList(),
    val mostPlayedGames: List<GamePlayCount> = emptyList(),
    val difficultyCounts: Map<GameDifficulty, Int> = emptyMap(),
    val recentlyPlayedGameIds: List<GameId> = emptyList()
)

data class GameResultPayload(
    val sessionId: String,
    val gameId: GameId,
    val difficulty: GameDifficulty,
    val score: Int,
    val maxScore: Int,
    val attempts: Int,
    val durationSeconds: Int,
    val completionStatus: GameCompletionStatus
)
