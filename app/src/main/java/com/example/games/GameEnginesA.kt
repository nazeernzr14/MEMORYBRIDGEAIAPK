package com.example.games

import com.example.data.model.GameDifficulty
import kotlin.random.Random

/**
 * Shared bank of 18 familiar, everyday objects used across Picture Recognition,
 * Memory Card Matching, and Remember the Objects.
 */
data class FamiliarObject(
    val id: String,
    val label: String,
    val iconKey: String,
    val categoryHint: String
)

object FamiliarObjectBank {
    val all: List<FamiliarObject> = listOf(
        FamiliarObject("teacup", "Teacup", "teacup", "Found in the kitchen for warm tea"),
        FamiliarObject("flower", "Flower", "flower", "Blooms brightly in the garden"),
        FamiliarObject("sun", "Sun", "sun", "Shines warmly in the morning sky"),
        FamiliarObject("book", "Book", "book", "Enjoyed while reading a quiet story"),
        FamiliarObject("clock", "Clock", "clock", "Helps tell the time of day"),
        FamiliarObject("house", "House", "house", "A cozy place to call home"),
        FamiliarObject("umbrella", "Umbrella", "umbrella", "Keeps you dry in gentle rain"),
        FamiliarObject("apple", "Apple", "apple", "A crisp, healthy fruit"),
        FamiliarObject("heart", "Heart", "heart", "A symbol of love and kindness"),
        FamiliarObject("star", "Star", "star", "Twinkles softly in the night sky"),
        FamiliarObject("key", "House Key", "key", "Unlocks the front door"),
        FamiliarObject("car", "Car", "car", "Used for family drives and outings"),
        FamiliarObject("music", "Music Note", "music", "Reminds us of favourite songs"),
        FamiliarObject("camera", "Camera", "camera", "Captures happy family photos"),
        FamiliarObject("lamp", "Lamp", "lamp", "Lights up a reading chair"),
        FamiliarObject("tree", "Tree", "tree", "Gives cool shade in the park"),
        FamiliarObject("phone", "Telephone", "phone", "Used to call loved ones"),
        FamiliarObject("gift", "Gift Box", "gift", "Shared on birthdays and holidays")
    )

    fun byId(id: String): FamiliarObject = all.firstOrNull { it.id == id } ?: all.first()
}

// ============================================================================
// GAME 1: MEMORY CARD MATCHING
// ============================================================================

data class MemoryCardTile(
    val tileId: Int,
    val pairKey: String,
    val label: String,
    val iconKey: String,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false
)

data class MemoryCardGameState(
    val difficulty: GameDifficulty,
    val tiles: List<MemoryCardTile>,
    val firstSelectedTileId: Int? = null,
    val secondSelectedTileId: Int? = null,
    val awaitingMismatchFlipBack: Boolean = false,
    val attempts: Int = 0,
    val matchedPairs: Int = 0,
    val totalPairs: Int = 0,
    val feedbackText: String = "Tap any two cards to find a matching pair."
) {
    val isCompleted: Boolean get() = totalPairs > 0 && matchedPairs >= totalPairs

    val gridColumns: Int
        get() = when (difficulty) {
            GameDifficulty.EASY -> 3
            GameDifficulty.MEDIUM -> 3
            GameDifficulty.HARD -> 4
        }

    fun calculateScore(): Int {
        if (totalPairs <= 0) return 0
        val base = matchedPairs * 20
        val extraTries = (attempts - totalPairs).coerceAtLeast(0)
        val bonus = (40 - extraTries * 4).coerceIn(0, 40)
        return (base + if (isCompleted) bonus else 0).coerceAtLeast(matchedPairs * 15)
    }

    val maxScore: Int get() = totalPairs * 20 + 40
}

object MemoryCardEngine {

