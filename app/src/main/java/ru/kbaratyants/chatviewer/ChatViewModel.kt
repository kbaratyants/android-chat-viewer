package ru.kbaratyants.chatviewer

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import ru.kbaratyants.chatviewer.data.ChatApi
import ru.kbaratyants.chatviewer.data.MessageDto
import ru.kbaratyants.chatviewer.data.createChatApi
import ru.kbaratyants.chatviewer.data.toMessage
import java.io.IOException

/**
 * Keeps everything loaded from the network, so rotation only redraws it.
 * The open chat and image are also saved to survive process death.
 */
class ChatViewModel(
    private val api: ChatApi,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var messagesJob: Job? = null

    init {
        loadChannels()
        savedState.get<String>(KEY_CHANNEL)?.let(::openChat)
        savedState.get<String>(KEY_IMAGE)?.let(::openImage)
    }

    fun loadChannels() {
        if (_state.value.channelsStatus == LoadStatus.Loading) return
        _state.update { it.copy(channelsStatus = LoadStatus.Loading) }
        viewModelScope.launch {
            val channels = request { api.channels() }
            _state.update {
                if (channels == null) {
                    it.copy(channelsStatus = LoadStatus.Failed)
                } else {
                    it.copy(
                        channels = channels.distinct().toImmutableList(),
                        channelsStatus = LoadStatus.Idle,
                    )
                }
            }
        }
    }

    fun openChat(channel: String) {
        if (_state.value.openChat?.channel == channel) return
        messagesJob?.cancel()
        savedState[KEY_CHANNEL] = channel
        _state.update { it.copy(openChat = OpenChat(channel)) }
        loadOlderMessages()
    }

    fun closeChat() {
        messagesJob?.cancel()
        savedState[KEY_CHANNEL] = null
        _state.update { it.copy(openChat = null) }
    }

    fun openImage(link: String) {
        savedState[KEY_IMAGE] = link
        _state.update { it.copy(openImage = link) }
    }

    fun closeImage() {
        savedState[KEY_IMAGE] = null
        _state.update { it.copy(openImage = null) }
    }

    fun loadOlderMessages() {
        val chat = _state.value.openChat ?: return
        if (chat.status == LoadStatus.Loading || chat.isFullyLoaded) return
        updateOpenChat { it.copy(status = LoadStatus.Loading) }
        messagesJob = viewModelScope.launch {
            val page = request {
                api.messages(chat.channel, PAGE_SIZE, olderThan = chat.messages.lastOrNull()?.id)
            }
            updateOpenChat {
                if (page == null) it.copy(status = LoadStatus.Failed) else it.withOlderPage(page)
            }
        }
    }

    private fun updateOpenChat(transform: (OpenChat) -> OpenChat) =
        _state.update { it.copy(openChat = it.openChat?.let(transform)) }

    private fun OpenChat.withOlderPage(page: List<MessageDto>): OpenChat = copy(
        messages = (messages + page.map(MessageDto::toMessage)).distinctBy { it.id }.toImmutableList(),
        status = LoadStatus.Idle,
        isFullyLoaded = page.size < PAGE_SIZE,
    )

    /** Returns null when the server is unreachable or its answer makes no sense. */
    private suspend fun <T : Any> request(block: suspend () -> T): T? = try {
        block()
    } catch (e: IOException) {
        logFailure(e)
    } catch (e: HttpException) {
        logFailure(e)
    } catch (e: IllegalArgumentException) {
        // Includes SerializationException.
        logFailure(e)
    }

    private fun logFailure(e: Exception): Nothing? {
        Log.w(TAG, "Request failed", e)
        return null
    }

    companion object {
        const val PAGE_SIZE = 20
        private const val TAG = "ChatViewModel"
        private const val KEY_CHANNEL = "channel"
        private const val KEY_IMAGE = "image"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(createChatApi(), createSavedStateHandle()) }
        }
    }
}
