package ru.kbaratyants.chatviewer

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import ru.kbaratyants.chatviewer.data.Message
import ru.kbaratyants.chatviewer.data.MessageContent
import ru.kbaratyants.chatviewer.data.MessageDto
import ru.kbaratyants.chatviewer.data.createChatApi
import ru.kbaratyants.chatviewer.data.fullImageUrl
import ru.kbaratyants.chatviewer.data.thumbnailUrl
import ru.kbaratyants.chatviewer.data.toMessage

class ChatApiTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun respond(body: String) = server.enqueue(MockResponse(body = body))

    @Test
    fun `channel name is encoded and paging parameters are sent`() = runBlocking {
        respond("[]")
        createChatApi(server.url("/")).messages("BOOM#1 тест@channel", limit = 20, olderThan = 7)

        val url = server.takeRequest().url
        assertEquals(listOf("channel", "BOOM#1 тест@channel"), url.pathSegments)
        assertEquals("true", url.queryParameter("reverse"))
        assertEquals("20", url.queryParameter("limit"))
        assertEquals("7", url.queryParameter("lastKnownId"))
    }

    @Test
    fun `first page is requested without lastKnownId`() = runBlocking {
        respond("[]")
        createChatApi(server.url("/")).messages("1@channel", limit = 20, olderThan = null)

        assertEquals(null, server.takeRequest().url.queryParameter("lastKnownId"))
    }

    @Test
    fun `parses all kinds of messages`() = runBlocking {
        respond(
            """[
            {"id":3,"from":"a","to":"1@channel","data":{"Image":{"link":"a/b c.png"}},"time":1665412956487},
            {"id":"2","from":"b","to":"1@channel","data":{"Text":{"text":"hi"}},"time":"1797668000"},
            {"id":1,"from":"c","data":{"Video":{"link":"x"}},"extra":true}
            ]""",
        )
        val messages = createChatApi(server.url("/"))
            .messages("1@channel", limit = 20, olderThan = null)
            .map(MessageDto::toMessage)

        assertEquals(
            listOf(
                Message(3, "a", 1665412956487, MessageContent.Image("a/b c.png")),
                Message(2, "b", 1797668000000, MessageContent.Text("hi")),
                Message(1, "c", null, MessageContent.Unsupported),
            ),
            messages,
        )
    }

    @Test
    fun `image links are encoded`() {
        assertEquals("https://faerytea.name/thumb/a/b%20c%23.png", thumbnailUrl("a/b c#.png"))
        assertEquals("https://faerytea.name/img/a/b%3F.png", fullImageUrl("a/b?.png"))
    }
}
