package org.jellyfin.mobile.contenttags

import android.content.Context
import android.view.LayoutInflater
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jellyfin.mobile.R
import org.jellyfin.mobile.databinding.ContentTagsSheetBinding
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import timber.log.Timber
import java.util.UUID

/**
 * Bottom sheet for tagging the paused moment. It opens with the current moment's tags checked; the user can
 * Clear them, Update that moment with the checked set, or make a New moment here. [onDismissed] runs once
 * when the sheet closes, whether saved or cancelled.
 */
class ContentTagsSheet(
    context: Context,
    private val scope: CoroutineScope,
    private val api: ContentTagsApi,
    private val itemId: UUID,
    private val positionMs: Long,
    private val onDismissed: () -> Unit,
) {
    private val dialog = BottomSheetDialog(context, R.style.ContentTagsSheetTheme)
    private val binding = ContentTagsSheetBinding.inflate(LayoutInflater.from(dialog.context))
    private val jobs = mutableListOf<Job>()
    private val positionTicks = positionMs * TICKS_PER_MS
    private var current: Moment? = null

    // Once the user has checked, typed or cleared, a late current moment doesn't overwrite their choice.
    private var userChanged = false

    init {
        dialog.setContentView(binding.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.setOnDismissListener {
            jobs.forEach { it.cancel() }
            onDismissed()
        }

        binding.title.text = dialog.context.getString(R.string.content_tags_sheet_title, formatPosition(positionMs))
        binding.newButton.text = dialog.context.getString(R.string.content_tags_new, formatPosition(positionMs))
        binding.updateButton.text = dialog.context.getString(R.string.content_tags_update, "")
        binding.newTagInput.filters = TagNames.inputFilters
        binding.newTagInput.doAfterTextChanged {
            if (binding.newTagInput.hasFocus()) userChanged = true
            refreshButtons()
        }
        binding.cancelButton.setOnClickListener { dialog.dismiss() }
        binding.clearButton.setOnClickListener {
            userChanged = true
            binding.tagChips.clearCheck()
            binding.newTagInput.text?.clear()
            refreshButtons()
        }
        binding.updateButton.setOnClickListener { submit(update = true) }
        binding.newButton.setOnClickListener { submit(update = false) }
    }

    fun show() {
        dialog.show()
        load()
    }

    fun dismiss() {
        dialog.dismiss()
    }

    private fun selectedTags(): List<String> =
        binding.tagChips.checkedChipIds.mapNotNull { id -> binding.tagChips.findViewById<Chip>(id)?.text?.toString() }

    private fun tagsToSend(): List<String> =
        tagsToSave(selectedTags(), binding.newTagInput.text?.toString().orEmpty())

    private fun refreshButtons() {
        val hasInput = selectedTags().isNotEmpty() || !binding.newTagInput.text.isNullOrBlank()
        val state = sheetButtons(hasInput, tagsToSend(), current, positionTicks, binding.loading.isVisible)
        binding.clearButton.isEnabled = state.clear
        binding.updateButton.isEnabled = state.update
        binding.newButton.isEnabled = state.create
    }

    private fun setBusy(busy: Boolean) {
        binding.loading.isVisible = busy
        refreshButtons()
    }

    private fun showError(message: Int) {
        binding.error.setText(message)
        binding.error.isVisible = true
    }

    private fun load() {
        setBusy(true)
        jobs += scope.launch {
            try {
                val tags = api.getTags()
                binding.yourTagsLabel.isVisible = tags.isNotEmpty()
                for (tag in tags) {
                    val chip = Chip(dialog.context, null, com.google.android.material.R.attr.chipStyle).apply {
                        id = android.view.View.generateViewId()
                        text = tag.name
                        isCheckable = true
                        setOnCheckedChangeListener { view, _ ->
                            if (view.isPressed) userChanged = true
                            refreshButtons()
                        }
                    }
                    binding.tagChips.addView(chip)
                }
                loadCurrent()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiClientException) {
                Timber.e(e, "Failed to load content tags")
                showError(errorMessage(e, R.string.content_tags_load_failed))
            } finally {
                setBusy(false)
            }
        }
    }

    // A failure here only leaves the sheet add-only (no current moment, New still works).
    private suspend fun loadCurrent() {
        val moment = try {
            api.getCurrentMoment(itemId, positionTicks)
        } catch (e: ApiClientException) {
            Timber.e(e, "Failed to load the current moment")
            null
        } ?: return
        current = moment
        if (!userChanged) {
            binding.tagChips.children.filterIsInstance<Chip>().forEach { chip ->
                chip.isChecked = chip.text.toString() in moment.tags
            }
        }
        val time = formatPosition(moment.positionTicks / TICKS_PER_MS)
        binding.currentMoment.text =
            dialog.context.getString(R.string.content_tags_current_moment, time, moment.tags.joinToString(", "))
        binding.currentMoment.isVisible = true
        binding.updateButton.text = dialog.context.getString(R.string.content_tags_update, time)
    }

    private fun submit(update: Boolean) {
        val tags = tagsToSend()
        val target = current
        val state = sheetButtons(true, tags, target, positionTicks, binding.loading.isVisible)
        if (!(if (update) state.update else state.create)) return
        binding.error.isVisible = false
        setBusy(true)
        jobs += scope.launch {
            try {
                if (update && target != null) {
                    api.replaceTags(target.momentId, tags)
                } else {
                    api.createMoment(itemId, positionTicks, tags)
                }
                dialog.dismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiClientException) {
                Timber.e(e, "Failed to save content tag")
                showError(errorMessage(e, R.string.content_tags_save_failed))
                setBusy(false)
            }
        }
    }

    private fun errorMessage(e: ApiClientException, fallback: Int): Int {
        // GET /ContentTags/Tags only 404s when the plugin isn't installed
        val pluginMissing = e is InvalidStatusException && e.status == HTTP_NOT_FOUND
        return when {
            pluginMissing && fallback == R.string.content_tags_load_failed -> R.string.content_tags_unavailable
            else -> fallback
        }
    }

    private companion object {
        const val TICKS_PER_MS = 10_000L
        const val HTTP_NOT_FOUND = 404
    }
}
