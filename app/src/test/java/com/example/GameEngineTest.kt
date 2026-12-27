package com.example

import com.example.data.AiDifficulty
import com.example.data.GameEngine
import com.example.data.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun classic3x3_detectsRowWinAndDraw() {
        val winBoard = listOf("X", "X", "X", "O", "O", "", "", "", "")
        val res = GameEngine.evaluateStandard(GameMode.CLASSIC_3X3, winBoard)
        assertEquals("X", res.winner)
        assertEquals(listOf(0, 1, 2), res.winningLine)

        val drawBoard = listOf("X", "O", "X", "X", "O", "O", "O", "X", "X")
        val draw = GameEngine.evaluateStandard(GameMode.CLASSIC_3X3, drawBoard)
        assertEquals("DRAW", draw.winner)
    }

    @Test
    fun expertAi_blocksImmediateWinAndTakesWinningMove() {
        val blockBoard = listOf("X", "X", "", "", "O", "", "", "", "")
        val blockMove = GameEngine.chooseAiMove(
            mode = GameMode.CLASSIC_3X3,
            board = blockBoard,
            macroBoard = emptyList(),
            activeSubBoard = -1,
            aiSymbol = "O",
            difficulty = AiDifficulty.EXPERT
        )
        assertEquals(2, blockMove)

        val winBoard = listOf("O", "O", "", "X", "X", "", "", "", "")
        val winMove = GameEngine.chooseAiMove(
            mode = GameMode.CLASSIC_3X3,
            board = winBoard,
            macroBoard = emptyList(),
            activeSubBoard = -1,
            aiSymbol = "O",
            difficulty = AiDifficulty.EXPERT
        )
        assertEquals(2, winMove)
    }

    @Test
    fun advanced4x4_detectsDiagonalWin() {
        val board = MutableList(16) { "" }
        listOf(0, 5, 10, 15).forEach { board[it] = "O" }
        val res = GameEngine.evaluateStandard(GameMode.ADVANCED_4X4, board)
        assertEquals("O", res.winner)
        assertEquals(listOf(0, 5, 10, 15), res.winningLine)
    }

    @Test
    fun ultimate_routesToTargetSubBoardAndDetectsMacroWin() {
        val board = GameEngine.emptyBoard(GameMode.ULTIMATE)
        val macro = GameEngine.emptyMacroBoard()

        // Playing local cell 4 inside sub-board 0 sends next player to sub-board 4
        val outcome = GameEngine.applyMove(GameMode.ULTIMATE, board, macro, -1, 4, "X")
        assertEquals(4, outcome.activeSubBoard)
        assertFalse(GameEngine.isMoveValid(GameMode.ULTIMATE, outcome.board, outcome.macroBoard, outcome.activeSubBoard, 1))
        assertTrue(GameEngine.isMoveValid(GameMode.ULTIMATE, outcome.board, outcome.macroBoard, outcome.activeSubBoard, 4 * 9))

        // Completing 3 macro sub-boards in top row wins Ultimate
        val wonMacro = listOf("X", "X", "X", "", "", "", "", "", "")
        val eval = GameEngine.evaluate3x3(wonMacro)
        assertEquals("X", eval.winner)
        assertEquals(listOf(0, 1, 2), eval.winningLine)
    }
}
