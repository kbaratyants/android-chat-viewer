package ru.kbaratyants.chatviewer.data

import androidx.compose.runtime.Immutable

/** Timestamps below this are in seconds: some clients send them instead of milliseconds. */
private const val MIN_MILLIS_TIMESTAMP = 100_000_000_000L

@Immutable
data class Message(
    val id: Long,
    val author: String,
    val timeMillis: Long?,
    val content: MessageContent,
)

@Immutable
sealed interface MessageContent {
    data class Text(val text: String) : MessageContent
    data class Image(val link: String) : MessageContent
    data object Unsupported : MessageContent
}

fun MessageDto.toMessage(): Message = Message(
    id = id,
    author = from,
    timeMillis = time?.let { if (it < MIN_MILLIS_TIMESTAMP) it * 1000 else it },
    content = when {
        data.text != null -> MessageContent.Text(data.text.text)
        data.image?.link != null -> MessageContent.Image(data.image.link)
        else -> MessageContent.Unsupported
    },
)

fun thumbnailUrl(link: String): String = imageUrl("thumb", link)

fun fullImageUrl(link: String): String = imageUrl("img", link)

// Links are raw paths and may contain spaces, '#' or '?', so they have to be encoded.
private fun imageUrl(directory: String, link: String): String = SERVER_URL.newBuilder()
    .addPathSegment(directory)
    .addPathSegments(link)
    .build()
    .toString()
