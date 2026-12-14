package com.contoh.kumpulanpantun.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.contoh.kumpulanpantun.MainActivity
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.adapter.CustomQuoteAdapter
import com.contoh.kumpulanpantun.databinding.DialogAddCustomQuoteBinding
import com.contoh.kumpulanpantun.databinding.FragmentMyQuotesBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.CustomQuote
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.CustomQuoteManager
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class MyQuotesFragment : Fragment() {

    private var _binding: FragmentMyQuotesBinding? = null
    private val binding get() = _binding!!

    private lateinit var customQuoteManager: CustomQuoteManager
    private lateinit var appPreferences: AppPreferences
    private lateinit var adapter: CustomQuoteAdapter
    private var selectedFilter: CategoryType? = null
    private var currentQuery: String = ""
    private val searchHandler = Handler(Looper.getMainLooper())
    private var pendingSearchRunnable: Runnable? = null
    private var activeDialog: AlertDialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMyQuotesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        customQuoteManager = CustomQuoteManager(requireContext())
        appPreferences = AppPreferences(requireContext())

        setupRecyclerView()
        setupSearchInput()
        setupFilterChips()
        binding.fabAddQuote.setOnClickListener {
            showAddOrEditDialog(existingQuote = null)
        }
        refreshQuotes()
    }

    override fun onResume() {
        super.onResume()
        refreshQuotes()
    }

    override fun onDestroyView() {
        pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
        pendingSearchRunnable = null
        activeDialog?.dismiss()
        activeDialog = null
        binding.rvMyQuotes.adapter = null
        super.onDestroyView()
        _binding = null
    }

    fun refreshQuotes() {
        if (_binding == null) return

        adapter.updateTextSizeSp(appPreferences.getTextSizeOption().listTextSizeSp)
        val allItems = customQuoteManager.getAllQuotes()
        val filteredItems = allItems.filter { quote ->
            val matchesCategory = selectedFilter == null || quote.category == selectedFilter
            val matchesQuery = currentQuery.isEmpty() ||
                quote.text.contains(currentQuery, ignoreCase = true)
            matchesCategory && matchesQuery
        }
        adapter.submitList(filteredItems)

        binding.tvMyQuotesCount.text = getString(R.string.my_quotes_count_format, filteredItems.size)
        if (filteredItems.isEmpty()) {
            binding.rvMyQuotes.visibility = View.GONE
            binding.layoutEmptyMyQuotes.visibility = View.VISIBLE
            binding.tvEmptyMyQuotesDesc.setText(
                when {
                    allItems.isEmpty() -> R.string.empty_my_quotes_desc
                    currentQuery.isNotEmpty() -> R.string.empty_my_quotes_search_desc
                    else -> R.string.empty_my_quotes_filter_desc
                }
            )
        } else {
            binding.rvMyQuotes.visibility = View.VISIBLE
            binding.layoutEmptyMyQuotes.visibility = View.GONE
        }
    }

    private fun setupSearchInput() {
        binding.etMyQuotesSearch.doAfterTextChanged { editable ->
            val nextQuery = editable?.toString()?.trim().orEmpty()
            pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
            val runnable = Runnable {
                if (_binding == null) return@Runnable
                currentQuery = nextQuery
                refreshQuotes()
            }
            pendingSearchRunnable = runnable
            searchHandler.postDelayed(runnable, 150L)
        }
    }

    private fun setupFilterChips() {
        binding.chipMyAll.setOnClickListener { selectFilter(null) }
        binding.chipMyPantun.setOnClickListener { selectFilter(CategoryType.PANTUN) }
        binding.chipMyGombal.setOnClickListener { selectFilter(CategoryType.GOMBAL) }
        binding.chipMyKataMutiara.setOnClickListener { selectFilter(CategoryType.KATA_MUTIARA) }
        binding.chipMyKataBijak.setOnClickListener { selectFilter(CategoryType.KATA_BIJAK) }
        updateFilterAppearance()
    }

    private fun selectFilter(category: CategoryType?) {
        selectedFilter = category
        updateFilterAppearance()
        refreshQuotes()
    }

    private fun updateFilterAppearance() {
        val chips: List<Pair<CategoryType?, TextView>> = listOf(
            null to binding.chipMyAll,
            CategoryType.PANTUN to binding.chipMyPantun,
            CategoryType.GOMBAL to binding.chipMyGombal,
            CategoryType.KATA_MUTIARA to binding.chipMyKataMutiara,
            CategoryType.KATA_BIJAK to binding.chipMyKataBijak
        )

        val activeText = ContextCompat.getColor(requireContext(), R.color.card_text_light)
        val inactiveText = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        chips.forEach { (cat, chipView) ->
            if (cat == selectedFilter) {
                chipView.setBackgroundResource(R.drawable.bg_category_active)
                chipView.setTextColor(activeText)
            } else {
                chipView.setBackgroundResource(R.drawable.bg_category_inactive)
                chipView.setTextColor(inactiveText)
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = CustomQuoteAdapter(
            onItemClick = { quote ->
                (activity as? MainActivity)?.openCustomQuoteInHome(quote.category, quote.text)
            },
            onEditClick = { quote ->
                showAddOrEditDialog(existingQuote = quote)
            },
            onDeleteClick = { quote ->
                confirmDeleteQuote(quote)
            },
            onCopyClick = { quote ->
                ShareCopyHelper.copyToClipboard(
                    context = requireContext(),
                    rootView = binding.root,
                    text = quote.text,
                    snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
                )
            },
            onShareClick = { quote ->
                ShareCopyHelper.showShareOptionsSheet(
                    context = requireContext(),
                    categoryTitle = quote.category.displayName,
                    text = quote.text,
                    rootView = binding.root,
                    snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
                )
            }
        )

        binding.rvMyQuotes.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@MyQuotesFragment.adapter
        }
    }

    private fun showAddOrEditDialog(existingQuote: CustomQuote?) {
        val dialogBinding = DialogAddCustomQuoteBinding.inflate(layoutInflater)
        var selectedCategory = existingQuote?.category ?: selectedFilter ?: CategoryType.PANTUN
        dialogBinding.etQuoteBody.setText(existingQuote?.text.orEmpty())

        val chips: List<Pair<CategoryType, TextView>> = listOf(
            CategoryType.PANTUN to dialogBinding.chipInputPantun,
            CategoryType.GOMBAL to dialogBinding.chipInputGombal,
            CategoryType.KATA_MUTIARA to dialogBinding.chipInputKataMutiara,
            CategoryType.KATA_BIJAK to dialogBinding.chipInputKataBijak
        )

        fun updateChipSelection() {
            val activeColor = ContextCompat.getColor(requireContext(), R.color.card_text_light)
            val inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
            chips.forEach { (cat, chip) ->
                if (cat == selectedCategory) {
                    chip.setBackgroundResource(R.drawable.bg_category_active)
                    chip.setTextColor(activeColor)
                } else {
                    chip.setBackgroundResource(R.drawable.bg_category_inactive)
                    chip.setTextColor(inactiveColor)
                }
            }
        }

        chips.forEach { (cat, chip) ->
            chip.setOnClickListener {
                selectedCategory = cat
                updateChipSelection()
            }
        }
        updateChipSelection()

        val dialogTitle = if (existingQuote == null) {
            R.string.dialog_add_quote_title
        } else {
            R.string.dialog_edit_quote_title
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(dialogTitle)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_save, null)
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener {
            if (activeDialog === dialog) activeDialog = null
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val bodyText = dialogBinding.etQuoteBody.text?.toString()?.trim().orEmpty()
                if (bodyText.isEmpty()) {
                    dialogBinding.tilQuoteBody.error = getString(R.string.msg_quote_empty_error)
                    return@setOnClickListener
                }
                dialogBinding.tilQuoteBody.error = null

                if (existingQuote == null) {
                    customQuoteManager.addQuote(selectedCategory, bodyText)
                } else {
                    customQuoteManager.updateQuote(existingQuote.id, selectedCategory, bodyText)
                }
                refreshQuotes()
                dialog.dismiss()
                showAnchoredSnackbar(R.string.msg_my_quote_saved, Snackbar.LENGTH_SHORT)
            }
        }

        activeDialog?.dismiss()
        activeDialog = dialog
        dialog.show()
    }

    private fun confirmDeleteQuote(quote: CustomQuote) {
        activeDialog?.dismiss()
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_delete_quote_title)
            .setMessage(R.string.dialog_delete_quote_message)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                if (_binding == null) return@setPositiveButton
                customQuoteManager.deleteQuote(quote.id)
                refreshQuotes()
                Snackbar.make(binding.root, R.string.msg_my_quote_deleted, Snackbar.LENGTH_LONG)
                    .setAction(R.string.btn_undo) {
                        if (_binding == null) return@setAction
                        customQuoteManager.restoreQuote(quote)
                        refreshQuotes()
                        showAnchoredSnackbar(R.string.msg_my_quote_restored, Snackbar.LENGTH_SHORT)
                    }
                    .apply {
                        val anchor = activity?.findViewById<View>(R.id.bottomNavigation)
                        if (anchor != null && anchor.isAttachedToWindow) {
                            anchorView = anchor
                        }
                    }
                    .show()
            }
            .create()
        dialog.setOnDismissListener {
            if (activeDialog === dialog) activeDialog = null
        }
        activeDialog = dialog
        dialog.show()
    }

    private fun showAnchoredSnackbar(messageRes: Int, duration: Int) {
        val root = _binding?.root ?: return
        if (!root.isAttachedToWindow) return
        Snackbar.make(root, messageRes, duration).apply {
            val anchor = activity?.findViewById<View>(R.id.bottomNavigation)
            if (anchor != null && anchor.isAttachedToWindow) {
                anchorView = anchor
            }
        }.show()
    }
}