    fun pairCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 3   // 6 cards (3x2)
        GameDifficulty.MEDIUM -> 6 // 12 cards (3x4)
        GameDifficulty.HARD -> 8   // 16 cards (4x4)
    }

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): MemoryCardGameState {
        val pairCount = pairCountFor(difficulty)
        val chosen = FamiliarObjectBank.all.shuffled(random).take(pairCount)
        val doubled = (chosen + chosen).shuffled(random)
        val tiles = doubled.mapIndexed { idx, obj ->
            MemoryCardTile(
                tileId = idx,
                pairKey = obj.id,
                label = obj.label,
                iconKey = obj.iconKey
            )
        }
        return MemoryCardGameState(
            difficulty = difficulty,
            tiles = tiles,
            totalPairs = pairCount
        )
    }

    fun clearMismatch(state: MemoryCardGameState): MemoryCardGameState {
        if (!state.awaitingMismatchFlipBack) return state
        val firstId = state.firstSelectedTileId
        val secondId = state.secondSelectedTileId
        val updated = state.tiles.map { tile ->
            if ((tile.tileId == firstId || tile.tileId == secondId) && !tile.isMatched) {
                tile.copy(isFaceUp = false)
            } else {
                tile
            }
        }
        return state.copy(
            tiles = updated,
            firstSelectedTileId = null,
            secondSelectedTileId = null,
            awaitingMismatchFlipBack = false,
            feedbackText = "Try another pair whenever you're ready."
        )
    }

    fun flipTile(state: MemoryCardGameState, tileId: Int): MemoryCardGameState {
        if (state.isCompleted) return state
        val cleanState = if (state.awaitingMismatchFlipBack) clearMismatch(state) else state
        val target = cleanState.tiles.firstOrNull { it.tileId == tileId } ?: return cleanState
        if (target.isMatched || target.isFaceUp) return cleanState

        val firstId = cleanState.firstSelectedTileId
        if (firstId == null) {
            val updatedTiles = cleanState.tiles.map {
                if (it.tileId == tileId) it.copy(isFaceUp = true) else it
            }
            return cleanState.copy(
                tiles = updatedTiles,
                firstSelectedTileId = tileId,
                feedbackText = "Now pick a second card to match ${target.label}."
            )
        }

        val firstTile = cleanState.tiles.firstOrNull { it.tileId == firstId } ?: return cleanState
        val isMatch = firstTile.pairKey == target.pairKey
        val nextAttempts = cleanState.attempts + 1

        return if (isMatch) {
            val updatedTiles = cleanState.tiles.map {
                if (it.tileId == firstId || it.tileId == tileId) {
                    it.copy(isFaceUp = true, isMatched = true)
                } else {
                    it
                }
            }
            val nextMatched = cleanState.matchedPairs + 1
            cleanState.copy(
                tiles = updatedTiles,
                firstSelectedTileId = null,
                secondSelectedTileId = null,
                awaitingMismatchFlipBack = false,
                attempts = nextAttempts,
                matchedPairs = nextMatched,
                feedbackText = if (nextMatched >= cleanState.totalPairs) {
                    "Wonderful! You matched all ${cleanState.totalPairs} pairs!"
                } else {
                    "Nice match! You found the ${target.label} pair."
                }
            )
        } else {
            val updatedTiles = cleanState.tiles.map {
                if (it.tileId == tileId) it.copy(isFaceUp = true) else it
            }
            cleanState.copy(
                tiles = updatedTiles,
                secondSelectedTileId = tileId,
                awaitingMismatchFlipBack = true,
                attempts = nextAttempts,
                feedbackText = "Not a match yet — remember where ${firstTile.label} and ${target.label} are!"
            )
        }
    }
}

// ============================================================================
// GAME 2: PICTURE RECOGNITION
// ============================================================================

data class PictureRecognitionRound(
    val target: FamiliarObject,
    val options: List<FamiliarObject>,
    val askByHint: Boolean
)

data class PictureRecognitionState(
    val difficulty: GameDifficulty,
    val rounds: List<PictureRecognitionRound>,
    val currentRoundIndex: Int = 0,
    val correctCount: Int = 0,
    val attempts: Int = 0,
    val selectedOptionId: String? = null,
    val isCurrentRoundSolved: Boolean = false,
    val feedbackText: String = "Tap the matching familiar object below."
) {
    val currentRound: PictureRecognitionRound?
        get() = rounds.getOrNull(currentRoundIndex)

    val isCompleted: Boolean
        get() = rounds.isNotEmpty() && currentRoundIndex >= rounds.size

    val score: Int get() = correctCount * 20
    val maxScore: Int get() = rounds.size * 20
}

object PictureRecognitionEngine {

