package es.gramo.app

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

enum class Pantalla { HOY, PROGRESO, ANOTAR, MENU, AJUSTES, DATOS }
class Aviso(val texto: String, val deshacer: (() -> Unit)? = null)

/** Estado de toda la app. La interfaz solo lee de aquí y llama a estas funciones. */
class Gramo(c: Context, val ia: Cerebro, private val alcance: CoroutineScope, private val sentir: (String, Float) -> Unit) {
    val almacen = Almacen(c)
    val tabla = Tabla(JSONArray(c.assets.open("alimentos.json").bufferedReader().readText()).let { a -> (0 until a.length()).map { leerAlimento(a.getJSONObject(it)) } })
    val perfil get() = almacen.perfil
    val meta get() = objetivo(perfil)
    val dia get() = almacen.dia(fecha)

    var pantalla by mutableStateOf(if (almacen.perfil.listo) Pantalla.HOY else Pantalla.DATOS); private set
    var fecha by mutableStateOf(LocalDate.now())
    var aviso by mutableStateOf<Aviso?>(null)

    var texto by mutableStateOf(almacen.borrador); private set
    var comida by mutableStateOf(comidaAhora()); private set
    var items by mutableStateOf<List<Item>>(emptyList()); private set
    var leyendo by mutableStateOf(false); private set
    var calculando by mutableStateOf<String?>(null); private set
    var escuchando by mutableStateOf(false)
    var ayudaVoz by mutableStateOf<String?>(null)
    private var trabajo: Job? = null
    private var antesDeDictar = ""
    private val platos = HashMap<String, Alimento>()
    val conIa get() = ia.estado == EstadoIa.LISTA

    init { tabla.propios = perfil.foods }

    private fun comidaAhora() = LocalTime.now().hour.let { if (it < 12) 0 else if (it < 17) 1 else if (it < 20) 2 else 3 }
    /** Vibración y sonido de las piezas, si están activados. */
    fun tacto(gesto: String, f: Float = 1f) { if (perfil.fisico) sentir(gesto, f) }

    fun ir(p: Pantalla) { pantalla = p; if (p == Pantalla.ANOTAR) { ia.preparar(); if (texto.isNotBlank() && items.isEmpty()) releer(0) } }
    fun anotar(c: Int? = null) { comida = c ?: comidaAhora(); ir(Pantalla.ANOTAR) }
    /** Devuelve falso cuando ya no hay adónde volver y la app debe cerrarse. */
    fun atras(): Boolean { if (pantalla == Pantalla.HOY || !perfil.listo) return false; pantalla = if (pantalla == Pantalla.DATOS) Pantalla.AJUSTES else Pantalla.HOY; return true }

    /* ---------- leer lo escrito o dictado ---------- */
    fun escribir(t: String) { if (t == texto) return; texto = t; almacen.cambiarBorrador(t); releer(1100) }
    fun elegirComida(c: Int) { val antes = comida; comida = c; items = items.map { if (it.meal == antes) it.copy(meal = c) else it } }

    fun releer(espera: Long) {
        trabajo?.cancel(); calculando = null
        if (texto.isBlank()) { items = emptyList(); leyendo = false; return }
        if (!conIa) { leyendo = false; poner(tabla.leerSimple(texto, comida)); return }
        leyendo = true
        trabajo = alcance.launch {
            delay(espera)
            val t = texto; val r = ia.leer(t, comida)
            val leidos = r?.let { interpretar(it, comida) }.orEmpty()
            leyendo = false
            if (leidos.isEmpty()) { poner(tabla.leerSimple(t, comida)); if (r == null) aviso = Aviso("La IA no ha podido responder. He leído la lista de forma sencilla.") }
            else { poner(leidos.map { l -> platos[clave(l.nombre)]?.let { Item(l.nombre, it, l.g, l.meal) } ?: tabla.aItem(l) })
                for (x in items.filter { it.food == null }) { calculando = x.id
                    val f = ia.dividir(x.dicho)?.let { withContext(Dispatchers.Default) { tabla.desdeIngredientes(x.dicho, it) } }
                    if (f != null) { platos[clave(x.dicho)] = f; cambiar(x.id) { it.copy(food = f) } } }
                calculando = null }
            ia.preparar()
        }
    }
    /** Conserva lo que ya se había corregido a mano cuando se vuelve a leer el texto. */
    private fun poner(n: List<Item>) { val m = items.filter { it.manual }.associateBy { clave(it.dicho) }; items = n.map { x -> m[clave(x.dicho)]?.copy(meal = x.meal) ?: x } }
    fun cambiar(id: String, f: (Item) -> Item) { items = items.map { if (it.id == id) f(it) else it } }
    fun quitar(id: String) { items = items.filter { it.id != id }; if (items.isEmpty()) vaciar() }
    fun vaciar() { trabajo?.cancel(); texto = ""; items = emptyList(); leyendo = false; calculando = null; almacen.cambiarBorrador("") }
    fun añadir(f: Alimento) { items = items + Item(f.n, f, f.u, comida, manual = true) }

