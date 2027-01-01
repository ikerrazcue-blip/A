package es.gramo.app

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

val COMIDAS = listOf("Desayuno", "Comida", "Merienda", "Cena")

data class Nut(val k: Double = 0.0, val p: Double = 0.0, val c: Double = 0.0, val f: Double = 0.0) {
    operator fun plus(o: Nut) = Nut(k + o.k, p + o.p, c + o.c, f + o.f)
    fun por(x: Double) = Nut(k * x, p * x, c * x, f * x)
}

/** Alimento de la tabla; valores por 100 g. [u] es lo que pesa una unidad o ración y [m] lo que pesa cada medida. */
data class Alimento(val n: String, val a: List<String>, val v: Nut, val b: Double = 0.0, val u: Double = 100.0,
                    val m: Map<String, Double> = emptyMap(), val g: String = "", val s: String = "Creado por ti") {
    fun en(g: Double) = v.por(g / 100)
}

data class Entrada(val id: String, val n: String, val g: Double, val meal: Int, val v: Nut, val b: Double, val s: String) {
    val nut get() = v.por(g / 100)
}

data class Dia(val items: List<Entrada> = emptyList(), val agua: Int = 0, val pasos: Int = 0, val ejer: Int = 0,
               val supl: List<String> = emptyList(), val nota: String = "") {
    val total get() = items.fold(Nut()) { t, e -> t + e.nut }
}

data class Conjunto(val n: String, val items: List<Entrada>)

data class Perfil(
    val listo: Boolean = false, val sexo: String = "m", val edad: Int = 30, val alto: Int = 170, val peso: Double = 70.0,
    val act: Double = 1.375, val meta: Double = 0.0, val kcal: Int = 0, val avoid: String = "",
    val foods: List<Alimento> = emptyList(), val favs: List<Entrada> = emptyList(), val sets: List<Conjunto> = emptyList(),
    val supl: List<String> = emptyList(), val fisico: Boolean = true, val sonido: Boolean = true,
    val agua: Double = 2.0, val pasos: Int = 8000, val pmin: Double = 0.0, val pmax: Double = 0.0, val kgs: Map<String, Double> = emptyMap(),
)

data class Objetivo(val k: Double, val p: Double, val c: Double, val f: Double) { val lo = (k * .917 / 50).roundToInt() * 50; val hi = (k * 1.083 / 50).roundToInt() * 50
    fun en(x: Double) = x >= lo && x <= hi }

/** Mifflin-St Jeor. Nunca por debajo del gasto en reposo, y sin déficit ni superávit antes de los 18. */
fun objetivo(p: Perfil): Objetivo {
    val b = 10 * p.peso + 6.25 * p.alto - 5 * p.edad + if (p.sexo == "m") 5 else -161
    val m = if (p.edad < 18) 0.0 else p.meta
    val k = if (p.kcal >= 800) p.kcal.toDouble() else max(b, b * p.act * (1 + m))
    val prot = min(p.peso * if (m < 0) 2.0 else 1.7, k * .35 / 4)
    val f = k * .3 / 9
    return Objetivo(k, prot, (k - prot * 4 - f * 9) / 4, f)
}

fun nuevoId(): String = UUID.randomUUID().toString().take(12)

/* ---------- JSON. Mismo formato que la copia de seguridad de la versión web ---------- */
private fun JSONObject.nut() = Nut(num("k"), num("p"), num("c"), num("f"))
private fun JSONObject.num(k: String, d: Double = 0.0) = optDouble(k, d).let { if (it.isFinite()) it else d }
private fun JSONObject.ent(k: String, d: Int = 0) = num(k, d.toDouble()).roundToInt()
private fun <T> JSONArray?.lista(f: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it)?.let(f) }
private fun JSONArray?.textos(): List<String> = if (this == null) emptyList() else (0 until length()).map { getString(it) }

fun leerAlimento(o: JSONObject) = Alimento(o.getString("n"), o.optJSONArray("a").textos(), o.nut(), o.num("b"), o.num("u", 100.0),
    o.optJSONObject("m")?.let { m -> m.keys().asSequence().associateWith { m.getDouble(it) } } ?: emptyMap(), o.optString("g"), o.optString("s"))
private fun leerEntrada(o: JSONObject) = Entrada(o.optString("id").ifEmpty { nuevoId() }, o.getString("n"), o.num("g"), o.ent("meal").coerceIn(0, 3), o.nut(), o.num("b"), o.optString("s"))
private fun JSONObject.con(v: Nut) = put("k", v.k).put("p", v.p).put("c", v.c).put("f", v.f)
private fun json(a: Alimento) = JSONObject().put("n", a.n).put("a", JSONArray(a.a)).con(a.v).put("b", a.b).put("u", a.u).put("m", JSONObject(a.m)).put("g", a.g).put("s", a.s)
private fun json(e: Entrada) = JSONObject().put("id", e.id).put("n", e.n).put("g", e.g).put("meal", e.meal).con(e.v).put("b", e.b).put("s", e.s)
private fun <T> List<T>.json(f: (T) -> Any) = JSONArray().also { a -> forEach { a.put(f(it)) } }

