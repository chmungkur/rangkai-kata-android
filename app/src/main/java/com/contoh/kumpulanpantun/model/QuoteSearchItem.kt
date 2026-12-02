package com.contoh.kumpulanpantun.model

data class QuoteSearchItem(
    val category: CategoryType,
    val item: ContentItem,
    val isCustom: Boolean = false,
    val customId: Long = 0L
) {
    fun uniqueKey(): String = if (isCustom) "CUSTOM_$customId" else "${category.name}_${item.id}"
}
