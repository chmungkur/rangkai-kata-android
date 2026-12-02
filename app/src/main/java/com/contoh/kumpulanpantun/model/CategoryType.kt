package com.contoh.kumpulanpantun.model

enum class CategoryType(val displayName: String) {
    PANTUN("Pantun"),
    GOMBAL("Gombal"),
    KATA_MUTIARA("Kata Mutiara"),
    KATA_BIJAK("Kata Bijak");

    companion object {
        fun fromName(name: String?): CategoryType {
            return entries.firstOrNull { it.name == name } ?: PANTUN
        }
    }
}
