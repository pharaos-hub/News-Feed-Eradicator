package com.feederadicator.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Minimal HTTP GET abstraction — testable via a fake.
 */
interface HttpClient {
    /**
     * Performs a GET request and returns the response body as a UTF-8 string.
     * Throws [IOException] on network or HTTP error.
     */
    suspend fun get(url: String): String
}

/** Production implementation using [HttpURLConnection]. */
@Singleton
class DefaultHttpClient @Inject constructor() : HttpClient {

    override suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout    = 10_000
            connection.requestMethod  = "GET"
            connection.connect()
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP $code for $url")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
