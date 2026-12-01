package com.mindspark.compose.core.network

import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.config.EnvConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

fun buildOkHttp(auth: AuthService): OkHttpClient {
    return OkHttpClient.Builder()
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(auth))
        .authenticator(TokenAuthenticator(auth))
        .build()
}

fun buildLongTimeoutClient(base: OkHttpClient, readSeconds: Long): OkHttpClient {
    return base.newBuilder()
        .readTimeout(readSeconds, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()
}

fun buildRetrofit(env: EnvConfig, client: OkHttpClient): Retrofit {
    val json = Json { ignoreUnknownKeys = true }
    val contentType = "application/json".toMediaType()
    val baseUrl = if (env.apiUrl.endsWith("/")) env.apiUrl else "${env.apiUrl}/"
    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
}
