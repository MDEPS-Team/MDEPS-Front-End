package com.example.mdeps_application.gro.data.remote

import retrofit2.http.GET
import retrofit2.http.Path

data class PublicHolidayDto(
    val date: String?,
    val localName: String?,
    val name: String?,
)

/** Servicio externo Nager.Date (https://date.nager.at). */
interface PublicHolidayApiService {
    @GET("api/v3/PublicHolidays/{year}/{countryCode}")
    suspend fun publicHolidays(
        @Path("year") year: Int,
        @Path("countryCode") countryCode: String,
    ): List<PublicHolidayDto>
}
