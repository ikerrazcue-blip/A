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

enum class Pantalla { HOY, PROGRESO, COACH, ANOTAR, MENU, AJUSTES, DATOS }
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
    /** Nombres que la IA ya resolvió, para no volver a preguntarle. */
    private val resueltos = HashMap<String, Pair<Alimento, String>>()
    val conIa get() = ia.estado == EstadoIa.LISTA

    init { tabla.propios = perfil.foods }

    fun comidaAhora() = LocalTime.now().hour.let { if (it < 12) 0 else if (it < 17) 1 else if (it < 20) 2 else 3 }
    /** Vibración y sonido de las piezas, si están activados. */
    fun tacto(gesto: String, f: Float = 1f) { if (perfil.fisico) sentir(gesto, f) }

    fun ir(p: Pantalla) { pantalla = p; if (p == Pantalla.COACH) ia.preparar(true); if (p == Pantalla.ANOTAR) { ia.preparar(); if (texto.isNotBlank() && items.isEmpty()) releer(0) } }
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
            val t = texto
            if (entender(t, comida, { leyendo = false; poner(it) }, { calculando = it }, ::cambiar) == null) { leyendo = false; poner(tabla.leerSimple(t, comida)); aviso = Aviso("La IA no ha podido responder. He leído la lista de forma sencilla.") }
            ia.preparar()
        }
    }

    /**
     * Frase → alimentos con valores. La IA separa cantidad, medida y alimento; la app busca el nombre en la tabla y hace la cuenta.
     * Si el nombre no está tal cual, la IA elige entre los parecidos; si no es ninguno, se calcula por ingredientes.
     */
    private suspend fun entender(t: String, comida: Int, leido: (List<Item>) -> Unit = {}, calcula: (String?) -> Unit = {}, cambia: (String, (Item) -> Item) -> Unit = { _, _ -> }): List<Item>? {
        val claro = sinCeros(t); val ls = sinRepetir(alinear(claro, interpretar(ia.leer(claro, comida) ?: return null, comida))).map { if (diceMomento(t)) it else it.copy(meal = comida) }
        if (ls.isEmpty()) return null
        fun nombre(l: Leido) = if (tabla.olvidado(l)) contar(l.dicho).resto else l.nombre
        val out = ls.map { l -> val n = nombre(l); val h = tabla.buscar(n)?.takeIf { it.exacto }; val r = resueltos[clave(n)]; val y = l.copy(nombre = n, medida = l.medida)
            l to if (h == null && r != null) tabla.aItem(y, r.first, r.second) else tabla.aItem(y, h?.f, "") }.toMutableList()
        leido(out.map { it.second })
        for ((i, x) in out.withIndex()) { val (l, it0) = x; if (it0.food != null) continue
            calcula(it0.id); val (f, av) = resolver(nombre(l), l.nombre) ?: continue
            val n = tabla.aItem(l.copy(nombre = it0.dicho), f, av).copy(id = it0.id); out[i] = l to n; cambia(it0.id) { y -> if (y.food != null) y else n.copy(meal = y.meal) } }
        calcula(null)
        return out.map { it.second }
    }
    /** [nombre] va con las palabras de la persona; [corto] es el resumen de la IA. */
    private suspend fun resolver(nombre: String, corto: String): Pair<Alimento, String>? { val k = clave(nombre); resueltos[k]?.let { return it }
        val h = tabla.buscar(corto)?.takeIf { it.exacto }?.f
        val op = withContext(Dispatchers.Default) { (tabla.candidatos(nombre) + listOfNotNull(h) + if (corto != nombre) tabla.candidatos(corto).take(3) else emptyList()).distinct() }
        val n = if (op.isEmpty()) 0 else ia.elegir(nombre, op.map { it.n }) ?: 0
        // si se queda con un ingrediente, vale el más parecido que sí sea lo mismo: otro zumo para un zumo
        (op.getOrNull(n - 1)?.let { e -> (listOf(e) + op).firstOrNull { tabla.valida(nombre, it) } } ?: h?.takeIf { tabla.valida(nombre, it) })?.let { f -> return (f to f.n).also { resueltos[k] = it } }
        val f = ia.dividir(nombre)?.let { r -> withContext(Dispatchers.Default) { tabla.desdeIngredientes(nombre, r) } } ?: return null
        return (f to "").also { resueltos[k] = it } }
    /** Conserva lo que ya se había corregido a mano cuando se vuelve a leer el texto. */
    private fun poner(n: List<Item>) { val m = items.filter { it.manual }.associateBy { clave(it.dicho) }; items = n.map { x -> m[clave(x.dicho)]?.copy(meal = x.meal) ?: x } }
    fun cambiar(id: String, f: (Item) -> Item) { items = items.map { if (it.id == id) f(it) else it } }
    fun quitar(id: String) { items = items.filter { it.id != id }; if (items.isEmpty()) vaciar() }
    fun vaciar() { trabajo?.cancel(); texto = ""; items = emptyList(); leyendo = false; calculando = null; almacen.cambiarBorrador("") }
    fun añadir(f: Alimento) { items = items + Item(f.n, f, f.u, comida, manual = true) }

    fun empiezaVoz() { antesDeDictar = (if (pantalla == Pantalla.COACH) coach.pregunta else texto).trimEnd().let { if (it.isEmpty()) "" else "$it, " }; ayudaVoz = null }
    fun oido(t: String, fin: Boolean) { if (pantalla == Pantalla.COACH) { coach.pregunta = antesDeDictar + t; return }; texto = antesDeDictar + t; almacen.cambiarBorrador(texto); if (fin) releer(150) }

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

    val coach = Coach(c, this, ia, alcance)
    suspend fun entender(t: String, comida: Int) = entender(t, comida, {})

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
    private fun elegir(m: Int, no: List<Item>?) = proponer(m, meta.k * listOf(.25, .35, .15, .25)[m], no)
    /** Un plato de la casa ajustado a [kcal], sin lo que la persona evita. */
    fun proponer(m: Int, kcal: Double, no: List<Item>? = null): List<Item>? {
        val fuera = perfil.avoid.split(',').map(::clave).filter { it.isNotEmpty() }
        val op = PLANTILLAS[m].map { tabla.leerSimple(it, m).filter { x -> x.food != null } }.filter { a -> a.none { x -> val k = clave((x.food!!.a + x.food.n).joinToString(" ")); fuera.any { it in k } } }
        val a = (op.filter { x -> x.map { it.dicho } != no?.map { it.dicho } }.ifEmpty { op }).randomOrNull() ?: return null
        val r = (kcal / a.sumOf { it.food!!.en(it.g).k }).coerceIn(.5, 1.8)
        return a.map { it.copy(g = maxOf(5.0, (it.g * r / 5).roundToInt() * 5.0)) }
    }

    /* ---------- productos de marca ---------- */
    suspend fun productos(q: String): List<Alimento>? = withContext(Dispatchers.IO) { try {
        val c = URL("https://world.openfoodfacts.org/cgi/search.pl?action=process&json=1&page_size=15&fields=product_name,brands,nutriments&search_terms=" + URLEncoder.encode(q, "UTF-8")).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000; c.setRequestProperty("User-Agent", "Gramo/1.2 (Android)")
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
