package com.contoh.kumpulanpantun.model

data class CustomQuote(
    val id: Long,
    val category: CategoryType,
    val text: String,
    val updatedAt: Long
)
