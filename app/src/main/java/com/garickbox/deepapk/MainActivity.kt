package com.garickbox.deepapk

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

val DeepSeekBlue = Color(0xFF4D6BFE)

// Цветовые схемы переехали в ThemePalettes.kt (T2): палитра выбирается в настройках.

class MainActivity : ComponentActivity() {
    private var incomingShareState = mutableStateOf<IncomingShare?>(null)
    private var incomingSkillState = mutableStateOf<SkillPackage?>(null)

    private fun handleIncomingIntent(intent: Intent?) {
        val skill = extractIncomingSkill(this, intent)
        if (skill != null) {
            incomingSkillState.value = skill
        } else {
            extractIncomingShare(this, intent)?.let { incomingShareState.value = it }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            var themeMode by remember { mutableStateOf(SettingsStore.load(this).themeMode) }
            var paletteId by remember { mutableStateOf(SettingsStore.load(this).palette) }
            val sysDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> sysDark
            }
            MaterialTheme(colorScheme = if (isDark) ThemePalettes.darkScheme(paletteId) else ThemePalettes.lightScheme(paletteId)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var screen by remember { mutableStateOf("chat") }
                    BackHandler(enabled = screen != "chat") {
                        screen = "chat"
                    }
                    when (screen) {
                        "chat" -> ChatScreen(
                            isDark = isDark,
                            incomingShare = incomingShareState.value,
                            onConsumeShare = { incomingShareState.value = null },
                            incomingSkill = incomingSkillState.value,
                            onConsumeSkill = { incomingSkillState.value = null },
                            onPaletteChange = { paletteId = it },
                            onOpenSettings = { screen = "settings" }
                        )
                        "settings" -> SettingsScreen(
                            isDark = isDark,
                            onThemeChange = { themeMode = it },
                            onPaletteChange = { paletteId = it },
                            onBack = { screen = "chat" }
                        )
                    }
                }
            }
        }
    }
}
