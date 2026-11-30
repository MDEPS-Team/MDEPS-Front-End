package com.example.mdeps_application.core.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mdeps_application.iam.data.iamAuthDataStore
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.google.gson.GsonBuilder

object RetrofitClient {
    const val BASE_URL = "https://mdeps-back-end-production-1d49.up.railway.app/"

    fun <T> createService(context: Context, serviceClass: Class<T>): T {
        val appContext = context.applicationContext
        val authInterceptor = BearerTokenInterceptor(appContext.iamAuthDataStore)
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
            redactHeader("Authorization")
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().serializeNulls().create()))
            .build()
            .create(serviceClass)
    }
}

private class BearerTokenInterceptor(
    private val dataStore: DataStore<Preferences>,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val original = chain.request()
        if (original.url.encodedPath.startsWith("/api/v1/authentication/")) {
            return chain.proceed(original)
        }
        val token = runCatching {
            runBlocking { dataStore.data.first()[ACCESS_TOKEN_KEY]?.trim() }
        }.getOrNull()
        val authenticated = if (token.isNullOrEmpty()) {
            original
        } else {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(authenticated)
    }

    private companion object {
        val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
    }
}
