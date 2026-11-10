package org.jellyfin.mobile.contenttags

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.util.UUID

class ContentTagsModelsTest : FunSpec({
    test("create request uses the server's PascalCase keys") {
        val json = Json.encodeToJsonElement(
            CreateMomentRequest.serializer(),
            CreateMomentRequest(itemId = UUID.randomUUID(), positionTicks = 1L, tags = listOf("barking")),
        )

        json.jsonObject.keys shouldBe setOf("ItemId", "PositionTicks", "Tags")
    }
})
