package com.example.game2048

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {
    private fun game(vararg values: Int): GameEngine = GameEngine(Random(7)).apply {
        val cells = IntArray(16); values.copyInto(cells)
        assertTrue(restore(GameState(4, cells, 0)))
    }
    @Test fun startsWithTwoTilesForEverySize() {
        for (size in 3..5) {
            val g = GameEngine(Random(1)); g.reset(size)
            assertEquals(size * size, g.board.size)
            assertEquals(2, g.board.count { it != 0 })
            assertTrue(g.board.all { it == 0 || it == 2 || it == 4 })
        }
    }
    @Test fun fourEqualTilesMergeIntoTwoAndScoreBoth() {
        val g = game(2, 2, 2, 2)
        val result = g.move(Direction.LEFT)
        assertEquals(setOf(0, 1), result.merged)
        assertEquals(4, g.board[0]); assertEquals(4, g.board[1]); assertEquals(8, g.score)
        assertEquals(3, g.board.count { it != 0 })
    }
    @Test fun newlyMergedTileCannotMergeAgainInSameTurn() {
        val g = game(2, 2, 4, 0)
        g.move(Direction.LEFT)
        assertEquals(4, g.board[0]); assertEquals(4, g.board[1]); assertEquals(4, g.score)
    }
    @Test fun compactsGapsBeforeMerging() {
        val g = game(2, 0, 2, 0)
        assertTrue(g.move(Direction.LEFT).changed)
        assertEquals(4, g.board[0]); assertEquals(4, g.score)
    }
    @Test fun allDirectionsMergeToCorrectEdge() {
        for ((direction, edge) in listOf(Direction.LEFT to 0, Direction.RIGHT to 3, Direction.UP to 0, Direction.DOWN to 12)) {
            val g = if (direction in listOf(Direction.LEFT, Direction.RIGHT)) game(2, 2)
                else game(2, 0, 0, 0, 2)
            g.move(direction)
            assertEquals(4, g.board[edge]); assertEquals(4, g.score)
        }
    }
    @Test fun unchangedMoveDoesNotSpawnTileOrHistory() {
        val g = game(2, 4)
        val original = g.board.copyOf()
        assertFalse(g.move(Direction.LEFT).changed)
        assertArrayEquals(original, g.board); assertFalse(g.canUndo)
    }
    @Test fun undoRestoresScoreAndBoardAndCanRepeat() {
        val g = game(2, 2)
        val before = g.snapshot()
        g.move(Direction.RIGHT)
        val middle = g.snapshot()
        g.move(Direction.DOWN)
        assertTrue(g.undo()); assertArrayEquals(middle.cells, g.board)
        assertTrue(g.undo()); assertArrayEquals(before.cells, g.board)
        assertEquals(0, g.score); assertFalse(g.undo())
    }
    @Test fun winStopsMovesButAllowsUndo() {
        val g = game(1024, 1024)
        g.move(Direction.LEFT)
        assertTrue(g.gameWin); assertEquals(2048, g.score)
        assertFalse(g.move(Direction.DOWN).changed)
        assertTrue(g.undo()); assertFalse(g.gameWin)
    }
    @Test fun fullBoardWithNoPairsIsGameOver() {
        val g = game(2,4,2,4,4,2,4,2,2,4,2,4,4,2,4,2)
        assertTrue(g.gameOver); assertFalse(g.move(Direction.LEFT).changed)
    }
    @Test fun fullBoardWithVerticalPairStillHasMoves() {
        val g = game(2,4,2,4,2,8,4,2,4,2,8,4,2,4,2,8)
        assertFalse(g.gameOver); assertTrue(g.move(Direction.UP).changed)
    }
    @Test fun restoreCopiesDataAndRecomputesFlags() {
        val g = game(1024,1024); g.move(Direction.LEFT)
        val state = g.snapshot()
        val restored = GameEngine(Random(9))
        assertTrue(restored.restore(state)); assertTrue(restored.gameWin)
        assertEquals(g.score, restored.score)
        state.cells.fill(0)
        assertTrue(restored.board.any { it == 2048 })
        assertFalse(restored.restore(GameState(4, IntArray(16) { 3 }, 0)))
    }
    @Test fun changingSizeClearsHistoryAndTerminalFlags() {
        val g = game(1024,1024); g.move(Direction.LEFT); g.reset(5)
        assertEquals(25, g.board.size); assertFalse(g.canUndo)
        assertFalse(g.gameWin); assertFalse(g.gameOver); assertEquals(0, g.score)
    }
}
