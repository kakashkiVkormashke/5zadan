package com.example.game2048

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.min

/** Canvas rendering and all mutations live on the UI thread, with no busy game loop. */
class GameView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val game = GameEngine()
    private val prefs = context.getSharedPreferences("game2048", Context.MODE_PRIVATE)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private var animatedCells = emptySet<Int>()
    private var tileScale = 1f
    private var downX = 0f
    private var downY = 0f
    private var gestureValid = false
    private val swipeThreshold = maxOf(ViewConfiguration.get(context).scaledTouchSlop.toFloat(), 24 * resources.displayMetrics.density)
    private var best = prefs.getInt("best", 0).coerceAtLeast(0)
    var soundEnabled = prefs.getBoolean("sound", true)
        set(value) { field = value; prefs.edit().putBoolean("sound", value).apply() }
    private var soundReady = false
    private val soundPool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private var soundId = 0
    var onStateChanged: (() -> Unit)? = null
    val score get() = game.score
    val highScore get() = best
    val gridSize get() = game.size
    val canUndo get() = game.canUndo

    init {
        isFocusable = true
        soundPool.setOnLoadCompleteListener { _, _, status -> soundReady = status == 0 }
        soundId = soundPool.load(context, R.raw.merge, 1)
        val size = prefs.getInt("size", 4)
        if (size in 3..5 && prefs.contains("cell_0")) {
            game.restore(GameState(size, IntArray(size * size) { prefs.getInt("cell_$it", 0) }, prefs.getInt("score", 0)))
        }
        updateBest()
    }

    fun resetGame(size: Int = game.size) {
        stopAnimation(); game.reset(size); changed()
    }
    fun undo() {
        if (game.undo()) { stopAnimation(); changed() }
    }
    private fun move(direction: Direction) {
        val result = game.move(direction)
        if (!result.changed) return
        stopAnimation()
        if (result.merged.isNotEmpty()) {
            animatedCells = result.merged
            animator = ValueAnimator.ofFloat(0.65f, 1.1f, 1f).apply {
                duration = 180
                addUpdateListener { tileScale = it.animatedValue as Float; invalidate() }
                start()
            }
            if (soundEnabled && soundReady) soundPool.play(soundId, 0.65f, 0.65f, 1, 0, 1f)
        }
        changed()
    }
    private fun updateBest() { if (game.score > best) best = game.score }
    private fun changed() { updateBest(); saveGame(); invalidate(); onStateChanged?.invoke() }
    fun saveGame() {
        val state = game.snapshot()
        prefs.edit().apply {
            putInt("size", state.size); putInt("score", state.score); putInt("best", best)
            state.cells.forEachIndexed { i, value -> putInt("cell_$i", value) }
            apply()
        }
    }
    private fun stopAnimation() { animator?.cancel(); animator = null; animatedCells = emptySet(); tileScale = 1f }
    fun pause() { stopAnimation(); soundPool.autoPause(); saveGame() }
    fun release() { stopAnimation(); soundPool.release() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val field = min(width, height).toFloat()
        if (field <= 0) return
        val left = (width - field) / 2f
        val top = (height - field) / 2f
        val gap = field * 0.025f
        val cell = (field - gap * (game.size + 1)) / game.size
        val radius = field * 0.012f
        paint.color = Color.parseColor("#BBADA0")
        canvas.drawRoundRect(left, top, left + field, top + field, radius, radius, paint)
        game.board.forEachIndexed { i, value ->
            val x = left + gap + (i % game.size) * (cell + gap)
            val y = top + gap + (i / game.size) * (cell + gap)
            val cx = x + cell / 2; val cy = y + cell / 2
            paint.color = Color.parseColor("#CDC1B4")
            canvas.drawRoundRect(x, y, x + cell, y + cell, radius, radius, paint)
            if (value != 0) {
                canvas.save()
                val scale = if (i in animatedCells) tileScale else 1f
                canvas.scale(scale, scale, cx, cy)
                paint.color = tileColor(value)
                canvas.drawRoundRect(x, y, x + cell, y + cell, radius, radius, paint)
                paint.color = if (value <= 4) Color.parseColor("#776E65") else Color.WHITE
                paint.typeface = Typeface.DEFAULT_BOLD; paint.textAlign = Paint.Align.CENTER
                val label = value.toString()
                paint.textSize = cell * 0.42f
                if (paint.measureText(label) > cell * 0.84f) paint.textSize *= cell * 0.84f / paint.measureText(label)
                canvas.drawText(label, cx, cy - (paint.ascent() + paint.descent()) / 2, paint)
                canvas.restore()
            }
        }
        if (game.gameWin || game.gameOver) {
            paint.color = 0xDDEEE4DA.toInt()
            canvas.drawRoundRect(left, top, left + field, top + field, radius, radius, paint)
            paint.color = Color.parseColor("#776E65")
            paint.textSize = field * 0.075f; paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(if (game.gameWin) "ПОБЕДА!" else "ИГРА ОКОНЧЕНА", left + field / 2,
                top + field / 2 - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    private fun tileColor(value: Int) = Color.parseColor(when (value) {
        2 -> "#EEE4DA"; 4 -> "#EDE0C8"; 8 -> "#F2B179"; 16 -> "#F59563"
        32 -> "#F67C5F"; 64 -> "#F65E3B"; 128 -> "#EDCF72"; 256 -> "#EDCC61"
        512 -> "#EDC850"; 1024 -> "#EDC53F"; else -> "#EDC22E"
    })

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y; gestureValid = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> gestureValid = false
            MotionEvent.ACTION_UP -> {
                if (gestureValid) {
                    val dx = event.x - downX; val dy = event.y - downY
                    if (maxOf(abs(dx), abs(dy)) >= swipeThreshold) {
                        move(if (abs(dx) > abs(dy)) { if (dx > 0) Direction.RIGHT else Direction.LEFT }
                            else { if (dy > 0) Direction.DOWN else Direction.UP })
                    } else performClick()
                }
                gestureValid = false; parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Direction.LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> Direction.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Direction.UP; KeyEvent.KEYCODE_DPAD_DOWN -> Direction.DOWN
            else -> return super.onKeyDown(keyCode, event)
        }
        move(direction); return true
    }
}