    fun roundCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 5
        GameDifficulty.MEDIUM -> 6
        GameDifficulty.HARD -> 8
    }

    fun optionCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 4
        GameDifficulty.MEDIUM -> 6
        GameDifficulty.HARD -> 8
    }

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): PictureRecognitionState {
        val totalRounds = roundCountFor(difficulty)
        val optCount = optionCountFor(difficulty)
        val targets = FamiliarObjectBank.all.shuffled(random).take(totalRounds)
        val rounds = targets.mapIndexed { index, target ->
            val distractors = FamiliarObjectBank.all
                .filter { it.id != target.id }
                .shuffled(random)
                .take(optCount - 1)
            PictureRecognitionRound(
                target = target,
                options = (distractors + target).shuffled(random),
                askByHint = difficulty == GameDifficulty.HARD && index % 2 == 1
            )
        }
        return PictureRecognitionState(
            difficulty = difficulty,
            rounds = rounds
        )
    }

    fun selectOption(state: PictureRecognitionState, optionId: String): PictureRecognitionState {
        val round = state.currentRound ?: return state
        if (state.isCurrentRoundSolved) return state
        val nextAttempts = state.attempts + 1
        return if (optionId == round.target.id) {
            state.copy(
                attempts = nextAttempts,
                correctCount = state.correctCount + 1,
                selectedOptionId = optionId,
                isCurrentRoundSolved = true,
                feedbackText = "Well done! That is the ${round.target.label}."
            )
        } else {
            val picked = FamiliarObjectBank.byId(optionId)
            state.copy(
                attempts = nextAttempts,
                selectedOptionId = optionId,
                feedbackText = "That one is the ${picked.label}. Take another gentle look for ${round.target.label}."
            )
        }
    }

    fun advanceRound(state: PictureRecognitionState): PictureRecognitionState {
        if (!state.isCurrentRoundSolved) return state
        return state.copy(
            currentRoundIndex = state.currentRoundIndex + 1,
            selectedOptionId = null,
            isCurrentRoundSolved = false,
            feedbackText = "Tap the matching familiar object below."
        )
    }
}

// ============================================================================
// GAME 3: NUMBER SEQUENCE
// ============================================================================

data class NumberSequenceQuestion(
    val sequence: List<Int>,
    val answer: Int,
    val choices: List<Int>,
    val hintText: String
)

data class NumberSequenceState(
    val difficulty: GameDifficulty,
    val questions: List<NumberSequenceQuestion>,
    val currentIndex: Int = 0,
    val correctFirstTryCount: Int = 0,
    val solvedCount: Int = 0,
    val attempts: Int = 0,
    val currentQuestionHadMiss: Boolean = false,
    val showHint: Boolean = false,
    val selectedChoice: Int? = null,
    val isCurrentSolved: Boolean = false,
    val feedbackText: String = "Which number comes next in this sequence?"
) {
    val currentQuestion: NumberSequenceQuestion?
        get() = questions.getOrNull(currentIndex)

    val isCompleted: Boolean
        get() = questions.isNotEmpty() && currentIndex >= questions.size

    val score: Int get() = solvedCount * 15 + correctFirstTryCount * 5
    val maxScore: Int get() = questions.size * 20
}

object NumberSequenceEngine {

    private val easyBank: List<Triple<List<Int>, Int, String>> = listOf(
        Triple(listOf(2, 4, 6, 8), 10, "Each number increases by 2."),
        Triple(listOf(5, 10, 15, 20), 25, "Count forward by 5s."),
        Triple(listOf(10, 20, 30, 40), 50, "Count forward by 10s."),
        Triple(listOf(1, 3, 5, 7), 9, "Add 2 to each number."),
        Triple(listOf(3, 6, 9, 12), 15, "Each step adds 3."),
        Triple(listOf(20, 18, 16, 14), 12, "Each number counts down by 2."),
        Triple(listOf(4, 8, 12, 16), 20, "Count forward by 4s.")
    )

