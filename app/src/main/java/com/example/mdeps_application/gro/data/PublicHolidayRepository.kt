package com.example.mdeps_application.gro.data

import android.content.Context
import com.example.mdeps_application.gro.data.remote.PublicHolidayApiService
import com.example.mdeps_application.gro.data.remote.PublicHolidayDto
import com.example.mdeps_application.gro.domain.PublicHoliday
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Feriados del Perú. Usa su propio cliente HTTP para no enviar el token de sesión a un tercero
 * y guarda la última respuesta en el dispositivo para funcionar sin conexión.
 */
object PublicHolidayRepository {
    private const val BASE_URL = "https://date.nager.at/"
    private const val COUNTRY_CODE = "PE"
    private const val CACHE = "public_holidays_cache"

    private val gson = Gson()
    private val memory = ConcurrentHashMap<Int, List<PublicHoliday>>()

    private val api: PublicHolidayApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PublicHolidayApiService::class.java)
    }

    suspend fun holidays(context: Context, year: Int): List<PublicHoliday> = withContext(Dispatchers.IO) {
        memory[year]?.let { return@withContext it }
        val preferences = context.applicationContext.getSharedPreferences(CACHE, Context.MODE_PRIVATE)
        val key = "${COUNTRY_CODE}_$year"
        try {
            val response = api.publicHolidays(year, COUNTRY_CODE)
            val holidays = response.toDomain()
            if (holidays.isNotEmpty()) {
                preferences.edit().putString(key, gson.toJson(response)).apply()
                memory[year] = holidays
            }
            holidays
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            val cached = preferences.getString(key, null) ?: return@withContext emptyList()
            runCatching { gson.fromJson(cached, Array<PublicHolidayDto>::class.java).toList().toDomain() }
                .getOrDefault(emptyList())
        }
    }

    private fun List<PublicHolidayDto>.toDomain(): List<PublicHoliday> = mapNotNull { dto ->
        val date = runCatching { LocalDate.parse(dto.date) }.getOrNull() ?: return@mapNotNull null
        val localName = dto.localName ?: dto.name ?: return@mapNotNull null
        PublicHoliday(date = date, localName = localName, englishName = dto.name ?: localName)
    }.sortedBy { it.date }
}
