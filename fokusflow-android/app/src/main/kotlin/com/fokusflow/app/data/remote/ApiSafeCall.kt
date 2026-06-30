package com.fokusflow.app.data.remote

import android.util.Log
import com.google.gson.Gson
import retrofit2.HttpException

/**
 * Führt einen API-Call sicher aus und loggt sowohl Erfolg als auch Fehler vollständig in Logcat.
 * Optional kann ein tag übergeben werden, z.B. den Endpunkt-Namen.
 */
suspend fun <T> safeApiCall(tag: String = "API", call: suspend () -> T): T? {
    return try {
        val result = call()
        try {
            val json = Gson().toJson(result)
            Log.i("safeApiCall/$tag", "Success response: $json")
        } catch (ser: Exception) {
            // Fallback: toString()
            Log.i("safeApiCall/$tag", "Success response (toString): ${result.toString()}")
        }
        result
    } catch (e: HttpException) {
        when (e.code()) {
            401 -> Log.e("safeApiCall/$tag", "⚠️ 401 Unauthorized - Token missing or invalid. User should login again.")
            403 -> Log.e("safeApiCall/$tag", "⚠️ 403 Forbidden - User doesn't have permission for this resource.")
            404 -> Log.w("safeApiCall/$tag", "⚠️ 404 Not Found - Resource doesn't exist: ${e.message()}")
            500, 502, 503, 504 -> Log.e("safeApiCall/$tag", "⚠️ Server Error ${e.code()} - Backend might be down: ${e.message()}")
            else -> Log.e("safeApiCall/$tag", "⚠️ HTTP ${e.code()} - ${e.message()}", e)
        }
        null
    } catch (e: Exception) {
        Log.e("safeApiCall/$tag", "API call failed", e)
        null
    }
}
