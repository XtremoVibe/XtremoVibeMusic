package com.xtremovibe.music

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.appcompat.app.AlertDialog
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app update check without the Play Store. Reads a version.json file with
 * versionCode, versionName, url and sha256. If a newer version exists, offers
 * to download it and hands it to the system installer (FileProvider).
 * When UPDATE_JSON_URL is blank the check is a no-op (pending stable hosting).
 */
object UpdateChecker {

    // Public version.json hosted in the GitHub repo (raw.githubusercontent.com).
    const val UPDATE_JSON_URL =
        "https://raw.githubusercontent.com/XtremoVibe/XtremoVibeMusic/main/version.json"

    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val url: String,
        val sha256: String
    )

    fun checkForUpdate(activity: MainActivity) {
        if (UPDATE_JSON_URL.isBlank()) return
        Thread {
            try {
                val info = fetchUpdateInfo() ?: return@Thread
                val current = activity.packageManager
                    .getPackageInfo(activity.packageName, 0).versionCode
                if (info.versionCode > current) {
                    activity.runOnUiThread { showUpdateDialog(activity, info) }
                }
            } catch (_: Exception) {
                // No connection or no update available: stay silent.
            }
        }.start()
    }

    private fun fetchUpdateInfo(): UpdateInfo? {
        val conn = (URL(UPDATE_JSON_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
        }
        conn.inputStream.bufferedReader().use { reader ->
            val json = JSONObject(reader.readText())
            return UpdateInfo(
                json.getInt("versionCode"),
                json.optString("versionName", ""),
                json.getString("url"),
                json.optString("sha256", "")
            )
        }
    }

    private fun showUpdateDialog(activity: MainActivity, info: UpdateInfo) {
        AlertDialog.Builder(activity)
            .setTitle("Nueva versión disponible")
            .setMessage("XtremoVibe Music ${info.versionName} está lista. ¿Descargarla e instalarla?")
            .setPositiveButton("Descargar") { _, _ -> downloadUpdate(activity, info) }
            .setNegativeButton("Ahora no", null)
            .show()
    }

    private fun downloadUpdate(activity: MainActivity, info: UpdateInfo) {
        val fileName = "xtremovibe-music-${info.versionName}.apk"
        val request = DownloadManager.Request(Uri.parse(info.url))
            .setTitle("XtremoVibe Music ${info.versionName}")
            .setDescription("Descargando actualización")
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            .setMimeType("application/vnd.android.package-archive")
        val dm = activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = dm.enqueue(request)
        UpdateInstallReceiver.pendingDownloadId = id
        UpdateInstallReceiver.expectedSha256 = info.sha256
        UpdateInstallReceiver.expectedFileName = fileName
    }
}
