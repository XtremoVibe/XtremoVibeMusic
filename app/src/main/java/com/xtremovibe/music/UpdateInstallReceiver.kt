package com.xtremovibe.music

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Receives the completed update download, copies it to the app's private
 * files (served through FileProvider), verifies the SHA-256 when one was
 * provided, and hands it to the system installer.
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    companion object {
        @Volatile
        var pendingDownloadId: Long = -1

        @Volatile
        var expectedSha256: String = ""

        @Volatile
        var expectedFileName: String = ""
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        if (id != pendingDownloadId) return
        pendingDownloadId = -1

        try {
            val downloadsDir =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val downloaded = File(downloadsDir, expectedFileName)
            if (!downloaded.exists()) return

            if (expectedSha256.isNotBlank()) {
                val actual = sha256(downloaded)
                if (!actual.equals(expectedSha256, ignoreCase = true)) {
                    Toast.makeText(
                        context,
                        "La actualización descargada no coincide (SHA-256).",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                }
            }

            val updatesDir = File(context.getExternalFilesDir(null), "updates").apply { mkdirs() }
            val localCopy = File(updatesDir, "xtremovibe-music.apk")
            downloaded.copyTo(localCopy, overwrite = true)

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                localCopy
            )
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(install)
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo instalar la actualización.", Toast.LENGTH_LONG)
                .show()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