    private val mediumBank: List<Triple<List<Int>, Int, String>> = listOf(
        Triple(listOf(6, 12, 18, 24), 30, "Each number adds 6."),
        Triple(listOf(7, 14, 21, 28), 35, "Count forward by 7s."),
        Triple(listOf(50, 45, 40, 35), 30, "Subtract 5 from each number."),
        Triple(listOf(2, 5, 8, 11), 14, "Add 3 to the previous number."),
        Triple(listOf(1, 2, 4, 7, 11), 16, "The jump grows by 1 each time: +1, +2, +3, +4, +5."),
        Triple(listOf(3, 6, 12, 24), 48, "Each number doubles the one before it."),
        Triple(listOf(40, 36, 32, 28), 24, "Count down by 4 each time.")
    )

    private val hardBank: List<Triple<List<Int>, Int, String>> = listOf(
        Triple(listOf(1, 1, 2, 3, 5), 8, "Add the previous two numbers together."),
        Triple(listOf(2, 6, 12, 20, 30), 42, "The step increases by 2 each time: +4, +6, +8, +10, +12."),
        Triple(listOf(100, 91, 82, 73), 64, "Subtract 9 each step."),
        Triple(listOf(4, 9, 16, 25), 36, "These are square numbers: 2×2, 3×3, 4×4, 5×5, 6×6."),
        Triple(listOf(3, 8, 15, 24), 35, "Add +5, then +7, then +9, then +11."),
        Triple(listOf(81, 72, 63, 54), 45, "Count backwards by 9s."),
        Triple(listOf(5, 11, 23, 47), 95, "Double the number and add 1.")
    )

    fun questionCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 5
        GameDifficulty.MEDIUM -> 6
        GameDifficulty.HARD -> 6
    }

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): NumberSequenceState {
        val bank = when (difficulty) {
            GameDifficulty.EASY -> easyBank
            GameDifficulty.MEDIUM -> mediumBank
            GameDifficulty.HARD -> hardBank
        }
        val selected = bank.shuffled(random).take(questionCountFor(difficulty))
        val questions = selected.map { (seq, ans, hint) ->
            val step = (seq.last() - seq[seq.size - 2]).let { if (it == 0) 2 else kotlin.math.abs(it) }
            val distractorPool = listOf(
                ans + step,
                (ans - step).coerceAtLeast(0),
                ans + 1,
                (ans - 2).coerceAtLeast(0),
                ans + 3,
                ans + step * 2
            ).filter { it != ans && it >= 0 }.distinct()
            val choices = (distractorPool.shuffled(random).take(3) + ans).shuffled(random)
            NumberSequenceQuestion(
                sequence = seq,
                answer = ans,
                choices = choices,
                hintText = hint
            )
        }
        return NumberSequenceState(
            difficulty = difficulty,
            questions = questions
        )
    }

    fun revealHint(state: NumberSequenceState): NumberSequenceState =
        state.copy(showHint = true)

    fun selectAnswer(state: NumberSequenceState, choice: Int): NumberSequenceState {
        val q = state.currentQuestion ?: return state
        if (state.isCurrentSolved) return state
        val nextAttempts = state.attempts + 1
        return if (choice == q.answer) {
            state.copy(
                attempts = nextAttempts,
                solvedCount = state.solvedCount + 1,
                correctFirstTryCount = state.correctFirstTryCount + if (!state.currentQuestionHadMiss) 1 else 0,
                selectedChoice = choice,
                isCurrentSolved = true,
                feedbackText = "Great thinking! ${q.answer} completes the sequence."
            )
        } else {
            state.copy(
                attempts = nextAttempts,
                currentQuestionHadMiss = true,
                selectedChoice = choice,
                feedbackText = "Not quite $choice — try another choice or tap Hint for a clue."
            )
        }
    }

    fun advance(state: NumberSequenceState): NumberSequenceState {
        if (!state.isCurrentSolved) return state
        return state.copy(
            currentIndex = state.currentIndex + 1,
            currentQuestionHadMiss = false,
            showHint = false,
            selectedChoice = null,
            isCurrentSolved = false,
            feedbackText = "Which number comes next in this sequence?"
        )
    }
}

// ============================================================================
// GAME 4: WORD PUZZLE
// ============================================================================

data class WordPuzzleEntry(
    val word: String,
    val clue: String
)

data class LetterTile(
    val id: Int,
    val letter: Char
)

