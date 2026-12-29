package com.jhkj.localmusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jhkj.localmusic.ui.LocalMusicTheme
import com.jhkj.localmusic.ui.PlayerConnection
import com.jhkj.localmusic.ui.PlayerRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LocalMusicTheme {
                // Surface 为整棵 UI 提供 LocalContentColor（onSurface），否则深色模式下
                // 无显式颜色的文字会落到默认黑色上看不清。
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val connection = remember { PlayerConnection(applicationContext) }
                    LaunchedEffect(Unit) { connection.connect() }
                    DisposableEffect(Unit) {
                        onDispose { connection.release() }
                    }
                    PlayerRoot(connection)
                }
            }
        }
    }
}
