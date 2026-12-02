package com.contoh.kumpulanpantun.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.adapter.TampilAdapter
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.databinding.FragmentTampilBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.FavoriteManager
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions

class TampilFragment : Fragment() {

    private var _binding: FragmentTampilBinding? = null
    private val binding get() = _binding!!

    private lateinit var favoriteManager: FavoriteManager
    private lateinit var appPreferences: AppPreferences
    private lateinit var tampilAdapter: TampilAdapter

    private var selectedFilter: CategoryType = CategoryType.PANTUN
    private var currentQuery = ""
    private var isDailyQuoteDismissed = false

    private var nativeAd: NativeAd? = null
    private var hasRequestedNativeAd = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTampilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        favoriteManager = FavoriteManager(requireContext())
        appPreferences = AppPreferences(requireContext())

        setupRecyclerView()
        setupSearch()
        setupFilters()
        setupDailyQuote()
        refreshTampil()
    }

    override fun onResume() {
        super.onResume()
        refreshTampil()
    }

    private var isAdsSdkReady = false
    private var isTampilPageSelected = false

    fun onAdsSdkReady() {
        isAdsSdkReady = true
        refreshTampil()
    }

    fun onPageSelected() {
        isTampilPageSelected = true
        refreshTampil()
    }

    fun onPageUnselected() {
        isTampilPageSelected = false
        isDailyQuoteDismissed = false
    }

    private fun loadNativeAdIfNeeded(quoteCount: Int) {
        if (quoteCount < 8 ||
            !isAdsSdkReady ||
            !isTampilPageSelected ||
            nativeAd != null ||
            hasRequestedNativeAd ||
            _binding == null
        ) return

        if (!isAdded || isDetached) return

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

                nativeAd = loadedAd
                refreshTampil()
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    hasRequestedNativeAd = false
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder().build()
            )
            .build()

        adLoader.loadAd(AdRequest.Builder().build())
    }

    override fun onDestroyView() {
        binding.rvTampil.adapter = null
        nativeAd?.destroy()
        nativeAd = null
        hasRequestedNativeAd = false
        super.onDestroyView()
        _binding = null
    }

    fun refreshTampil() {
        if (_binding == null) return

        tampilAdapter.updateTextSizeSp(
            appPreferences.getTextSizeOption().listTextSizeSp
        )

        binding.cardDailyQuote.visibility =
            if (isDailyQuoteDismissed) View.GONE else View.VISIBLE

        val allItems = ContentRepository.getAllSearchItems()
        val isSearching = currentQuery.isNotBlank()

        val filteredItems = allItems.filter { entry ->
            val matchesCategory =
                isSearching || entry.category == selectedFilter
            val matchesQuery =
                !isSearching ||
                    entry.item.text.contains(currentQuery, ignoreCase = true)

            matchesCategory && matchesQuery
        }

        loadNativeAdIfNeeded(filteredItems.size)
        tampilAdapter.submitContent(filteredItems, nativeAd)
        binding.tvTampilCount.text = getString(
            R.string.tampil_count_format,
            filteredItems.size
        )

        binding.rvTampil.visibility =
            if (filteredItems.isEmpty()) View.GONE else View.VISIBLE
        binding.layoutEmptyTampil.visibility =
            if (filteredItems.isEmpty()) View.VISIBLE else View.GONE

        binding.tvEmptyTampilDesc.setText(
            if (currentQuery.isNotBlank()) {
                R.string.tampil_empty_search_desc
            } else {
                R.string.tampil_empty_filter_desc
            }
        )
    }

    private fun setupDailyQuote() {
        val dailyQuote = ContentRepository.getDailyInspirationItem()

        QuoteTextFormatter.applyTo(binding.tvDailyQuoteText, dailyQuote.item.text)
        binding.tvDailyQuoteCategory.text = dailyQuote.category.displayName
    }

    private fun setupRecyclerView() {
        tampilAdapter = TampilAdapter(
            isFavorite = { entry ->
                favoriteManager.isFavorite(entry.category, entry.item.id)
            },
            onItemClick = { entry ->
                showQuoteDetail(entry)
            },
            onFavoriteClick = { entry ->
                val added = favoriteManager.toggleFavorite(
                    entry.category,
                    entry.item
                )

                Snackbar.make(
                    binding.root,
                    if (added) R.string.msg_added_favorite
                    else R.string.msg_removed_favorite,
                    Snackbar.LENGTH_SHORT
                ).apply {
                    anchorView = activity?.findViewById(R.id.bottomNavigation)
                }.show()
            }
        )

        binding.rvTampil.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = tampilAdapter
            setHasFixedSize(false)
        }
    }

    private fun setupSearch() {
        binding.etTampilSearch.doAfterTextChanged { editable ->
            currentQuery = editable?.toString()?.trim().orEmpty()

            if (currentQuery.isNotBlank()) {
                isDailyQuoteDismissed = true
            }

            refreshTampil()
        }
    }

    private fun setupFilters() {
        binding.chipTampilPantun.setOnClickListener {
            selectFilter(CategoryType.PANTUN)
        }
        binding.chipTampilGombal.setOnClickListener {
            selectFilter(CategoryType.GOMBAL)
        }
        binding.chipTampilKataMutiara.setOnClickListener {
            selectFilter(CategoryType.KATA_MUTIARA)
        }
        binding.chipTampilKataBijak.setOnClickListener {
            selectFilter(CategoryType.KATA_BIJAK)
        }

        updateFilterAppearance()
    }

    private fun selectFilter(category: CategoryType) {
        selectedFilter = category
        updateFilterAppearance()
        refreshTampil()
    }

    private fun updateFilterAppearance() {
        if (_binding == null) return

        val chips: List<Pair<CategoryType, TextView>> = listOf(
            CategoryType.PANTUN to binding.chipTampilPantun,
            CategoryType.GOMBAL to binding.chipTampilGombal,
            CategoryType.KATA_MUTIARA to binding.chipTampilKataMutiara,
            CategoryType.KATA_BIJAK to binding.chipTampilKataBijak
        )

        val activeText = ContextCompat.getColor(
            requireContext(),
            R.color.card_text_light
        )
        val inactiveText = ContextCompat.getColor(
            requireContext(),
            R.color.text_secondary
        )

        chips.forEach { (category, chip) ->
            val active = category == selectedFilter
            chip.setBackgroundResource(
                if (active) R.drawable.bg_category_active
                else R.drawable.bg_category_inactive
            )
            chip.setTextColor(if (active) activeText else inactiveText)
        }
    }

    private fun showQuoteDetail(entry: QuoteSearchItem) {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = layoutInflater.inflate(
            R.layout.bottom_sheet_tampil_detail,
            null,
            false
        )

        sheet.findViewById<TextView>(R.id.tvDetailCategory).text =
            entry.category.displayName
        sheet.findViewById<TextView>(R.id.tvDetailQuote).apply {
            QuoteTextFormatter.applyTo(this, entry.item.text)
            setTextSize(
                android.util.TypedValue.COMPLEX_UNIT_SP,
                appPreferences.getTextSizeOption().listTextSizeSp + 2f
            )
        }

        sheet.findViewById<View>(R.id.btnDetailCopy).setOnClickListener {
            ShareCopyHelper.copyToClipboard(
                context = requireContext(),
                rootView = binding.root,
                text = entry.item.text,
                snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
            )
            dialog.dismiss()
        }

        sheet.findViewById<View>(R.id.btnDetailShare).setOnClickListener {
            dialog.dismiss()
            ShareCopyHelper.showShareOptionsSheet(
                context = requireContext(),
                categoryTitle = entry.category.displayName,
                text = entry.item.text,
                rootView = binding.root,
                snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
            )
        }

        dialog.setContentView(sheet)
        dialog.show()
    }
}
