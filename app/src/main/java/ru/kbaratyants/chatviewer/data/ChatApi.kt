package ru.kbaratyants.chatviewer.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

val SERVER_URL: HttpUrl = "https://faerytea.name/".toHttpUrl()

interface ChatApi {
    @GET("channels")
    suspend fun channels(): List<String>

    /** Newest first. Without [olderThan] returns the latest messages of the channel. */
    @GET("channel/{name}?reverse=true")
    suspend fun messages(
        @Path("name") channel: String,
        @Query("limit") limit: Int,
        @Query("lastKnownId") olderThan: Long?,
    ): List<MessageDto>
}

@Serializable
data class MessageDto(
    val id: Long,
    val from: String = "",
    val data: MessageDataDto = MessageDataDto(),
    val time: Long? = null,
)

@Serializable
data class MessageDataDto(
    @SerialName("Text") val text: TextDto? = null,
    @SerialName("Image") val image: ImageDto? = null,
)

@Serializable
data class TextDto(val text: String = "")

@Serializable
data class ImageDto(val link: String? = null)

private val json = Json { ignoreUnknownKeys = true }

fun createChatApi(baseUrl: HttpUrl = SERVER_URL): ChatApi = Retrofit.Builder()
    .baseUrl(baseUrl)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()
    .create()
