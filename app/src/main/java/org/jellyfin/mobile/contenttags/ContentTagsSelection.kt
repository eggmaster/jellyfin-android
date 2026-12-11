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

/** Same value as the plugin's SameMomentWindowTicks: tagging this close to a moment reuses it. */
const val SAME_MOMENT_WINDOW_TICKS = 5_000_000L

data class SheetButtons(val clear: Boolean, val update: Boolean, val create: Boolean)

/**
 * Which of Clear / Update / New are enabled. [hasInput]: any chip checked or text typed;
 * [tags]: what would be sent. Update needs a current moment; New is off within the same-moment
 * window, where the server would merge anyway.
 */
fun sheetButtons(
    hasInput: Boolean,
    tags: List<String>,
    current: Moment?,
    positionTicks: Long,
    busy: Boolean,
): SheetButtons {
    val ready = tags.isNotEmpty() && !busy
    val atCurrent = current != null &&
        kotlin.math.abs(current.positionTicks - positionTicks) <= SAME_MOMENT_WINDOW_TICKS
    return SheetButtons(clear = hasInput, update = ready && current != null, create = ready && !atCurrent)
}
