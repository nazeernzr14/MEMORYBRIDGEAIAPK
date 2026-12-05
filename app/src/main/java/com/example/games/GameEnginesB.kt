package com.example.games

import com.example.data.model.FamilyMember
import com.example.data.model.GameDifficulty
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import kotlin.math.hypot
import kotlin.random.Random

// ============================================================================
// GAME 6: FIND THE DIFFERENCE (CUSTOM CANVAS DUAL SCENES)
// ============================================================================

enum class DifferenceSceneId(val title: String, val subtitle: String) {
    COTTAGE_GARDEN("Sunny Cottage Garden", "Compare the cozy garden cottage and sky"),
    COZY_LIVING_ROOM("Warm Living Room", "Compare the armchair, lamp, window, and wall clock"),
    MORNING_LAKESIDE("Peaceful Lakeside", "Compare the sailboat, sun, pine trees, and birds")
}

data class SceneDifferenceSpot(
    val id: String,
    val label: String,
    val normalizedX: Float, // 0f..1f
    val normalizedY: Float, // 0f..1f
    val hitRadius: Float = 0.13f
)

data class FindDifferenceState(
    val difficulty: GameDifficulty,
    val scene: DifferenceSceneId,
    val activeDifferences: List<SceneDifferenceSpot>,
    val foundIds: Set<String> = emptySet(),
    val hintedId: String? = null,
    val attempts: Int = 0,
    val feedbackText: String = "Tap any difference you spot on either picture."
) {
    val isCompleted: Boolean
        get() = activeDifferences.isNotEmpty() && foundIds.size >= activeDifferences.size

    val score: Int
        get() = foundIds.size * 25 + if (isCompleted) 25 else 0

    val maxScore: Int
        get() = activeDifferences.size * 25 + 25
}

object FindDifferenceEngine {

    private val sceneSpots: Map<DifferenceSceneId, List<SceneDifferenceSpot>> = mapOf(
        DifferenceSceneId.COTTAGE_GARDEN to listOf(
            SceneDifferenceSpot("sun_color", "Warm Sun in the Sky", 0.16f, 0.20f),
            SceneDifferenceSpot("chimney_smoke", "Cottage Chimney Cloud", 0.68f, 0.18f),
            SceneDifferenceSpot("door_color", "Front Cottage Door", 0.50f, 0.66f),
            SceneDifferenceSpot("red_flower", "Garden Flower Bed", 0.24f, 0.80f),
            SceneDifferenceSpot("extra_bird", "Songbird by the Roof", 0.84f, 0.30f)
        ),
        DifferenceSceneId.COZY_LIVING_ROOM to listOf(
            SceneDifferenceSpot("window_star", "Bright Window View", 0.22f, 0.28f),
            SceneDifferenceSpot("wall_clock", "Wall Clock Face", 0.56f, 0.24f),
            SceneDifferenceSpot("lamp_shade", "Reading Lamp Shade", 0.82f, 0.42f),
            SceneDifferenceSpot("rug_stripe", "Woven Floor Rug", 0.48f, 0.82f),
            SceneDifferenceSpot("cushion_color", "Armchair Cushion", 0.28f, 0.66f)
        ),
        DifferenceSceneId.MORNING_LAKESIDE to listOf(
            SceneDifferenceSpot("sun_rays", "Morning Sun", 0.82f, 0.20f),
            SceneDifferenceSpot("boat_flag", "Sailboat Flag", 0.46f, 0.48f),
            SceneDifferenceSpot("pine_tree", "Pine Tree on Shore", 0.16f, 0.56f),
            SceneDifferenceSpot("lake_duck", "Duck on the Water", 0.74f, 0.78f),
            SceneDifferenceSpot("cloud_puff", "Floating Cloud", 0.30f, 0.20f)
        )
    )

