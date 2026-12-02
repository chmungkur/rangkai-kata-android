package com.contoh.kumpulanpantun.ui

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.databinding.FragmentHomeBinding
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.FavoriteManager
import com.contoh.kumpulanpantun.utils.QuoteRandomizer
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter
import com.contoh.kumpulanpantun.utils.ShareCopyHelper
import com.google.android.material.snackbar.Snackbar
import kotlin.math.abs

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var favoriteManager: FavoriteManager
    private lateinit var appPreferences: AppPreferences
    private val randomizer = QuoteRandomizer()

    private var currentCategory: CategoryType = CategoryType.PANTUN
    private var currentItem: ContentItem = ContentItem(0, "")
    private var pendingDeepLinkCategory: CategoryType? = null
    private var pendingDeepLinkItemId: Int = -1

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        favoriteManager = FavoriteManager(requireContext())
        appPreferences = AppPreferences(requireContext())

        val pendingCat = pendingDeepLinkCategory
        val pendingId = pendingDeepLinkItemId
        if (pendingCat != null && pendingId > 0) {
            pendingDeepLinkCategory = null
            pendingDeepLinkItemId = -1
            currentCategory = pendingCat
            randomizer.restoreCurrentItem(pendingCat, pendingId)
        } else if (savedInstanceState != null) {
            currentCategory = CategoryType.fromName(savedInstanceState.getString(KEY_CATEGORY))
            val savedItemId = savedInstanceState.getInt(KEY_ITEM_ID, -1)
            if (savedItemId > 0) {
                randomizer.restoreCurrentItem(currentCategory, savedItemId)
            }
        } else {
            currentCategory = appPreferences.getLastCategory()
        }

        setupFragmentResultListeners()
        setupHeaderActions()
        setupCategoryClicks()
        setupActionButtons()
        setupCardTouchGestures()
        applyCardAppearance()
        selectCategory(currentCategory, forceNewItem = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CATEGORY, currentCategory.name)
        outState.putInt(KEY_ITEM_ID, currentItem.id)
    }

    override fun onResume() {
        super.onResume()
        applyCardAppearance()
        refreshFavoriteIcon()
    }

    override fun onDestroyView() {
        binding.tvQuoteText.animate().cancel()
        binding.btnFavorite.animate().cancel()
        binding.ivDoubleTapHeart.animate().cancel()
        super.onDestroyView()
        _binding = null
    }

    fun openSpecificQuote(category: CategoryType, itemId: Int) {
        if (itemId <= 0) return
        val found = ContentRepository.getItemsByCategory(category).firstOrNull { it.id == itemId } ?: return
        if (_binding != null && isAdded) {
            currentCategory = category
            updateCategoryTabAppearance(category)
            randomizer.selectSpecificItem(category, found)
            showItem(found, slideDirection = 0, animate = true)
        } else {
            pendingDeepLinkCategory = category
            pendingDeepLinkItemId = itemId
        }
    }

    fun openCustomQuote(category: CategoryType, customText: String) {
        if (customText.isBlank() || _binding == null || !isAdded) return
        currentCategory = category
        updateCategoryTabAppearance(category)
        showItem(ContentItem(id = -1, text = customText), slideDirection = 0, animate = true)
    }

    fun refreshFavoriteIcon() {
        if (_binding == null || currentItem.id <= 0) return
        val cardTheme = appPreferences.getCardTheme()
        val isFav = favoriteManager.isFavorite(currentCategory, currentItem.id)
        if (isFav) {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_filled)
            binding.btnFavorite.setColorFilter(
                ContextCompat.getColor(requireContext(), R.color.favorite_active)
            )
        } else {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_border)
            val inactiveColor = if (cardTheme.usesFixedColors && !cardTheme.usesDarkText) {
                ContextCompat.getColor(requireContext(), R.color.card_text_muted_light)
            } else if (cardTheme.usesFixedColors) {
                ContextCompat.getColor(requireContext(), R.color.card_text_muted_dark)
            } else {
                ContextCompat.getColor(requireContext(), R.color.favorite_inactive)
            }
            binding.btnFavorite.setColorFilter(inactiveColor)
        }
    }

    private fun setupFragmentResultListeners() {
        childFragmentManager.setFragmentResultListener(
            SearchBrowseBottomSheet.REQUEST_KEY_SEARCH_PICK,
            viewLifecycleOwner
        ) { _, bundle ->
            val category = CategoryType.fromName(bundle.getString(SearchBrowseBottomSheet.ARG_CATEGORY))
            val isCustom = bundle.getBoolean(SearchBrowseBottomSheet.ARG_IS_CUSTOM, false)
            if (isCustom) {
                val customText = bundle.getString(SearchBrowseBottomSheet.ARG_CUSTOM_TEXT).orEmpty()
                if (customText.isNotBlank()) {
                    currentCategory = category
                    updateCategoryTabAppearance(category)
                    showItem(ContentItem(id = -1, text = customText), slideDirection = 0, animate = true)
                }
            } else {
                val itemId = bundle.getInt(SearchBrowseBottomSheet.ARG_ITEM_ID, -1)
                val found = ContentRepository.getItemsByCategory(category).firstOrNull { it.id == itemId }
                if (found != null) {
                    currentCategory = category
                    updateCategoryTabAppearance(category)
                    randomizer.selectSpecificItem(category, found)
                    showItem(found, slideDirection = 0, animate = true)
                }
            }
        }

        childFragmentManager.setFragmentResultListener(
            AppearanceBottomSheet.REQUEST_KEY_APPEARANCE,
            viewLifecycleOwner
        ) { _, _ ->
            applyCardAppearance()
            refreshFavoriteIcon()
        }
    }

    private fun setupHeaderActions() {
        binding.btnSearchBrowse.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(SearchBrowseBottomSheet.TAG) == null) {
                SearchBrowseBottomSheet().show(childFragmentManager, SearchBrowseBottomSheet.TAG)
            }
        }

        binding.btnAppearance.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(AppearanceBottomSheet.TAG) == null) {
                AppearanceBottomSheet().show(childFragmentManager, AppearanceBottomSheet.TAG)
            }
        }
    }

    private fun setupCategoryClicks() {
        binding.btnCatPantun.setOnClickListener {
            if (currentCategory != CategoryType.PANTUN) {
                selectCategory(CategoryType.PANTUN, forceNewItem = true)
            }
        }
        binding.btnCatGombal.setOnClickListener {
            if (currentCategory != CategoryType.GOMBAL) {
                selectCategory(CategoryType.GOMBAL, forceNewItem = true)
            }
        }
        binding.btnCatKataMutiara.setOnClickListener {
            if (currentCategory != CategoryType.KATA_MUTIARA) {
                selectCategory(CategoryType.KATA_MUTIARA, forceNewItem = true)
            }
        }
        binding.btnCatKataBijak.setOnClickListener {
            if (currentCategory != CategoryType.KATA_BIJAK) {
                selectCategory(CategoryType.KATA_BIJAK, forceNewItem = true)
            }
        }
    }

    private fun setupActionButtons() {
        binding.btnNext.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            goToNextQuote()
        }

        binding.btnPrev.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            goToPreviousQuote()
        }

        binding.btnCopy.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            ShareCopyHelper.copyToClipboard(
                context = requireContext(),
                rootView = binding.root,
                text = currentItem.text,
                snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
            )
        }

        binding.btnShare.setOnClickListener {
            ShareCopyHelper.showShareOptionsSheet(
                context = requireContext(),
                categoryTitle = currentCategory.displayName,
                text = currentItem.text,
                rootView = binding.root,
                snackbarAnchor = activity?.findViewById(R.id.bottomNavigation)
            )
        }

        binding.btnFavorite.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            toggleFavoriteWithFeedback(showDoubleTapBurst = false)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupCardTouchGestures() {
        val touchSlop = ViewConfiguration.get(requireContext()).scaledTouchSlop
        var downX = 0f
        var downY = 0f

        val gestureDetector = GestureDetector(
            requireContext(),
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    binding.cardQuote.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    toggleFavoriteWithFeedback(showDoubleTapBurst = true)
                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null) return false
                    val diffX = e2.x - e1.x
                    val diffY = e2.y - e1.y
                    if (abs(diffX) > abs(diffY) && abs(diffX) > 90 && abs(velocityX) > 120) {
                        if (diffX < 0) {
                            binding.cardQuote.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            goToNextQuote()
                        } else if (randomizer.canGoPrevious(currentCategory)) {
                            binding.cardQuote.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            goToPreviousQuote()
                        }
                        return true
                    }
                    return false
                }
            }
        )

        binding.cardQuote.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx > touchSlop && dx > dy * 1.2f) {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    } else if (dy > touchSlop && dy > dx) {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            gestureDetector.onTouchEvent(event)
            true
        }
    }

    private fun toggleFavoriteWithFeedback(showDoubleTapBurst: Boolean) {
        if (currentItem.id <= 0) return
        val isAdded = favoriteManager.toggleFavorite(currentCategory, currentItem)
        refreshFavoriteIcon()
        animateFavoriteHeart()
        if (showDoubleTapBurst) {
            animateDoubleTapHeartBurst(isAdded)
        }
        val messageRes = if (isAdded) {
            R.string.msg_added_favorite
        } else {
            R.string.msg_removed_favorite
        }
        Snackbar.make(binding.root, messageRes, Snackbar.LENGTH_SHORT).apply {
            anchorView = activity?.findViewById(R.id.bottomNavigation)
        }.show()
    }

    private fun animateDoubleTapHeartBurst(isAdded: Boolean) {
        if (!isAdded) return
        binding.ivDoubleTapHeart.animate().cancel()
        binding.ivDoubleTapHeart.visibility = View.VISIBLE
        binding.ivDoubleTapHeart.alpha = 0f
        binding.ivDoubleTapHeart.scaleX = 0.5f
        binding.ivDoubleTapHeart.scaleY = 0.5f
        binding.ivDoubleTapHeart.animate()
            .alpha(0.92f)
            .scaleX(1.15f)
            .scaleY(1.15f)
            .setDuration(180)
            .withEndAction {
                if (_binding != null) {
                    binding.ivDoubleTapHeart.animate()
                        .alpha(0f)
                        .scaleX(0.9f)
                        .scaleY(0.9f)
                        .setStartDelay(180)
                        .setDuration(220)
                        .withEndAction {
                            if (_binding != null) {
                                binding.ivDoubleTapHeart.visibility = View.GONE
                            }
                        }
                        .start()
                }
            }
            .start()
    }

    private fun goToNextQuote() {
        showItem(randomizer.nextItem(currentCategory), slideDirection = -1, animate = true)
    }

    private fun goToPreviousQuote() {
        val previous = randomizer.previousItem(currentCategory)
        if (previous != null) {
            showItem(previous, slideDirection = 1, animate = true)
        }
    }

    private fun animateFavoriteHeart() {
        binding.btnFavorite.animate().cancel()
        binding.btnFavorite.scaleX = 0.8f
        binding.btnFavorite.scaleY = 0.8f
        binding.btnFavorite.animate()
            .scaleX(1.18f)
            .scaleY(1.18f)
            .setDuration(130)
            .withEndAction {
                if (_binding != null) {
                    binding.btnFavorite.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(120)
                        .start()
                }
            }
            .start()
    }

    private fun applyCardAppearance() {
        if (_binding == null) return
        val cardTheme = appPreferences.getCardTheme()
        val textSize = appPreferences.getTextSizeOption()

        binding.layoutCardBackground.setBackgroundResource(cardTheme.backgroundRes)
        binding.tvQuoteText.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSize.textSizeSp)
        binding.tvQuoteText.gravity = android.view.Gravity.CENTER
        binding.tvQuoteText.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
        binding.tvQuoteText.setTypeface(
            binding.tvQuoteText.typeface,
            android.graphics.Typeface.BOLD
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            binding.tvQuoteText.justificationMode =
                android.text.Layout.JUSTIFICATION_MODE_NONE
        }

        if (cardTheme == CardTheme.LAVENDER) {
            binding.tvCategoryBadge.setBackgroundResource(R.drawable.bg_header_badge)
            binding.tvCategoryBadge.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.purple_primary)
            )
            binding.tvQuoteText.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.text_primary)
            )
            binding.tvQuoteWatermark.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.purple_primary)
            )
            binding.tvItemCounter.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.text_muted)
            )
            binding.tvSwipeHint.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.text_muted)
            )
        } else {
            val badgeDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * resources.displayMetrics.density
                setColor(cardTheme.badgeBgColor)
            }
            binding.tvCategoryBadge.background = badgeDrawable
            binding.tvCategoryBadge.setTextColor(cardTheme.badgeTextColor)
            binding.tvQuoteWatermark.setTextColor(cardTheme.badgeTextColor)

            val mainTextColor = ContextCompat.getColor(
                requireContext(),
                if (cardTheme.usesDarkText) R.color.card_text_dark else R.color.card_text_light
            )
            val mutedTextColor = ContextCompat.getColor(
                requireContext(),
                if (cardTheme.usesDarkText) R.color.card_text_muted_dark else R.color.card_text_muted_light
            )
            binding.tvQuoteText.setTextColor(mainTextColor)
            binding.tvItemCounter.setTextColor(mutedTextColor)
            binding.tvSwipeHint.setTextColor(mutedTextColor)
        }
    }

    private fun selectCategory(category: CategoryType, forceNewItem: Boolean) {
        currentCategory = category
        updateCategoryTabAppearance(category)

        val itemToShow = if (forceNewItem) {
            randomizer.randomItem(category)
        } else {
            randomizer.getCurrentOrNext(category)
        }
        showItem(itemToShow, slideDirection = 0, animate = forceNewItem)
    }

    private fun showItem(item: ContentItem, slideDirection: Int, animate: Boolean) {
        currentItem = item
        if (item.id <= 0) {
            binding.tvCategoryBadge.text = getString(
                R.string.search_custom_badge,
                currentCategory.displayName
            )
            binding.tvItemCounter.text = getString(R.string.search_custom_filter)
            binding.btnFavorite.visibility = View.INVISIBLE
        } else {
            binding.tvCategoryBadge.text = currentCategory.displayName
            val (shown, total) = randomizer.getRoundProgress(currentCategory)
            binding.tvItemCounter.text = getString(R.string.counter_format, shown, total)
            binding.btnFavorite.visibility = View.VISIBLE
            appPreferences.setLastCategory(currentCategory)
            appPreferences.setLastQuoteId(currentCategory, item.id)
        }

        val canGoPrev = randomizer.canGoPrevious(currentCategory)
        binding.btnPrev.isEnabled = canGoPrev
        binding.btnPrev.alpha = if (canGoPrev) 1f else 0.45f

        binding.tvQuoteText.animate().cancel()
        if (animate) {
            val startOffset = when (slideDirection) {
                -1 -> 44f
                1 -> -44f
                else -> 0f
            }
            binding.tvQuoteText.alpha = 0f
            binding.tvQuoteText.translationX = startOffset
            QuoteTextFormatter.applyTo(binding.tvQuoteText, item.text)
            binding.tvQuoteText.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(220)
                .start()
        } else {
            binding.tvQuoteText.alpha = 1f
            binding.tvQuoteText.translationX = 0f
            QuoteTextFormatter.applyTo(binding.tvQuoteText, item.text)
        }

        refreshFavoriteIcon()
    }

    private fun updateCategoryTabAppearance(activeCategory: CategoryType) {
        val categoryButtons: List<Pair<CategoryType, TextView>> = listOf(
            CategoryType.PANTUN to binding.btnCatPantun,
            CategoryType.GOMBAL to binding.btnCatGombal,
            CategoryType.KATA_MUTIARA to binding.btnCatKataMutiara,
            CategoryType.KATA_BIJAK to binding.btnCatKataBijak
        )

        val activeTextColor = ContextCompat.getColor(requireContext(), R.color.card_text_light)
        val inactiveTextColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        categoryButtons.forEach { (type, button) ->
            if (type == activeCategory) {
                button.setBackgroundResource(R.drawable.bg_category_active)
                button.setTextColor(activeTextColor)
            } else {
                button.setBackgroundResource(R.drawable.bg_category_inactive)
                button.setTextColor(inactiveTextColor)
            }
        }
    }

    companion object {
        private const val KEY_CATEGORY = "key_category"
        private const val KEY_ITEM_ID = "key_item_id"
    }
}
