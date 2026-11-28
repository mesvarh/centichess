package com.mtk.centichess.classification

import kotlin.math.abs
import kotlin.math.floor

data class GameClassificationSummary(
    val classification: String,
    val message: String
)

object GameClassifier {
    private const val BLUNDER_THRESHOLD = 0.25
    private const val EQUAL_RANGE = 0.1
    private const val VOLATILITY_THRESHOLD = 0.15

    private data class BlunderEvent(
        val moveIndex: Int,
        val blunderer: String,
        val magnitude: Double
    )

    private data class TimeAdvantage(
        val white: Double,
        val black: Double,
        val equal: Double
    )

    private data class AnalysisMetrics(
        val gameType: String,
        val blunders: List<BlunderEvent>,
        val avgVolatility: Double,
        val timeInAdvantage: TimeAdvantage,
        val finalEval: Double
    )

    const val DEFAULT_EMPTY_MESSAGE =
        "Please select a game to analyze in the games tab by uploading a PGN or searching games!"

    fun classifyGame(
        evaluations: List<Double>,
        perspective: String = "w",
        gameResult: String = "*"
    ): GameClassificationSummary {
        if (evaluations.size < 2) {
            return GameClassificationSummary(
                classification = "insufficient_data",
                message = DEFAULT_EMPTY_MESSAGE
            )
        }

        val analysis = analyzeGame(evaluations)
        val message = generateMessage(analysis, perspective, gameResult)
        return GameClassificationSummary(
            classification = analysis.gameType,
            message = message
        )
    }

    private fun analyzeGame(evals: List<Double>): AnalysisMetrics {
        val swings = (1 until evals.size).map { evals[it] - evals[it - 1] }
        val blunders = swings.mapIndexedNotNull { i, swingVal ->
            val mag = abs(swingVal)
            if (mag >= BLUNDER_THRESHOLD) {
                BlunderEvent(
                    moveIndex = i + 1,
                    blunderer = if (swingVal > 0) "black" else "white",
                    magnitude = mag
                )
            } else null
        }.sortedByDescending { it.magnitude }

        val volatility = if (swings.isEmpty()) 0.0 else swings.sumOf { abs(it) } / swings.size

        var whiteAdv = 0
        var blackAdv = 0
        var equal = 0
        for (e in evals) {
            when {
                e > 0.5 + EQUAL_RANGE -> whiteAdv++
                e < 0.5 - EQUAL_RANGE -> blackAdv++
                else -> equal++
            }
        }
        val total = evals.size.toDouble()
        val timeAdvantage = TimeAdvantage(whiteAdv / total, blackAdv / total, equal / total)

        val gameType = when {
            blunders.isNotEmpty() && blunders.any { it.magnitude >= BLUNDER_THRESHOLD * 1.5 } -> "blunder_decided"
            volatility >= VOLATILITY_THRESHOLD -> "volatile"
            timeAdvantage.white > 0.7 || timeAdvantage.black > 0.7 -> "dominant"
            abs(evals.last() - 0.5) < EQUAL_RANGE -> "close_finish"
            else -> "balanced"
        }

        return AnalysisMetrics(
            gameType = gameType,
            blunders = blunders,
            avgVolatility = volatility,
            timeInAdvantage = timeAdvantage,
            finalEval = evals.last()
        )
    }

    private fun generateMessage(
        analysis: AnalysisMetrics,
        perspective: String,
        gameResult: String
    ): String {
        val isWhite = perspective.equals("w", ignoreCase = true)
        val outcome: String
        val playerWon: Boolean

        when {
            gameResult == "1-0" -> {
                outcome = "white_wins"
                playerWon = !isWhite
            }
            gameResult == "0-1" -> {
                outcome = "black_wins"
                playerWon = isWhite
            }
            gameResult.contains("1/2") -> {
                outcome = "draw"
                playerWon = false
            }
            else -> {
                val whiteWon = analysis.finalEval > 0.5
                playerWon = (isWhite && whiteWon) || (!isWhite && !whiteWon)
                outcome = if (whiteWon) "white_wins" else "black_wins"
            }
        }

        val seed = createGameSeed(analysis)
        return when (analysis.gameType) {
            "blunder_decided" -> generateBlunderMessage(analysis.blunders, isWhite, outcome, seed)
            "volatile" -> generateVolatileMessage(outcome, playerWon, seed)
            "dominant" -> generateDominantMessage(analysis.timeInAdvantage, isWhite, outcome, seed)
            "close_finish" -> generateCloseMessage(outcome, playerWon, seed)
            else -> generateBalancedMessage(outcome, playerWon, seed)
        }
    }

