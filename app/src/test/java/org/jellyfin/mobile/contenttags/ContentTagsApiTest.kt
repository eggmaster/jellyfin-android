package org.jellyfin.mobile.contenttags

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.asCoroutineDispatcher
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import java.util.UUID
import java.util.concurrent.Executors

class ContentTagsApiTest : FunSpec({
    val itemId = UUID.fromString("0a1b2c3d-4e5f-6071-8293-a4b5c6d7e8f9")

    test("getTags decodes the tag list") {
        val client = mockk<ApiClient>()
        coEvery { client.request(HttpMethod.GET, "/ContentTags/Tags", any(), any(), null) } returns
            RawResponse("""[{"Name":"barking","MomentCount":3}]""".toByteArray(), 200, emptyMap())

        ContentTagsApi(client).getTags() shouldBe listOf(TagSummary(name = "barking", momentCount = 3))
    }

    test("createMoment posts item, ticks and tags and decodes the moment") {
        val client = mockk<ApiClient>()
        val body = slot<Any>()
        coEvery { client.request(HttpMethod.POST, "/ContentTags/Moments", any(), any(), capture(body)) } returns
            RawResponse(MOMENT_JSON.toByteArray(), 200, emptyMap())

        val moment = ContentTagsApi(client).createMoment(itemId, 12_340_000L, listOf("barking"))

        body.captured shouldBe CreateMomentRequest(
            itemId = itemId,
            positionTicks = 12_340_000L,
            tags = listOf("barking"),
        )
        moment shouldBe Moment(
            momentId = 7,
            itemId = itemId,
            itemName = "Rex",
            positionTicks = 12_340_000L,
            tags = listOf("barking"),
        )
    }

    // Regression: the SDK reads the response body on whatever thread resumes the call; on the main
    // thread that crashed the app with NetworkOnMainThreadException.
    test("requests run on the IO dispatcher, not the caller's thread") {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "content-tags-io") }
        val io = executor.asCoroutineDispatcher()
        val threads = mutableListOf<String>()
        val client = mockk<ApiClient>()
        coEvery { client.request(HttpMethod.GET, "/ContentTags/Tags", any(), any(), null) } answers {
            threads += Thread.currentThread().name.substringBefore(" @") // drop coroutine debug suffix
            RawResponse("[]".toByteArray(), 200, emptyMap())
        }
        coEvery { client.request(HttpMethod.POST, "/ContentTags/Moments", any(), any(), any()) } answers {
            threads += Thread.currentThread().name.substringBefore(" @")
            RawResponse(MOMENT_JSON.toByteArray(), 200, emptyMap())
        }

        try {
            val api = ContentTagsApi(client, io)
            api.getTags()
            api.createMoment(itemId, 1L, listOf("barking"))
        } finally {
            io.close()
        }

        threads shouldBe listOf("content-tags-io", "content-tags-io")
    }
})

private const val MOMENT_JSON =
    """{"MomentId":7,"ItemId":"0a1b2c3d4e5f60718293a4b5c6d7e8f9","ItemName":"Rex",""" +
        """"PositionTicks":12340000,"Tags":["barking"]}"""
