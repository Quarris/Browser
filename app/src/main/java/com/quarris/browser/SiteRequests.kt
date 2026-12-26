package com.quarris.browser

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class SitePrompt(val host: String, val what: String, val answer: (Boolean) -> Unit)

class Fullscreen(val view: View, val exit: () -> Unit)

@Composable
fun SitePromptDialog(prompt: SitePrompt) {
    AlertDialog(
        onDismissRequest = { prompt.answer(false) },
        title = { Text("Allow ${prompt.what}?") },
        text = { Text("${prompt.host} wants to use your ${prompt.what}.") },
        confirmButton = {
            TextButton({ prompt.answer(true) }, shape = MaterialTheme.shapes.extraSmall) { Text("Allow") }
        },
        dismissButton = {
            TextButton({ prompt.answer(false) }, shape = MaterialTheme.shapes.extraSmall) { Text("Block") }
        }
    )
}

@Composable
fun FullscreenVideo(video: Fullscreen) {
    val root = LocalView.current
    DisposableEffect(video) {
        val bars = WindowCompat.getInsetsController((root.context as Activity).window, root)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    BackHandler(onBack = video.exit)
    AndroidView(
        factory = { video.view.apply { (parent as? ViewGroup)?.removeView(this) } },
        modifier = Modifier.fillMaxSize().background(Color.Black)
    )
}
