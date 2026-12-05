package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.FamilyMember
import com.example.data.model.GameCompletionStatus
import com.example.data.model.GameDifficulty
import com.example.data.model.GameId
import com.example.data.model.GameSession
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import com.example.data.model.UserRole
import com.example.data.repository.GameSessionLocalQueue
import com.example.data.repository.GamesRepository
import com.example.games.CompletePatternEngine
import com.example.games.DailyBrainChallengeEngine
import com.example.games.DifferenceSceneId
import com.example.games.FamilyPhotoQuizEngine
import com.example.games.FindDifferenceEngine
import com.example.games.JigsawPicture
import com.example.games.JigsawPuzzleEngine
import com.example.games.MemoryCardEngine
import com.example.games.NumberSequenceEngine
import com.example.games.PictureRecognitionEngine
import com.example.games.RecallStage
import com.example.games.RememberObjectsEngine
import com.example.games.WordPuzzleEngine
import com.example.navigation.MemoryBridgeRoutes
import com.example.navigation.SessionRouteGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage6GamesTest {

    @Test
    fun game1_memoryCardMatching_scalesDifficultyAndCompletes() {
        val easy = MemoryCardEngine.createGame(GameDifficulty.EASY, Random(1))
        val medium = MemoryCardEngine.createGame(GameDifficulty.MEDIUM, Random(1))
        val hard = MemoryCardEngine.createGame(GameDifficulty.HARD, Random(1))

        assertEquals(6, easy.tiles.size)
        assertEquals(12, medium.tiles.size)
        assertEquals(16, hard.tiles.size)

        var state = easy
        val groups = state.tiles.groupBy { it.pairKey }.values
        groups.forEach { pair ->
            state = MemoryCardEngine.flipTile(state, pair[0].tileId)
            state = MemoryCardEngine.flipTile(state, pair[1].tileId)
        }
        assertTrue(state.isCompleted)
        assertEquals(3, state.matchedPairs)
        assertTrue(state.calculateScore() > 0)
    }

    @Test
    fun game2_pictureRecognition_playsThroughAllRounds() {
        var state = PictureRecognitionEngine.createGame(GameDifficulty.EASY, Random(2))
        assertEquals(5, state.rounds.size)
        assertEquals(4, state.rounds.first().options.size)

        while (!state.isCompleted) {
            val targetId = state.currentRound!!.target.id
            state = PictureRecognitionEngine.selectOption(state, targetId)
            assertTrue(state.isCurrentRoundSolved)
            state = PictureRecognitionEngine.advanceRound(state)
        }
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun game3_numberSequence_supportsHintsAndFullCompletion() {
        var state = NumberSequenceEngine.createGame(GameDifficulty.MEDIUM, Random(3))
        assertEquals(6, state.questions.size)

        state = NumberSequenceEngine.revealHint(state)
        assertTrue(state.showHint)

        while (!state.isCompleted) {
            val answer = state.currentQuestion!!.answer
            state = NumberSequenceEngine.selectAnswer(state, answer)
            assertTrue(state.isCurrentSolved)
            state = NumberSequenceEngine.advance(state)
        }
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun game4_wordPuzzle_scramblesAndSolvesViaLettersOrHint() {
        var state = WordPuzzleEngine.createGame(GameDifficulty.EASY, Random(4))
        assertEquals(4, state.entries.size)
        val firstWord = state.currentEntry!!.word
        assertNotEquals(firstWord, state.availableTiles.joinToString("") { it.letter.toString() })

        // Solve first word by tapping tiles matching letters in order
        for (ch in firstWord) {
            val tile = state.availableTiles.first { it.letter == ch }
            state = WordPuzzleEngine.pickLetter(state, tile.id)
        }
        assertTrue(state.isCurrentSolved)
        state = WordPuzzleEngine.advance(state, Random(5))

        // Solve remaining via hint/showAnswer to verify both helpers
        state = WordPuzzleEngine.applyHint(state)
        assertTrue(state.hintVisible)
        state = WordPuzzleEngine.showAnswer(state)
        assertTrue(state.isCurrentSolved)
        assertTrue(state.score > 0)
    }

    @Test
    fun game5_jigsawPuzzle_scalesGridAndCompletesBySwapping() {
        val easy = JigsawPuzzleEngine.createGame(GameDifficulty.EASY, JigsawPicture.COTTAGE_GARDEN, Random(6))
        val hard = JigsawPuzzleEngine.createGame(GameDifficulty.HARD, JigsawPicture.COZY_TEATIME, Random(6))
        assertEquals(4, easy.totalPieces)
        assertEquals(12, hard.totalPieces)
        assertFalse(easy.isCompleted)

        // Toggle preview
        val previewed = JigsawPuzzleEngine.togglePreview(easy)
        assertTrue(previewed.showPreview)

        // Solve easy puzzle programmatically by swapping misplaced tiles into place
        var state = easy
        for (slot in state.tileOrder.indices) {
            val currentLocationOfTarget = state.tileOrder.indexOf(slot)
            if (currentLocationOfTarget != slot) {
                state = JigsawPuzzleEngine.tapSlot(state, slot)
                state = JigsawPuzzleEngine.tapSlot(state, currentLocationOfTarget)
            }
        }
        assertTrue(state.isCompleted)
        assertTrue(state.calculateScore() >= 100)
    }

    @Test
    fun game6_findTheDifference_hitTestingHintAndCompletion() {
        var state = FindDifferenceEngine.createGame(GameDifficulty.EASY, DifferenceSceneId.COTTAGE_GARDEN)
        assertEquals(3, state.activeDifferences.size)

        // Miss far away
        state = FindDifferenceEngine.tapNormalizedPoint(state, 0.99f, 0.99f)
        assertEquals(0, state.foundIds.size)

        // Hint highlights first unfound difference
        state = FindDifferenceEngine.revealHint(state)
        assertEquals(state.activeDifferences.first().id, state.hintedId)

        // Tap all active spots
        state.activeDifferences.forEach { spot ->
            state = FindDifferenceEngine.tapNormalizedPoint(state, spot.normalizedX, spot.normalizedY)
        }
        assertTrue(state.isCompleted)
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun game7_completeThePattern_playsThroughAllQuestions() {
        var state = CompletePatternEngine.createGame(GameDifficulty.HARD, Random(7))
        assertEquals(6, state.questions.size)

        while (!state.isCompleted) {
            val ansId = state.currentQuestion!!.answer.id
            state = CompletePatternEngine.selectOption(state, ansId)
            assertTrue(state.isCurrentSolved)
            state = CompletePatternEngine.advance(state)
        }
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun game8_rememberTheObjects_selfPacedStudyThenRecall() {
        var state = RememberObjectsEngine.createGame(GameDifficulty.EASY, Random(8))
        assertEquals(RecallStage.STUDY, state.stage)
        assertEquals(3, state.targetObjects.size)

        state = RememberObjectsEngine.beginRecall(state)
        assertEquals(RecallStage.RECALL, state.stage)

        state.targetObjects.forEach { obj ->
            state = RememberObjectsEngine.toggleSelection(state, obj.id)
        }
        state = RememberObjectsEngine.submitRecall(state)
        assertTrue(state.isCompleted)
        assertEquals(3, state.correctRecalledCount)
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun game9_familyPhotoQuiz_usesPersonalDataWhenAvailableAndFallsBackCleanly() {
        // Fallback practice mode when patient has no saved memories/people
        val practice = FamilyPhotoQuizEngine.createGame(
            difficulty = GameDifficulty.EASY,
            memories = emptyList(),
            familyMembers = emptyList(),
            random = Random(9)
        )
        assertFalse(practice.isUsingPersonalData)
        assertTrue(practice.questions.isNotEmpty())

        // Personal mode using Memory Book & Important People
        val sampleMemories = listOf(
            MemoryItem(
                id = "m1",
                title = "Lake Picnic",
                description = "Warm afternoon by the water",
                location = "Mirror Lake"
            )
        )
        val samplePeople = listOf(
            FamilyMember(
                id = "p1",
                name = "Clara",
                relationship = RelationshipCategory.DAUGHTER.value,
                description = "Visits every Sunday"
            )
        )
        var personal = FamilyPhotoQuizEngine.createGame(
            difficulty = GameDifficulty.MEDIUM,
            memories = sampleMemories,
            familyMembers = samplePeople,
            random = Random(10)
        )
        assertTrue(personal.isUsingPersonalData)
        while (!personal.isCompleted) {
            val answer = personal.currentQuestion!!.correctAnswer
            personal = FamilyPhotoQuizEngine.selectAnswer(personal, answer)
            personal = FamilyPhotoQuizEngine.advance(personal)
        }
        assertEquals(personal.maxScore, personal.score)
    }

    @Test
    fun game10_dailyBrainChallenge_deterministicPerDateAndCompletes3Steps() {
        val runA = DailyBrainChallengeEngine.createForDate("2026-12-05", GameDifficulty.EASY)
        val runB = DailyBrainChallengeEngine.createForDate("2026-12-05", GameDifficulty.EASY)
        assertEquals(3, runA.steps.size)
        assertEquals(runA.steps.map { it.correctAnswer }, runB.steps.map { it.correctAnswer })

        var state = runA
        while (!state.isCompleted) {
            val ans = state.currentStep!!.correctAnswer
            state = DailyBrainChallengeEngine.selectChoice(state, ans)
            assertTrue(state.isCurrentSolved)
            state = DailyBrainChallengeEngine.advance(state)
        }
        assertEquals(state.maxScore, state.score)
    }

    @Test
    fun offlineQueueAndProgressSummary_deduplicateSessionsAndTrackMetrics() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val queue = GameSessionLocalQueue(context)
        val now = System.currentTimeMillis()
        val todayKey = GamesRepository.dateKeyFromMillis(now)

        val session1 = GameSession(
            sessionId = "sess_unique_1",
            patientUid = "patient_test_1",
            gameId = GameId.DAILY_BRAIN_CHALLENGE.id,
            gameName = GameId.DAILY_BRAIN_CHALLENGE.gameName,
            difficulty = GameDifficulty.EASY.name,
            score = 120,
            maxScore = 120,
            attempts = 3,
            durationSeconds = 95,
            completionStatus = GameCompletionStatus.COMPLETED.name,
            playedAt = now,
            dateKey = todayKey,
            updatedAt = now
        )

        // Enqueue same sessionId twice -> must deduplicate to 1 entry
        queue.enqueue(session1)
        queue.enqueue(session1.copy(score = 120))
        val pending = queue.getPendingForPatient("patient_test_1")
        assertEquals(1, pending.size)

        // Merging cloud + pending with same sessionId must also deduplicate
        val merged = GamesRepository.mergeCloudAndPendingSessions(listOf(session1), pending)
        assertEquals(1, merged.size)

        val summary = GamesRepository.computeProgressSummary(merged, nowMillis = now)
        assertEquals(1, summary.dailySessionsCount)
        assertEquals(1, summary.weeklySessionsCount)
        assertEquals(1, summary.totalGamesPlayed)
        assertEquals(1, summary.totalGamesCompleted)
        assertTrue(summary.dailyChallengeCompletedToday)
        assertEquals(7, summary.sevenDayActivity.size)
        assertEquals(1, summary.activeDaysThisWeek)

        // Clean up queue
        queue.remove("sess_unique_1")
        assertTrue(queue.getPendingForPatient("patient_test_1").isEmpty())
    }

    @Test
    fun sessionRouteGuard_enforcesRoleIsolationForGamesRoutes() {
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.PATIENT_GAMES))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.PATIENT, MemoryBridgeRoutes.CAREGIVER_GAMES))
        assertTrue(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.CAREGIVER_GAMES))
        assertFalse(SessionRouteGuard.canAccessRoute(UserRole.CAREGIVER, MemoryBridgeRoutes.PATIENT_GAMES))
        assertFalse(SessionRouteGuard.canAccessRoute(null, MemoryBridgeRoutes.PATIENT_GAMES))
    }
}
