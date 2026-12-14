package com.contoh.kumpulanpantun.model

import android.graphics.Color
import androidx.annotation.DrawableRes
import com.contoh.kumpulanpantun.R

enum class CardTheme(
    val displayName: String,
    @param:DrawableRes val backgroundRes: Int,
    val usesFixedColors: Boolean,
    val usesDarkText: Boolean,
    val startColor: Int,
    val centerColor: Int,
    val endColor: Int,
    val badgeBgColor: Int,
    val badgeTextColor: Int
) {
    LAVENDER(
        displayName = "Lavender",
        backgroundRes = R.drawable.bg_card_gradient,
        usesFixedColors = false,
        usesDarkText = true,
        startColor = Color.parseColor("#FFFFFF"),
        centerColor = Color.parseColor("#F5F1FF"),
        endColor = Color.parseColor("#EAF1FF"),
        badgeBgColor = Color.parseColor("#ECE8FF"),
        badgeTextColor = Color.parseColor("#6B5CE7")
    ),
    SUNSET(
        displayName = "Senja",
        backgroundRes = R.drawable.bg_card_sunset,
        usesFixedColors = true,
        usesDarkText = true,
        startColor = Color.parseColor("#FFF9F4"),
        centerColor = Color.parseColor("#FFECE5"),
        endColor = Color.parseColor("#FFE2ED"),
        badgeBgColor = Color.parseColor("#FFE0D8"),
        badgeTextColor = Color.parseColor("#B5415C")
    ),
    OCEAN(
        displayName = "Samudra",
        backgroundRes = R.drawable.bg_card_ocean,
        usesFixedColors = true,
        usesDarkText = true,
        startColor = Color.parseColor("#F5FCFF"),
        centerColor = Color.parseColor("#E7F5FF"),
        endColor = Color.parseColor("#E5EDFF"),
        badgeBgColor = Color.parseColor("#D9ECFF"),
        badgeTextColor = Color.parseColor("#2B62B8")
    ),
    MIDNIGHT(
        displayName = "Malam",
        backgroundRes = R.drawable.bg_card_midnight,
        usesFixedColors = true,
        usesDarkText = false,
        startColor = Color.parseColor("#231E46"),
        centerColor = Color.parseColor("#2F2763"),
        endColor = Color.parseColor("#1B2B52"),
        badgeBgColor = Color.parseColor("#3D3478"),
        badgeTextColor = Color.parseColor("#E8E3FF")
    );

    companion object {
        fun fromName(name: String?): CardTheme {
            return entries.firstOrNull { it.name == name } ?: LAVENDER
        }
    }
}