data class WordPuzzleState(
    val difficulty: GameDifficulty,
    val entries: List<WordPuzzleEntry>,
    val currentIndex: Int = 0,
    val availableTiles: List<LetterTile> = emptyList(),
    val placedTiles: List<LetterTile> = emptyList(),
    val attempts: Int = 0,
    val solvedCount: Int = 0,
    val revealedCount: Int = 0,
    val hintVisible: Boolean = false,
    val isCurrentSolved: Boolean = false,
    val feedbackText: String = "Tap the letters in order to spell a familiar word."
) {
    val currentEntry: WordPuzzleEntry? get() = entries.getOrNull(currentIndex)
    val isCompleted: Boolean get() = entries.isNotEmpty() && currentIndex >= entries.size
    val currentGuess: String get() = placedTiles.joinToString("") { it.letter.toString() }
    val score: Int get() = (solvedCount * 25 - revealedCount * 10).coerceAtLeast(solvedCount * 10)
    val maxScore: Int get() = entries.size * 25
}

object WordPuzzleEngine {

    private val easyWords = listOf(
        WordPuzzleEntry("HOME", "A warm place where family gathers"),
        WordPuzzleEntry("BIRD", "Sings sweetly in the morning trees"),
        WordPuzzleEntry("CAKE", "A sweet treat for birthdays"),
        WordPuzzleEntry("BOOK", "Pages filled with stories"),
        WordPuzzleEntry("STAR", "Shines softly in the night sky"),
        WordPuzzleEntry("RAIN", "Gentle drops that water the flowers"),
        WordPuzzleEntry("ROSE", "A fragrant garden flower")
    )

    private val mediumWords = listOf(
        WordPuzzleEntry("SMILE", "A friendly expression shared with loved ones"),
        WordPuzzleEntry("PLANT", "Grows green leaves in a pot or yard"),
        WordPuzzleEntry("BREAD", "Freshly baked and warm from the oven"),
        WordPuzzleEntry("CHAIR", "A comfortable place to sit and rest"),
        WordPuzzleEntry("MUSIC", "Melodies and songs we love to hear"),
        WordPuzzleEntry("HEART", "A symbol of warmth and affection"),
        WordPuzzleEntry("LIGHT", "Brightens a room in the evening")
    )

    private val hardWords = listOf(
        WordPuzzleEntry("GARDEN", "A peaceful outdoor space with flowers"),
        WordPuzzleEntry("FAMILY", "The loved ones closest to us"),
        WordPuzzleEntry("MORNING", "The fresh start of a new day"),
        WordPuzzleEntry("KITCHEN", "Where warm meals and tea are prepared"),
        WordPuzzleEntry("BLANKET", "Keeps you cozy while resting"),
        WordPuzzleEntry("WINDOW", "Lets sunshine into the house"),
        WordPuzzleEntry("FRIEND", "Someone who brings kindness and joy")
    )

