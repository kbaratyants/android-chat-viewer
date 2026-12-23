package ru.kbaratyants.chatviewer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.filter
import ru.kbaratyants.chatviewer.LoadStatus
import ru.kbaratyants.chatviewer.OpenChat
import ru.kbaratyants.chatviewer.R
import ru.kbaratyants.chatviewer.data.Message
import ru.kbaratyants.chatviewer.data.MessageContent
import ru.kbaratyants.chatviewer.data.thumbnailUrl
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Older messages are requested when this many loaded ones are left above the screen. */
private const val PREFETCH_DISTANCE = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesPane(
    chat: OpenChat,
    listState: LazyListState,
    onLoadOlder: () -> Unit,
    onImageClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = chat.channel.removeSuffix("@channel"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back_to_chats),
                        )
                    }
                },
            )
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
            when {
                chat.messages.isNotEmpty() ->
                    MessageList(chat, listState, onLoadOlder, onImageClick)
                chat.status == LoadStatus.Loading -> CircularProgressIndicator()
                chat.status == LoadStatus.Failed -> LoadFailed(onLoadOlder)
                else -> Text(stringResource(R.string.no_messages))
            }
        }
    }
}

@Composable
private fun MessageList(
    chat: OpenChat,
    listState: LazyListState,
    onLoadOlder: () -> Unit,
    onImageClick: (String) -> Unit,
) {
    if (chat.status == LoadStatus.Idle && !chat.isFullyLoaded) {
        LoadOlderOnScroll(listState, chat.messages.size, onLoadOlder)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(12.dp),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chat.messages, key = Message::id) { message -> MessageItem(message, onImageClick) }
        if (chat.status != LoadStatus.Idle) {
            item(key = "status") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (chat.status == LoadStatus.Failed) {
                        LoadFailed(onLoadOlder)
                    } else {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

/**
 * Prefetches only while the user is scrolling: a rotation also changes the visible items, but must
 * not go to the network. The very end of the list triggers loading regardless, as a short page may
 * leave nothing to scroll.
 */
@Composable
private fun LoadOlderOnScroll(listState: LazyListState, messageCount: Int, onLoadOlder: () -> Unit) {
    val currentOnLoadOlder by rememberUpdatedState(onLoadOlder)
    LaunchedEffect(listState, messageCount) {
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val isNearEnd = lastVisible >= messageCount - PREFETCH_DISTANCE
            val isAtEnd = lastVisible >= messageCount - 1
            isAtEnd || (isNearEnd && listState.isScrollInProgress)
        }.filter { it }.collect { currentOnLoadOlder() }
    }
}

@Composable
private fun MessageItem(message: Message, onImageClick: (String) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = message.author,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
            when (val content = message.content) {
                is MessageContent.Text -> Text(content.text)
                is MessageContent.Image -> AsyncImage(
                    model = thumbnailUrl(content.link),
                    contentDescription = stringResource(R.string.image_from, message.author),
                    // The height is fixed so that the list does not jump when the image arrives.
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clickable { onImageClick(content.link) },
                    error = painterResource(R.drawable.ic_broken_image),
                    alignment = Alignment.CenterStart,
                    contentScale = ContentScale.Fit,
                )
                MessageContent.Unsupported -> Text(
                    text = stringResource(R.string.unsupported_message),
                    fontStyle = FontStyle.Italic,
                )
            }
            message.timeMillis?.let {
                Text(
                    text = remember(it) { formatTime(it) },
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

private fun formatTime(millis: Long): String = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.SHORT)
    .withZone(ZoneId.systemDefault())
    .format(Instant.ofEpochMilli(millis))
