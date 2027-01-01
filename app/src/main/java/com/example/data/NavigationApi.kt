package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class NominatimPlaceDto(
    @Json(name = "place_id") val placeId: Long = 0L,
    @Json(name = "display_name") val displayName: String = "",
    @Json(name = "name") val name: String? = null,
    @Json(name = "lat") val lat: String = "",
    @Json(name = "lon") val lon: String = "",
    @Json(name = "type") val type: String? = null,
)

@JsonClass(generateAdapter = true)
data class OsrmRouteResponseDto(
    @Json(name = "code") val code: String = "",
    @Json(name = "routes") val routes: List<OsrmRouteDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OsrmRouteDto(
    @Json(name = "distance") val distance: Double = 0.0,
    @Json(name = "duration") val duration: Double = 0.0,
    @Json(name = "geometry") val geometry: OsrmGeometryDto? = null,
    @Json(name = "legs") val legs: List<OsrmLegDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OsrmGeometryDto(
    @Json(name = "coordinates") val coordinates: List<List<Double>> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OsrmLegDto(
    @Json(name = "steps") val steps: List<OsrmStepDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OsrmStepDto(
    @Json(name = "distance") val distance: Double = 0.0,
    @Json(name = "duration") val duration: Double = 0.0,
    @Json(name = "name") val name: String = "",
    @Json(name = "maneuver") val maneuver: OsrmManeuverDto? = null,
)

@JsonClass(generateAdapter = true)
data class OsrmManeuverDto(
    @Json(name = "type") val type: String = "",
    @Json(name = "modifier") val modifier: String? = null,
    @Json(name = "exit") val exit: Int? = null,
    @Json(name = "location") val location: List<Double> = emptyList(),
)

interface NominatimService {
    @GET("search")
    suspend fun searchPlaces(
        @Query("q") query: String,
        @Query("format") format: String = "json",
        @Query("countrycodes") countryCodes: String = "tr",
        @Query("accept-language") acceptLanguage: String = "tr",
        @Query("limit") limit: Int = 6,
        @Query("addressdetails") addressDetails: Int = 0,
        @Query("viewbox") viewbox: String? = null,
        @Query("bounded") bounded: Int? = null,
    ): List<NominatimPlaceDto>
}

interface OsrmService {
    @GET("route/v1/driving/{coordinates}")
    suspend fun getDrivingRoute(
        @Path("coordinates", encoded = true) coordinates: String,
        @Query("overview") overview: String = "full",
        @Query("geometries") geometries: String = "geojson",
        @Query("steps") steps: Boolean = true,
        @Query("annotations") annotations: Boolean = false,
    ): OsrmRouteResponseDto
}

object NavigationNetworkClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val userAgentInterceptor = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header("User-Agent", "YolMedya/1.0 (Android Auto Navigation)")
            .build()
        chain.proceed(req)
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(userAgentInterceptor)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val nominatim: NominatimService by lazy {
        Retrofit.Builder()
            .baseUrl("https://nominatim.openstreetmap.org/")
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NominatimService::class.java)
    }

    val osrm: OsrmService by lazy {
        Retrofit.Builder()
            .baseUrl("https://router.project-osrm.org/")
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OsrmService::class.java)
    }
}
