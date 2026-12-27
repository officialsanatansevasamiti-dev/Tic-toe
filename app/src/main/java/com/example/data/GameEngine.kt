package com.example.data

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class BoardEvaluation(
    val winner: String = "",          // "X", "O", "DRAW", or ""
    val winningLine: List<Int> = emptyList(),
    val macroBoard: List<String> = List(9) { "" }
)

data class MoveOutcome(
    val board: List<String>,
    val macroBoard: List<String>,
    val activeSubBoard: Int,
    val evaluation: BoardEvaluation
)

object GameEngine {

    private val LINES_3X3 = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6)
    )

    private val LINES_4X4 = listOf(
        // Rows
        listOf(0, 1, 2, 3), listOf(4, 5, 6, 7), listOf(8, 9, 10, 11), listOf(12, 13, 14, 15),
        // Cols
        listOf(0, 4, 8, 12), listOf(1, 5, 9, 13), listOf(2, 6, 10, 14), listOf(3, 7, 11, 15),
        // Diags
        listOf(0, 5, 10, 15), listOf(3, 6, 9, 12)
    )

    fun emptyBoard(mode: GameMode): List<String> = List(mode.cellCount) { "" }

    fun emptyMacroBoard(): List<String> = List(9) { "" }

    fun isMoveValid(
        mode: GameMode,
        board: List<String>,
        macroBoard: List<String>,
        activeSubBoard: Int,
        index: Int
    ): Boolean {
        if (index !in board.indices) return false
        if (board[index].isNotEmpty()) return false
        if (mode == GameMode.ULTIMATE) {
            val sub = index / 9
            if (macroBoard.getOrElse(sub) { "" }.isNotEmpty()) return false
            if (activeSubBoard in 0..8 && macroBoard.getOrElse(activeSubBoard) { "" }.isEmpty()) {
                return sub == activeSubBoard
            }
        }
        return true
    }

    fun applyMove(
        mode: GameMode,
        board: List<String>,
        macroBoard: List<String>,
        activeSubBoard: Int,
        index: Int,
        symbol: String
    ): MoveOutcome {
        val nextBoard = board.toMutableList()
        nextBoard[index] = symbol

        if (mode != GameMode.ULTIMATE) {
            val eval = evaluateStandard(mode, nextBoard)
            return MoveOutcome(
                board = nextBoard,
                macroBoard = emptyMacroBoard(),
                activeSubBoard = -1,
                evaluation = eval
            )
        }

        // Ultimate Tic Tac Toe: evaluate target sub-board
        val subBoardIdx = index / 9
        val cellInSub = index % 9
        val nextMacro = macroBoard.toMutableList()
        if (nextMacro[subBoardIdx].isEmpty()) {
            val slice = nextBoard.subList(subBoardIdx * 9, subBoardIdx * 9 + 9)
            val subEval = evaluate3x3(slice)
            if (subEval.winner.isNotEmpty()) {
                nextMacro[subBoardIdx] = subEval.winner
            }
        }

        // Evaluate overall macro board
        val macroWins = evaluate3x3(nextMacro.map { if (it == "DRAW") "D" else it })
        val overallWinner = when {
            macroWins.winner == "X" || macroWins.winner == "O" -> macroWins.winner
            nextMacro.all { it.isNotEmpty() } -> "DRAW"
            else -> ""
        }

        val nextActiveSub = if (overallWinner.isNotEmpty()) {
            -1
        } else if (nextMacro[cellInSub].isEmpty()) {
            cellInSub
        } else {
            -1 // Free choice on any unfinished sub-board
        }

        return MoveOutcome(
            board = nextBoard,
            macroBoard = nextMacro,
            activeSubBoard = nextActiveSub,
            evaluation = BoardEvaluation(
                winner = overallWinner,
                winningLine = if (overallWinner == "X" || overallWinner == "O") macroWins.winningLine else emptyList(),
                macroBoard = nextMacro
            )
        )
    }

    fun evaluateStandard(mode: GameMode, board: List<String>): BoardEvaluation = when (mode) {
        GameMode.CLASSIC_3X3 -> evaluate3x3(board)
        GameMode.ADVANCED_4X4 -> evaluate4x4(board)
        GameMode.ULTIMATE -> {
            val macro = (0 until 9).map { sub ->
                val slice = board.subList(sub * 9, sub * 9 + 9)
                evaluate3x3(slice).winner
            }
            val macroRes = evaluate3x3(macro.map { if (it == "DRAW") "D" else it })
            val winner = when {
                macroRes.winner == "X" || macroRes.winner == "O" -> macroRes.winner
                macro.all { it.isNotEmpty() } -> "DRAW"
                else -> ""
            }
            BoardEvaluation(
                winner = winner,
                winningLine = if (winner == "X" || winner == "O") macroRes.winningLine else emptyList(),
                macroBoard = macro
            )
        }
    }

    fun evaluate3x3(board: List<String>): BoardEvaluation {
        for (line in LINES_3X3) {
            val a = board[line[0]]
            if ((a == "X" || a == "O") && a == board[line[1]] && a == board[line[2]]) {
                return BoardEvaluation(winner = a, winningLine = line)
            }
        }
        return if (board.all { it.isNotEmpty() }) {
            BoardEvaluation(winner = "DRAW")
        } else {
            BoardEvaluation()
        }
    }

    private fun evaluate4x4(board: List<String>): BoardEvaluation {
        for (line in LINES_4X4) {
            val a = board[line[0]]
            if ((a == "X" || a == "O") &&
                a == board[line[1]] &&
                a == board[line[2]] &&
                a == board[line[3]]
            ) {
                return BoardEvaluation(winner = a, winningLine = line)
            }
        }
        return if (board.all { it.isNotEmpty() }) {
            BoardEvaluation(winner = "DRAW")
        } else {
            BoardEvaluation()
        }
    }

    /**
     * Real algorithmic AI opponent supporting all 5 difficulty tiers across all 3 modes.
     */
    fun chooseAiMove(
        mode: GameMode,
        board: List<String>,
        macroBoard: List<String>,
        activeSubBoard: Int,
        aiSymbol: String,
        difficulty: AiDifficulty,
        rng: Random = Random.Default
    ): Int {
        val validMoves = board.indices.filter {
            isMoveValid(mode, board, macroBoard, activeSubBoard, it)
        }
        if (validMoves.isEmpty()) return -1
        if (validMoves.size == 1) return validMoves.first()

        val humanSymbol = if (aiSymbol == "X") "O" else "X"

        return when (mode) {
            GameMode.CLASSIC_3X3 -> choose3x3Move(board, validMoves, aiSymbol, humanSymbol, difficulty, rng)
            GameMode.ADVANCED_4X4 -> choose4x4Move(board, validMoves, aiSymbol, humanSymbol, difficulty, rng)
            GameMode.ULTIMATE -> chooseUltimateMove(board, macroBoard, activeSubBoard, validMoves, aiSymbol, humanSymbol, difficulty, rng)
        }
    }

    private fun choose3x3Move(
        board: List<String>,
        validMoves: List<Int>,
        aiSymbol: String,
        humanSymbol: String,
        difficulty: AiDifficulty,
        rng: Random
    ): Int {
        // Beginner makes frequent casual choices but still spots ~35% immediate wins
        if (difficulty == AiDifficulty.BEGINNER) {
            if (rng.nextFloat() < 0.35f) {
                findImmediateWinningMove(GameMode.CLASSIC_3X3, board, validMoves, aiSymbol)?.let { return it }
            }
            return validMoves.random(rng)
        }

        // Easy spots wins & occasionally blocks
        if (difficulty == AiDifficulty.EASY) {
            findImmediateWinningMove(GameMode.CLASSIC_3X3, board, validMoves, aiSymbol)?.let { return it }
            if (rng.nextFloat() < 0.55f) {
                findImmediateWinningMove(GameMode.CLASSIC_3X3, board, validMoves, humanSymbol)?.let { return it }
            }
            return validMoves.random(rng)
        }

        // Medium takes wins, blocks threats, prefers center/corners
        if (difficulty == AiDifficulty.MEDIUM) {
            findImmediateWinningMove(GameMode.CLASSIC_3X3, board, validMoves, aiSymbol)?.let { return it }
            findImmediateWinningMove(GameMode.CLASSIC_3X3, board, validMoves, humanSymbol)?.let { return it }
            if (4 in validMoves) return 4
            val corners = listOf(0, 2, 6, 8).filter { it in validMoves }
            if (corners.isNotEmpty() && rng.nextFloat() < 0.75f) return corners.random(rng)
            return validMoves.random(rng)
        }

        // Hard: strong alpha-beta minimax with small chance of second-best move
        // Expert: perfect alpha-beta minimax (unbeatable)
        val mutable = board.toMutableList()
        val scored = validMoves.map { move ->
            mutable[move] = aiSymbol
            val score = minimax3x3(mutable, depth = 0, isMax = false, alphaInit = -100, betaInit = 100, aiSymbol = aiSymbol, humanSymbol = humanSymbol)
            mutable[move] = ""
            move to score
        }.sortedByDescending { it.second }

        return if (difficulty == AiDifficulty.HARD && scored.size > 1 && rng.nextFloat() < 0.18f) {
            scored[1].first
        } else {
            val bestScore = scored.first().second
            scored.filter { it.second == bestScore }.random(rng).first
        }
    }

    private fun minimax3x3(
        board: MutableList<String>,
        depth: Int,
        isMax: Boolean,
        alphaInit: Int,
        betaInit: Int,
        aiSymbol: String,
        humanSymbol: String
    ): Int {
        val winner = evaluate3x3(board).winner
        if (winner == aiSymbol) return 20 - depth
        if (winner == humanSymbol) return depth - 20
        if (winner == "DRAW") return 0

        var alpha = alphaInit
        var beta = betaInit

        if (isMax) {
            var best = -100
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    board[i] = aiSymbol
                    best = max(best, minimax3x3(board, depth + 1, false, alpha, beta, aiSymbol, humanSymbol))
                    board[i] = ""
                    alpha = max(alpha, best)
                    if (beta <= alpha) break
                }
            }
            return best
        } else {
            var best = 100
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    board[i] = humanSymbol
                    best = min(best, minimax3x3(board, depth + 1, true, alpha, beta, aiSymbol, humanSymbol))
                    board[i] = ""
                    beta = min(beta, best)
                    if (beta <= alpha) break
                }
            }
            return best
        }
    }

    private fun choose4x4Move(
        board: List<String>,
        validMoves: List<Int>,
        aiSymbol: String,
        humanSymbol: String,
        difficulty: AiDifficulty,
        rng: Random
    ): Int {
        findImmediateWinningMove(GameMode.ADVANCED_4X4, board, validMoves, aiSymbol)?.let {
            if (difficulty != AiDifficulty.BEGINNER || rng.nextFloat() < 0.4f) return it
        }
        if (difficulty == AiDifficulty.BEGINNER) return validMoves.random(rng)

        findImmediateWinningMove(GameMode.ADVANCED_4X4, board, validMoves, humanSymbol)?.let {
            if (difficulty != AiDifficulty.EASY || rng.nextFloat() < 0.6f) return it
        }

        if (difficulty == AiDifficulty.EASY) {
            val centers = listOf(5, 6, 9, 10).filter { it in validMoves }
            return if (centers.isNotEmpty() && rng.nextFloat() < 0.5f) centers.random(rng) else validMoves.random(rng)
        }

        val maxDepth = when (difficulty) {
            AiDifficulty.MEDIUM -> 1
            AiDifficulty.HARD -> 2
            AiDifficulty.EXPERT -> 3
            else -> 1
        }
        val mutable = board.toMutableList()
        val scored = validMoves.map { move ->
            mutable[move] = aiSymbol
            val score = alphaBeta4x4(mutable, maxDepth, isMax = false, alphaInit = -10000, betaInit = 10000, aiSymbol, humanSymbol)
            mutable[move] = ""
            move to score
        }.sortedByDescending { it.second }

        val bestScore = scored.first().second
        return scored.filter { it.second == bestScore }.random(rng).first
    }

    private fun alphaBeta4x4(
        board: MutableList<String>,
        depth: Int,
        isMax: Boolean,
        alphaInit: Int,
        betaInit: Int,
        aiSymbol: String,
        humanSymbol: String
    ): Int {
        val winner = evaluate4x4(board).winner
        if (winner == aiSymbol) return 1000 + depth * 10
        if (winner == humanSymbol) return -1000 - depth * 10
        if (winner == "DRAW") return 0
        if (depth == 0) return heuristic4x4(board, aiSymbol, humanSymbol)

        var alpha = alphaInit
        var beta = betaInit
        if (isMax) {
            var best = -10000
            for (i in 0 until 16) {
                if (board[i].isEmpty()) {
                    board[i] = aiSymbol
                    best = max(best, alphaBeta4x4(board, depth - 1, false, alpha, beta, aiSymbol, humanSymbol))
                    board[i] = ""
                    alpha = max(alpha, best)
                    if (beta <= alpha) break
                }
            }
            return best
        } else {
            var best = 10000
            for (i in 0 until 16) {
                if (board[i].isEmpty()) {
                    board[i] = humanSymbol
                    best = min(best, alphaBeta4x4(board, depth - 1, true, alpha, beta, aiSymbol, humanSymbol))
                    board[i] = ""
                    beta = min(beta, best)
                    if (beta <= alpha) break
                }
            }
            return best
        }
    }

    private fun heuristic4x4(board: List<String>, ai: String, human: String): Int {
        var score = 0
        for (line in LINES_4X4) {
            var aiCount = 0
            var humanCount = 0
            for (idx in line) {
                when (board[idx]) {
                    ai -> aiCount++
                    human -> humanCount++
                }
            }
            if (aiCount > 0 && humanCount == 0) {
                score += when (aiCount) { 3 -> 40; 2 -> 10; 1 -> 2; else -> 0 }
            } else if (humanCount > 0 && aiCount == 0) {
                score -= when (humanCount) { 3 -> 45; 2 -> 11; 1 -> 2; else -> 0 }
            }
        }
        // Center control bonus
        for (c in listOf(5, 6, 9, 10)) {
            if (board[c] == ai) score += 3
            else if (board[c] == human) score -= 3
        }
        return score
    }

    private fun chooseUltimateMove(
        board: List<String>,
        macroBoard: List<String>,
        activeSubBoard: Int,
        validMoves: List<Int>,
        aiSymbol: String,
        humanSymbol: String,
        difficulty: AiDifficulty,
        rng: Random
    ): Int {
        if (difficulty == AiDifficulty.BEGINNER) return validMoves.random(rng)

        val scored = validMoves.map { move ->
            val sub = move / 9
            val cell = move % 9
            var score = 0

            val outcome = applyMove(GameMode.ULTIMATE, board, macroBoard, activeSubBoard, move, aiSymbol)
            // Huge reward for winning the match
            if (outcome.evaluation.winner == aiSymbol) score += 10000
            // Reward winning this sub-board
            if (outcome.macroBoard[sub] == aiSymbol && macroBoard[sub].isEmpty()) score += 220

            // Check if move blocks opponent from winning this sub-board
            val slice = board.subList(sub * 9, sub * 9 + 9).toMutableList()
            slice[cell] = humanSymbol
            if (evaluate3x3(slice).winner == humanSymbol) score += 110

            // Center/corner bonus inside sub-board and macro board
            if (cell == 4) score += 22 else if (cell in listOf(0, 2, 6, 8)) score += 12
            if (sub == 4) score += 16 else if (sub in listOf(0, 2, 6, 8)) score += 8

            // Penalize sending opponent to a completed board (free move) or one where opponent can win immediately
            val nextSub = outcome.activeSubBoard
            if (difficulty != AiDifficulty.EASY) {
                if (nextSub == -1) {
                    score -= 45
                } else {
                    val oppSlice = outcome.board.subList(nextSub * 9, nextSub * 9 + 9)
                    val oppValid = (0 until 9).filter { oppSlice[it].isEmpty() }
                    if (findImmediateWinningMove(GameMode.CLASSIC_3X3, oppSlice, oppValid, humanSymbol) != null) {
                        score -= if (difficulty == AiDifficulty.EXPERT) 140 else 80
                    }
                }
            }
            move to score + rng.nextInt(if (difficulty == AiDifficulty.EXPERT) 3 else 18)
        }.sortedByDescending { it.second }

        return scored.first().first
    }

    private fun findImmediateWinningMove(
        mode: GameMode,
        board: List<String>,
        validMoves: List<Int>,
        symbol: String
    ): Int? {
        val mutable = board.toMutableList()
        for (move in validMoves) {
            mutable[move] = symbol
            val won = evaluateStandard(mode, mutable).winner == symbol
            mutable[move] = ""
            if (won) return move
        }
        return null
    }
}
