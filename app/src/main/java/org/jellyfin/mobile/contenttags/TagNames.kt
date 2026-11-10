package org.jellyfin.mobile.contenttags

import android.text.InputFilter

/**
 * The Content Tags name rule, shared with the server plugin:
 * ASCII letters, digits and underscores, 1-64 characters, stored lowercase.
 */
object TagNames {
    const val MAX_LENGTH = 64

    private val validPattern = Regex("[A-Za-z0-9_]+")
    private val disallowed = Regex("[^A-Za-z0-9_]")

    /** Returns the lowercase tag name, or null if [input] isn't a valid tag name. */
    fun normalize(input: String): String? =
        if (input.length in 1..MAX_LENGTH && validPattern.matches(input)) input.lowercase() else null

    /** Drops every character a tag name can't contain. */
    fun filterInput(input: CharSequence): String = input.replace(disallowed, "")

    /** Keeps the text field to allowed characters and [MAX_LENGTH]. */
    val inputFilters: Array<InputFilter>
        get() = arrayOf(
            InputFilter { source, start, end, _, _, _ ->
                val slice = source.subSequence(start, end)
                val filtered = filterInput(slice)
                if (filtered.length == slice.length) null else filtered
            },
            InputFilter.LengthFilter(MAX_LENGTH),
        )
}
