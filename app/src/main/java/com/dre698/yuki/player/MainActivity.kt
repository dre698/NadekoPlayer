package com.dre698.yuki.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dre698.yuki.player.ui.YukiRoot
import com.dre698.yuki.player.ui.theme.YukiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YukiTheme {
                YukiRoot()
            }
        }
    }
}
