package es.gramo.app

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager

/** Traduce los gestos de los controles (muesca, clic, tope, muelle) a lo mejor que sepa hacer cada motor. */
class Tacto(c: Context) {
    private val v: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) (c.getSystemService(VibratorManager::class.java)).defaultVibrator
        else @Suppress("DEPRECATION") (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private val primitivas = Build.VERSION.SDK_INT >= 31 && v.areAllPrimitivesSupported(
        Composition.PRIMITIVE_TICK, Composition.PRIMITIVE_CLICK, Composition.PRIMITIVE_THUD, Composition.PRIMITIVE_LOW_TICK)

    fun vibrar(gesto: String, fuerza: Float) {
        if (!v.hasVibrator()) return
        val f = fuerza.coerceIn(0.05f, 1f)
        val efecto = when {
            primitivas && Build.VERSION.SDK_INT >= 31 -> VibrationEffect.startComposition().apply {
                when (gesto) {
                    "muesca" -> addPrimitive(Composition.PRIMITIVE_TICK, f)
                    "muelle" -> addPrimitive(Composition.PRIMITIVE_LOW_TICK, f)
                    "clic" -> addPrimitive(Composition.PRIMITIVE_CLICK, f)
                    else -> { addPrimitive(Composition.PRIMITIVE_CLICK, 1f); addPrimitive(Composition.PRIMITIVE_THUD, 1f, 20) }
                }
            }.compose()
            Build.VERSION.SDK_INT >= 29 -> VibrationEffect.createPredefined(when (gesto) {
                "muesca", "muelle" -> VibrationEffect.EFFECT_TICK
                "clic" -> VibrationEffect.EFFECT_CLICK
                else -> VibrationEffect.EFFECT_HEAVY_CLICK
            })
            else -> VibrationEffect.createOneShot(when (gesto) { "muesca" -> 7L; "muelle" -> 5L; "clic" -> 14L; else -> 38L }, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        v.vibrate(efecto)
    }
}
