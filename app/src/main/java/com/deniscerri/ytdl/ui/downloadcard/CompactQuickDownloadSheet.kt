package com.deniscerri.ytdl.ui.downloadcard

import android.content.DialogInterface
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import com.deniscerri.ytdl.R
import com.deniscerri.ytdl.database.enums.DownloadType
import com.deniscerri.ytdl.database.models.Format
import com.deniscerri.ytdl.database.models.ResultItem
import com.deniscerri.ytdl.database.repository.DownloadRepository
import com.deniscerri.ytdl.database.viewmodel.DownloadCardViewModel
import com.deniscerri.ytdl.database.viewmodel.DownloadViewModel
import com.deniscerri.ytdl.database.viewmodel.FormatViewModel
import com.deniscerri.ytdl.database.viewmodel.ResultViewModel
import com.deniscerri.ytdl.receiver.ShareActivity
import com.deniscerri.ytdl.util.Extensions.loadThumbnail
import com.deniscerri.ytdl.util.FileUtil
import com.deniscerri.ytdl.util.FormatUtil
import com.deniscerri.ytdl.util.UiUtil
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Compact Quick Download bottom sheet shown when a link is shared to the app.
 *
 * It does not own a download engine: items are built by [DownloadViewModel.createDownloadItemFromResult]
 * (so every saved setting, cookie, template and preference still applies) and queued with
 * [DownloadViewModel.queueDownloads]. "Advanced settings" hands over to the full [DownloadBottomSheetDialog].
 */
class CompactQuickDownloadSheet : BottomSheetDialogFragment() {

    private lateinit var downloadViewModel: DownloadViewModel
    private lateinit var resultViewModel: ResultViewModel
    private lateinit var downloadCardViewModel: DownloadCardViewModel
    private lateinit var formatViewModel: FormatViewModel
    private lateinit var prefs: SharedPreferences

    private lateinit var thumbView: ImageView
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var progress: View
    private lateinit var videoChip: TextView
    private lateinit var audioChip: TextView
    private lateinit var qualityView: TextView
    private lateinit var sizeView: TextView
    private lateinit var downloadBtn: TextView
    private lateinit var containerView: TextView
    private lateinit var durationView: TextView