fun leerDia(o: JSONObject) = Dia(o.optJSONArray("items").lista(::leerEntrada), o.ent("agua"), o.ent("pasos"), o.ent("ejer"), o.optJSONArray("supl").textos(), o.optString("nota"))
fun json(d: Dia): JSONObject = JSONObject().put("items", d.items.json(::json)).put("agua", d.agua).put("pasos", d.pasos).put("ejer", d.ejer).put("supl", JSONArray(d.supl)).put("nota", d.nota)
fun leerPerfil(o: JSONObject): Perfil {
    val d = Perfil()
    return Perfil(o.optBoolean("listo", true), if (o.optString("sexo") == "f") "f" else "m", o.ent("edad", d.edad), o.ent("alto", d.alto), o.num("peso", d.peso), o.num("act", d.act), o.num("meta"),
        o.ent("kcal"), o.optString("avoid"), o.optJSONArray("foods").lista(::leerAlimento), o.optJSONArray("favs").lista(::leerEntrada),
        o.optJSONArray("sets").lista { Conjunto(it.getString("n"), it.optJSONArray("items").lista(::leerEntrada)) }, o.optJSONArray("supl").textos(),
        o.optBoolean("fisico", true), o.optBoolean("sonido", true), o.num("agua", d.agua), o.ent("pasos", d.pasos), o.num("pmin"), o.num("pmax"),
        o.optJSONObject("kgs")?.let { m -> m.keys().asSequence().associateWith { m.getDouble(it) } } ?: emptyMap())
}
fun json(p: Perfil): JSONObject = JSONObject().put("listo", p.listo).put("sexo", p.sexo).put("edad", p.edad).put("alto", p.alto).put("peso", p.peso).put("act", p.act).put("meta", p.meta)
    .put("kcal", p.kcal).put("avoid", p.avoid).put("foods", p.foods.json(::json)).put("favs", p.favs.json(::json))
    .put("sets", p.sets.json { JSONObject().put("n", it.n).put("items", it.items.json(::json)) }).put("supl", JSONArray(p.supl)).put("fisico", p.fisico).put("sonido", p.sonido)
    .put("agua", p.agua).put("pasos", p.pasos).put("pmin", p.pmin).put("pmax", p.pmax).put("kgs", JSONObject(p.kgs))

private val CLAVE_DIA = Regex("day-\\d{4}-\\d\\d-\\d\\d")

/** Diario en un solo archivo privado de la app. Se escribe entero y de forma atómica tras cada cambio. */
class Almacen(c: Context) {
    private val base = File(c.filesDir, "diario.json")
    private val archivo = AtomicFile(base)
    private val hilo = Executors.newSingleThreadExecutor()
    var perfil by mutableStateOf(Perfil()); private set
    var dias by mutableStateOf<Map<String, Dia>>(emptyMap()); private set
    var borrador = ""; private set

    init {
        if (base.exists()) try { cargar(JSONObject(archivo.readFully().decodeToString())) }
        catch (e: Exception) { base.copyTo(File(c.filesDir, "diario-dañado-${System.currentTimeMillis()}.json"), true) }
    }

    private fun cargar(o: JSONObject): Int {
        val docs = o.optJSONObject("docs") ?: o
        val nuevos = docs.keys().asSequence().filter(CLAVE_DIA::matches).associate { it.removePrefix("day-") to leerDia(docs.getJSONObject(it)) }
        val pf = docs.optJSONObject("profile")?.let(::leerPerfil)
        dias = dias + nuevos
        if (pf != null) perfil = pf
        if (o.has("borrador")) borrador = o.getString("borrador")
        return nuevos.size + if (pf != null) 1 else 0
    }

    private fun texto(p: Perfil, d: Map<String, Dia>, b: String?): String {
        val docs = JSONObject().put("profile", json(p)); d.forEach { (k, v) -> docs.put("day-$k", json(v)) }
        return JSONObject().put("docs", docs).apply { if (b != null) put("borrador", b) }.toString()
    }
    private fun guardar() { val p = perfil; val d = dias; val b = borrador
        hilo.execute { val s = archivo.startWrite(); try { s.write(texto(p, d, b).toByteArray()); archivo.finishWrite(s) } catch (e: Exception) { archivo.failWrite(s) } } }

    fun dia(d: LocalDate) = dias[d.toString()] ?: Dia()
    fun cambiarDia(d: LocalDate, f: (Dia) -> Dia) { dias = dias + (d.toString() to f(dia(d))); guardar() }
    fun cambiarPerfil(f: (Perfil) -> Perfil) { perfil = f(perfil); guardar() }
    fun cambiarBorrador(t: String) { if (t != borrador) { borrador = t; guardar() } }
    fun copia() = texto(perfil, dias, null)
    /** Devuelve falso, sin tocar nada, si el texto no es una copia de Gramo. */
    fun restaurar(t: String): Boolean { val p = perfil; val d = dias
        return try { (cargar(JSONObject(t.trim())) > 0).also { if (it) guardar() } } catch (e: Exception) { perfil = p; dias = d; false } }
    fun esperar() { hilo.submit {}.get() }
}