    fun empiezaVoz() { antesDeDictar = texto.trimEnd().let { if (it.isEmpty()) "" else "$it, " }; ayudaVoz = null }
    fun oido(t: String, fin: Boolean) { texto = antesDeDictar + t; almacen.cambiarBorrador(texto); if (fin) releer(150) }

    val listos get() = items.filter { it.food != null && it.g > 0 }
    val puedeGuardar get() = !leyendo && listos.isNotEmpty()
    fun guardar() {
        if (!puedeGuardar) return
        val ok = listos; val faltan = items - ok.toSet(); val f = fecha; val antes = almacen.dia(f).items; val t = texto; val i = items
        trabajo?.cancel(); calculando = null
        almacen.cambiarDia(f) { d -> d.copy(items = d.items + ok.map { Entrada(nuevoId(), it.food!!.n, it.g, it.meal, it.food.v, it.food.b, it.food.s) }) }
        items = faltan; texto = faltan.joinToString(", ") { it.dicho }; almacen.cambiarBorrador(texto)
        if (faltan.isEmpty()) ir(Pantalla.HOY)
        aviso = Aviso("Guardado: ${n0(ok.sumOf { it.food!!.en(it.g).k })} kcal") { almacen.cambiarDia(f) { it.copy(items = antes) }; texto = t; items = i; almacen.cambiarBorrador(t) }
    }

    /* ---------- diario ---------- */
    fun conDeshacer(msg: String, f: (Dia) -> Dia) { val d = fecha; val antes = dia; almacen.cambiarDia(d, f); aviso = Aviso(msg) { almacen.cambiarDia(d) { antes } } }
    fun cambiarDia(f: (Dia) -> Dia) = almacen.cambiarDia(fecha, f)
    fun cambiarPerfil(f: (Perfil) -> Perfil) { almacen.cambiarPerfil(f); tabla.propios = perfil.foods }
    fun poner(es: List<Entrada>, comida: Int, msg: String) = conDeshacer(msg) { d -> d.copy(items = d.items + es.map { it.copy(id = nuevoId(), meal = comida) }) }
    fun favorito(e: Entrada) = cambiarPerfil { p -> p.copy(favs = if (p.favs.any { it.n == e.n }) p.favs.filter { it.n != e.n } else p.favs + e) }
    fun recientes(): List<Entrada> { val v = LinkedHashMap<String, Entrada>(); val fav = perfil.favs.map { it.n }.toSet()
        for (i in 0L..30) for (e in almacen.dia(LocalDate.now().minusDays(i)).items.reversed()) if (e.n !in fav) v.putIfAbsent(e.n, e); return v.values.take(10) }
    fun terminarDatos(p: Perfil) { val nuevo = !perfil.listo; cambiarPerfil { p.copy(listo = true) }; pantalla = if (nuevo) Pantalla.HOY else Pantalla.AJUSTES }
    fun crear(f: Alimento, para: String?) { cambiarPerfil { it.copy(foods = it.foods.filter { x -> x.n != f.n } + f) }; if (para != null) cambiar(para) { it.copy(food = f) } }
    fun importarIa(u: Uri) = ia.importar(u)

