package com.contoh.kumpulanpantun.adapter

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.databinding.ItemNativeAdBinding
import com.contoh.kumpulanpantun.databinding.ItemSearchQuoteBinding
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter
import com.google.android.gms.ads.nativead.NativeAd

sealed class SearchListItem {
    data class Quote(
        val entry: QuoteSearchItem,
        val isFavorite: Boolean
    ) : SearchListItem()

    data class Ad(val nativeAd: NativeAd) : SearchListItem()
}

class QuoteSearchAdapter(
    private val textSizeSp: Float = 15f,
    private val isFavorite: (QuoteSearchItem) -> Boolean,
    private val onItemClick: (QuoteSearchItem) -> Unit,
    private val onCopyClick: (QuoteSearchItem) -> Unit,
    private val onFavoriteClick: (QuoteSearchItem) -> Unit
) : ListAdapter<SearchListItem, RecyclerView.ViewHolder>(SearchDiffCallback) {

    fun buildRows(
        items: List<QuoteSearchItem>,
        nativeAd: NativeAd?
    ): List<SearchListItem> {
        val showAd = nativeAd != null && items.size >= NATIVE_AD_MIN_ITEMS
        val rows = ArrayList<SearchListItem>(items.size + if (showAd) 1 else 0)
        items.forEach { entry ->
            val fav = !entry.isCustom && entry.item.id > 0 && isFavorite(entry)
            rows.add(SearchListItem.Quote(entry = entry, isFavorite = fav))
        }
        if (showAd) {
            rows.add(NATIVE_AD_POSITION, SearchListItem.Ad(nativeAd))
        }
        return rows
    }

    fun submitSearchResults(
        items: List<QuoteSearchItem>,
        nativeAd: NativeAd?
    ) {
        submitList(buildRows(items, nativeAd))
    }

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is SearchListItem.Quote -> TYPE_QUOTE
            is SearchListItem.Ad -> TYPE_NATIVE_AD
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_NATIVE_AD -> NativeAdViewHolder(
                ItemNativeAdBinding.inflate(inflater, parent, false)
            )
            else -> SearchViewHolder(
                ItemSearchQuoteBinding.inflate(inflater, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is SearchListItem.Quote -> (holder as SearchViewHolder).bind(row)
            is SearchListItem.Ad -> (holder as NativeAdViewHolder).bind(row.nativeAd)
        }
    }

    inner class SearchViewHolder(
        private val binding: ItemSearchQuoteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: SearchListItem.Quote) {
            val entry = row.entry
            binding.tvSearchCategory.text = if (entry.isCustom) {
                binding.root.context.getString(
                    R.string.search_custom_badge,
                    entry.category.displayName
                )
            } else {
                entry.category.displayName
            }
            QuoteTextFormatter.applyTo(binding.tvSearchQuoteText, entry.item.text)
            binding.tvSearchQuoteText.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)

            if (entry.isCustom || entry.item.id <= 0) {
                binding.btnSearchFavorite.visibility = View.GONE
            } else {
                binding.btnSearchFavorite.visibility = View.VISIBLE
                updateFavoriteIcon(row.isFavorite)
                binding.btnSearchFavorite.setOnClickListener {
                    onFavoriteClick(entry)
                }
            }

            binding.root.setOnClickListener {
                onItemClick(entry)
            }
            binding.btnSearchCopy.setOnClickListener {
                onCopyClick(entry)
            }
        }

        private fun updateFavoriteIcon(active: Boolean) {
            binding.btnSearchFavorite.setImageResource(
                if (active) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
            )
            binding.btnSearchFavorite.setColorFilter(
                ContextCompat.getColor(
                    binding.root.context,
                    if (active) R.color.favorite_active else R.color.favorite_inactive
                )
            )
            binding.btnSearchFavorite.contentDescription = binding.root.context.getString(
                if (active) R.string.cd_delete_favorite else R.string.cd_favorite_toggle
            )
        }
    }

    inner class NativeAdViewHolder(
        private val binding: ItemNativeAdBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(ad: NativeAd) {
            val adView = binding.nativeAdView

            adView.headlineView = binding.tvAdHeadline
            adView.bodyView = binding.tvAdBody
            adView.callToActionView = binding.btnAdCallToAction
            adView.iconView = binding.ivAdIcon
            adView.advertiserView = binding.tvAdAdvertiser
            adView.adChoicesView = binding.adChoices

            binding.tvAdHeadline.text = ad.headline

            if (ad.body.isNullOrBlank()) {
                binding.tvAdBody.visibility = View.GONE
            } else {
                binding.tvAdBody.visibility = View.VISIBLE
                binding.tvAdBody.text = ad.body
            }

            if (ad.callToAction.isNullOrBlank()) {
                binding.btnAdCallToAction.visibility = View.GONE
            } else {
                binding.btnAdCallToAction.visibility = View.VISIBLE
                binding.btnAdCallToAction.text = ad.callToAction
            }

            if (ad.icon?.drawable != null) {
                binding.ivAdIcon.visibility = View.VISIBLE
                (binding.ivAdIcon as ImageView).setImageDrawable(ad.icon?.drawable)
            } else {
                binding.ivAdIcon.visibility = View.GONE
            }

            if (ad.advertiser.isNullOrBlank()) {
                binding.tvAdAdvertiser.visibility = View.GONE
            } else {
                binding.tvAdAdvertiser.visibility = View.VISIBLE
                binding.tvAdAdvertiser.text = ad.advertiser
            }

            adView.setNativeAd(ad)
        }
    }

    private object SearchDiffCallback : DiffUtil.ItemCallback<SearchListItem>() {
        override fun areItemsTheSame(oldItem: SearchListItem, newItem: SearchListItem): Boolean {
            return when {
                oldItem is SearchListItem.Quote && newItem is SearchListItem.Quote ->
                    oldItem.entry.uniqueKey() == newItem.entry.uniqueKey()
                oldItem is SearchListItem.Ad && newItem is SearchListItem.Ad ->
                    oldItem.nativeAd === newItem.nativeAd
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: SearchListItem, newItem: SearchListItem): Boolean {
            return oldItem == newItem
        }
    }

    companion object {
        private const val TYPE_QUOTE = 0
        private const val TYPE_NATIVE_AD = 1
        private const val NATIVE_AD_MIN_ITEMS = 8
        private const val NATIVE_AD_POSITION = 8
    }
}
