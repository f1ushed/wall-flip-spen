package com.example.wallflips.pen

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager

class MainActivity : Activity() {
    private lateinit var game: WallGameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
        game = WallGameView(this)
        setContentView(game)
    }

    private fun isJumpKey(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_BUTTON_A ||
        keyCode == KeyEvent.KEYCODE_STYLUS_BUTTON_PRIMARY ||
        keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
        keyCode == KeyEvent.KEYCODE_MEDIA_NEXT

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isJumpKey(keyCode) && event?.repeatCount == 0) {
            game.onExternalJump()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && isJumpKey(event.keyCode)) {
            game.onExternalJump()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        if (::game.isInitialized) game.pauseGame()
    }

    override fun onResume() {
        super.onResume()
        if (::game.isInitialized) game.resumeGame()
    }

    override fun onDestroy() {
        if (::game.isInitialized) game.shutdown()
        super.onDestroy()
    }
}
