package com.contoh.kumpulanpantun.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import androidx.recyclerview.widget.LinearLayoutManager
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.adapter.QuoteSearchAdapter
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.databinding.BottomSheetSearchBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.CustomQuoteManager
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SearchBrowseBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSearchBinding? = null
    private val binding get() = _binding!!

    private lateinit var searchAdapter: QuoteSearchAdapter
    private var allItems: List<QuoteSearchItem> = emptyList()
    private var selectedCategory: CategoryType? = null
    private var customOnly: Boolean = false
    private var currentQuery: String = ""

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
        val bottomSheet = (dialog as? BottomSheetDialog)
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        if (bottomSheet != null) {
            BottomSheetBehavior.from(bottomSheet).state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupRecyclerView() {
        val textSizeSp = AppPreferences(requireContext()).getTextSizeOption().listTextSizeSp
        searchAdapter = QuoteSearchAdapter(
            textSizeSp = textSizeSp,
            onItemClick = { entry ->
                setFragmentResult(
                    REQUEST_KEY_SEARCH_PICK,
                    bundleOf(
                        ARG_CATEGORY to entry.category.name,
                        ARG_ITEM_ID to entry.item.id,
                        ARG_IS_CUSTOM to entry.isCustom,
                        ARG_CUSTOM_TEXT to entry.item.text
                    )
                )
                dismiss()
            },
            onCopyClick = { entry ->
                ShareCopyHelper.copyToClipboard(
                    context = requireContext(),
                    rootView = binding.root,
                    text = entry.item.text
                )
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
            currentQuery = editable?.toString()?.trim().orEmpty()
            applyFilter()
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
        val filtered = allItems.filter { entry ->
            val matchesFilter = when {
                customOnly -> entry.isCustom
                selectedCategory != null -> entry.category == selectedCategory
                else -> true
            }
            val matchesQuery = currentQuery.isEmpty() ||
                entry.item.text.contains(currentQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        searchAdapter.submitList(filtered)
        binding.tvSearchResultCount.text = getString(R.string.search_count_format, filtered.size)

        if (filtered.isEmpty()) {
            binding.rvSearchResults.visibility = View.GONE
            binding.layoutSearchEmpty.visibility = View.VISIBLE
        } else {
            binding.rvSearchResults.visibility = View.VISIBLE
            binding.layoutSearchEmpty.visibility = View.GONE
        }
    }

    companion object {
        const val TAG = "SearchBrowseBottomSheet"
        const val REQUEST_KEY_SEARCH_PICK = "request_search_pick"
        const val ARG_CATEGORY = "arg_category"
        const val ARG_ITEM_ID = "arg_item_id"
        const val ARG_IS_CUSTOM = "arg_is_custom"
        const val ARG_CUSTOM_TEXT = "arg_custom_text"
    }
}
