package org.jellyfin.mobile.contenttags

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TagNamesTest : FunSpec({
    test("valid names are lowercased") {
        TagNames.normalize("barking") shouldBe "barking"
        TagNames.normalize("Barking") shouldBe "barking"
        TagNames.normalize("tag_with_underscores") shouldBe "tag_with_underscores"
        TagNames.normalize("dig2") shouldBe "dig2"
    }

    test("invalid names are rejected") {
        listOf("", "has space", "émoji", "dash-ed", " barking", "barking\n").forEach {
            TagNames.normalize(it) shouldBe null
        }
    }

    test("length limit is 64") {
        TagNames.normalize("a".repeat(64)) shouldBe "a".repeat(64)
        TagNames.normalize("a".repeat(65)) shouldBe null
    }

    test("input filter drops disallowed characters") {
        TagNames.filterInput("Bark ing!") shouldBe "Barking"
        TagNames.filterInput("dög_2") shouldBe "dg_2"
    }
})