    private fun createGameSeed(analysis: AnalysisMetrics): Int {
        var seed = floor(analysis.finalEval * 1000).toInt()
        seed += floor(analysis.avgVolatility * 10000).toInt()
        seed += floor(analysis.timeInAdvantage.white * 100).toInt()
        seed += analysis.blunders.size * 17
        if (analysis.blunders.isNotEmpty()) {
            seed += floor(analysis.blunders[0].magnitude * 1000).toInt()
        }
        return seed
    }

    private fun pick(seed: Int, messages: List<String>): String =
        messages[abs(seed) % messages.size]

    private fun generateBlunderMessage(
        blunders: List<BlunderEvent>,
        isWhite: Boolean,
        outcome: String,
        gameSeed: Int
    ): String {
        val biggest = blunders.first()
        val blundererIsPlayer = (biggest.blunderer == "white" && isWhite) ||
            (biggest.blunderer == "black" && !isWhite)

        if (outcome == "draw") {
            return if (blundererIsPlayer) {
                pick(
                    gameSeed + 13,
                    listOf(
                        "The game was fairly balanced, but you made a significant error that your opponent couldn't quite convert into a win.",
                        "You had a mistake that gave your opponent a big advantage, but they weren't able to find the winning continuation.",
                        "A critical error on your part created winning chances for your opponent, but the game still ended in a draw.",
                        "You made a costly mistake, but your opponent failed to capitalize fully and the game ended even.",
                        "Despite a significant blunder that could have been decisive, both players ended up sharing the point."
                    )
                )
            } else {
                pick(
                    gameSeed + 14,
                    listOf(
                        "Your opponent made a critical mistake that gave you winning chances, but the position proved difficult to convert.",
                        "A significant error by your opponent created opportunities, though neither player could secure the full point.",
                        "Your opponent's blunder offered you excellent winning chances, but the game still ended in a draw.",
                        "Despite your opponent's costly mistake, the resulting position led to a drawn outcome.",
                        "Your opponent made a big error, but the complexity of the position allowed them to hold the draw."
                    )
                )
            }
        }
        return if (blundererIsPlayer) {
            pick(
                gameSeed,
                listOf(
                    "That was a relatively even game, but you made a critical mistake that your opponent was able to capitalize on.",
                    "The game was fairly balanced until you made an error that your opponent took advantage of.",
                    "A competitive match overall, but one significant mistake on your part shifted the game in your opponent's favor.",
                    "You were holding your own well, but a key error gave your opponent the opportunity they needed.",
                    "The position was roughly equal, but you made a mistake that your opponent was able to convert."
                )
            )
        } else {
            pick(
                gameSeed + 1,
                listOf(
                    "That was a relatively even game, but your opponent made one critical mistake that you were able to capitalize on.",
                    "A fairly balanced contest until your opponent made an error that you converted well.",
                    "The game was competitive throughout, but your opponent's mistake allowed you to take control.",
                    "You stayed patient in an equal position, and when your opponent made an error, you took advantage of it.",
                    "A well-fought game that could have gone either way, but your opponent's mistake gave you the win."
                )
            )
        }
    }

    private fun generateVolatileMessage(outcome: String, playerWon: Boolean, gameSeed: Int): String = when {
        outcome == "draw" -> pick(
            gameSeed + 11,
            listOf(
                "What a wild game! The evaluation swung back and forth dramatically, but neither player could convert their chances.",
                "A rollercoaster of a game with constant momentum shifts that ultimately ended fairly in a draw.",
                "That was an exciting battle with lots of ups and downs - a draw was a fitting end to such a dynamic game.",
                "The advantage changed hands multiple times in that thrilling contest, with both players sharing the point.",
                "An unpredictable game full of twists and turns that deserved the shared result."
            )
        )
        playerWon -> pick(
            gameSeed + 2,
            listOf(
                "That was a back-and-forth game with lots of ups and downs, but you managed to come out on top.",
                "The advantage swung back and forth throughout the game, but you emerged victorious in the end.",
                "A game with several momentum shifts where you pulled through for the win.",
                "The evaluation changed frequently in that dynamic game, but you found a way to win.",
                "An unpredictable game with multiple lead changes, but you managed to secure victory."
            )
        )
        else -> pick(
            gameSeed + 3,
            listOf(
                "That was a back-and-forth game with twists and turns, though it didn't go your way in the end.",
                "A dynamic game where the position swung frequently, but your opponent managed to edge you out.",
                "A game with several momentum changes that didn't fall your way in the end.",
                "The advantage changed hands multiple times in that shifting game, but your opponent found the winning path.",
                "An unpredictable contest with multiple lead changes, though your opponent came out ahead."
            )
        )
    }

