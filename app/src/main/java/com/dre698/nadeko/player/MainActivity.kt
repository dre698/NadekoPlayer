package com.dre698.nadeko.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dre698.nadeko.player.ui.NadekoRoot
import com.dre698.nadeko.player.ui.theme.NadekoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NadekoTheme {
                NadekoRoot()
            }
        }
    }
}