    fun differenceCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 3
        GameDifficulty.MEDIUM -> 4
        GameDifficulty.HARD -> 5
    }

    fun createGame(
        difficulty: GameDifficulty,
        scene: DifferenceSceneId = DifferenceSceneId.COTTAGE_GARDEN
    ): FindDifferenceState {
        val spots = sceneSpots[scene].orEmpty().take(differenceCountFor(difficulty))
        return FindDifferenceState(
            difficulty = difficulty,
            scene = scene,
            activeDifferences = spots
        )
    }

    fun tapNormalizedPoint(
        state: FindDifferenceState,
        normX: Float,
        normY: Float
    ): FindDifferenceState {
        if (state.isCompleted) return state
        val nextAttempts = state.attempts + 1
        val match = state.activeDifferences.firstOrNull { spot ->
            spot.id !in state.foundIds &&
                hypot(normX - spot.normalizedX, normY - spot.normalizedY) <= spot.hitRadius
        }
        return if (match != null) {
            val nextFound = state.foundIds + match.id
            val done = nextFound.size >= state.activeDifferences.size
            state.copy(
                foundIds = nextFound,
                hintedId = if (state.hintedId == match.id) null else state.hintedId,
                attempts = nextAttempts,
                feedbackText = if (done) {
                    "Great eye! You found all ${state.activeDifferences.size} differences!"
                } else {
                    "You spotted: ${match.label}! (${nextFound.size} of ${state.activeDifferences.size})"
                }
            )
        } else {
            state.copy(
                attempts = nextAttempts,
                feedbackText = "Those look the same — try another part of the scene or tap Hint."
            )
        }
    }

    fun revealHint(state: FindDifferenceState): FindDifferenceState {
        val remaining = state.activeDifferences.firstOrNull { it.id !in state.foundIds } ?: return state
        return state.copy(
            hintedId = remaining.id,
            feedbackText = "Gentle Hint: Look closely near the ${remaining.label}."
        )
    }
}

// ============================================================================
// GAME 7: COMPLETE THE PATTERN
// ============================================================================

data class PatternToken(
    val id: String,
    val label: String,
    val iconKey: String? = null,
    val colorKey: String = "blue"
)

data class PatternQuestion(
    val sequence: List<PatternToken>,
    val answer: PatternToken,
    val options: List<PatternToken>,
    val hintText: String
)

data class CompletePatternState(
    val difficulty: GameDifficulty,
    val questions: List<PatternQuestion>,
    val currentIndex: Int = 0,
    val solvedCount: Int = 0,
    val firstTryCount: Int = 0,
    val attempts: Int = 0,
    val currentHadMiss: Boolean = false,
    val showHint: Boolean = false,
    val selectedOptionId: String? = null,
    val isCurrentSolved: Boolean = false,
    val feedbackText: String = "Which piece completes the pattern?"
) {
    val currentQuestion: PatternQuestion? get() = questions.getOrNull(currentIndex)
    val isCompleted: Boolean get() = questions.isNotEmpty() && currentIndex >= questions.size
    val score: Int get() = solvedCount * 15 + firstTryCount * 5
    val maxScore: Int get() = questions.size * 20
}

object CompletePatternEngine {

    private val sun = PatternToken("sun", "Sun", "sun", "amber")
    private val flower = PatternToken("flower", "Flower", "flower", "rose")
    private val tree = PatternToken("tree", "Tree", "tree", "green")
    private val star = PatternToken("star", "Star", "star", "amber")
    private val heart = PatternToken("heart", "Heart", "heart", "rose")
    private val teacup = PatternToken("teacup", "Teacup", "teacup", "teal")
    private val house = PatternToken("house", "House", "house", "green")
    private val music = PatternToken("music", "Music", "music", "purple")

    private fun numToken(n: Int): PatternToken = PatternToken("n_$n", n.toString(), null, "blue")

    private fun easyQuestions(): List<PatternQuestion> = listOf(
        PatternQuestion(
            sequence = listOf(sun, flower, sun, flower, sun),
            answer = flower,
            options = listOf(flower, sun, tree, star),
            hintText = "Sun and Flower take turns one by one."
        ),
        PatternQuestion(
            sequence = listOf(heart, star, heart, star, heart),
            answer = star,
            options = listOf(heart, star, music, teacup),
            hintText = "It alternates Heart, then Star."
        ),
        PatternQuestion(
            sequence = listOf(tree, tree, flower, tree, tree),
            answer = flower,
            options = listOf(tree, flower, sun, house),
            hintText = "Two Trees are always followed by one Flower."
        ),
        PatternQuestion(
            sequence = listOf(numToken(1), numToken(2), numToken(1), numToken(2), numToken(1)),
            answer = numToken(2),
            options = listOf(numToken(1), numToken(2), numToken(3), numToken(4)),
            hintText = "The numbers repeat 1, 2, 1, 2."
        ),
        PatternQuestion(
            sequence = listOf(teacup, house, teacup, house, teacup),
            answer = house,
            options = listOf(teacup, house, star, flower),
            hintText = "Teacup and House alternate."
        )
    )

