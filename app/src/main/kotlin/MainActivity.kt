package com.xiaobenzhang.zhuyin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    private lateinit var app: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = AppState(applicationContext)
        setContent { App(app) }
    }

    override fun onResume() {
        super.onResume()
        app.sound.resume()
    }

    override fun onPause() {
        super.onPause()
        app.sound.pause()
        app.voice.stop()
        app.ear.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        app.release()
    }
}
