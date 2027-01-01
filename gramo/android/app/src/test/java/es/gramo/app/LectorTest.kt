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

    /** Respuestas reales del modelo Gemma 4 E2B: el peso que propone no manda si la tabla lo tiene. */
    @Test fun respuestasDeLaIa() {
        val r = interpretar("media cocacola cero; cena; 0.5; lata; cocacola cero; 355\ncinco coca colas zero; comida; 5; unidad; coca cola zero; 150\nplátano pequeño; cena; 1; unidad pequeña; plátano; 120\n- 40 gramos de cereales; desayuno; 40; g; cereales; 1\nhola\ncena; muchos; pan", 1).map { t.aItem(it) }
        assertEquals(listOf("Cola cero" to 3, "Cola cero" to 1, "Plátano" to 3), r.take(3).map { it.food?.n to it.meal }); assertEquals(4, r.size)
        assertEquals(165.0, r[0].g, .1); assertEquals("½ × lata", r[0].cuenta); assertEquals(1650.0, r[1].g, .1); assertEquals(82.6, r[2].g, .1); assertEquals(40.0, r[3].g, .1)
        assertEquals("Jamón serrano", t.buscar("jamón serrano")?.f?.n); assertEquals("Salmón cocinado", t.buscar("salmón a la plancha")?.f?.n); assertEquals("Galleta maría", t.buscar("galletas maría")?.f?.n) }

    /** La cantidad la lee la app del trozo de frase, valga para el alimento que valga. */
    @Test fun cantidades() { fun c(s: String) = contar(s).let { it.cant?.let { n -> num(n) + (it.medida?.let { m -> " $m" } ?: "") } }
        val casos = mapOf("media cocacola cero" to "0.5", "5 coca colas" to "5", "cinco cervezas" to "5", "botella y media de agua" to "1.5 botella", "dos garrafas y media de sidra" to "2.5", "dos cafés y media tostada" to "2", "un cuarto de sandía" to "0.25", "un cuarto de kilo de fresas" to "0.25 kilo", "tres cuartos de pizza" to "0.75",
            "media docena de dátiles" to "6", "una docena de ostras" to "12", "un par de huevos" to "2", "la mitad de un flan" to "0.5", "uno y medio" to "1.5", "dos platos hondos de lentejas" to "2 plato", "tercio de cerveza" to "1 tercio", "1,5 litros de agua" to "1.5 litros", "1/2 aguacate" to "0.5",
            "treinta y dos uvas" to "32", "ciento veinte gramos de pollo" to "120 gramos", "medio vaso de vino" to "0.5 vaso", "vaso y medio de leche" to "1.5 vaso", "una tortilla de dos huevos" to "1", "café con leche" to null, "lentejas" to null, "150g de arroz" to "150 g", "otras dos copas de vino" to "2 copa")
        assertEquals("", casos.filter { (a, b) -> c(a) != b }.map { (a, b) -> "$a: sale ${c(a)}, debía $b" }.joinToString("\n"))
        for ((a, b) in mapOf("5 coca colas 0" to "coca colas 0", "un plato hondo de lentejas" to "lentejas", "dos garrafas y media de sidra" to "sidra", "cuatro huevos" to "huevos")) assertEquals(b, contar(a).resto)
        val o = { a: String, b: String -> t.olvidado(Leido(1, 1.0, "unidad", b, 1.0, a)) }; assertTrue(o("5 coca colas 0", "coca cola")); assertTrue(o("un monster", "refresco")); assertFalse(o("dos tostadas grandes", "tostada")); assertFalse(o("una caña", "cerveza"))
        for ((a, b) in listOf(Leido(1, .25, "unidad", "sandía", 300.0, "un cuarto de sandía") to 1000.0, Leido(1, .5, "ración", "tortilla de patatas", 1.0, "media tortilla de patatas") to 300.0, Leido(1, .5, "ración", "tortilla de patatas", 1.0, "media ración de tortilla de patatas") to 65.0, Leido(1, 1.0, "unidad", "tortilla de patatas", 1.0, "una tortilla de patatas") to 130.0)) assertEquals(a.dicho, b, t.aItem(a).g, .1)
        assertEquals("5 coca colas zero, 0.5 l de agua y cerveza sin alcohol", sinCeros("5 coca colas 0, 0.5 l de agua y cerveza 0,0")); assertEquals("yogur 0% y 10 uvas", sinCeros("yogur 0% y 10 uvas"))
        fun real(t: String, r: String) = alinear(t, interpretar(r, 1)).map { contar(it.dicho).resto to it.nombre }
        assertEquals(listOf("aquarius de naranja" to "naranja", "cerveza sin alcohol" to "cerveza sin alcohol"), real("3 aquarius de naranja y una cerveza sin alcohol", "tres naranjas; comida; 3; unidad; naranja; 70\nuna cerveza sin alcohol; comida; 1; caña; cerveza sin alcohol; 200"))
        assertEquals(listOf("tortilla de patatas" to "tortilla de patatas", "" to "cerveza"), real("media tortilla de patatas y un tercio", "media tortilla de patatas; comida; 0.5; unidad; tortilla de patatas; 250\nun tercio; comida; 0.33; unidad; patata; 15"))
        val ens = sinRepetir(interpretar("ensalada con tomate, atún y dos huevos; comida; 1; plato; ensalada; 250\ntomate; comida; 1; porción; tomate; 80\natún; comida; 1; porción; atún; 120\nhuevos; comida; 2; unidad; huevo; 50", 1)); assertEquals(listOf("tomate", "atún", "huevo"), ens.map { it.nombre })
        val tos = sinRepetir(interpretar("dos tostadas con mantequilla; desayuno; 2; rebanada; tostada; 30\nmantequilla; desayuno; 1; cucharada; mantequilla; 10", 1)); assertEquals(listOf(60.0, 14.0), tos.map { t.aItem(it).g }); assertFalse(t.olvidado(tos[0]))
        val ham = sinRepetir(interpretar("una hamburguesa con patatas y kétchup; comida; 1; unidad; hamburguesa; 250\npatatas; comida; 1; ración; patatas; 150\nkétchup; comida; 1; sobre; kétchup; 10", 1)); assertEquals(3, ham.size)
        assertEquals(60.0, t.gramos(Leido(1, 6.0, "unidad", "boquerón frito", 10.0, "seis boquerones fritos"), t.buscar("calamares fritos")!!.f).first, .1)
        fun menu(t: String, r: String) = sinRepetir(alinear(t, interpretar(r, 1))).map { it.nombre }
        assertEquals(listOf("burger whopper", "patata"), menu("un menú del burger, whopper con patatas", "burger whopper; comida; 1; unidad; burger whopper; 350\npatatas; comida; 1; unidad; patata; 150"))
        assertEquals(listOf("whopper", "patata"), menu("un menú del burger, whopper con patatas", "un menú del burger; comida; 1; plato; burger; 350\nwhopper; comida; 1; unidad; whopper; 300\npatatas; comida; 1; unidad; patata; 150"))
        // sin ficha en la tabla, el peso de una medida lo pone la IA y la cuenta la hace la app
        assertEquals(750.0, t.gramos(Leido(1, 3.0, "unidad", "quokka", 250.0, "tres quokkas"), null).first, .1)
        assertEquals(2.5 * 275, t.gramos(Leido(1, 2.0, "garrafa", "sidra rara", 275.0, "dos garrafas y media de sidra rara"), null).first, .1) }

    @Test fun parecidos() { assertTrue("Cola cero" in t.candidatos("la coca-cola zero zero").map { it.n }); for ((a, b) in listOf("flan de huevo" to "huevo", "bocadillo de lomo con queso" to "hamburguesa", "salmón con patata y lechuga" to "salmón", "tostada con mermelada" to "tostada")) assertFalse(a, t.valida(a, t.buscar(b)!!.f)); assertTrue(t.valida("filete de salmón", t.buscar("salmón")!!.f)); assertTrue(t.valida("yogur de fresa", t.buscar("yogur natural")!!.f)) }

    @Test fun noConfundeAlimentos() { for (n in listOf("leche de coco", "tarta de manzana", "pollo con arroz", "café con leche de avena", "quokka")) assertNull(n, t.buscar(n)?.f?.n)
        assertEquals(false, t.buscar("pizza hawaiana")?.exacto) }

    @Test fun platoPorIngredientes() { val f = t.desdeIngredientes("pollo con arroz", "180 g de arroz cocido\n120 g de pollo\n10 g de aceite de oliva")!!
        val k = t.buscar("arroz cocido")!!.f.en(180.0).k + t.buscar("pollo")!!.f.en(120.0).k + t.buscar("aceite de oliva")!!.f.en(10.0).k
        assertEquals(k / 310 * 100, f.v.k, .5); assertEquals(150.0, t.gramos(Leido(1, .5, "unidad", "pollo con arroz", 300.0), f).first, .1); assertNull(t.desdeIngredientes("x", "200 g de quokka\n50 g de pan")) }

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
