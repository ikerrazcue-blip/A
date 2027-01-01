package es.gramo.app

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Sonidos de las piezas, sintetizados una vez: un golpe de ruido filtrado más, en los gordos, un cuerpo grave que cae. */
class Sonido(c: Context) {
    private val sp = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids: Map<String, Int> = mapOf(
        "muesca" to onda(.030, 2500.0, .55), "muelle" to onda(.022, 1400.0, .30),
        "clic" to onda(.045, 2300.0, .50, 240.0, 120.0, .25), "tope" to onda(.16, 900.0, .70, 170.0, 52.0, .75),
    ).mapValues { (n, d) -> File(c.cacheDir, "$n.wav").let { it.writeBytes(d); sp.load(it.path, 1) } }

    fun sonar(gesto: String, f: Float) { ids[gesto]?.let { val v = f.coerceIn(.1f, 1f); sp.play(it, v, v, 1, 0, if (gesto == "muesca") .9f + .25f * f else 1f) } }
    fun cerrar() = sp.release()

    private fun onda(dur: Double, hz: Double, vol: Double, desde: Double = 0.0, hasta: Double = 0.0, grave: Double = 0.0): ByteArray {
        val fs = 44100; val n = (dur * fs).toInt(); val r = Random(7); val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(fs).putInt(fs * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(n * 2)
        // filtro paso banda de dos polos
        val w = 2 * PI * hz / fs; val a = sin(w) / (2 * 2.2); val a0 = 1 + a; var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0; var fase = 0.0
        for (i in 0 until n) { val t = i.toDouble() / n
            val x = r.nextDouble() * 2 - 1; val y = (a * x - a * x2 + 2 * kotlin.math.cos(w) * y1 - (1 - a) * y2) / a0; x2 = x1; x1 = x; y2 = y1; y1 = y
            var s = y * 3.2 * vol * exp(-t * 7)
            if (grave > 0) { fase += 2 * PI * desde * (hasta / desde).pow(t) / fs; s += sin(fase) * grave * exp(-t * 4.5) }
            b.putShort((s.coerceIn(-1.0, 1.0) * 32000 * minOf(1.0, (n - i) / 80.0)).toInt().toShort()) }
        return b.array()
    }
}
