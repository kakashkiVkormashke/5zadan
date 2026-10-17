package com.example.game2048

import kotlin.random.Random

enum class Direction { LEFT, RIGHT, UP, DOWN }
data class GameState(val size: Int, val cells: IntArray, val score: Int)
data class MoveResult(val changed: Boolean, val merged: Set<Int> = emptySet())

/** Android-independent rules. Each source tile can merge only once per move. */
class GameEngine(private val random: Random = Random.Default) {
    var size = 4; private set
    var board = IntArray(16); private set
    var score = 0; private set
    var gameWin = false; private set
    var gameOver = false; private set
    private val history = ArrayDeque<GameState>()
    val canUndo get() = history.isNotEmpty()

    init { reset(4) }

    fun snapshot() = GameState(size, board.copyOf(), score)

    fun restore(state: GameState): Boolean {
        if (state.size !in 3..5 || state.cells.size != state.size * state.size || state.score < 0 ||
            state.cells.count { it != 0 } < 2 || state.cells.any { it < 0 || (it != 0 && (it < 2 || it and (it - 1) != 0)) }) return false
        size = state.size; board = state.cells.copyOf(); score = state.score
        history.clear(); checkState()
        return true
    }

    fun reset(newSize: Int = size) {
        require(newSize in 3..5)
        size = newSize; board = IntArray(size * size); score = 0
        gameWin = false; gameOver = false; history.clear()
        addRandomTile(); addRandomTile()
    }

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val state = history.removeLast()
        board = state.cells.copyOf(); score = state.score; checkState()
        return true
    }

    fun move(direction: Direction): MoveResult {
        if (gameWin || gameOver) return MoveResult(false)
        val previous = snapshot()
        val merged = mutableSetOf<Int>()
        for (line in 0 until size) {
            val indices = IntArray(size) { position ->
                when (direction) {
                    Direction.LEFT -> line * size + position
                    Direction.RIGHT -> line * size + size - 1 - position
                    Direction.UP -> position * size + line
                    Direction.DOWN -> (size - 1 - position) * size + line
                }
            }
            val values = indices.map { board[it] }.filter { it != 0 }
            val result = IntArray(size)
            var input = 0; var output = 0
            while (input < values.size) {
                if (input + 1 < values.size && values[input] == values[input + 1]) {
                    result[output] = values[input] * 2
                    score += result[output]; merged.add(indices[output]); input += 2
                } else { result[output] = values[input]; input++ }
                output++
            }
            indices.forEachIndexed { index, cell -> board[cell] = result[index] }
        }
        if (board.contentEquals(previous.cells)) { checkState(); return MoveResult(false) }
        if (history.size == 100) history.removeFirst()
        history.addLast(previous)
        addRandomTile(); checkState()
        return MoveResult(true, merged)
    }

    private fun addRandomTile() {
        val empty = board.indices.filter { board[it] == 0 }
        if (empty.isNotEmpty()) board[empty.random(random)] = if (random.nextInt(10) < 9) 2 else 4
    }

    private fun checkState() {
        gameWin = board.any { it >= 2048 }
        gameOver = board.none { it == 0 } && board.indices.none { i ->
            (i % size < size - 1 && board[i] == board[i + 1]) ||
                (i / size < size - 1 && board[i] == board[i + size])
        }
    }
}
