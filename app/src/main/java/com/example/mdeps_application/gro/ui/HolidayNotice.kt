package com.example.mdeps_application.gro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mdeps_application.R
import com.example.mdeps_application.gro.data.PublicHolidayRepository
import com.example.mdeps_application.gro.domain.PublicHoliday
import com.example.mdeps_application.ui.Vx
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Avisa si la fecha elegida es feriado, con datos del servicio externo Nager.Date. */
@Composable
fun HolidayNotice(date: LocalDate, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val holidays by produceState<List<PublicHoliday>?>(initialValue = null, date.year) {
        value = null
        value = PublicHolidayRepository.holidays(context, date.year)
    }
    val locale = Locale.getDefault()
    fun PublicHoliday.displayName() = if (locale.language == "es") localName else englishName

    val loaded = holidays
    val onDate = loaded?.firstOrNull { it.date == date }
    val next = loaded?.firstOrNull { it.date.isAfter(date) }
    val message = when {
        loaded == null -> stringResource(R.string.holiday_loading)
        loaded.isEmpty() -> stringResource(R.string.holiday_unavailable)
        onDate != null -> stringResource(R.string.holiday_on_date, onDate.displayName())
        next != null -> stringResource(
            R.string.holiday_next,
            next.displayName(),
            next.date.format(DateTimeFormatter.ofPattern("d MMM", locale)),
        )
        else -> stringResource(R.string.holiday_none)
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (onDate != null) Vx.RedSoft else Vx.BlueSoft)
            .padding(12.dp),
    ) {
        Text(
            message,
            color = if (onDate != null) Vx.Red else Vx.Blue,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(stringResource(R.string.holiday_source), color = Vx.Muted, fontSize = 10.sp)
    }
}
