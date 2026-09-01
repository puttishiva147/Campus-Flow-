package com.example.data

import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GmailMessageListResponse(
    val messages: List<GmailMessageSummary>? = null,
    val nextPageToken: String? = null,
    val resultSizeEstimate: Int? = null
)

@JsonClass(generateAdapter = true)
data class GmailMessageSummary(
    val id: String,
    val threadId: String
)

@JsonClass(generateAdapter = true)
data class GmailHeader(
    val name: String,
    val value: String
)

@JsonClass(generateAdapter = true)
data class GmailBody(
    val size: Int? = null,
    val data: String? = null
)

@JsonClass(generateAdapter = true)
data class GmailPart(
    val partId: String? = null,
    val mimeType: String? = null,
    val filename: String? = null,
    val body: GmailBody? = null,
    val parts: List<GmailPart>? = null
)

@JsonClass(generateAdapter = true)
data class GmailPayload(
    val partId: String? = null,
    val mimeType: String? = null,
    val filename: String? = null,
    val headers: List<GmailHeader>? = null,
    val body: GmailBody? = null,
    val parts: List<GmailPart>? = null
)

@JsonClass(generateAdapter = true)
data class GmailMessageDetails(
    val id: String,
    val threadId: String,
    val labelIds: List<String>? = null,
    val snippet: String? = null,
    val payload: GmailPayload? = null,
    val sizeEstimate: Int? = null,
    val historyId: String? = null,
    val internalDate: String? = null
)

@JsonClass(generateAdapter = true)
data class GmailModifyRequest(
    val addLabelIds: List<String>? = null,
    val removeLabelIds: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class GmailSendRequest(
    val raw: String
)

interface GmailApiService {
    @GET("gmail/v1/users/me/messages")
    suspend fun listMessages(
        @Header("Authorization") authHeader: String,
        @Query("q") query: String? = null,
        @Query("maxResults") maxResults: Int? = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("labelIds") labelIds: List<String>? = null
    ): GmailMessageListResponse

    @GET("gmail/v1/users/me/messages/{id}")
    suspend fun getMessageDetails(
        @Header("Authorization") authHeader: String,
        @Path("id") id: String,
        @Query("format") format: String? = "full"
    ): GmailMessageDetails

    @POST("gmail/v1/users/me/messages/{id}/modify")
    suspend fun modifyMessage(
        @Header("Authorization") authHeader: String,
        @Path("id") id: String,
        @Body request: GmailModifyRequest
    ): GmailMessageDetails

    @POST("gmail/v1/users/me/messages/send")
    suspend fun sendMessage(
        @Header("Authorization") authHeader: String,
        @Body request: GmailSendRequest
    ): GmailMessageDetails

    @POST("gmail/v1/users/me/messages/{id}/trash")
    suspend fun trashMessage(
        @Header("Authorization") authHeader: String,
        @Path("id") id: String
    ): GmailMessageDetails
}

object GmailRetrofitClient {
    private const val BASE_URL = "https://gmail.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val service: GmailApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(GmailApiService::class.java)
    }
}
