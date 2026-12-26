package com.quarris.browser

import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
    private var fileResult: ((Array<Uri>?) -> Unit)? = null
    private var permissionResult: ((Boolean) -> Unit)? = null
    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        fileResult?.invoke(WebChromeClient.FileChooserParams.parseResult(it.resultCode, it.data))
        fileResult = null
    }
    private val permissionAsker = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permissionResult?.invoke(result.values.any { it })
        permissionResult = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        browser = Browser(this, intent.dataString)
        browser.pickFiles = { intent, done ->
            fileResult?.invoke(null)
            fileResult = done
            runCatching { filePicker.launch(intent) }.onFailure {
                fileResult = null
                done(null)
            }
        }
        browser.requestPermissions = { permissions, done ->
            permissionResult = done
            permissionAsker.launch(permissions)
        }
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
