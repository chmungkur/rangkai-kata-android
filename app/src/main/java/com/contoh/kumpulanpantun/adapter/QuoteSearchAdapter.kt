package com.contoh.kumpulanpantun.adapter

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.databinding.ItemSearchQuoteBinding
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter

class QuoteSearchAdapter(
    private val textSizeSp: Float = 15f,
    private val onItemClick: (QuoteSearchItem) -> Unit,
    private val onCopyClick: (QuoteSearchItem) -> Unit
) : ListAdapter<QuoteSearchItem, QuoteSearchAdapter.SearchViewHolder>(SearchDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SearchViewHolder {
        val binding = ItemSearchQuoteBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SearchViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SearchViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SearchViewHolder(
        private val binding: ItemSearchQuoteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: QuoteSearchItem) {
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

            binding.root.setOnClickListener {
                onItemClick(entry)
            }
            binding.btnSearchCopy.setOnClickListener {
                onCopyClick(entry)
            }
        }
    }

    private object SearchDiffCallback : DiffUtil.ItemCallback<QuoteSearchItem>() {
        override fun areItemsTheSame(oldItem: QuoteSearchItem, newItem: QuoteSearchItem): Boolean {
            return oldItem.uniqueKey() == newItem.uniqueKey()
        }

        override fun areContentsTheSame(oldItem: QuoteSearchItem, newItem: QuoteSearchItem): Boolean {
            return oldItem == newItem
        }
    }
}
