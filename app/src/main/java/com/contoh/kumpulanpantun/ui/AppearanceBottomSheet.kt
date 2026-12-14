package com.contoh.kumpulanpantun.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.setFragmentResult
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.databinding.BottomSheetAppearanceBinding
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.contoh.kumpulanpantun.preferences.TextSizeOption
import com.contoh.kumpulanpantun.preferences.ThemeMode
import com.contoh.kumpulanpantun.utils.EdgeToEdgeHelper
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class AppearanceBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetAppearanceBinding? = null
    private val binding get() = _binding!!

    private lateinit var appPrefs: AppPreferences

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAppearanceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        appPrefs = AppPreferences(requireContext())

        setupThemeButtons()
        setupCardThemeButtons()
        setupTextSizeButtons()
        refreshSelectionStates()
    }

    override fun onStart() {
        super.onStart()
        val bsDialog = dialog as? BottomSheetDialog ?: return
        bsDialog.behavior.skipCollapsed = true
        bsDialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        if (_binding != null) {
            EdgeToEdgeHelper.configureBottomSheetEdgeToEdge(
                dialog = bsDialog,
                contentRoot = binding.root
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupThemeButtons() {
        binding.btnThemeSystem.setOnClickListener { selectTheme(ThemeMode.SYSTEM) }
        binding.btnThemeLight.setOnClickListener { selectTheme(ThemeMode.LIGHT) }
        binding.btnThemeDark.setOnClickListener { selectTheme(ThemeMode.DARK) }
    }

    private fun setupCardThemeButtons() {
        binding.btnCardLavender.setOnClickListener { selectCardTheme(CardTheme.LAVENDER) }
        binding.btnCardSunset.setOnClickListener { selectCardTheme(CardTheme.SUNSET) }
        binding.btnCardOcean.setOnClickListener { selectCardTheme(CardTheme.OCEAN) }
        binding.btnCardMidnight.setOnClickListener { selectCardTheme(CardTheme.MIDNIGHT) }
    }

    private fun setupTextSizeButtons() {
        binding.btnTextSmall.setOnClickListener { selectTextSize(TextSizeOption.SMALL) }
        binding.btnTextMedium.setOnClickListener { selectTextSize(TextSizeOption.MEDIUM) }
        binding.btnTextLarge.setOnClickListener { selectTextSize(TextSizeOption.LARGE) }
    }

    private fun selectTheme(mode: ThemeMode) {
        if (appPrefs.getThemeMode() == mode) return
        appPrefs.setThemeMode(mode)
        refreshSelectionStates()
        dismiss()
    }

    private fun selectCardTheme(theme: CardTheme) {
        appPrefs.setCardTheme(theme)
        refreshSelectionStates()
        notifyAppearanceChanged()
    }

    private fun selectTextSize(size: TextSizeOption) {
        appPrefs.setTextSizeOption(size)
        refreshSelectionStates()
        notifyAppearanceChanged()
    }

    private fun notifyAppearanceChanged() {
        setFragmentResult(
            REQUEST_KEY_APPEARANCE,
            Bundle().apply { putBoolean("updated", true) }
        )
    }

    private fun refreshSelectionStates() {
        val activeText = ContextCompat.getColor(requireContext(), R.color.card_text_light)
        val inactiveText = ContextCompat.getColor(requireContext(), R.color.text_secondary)

        val currentTheme = appPrefs.getThemeMode()
        listOf(
            ThemeMode.SYSTEM to binding.btnThemeSystem,
            ThemeMode.LIGHT to binding.btnThemeLight,
            ThemeMode.DARK to binding.btnThemeDark
        ).forEach { (mode, btn) ->
            applyChipStyle(btn, mode == currentTheme, activeText, inactiveText)
        }

        val currentCard = appPrefs.getCardTheme()
        val cardOptions: List<Triple<CardTheme, LinearLayout, TextView>> = listOf(
            Triple(CardTheme.LAVENDER, binding.btnCardLavender, binding.tvCardLavender),
            Triple(CardTheme.SUNSET, binding.btnCardSunset, binding.tvCardSunset),
            Triple(CardTheme.OCEAN, binding.btnCardOcean, binding.tvCardOcean),
            Triple(CardTheme.MIDNIGHT, binding.btnCardMidnight, binding.tvCardMidnight)
        )
        cardOptions.forEach { (theme, container, label) ->
            if (theme == currentCard) {
                container.setBackgroundResource(R.drawable.bg_category_active)
                label.setTextColor(activeText)
            } else {
                container.setBackgroundResource(R.drawable.bg_category_inactive)
                label.setTextColor(inactiveText)
            }
        }

        val currentTextSize = appPrefs.getTextSizeOption()
        listOf(
            TextSizeOption.SMALL to binding.btnTextSmall,
            TextSizeOption.MEDIUM to binding.btnTextMedium,
            TextSizeOption.LARGE to binding.btnTextLarge
        ).forEach { (option, btn) ->
            applyChipStyle(btn, option == currentTextSize, activeText, inactiveText)
        }
    }

    private fun applyChipStyle(
        view: TextView,
        isSelected: Boolean,
        activeColor: Int,
        inactiveColor: Int
    ) {
        if (isSelected) {
            view.setBackgroundResource(R.drawable.bg_category_active)
            view.setTextColor(activeColor)
        } else {
            view.setBackgroundResource(R.drawable.bg_category_inactive)
            view.setTextColor(inactiveColor)
        }
    }

    companion object {
        const val TAG = "AppearanceBottomSheet"
        const val REQUEST_KEY_APPEARANCE = "request_appearance_updated"
    }
}