    /* ---------- menú ---------- */
    var menu by mutableStateOf<List<List<Item>?>>(emptyList()); private set
    fun nuevoMenu(solo: Int? = null) { menu = COMIDAS.indices.map { m -> if (solo != null && solo != m) menu.getOrNull(m) else elegir(m, menu.getOrNull(m)) } }
    private fun elegir(m: Int, no: List<Item>?): List<Item>? {
        val fuera = perfil.avoid.split(',').map(::clave).filter { it.isNotEmpty() }
        val op = PLANTILLAS[m].map { tabla.leerSimple(it, m).filter { x -> x.food != null } }.filter { a -> a.none { x -> val k = clave((x.food!!.a + x.food.n).joinToString(" ")); fuera.any { it in k } } }
        val a = (op.filter { x -> x.map { it.dicho } != no?.map { it.dicho } }.ifEmpty { op }).randomOrNull() ?: return null
        val r = (meta.k * listOf(.25, .35, .15, .25)[m] / a.sumOf { it.food!!.en(it.g).k }).coerceIn(.5, 1.8)
        return a.map { it.copy(g = maxOf(5.0, (it.g * r / 5).roundToInt() * 5.0)) }
    }

    /* ---------- productos de marca ---------- */
    suspend fun productos(q: String): List<Alimento>? = withContext(Dispatchers.IO) { try {
        val c = URL("https://world.openfoodfacts.org/cgi/search.pl?action=process&json=1&page_size=15&fields=product_name,brands,nutriments&search_terms=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000; c.setRequestProperty("User-Agent", "Gramo/1.1 (Android)")
        val a = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("products")
        (0 until a.length()).mapNotNull { i -> val p = a.getJSONObject(i); val n = p.optJSONObject("nutriments") ?: return@mapNotNull null
            val k = n.optDouble("energy-kcal_100g"); val nombre = listOf(p.optString("product_name"), p.optString("brands")).filter { it.isNotBlank() && it != "null" }.joinToString(" · ")
            fun v(x: String) = n.optDouble(x, 0.0).let { if (it.isFinite()) it else 0.0 }
            if (!k.isFinite() || nombre.isEmpty()) null else Alimento(nombre, emptyList(), Nut(k, v("proteins_100g"), v("carbohydrates_100g"), v("fat_100g")), v("fiber_100g"), s = "Open Food Facts") }
    } catch (e: Exception) { null } }
}

private val PLANTILLAS = listOf(
    listOf("40 g avena, 200 ml leche, 1 platano", "2 tostadas, 1 aguacate, 2 huevos", "150 g yogur griego, 40 g granola, 80 g fresas", "60 g pan integral, 60 g queso cottage, 1 tomate, 1 kiwi", "1 tortilla francesa, 60 g pan, 1 naranja"),
    listOf("150 g pollo, 180 g arroz, 150 g brocoli, 1 cucharada aceite", "250 g lentejas, 100 g pimiento rojo, 1 huevo cocido, 1 cucharada aceite", "200 g pasta, 80 g atun, 100 g tomate, 1 cucharada aceite", "150 g ternera, 200 g patata, 150 g judias verdes, 1 cucharada aceite", "200 g garbanzos, 100 g espinacas, 1 huevo cocido, 1 cucharada aceite"),
    listOf("1 manzana, 30 g nueces", "125 g yogur, 1 platano", "60 g pan integral, 40 g fiambre de pavo", "1 pera, 30 g almendras", "40 g hummus, 150 g zanahoria, 30 g pan"),
    listOf("150 g salmon, 200 g patata, 100 g lechuga, 1 cucharadita aceite", "150 g merluza, 200 g calabacin, 60 g pan, 1 cucharada aceite", "120 g tofu, 150 g quinoa, 120 g pimiento rojo, 1 cucharada aceite", "2 huevos revueltos, 150 g champiñones, 60 g pan, 1 cucharadita aceite", "150 g pavo, 200 g boniato, 150 g coliflor, 1 cucharada aceite"))
