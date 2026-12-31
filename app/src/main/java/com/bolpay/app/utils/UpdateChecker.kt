package com.bolpay.app.utils

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val pageUrl: String
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Manual-only GitHub Releases update checker.
 * NEVER runs automatically in the background — only executes when the user taps "Check for updates".
 */
object UpdateChecker {

    private const val RELEASES_API = "https://api.github.com/repos/NIKHILPNAIK/BolPay/releases/latest"
    const val RELEASES_PAGE = "https://github.com/NIKHILPNAIK/BolPay/releases/latest"

    fun checkNow(currentVersion: String): UpdateCheckResult {
        return try {
            val conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "BolPay-Android/$currentVersion")
            }
            val code = conn.responseCode
            if (code == 404) {
                conn.disconnect()
                return UpdateCheckResult.UpToDate(currentVersion, currentVersion)
            }
            if (code !in 200..299) {
                conn.disconnect()
                return UpdateCheckResult.Error("GitHub returned HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tag = json.optString("tag_name").removePrefix("v").removePrefix("V").trim()
            val pageUrl = json.optString("html_url").ifBlank { RELEASES_PAGE }
            val notes = json.optString("body").trim().take(280)

            var apkUrl = pageUrl
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").ifBlank { pageUrl }
                        break
                    }
                }
            }

            if (tag.isNotBlank() && isNewerVersion(tag, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(
                    currentVersion = currentVersion,
                    latestVersion = tag,
                    releaseNotes = notes,
                    downloadUrl = apkUrl,
                    pageUrl = pageUrl
                )
            } else {
                UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestVersion = tag.ifBlank { currentVersion }
                )
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "No internet connection")
        }
    }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
