package com.contoh.kumpulanpantun.adapter

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.contoh.kumpulanpantun.databinding.ItemCustomQuoteBinding
import com.contoh.kumpulanpantun.model.CustomQuote
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter

class CustomQuoteAdapter(
    private val onItemClick: (CustomQuote) -> Unit,
    private val onEditClick: (CustomQuote) -> Unit,
    private val onDeleteClick: (CustomQuote) -> Unit,
    private val onCopyClick: (CustomQuote) -> Unit,
    private val onShareClick: (CustomQuote) -> Unit
) : ListAdapter<CustomQuote, CustomQuoteAdapter.CustomQuoteViewHolder>(CustomDiffCallback) {

    private var textSizeSp: Float = 15f

    fun updateTextSizeSp(newSizeSp: Float) {
        if (textSizeSp != newSizeSp) {
            textSizeSp = newSizeSp
            if (itemCount > 0) {
                notifyItemRangeChanged(0, itemCount)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CustomQuoteViewHolder {
        val binding = ItemCustomQuoteBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CustomQuoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CustomQuoteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CustomQuoteViewHolder(
        private val binding: ItemCustomQuoteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CustomQuote) {
            binding.tvCustomCategory.text = item.category.displayName
            QuoteTextFormatter.applyTo(binding.tvCustomText, item.text)
            binding.tvCustomText.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)

            binding.root.setOnClickListener { onItemClick(item) }
            binding.btnCustomEdit.setOnClickListener { onEditClick(item) }
            binding.btnCustomDelete.setOnClickListener { onDeleteClick(item) }
            binding.btnCustomCopy.setOnClickListener { onCopyClick(item) }
            binding.btnCustomShare.setOnClickListener { onShareClick(item) }
        }
    }

    private object CustomDiffCallback : DiffUtil.ItemCallback<CustomQuote>() {
        override fun areItemsTheSame(oldItem: CustomQuote, newItem: CustomQuote): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: CustomQuote, newItem: CustomQuote): Boolean {
            return oldItem == newItem
        }
    }
}
