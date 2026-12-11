package org.jellyfin.mobile.contenttags

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.extensions.get
import org.jellyfin.sdk.api.client.extensions.post
import java.util.UUID

/**
 * Client for the Content Tags server plugin. The server scopes every call to the signed-in user.
 * Throws [org.jellyfin.sdk.api.client.exception.ApiClientException] on failure;
 * a 404 from [getTags] means the plugin isn't installed.
 * Calls run on [ioDispatcher]: the SDK reads the response body on the resuming thread, and doing that
 * on the main thread throws NetworkOnMainThreadException.
 */
class ContentTagsApi(
    private val apiClient: ApiClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun getTags(): List<TagSummary> = withContext(ioDispatcher) {
        apiClient.get<List<TagSummary>>("/ContentTags/Tags").content
    }

    suspend fun createMoment(
        itemId: UUID,
        positionTicks: Long,
        tags: List<String>,
    ): Moment = withContext(ioDispatcher) {
        apiClient.post<Moment>(
            "/ContentTags/Moments",
            requestBody = CreateMomentRequest(itemId = itemId, positionTicks = positionTicks, tags = tags),
        ).content
    }

    /** The caller's current moment in a video at a position, or null if there is none (204). */
    suspend fun getCurrentMoment(itemId: UUID, positionTicks: Long): Moment? = withContext(ioDispatcher) {
        val response = apiClient.request(
            HttpMethod.GET,
            "/ContentTags/Items/{itemId}/Moments/Current",
            mapOf("itemId" to itemId),
            mapOf("positionTicks" to positionTicks),
            null,
        )
        if (response.status == HTTP_NO_CONTENT) null else response.createContent<Moment>()
    }

    /** Replaces a moment's tags with exactly this set. POST, because the SDK can't send PUT. */
    suspend fun replaceTags(momentId: Long, tags: List<String>): Moment = withContext(ioDispatcher) {
        apiClient.request(
            HttpMethod.POST,
            "/ContentTags/Moments/{momentId}/Tags",
            mapOf("momentId" to momentId),
            emptyMap(),
            ReplaceTagsRequest(tags = tags),
        ).createContent<Moment>()
    }

    private companion object {
        const val HTTP_NO_CONTENT = 204
    }
}
