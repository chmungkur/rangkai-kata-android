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
import com.contoh.kumpulanpantun.databinding.ItemTampilBinding
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter
import com.google.android.gms.ads.nativead.NativeAd

sealed class TampilListItem {
    data class Quote(val entry: QuoteSearchItem) : TampilListItem()
    data class Ad(val nativeAd: NativeAd) : TampilListItem()
}

class TampilAdapter(
    private val isFavorite: (QuoteSearchItem) -> Boolean,
    private val onItemClick: (QuoteSearchItem) -> Unit,
    private val onFavoriteClick: (QuoteSearchItem) -> Unit
) : ListAdapter<TampilListItem, RecyclerView.ViewHolder>(DiffCallback) {

    private var textSizeSp = 15f

    fun submitContent(items: List<QuoteSearchItem>, nativeAd: NativeAd?) {
        val rows = mutableListOf<TampilListItem>()

        items.forEach { item ->
            rows.add(TampilListItem.Quote(item))
        }

        // Iklan ditempatkan setelah delapan kutipan pertama.
        if (nativeAd != null && items.size >= 8) {
            rows.add(8, TampilListItem.Ad(nativeAd))
        }

        submitList(rows)
    }

    fun updateTextSizeSp(size: Float) {
        if (textSizeSp != size) {
            textSizeSp = size
            notifyItemRangeChanged(0, itemCount)
        }
    }

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is TampilListItem.Quote -> TYPE_QUOTE
            is TampilListItem.Ad -> TYPE_NATIVE_AD
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        return when (viewType) {
            TYPE_NATIVE_AD -> NativeAdViewHolder(
                ItemNativeAdBinding.inflate(inflater, parent, false)
            )

            else -> TampilViewHolder(
                ItemTampilBinding.inflate(inflater, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is TampilListItem.Quote -> {
                (holder as TampilViewHolder).bind(item.entry)
            }

            is TampilListItem.Ad -> {
                (holder as NativeAdViewHolder).bind(item.nativeAd)
            }
        }
    }

    inner class TampilViewHolder(
        private val binding: ItemTampilBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: QuoteSearchItem) {
            binding.tvTampilCategory.text = item.category.displayName
            QuoteTextFormatter.applyTo(binding.tvTampilText, item.item.text)
            binding.tvTampilText.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                textSizeSp
            )

            updateFavoriteIcon(item)

            binding.root.setOnClickListener {
                onItemClick(item)
            }

            binding.btnTampilFavorite.setOnClickListener {
                onFavoriteClick(item)
                updateFavoriteIcon(item)
            }
        }

        private fun updateFavoriteIcon(item: QuoteSearchItem) {
            val active = isFavorite(item)

            binding.btnTampilFavorite.setImageResource(
                if (active) R.drawable.ic_favorite_filled
                else R.drawable.ic_favorite_border
            )

            binding.btnTampilFavorite.setColorFilter(
                ContextCompat.getColor(
                    binding.root.context,
                    if (active) R.color.favorite_active
                    else R.color.favorite_inactive
                )
            )

            binding.btnTampilFavorite.contentDescription =
                binding.root.context.getString(
                    if (active) R.string.cd_delete_favorite
                    else R.string.cd_favorite_toggle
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

    private object DiffCallback : DiffUtil.ItemCallback<TampilListItem>() {
        override fun areItemsTheSame(
            oldItem: TampilListItem,
            newItem: TampilListItem
        ): Boolean {
            return when {
                oldItem is TampilListItem.Quote &&
                    newItem is TampilListItem.Quote ->
                    oldItem.entry.uniqueKey() == newItem.entry.uniqueKey()

                oldItem is TampilListItem.Ad &&
                    newItem is TampilListItem.Ad ->
                    oldItem.nativeAd === newItem.nativeAd

                else -> false
            }
        }

        override fun areContentsTheSame(
            oldItem: TampilListItem,
            newItem: TampilListItem
        ): Boolean = oldItem == newItem
    }

    companion object {
        private const val TYPE_QUOTE = 0
        private const val TYPE_NATIVE_AD = 1
    }
}
