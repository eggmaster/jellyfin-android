package org.jellyfin.mobile.contenttags

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

class ContentTagsSelectionTest : FunSpec({
    test("selected chips plus a typed new tag, normalized and de-duplicated") {
        tagsToSave(listOf("barking", "digging"), "Howling") shouldBe listOf("barking", "digging", "howling")
        tagsToSave(listOf("barking"), "Barking") shouldBe listOf("barking")
    }

    test("blank typed text is ignored") {
        tagsToSave(listOf("barking"), "") shouldBe listOf("barking")
        tagsToSave(listOf("barking"), "   ") shouldBe listOf("barking")
    }

    test("nothing to save when nothing is selected or typed") {
        tagsToSave(emptyList(), "").shouldBeEmpty()
    }

    test("an invalid typed tag means nothing can be saved") {
        tagsToSave(listOf("barking"), "a".repeat(65)).shouldBeEmpty()
    }

    test("positions format like the player clock") {
        formatPosition(0) shouldBe "00:00"
        formatPosition(767_000) shouldBe "12:47"
        formatPosition(3_723_000) shouldBe "1:02:03"
    }
})
