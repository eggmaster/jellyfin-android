package org.jellyfin.mobile.contenttags

import android.content.Context
import android.view.LayoutInflater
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
 * Bottom sheet for tagging the paused moment: pick existing tags and/or type a new one, then save.
 * [onDismissed] runs once when the sheet closes, whether saved or cancelled.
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

    init {
        dialog.setContentView(binding.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.setOnDismissListener {
            jobs.forEach { it.cancel() }
            onDismissed()
        }

        binding.title.text = dialog.context.getString(R.string.content_tags_sheet_title, formatPosition(positionMs))
        binding.newTagInput.filters = TagNames.inputFilters
        binding.newTagInput.doAfterTextChanged { updateSaveButton() }
        binding.cancelButton.setOnClickListener { dialog.dismiss() }
        binding.saveButton.setOnClickListener { save() }
    }

    fun show() {
        dialog.show()
        loadTags()
    }

    fun dismiss() {
        dialog.dismiss()
    }

    private fun selectedTags(): List<String> =
        binding.tagChips.checkedChipIds.mapNotNull { id -> binding.tagChips.findViewById<Chip>(id)?.text?.toString() }

    private fun tagsToSend(): List<String> =
        tagsToSave(selectedTags(), binding.newTagInput.text?.toString().orEmpty())

    private fun updateSaveButton() {
        binding.saveButton.isEnabled = !binding.loading.isVisible && tagsToSend().isNotEmpty()
    }

    private fun setBusy(busy: Boolean) {
        binding.loading.isVisible = busy
        updateSaveButton()
    }

    private fun showError(message: Int) {
        binding.error.setText(message)
        binding.error.isVisible = true
    }

    private fun loadTags() {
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
                        setOnCheckedChangeListener { _, _ -> updateSaveButton() }
                    }
                    binding.tagChips.addView(chip)
                }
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

    private fun save() {
        val tags = tagsToSend()
        if (tags.isEmpty()) return
        binding.error.isVisible = false
        setBusy(true)
        jobs += scope.launch {
            try {
                api.createMoment(itemId, positionMs * TICKS_PER_MS, tags)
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
