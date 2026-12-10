package com.example.clothingstore.ui

import java.text.NumberFormat
import java.util.Locale

object Money {
    private val nf = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"))
    fun format(value: Double): String = nf.format(value)
}