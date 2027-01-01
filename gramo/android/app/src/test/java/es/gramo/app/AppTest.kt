package es.gramo.app

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

class CerebroFalso(e: EstadoIa) : Cerebro {
    override var estado by mutableStateOf(e); override val pct = 42; override val error: String? = null; override val pocaMemoria = false
    override fun descargar() { estado = EstadoIa.BAJANDO }; override fun cancelar() {}; override fun borrar() {}; override fun importar(u: Uri) {}
    override fun preparar(coach: Boolean) {}; override fun soltar() {}; override fun cerrar() {}; override fun callar() {}
    var orden = "nada"; val datos = ArrayList<String>()
    override suspend fun leer(texto: String, comida: Int) = if ("cocacola" in texto) "media cocacola cero; cena; 0.5; lata; cocacola zero zero; 355" else "un café con leche en un vaso normal; desayuno; 1; vaso normal; café con leche; 250\ndos tostadas; desayuno; 2; rebanada; tostada; 40\naceite; desayuno; 1; cucharada; aceite de oliva; 10\npollo con arroz; cena; 1; plato; pollo con arroz; 300\nquokka; cena; 1; unidad; quokka; 50"
    override suspend fun dividir(plato: String) = if ("pollo" in plato) "180 g de arroz cocido\n120 g de pollo\n10 g de aceite de oliva" else "200 g de quokka"
    override suspend fun elegir(nombre: String, opciones: List<String>) = opciones.indexOf("Cola cero") + 1
    override suspend fun ordenar(texto: String) = orden
    override suspend fun conversar(datos: String, antes: List<Pair<String, String>>, texto: String, trozo: (String) -> Unit): String { this.datos += datos + "\n" + texto; trozo("Te"); return "Te encaja el **salmón** con patata." }
}

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], qualifiers = "w393dp-h852dp-420dpi", application = Application::class)
class AppTest {
    @get:Rule val r = createAndroidComposeRule<ComponentActivity>()
    private val gestos = ArrayList<String>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    @Before fun limpio() { app.filesDir.listFiles()?.forEach { it.delete() } }