    private var result: ResultItem? = null
    private var type: DownloadType = DownloadType.video
    private var selectedFormat: Format? = null
    private var selectedContainer: String? = null   // null = saved default container
    private var handedOver = false
    private var starting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val owner = requireActivity()
        downloadViewModel = ViewModelProvider(owner)[DownloadViewModel::class.java]
        resultViewModel = ViewModelProvider(owner)[ResultViewModel::class.java]
        downloadCardViewModel = ViewModelProvider(owner)[DownloadCardViewModel::class.java]
        formatViewModel = ViewModelProvider(owner)[FormatViewModel::class.java]
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        result = downloadCardViewModel.resultItem
        val given = arguments?.getSerializable("type") as? DownloadType
        type = if (given == DownloadType.audio) DownloadType.audio else DownloadType.video
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.compact_quick_download, container, false)
    }

    override fun onStart() {
        super.onStart()
        val d = dialog as? BottomSheetDialog ?: return
        val sheet = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
        sheet.setBackgroundColor(Color.TRANSPARENT)
        val dm = resources.displayMetrics
        val behavior = BottomSheetBehavior.from(sheet)
        behavior.skipCollapsed = true
        behavior.maxWidth = (560 * dm.density).toInt()          // centred, not edge to edge on the unfolded screen
        behavior.maxHeight = (dm.heightPixels * 0.62f).toInt()   // never takes over the whole screen
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        d.window?.navigationBarColor = Color.parseColor("#FF07040E")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val current = result
        if (current == null) {
            dismiss()
            return
        }

        thumbView = view.findViewById(R.id.compact_thumb)
        titleView = view.findViewById(R.id.compact_title)
        subtitleView = view.findViewById(R.id.compact_subtitle)
        progress = view.findViewById(R.id.compact_progress)
        videoChip = view.findViewById(R.id.compact_type_video)
        audioChip = view.findViewById(R.id.compact_type_audio)
        qualityView = view.findViewById(R.id.compact_quality)
        sizeView = view.findViewById(R.id.compact_size)
        downloadBtn = view.findViewById(R.id.compact_download)
        containerView = view.findViewById(R.id.compact_container)
        durationView = view.findViewById(R.id.compact_duration)

        view.findViewById<View>(R.id.compact_close).setOnClickListener { dismiss() }
        videoChip.setOnClickListener { switchType(DownloadType.video) }
        audioChip.setOnClickListener { switchType(DownloadType.audio) }
        qualityView.setOnClickListener { showQualityMenu(it) }
        containerView.setOnClickListener { showContainerMenu(it) }
        downloadBtn.setOnClickListener { startDownload(null) }
        view.findViewById<View>(R.id.compact_schedule).setOnClickListener {
            val r = result ?: return@setOnClickListener
            UiUtil.showDatePicker(parentFragmentManager, prefs) { chosen -> startDownload(chosen) }
        }
        view.findViewById<View>(R.id.compact_advanced).setOnClickListener { openAdvanced() }

        if (isAudioOnly(current)) type = DownloadType.audio
        restoreRemembered()
        refreshAll()

        // fetch the missing info exactly like the full card does
        if (current.title.isEmpty() && !resultViewModel.updatingData.value) {
            lifecycleScope.launch(Dispatchers.IO) { resultViewModel.updateItemData(current) }
        } else if (usesGenericFormats(current) && prefs.getBoolean("update_formats", false)) {
            formatViewModel.updateFormats(listOf(current.url))
        }

        lifecycleScope.launch {
            resultViewModel.updatingData.collectLatest { setLoading(it) }
        }

        lifecycleScope.launch {
            resultViewModel.updateResultData.collectLatest { list ->
                if (list == null) return@collectLatest
                if (list.size == 1 && list[0] != null) {
                    val res = list[0]!!
                    result = res
                    downloadCardViewModel.setResultItem(res)
                    if (isAudioOnly(res)) type = DownloadType.audio
                    selectedFormat = null
                    restoreRemembered()
                    refreshAll()
                    if (usesGenericFormats(res) && prefs.getBoolean("update_formats", false)) {
                        formatViewModel.updateFormats(listOf(res.url))
                    }
                } else if (list.size > 1) {
                    val ids = list.filterNotNull().map { it.id }.toLongArray()
                    handedOver = true
                    (activity as? ShareActivity)?.openPlaylistSelection(ids)
                    dismissAllowingStateLoss()
                }
                resultViewModel.updateResultData.emit(null)
            }
        }

        lifecycleScope.launch {
            resultViewModel.uiState.collectLatest { res ->
                val message = res.errorMessage ?: return@collectLatest
                runCatching {
                    UiUtil.handleNoResults(
                        requireActivity(), message,
                        url = result?.url,
                        continueAnyway = true,
                        continued = {},
                        cookieFetch = {},
                        closed = { dismissAllowingStateLoss() }
                    )
                }
                resultViewModel.uiState.update { it.copy(errorMessage = null) }
            }
        }

        lifecycleScope.launch {
            formatViewModel.formatUpdates.collect { event ->
                if (event is FormatViewModel.FormatUpdateEvent.Updated && event.url == result?.url && event.formats.isNotEmpty()) {
                    result?.formats = event.formats
                    if (result?.let { isAudioOnly(it) } == true) type = DownloadType.audio
                    refreshAll()
                }
            }
        }
    }

    // ---------- state ----------

    private fun usesGenericFormats(r: ResultItem) =
        r.formats.isEmpty() || r.formats.any { it.format_note.contains("ytdlnisgeneric") }

    private fun isAudioOnly(r: ResultItem) =
        r.formats.isNotEmpty() && r.formats.none { !it.format_note.contains("audio") }

    private fun setLoading(loading: Boolean) {
        progress.isVisible = loading
        downloadBtn.isEnabled = !loading && !starting
        downloadBtn.alpha = if (downloadBtn.isEnabled) 1f else 0.5f
        if (loading) titleView.text = getString(R.string.compact_loading)
    }

    private fun switchType(newType: DownloadType) {
        val r = result ?: return
        if (newType == DownloadType.video && isAudioOnly(r)) {
            Toast.makeText(requireContext(), getString(R.string.audio_only_item), Toast.LENGTH_SHORT).show()
            return
        }
        if (type == newType) return
        type = newType
        prefs.edit().putString("last_used_download_type", type.toString()).apply()
        selectedFormat = null
        selectedContainer = null
        restoreRemembered()
        refreshAll()
    }

    private fun refreshAll() {
        val r = result ?: return
        titleView.text = r.title.ifBlank { r.url }
        subtitleView.text = listOf(r.author, r.website).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        durationView.isVisible = r.duration.isNotBlank()
        durationView.text = r.duration
        if (r.thumb.isNotBlank()) thumbView.loadThumbnail(prefs.getBoolean("hide_thumbnails", false), r.thumb)
        videoChip.isSelected = type == DownloadType.video
        audioChip.isSelected = type == DownloadType.audio
        videoChip.alpha = if (isAudioOnly(r)) 0.35f else 1f
        refreshQuality()
    }

    private fun refreshQuality() {
        val r = result ?: return
        val effective = effectiveFormat(r)
        val label = selectedFormat?.let { labelOf(it) } ?: getString(R.string.compact_best)
        qualityView.text = label
        containerView.text = (selectedContainer ?: prefs.getString(containerPrefKey(), "")).orEmpty()
            .ifBlank { effective.container.takeIf { it.isNotBlank() && it != "Default" } ?: getString(R.string.compact_default) }
            .uppercase()
        sizeView.isVisible = effective.filesize > 1
        if (sizeView.isVisible) sizeView.text = "≈ ${FileUtil.convertFileSize(effective.filesize)}"
    }

    private fun effectiveFormat(r: ResultItem): Format =
        selectedFormat ?: downloadViewModel.getFormat(r.formats, type, r.url)

    // ---------- quality options (only what the content really offers) ----------

    private fun heightOf(f: Format): Int =
        f.height ?: Regex("(\\d{3,4})p").find(f.format_note)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    private fun labelOf(f: Format): String {
        if (type == DownloadType.video) {
            val h = heightOf(f)
            return if (h > 0) "${h}p" else f.format_note.ifBlank { f.format_id }
        }
        val abr = f.tbr?.toDoubleOrNull()?.toInt()
        val rate = if (abr != null && abr > 0) "${abr}k" else f.format_note.ifBlank { f.format_id }
        return "${f.container.uppercase()} $rate".trim()
    }

    private fun options(): List<Format> {
        val r = result ?: return emptyList()
        val util = FormatUtil(requireContext())
        return if (type == DownloadType.video) {
            val list = r.formats.filter { it.vcodec.isNotBlank() && it.vcodec != "none" }
                .ifEmpty { util.getGenericVideoFormats(resources) }
            list.groupBy { labelOf(it) }
                .map { entry -> entry.value.maxByOrNull { it.filesize }!! }
                .sortedByDescending { heightOf(it) }
        } else {
            val list = r.formats.filter { it.vcodec.isBlank() || it.vcodec == "none" }
                .ifEmpty { util.getGenericAudioFormats(resources) }
            list.groupBy { labelOf(it) }
                .map { entry -> entry.value.maxByOrNull { it.filesize }!! }
                .sortedByDescending { it.filesize }
                .take(6)
        }
    }

    private fun showQualityMenu(anchor: View) {
        val opts = options()
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(0, 0, 0, getString(R.string.compact_best)).apply { isCheckable = true; isChecked = selectedFormat == null }
        opts.forEachIndexed { i, f ->
            val size = if (f.filesize > 1) "  (${FileUtil.convertFileSize(f.filesize)})" else ""
            popup.menu.add(0, i + 1, i + 1, labelOf(f) + size).apply {
                isCheckable = true
                isChecked = selectedFormat?.let { labelOf(it) == labelOf(f) } == true
            }
        }
        popup.menu.add(1, REMEMBER_ID, Int.MAX_VALUE, getString(R.string.compact_remember)).apply {
            isCheckable = true
            isChecked = prefs.getBoolean(PREF_REMEMBER, true)
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                REMEMBER_ID -> prefs.edit().putBoolean(PREF_REMEMBER, !item.isChecked).apply()
                0 -> { selectedFormat = null; rememberChoice(); refreshQuality() }
                else -> { selectedFormat = opts.getOrNull(item.itemId - 1); rememberChoice(); refreshQuality() }
            }
            true
        }
        popup.show()
    }

    private fun prefKey() = if (type == DownloadType.video) PREF_LAST_VIDEO else PREF_LAST_AUDIO

    private fun rememberChoice() {
        if (!prefs.getBoolean(PREF_REMEMBER, true)) return
        prefs.edit().putString(prefKey(), selectedFormat?.let { labelOf(it) } ?: "").apply()
    }

    /** Re-selects the last used quality when it is still offered by this content. */
    private fun restoreRemembered() {
        if (!prefs.getBoolean(PREF_REMEMBER, true)) return
        val saved = prefs.getString(prefKey(), "").orEmpty()
        selectedFormat = if (saved.isBlank()) null else options().firstOrNull { labelOf(it) == saved }
    }

    private fun containerPrefKey() = if (type == DownloadType.video) "video_format" else "audio_format"

    private fun showContainerMenu(anchor: View) {
        val names = resources.getStringArray(if (type == DownloadType.video) R.array.video_containers else R.array.audio_containers)
        val values = resources.getStringArray(if (type == DownloadType.video) R.array.video_containers_values else R.array.audio_containers_values)
        val current = selectedContainer ?: prefs.getString(containerPrefKey(), "").orEmpty()
        val popup = PopupMenu(requireContext(), anchor)
        names.forEachIndexed { i, name ->
            popup.menu.add(0, i, i, name).apply { isCheckable = true; isChecked = values.getOrNull(i) == current }
        }
        popup.setOnMenuItemClickListener { item ->
            selectedContainer = values.getOrNull(item.itemId) ?: ""
            refreshQuality()
            true
        }
        popup.show()
    }

    // ---------- actions ----------

    private fun startDownload(scheduleAt: Calendar?) {
        val r = result ?: return
        if (starting) return
        starting = true
        downloadBtn.isEnabled = false
        downloadBtn.alpha = 0.5f
        lifecycleScope.launch {
            resultViewModel.cancelUpdateItemData()
            formatViewModel.cancelUpdateFormats()
            val queueResult = withContext(Dispatchers.IO) {
                val item = downloadViewModel.createDownloadItemFromResult(result = r, givenType = type)
                selectedFormat?.let { item.format = it.copy() }
                selectedContainer?.let { item.container = it }
                val items = mutableListOf(item)
                if (type == DownloadType.video && item.videoPreferences.alsoDownloadAsAudio) {
                    items.add(downloadViewModel.createDownloadItemFromResult(result = r, givenType = DownloadType.audio))
                }
                if (scheduleAt != null) {
                    items.forEach {
                        it.status = DownloadRepository.Status.Scheduled.toString()
                        it.downloadStartTime = scheduleAt.timeInMillis
                    }
                }
                downloadViewModel.queueDownloads(items, false)
            }
            if (queueResult.message.isNotBlank()) {
                Toast.makeText(requireContext(), queueResult.message, Toast.LENGTH_LONG).show()
            }
            if (queueResult.duplicateDownloadIDs.isNotEmpty()) {
                handedOver = true
                (activity as? ShareActivity)?.openDuplicates(ArrayList(queueResult.duplicateDownloadIDs))
            } else {
                Toast.makeText(requireContext(), getString(R.string.compact_started), Toast.LENGTH_SHORT).show()
            }
            dismissAllowingStateLoss()
        }
    }

    private fun openAdvanced() {
        val r = result ?: return
        handedOver = true
        downloadCardViewModel.setResultItem(r)
        downloadCardViewModel.setDownloadItem(null)
        (activity as? ShareActivity)?.openFullDownloadCard(type)
        dismissAllowingStateLoss()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!handedOver) {
            lifecycleScope.launch {
                resultViewModel.cancelUpdateItemData()
                formatViewModel.cancelUpdateFormats()
            }
            activity?.finish()
        }
    }

    companion object {
        private const val REMEMBER_ID = 9999
        private const val PREF_REMEMBER = "compact_remember_last"
        private const val PREF_LAST_VIDEO = "compact_last_video"
        private const val PREF_LAST_AUDIO = "compact_last_audio"
    }
}
