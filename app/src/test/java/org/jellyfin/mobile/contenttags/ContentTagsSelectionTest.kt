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

    context("sheetButtons") {
        val itemId = java.util.UUID.randomUUID()
        fun at(ticks: Long) = Moment(
            momentId = 1,
            itemId = itemId,
            itemName = "Rex",
            positionTicks = ticks,
            tags = listOf("a"),
        )
        val pos = 200_000_000L

        test("nothing ticked or typed disables everything") {
            sheetButtons(false, emptyList(), at(100_000_000L), pos, false) shouldBe SheetButtons(false, false, false)
        }

        test("no Update without a current moment") {
            sheetButtons(true, listOf("a"), null, pos, false) shouldBe
                SheetButtons(clear = true, update = false, create = true)
        }

        test("all enabled with a current moment 10 s back") {
            sheetButtons(true, listOf("a"), at(pos - 100_000_000L), pos, false) shouldBe SheetButtons(true, true, true)
        }

        test("New is off within the same-moment window, inclusive") {
            SAME_MOMENT_WINDOW_TICKS shouldBe 5_000_000L
            sheetButtons(true, listOf("a"), at(pos - 5_000_000L), pos, false).create shouldBe false
            sheetButtons(true, listOf("a"), at(pos + 5_000_000L), pos, false).create shouldBe false
            sheetButtons(true, listOf("a"), at(pos - 5_000_001L), pos, false).create shouldBe true
        }

        test("busy turns Update and New off but not Clear") {
            sheetButtons(true, listOf("a"), at(0L), pos, true) shouldBe
                SheetButtons(clear = true, update = false, create = false)
        }

        test("typed text that isn't a valid tag still allows Clear only") {
            sheetButtons(true, emptyList(), at(0L), pos, false) shouldBe
                SheetButtons(clear = true, update = false, create = false)
        }
    }
})