    private fun mediumQuestions(): List<PatternQuestion> = listOf(
        PatternQuestion(
            sequence = listOf(sun, flower, tree, sun, flower),
            answer = tree,
            options = listOf(sun, flower, tree, star),
            hintText = "The group of three repeats: Sun, Flower, Tree."
        ),
        PatternQuestion(
            sequence = listOf(heart, heart, star, star, heart),
            answer = heart,
            options = listOf(heart, star, flower, music),
            hintText = "Each picture appears twice in a row."
        ),
        PatternQuestion(
            sequence = listOf(numToken(2), numToken(4), numToken(6), numToken(2), numToken(4)),
            answer = numToken(6),
            options = listOf(numToken(2), numToken(4), numToken(6), numToken(8)),
            hintText = "The trio 2, 4, 6 repeats."
        ),
        PatternQuestion(
            sequence = listOf(music, teacup, house, music, teacup),
            answer = house,
            options = listOf(music, teacup, house, sun),
            hintText = "Three items repeat: Music, Teacup, House."
        ),
        PatternQuestion(
            sequence = listOf(star, sun, sun, star, sun),
            answer = sun,
            options = listOf(star, sun, tree, heart),
            hintText = "One Star is followed by two Suns."
        ),
        PatternQuestion(
            sequence = listOf(numToken(5), numToken(10), numToken(5), numToken(15), numToken(5)),
            answer = numToken(20),
            options = listOf(numToken(10), numToken(15), numToken(20), numToken(25)),
            hintText = "Every second number grows by 5: 10, 15, 20."
        )
    )

    private fun hardQuestions(): List<PatternQuestion> = listOf(
        PatternQuestion(
            sequence = listOf(sun, flower, star, flower, sun, flower),
            answer = star,
            options = listOf(sun, flower, star, tree),
            hintText = "Look at the mirror rhythm: Sun, Flower, Star, Flower, Sun, Flower..."
        ),
        PatternQuestion(
            sequence = listOf(numToken(1), numToken(2), numToken(4), numToken(1), numToken(2)),
            answer = numToken(4),
            options = listOf(numToken(2), numToken(3), numToken(4), numToken(6)),
            hintText = "The doubling trio 1, 2, 4 repeats."
        ),
        PatternQuestion(
            sequence = listOf(tree, heart, heart, tree, heart),
            answer = heart,
            options = listOf(tree, heart, star, house),
            hintText = "Every Tree is followed by two Hearts."
        ),
        PatternQuestion(
            sequence = listOf(numToken(10), numToken(9), numToken(11), numToken(10), numToken(12)),
            answer = numToken(11),
            options = listOf(numToken(10), numToken(11), numToken(13), numToken(14)),
            hintText = "The pattern goes down 1, then up 2."
        ),
        PatternQuestion(
            sequence = listOf(teacup, music, star, teacup, music),
            answer = star,
            options = listOf(teacup, music, star, flower),
            hintText = "Follow the three-step cycle: Teacup, Music, Star."
        ),
        PatternQuestion(
            sequence = listOf(numToken(3), numToken(6), numToken(12), numToken(24), numToken(48)),
            answer = numToken(96),
            options = listOf(numToken(60), numToken(72), numToken(84), numToken(96)),
            hintText = "Each number doubles the previous one."
        )
    )

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): CompletePatternState {
        val raw = when (difficulty) {
            GameDifficulty.EASY -> easyQuestions()
            GameDifficulty.MEDIUM -> mediumQuestions()
            GameDifficulty.HARD -> hardQuestions()
        }
        val questions = raw.shuffled(random).map { q ->
            q.copy(options = q.options.shuffled(random))
        }
        return CompletePatternState(
            difficulty = difficulty,
            questions = questions
        )
    }

    fun revealHint(state: CompletePatternState): CompletePatternState =
        state.copy(showHint = true)

    fun selectOption(state: CompletePatternState, optionId: String): CompletePatternState {
        val q = state.currentQuestion ?: return state
        if (state.isCurrentSolved) return state
        val nextAttempts = state.attempts + 1
        return if (optionId == q.answer.id) {
            state.copy(
                attempts = nextAttempts,
                solvedCount = state.solvedCount + 1,
                firstTryCount = state.firstTryCount + if (!state.currentHadMiss) 1 else 0,
                selectedOptionId = optionId,
                isCurrentSolved = true,
                feedbackText = "Spot on! ${q.answer.label} completes the pattern."
            )
        } else {
            state.copy(
                attempts = nextAttempts,
                currentHadMiss = true,
                selectedOptionId = optionId,
                feedbackText = "Try another choice — tap Hint anytime for a friendly clue."
            )
        }
    }

    fun advance(state: CompletePatternState): CompletePatternState {
        if (!state.isCurrentSolved) return state
        return state.copy(
            currentIndex = state.currentIndex + 1,
            currentHadMiss = false,
            showHint = false,
            selectedOptionId = null,
            isCurrentSolved = false,
            feedbackText = "Which piece completes the pattern?"
        )
    }
}

