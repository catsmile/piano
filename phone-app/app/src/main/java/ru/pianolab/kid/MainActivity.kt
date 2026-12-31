package ru.pianolab.kid

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject

class MainActivity : Activity() {

    companion object {
        private const val REQ_PERMS = 42
        private const val REQ_ENABLE_BT = 43
    }

    private lateinit var webView: WebView
    private var ble: BleMidi? = null
    private var pageReady = false
    private val pendingJs = ArrayList<String>()
    private var connState = "disconnected"
    private var connName = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                window.setDecorFitsSystemWindows(false)
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.TRANSPARENT
                window.insetsController?.setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                )
            } catch (e: Exception) {}
        }

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#0b0d12"))
        webView = WebView(this)
        webView.setBackgroundColor(Color.parseColor("#0b0d12"))
        root.addView(webView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        setContentView(root)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = false
            textZoom = 100
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }
        webView.overScrollMode = View.OVER_SCROLL_NEVER
        webView.setOnLongClickListener { true }
        webView.isHapticFeedbackEnabled = false
        WebView.setWebContentsDebuggingEnabled(true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                pageReady = true
                flushJs()
                pushStatus()
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(Bridge(), "PianoBridge")

        ble = BleMidi(this, object : BleMidi.Listener {
            override fun onMidiMessage(bytes: ByteArray) {
                val arr = bytes.joinToString(",") { (it.toInt() and 0xFF).toString() }
                js("window.kid && window.kid.midi([$arr])")
            }

            override fun onState(state: String, name: String) {
                setConnState(state, name)
            }
        })

        webView.loadUrl("file:///android_asset/kid.html")
    }

    inner class Bridge {
        @JavascriptInterface
        fun isNative(): Boolean = true

        @JavascriptInterface
        fun getStatus(): String {
            return JSONObject().put("state", connState).put("name", connName).toString()
        }

        @JavascriptInterface
        fun startScan() {
            runOnUiThread { startScanInternal() }
        }

        @JavascriptInterface
        fun disconnect() {
            runOnUiThread {
                ble?.disconnect()
                setConnState("disconnected", "")
            }
        }
    }

    private fun setConnState(state: String, name: String) {
        connState = state
        connName = name
        pushStatus()
    }

    private fun pushStatus() {
        val safeState = connState.replace("'", "")
        val safeName = connName.replace("'", "").replace("\\", "")
        js("window.kid && window.kid.nativeStatus('$safeState','$safeName')")
    }

    private fun js(script: String) {
        runOnUiThread {
            if (!pageReady) {
                pendingJs.add(script)
            } else {
                webView.evaluateJavascript(script, null)
            }
        }
    }

    private fun flushJs() {
        val list = ArrayList(pendingJs)
        pendingJs.clear()
        for (s in list) webView.evaluateJavascript(s, null)
    }

    private fun hasPerm(p: String): Boolean {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    }

    private fun requiredPermissions(): List<String> {
        val need = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (!hasPerm(Manifest.permission.BLUETOOTH_SCAN)) need.add(Manifest.permission.BLUETOOTH_SCAN)
            if (!hasPerm(Manifest.permission.BLUETOOTH_CONNECT)) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        } else if (Build.VERSION.SDK_INT >= 23) {
            if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) need.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return need
    }

    @SuppressLint("MissingPermission")
    private fun startScanInternal() {
        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) {
            setConnState("unsupported", "")
            return
        }
        val need = requiredPermissions()
        if (need.isNotEmpty()) {
            requestPermissions(need.toTypedArray(), REQ_PERMS)
            return
        }
        if (!adapter.isEnabled) {
            setConnState("bt_off", "")
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ENABLE_BT)
            } catch (e: Exception) {}
            return
        }
        ble?.connect()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMS) {
            if (requiredPermissions().isEmpty()) {
                startScanInternal()
            } else {
                setConnState("permission_denied", "")
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ENABLE_BT) {
            if (resultCode == RESULT_OK) startScanInternal() else setConnState("bt_off", "")
        }
    }

    override fun onDestroy() {
        try { ble?.close() } catch (e: Exception) {}
        try { webView.destroy() } catch (e: Exception) {}
        super.onDestroy()
    }
}
