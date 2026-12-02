package com.contoh.kumpulanpantun.model

data class FavoriteItem(
    val category: CategoryType,
    val id: Int,
    val text: String,
    val savedAt: Long
) {
    fun uniqueKey(): String = "${category.name}_$id"
}