// ============================================================================
// GAME 8: REMEMBER THE OBJECTS (SELF-PACED STUDY -> RECALL)
// ============================================================================

enum class RecallStage {
    STUDY,
    RECALL,
    REVIEW
}

data class RememberObjectsState(
    val difficulty: GameDifficulty,
    val stage: RecallStage = RecallStage.STUDY,
    val targetObjects: List<FamiliarObject>,
    val recallOptions: List<FamiliarObject>,
    val selectedIds: Set<String> = emptySet(),
    val attempts: Int = 0,
    val correctRecalledCount: Int = 0,
    val feedbackText: String = "Take your time studying these objects. Tap 'Hide Objects' when you feel ready."
) {
    val isCompleted: Boolean get() = stage == RecallStage.REVIEW
    val score: Int get() = correctRecalledCount * 20
    val maxScore: Int get() = targetObjects.size * 20
}

object RememberObjectsEngine {

    fun targetCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 3
        GameDifficulty.MEDIUM -> 5
        GameDifficulty.HARD -> 7
    }

    fun distractorCountFor(difficulty: GameDifficulty): Int = when (difficulty) {
        GameDifficulty.EASY -> 3
        GameDifficulty.MEDIUM -> 5
        GameDifficulty.HARD -> 5
    }

    fun createGame(
        difficulty: GameDifficulty,
        random: Random = Random.Default
    ): RememberObjectsState {
        val shuffled = FamiliarObjectBank.all.shuffled(random)
        val targets = shuffled.take(targetCountFor(difficulty))
        val distractors = shuffled.drop(targets.size).take(distractorCountFor(difficulty))
        val pool = (targets + distractors).shuffled(random)
        return RememberObjectsState(
            difficulty = difficulty,
            stage = RecallStage.STUDY,
            targetObjects = targets,
            recallOptions = pool
        )
    }

    fun beginRecall(state: RememberObjectsState): RememberObjectsState {
        if (state.stage != RecallStage.STUDY) return state
        return state.copy(
            stage = RecallStage.RECALL,
            feedbackText = "Tap the ${state.targetObjects.size} objects you saw just now, then tap Check Answers."
        )
    }

    fun toggleSelection(state: RememberObjectsState, objectId: String): RememberObjectsState {
        if (state.stage != RecallStage.RECALL) return state
        val updated = if (objectId in state.selectedIds) {
            state.selectedIds - objectId
        } else if (state.selectedIds.size < state.targetObjects.size) {
            state.selectedIds + objectId
        } else {
            state.selectedIds
        }
        return state.copy(
            selectedIds = updated,
            feedbackText = "Selected ${updated.size} of ${state.targetObjects.size} objects."
        )
    }

    fun submitRecall(state: RememberObjectsState): RememberObjectsState {
        if (state.stage != RecallStage.RECALL) return state
        val targetIdSet = state.targetObjects.map { it.id }.toSet()
        val correctCount = state.selectedIds.count { it in targetIdSet }
        return state.copy(
            stage = RecallStage.REVIEW,
            attempts = state.attempts + 1,
            correctRecalledCount = correctCount,
            feedbackText = if (correctCount == state.targetObjects.size) {
                "Amazing memory! You remembered all ${state.targetObjects.size} objects!"
            } else {
                "You remembered $correctCount of ${state.targetObjects.size} objects. Great practice!"
            }
        )
    }
}

