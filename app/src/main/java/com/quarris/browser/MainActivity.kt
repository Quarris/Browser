package com.quarris.browser

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp

private val corner = RoundedCornerShape(4.dp)
private val shapes = Shapes(corner, corner, corner, corner, corner)

class MainActivity : ComponentActivity() {
    private lateinit var browser: Browser

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        browser = Browser(this, intent.dataString ?: HOME)
        val updater = Updater(this)
        setContent {
            val dark = browser.store.isDark(isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
                browser.applyTheme(dark)
            }
            MaterialTheme(if (dark) darkColorScheme() else lightColorScheme(), shapes) {
                Surface {
                    BrowserScreen(browser)
                    UpdateDialog(updater)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let(browser::newTab)
    }

    override fun onDestroy() {
        browser.destroy()
        super.onDestroy()
    }
}
