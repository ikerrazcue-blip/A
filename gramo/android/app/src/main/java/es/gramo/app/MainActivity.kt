package es.gramo.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.app.Application

class Vida(app: Application) : AndroidViewModel(app) {
    private val tacto = Tacto(app); private val sonido = Sonido(app)
    val gramo: Gramo = Gramo(app, Ia(app), viewModelScope, ::sentir)
    private fun sentir(g: String, f: Float) { tacto.vibrar(g, f); if (gramo.perfil.sonido) sonido.sonar(g, f) }
    override fun onCleared() { gramo.ia.cerrar(); sonido.cerrar() }
}

class MainActivity : ComponentActivity() {
    private val vida: Vida by viewModels()
    private val g get() = vida.gramo
    private lateinit var voz: Voz
    private val micro = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) voz.empezar() else g.ayudaVoz = "Sin permiso del micrófono. También puedes usar el micrófono del teclado." }
    private val archivo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(g::importarIa) }

    override fun onCreate(b: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(b)
        voz = Voz(this, { g.escuchando = it }, g::oido) { g.ayudaVoz = it }
        setContent { Raiz(g, Puertas(::dictar, { voz.parar() }, { archivo.launch(arrayOf("*/*")) })) }
    }
    private fun dictar() { if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voz.empezar() else micro.launch(Manifest.permission.RECORD_AUDIO) }
    override fun onStart() { super.onStart(); if (g.pantalla == Pantalla.ANOTAR || g.pantalla == Pantalla.COACH) g.ia.preparar(g.pantalla == Pantalla.COACH) }
    override fun onPause() { voz.parar(); super.onPause() }
    override fun onStop() { if (!isChangingConfigurations) g.ia.soltar(); super.onStop() }
    override fun onDestroy() { voz.cerrar(); super.onDestroy() }
}
