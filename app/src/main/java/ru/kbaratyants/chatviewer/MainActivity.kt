package ru.kbaratyants.chatviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import ru.kbaratyants.chatviewer.ui.ChatApp
import ru.kbaratyants.chatviewer.ui.ChatTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels { ChatViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ChatTheme {
                ChatApp(viewModel)
            }
        }
    }
}
