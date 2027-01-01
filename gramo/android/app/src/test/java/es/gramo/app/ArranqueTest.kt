package es.gramo.app

import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Arranca la actividad de verdad, con su IA, su sonido y su vibración, en el Android más viejo y en el más nuevo que se admiten. */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [26, 35])
class ArranqueTest { @Test fun abre() { ActivityScenario.launch(MainActivity::class.java).use { s -> s.onActivity { assertEquals(false, it.isFinishing) }; s.recreate() } } }
