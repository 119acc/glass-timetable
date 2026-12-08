package com.glass.timetable.data

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL

/** Minimal WebDAV client: PUT upload and GET download of the backup JSON file. */
object WebDavClient {

    fun upload(remoteUrl: String, body: String, user: String, pass: String): Boolean {
        val conn = URL(remoteUrl).openConnection() as HttpURLConnection
        return runCatching {
            conn.requestMethod = "PUT"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.doOutput = true
            if (user.isNotBlank()) {
                conn.setRequestProperty("Authorization", "Basic " + basic(user, pass))
            }
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }

    fun download(remoteUrl: String, user: String, pass: String): String? {
        val conn = URL(remoteUrl).openConnection() as HttpURLConnection
        return runCatching {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            if (user.isNotBlank()) {
                conn.setRequestProperty("Authorization", "Basic " + basic(user, pass))
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return null
            }
            val text = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            text
        }.getOrNull()
    }

    private fun basic(user: String, pass: String): String =
        Base64.encodeToString("$user:$pass".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
}
