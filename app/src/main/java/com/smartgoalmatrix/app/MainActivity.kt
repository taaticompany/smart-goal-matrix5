package com.smartgoalmatrix.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var pendingBackup: String = ""
    private val createBackupRequest = 4101
    private val restoreBackupRequest = 4102

    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.addJavascriptInterface(BackupBridge(), "AndroidBackup")
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    inner class BackupBridge {
        @JavascriptInterface
        fun exportBackup(json: String) {
            runOnUiThread {
                pendingBackup = json
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "SMART_GOAL_MATRIX_backup.json")
                }
                startActivityForResult(intent, createBackupRequest)
            }
        }

        @JavascriptInterface
        fun requestRestore() {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivityForResult(intent, restoreBackupRequest)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        super.onActivityResult(requestCode, resultCode, resultData)
        if (resultCode != Activity.RESULT_OK || resultData?.data == null) {
            web.evaluateJavascript("backupFinished(false, 'عملیات لغو شد')", null)
            return
        }
        val uri: Uri = resultData.data!!
        try {
            when (requestCode) {
                createBackupRequest -> {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(pendingBackup.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Cannot open output stream")
                    pendingBackup = ""
                    web.evaluateJavascript("backupFinished(true)", null)
                }
                restoreBackupRequest -> {
                    val json = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("Cannot read backup")
                    web.evaluateJavascript("restoreBackup(${JSONObject.quote(json)})", null)
                }
            }
        } catch (e: Exception) {
            web.evaluateJavascript("backupFinished(false, 'خطا در خواندن یا نوشتن فایل')", null)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
