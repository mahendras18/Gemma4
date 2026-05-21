package com.example.aiassistantapp.data.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .build()

    // No timeout for local Gemma — wait as long as needed
    private val localOkHttpClient = OkHttpClient.Builder()
        .connectTimeout(0, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(0, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .build()

    val groqApi: GroqApi = Retrofit.Builder()
        .baseUrl("https://api.groq.com/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GroqApi::class.java)

    val claudeApi: ClaudeApi = Retrofit.Builder()
        .baseUrl("https://api.anthropic.com/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ClaudeApi::class.java)

    val boatApi: BoatApi = Retrofit.Builder()
        .baseUrl("https://boat-wvas.onrender.com/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(BoatApi::class.java)

    val openRouterApi: OpenRouterApi = Retrofit.Builder()
        .baseUrl("https://openrouter.ai/api/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(OpenRouterApi::class.java)

    val exaApi: ExaApi = Retrofit.Builder()
        .baseUrl("https://api.exa.ai/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ExaApi::class.java)

    val duckDuckGoApi: DuckDuckGoApi = Retrofit.Builder()
        .baseUrl("https://unglue-raking-osmosis.ngrok-free.dev/")
        .client(localOkHttpClient)   // no timeout — DDG search + scrape + Gemma takes > 60 s
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(DuckDuckGoApi::class.java)

    val localNodeApi: LocalNodeApi = Retrofit.Builder()
        .baseUrl("https://unglue-raking-osmosis.ngrok-free.dev/")
        .client(localOkHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(LocalNodeApi::class.java)
}
