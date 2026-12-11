package org.jellyfin.mobile.contenttags

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.serializer.UUIDSerializer
import java.util.UUID

// Wire format of the Content Tags server plugin (Jellyfin's PascalCase JSON).

@Serializable
data class TagSummary(
    @SerialName("Name") val name: String,
    @SerialName("MomentCount") val momentCount: Int,
)

@Serializable
data class Moment(
    @SerialName("MomentId") val momentId: Long,
    @SerialName("ItemId") @Serializable(with = UUIDSerializer::class) val itemId: UUID,
    @SerialName("ItemName") val itemName: String,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("Tags") val tags: List<String>,
)

@Serializable
data class CreateMomentRequest(
    @SerialName("ItemId") @Serializable(with = UUIDSerializer::class) val itemId: UUID,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("Tags") val tags: List<String>,
)

@Serializable
data class ReplaceTagsRequest(
    @SerialName("Tags") val tags: List<String>,
)
