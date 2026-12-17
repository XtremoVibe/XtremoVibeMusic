package com.xtremovibe.music

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var loadingView: View
    private lateinit var offlineView: View

    companion object {
        const val PAGE_URL =
            "https://muse.ai/s/xtremovibe-music-zxs6oxfcxbxrxluxb/CNOsVIKBfEusdNB85Tx9OcCoqaULKXwjcCCkXlB48UU"
        const val SPOTIFY_PLAYLIST_URL = "https://open.spotify.com/playlist/1jQwx9b4wg9UZGJDr793tV"
        const val YOUTUBE_PLAYLIST_URL = "https://youtube.com/playlist?list=PLKm7qCVrnMmiQf-6QKjiyCCm4SYSF-CbL"
        const val CREATOR_CREDIT = "Luis Raúl Rodríguez · XtremoVibe"
        const val NO_ADS_LINE = "Sin anuncios ni placement pagado"
        private const val MENU_SHARE = 1
        private const val MENU_SPOTIFY = 2
        private const val MENU_YOUTUBE = 3
        private const val MENU_BROWSER = 4
        private const val MENU_ABOUT = 5
        private const val MENU_REPORT = 6
        const val REPORT_EMAIL = "medianextgen1@gmail.com"
        private const val NOTIFICATION_PERMISSION_REQUEST = 100
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webview)
        loadingView = findViewById(R.id.loading_view)
        offlineView = findViewById(R.id.offline_view)
        findViewById<Button>(R.id.retry_button).setOnClickListener { retryLoad() }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = true
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return false // all navigation stays inside the WebView
            }

            override fun onPageFinished(view: WebView, url: String?) {
                loadingView.visibility = View.GONE
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) {
                    showOffline()
                }
            }
        }
        webView.webChromeClient = WebChromeClient()

        if (savedInstanceState == null) {
            // The page opens by default on "Hoy suena" according to the time of day.
            if (isOnline()) {
                webView.loadUrl(PAGE_URL)
            } else {
                showOffline()
            }
        }

        // Foreground service that keeps the app alive in the background.
        // It does NOT control the embedded players' audio (see AudioService).
        AudioService.start(this)
        requestNotificationPermission()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    // Move to background instead of closing, so the music keeps playing.
                    moveTaskToBack(true)
                }
            }
        })

        UpdateChecker.checkForUpdate(this)
    }

    private fun isOnline(): Boolean {
        val connectivityManager =
            getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun showOffline() {
        loadingView.visibility = View.GONE
        webView.visibility = View.GONE
        offlineView.visibility = View.VISIBLE
    }

    private fun retryLoad() {
        if (!isOnline()) {
            Toast.makeText(this, "Aún sin conexión", Toast.LENGTH_SHORT).show()
            return
        }
        offlineView.visibility = View.GONE
        webView.visibility = View.VISIBLE
        loadingView.visibility = View.VISIBLE
        webView.loadUrl(PAGE_URL)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST
            )
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, MENU_SHARE, Menu.NONE, "Compartir")
        menu.add(Menu.NONE, MENU_SPOTIFY, Menu.NONE, "Abrir en Spotify")
        menu.add(Menu.NONE, MENU_YOUTUBE, Menu.NONE, "Abrir en YouTube")
        menu.add(Menu.NONE, MENU_BROWSER, Menu.NONE, "Abrir en el navegador")
        menu.add(Menu.NONE, MENU_ABOUT, Menu.NONE, "Acerca de")
        menu.add(Menu.NONE, MENU_REPORT, Menu.NONE, "Reportar problema")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            MENU_SHARE -> shareApp()
            MENU_SPOTIFY -> openExternal(SPOTIFY_PLAYLIST_URL)
            MENU_YOUTUBE -> openExternal(YOUTUBE_PLAYLIST_URL)
            MENU_BROWSER -> openExternal(PAGE_URL)
            MENU_ABOUT -> showAbout()
            MENU_REPORT -> reportProblem()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun shareApp() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "XtremoVibe Music")
            putExtra(Intent.EXTRA_TEXT, "XtremoVibe Music — escucha MegaHits y más: $PAGE_URL")
        }
        startActivity(Intent.createChooser(send, "Compartir XtremoVibe Music"))
    }

    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show()
        }
    }

    private fun reportProblem() {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$REPORT_EMAIL")
            putExtra(Intent.EXTRA_SUBJECT, "XtremoVibe Music — Reporte de problema")
            putExtra(
                Intent.EXTRA_TEXT,
                "Versión: 1.0 (4)\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\nDescribe el problema:\n"
            )
        }
        try {
            startActivity(Intent.createChooser(intent, "Reportar problema"))
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir el correo", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("XtremoVibe Music")
            .setMessage(
                "Creado por $CREATOR_CREDIT\n\n$NO_ADS_LINE.\n" +
                    "El contenido de Spotify y YouTube sigue las reglas de esos servicios.\n\n$PAGE_URL"
            )
            .setPositiveButton("Cerrar", null)
            .show()
    }

    override fun onDestroy() {
        if (isFinishing) {
            AudioService.stop(this)
        }
        super.onDestroy()
    }
}
