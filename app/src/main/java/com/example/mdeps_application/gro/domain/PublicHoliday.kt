package com.example.mdeps_application.gro.domain

import java.time.LocalDate

data class PublicHoliday(
    val date: LocalDate,
    val localName: String,
    val englishName: String,
)