    private fun generateDominantMessage(
        timeInAdvantage: TimeAdvantage,
        isWhite: Boolean,
        outcome: String,
        gameSeed: Int
    ): String {
        val playerAdvantageTime = if (isWhite) timeInAdvantage.white else timeInAdvantage.black
        if (outcome == "draw") {
            return if (playerAdvantageTime > 0.7) {
                pick(
                    gameSeed + 15,
                    listOf(
                        "You had the upper hand for most of the game, but couldn't quite convert your advantage into a win.",
                        "Despite controlling the game for long periods, your opponent managed to hold the draw.",
                        "You maintained pressure throughout most of the game, but your opponent's defense proved resilient.",
                        "Good positional play gave you a lasting advantage, though your opponent found a way to secure the draw.",
                        "You dictated the tempo for most of the game, but the final result was a hard-fought draw."
                    )
                )
            } else {
                pick(
                    gameSeed + 16,
                    listOf(
                        "Your opponent had the initiative for most of the game, but you defended well to secure the draw.",
                        "Despite being under pressure for long periods, you managed to hold your ground and earn a draw.",
                        "Your opponent controlled much of the game, but you showed good defensive skills to split the point.",
                        "A challenging game where your opponent had the upper hand, but your resilience earned you half a point.",
                        "Your opponent maintained steady pressure, but you found the key defensive resources to draw."
                    )
                )
            }
        }
        return if (playerAdvantageTime > 0.7) {
            pick(
                gameSeed + 4,
                listOf(
                    "You controlled most of that game and maintained an advantage throughout.",
                    "Good positional play - you established an edge early and kept it for most of the game.",
                    "A solid performance where you took control and held it from start to finish.",
                    "You dictated the pace of that game, maintaining pressure throughout.",
                    "Nice game management - you built your advantage and converted it effectively."
                )
            )
        } else {
            pick(
                gameSeed + 5,
                listOf(
                    "Your opponent had the upper hand for most of the game and maintained their advantage well.",
                    "Your opponent controlled the tempo from early on and you had limited opportunities to equalize.",
                    "A challenging game where your opponent established an edge and kept it throughout.",
                    "Your opponent maintained steady pressure, leaving you with fewer chances to create counterplay.",
                    "Your opponent showed good positional understanding, building and maintaining their advantage."
                )
            )
        }
    }

    private fun generateCloseMessage(outcome: String, playerWon: Boolean, gameSeed: Int): String = when {
        outcome == "draw" -> pick(
            gameSeed + 10,
            listOf(
                "A hard-fought game! The position stayed balanced throughout and both players earned a well-deserved draw.",
                "A tight contest where neither player could gain the decisive advantage - a fair result.",
                "Both players fought well in this closely contested game that deservedly ended in a draw.",
                "The game remained even throughout, with both sides having their chances before agreeing to split the point.",
                "A competitive battle where the balance held - sometimes the most accurate result is a draw."
            )
        )
        playerWon -> pick(
            gameSeed + 6,
            listOf(
                "A close game! The position stayed even right until the end, but you managed to edge out the victory.",
                "A narrow margin of victory in a game that could have gone either direction.",
                "You found a way to win in a tightly contested position.",
                "A tight finish where small details mattered - you found the winning path.",
                "The position remained balanced throughout, but you made the key decisions when it counted."
            )
        )
        else -> pick(
            gameSeed + 7,
            listOf(
                "That was a close and well-fought game that could have gone either way until the end.",
                "A narrow loss in a game decided by small margins.",
                "Close to victory - that was a tight contest where small details made the difference.",
                "A well-fought game that remained even throughout, though it didn't go your way.",
                "The outcome was uncertain until the end, but your opponent just found the edge."
            )
        )
    }

    private fun generateBalancedMessage(outcome: String, playerWon: Boolean, gameSeed: Int): String = when {
        outcome == "draw" -> pick(
            gameSeed + 12,
            listOf(
                "A solid, well-played game by both sides that ended in a fair draw.",
                "Both players demonstrated good chess understanding in this balanced contest that deservedly ended even.",
                "A competitive and even game where both sides played well - the draw reflects the quality of play.",
                "That was a well-fought, balanced game where neither player could gain the decisive edge.",
                "An evenly-matched contest where both players had their moments and shared the point fairly."
            )
        )
        playerWon -> pick(
            gameSeed + 8,
            listOf(
                "That was a well-balanced game where both sides had their chances. Good job converting your opportunities.",
                "A solid, evenly-matched contest where you made the most of your key moments.",
                "Both players created chances in that balanced game, but you converted when it mattered.",
                "An even and competitive game where you capitalized on your opportunities well.",
                "A balanced contest where both sides had their moments, but you executed your plans more effectively."
            )
        )
        else -> pick(
            gameSeed + 9,
            listOf(
                "That was a solid, balanced game where both players fought well. Your opponent managed to convert their chances slightly better.",
                "A well-contested game with chances for both sides, but your opponent was more effective in the key moments.",
                "Both players created opportunities in that even contest, but your opponent converted theirs more effectively.",
                "A competitive and balanced game where you played well, but your opponent edged you out in execution.",
                "An evenly-matched game where both sides had their chances, but your opponent capitalized on theirs better."
            )
        )
    }
}
