package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RadioBrowserStationDto(
    @Json(name = "stationuuid") val stationUuid: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "url_resolved") val urlResolved: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "homepage") val homepage: String = "",
    @Json(name = "favicon") val favicon: String = "",
    @Json(name = "tags") val tags: String = "",
    @Json(name = "clickcount") val clickCount: Int = 0,
    @Json(name = "votes") val votes: Int = 0,
    @Json(name = "bitrate") val bitrate: Int = 0,
    @Json(name = "lastcheckok") val lastCheckOk: Int = 1,
)

interface RadioBrowserService {
    @GET("json/stations/bycountrycodeexact/TR")
    suspend fun getTopTurkishRadios(
        @Query("order") order: String = "clickcount",
        @Query("reverse") reverse: Boolean = true,
        @Query("limit") limit: Int = 40,
        @Query("hidebroken") hideBroken: Boolean = true,
    ): List<RadioBrowserStationDto>
}

object RadioBrowserClient {
    private const val BASE_URL = "https://de1.api.radio-browser.info/"

    val service: RadioBrowserService by lazy {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "YolMedya/1.0 (Android Automotive Media)")
                    .build()
                chain.proceed(req)
            }
            .build()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RadioBrowserService::class.java)
    }
}
