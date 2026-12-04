package com.hisabati.app

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import android.util.Base64

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var web: WebView
    private var chooser: ValueCallback<Array<Uri>>? = null
    private val chooserRequest = 4107

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this)
        web = WebView(this)
        root.addView(web, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.databaseEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = true
        web.addJavascriptInterface(Bridge(this), "Android")
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                if (url.startsWith("file:") || url.startsWith("about:")) return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); true } catch (_: Exception) { true }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null)
                chooser = callback
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "application/json" }
                startActivityForResult(intent, chooserRequest)
                return true
            }
        }
        web.loadUrl("file:///android_asset/index.html")
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == chooserRequest) {
            chooser?.onReceiveValue(if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null)
            chooser = null
        }
    }

    override fun onBackPressed() { if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed() }

    class Bridge(private val activity: MainActivity) {
        @JavascriptInterface fun openUrl(url: String) {
            activity.runOnUiThread { try { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { Toast.makeText(activity, "تعذر فتح الرابط", Toast.LENGTH_SHORT).show() } }
        }
        @JavascriptInterface fun saveBackup(fileName: String, encoded: String) {
            try {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                val safe = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, safe); put(MediaStore.Downloads.MIME_TYPE, "application/json"); put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS) }
                    val uri = activity.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException()
                    activity.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IllegalStateException()
                } else {
                    val folder = activity.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: throw IllegalStateException()
                    if (!folder.exists()) folder.mkdirs()
                    FileOutputStream(File(folder, safe)).use { it.write(bytes) }
                }
                activity.runOnUiThread { Toast.makeText(activity, "تم حفظ النسخة الاحتياطية في التنزيلات", Toast.LENGTH_LONG).show() }
            } catch (_: Exception) { activity.runOnUiThread { Toast.makeText(activity, "تعذر حفظ النسخة الاحتياطية", Toast.LENGTH_LONG).show() } }
        }
        @JavascriptInterface fun printHTML(html: String) {
            activity.runOnUiThread {
                val printView = WebView(activity)
                activity.root.addView(printView, FrameLayout.LayoutParams(1, 1))
                printView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        try {
                            val manager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
                            manager.print("حساباتي", printView.createPrintDocumentAdapter("حساباتي"), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setResolution(PrintAttributes.Resolution("hisabati", "Default", 300, 300)).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
                        } catch (_: Exception) { Toast.makeText(activity, "تعذرت الطباعة", Toast.LENGTH_SHORT).show() }
                    }
                }
                printView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        }
    }
}