    fun wordCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 4
        GameDifficulty.MEDIUM -> 5
        GameDifficulty.HARD -> 5
    }

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): WordPuzzleState {
        val pool = when (difficulty) {
            GameDifficulty.EASY -> easyWords
            GameDifficulty.MEDIUM -> mediumWords
            GameDifficulty.HARD -> hardWords
        }
        val selected = pool.shuffled(random).take(wordCountFor(difficulty))
        val firstTiles = scrambleWord(selected.first().word, random)
        return WordPuzzleState(
            difficulty = difficulty,
            entries = selected,
            availableTiles = firstTiles
        )
    }

    fun scrambleWord(word: String, random: Random = Random.Default): List<LetterTile> {
        val letters = word.toList()
        var shuffled = letters.shuffled(random)
        var tries = 0
        while (shuffled.joinToString("") == word && letters.distinct().size > 1 && tries < 10) {
            shuffled = letters.shuffled(random)
            tries++
        }
        if (shuffled.joinToString("") == word && letters.size > 1) {
            shuffled = letters.drop(1) + letters.first()
        }
        return shuffled.mapIndexed { idx, c -> LetterTile(idx, c) }
    }

    fun pickLetter(state: WordPuzzleState, tileId: Int): WordPuzzleState {
        if (state.isCurrentSolved) return state
        val entry = state.currentEntry ?: return state
        val tile = state.availableTiles.firstOrNull { it.id == tileId } ?: return state
        val nextAvailable = state.availableTiles.filterNot { it.id == tileId }
        val nextPlaced = state.placedTiles + tile
        val guess = nextPlaced.joinToString("") { it.letter.toString() }

        return if (nextPlaced.size == entry.word.length) {
            val nextAttempts = state.attempts + 1
            if (guess.equals(entry.word, ignoreCase = true)) {
                state.copy(
                    availableTiles = nextAvailable,
                    placedTiles = nextPlaced,
                    attempts = nextAttempts,
                    solvedCount = state.solvedCount + 1,
                    isCurrentSolved = true,
                    feedbackText = "Wonderful! You spelled ${entry.word}."
                )
            } else {
                state.copy(
                    availableTiles = nextAvailable,
                    placedTiles = nextPlaced,
                    attempts = nextAttempts,
                    feedbackText = "Almost there! Tap any placed letter to adjust, or tap Clear."
                )
            }
        } else {
            state.copy(
                availableTiles = nextAvailable,
                placedTiles = nextPlaced,
                feedbackText = "Keep going — choose the next letter."
            )
        }
    }

    fun removePlacedLetter(state: WordPuzzleState, tileId: Int): WordPuzzleState {
        if (state.isCurrentSolved) return state
        val tile = state.placedTiles.firstOrNull { it.id == tileId } ?: return state
        return state.copy(
            placedTiles = state.placedTiles.filterNot { it.id == tileId },
            availableTiles = state.availableTiles + tile,
            feedbackText = "Letter returned — try a new order."
        )
    }

    fun clearPlacedLetters(state: WordPuzzleState): WordPuzzleState {
        if (state.isCurrentSolved) return state
        return state.copy(
            availableTiles = (state.availableTiles + state.placedTiles).sortedBy { it.id },
            placedTiles = emptyList(),
            feedbackText = "Letters reset — take your time."
        )
    }

    fun applyHint(state: WordPuzzleState): WordPuzzleState {
        if (state.isCurrentSolved) return state
        val entry = state.currentEntry ?: return state
        // Keep correct prefix, return wrong letters, then place the next correct letter
        val allTiles = state.availableTiles + state.placedTiles
        val correctPrefix = mutableListOf<LetterTile>()
        for (i in state.placedTiles.indices) {
            if (i < entry.word.length && state.placedTiles[i].letter == entry.word[i]) {
                correctPrefix.add(state.placedTiles[i])
            } else {
                break
            }
        }
        val remaining = allTiles.filterNot { t -> correctPrefix.any { it.id == t.id } }.toMutableList()
        val nextIndex = correctPrefix.size
        if (nextIndex < entry.word.length) {
            val neededChar = entry.word[nextIndex]
            val matchTile = remaining.firstOrNull { it.letter == neededChar }
            if (matchTile != null) {
                correctPrefix.add(matchTile)
                remaining.remove(matchTile)
            }
        }
        val solvedNow = correctPrefix.joinToString("") { it.letter.toString() } == entry.word
        return state.copy(
            placedTiles = correctPrefix,
            availableTiles = remaining,
            hintVisible = true,
            solvedCount = if (solvedNow) state.solvedCount + 1 else state.solvedCount,
            isCurrentSolved = solvedNow,
            feedbackText = if (solvedNow) {
                "Nice work! The word is ${entry.word}."
            } else {
                "Clue: ${entry.clue}"
            }
        )
    }

    fun showAnswer(state: WordPuzzleState): WordPuzzleState {
        if (state.isCurrentSolved) return state
        val entry = state.currentEntry ?: return state
        val ordered = entry.word.mapIndexed { idx, ch -> LetterTile(idx, ch) }
        return state.copy(
            placedTiles = ordered,
            availableTiles = emptyList(),
            hintVisible = true,
            isCurrentSolved = true,
            revealedCount = state.revealedCount + 1,
            solvedCount = state.solvedCount + 1,
            feedbackText = "The word is ${entry.word} — ${entry.clue}."
        )
    }

    fun advance(state: WordPuzzleState, random: Random = Random.Default): WordPuzzleState {
        if (!state.isCurrentSolved) return state
        val nextIdx = state.currentIndex + 1
        val nextEntry = state.entries.getOrNull(nextIdx)
        return state.copy(
            currentIndex = nextIdx,
            availableTiles = nextEntry?.let { scrambleWord(it.word, random) } ?: emptyList(),
            placedTiles = emptyList(),
            hintVisible = false,
            isCurrentSolved = false,
            feedbackText = "Tap the letters in order to spell a familiar word."
        )
    }
}

