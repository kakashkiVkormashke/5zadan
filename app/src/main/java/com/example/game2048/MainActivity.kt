package com.example.game2048

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.Button
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var game: GameView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val root = findViewById<View>(R.id.root)
        val padding = (16 * resources.displayMetrics.density).toInt()
        root.setOnApplyWindowInsetsListener { view, insets ->
            @Suppress("DEPRECATION")
            view.setPadding(padding + insets.systemWindowInsetLeft, padding + insets.systemWindowInsetTop,
                padding + insets.systemWindowInsetRight, padding + insets.systemWindowInsetBottom)
            insets
        }
        game = findViewById(R.id.gameView)
        val score = findViewById<TextView>(R.id.score)
        val best = findViewById<TextView>(R.id.best)
        val undo = findViewById<Button>(R.id.btnUndo)
        val update = {
            score.text = getString(R.string.score_format, game.score)
            best.text = getString(R.string.best_format, game.highScore)
            undo.isEnabled = game.canUndo
        }
        game.onStateChanged = update
        update()
        undo.setOnClickListener { game.undo() }
        findViewById<Button>(R.id.btnNewGame).setOnClickListener { game.resetGame() }
        val sizes = findViewById<Spinner>(R.id.size)
        sizes.setSelection(game.gridSize - 3)
        sizes.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position + 3 != game.gridSize) game.resetGame(position + 3)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        findViewById<Switch>(R.id.sound).apply {
            isChecked = game.soundEnabled
            setOnCheckedChangeListener { _, enabled -> game.soundEnabled = enabled }
        }
    }
    override fun onPause() { game.pause(); super.onPause() }
    override fun onDestroy() { game.release(); super.onDestroy() }
}