// ============================================================================
// GAME 9: FAMILY PHOTO QUIZ (PERSONAL MEMORIES & IMPORTANT PEOPLE)
// ============================================================================

data class FamilyQuizQuestion(
    val id: String,
    val prompt: String,
    val photoUrl: String? = null,
    val fallbackIconKey: String = "heart",
    val subtitleHint: String = "",
    val correctAnswer: String,
    val choices: List<String>,
    val isPersonalData: Boolean
)

data class FamilyPhotoQuizState(
    val difficulty: GameDifficulty,
    val questions: List<FamilyQuizQuestion>,
    val isUsingPersonalData: Boolean,
    val currentIndex: Int = 0,
    val solvedCount: Int = 0,
    val firstTryCount: Int = 0,
    val attempts: Int = 0,
    val currentHadMiss: Boolean = false,
    val selectedChoice: String? = null,
    val isCurrentSolved: Boolean = false,
    val feedbackText: String = "Choose the answer that best matches this memory."
) {
    val currentQuestion: FamilyQuizQuestion? get() = questions.getOrNull(currentIndex)
    val isCompleted: Boolean get() = questions.isNotEmpty() && currentIndex >= questions.size
    val score: Int get() = solvedCount * 20 + firstTryCount * 5
    val maxScore: Int get() = questions.size * 25
}

object FamilyPhotoQuizEngine {

    private val defaultRelationships = RelationshipCategory.entries.map { it.displayLabel }
    private val fallbackPlaceDistractors = listOf(
        "Family Home", "Sunny Park", "Lakeside Cottage", "City Museum", "Beachfront", "Grandma's Kitchen"
    )
    private val fallbackMemoryTitleDistractors = listOf(
        "Sunday Family Picnic", "Autumn Garden Walk", "Birthday Tea Celebration", "Holiday Gathering"
    )
    private val fallbackPersonDistractors = listOf(
        "A Close Neighbour", "Family Friend", "School Teacher", "Community Helper"
    )

    private val practiceQuestions: List<FamilyQuizQuestion> = listOf(
        FamilyQuizQuestion(
            id = "practice_1",
            prompt = "When family gathers around the table for birthdays and stories, what do we call this cherished occasion?",
            fallbackIconKey = "gift",
            subtitleHint = "Practice card — add photos in Memory Book or Important People for personalized quizzes.",
            correctAnswer = "Family Celebration",
            choices = listOf("Family Celebration", "Morning Errand", "Grocery Trip", "Bus Ride"),
            isPersonalData = false
        ),
        FamilyQuizQuestion(
            id = "practice_2",
            prompt = "Which room in a home is most often filled with the warm scent of tea, coffee, and home cooking?",
            fallbackIconKey = "teacup",
            subtitleHint = "Practice card",
            correctAnswer = "The Kitchen",
            choices = listOf("The Kitchen", "The Garage", "The Attic", "The Driveway"),
            isPersonalData = false
        ),
        FamilyQuizQuestion(
            id = "practice_3",
            prompt = "Which person in a family is your son's or daughter's child?",
            fallbackIconKey = "heart",
            subtitleHint = "Practice card",
            correctAnswer = "Grandchild",
            choices = listOf("Grandchild", "Neighbour", "Colleague", "Cousin"),
            isPersonalData = false
        ),
        FamilyQuizQuestion(
            id = "practice_4",
            prompt = "What is a thoughtful way to preserve favourite trips, milestones, and family photographs?",
            fallbackIconKey = "camera",
            subtitleHint = "Practice card",
            correctAnswer = "Keeping a Memory Book",
            choices = listOf("Keeping a Memory Book", "Checking the Weather", "Setting an Alarm", "Sorting Mail"),
            isPersonalData = false
        )
    )

