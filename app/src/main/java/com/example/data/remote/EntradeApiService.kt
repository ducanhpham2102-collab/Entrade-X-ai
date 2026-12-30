package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class EntradeOhlcResponse(
    @Json(name = "t") val t: List<Long>? = null,
    @Json(name = "o") val o: List<Double>? = null,
    @Json(name = "h") val h: List<Double>? = null,
    @Json(name = "l") val l: List<Double>? = null,
    @Json(name = "c") val c: List<Double>? = null,
    @Json(name = "v") val v: List<Double>? = null,
    @Json(name = "nextTime") val nextTime: Long? = null,
    @Json(name = "s") val status: String? = null
)

interface EntradeApiService {
    @GET("chart-api/v2/ohlcs/stock")
    suspend fun getStockOhlcs(
        @Query("from") fromSec: Long,
        @Query("to") toSec: Long,
        @Query("symbol") symbol: String,
        @Query("resolution") resolution: String = "1D"
    ): EntradeOhlcResponse

    @GET("chart-api/v2/ohlcs/index")
    suspend fun getIndexOhlcs(
        @Query("from") fromSec: Long,
        @Query("to") toSec: Long,
        @Query("symbol") symbol: String,
        @Query("resolution") resolution: String = "1D"
    ): EntradeOhlcResponse
}

object EntradeNetworkClient {
    private const val BASE_URL = "https://services.entrade.com.vn/"

    private val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Origin", "https://www.dnse.com.vn")
                    .header("Referer", "https://www.dnse.com.vn/")
                    .header("User-Agent", "Mozilla/5.0 (Android) EntradeAI/1.0")
                    .build()
                chain.proceed(request)
            }
            .addInterceptor(logging)
            .build()
    }

    val apiService: EntradeApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(EntradeApiService::class.java)
    }
}