    private fun abrir(e: EstadoIa = EstadoIa.LISTA, antes: (Gramo) -> Unit = {}): Gramo { val g = Gramo(app, if (e == EstadoIa.LISTA) cerebro else CerebroFalso(e), CoroutineScope(SupervisorJob() + Dispatchers.Main), { x, _ -> gestos += x }); antes(g); if (g.perfil.listo) g.ir(Pantalla.HOY); r.setContent { Raiz(g, Puertas({}, {}, {})) }; return g }
    private val cerebro = CerebroFalso(EstadoIa.LISTA)
    private fun foto(n: String) { val d = System.getProperty("fotos") ?: return; r.waitForIdle(); val ns = r.onAllNodes(isRoot()).fetchSemanticsNodes(); r.runOnIdle { val v = (ns.last().root as androidx.compose.ui.platform.ViewRootForTest).view.rootView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b)); File(d).mkdirs(); File(d, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) } } }
    private fun tirar(f: Float) { r.onNodeWithTag("palanca").performTouchInput { down(Offset(30 * density, centerY)); val x = (width - 60 * density) * f; repeat(40) { moveBy(Offset(x / 36, 0f)); advanceEventTime(16) }; up() }; r.waitForIdle() }

    @Test fun primerosDatos() { val g = abrir(EstadoIa.FALTA); foto("1-inicio"); r.onNodeWithText("Mujer").performClick(); r.onNodeWithText("Seguir").performClick(); r.waitForIdle()
        r.onNodeWithTag("rueda-Edad").performTouchInput { swipeLeft(centerX, centerX - 60 * density, 400) }; r.waitForIdle(); foto("2-edad"); assertTrue("la regla suena", gestos.count { it == "muesca" } >= 3)
        repeat(4) { r.onNodeWithText("Seguir").performClick(); r.waitForIdle() }; foto("3-meta"); r.onNodeWithText("Perder grasa").performClick(); r.onNodeWithText("Seguir").performClick(); r.waitForIdle(); foto("4-ia")
        r.onNodeWithText("Descargar IA (2,5 GB, con wifi)").performScrollTo().performClick(); tirar(1.1f); assertTrue(g.perfil.listo); assertEquals("f", g.perfil.sexo); assertTrue(g.perfil.edad > 30); assertEquals(-.15, g.perfil.meta, .001); assertEquals(Pantalla.HOY, g.pantalla); foto("5-hoy-vacio")
        g.almacen.esperar(); val otra = Almacen(app); assertTrue(otra.perfil.listo); assertEquals(g.perfil, otra.perfil) }

    @Test fun anotarConIa() { val g = abrir { it.cambiarPerfil { p -> p.copy(listo = true) } }; r.onNodeWithContentDescription("Anotar comida").performClick(); r.waitForIdle(); foto("6-anotar")
        r.onNodeWithTag("texto").performTextInput("un café con leche en un vaso normal, dos tostadas con aceite y de cena pollo con arroz y quokka"); r.waitUntil(8000) { org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); g.items.size == 5 && g.calculando == null && !g.leyendo }; foto("7-leido")
        assertEquals("Calculado por ingredientes", g.items[3].food?.s); assertNull(g.items[4].food); gestos.clear()
        r.onNodeWithTag("palanca").performClick(); r.waitForIdle(); tirar(.6f); assertEquals(0, g.dia.items.size); assertTrue(gestos.none { it == "tope" })
        r.onNodeWithText("Café con leche").performScrollTo().performClick(); r.waitForIdle(); foto("8-editar"); r.onNodeWithText("Hecho").performClick(); r.waitForIdle()
        tirar(1.1f); assertEquals(1, gestos.count { it == "tope" }); assertEquals(4, g.dia.items.size); assertEquals(listOf(0, 0, 0, 3), g.dia.items.map { it.meal }); assertEquals("quokka", g.texto)
        r.runOnIdle { g.aviso!!.deshacer!!() }; assertEquals(0, g.dia.items.size); assertEquals(5, g.items.size) }

    @Test fun pantallas() { val g = abrir { g -> g.cambiarPerfil { it.copy(listo = true, pmin = 68.0, pmax = 72.0, kgs = mapOf("2026-12-20" to 71.0), supl = listOf("Creatina")) }
            for (i in 0L..6) { g.almacen.cambiarDia(LocalDate.now().minusDays(i)) { _ -> Dia(listOf(Triple(0, 200, "café con leche"), Triple(0, 60, "tostada"), Triple(1, 350 + i.toInt() * 60, "paella"), Triple(1, 130, "naranja"), Triple(3, 300, "tortilla de patatas"), Triple(3, 200, "gazpacho")).map { (m, x, n) -> g.tabla.aItem(Leido(m, x.toDouble(), "g", n, 1.0)) }.map { Entrada(nuevoId(), it.food!!.n, it.g, it.meal, it.food!!.v, 0.0, it.food!!.s) }, agua = 750, pasos = 5200) } } }
        foto("9-hoy"); r.onNodeWithText("Progreso").performClick(); r.waitForIdle(); foto("10-progreso"); r.runOnIdle { g.ir(Pantalla.AJUSTES) }; r.waitForIdle(); foto("11-ajustes"); r.runOnIdle { g.nuevoMenu(); g.ir(Pantalla.MENU) }; r.waitForIdle(); foto("12-menu")
        val k = g.menu.sumOf { m -> m!!.sumOf { it.food!!.en(it.g).k } }; assertEquals(g.meta.k, k, g.meta.k * .12); r.runOnIdle { assertTrue(g.atras()); assertFalse(g.atras()) }
        val c = g.almacen.copia(); g.almacen.cambiarDia(g.fecha) { Dia() }; assertFalse(g.almacen.restaurar("hola")); assertFalse(g.almacen.restaurar("{}")); assertTrue(g.almacen.restaurar(c)); assertEquals(6, g.dia.items.size) }

    private fun pedir(g: Gramo, t: String, orden: String = "nada"): Mensaje { cerebro.orden = orden; r.onNodeWithTag("pregunta").performTextInput(t); r.onNodeWithContentDescription("Enviar").performClick(); val n = g.coach.mensajes.size
        r.waitUntil(8000) { org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); !g.coach.pensando && g.coach.mensajes.last().mio.not() && g.coach.mensajes.size >= n }; r.waitForIdle(); return g.coach.mensajes.last() }

    @Test fun coach() { val g = abrir { it.cambiarPerfil { p -> p.copy(listo = true, sexo = "m", edad = 30) } }; r.onNodeWithText("Coach").performClick(); r.waitForIdle(); foto("13-coach-vacio")
        val a = pedir(g, "¿qué ceno hoy?"); assertEquals("Te encaja el salmón con patata.", a.texto); assertTrue(cerebro.datos.last().let { "IDEAS para cena" in it && "Meta diaria" in it }); assertEquals(0, g.dia.items.size)
        pedir(g, "pon media cocacola cero en la cena", "anotar; cena; pizza, media cocacola cero"); assertEquals(listOf("Cola cero" to 165.0), g.dia.items.map { it.n to it.g }); assertEquals(3, g.dia.items[0].meal); foto("14-coach")
        r.onNodeWithText("Deshacer").performClick(); r.waitForIdle(); assertEquals(0, g.dia.items.size)
        pedir(g, "hoy peso 77,4 y he bebido dos vasos de agua", "peso; 77.4\nagua; dos vasos"); assertEquals(77.4, g.perfil.peso, .01); assertEquals(500, g.dia.agua)
        // lo que la IA se inventa no toca el diario
        for ((q, o) in listOf("tengo hambre por las noches" to "objetivo; kcal al día", "quiero adelgazar 10 kilos" to "meta; perder\nobjetivo; 1200", "qué tal voy" to "peso; 60\npasos; 9000\nabrir; ajustes")) assertEquals(q, 0, pedir(g, q, o).hechos.size)
        assertEquals(77.4, g.perfil.peso, .01); assertEquals(0, g.perfil.kcal); assertEquals(Pantalla.COACH, g.pantalla)
        pedir(g, "ponme el objetivo en 500 calorías", "objetivo; 500"); assertEquals(0, g.perfil.kcal)
        g.almacen.cambiarDia(g.fecha) { it.copy(items = interpretar("paella; comida; 350; g; paella; 1\npan; comida; 50; g; pan; 1", 1).map { l -> g.tabla.aItem(l) }.map { x -> Entrada(nuevoId(), x.food!!.n, x.g, 1, x.food!!.v, 0.0, "") }) }
        pedir(g, "quita el pan y cambia la paella a 300 gramos", "quitar; pan\ncambiar; paella; 300 gramos"); assertEquals(listOf(300.0), g.dia.items.map { it.g })
        pedir(g, "enséñame el progreso", "abrir; progreso"); assertEquals(Pantalla.PROGRESO, g.pantalla) }
}
