package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface GoogleSheetsApiService {
    @Headers(
        "Content-Type: application/json; charset=utf-8",
        "Accept: application/json"
    )
    @POST
    suspend fun postSurveyData(
        @Url webAppUrl: String,
        @Body payload: SurveySyncPayload
    ): Response<ResponseBody>
}

object GoogleSheetsClient {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        // Google Apps Script Web Apps respond to POST /exec with a 302 redirect
        // to script.googleusercontent.com/macros/echo?... which returns the JSON result via GET.
        // Enabling followRedirects + followSslRedirects ensures OkHttp seamlessly handles 302 redirects.
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    val apiService: GoogleSheetsApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://script.google.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GoogleSheetsApiService::class.java)
    }

    private val responseAdapter = moshi.adapter(SheetsSyncResponse::class.java)

    fun parseResponse(rawBody: String?): SheetsSyncResponse? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching { responseAdapter.fromJson(rawBody) }.getOrNull()
    }
}
