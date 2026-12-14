package com.contoh.kumpulanpantun.adapter

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.contoh.kumpulanpantun.databinding.ItemFavoriteBinding
import com.contoh.kumpulanpantun.model.FavoriteItem
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter

class FavoriteAdapter(
    private val onItemClick: (FavoriteItem) -> Unit,
    private val onCopyClick: (FavoriteItem) -> Unit,
    private val onShareClick: (FavoriteItem) -> Unit,
    private val onDeleteClick: (FavoriteItem) -> Unit
) : ListAdapter<FavoriteItem, FavoriteAdapter.FavoriteViewHolder>(FavoriteDiffCallback) {

    private var textSizeSp: Float = 15f

    fun updateTextSizeSp(newSizeSp: Float) {
        if (textSizeSp != newSizeSp) {
            textSizeSp = newSizeSp
            if (itemCount > 0) {
                notifyItemRangeChanged(0, itemCount)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavoriteViewHolder {
        val binding = ItemFavoriteBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FavoriteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FavoriteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class FavoriteViewHolder(
        private val binding: ItemFavoriteBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FavoriteItem) {
            binding.tvFavCategory.text = item.category.displayName
            QuoteTextFormatter.applyTo(binding.tvFavText, item.text)
            binding.tvFavText.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)

            binding.root.setOnClickListener {
                onItemClick(item)
            }
            binding.btnFavCopy.setOnClickListener {
                onCopyClick(item)
            }
            binding.btnFavShare.setOnClickListener {
                onShareClick(item)
            }
            binding.btnFavDelete.setOnClickListener {
                onDeleteClick(item)
            }
        }
    }

    private object FavoriteDiffCallback : DiffUtil.ItemCallback<FavoriteItem>() {
        override fun areItemsTheSame(oldItem: FavoriteItem, newItem: FavoriteItem): Boolean {
            return oldItem.uniqueKey() == newItem.uniqueKey()
        }

        override fun areContentsTheSame(oldItem: FavoriteItem, newItem: FavoriteItem): Boolean {
            return oldItem == newItem
        }
    }
}
