package com.example.waygofrontend.data.remote

import android.os.Build
import com.example.waygofrontend.data.remote.api.WaygoApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private const val EMULATOR_BASE_URL = "http://10.0.2.2:8080/api/"

    // Cập nhật IP LAN này nếu máy tính đổi sang mạng Wi-Fi khác (kiểm tra bằng lệnh hostname -I)
    private const val DEVICE_LAN_BASE_URL = "http://192.168.88.160:8080/api/"

    private val BASE_URL: String
        get() = if (isEmulator()) EMULATOR_BASE_URL else DEVICE_LAN_BASE_URL

    val SERVER_ROOT_URL: String
        get() = BASE_URL.removeSuffix("api/").trimEnd('/')

    fun resolveImageUrl(rawUrl: String?): String? {
        val clean = rawUrl?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            return clean
        }
        return if (clean.startsWith("/")) "$SERVER_ROOT_URL$clean" else "$SERVER_ROOT_URL/$clean"
    }

    private fun isEmulator(): Boolean {
        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
            || Build.FINGERPRINT.startsWith("generic")
            || Build.FINGERPRINT.startsWith("unknown")
            || Build.HARDWARE.contains("goldfish")
            || Build.HARDWARE.contains("ranchu")
            || Build.MODEL.contains("google_sdk")
            || Build.MODEL.contains("Emulator")
            || Build.MODEL.contains("Android SDK built for x86")
            || Build.MANUFACTURER.contains("Genymotion")
            || Build.PRODUCT.contains("sdk_gphone")
            || Build.PRODUCT.contains("sdk")
            || Build.PRODUCT.contains("vbox86p")
            || Build.PRODUCT.contains("emulator")
            || Build.PRODUCT.contains("simulator")
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            // Gắn token admin (nếu đã đăng nhập admin) vào mọi request để backend kiểm tra quyền
            val token = AdminTokenStore.token
            val request = if (token != null) {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            } else {
                chain.request()
            }
            chain.proceed(request)
        }
        .addInterceptor(loggingInterceptor)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val api: WaygoApi by lazy { retrofit.create(WaygoApi::class.java) }
}
