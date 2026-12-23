package ru.kbaratyants.chatviewer

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ru.kbaratyants.chatviewer.data.Message

enum class LoadStatus { Idle, Loading, Failed }

/**
 * @property openChat null when no chat is selected
 * @property openImage link of the image shown full screen, null when there is none
 */
@Immutable
data class ChatUiState(
    val channels: ImmutableList<String> = persistentListOf(),
    val channelsStatus: LoadStatus = LoadStatus.Idle,
    val openChat: OpenChat? = null,
    val openImage: String? = null,
)

/** @property messages newest first */
@Immutable
data class OpenChat(
    val channel: String,
    val messages: ImmutableList<Message> = persistentListOf(),
    val status: LoadStatus = LoadStatus.Idle,
    val isFullyLoaded: Boolean = false,
)
