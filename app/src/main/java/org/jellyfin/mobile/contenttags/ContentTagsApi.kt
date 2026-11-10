package org.jellyfin.mobile.contenttags

import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.get
import org.jellyfin.sdk.api.client.extensions.post
import java.util.UUID

/**
 * Client for the Content Tags server plugin. The server scopes every call to the signed-in user.
 * Throws [org.jellyfin.sdk.api.client.exception.ApiClientException] on failure;
 * a 404 from [getTags] means the plugin isn't installed.
 */
class ContentTagsApi(private val apiClient: ApiClient) {
    suspend fun getTags(): List<TagSummary> =
        apiClient.get<List<TagSummary>>("/ContentTags/Tags").content

    suspend fun createMoment(itemId: UUID, positionTicks: Long, tags: List<String>): Moment =
        apiClient.post<Moment>(
            "/ContentTags/Moments",
            requestBody = CreateMomentRequest(itemId = itemId, positionTicks = positionTicks, tags = tags),
        ).content
}
