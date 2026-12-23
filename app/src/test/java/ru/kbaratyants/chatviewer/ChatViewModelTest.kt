package ru.kbaratyants.chatviewer

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.kbaratyants.chatviewer.data.ChatApi
import ru.kbaratyants.chatviewer.data.MessageDto
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private class FakeApi(private val messageCount: Long = 45) : ChatApi {
        val requests = mutableListOf<String>()
        var isOffline = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun channels(): List<String> {
            requests += "channels"
            if (isOffline) throw IOException("offline")
            return listOf("a@channel", "b@channel", "a@channel")
        }

        override suspend fun messages(channel: String, limit: Int, olderThan: Long?): List<MessageDto> {
            requests += "$channel/$limit/$olderThan"
            gate?.await()
            if (isOffline) throw IOException("offline")
            val newest = (olderThan ?: (messageCount + 1)) - 1
            return (newest downTo 1L).take(limit).map { MessageDto(id = it, from = channel) }
        }
    }

    private val api = FakeApi()
    private val savedState = SavedStateHandle()

    private val ChatViewModel.chat: OpenChat get() = checkNotNull(state.value.openChat)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads unique channels`() {
        val viewModel = ChatViewModel(api, savedState)
        assertEquals(listOf("a@channel", "b@channel"), viewModel.state.value.channels)
        assertNull(viewModel.state.value.openChat)
    }

    @Test
    fun `loads messages page by page until the beginning`() {
        val viewModel = ChatViewModel(api, savedState)
        viewModel.openChat("a@channel")
        assertEquals(20, viewModel.chat.messages.size)
        repeat(5) { viewModel.loadOlderMessages() }

        assertEquals((45L downTo 1L).toList(), viewModel.chat.messages.map { it.id })
        assertTrue(viewModel.chat.isFullyLoaded)
        assertEquals(
            listOf("channels", "a@channel/20/null", "a@channel/20/26", "a@channel/20/6"),
            api.requests,
        )
    }

    @Test
    fun `parallel page requests are not sent`() {
        val viewModel = ChatViewModel(api, savedState)
        api.gate = CompletableDeferred()
        viewModel.openChat("a@channel")
        viewModel.loadOlderMessages()
        assertEquals(2, api.requests.size)
    }

    @Test
    fun `late answer of the previous chat is ignored`() {
        val viewModel = ChatViewModel(api, savedState)
        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        viewModel.openChat("a@channel")
        api.gate = null
        viewModel.openChat("b@channel")
        gate.complete(Unit)

        assertEquals("b@channel", viewModel.chat.channel)
        assertTrue(viewModel.chat.messages.all { it.author == "b@channel" })
    }

    @Test
    fun `failure keeps loaded messages and can be retried`() {
        val viewModel = ChatViewModel(api, savedState)
        viewModel.openChat("a@channel")
        api.isOffline = true
        viewModel.loadOlderMessages()
        assertEquals(LoadStatus.Failed, viewModel.chat.status)
        assertEquals(20, viewModel.chat.messages.size)

        api.isOffline = false
        viewModel.loadOlderMessages()
        assertEquals(LoadStatus.Idle, viewModel.chat.status)
        assertEquals(40, viewModel.chat.messages.size)
    }

    @Test
    fun `channels failure can be retried`() {
        api.isOffline = true
        val viewModel = ChatViewModel(api, savedState)
        assertEquals(LoadStatus.Failed, viewModel.state.value.channelsStatus)
        api.isOffline = false
        viewModel.loadChannels()
        assertFalse(viewModel.state.value.channels.isEmpty())
    }

    @Test
    fun `open chat and image are restored after process death`() {
        ChatViewModel(api, savedState).apply {
            openChat("b@channel")
            openImage("x.png")
        }
        val restored = ChatViewModel(api, savedState)
        assertEquals("b@channel", restored.chat.channel)
        assertEquals("x.png", restored.state.value.openImage)

        restored.closeImage()
        restored.closeChat()
        val closed = ChatViewModel(api, savedState).state.value
        assertNull(closed.openChat)
        assertNull(closed.openImage)
    }
}