    /**
     * Builds personalized quiz questions strictly from authorized Memory Book (`MemoryItem`)
     * and Important People (`FamilyMember`) records — NEVER private diary entries.
     * Falls back transparently to warm general practice cards when fewer than 2 personal items exist.
     */
    fun createGame(
        difficulty: GameDifficulty,
        memories: List<MemoryItem>,
        familyMembers: List<FamilyMember>,
        random: Random = Random.Default
    ): FamilyPhotoQuizState {
        val choiceCount = when (difficulty) {
            GameDifficulty.EASY -> 3
            GameDifficulty.MEDIUM -> 4
            GameDifficulty.HARD -> 4
        }
        val personalQuestions = mutableListOf<FamilyQuizQuestion>()
        val allNames = familyMembers.map { it.name.trim() }.filter { it.isNotBlank() }.distinct()
        val allMemoryTitles = memories.map { it.title.trim() }.filter { it.isNotBlank() }.distinct()
        val allLocations = memories.map { it.location.trim() }.filter { it.isNotBlank() }.distinct()

        familyMembers.shuffled(random).forEach { person ->
            val cleanName = person.name.trim()
            if (cleanName.isBlank()) return@forEach
            val relLabel = person.parsedRelationship.displayLabel

            // Question A: Relationship recognition
            val relDistractors = defaultRelationships
                .filter { !it.equals(relLabel, ignoreCase = true) }
                .shuffled(random)
                .take(choiceCount - 1)
            personalQuestions.add(
                FamilyQuizQuestion(
                    id = "person_rel_${person.resolvedId}",
                    prompt = "What is $cleanName's relationship to you?",
                    photoUrl = person.profileImageUrl.ifBlank { null },
                    fallbackIconKey = "heart",
                    subtitleHint = person.description.take(80),
                    correctAnswer = relLabel,
                    choices = (relDistractors + relLabel).shuffled(random),
                    isPersonalData = true
                )
            )

            // Question B: Name recognition if photo or description exists
            if (person.profileImageUrl.isNotBlank() || person.description.isNotBlank()) {
                val namePool = (allNames.filter { it != cleanName } + fallbackPersonDistractors)
                    .distinct()
                    .shuffled(random)
                    .take(choiceCount - 1)
                personalQuestions.add(
                    FamilyQuizQuestion(
                        id = "person_name_${person.resolvedId}",
                        prompt = "Who is this important person in your life?",
                        photoUrl = person.profileImageUrl.ifBlank { null },
                        fallbackIconKey = "heart",
                        subtitleHint = "Relationship: $relLabel",
                        correctAnswer = cleanName,
                        choices = (namePool + cleanName).shuffled(random),
                        isPersonalData = true
                    )
                )
            }
        }

        memories.shuffled(random).forEach { mem ->
            val title = mem.title.trim()
            if (title.isBlank()) return@forEach
            val photo = mem.imageUrls.firstOrNull { it.isNotBlank() }

            if (mem.location.isNotBlank()) {
                val loc = mem.location.trim()
                val locDistractors = (allLocations.filter { !it.equals(loc, ignoreCase = true) } +
                    fallbackPlaceDistractors)
                    .distinct()
                    .shuffled(random)
                    .take(choiceCount - 1)
                personalQuestions.add(
                    FamilyQuizQuestion(
                        id = "mem_loc_${mem.resolvedId}",
                        prompt = "Where did the memory \"$title\" take place?",
                        photoUrl = photo,
                        fallbackIconKey = "camera",
                        subtitleHint = mem.description.take(80),
                        correctAnswer = loc,
                        choices = (locDistractors + loc).shuffled(random),
                        isPersonalData = true
                    )
                )
            }

            if (photo != null || mem.description.isNotBlank()) {
                val titleDistractors = (allMemoryTitles.filter { it != title } + fallbackMemoryTitleDistractors)
                    .distinct()
                    .shuffled(random)
                    .take(choiceCount - 1)
                personalQuestions.add(
                    FamilyQuizQuestion(
                        id = "mem_title_${mem.resolvedId}",
                        prompt = "Which memory from your Memory Book does this belong to?",
                        photoUrl = photo,
                        fallbackIconKey = "book",
                        subtitleHint = mem.description.take(90),
                        correctAnswer = title,
                        choices = (titleDistractors + title).shuffled(random),
                        isPersonalData = true
                    )
                )
            }
        }

        val maxQuestions = when (difficulty) {
            GameDifficulty.EASY -> 4
            GameDifficulty.MEDIUM -> 5
            GameDifficulty.HARD -> 6
        }

        return if (personalQuestions.isNotEmpty()) {
            val chosen = personalQuestions.shuffled(random).take(maxQuestions)
            FamilyPhotoQuizState(
                difficulty = difficulty,
                questions = chosen,
                isUsingPersonalData = true
            )
        } else {
            val chosen = practiceQuestions.shuffled(random).take(4).map { q ->
                val trimmed = (q.choices.filter { it != q.correctAnswer }.shuffled(random)
                    .take(choiceCount - 1) + q.correctAnswer).shuffled(random)
                q.copy(choices = trimmed)
            }
            FamilyPhotoQuizState(
                difficulty = difficulty,
                questions = chosen,
                isUsingPersonalData = false
            )
        }
    }