// ============================================================================
// GAME 5: JIGSAW PUZZLE (REAL PHOTO TILES, TAP-TO-SWAP)
// ============================================================================

enum class JigsawPicture(val title: String, val subtitle: String) {
    COTTAGE_GARDEN("Sunny Cottage Garden", "Lavender, roses, and a wooden garden bench"),
    COZY_TEATIME("Warm Tea Table", "Blue ceramic teapot, strawberries, and daisies")
}

data class JigsawPuzzleState(
    val difficulty: GameDifficulty,
    val picture: JigsawPicture,
    val rows: Int,
    val cols: Int,
    /** tileOrder[slotIndex] = originalPieceIndex (solved when tileOrder[i] == i for all i) */
    val tileOrder: List<Int>,
    val selectedSlot: Int? = null,
    val moves: Int = 0,
    val showPreview: Boolean = false,
    val feedbackText: String = "Tap any two pieces to swap their places."
) {
    val totalPieces: Int get() = rows * cols
    val correctPiecesCount: Int get() = tileOrder.indices.count { tileOrder[it] == it }
    val isCompleted: Boolean get() = tileOrder.isNotEmpty() && correctPiecesCount == totalPieces

    fun calculateScore(): Int {
        val completionBase = (correctPiecesCount * 100) / totalPieces.coerceAtLeast(1)
        val efficiencyBonus = if (isCompleted) {
            (25 - (moves - totalPieces).coerceAtLeast(0) * 2).coerceIn(0, 25)
        } else 0
        return completionBase + efficiencyBonus
    }

    val maxScore: Int get() = 125
}

object JigsawPuzzleEngine {

    fun dimensionsFor(difficulty: GameDifficulty): Pair<Int, Int> = when (difficulty) {
        GameDifficulty.EASY -> 2 to 2    // 4 large pieces
        GameDifficulty.MEDIUM -> 3 to 3  // 9 pieces
        GameDifficulty.HARD -> 3 to 4    // 12 pieces
    }

    fun createGame(
        difficulty: GameDifficulty,
        picture: JigsawPicture = JigsawPicture.COTTAGE_GARDEN,
        random: Random = Random.Default
    ): JigsawPuzzleState {
        val (rows, cols) = dimensionsFor(difficulty)
        val total = rows * cols
        val solved = (0 until total).toList()
        var shuffled = solved.shuffled(random)
        var tries = 0
        while (shuffled == solved && tries < 10) {
            shuffled = solved.shuffled(random)
            tries++
        }
        if (shuffled == solved) {
            shuffled = solved.reversed()
        }
        return JigsawPuzzleState(
            difficulty = difficulty,
            picture = picture,
            rows = rows,
            cols = cols,
            tileOrder = shuffled
        )
    }

    fun tapSlot(state: JigsawPuzzleState, slotIndex: Int): JigsawPuzzleState {
        if (state.isCompleted || slotIndex !in state.tileOrder.indices) return state
        val currentlySelected = state.selectedSlot
        if (currentlySelected == null) {
            return state.copy(
                selectedSlot = slotIndex,
                feedbackText = "Piece selected — now tap another piece to swap."
            )
        }
        if (currentlySelected == slotIndex) {
            return state.copy(
                selectedSlot = null,
                feedbackText = "Selection cleared — tap any two pieces to swap."
            )
        }
        val mutable = state.tileOrder.toMutableList()
        val temp = mutable[currentlySelected]
        mutable[currentlySelected] = mutable[slotIndex]
        mutable[slotIndex] = temp

        val nextState = state.copy(
            tileOrder = mutable,
            selectedSlot = null,
            moves = state.moves + 1
        )
        return nextState.copy(
            feedbackText = if (nextState.isCompleted) {
                "Beautiful! You completed the ${state.picture.title} puzzle!"
            } else {
                "${nextState.correctPiecesCount} of ${nextState.totalPieces} pieces in place."
            }
        )
    }

    fun togglePreview(state: JigsawPuzzleState): JigsawPuzzleState =
        state.copy(showPreview = !state.showPreview)
}
