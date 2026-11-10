package org.jellyfin.mobile.contenttags

import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

/**
 * The tags the sheet's Save button would send: the selected chips plus the typed tag.
 * Empty means Save is unavailable (nothing chosen, or the typed text isn't a valid tag).
 */
fun tagsToSave(selected: Collection<String>, typed: String): List<String> {
    val trimmed = typed.trim()
    val typedTag = if (trimmed.isEmpty()) null else TagNames.normalize(trimmed) ?: return emptyList()
    return (selected + listOfNotNull(typedTag)).distinct()
}

/** Formats a player position like the player's own clock: mm:ss, or h:mm:ss past an hour. */
fun formatPosition(positionMs: Long): String = positionMs.milliseconds.toComponents { hours, minutes, seconds, _ ->
    if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
