package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET

@JsonClass(generateAdapter = true)
data class IpWhoIsResponse(
  val ip: String? = null,
  val success: Boolean? = null,
  val type: String? = null,
  val country: String? = null,
  @Json(name = "country_code") val countryCode: String? = null,
  val region: String? = null,
  val city: String? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val connection: IpWhoIsConnection? = null,
  val timezone: IpWhoIsTimezone? = null,
)

@JsonClass(generateAdapter = true)
data class IpWhoIsConnection(
  val asn: Long? = null,
  val org: String? = null,
  val isp: String? = null,
)

@JsonClass(generateAdapter = true)
data class IpWhoIsTimezone(
  val id: String? = null,
  val utc: String? = null,
)

@JsonClass(generateAdapter = true)
data class IpApiCoResponse(
  val ip: String? = null,
  val version: String? = null,
  val city: String? = null,
  val region: String? = null,
  @Json(name = "country_name") val countryName: String? = null,
  @Json(name = "country_code") val countryCode: String? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val timezone: String? = null,
  @Json(name = "utc_offset") val utcOffset: String? = null,
  val asn: String? = null,
  val org: String? = null,
)

@JsonClass(generateAdapter = true)
data class FreeIpApiResponse(
  val ipAddress: String? = null,
  val ipVersion: Int? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
  val countryName: String? = null,
  val countryCode: String? = null,
  val regionName: String? = null,
  val cityName: String? = null,
  val timeZone: String? = null,
  val isProxy: Boolean? = null,
)

interface IpWhoIsApi {
  @GET(".")
  suspend fun fetchIpInfo(): IpWhoIsResponse
}

interface IpApiCoApi {
  @GET("json/")
  suspend fun fetchIpInfo(): IpApiCoResponse
}

interface FreeIpApi {
  @GET("api/json")
  suspend fun fetchIpInfo(): FreeIpApiResponse
}

object NetworkClientFactory {
  private val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .addInterceptor { chain ->
        val req = chain.request().newBuilder()
          .header("User-Agent", "ExitPulse/3.5.2 (Android)")
          .build()
        chain.proceed(req)
      }
      .build()
  }

  fun fetchRawJson(url: String): String {
    val request = Request.Builder().url(url).get().build()
    okHttpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IOException("HTTP ${response.code} from custom endpoint")
      }
      return response.body?.string() ?: throw IOException("Empty response from custom endpoint")
    }
  }

  val ipWhoIsApi: IpWhoIsApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://ipwho.is/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create())
      .build()
      .create(IpWhoIsApi::class.java)
  }

  val ipApiCoApi: IpApiCoApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://ipapi.co/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create())
      .build()
      .create(IpApiCoApi::class.java)
  }

  val freeIpApi: FreeIpApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://freeipapi.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create())
      .build()
      .create(FreeIpApi::class.java)
  }
}
