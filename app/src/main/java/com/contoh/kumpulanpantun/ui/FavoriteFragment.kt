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
import com.contoh.kumpulanpantun.adapter.FavoriteAdapter
import com.contoh.kumpulanpantun.databinding.FragmentFavoriteBinding
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.FavoriteManager
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class FavoriteFragment : Fragment() {

    private var _binding: FragmentFavoriteBinding? = null
    private val binding get() = _binding!!

    private lateinit var favoriteManager: FavoriteManager
    private lateinit var appPreferences: AppPreferences
    private lateinit var favoriteAdapter: FavoriteAdapter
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
        _binding = FragmentFavoriteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        favoriteManager = FavoriteManager(requireContext())
        appPreferences = AppPreferences(requireContext())

        setupRecyclerView()
        setupSearchInput()
        setupFilterChips()
        setupClearAllButton()
        refreshFavorites()
    }

    override fun onResume() {
        super.onResume()
        refreshFavorites()
    }

    override fun onDestroyView() {
        pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
        pendingSearchRunnable = null
        activeDialog?.dismiss()
        activeDialog = null
        binding.rvFavorites.adapter = null
        super.onDestroyView()
        _binding = null
    }

    fun refreshFavorites() {
        if (_binding == null) return

        favoriteAdapter.updateTextSizeSp(appPreferences.getTextSizeOption().listTextSizeSp)
        val allItems = favoriteManager.getAllFavorites()
        val filteredItems = allItems.filter { item ->
            val matchesCategory = selectedFilter == null || item.category == selectedFilter
            val matchesQuery = currentQuery.isEmpty() ||
                item.text.contains(currentQuery, ignoreCase = true)
            matchesCategory && matchesQuery
        }

        favoriteAdapter.submitList(filteredItems)

        binding.tvFavoriteCount.text = getString(R.string.favorite_count_format, filteredItems.size)
        binding.btnClearAllFavorites.visibility = if (allItems.isNotEmpty()) View.VISIBLE else View.GONE

        if (filteredItems.isEmpty()) {
            binding.rvFavorites.visibility = View.GONE
            binding.layoutEmptyFavorite.visibility = View.VISIBLE
            binding.tvEmptyFavoriteDesc.setText(
                when {
                    allItems.isEmpty() -> R.string.empty_favorite_desc
                    currentQuery.isNotEmpty() -> R.string.empty_favorite_search_desc
                    else -> R.string.empty_favorite_filter_desc
                }
            )
        } else {
            binding.rvFavorites.visibility = View.VISIBLE
            binding.layoutEmptyFavorite.visibility = View.GONE
        }
    }

    private fun setupSearchInput() {
        binding.etFavoriteSearch.doAfterTextChanged { editable ->
            val nextQuery = editable?.toString()?.trim().orEmpty()
            pendingSearchRunnable?.let { searchHandler.removeCallbacks(it) }
            val runnable = Runnable {
                if (_binding == null) return@Runnable
                currentQuery = nextQuery
                refreshFavorites()
            }
            pendingSearchRunnable = runnable
            searchHandler.postDelayed(runnable, 150L)
        }
    }

    private fun setupFilterChips() {
        binding.chipFavAll.setOnClickListener { selectFilter(null) }
        binding.chipFavPantun.setOnClickListener { selectFilter(CategoryType.PANTUN) }
        binding.chipFavGombal.setOnClickListener { selectFilter(CategoryType.GOMBAL) }
        binding.chipFavKataMutiara.setOnClickListener { selectFilter(CategoryType.KATA_MUTIARA) }
        binding.chipFavKataBijak.setOnClickListener { selectFilter(CategoryType.KATA_BIJAK) }
        updateFilterAppearance()
    }

    private fun selectFilter(category: CategoryType?) {
        selectedFilter = category
        updateFilterAppearance()
        refreshFavorites()
    }

    private fun updateFilterAppearance() {
        val chips: List<Pair<CategoryType?, TextView>> = listOf(
            null to binding.chipFavAll,
            CategoryType.PANTUN to binding.chipFavPantun,
            CategoryType.GOMBAL to binding.chipFavGombal,
            CategoryType.KATA_MUTIARA to binding.chipFavKataMutiara,
            CategoryType.KATA_BIJAK to binding.chipFavKataBijak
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

    private fun setupClearAllButton() {
        binding.btnClearAllFavorites.setOnClickListener {
            activeDialog?.dismiss()
            val dialog = MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_clear_all_title)
                .setMessage(R.string.dialog_clear_all_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete_all) { _, _ ->
                    if (_binding == null) return@setPositiveButton
                    favoriteManager.clearAllFavorites()
                    refreshFavorites()
                    val anchor = activity?.findViewById<View>(R.id.bottomNavigation)
                    Snackbar.make(
                        binding.root,
                        R.string.msg_cleared_favorites,
                        Snackbar.LENGTH_SHORT
                    ).apply {
                        if (anchor != null && anchor.isAttachedToWindow) {
                            anchorView = anchor
                        }
                    }.show()
                }
                .create()
            dialog.setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
            }
            activeDialog = dialog
            dialog.show()
        }
    }

    private fun setupRecyclerView() {
        favoriteAdapter = FavoriteAdapter(
            onItemClick = { item ->
                (activity as? MainActivity)?.openQuoteInHome(item.category, item.id)
            },
            onCopyClick = { item ->
                ShareCopyHelper.copyToClipboard(
                    context = requireContext(),
                    rootView = binding.root,
                    text = item.text,
                    snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
                )
            },
            onShareClick = { item ->
                ShareCopyHelper.showShareOptionsSheet(
                    context = requireContext(),
                    categoryTitle = item.category.displayName,
                    text = item.text,
                    rootView = binding.root,
                    snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
                )
            },
            onDeleteClick = { item ->
                favoriteManager.removeFavorite(item.category, item.id)
                refreshFavorites()
                Snackbar.make(
                    binding.root,
                    R.string.msg_removed_favorite,
                    Snackbar.LENGTH_LONG
                )
                    .setAction(R.string.btn_undo) {
                        favoriteManager.restoreFavorite(item)
                        refreshFavorites()
                        Snackbar.make(
                            binding.root,
                            R.string.msg_favorite_restored,
                            Snackbar.LENGTH_SHORT
                        ).apply {
                            anchorView = activity?.findViewById(R.id.bottomNavigation)
                        }.show()
                    }
                    .apply {
                        anchorView = activity?.findViewById(R.id.bottomNavigation)
                    }
                    .show()
            }
        )

        binding.rvFavorites.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = favoriteAdapter
            setHasFixedSize(false)
        }
    }
}