    fun selectAnswer(state: FamilyPhotoQuizState, choice: String): FamilyPhotoQuizState {
        val q = state.currentQuestion ?: return state
        if (state.isCurrentSolved) return state
        val nextAttempts = state.attempts + 1
        return if (choice == q.correctAnswer) {
            state.copy(
                attempts = nextAttempts,
                solvedCount = state.solvedCount + 1,
                firstTryCount = state.firstTryCount + if (!state.currentHadMiss) 1 else 0,
                selectedChoice = choice,
                isCurrentSolved = true,
                feedbackText = "Yes! \"${q.correctAnswer}\" is right."
            )
        } else {
            state.copy(
                attempts = nextAttempts,
                currentHadMiss = true,
                selectedChoice = choice,
                feedbackText = "Good try — take another look and choose another answer."
            )
        }
    }

    fun advance(state: FamilyPhotoQuizState): FamilyPhotoQuizState {
        if (!state.isCurrentSolved) return state
        return state.copy(
            currentIndex = state.currentIndex + 1,
            currentHadMiss = false,
            selectedChoice = null,
            isCurrentSolved = false,
            feedbackText = "Choose the answer that best matches this memory."
        )
    }
}

// ============================================================================
// GAME 10: DAILY BRAIN CHALLENGE (3-STEP DETERMINISTIC DAILY MIX)
// ============================================================================

enum class DailyChallengeStepKind(val title: String) {
    NUMBER_SEQUENCE("Step 1 • Number Sequence"),
    COMPLETE_PATTERN("Step 2 • Pattern Match"),
    PICTURE_RECOGNITION("Step 3 • Familiar Object")
}

data class DailyChallengeStep(
    val kind: DailyChallengeStepKind,
    val prompt: String,
    val sequenceLabels: List<String> = emptyList(),
    val sequenceIconKeys: List<String?> = emptyList(),
    val targetIconKey: String? = null,
    val choices: List<String>,
    val choiceIconKeys: List<String?> = emptyList(),
    val correctAnswer: String,
    val hintText: String
)

data class DailyBrainChallengeState(
    val dateKey: String,
    val difficulty: GameDifficulty,
    val steps: List<DailyChallengeStep>,
    val currentStepIndex: Int = 0,
    val completedSteps: Int = 0,
    val firstTrySteps: Int = 0,
    val attempts: Int = 0,
    val currentHadMiss: Boolean = false,
    val showHint: Boolean = false,
    val selectedChoice: String? = null,
    val isCurrentSolved: Boolean = false,
    val feedbackText: String = "Let's enjoy today's gentle 3-step brain challenge!"
) {
    val currentStep: DailyChallengeStep? get() = steps.getOrNull(currentStepIndex)
    val isCompleted: Boolean get() = steps.isNotEmpty() && currentStepIndex >= steps.size
    val score: Int get() = completedSteps * 30 + firstTrySteps * 10
    val maxScore: Int get() = steps.size * 40
}

