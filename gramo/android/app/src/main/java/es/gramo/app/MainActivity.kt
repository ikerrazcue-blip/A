package es.gramo.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.webkit.*
import android.widget.FrameLayout
import org.json.JSONObject

private const val ORIGEN = "https://gramo.app.local/"
private const val PEDIR_MICRO = 1
private const val PEDIR_MODELO = 2

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var tacto: Tacto
    private lateinit var voz: Voz
    private lateinit var ia: Ia

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tacto = Tacto(this)
        voz = Voz(this) { evento("voz", it) }
        ia = Ia(applicationContext) { t, d -> evento(t, d) }
        web = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0B0A"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            addJavascriptInterface(Puente(), "Gramo")
            webViewClient = Cliente()
        }
        // Márgenes de la barra de estado, la de gestos y el teclado.
        val marco = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0B0B0A")); addView(web) }
        marco.setOnApplyWindowInsetsListener { v, i ->
            if (Build.VERSION.SDK_INT >= 30) {
                val m = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
                v.setPadding(m.left, m.top, m.right, m.bottom)
                WindowInsets.CONSUMED
            } else @Suppress("DEPRECATION") {
                v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
                i.consumeSystemWindowInsets()
            }
        }
        setContentView(marco)
        web.loadUrl(ORIGEN + "index.html")
    }

    private fun evento(tipo: String, datos: JSONObject) = runOnUiThread {
        if (!isDestroyed) web.evaluateJavascript("window.gramoEvento&&gramoEvento(${JSONObject.quote(tipo)},$datos)", null)
    }

    /** Sirve la web desde la APK con una dirección fija, para que los datos guardados no se pierdan. */
    private inner class Cliente : WebViewClient() {
        override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
            if (r.url.host != "gramo.app.local") return null
            val ruta = r.url.path.orEmpty().trimStart('/')
            val tipo = when { ruta == "index.html" -> "text/html"; ruta == "fonts/onest.woff2" -> "font/woff2"; else -> null }
                ?: return WebResourceResponse("text/plain", "utf-8", 404, "No existe", emptyMap(), "".byteInputStream())
            return WebResourceResponse(tipo, if (tipo == "text/html") "utf-8" else null, assets.open(ruta))
        }
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
            if (r.url.host == "gramo.app.local") return false
            if (r.url.scheme == "https") runCatching { startActivity(Intent(Intent.ACTION_VIEW, r.url)) }
            return true
        }
    }

    inner class Puente {
        @JavascriptInterface fun vibrar(gesto: String, fuerza: Float) = tacto.vibrar(gesto, fuerza)
        @JavascriptInterface fun vozEmpezar() = runOnUiThread {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voz.empezar()
            else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), PEDIR_MICRO)
        }
        @JavascriptInterface fun vozParar() = runOnUiThread { voz.parar() }
        @JavascriptInterface fun iaEstado() = ia.avisarEstado()
        @JavascriptInterface fun iaDescargar() = ia.descargar()
        @JavascriptInterface fun iaCancelar() = ia.cancelar()
        @JavascriptInterface fun iaBorrar() = ia.borrar()
        @JavascriptInterface fun iaPreguntar(id: String, texto: String) = ia.preguntar(id, texto)
        @JavascriptInterface fun iaElegir() = runOnUiThread {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PEDIR_MODELO)
        }
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        if (c != PEDIR_MICRO) return
        if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) voz.empezar()
        else evento("voz", JSONObject().put("tipo", "error").put("texto", "Sin permiso del micrófono."))
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(c: Int, r: Int, d: Intent?) {
        val u: Uri = d?.data ?: return
        if (c == PEDIR_MODELO && r == RESULT_OK) ia.importar(u)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("!!(window.gramoAtras&&gramoAtras())") { if (it != "true") finish() }
    }

    override fun onStop() { ia.soltar(); super.onStop() }
    override fun onPause() { voz.parar(); super.onPause() }
    override fun onDestroy() { voz.cerrar(); ia.cerrar(); web.destroy(); super.onDestroy() }
}
