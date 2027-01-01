package es.gramo.app

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

fun tabla() = Tabla(JSONArray(File("src/main/assets/alimentos.json").readText()).let { a -> (0 until a.length()).map { leerAlimento(a.getJSONObject(it)) } })

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34], application = android.app.Application::class)
class LectorTest {
    private val t = tabla()
    private fun num(x: Double) = if (x == x.toLong().toDouble()) "${x.toLong()}" else "$x"

    @Test fun frasesSencillas() { val mal = FRASES.mapNotNull { (a, b) ->
        val conHora = "@" in b
        val r = t.leerSimple(a, 1).joinToString("|") { if (it.food == null) "?${it.dicho}" else "${it.food!!.n} ${num(it.g)}" + if (conHora) " @${it.meal}" else "" }
        if (r == b) null else "$a\n   sale  $r\n   debía $b" }
        assertTrue(mal.joinToString("\n"), mal.isEmpty()) }

    @Test fun vasoNormal() { val r = t.leerSimple("café con leche en un vaso normal", 0); assertEquals(1, r.size); assertEquals("Café con leche", r[0].food?.n); assertEquals(200.0, r[0].g, .1) }

    /** Respuestas reales del modelo Gemma 4 E2B. */
    @Test fun respuestasDeLaIa() {
        val r = interpretar("desayuno; 200; café con leche\npostre; 150; mandarina\n- cena; 330; Coca-Cola zero\nhola\ncomida; muchos; pan\ncena; 99999; pan", 1).map(t::aItem)
        assertEquals(listOf("Café con leche" to 0, "Mandarina" to 1, "Cola cero" to 3), r.map { it.food?.n to it.meal })
        assertEquals(290.0, t.aItem(Leido(1, 130.0, "Whopper")).g, .1)
        assertEquals("Jamón serrano", t.buscar("jamón serrano")?.f?.n); assertEquals("Salmón cocinado", t.buscar("salmón a la plancha")?.f?.n); assertEquals("Galleta maría", t.buscar("galletas maría")?.f?.n) }

    @Test fun noConfundeAlimentos() { for (n in listOf("leche de coco", "tarta de manzana", "pollo con arroz", "café con leche de avena", "quokka")) assertNull(n, t.buscar(n)?.f?.n)
        assertEquals(false, t.buscar("pizza hawaiana")?.exacto) }

    @Test fun platoPorIngredientes() { val f = t.desdeIngredientes("pollo con arroz", "180 g de arroz cocido\n120 g de pollo\n10 g de aceite de oliva")!!
        val k = t.buscar("arroz cocido")!!.f.en(180.0).k + t.buscar("pollo")!!.f.en(120.0).k + t.buscar("aceite de oliva")!!.f.en(10.0).k
        assertEquals(k / 310 * 100, f.v.k, .5); assertNull(t.desdeIngredientes("x", "200 g de quokka\n50 g de pan")) }

    @Test fun formula() { val p = Perfil(sexo = "m", edad = 30, alto = 180, peso = 80.0, act = 1.2); assertEquals(1780 * 1.2, objetivo(p).k, .1); assertEquals(objetivo(p.copy(edad = 16)).k, objetivo(p.copy(edad = 16, meta = -.15)).k, .1)
        assertTrue(objetivo(p.copy(meta = -.15)).k >= 1780) }

    private companion object { val FRASES = listOf(
        "2 huevos y 80 g de avena" to "Huevo 100|Copos de avena 80",
        "dos huevos cincuenta gramos de avena y un plátano" to "Huevo 100|Copos de avena 50|Plátano 118",
        "pollo 150 gramos arroz 80 gramos" to "Pechuga de pollo a la plancha 150|Arroz blanco cocido 80",
        "pollo 150 gramos de arroz" to "Pechuga de pollo a la plancha 150|Arroz blanco cocido 150",
        "café con leche y 2 tostadas con una cucharada de aceite" to "Café con leche 200|Tostada de pan 60|Aceite de oliva 13.5",
        "ciento veinte gramos de salmón" to "Salmón cocinado 120",
        "treinta y cinco gramos de nueces" to "Nueces 35",
        "0,5 l de leche desnatada" to "Leche desnatada 500",
        "media docena de huevos" to "Huevo 300",
        "un par de huevos" to "Huevo 100",
        "medio aguacate" to "Aguacate 75",
        "arroz con leche" to "Arroz con leche 150",
        "80 g de arroz integral en crudo" to "Arroz integral crudo 80",
        "una lata de atún" to "Atún en aceite escurrido 52",
        "2 rebanadas de pan integral" to "Pan integral 64",
        "avena (40 g)" to "Copos de avena 40",
        "un puñado de almendras" to "Almendras 30",
        "1/2 manzana" to "Manzana 90",
        "desayuno: 1 kiwi\ncena: salmón 150 g con ensalada" to "Kiwi 70 @0|Salmón cocinado 150 @3|Ensalada mixta 250 @3",
        "platno" to "Plátano 118",
        "3 quokka" to "?quokka",
        "una hamburguesa con queso y una coca cola zero" to "Hamburguesa con queso 119|Cola cero 330",
        "he comido un plato de lentejas con chorizo" to "Lentejas guisadas con chorizo 300",
        "un vaso de leche" to "Leche semidesnatada 200",
        "200 g de patatas fritas" to "Patatas fritas 200",
        "uno y medio plátanos" to "Plátano 177",
        "" to ""
    ) }
}