object DailyBrainChallengeEngine {

    fun createForDate(
        dateKey: String,
        difficulty: GameDifficulty
    ): DailyBrainChallengeState {
        val seed = (dateKey + "_" + difficulty.name).hashCode().toLong()
        val rng = Random(seed)

        // Step 1: Number Sequence
        val numGame = NumberSequenceEngine.createGame(difficulty, rng)
        val numQ = numGame.questions.first()
        val step1 = DailyChallengeStep(
            kind = DailyChallengeStepKind.NUMBER_SEQUENCE,
            prompt = "Which number comes next in today's sequence?",
            sequenceLabels = numQ.sequence.map { it.toString() },
            choices = numQ.choices.map { it.toString() },
            correctAnswer = numQ.answer.toString(),
            hintText = numQ.hintText
        )

        // Step 2: Pattern Match
        val patGame = CompletePatternEngine.createGame(difficulty, rng)
        val patQ = patGame.questions.first()
        val step2 = DailyChallengeStep(
            kind = DailyChallengeStepKind.COMPLETE_PATTERN,
            prompt = "Which item completes today's pattern?",
            sequenceLabels = patQ.sequence.map { it.label },
            sequenceIconKeys = patQ.sequence.map { it.iconKey },
            choices = patQ.options.map { it.label },
            choiceIconKeys = patQ.options.map { it.iconKey },
            correctAnswer = patQ.answer.label,
            hintText = patQ.hintText
        )

        // Step 3: Familiar Object Recognition
        val picGame = PictureRecognitionEngine.createGame(difficulty, rng)
        val picR = picGame.rounds.first()
        val step3 = DailyChallengeStep(
            kind = DailyChallengeStepKind.PICTURE_RECOGNITION,
            prompt = "Find the familiar object: ${picR.target.label}",
            targetIconKey = picR.target.iconKey,
            choices = picR.options.take(4).let { list ->
                if (list.any { it.id == picR.target.id }) list else (list.take(3) + picR.target).shuffled(rng)
            }.map { it.label },
            choiceIconKeys = picR.options.take(4).let { list ->
                if (list.any { it.id == picR.target.id }) list else (list.take(3) + picR.target).shuffled(rng)
            }.map { it.iconKey },
            correctAnswer = picR.target.label,
            hintText = picR.target.categoryHint
        )

        return DailyBrainChallengeState(
            dateKey = dateKey,
            difficulty = difficulty,
            steps = listOf(step1, step2, step3)
        )
    }

    fun revealHint(state: DailyBrainChallengeState): DailyBrainChallengeState =
        state.copy(showHint = true)

    fun selectChoice(state: DailyBrainChallengeState, choice: String): DailyBrainChallengeState {
        val step = state.currentStep ?: return state
        if (state.isCurrentSolved) return state
        val nextAttempts = state.attempts + 1
        return if (choice == step.correctAnswer) {
            state.copy(
                attempts = nextAttempts,
                completedSteps = state.completedSteps + 1,
                firstTrySteps = state.firstTrySteps + if (!state.currentHadMiss) 1 else 0,
                selectedChoice = choice,
                isCurrentSolved = true,
                feedbackText = "Wonderful! You completed ${step.kind.title}."
            )
        } else {
            state.copy(
                attempts = nextAttempts,
                currentHadMiss = true,
                selectedChoice = choice,
                feedbackText = "Nice try! Have another look or tap Hint for a gentle clue."
            )
        }
    }

    fun advance(state: DailyBrainChallengeState): DailyBrainChallengeState {
        if (!state.isCurrentSolved) return state
        return state.copy(
            currentStepIndex = state.currentStepIndex + 1,
            currentHadMiss = false,
            showHint = false,
            selectedChoice = null,
            isCurrentSolved = false,
            feedbackText = "Ready for the next mini-activity!"
        )
    }
}
