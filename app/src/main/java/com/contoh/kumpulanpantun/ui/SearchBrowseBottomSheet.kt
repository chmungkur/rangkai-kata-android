package com.contoh.kumpulanpantun.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import androidx.recyclerview.widget.LinearLayoutManager
import com.contoh.kumpulanpantun.MainActivity
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.adapter.QuoteSearchAdapter
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.databinding.BottomSheetSearchBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.CustomQuoteManager
import com.contoh.kumpulanpantun.preferences.FavoriteManager
import com.contoh.kumpulanpantun.utils.EdgeToEdgeHelper
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchBrowseBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var searchAdapter: QuoteSearchAdapter
    private lateinit var favoriteManager: FavoriteManager
    private var allItems: List<QuoteSearchItem> = emptyList()
    private var selectedCategory: CategoryType? = null
    private var customOnly: Boolean = false
    private var currentQuery: String = ""
    private val searchHandler = Handler(Looper.getMainLooper())
    private var pendingSearchRunnable: Runnable? = null

    private var nativeAd: NativeAd? = null
    private var hasRequestedNativeAd = false
    private var filterScope: CoroutineScope? = null
    private var filterJob: Job? = null
    private var filterGeneration = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val bsDialog = dialog as? BottomSheetDialog ?: return
        val bottomSheet = bsDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        if (bottomSheet != null) {
            bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
                height = ViewGroup.LayoutParams.MATCH_PARENT
            }
            BottomSheetBehavior.from(bottomSheet).apply {
                state = BottomSheetBehavior.STATE_EXPANDED
                skipCollapsed = true
            }
        }
        if (_binding != null) {
            EdgeToEdgeHelper.configureBottomSheetEdgeToEdge(
                dialog = bsDialog,
                contentRoot = binding.root,
                includeIme = true,
                applyTopInsetWhenExpanded = !bsDialog.edgeToEdgeEnabled
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        filterScope?.cancel()
        filterScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        favoriteManager = FavoriteManager(requireContext())

        val customEntries = CustomQuoteManager(requireContext()).getAllQuotes().map { custom ->
            QuoteSearchItem(
                category = custom.category,
                item = ContentItem(id = -1, text = custom.text),
                isCustom = true,
                customId = custom.id
            )
        }
        allItems = customEntries + ContentRepository.getAllSearchItems()

        setupRecyclerView()
        setupCategoryChips()
        setupQuickTags()
        setupSearchInput()
        applyFilter()
        loadNativeAdOnceIfReady()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null && ::searchAdapter.isInitialized) {
            applyFilter()
        }
    }

    override fun onDestroyView() {
        pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
        pendingSearchRunnable = null
        filterJob?.cancel()
        filterJob = null
        filterScope?.cancel()
        filterScope = null
        binding.rvSearchResults.adapter = null
        nativeAd?.destroy()
        nativeAd = null
        hasRequestedNativeAd = false
        super.onDestroyView()
        _binding = null
    }

    fun onAdsSdkReady() {
        loadNativeAdOnceIfReady()
    }

    private fun loadNativeAdOnceIfReady() {
        if (_binding == null || !isAdded || isDetached) return
        val adsReady = (activity as? MainActivity)?.isAdsSdkReady() == true
        if (!adsReady || nativeAd != null || hasRequestedNativeAd || allItems.size < 8) return

        hasRequestedNativeAd = true

        val adLoader = AdLoader.Builder(
            requireContext(),
            getString(R.string.admob_native_unit_id)
        )
            .forNativeAd { loadedAd ->
                if (!isAdded || isDetached || _binding == null) {
                    loadedAd.destroy()
                    return@forNativeAd
                }
                nativeAd?.destroy()
                nativeAd = loadedAd
                applyFilter()
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Tetap diam saat iklan gagal agar hasil pencarian tetap nyaman digunakan.
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().build())
            .build()

        adLoader.loadAd(AdRequest.Builder().build())
    }

    private fun setupRecyclerView() {
        val textSizeSp = AppPreferences(requireContext()).getTextSizeOption().listTextSizeSp
        searchAdapter = QuoteSearchAdapter(
            textSizeSp = textSizeSp,
            isFavorite = { entry ->
                !entry.isCustom && entry.item.id > 0 &&
                    favoriteManager.isFavorite(entry.category, entry.item.id)
            },
            onItemClick = { entry ->
                setFragmentResult(
                    REQUEST_KEY_SEARCH_PICK,
                    Bundle().apply {
                        putString(ARG_CATEGORY, entry.category.name)
                        putInt(ARG_ITEM_ID, entry.item.id)
                        putBoolean(ARG_IS_CUSTOM, entry.isCustom)
                        putString(ARG_CUSTOM_TEXT, entry.item.text)
                    }
                )
                dismiss()
            },
            onCopyClick = { entry ->
                ShareCopyHelper.copyToClipboard(
                    context = requireContext(),
                    rootView = binding.root,
                    text = entry.item.text
                )
            },
            onFavoriteClick = { entry ->
                if (entry.isCustom || entry.item.id <= 0) return@QuoteSearchAdapter
                val added = favoriteManager.toggleFavorite(entry.category, entry.item)
                applyFilter()
                setFragmentResult(
                    REQUEST_KEY_FAVORITE_CHANGED,
                    Bundle().apply {
                        putString(ARG_CATEGORY, entry.category.name)
                        putInt(ARG_ITEM_ID, entry.item.id)
                    }
                )
                Snackbar.make(
                    binding.root,
                    if (added) R.string.msg_added_favorite else R.string.msg_removed_favorite,
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        )

        binding.rvSearchResults.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = searchAdapter
        }
    }

    private fun setupCategoryChips() {
        binding.chipSearchAll.setOnClickListener { selectFilter(category = null, onlyCustom = false) }
        binding.chipSearchPantun.setOnClickListener { selectFilter(CategoryType.PANTUN, false) }
        binding.chipSearchGombal.setOnClickListener { selectFilter(CategoryType.GOMBAL, false) }
        binding.chipSearchKataMutiara.setOnClickListener { selectFilter(CategoryType.KATA_MUTIARA, false) }
        binding.chipSearchKataBijak.setOnClickListener { selectFilter(CategoryType.KATA_BIJAK, false) }
        binding.chipSearchCustom.setOnClickListener { selectFilter(category = null, onlyCustom = true) }
        updateChipAppearance()
    }

    private fun setupQuickTags() {
        val quickTags = listOf(
            binding.tagRindu to "rindu",
            binding.tagCinta to "cinta",
            binding.tagSemangat to "semangat",
            binding.tagSahabat to "sahabat",
            binding.tagSabar to "sabar",
            binding.tagSenyum to "senyum",
            binding.tagPagi to "pagi",
            binding.tagDoa to "doa",
            binding.tagKopi to "kopi"
        )
        quickTags.forEach { (tagView, keyword) ->
            tagView.setOnClickListener {
                val nextText = if (currentQuery.equals(keyword, ignoreCase = true)) "" else keyword
                binding.etSearchQuery.setText(nextText)
                binding.etSearchQuery.setSelection(nextText.length)
            }
        }
    }

    private fun setupSearchInput() {
        binding.etSearchQuery.doAfterTextChanged { editable ->
            val nextQuery = editable?.toString()?.trim().orEmpty()
            pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
            val runnable = Runnable {
                if (_binding == null) return@Runnable
                currentQuery = nextQuery
                applyFilter()
            }
            pendingSearchRunnable = runnable
            searchHandler.postDelayed(runnable, 150L)
        }
    }

    private fun selectFilter(category: CategoryType?, onlyCustom: Boolean) {
        selectedCategory = category
        customOnly = onlyCustom
        updateChipAppearance()
        applyFilter()
    }

    private fun updateChipAppearance() {
        val activeText = ContextCompat.getColor(requireContext(), R.color.card_text_light)
        val inactiveText = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        val chipStates: List<Pair<Boolean, TextView>> = listOf(
            (!customOnly && selectedCategory == null) to binding.chipSearchAll,
            (!customOnly && selectedCategory == CategoryType.PANTUN) to binding.chipSearchPantun,
            (!customOnly && selectedCategory == CategoryType.GOMBAL) to binding.chipSearchGombal,
            (!customOnly && selectedCategory == CategoryType.KATA_MUTIARA) to binding.chipSearchKataMutiara,
            (!customOnly && selectedCategory == CategoryType.KATA_BIJAK) to binding.chipSearchKataBijak,
            customOnly to binding.chipSearchCustom
        )

        chipStates.forEach { (isSelected, chipView) ->
            if (isSelected) {
                chipView.setBackgroundResource(R.drawable.bg_category_active)
                chipView.setTextColor(activeText)
            } else {
                chipView.setBackgroundResource(R.drawable.bg_category_inactive)
                chipView.setTextColor(inactiveText)
            }
        }
    }

    private fun applyFilter() {
        val scope = filterScope ?: return
        val itemsSnapshot = allItems
        val customOnlySnapshot = customOnly
        val selectedCategorySnapshot = selectedCategory
        val querySnapshot = currentQuery
        val adSnapshot = nativeAd
        val requestGeneration = ++filterGeneration

        filterJob?.cancel()
        filterJob = scope.launch {
            val (filteredCount, rows) = withContext(Dispatchers.Default) {
                val filtered = itemsSnapshot.filter { entry ->
                    val matchesFilter = when {
                        customOnlySnapshot -> entry.isCustom
                        selectedCategorySnapshot != null -> entry.category == selectedCategorySnapshot
                        else -> true
                    }
                    val matchesQuery = querySnapshot.isEmpty() ||
                        entry.item.text.contains(querySnapshot, ignoreCase = true)
                    matchesFilter && matchesQuery
                }
                filtered.size to searchAdapter.buildRows(filtered, adSnapshot)
            }

            if (_binding == null || !isAdded || requestGeneration != filterGeneration) {
                return@launch
            }

            searchAdapter.submitList(rows)
            binding.tvSearchResultCount.text = getString(R.string.search_count_format, filteredCount)

            if (filteredCount == 0) {
                binding.rvSearchResults.visibility = View.GONE
                binding.layoutSearchEmpty.visibility = View.VISIBLE
            } else {
                binding.rvSearchResults.visibility = View.VISIBLE
                binding.layoutSearchEmpty.visibility = View.GONE
            }
        }
    }

    companion object {
        const val TAG = "SearchBrowseBottomSheet"
        const val REQUEST_KEY_SEARCH_PICK = "request_search_pick"
        const val REQUEST_KEY_FAVORITE_CHANGED = "request_search_favorite_changed"
        const val ARG_CATEGORY = "arg_category"
        const val ARG_ITEM_ID = "arg_item_id"
        const val ARG_IS_CUSTOM = "arg_is_custom"
        const val ARG_CUSTOM_TEXT = "arg_custom_text"
    }
}
