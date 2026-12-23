package ru.kbaratyants.chatviewer.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kbaratyants.chatviewer.ChatViewModel
import ru.kbaratyants.chatviewer.R

@Composable
fun ChatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}

@Composable
fun ChatApp(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openChat = state.openChat
    val openImage = state.openImage
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Remembered above the layouts, otherwise the position is lost when they replace each other.
    val channelsListState = rememberLazyListState()
    val messagesListState = rememberSaveable(openChat?.channel, saver = LazyListState.Saver) {
        LazyListState()
    }

    BackHandler(enabled = openChat != null, onBack = viewModel::closeChat)
    BackHandler(enabled = openImage != null, onBack = viewModel::closeImage)

    val channelsPane: @Composable (Modifier) -> Unit = { modifier ->
        ChannelsPane(
            channels = state.channels,
            status = state.channelsStatus,
            selected = openChat?.channel,
            listState = channelsListState,
            onSelect = viewModel::openChat,
            onRetry = viewModel::loadChannels,
            modifier = modifier,
        )
    }
    val messagesPane: @Composable (Modifier) -> Unit = { modifier ->
        if (openChat == null) {
            Box(modifier, contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.select_chat))
            }
        } else {
            MessagesPane(
                chat = openChat,
                listState = messagesListState,
                onLoadOlder = viewModel::loadOlderMessages,
                onImageClick = viewModel::openImage,
                onBack = viewModel::closeChat,
                modifier = modifier,
            )
        }
    }

    Surface(Modifier.fillMaxSize()) {
        when {
            openImage != null -> ImageScreen(openImage, onClose = viewModel::closeImage)
            isLandscape -> Row {
                channelsPane(Modifier.weight(1f).fillMaxHeight())
                VerticalDivider()
                messagesPane(Modifier.weight(2f).fillMaxHeight())
            }
            openChat != null -> messagesPane(Modifier.fillMaxSize())
            else -> channelsPane(Modifier.fillMaxSize())
        }
    }
}

@Composable
fun LoadFailed(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.load_failed))
        Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.retry))
        }
    }
}
