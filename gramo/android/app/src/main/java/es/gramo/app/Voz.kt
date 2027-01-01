package es.gramo.app

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.json.JSONObject

/** Dictado del sistema. Usa el reconocimiento dentro del móvil si existe; si no, el servicio normal. Todo en el hilo principal. */
class Voz(private val a: Activity, private val avisar: (JSONObject) -> Unit) : RecognitionListener {
    private var r: SpeechRecognizer? = null
    private var local = false

    fun empezar(permitirLocal: Boolean = true) {
        cerrar()
        local = permitirLocal && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(a)
        if (!local && !SpeechRecognizer.isRecognitionAvailable(a)) return error("Este móvil no tiene dictado.")
        r = (if (local && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(a) else SpeechRecognizer.createSpeechRecognizer(a)).also {
            it.setRecognitionListener(this)
            it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500))
        }
        estado(true)
    }

    fun parar() { r?.stopListening() }
    fun cerrar() { r?.destroy(); r = null }

    private fun estado(on: Boolean) = avisar(JSONObject().put("tipo", "estado").put("on", on))
    private fun error(t: String) = avisar(JSONObject().put("tipo", "error").put("texto", t))
    private fun texto(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    override fun onPartialResults(b: Bundle?) { texto(b).takeIf { it.isNotBlank() }?.let { avisar(JSONObject().put("tipo", "parcial").put("texto", it)) } }
    override fun onResults(b: Bundle?) { texto(b).takeIf { it.isNotBlank() }?.let { avisar(JSONObject().put("tipo", "final").put("texto", it)) }; estado(false); cerrar() }
    override fun onError(e: Int) {
        // 12 y 13: el reconocimiento local no tiene español descargado. Se prueba con el normal.
        if (local && (e == 12 || e == 13)) return empezar(false)
        cerrar()
        when (e) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> error("No he oído nada.")
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> error("El dictado necesita conexión en este móvil.")
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> error("Falta el permiso del micrófono.")
            else -> error("El dictado ha fallado.")
        }
    }
    override fun onReadyForSpeech(b: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(v: Float) {}
    override fun onBufferReceived(b: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(t: Int, b: Bundle?) {}
}
