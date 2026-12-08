package com.jarvis.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.apps.AppsScreen
import com.jarvis.assistant.ui.chat.ChatScreen
import com.jarvis.assistant.ui.chat.ChatViewModel
import com.jarvis.assistant.ui.components.ActionHost
import com.jarvis.assistant.ui.home.HomeScreen
import com.jarvis.assistant.ui.reminders.RemindersScreen
import com.jarvis.assistant.ui.settings.*
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.tools.ToolsScreen

enum class Screen { Home, Chat, Config, Voice, Apps, Tools, Reminders, Memory, Language, Settings, About }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                val vm: ChatViewModel = viewModel()
                val settings = remember { SettingsStore.get(applicationContext) }
                var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                var backTo by rememberSaveable { mutableStateOf(Screen.Home) }
                fun go(to: Screen) { backTo = screen; screen = to }
                fun back() { screen = backTo; backTo = Screen.Home }
                BackHandler(screen != Screen.Home) { back() }

                Crossfade(screen, animationSpec = tween(250), label = "nav") { s ->
                    when (s) {
                        Screen.Home -> HomeScreen(
                            settings,
                            onOpenChat = { go(Screen.Chat) }, onOpenVoiceSettings = { go(Screen.Voice) }, onOpenApps = { go(Screen.Apps) },
                            onOpenTools = { go(Screen.Tools) }, onOpenReminders = { go(Screen.Reminders) },
                            onOpenMemory = { go(Screen.Memory) }, onOpenSettings = { go(Screen.Settings) },
                            onExit = { finishAffinity() }
                        )
                        Screen.Chat -> ChatScreen(onBack = { back() }, onOpenConfig = { go(Screen.Config) }, onOpenVoice = { go(Screen.Voice) })
                        Screen.Config -> ApiConfigScreen(onBack = { back() })
                        Screen.Voice -> VoiceSettingsScreen(onBack = { back() })
                        Screen.Apps -> AppsScreen(onBack = { back() })
                        Screen.Tools -> ToolsScreen(onBack = { back() }, onOpenChat = { go(Screen.Chat) }, onOpenReminders = { go(Screen.Reminders) })
                        Screen.Reminders -> RemindersScreen(onBack = { back() })
                        Screen.Memory -> MemorySettingsScreen(onBack = { back() })
                        Screen.Language -> LanguageSettingsScreen(onBack = { back() }, onOpenVoice = { go(Screen.Voice) })
                        Screen.Settings -> GeneralSettingsScreen(
                            onBack = { back() }, onOpenApi = { go(Screen.Config) }, onOpenVoice = { go(Screen.Voice) },
                            onOpenMemory = { go(Screen.Memory) }, onOpenLanguage = { go(Screen.Language) }, onOpenAbout = { go(Screen.About) }
                        )
                        Screen.About -> AboutScreen(onBack = { back() })
                    }
                }
                ActionHost(vm)
            }
        }
    }
}
