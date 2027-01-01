package es.gramo.app

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Una línea de lo que se va a guardar. Si [food] es null, aún no tiene valores y no suma. */
data class Item(val dicho: String, val food: Alimento?, val g: Double, val meal: Int, val aviso: String = "", val manual: Boolean = false, val cuenta: String = "", val id: String = nuevoId())
/** Lo que entiende la IA de un alimento: [cant] medidas de [medida], que pesan [peso] cada una. [dicho] es el trozo de frase del que sale. */
data class Leido(val meal: Int, val cant: Double, val medida: String, val nombre: String, val peso: Double, val dicho: String = "")

fun plano(s: String) = Normalizer.normalize(s.lowercase().replace('ñ', '\u0001'), Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").replace('\u0001', 'ñ')
private fun raiz(p: String): String { var w = p; if (w.length > 3) { w = w.removeSuffix("s"); if (w.length > 3) w = w.removeSuffix("e") }; return if (w.endsWith("z")) w.dropLast(1) + "c" else w }
private fun palabras(s: String) = plano(s).split(Regex("[^a-zñ0-9]+")).filter { it.isNotEmpty() }.map { if (it == "0") "cero" else it }
fun clave(s: String) = palabras(s).joinToString(" ", transform = ::raiz)

private val NUM = mapOf("un" to 1.0, "una" to 1.0, "uno" to 1.0, "medio" to .5, "media" to .5, "dos" to 2.0, "tres" to 3.0, "cuatro" to 4.0, "cinco" to 5.0, "seis" to 6.0, "siete" to 7.0, "ocho" to 8.0, "nueve" to 9.0, "diez" to 10.0, "once" to 11.0, "doce" to 12.0, "trece" to 13.0, "catorce" to 14.0, "quince" to 15.0, "veinte" to 20.0, "veinticinco" to 25.0, "treinta" to 30.0, "cuarenta" to 40.0, "cincuenta" to 50.0, "sesenta" to 60.0, "setenta" to 70.0, "ochenta" to 80.0, "noventa" to 90.0, "cien" to 100.0, "ciento" to 100.0, "doscientos" to 200.0, "trescientos" to 300.0, "cuatrocientos" to 400.0, "quinientos" to 500.0, "doscientas" to 200.0, "trescientas" to 300.0, "par" to 2.0, "docena" to 12.0)
private val MASA = mapOf("g" to 1.0, "gr" to 1.0, "grs" to 1.0, "gramo" to 1.0, "gramos" to 1.0, "kg" to 1000.0, "kilo" to 1000.0, "kilos" to 1000.0, "ml" to 1.0, "mililitros" to 1.0, "cl" to 10.0, "l" to 1000.0, "litro" to 1000.0, "litros" to 1000.0)
private val MEDIDA = mapOf("cucharada" to 15, "cucharadita" to 5, "taza" to 200, "vaso" to 200, "puñado" to 30, "plato" to 250, "bol" to 200, "cuenco" to 200, "racion" to 0, "rebanada" to 30, "loncha" to 20, "rodaja" to 15, "lata" to 80, "copa" to 150, "bote" to 240, "trozo" to 60, "filete" to 130, "lomo" to 130, "onza" to 10, "tableta" to 100, "cacito" to 30, "scoop" to 30, "bolsa" to 40, "chorro" to 8, "porcion" to 0, "pincho" to 0, "unidad" to 0, "pieza" to 0, "tira" to 10, "hoja" to 8, "bola" to 60, "sobre" to 8, "cuña" to 30, "racimo" to 150, "tapa" to 100, "botellin" to 200, "tercio" to 330, "chupito" to 40, "barra" to 250, "caña" to 200, "tazon" to 300, "jarra" to 500, "botella" to 500, "brick" to 200, "dedo" to 40, "sorbo" to 20, "bocado" to 15, "pizca" to 1)
private val MRAIZ = MEDIDA.keys.associateBy { raiz(plano(it)) }
private val TITULO = mapOf("desayuno" to 0, "desayune" to 0, "almuerzo" to 1, "comida" to 1, "merienda" to 2, "merende" to 2, "cena" to 3, "cene" to 3)
private val SOBRA = "de del la el los las lo al a he hoy me yo comido tomado desayunado cenado merendado comi tome bebi para por en unos unas algo poco pues luego despues tambien eh bueno que ha sido era fue creo como unas grande pequeño pequeña mediano mediana plancha horno vapor cocinado cocinada hervido hervida cocido cocida asado asada fresco fresca natural light mi normal tipo casero casera".split(" ").toSet()
private val UNION = setOf("y", "con", "mas", "e", "|")
private val ENLACE = setOf("de", "del", "con", "al", "a", "en", "y", "sin")
private val TROZO = Regex("\\d+/\\d+|[\\d_]+|[a-zñ]+|\\|")

/** Envases que pesan muy distinto según lo que llevan: si la tabla no dice cuánto, lo estima la IA. */
private val VARIA = setOf("lata", "bote", "bolsa", "sobre")
private val TAMANO = setOf("grande", "grandes", "pequeño", "pequeña", "pequeños", "pequeñas", "mediano", "mediana", "medianos", "medianas", "hondo", "honda", "hondos", "normal", "normales", "llano", "lleno", "llena", "buen", "buena")

const val POR_PARTES = "Calculado por ingredientes"
private val HORA = Regex("\\b(desayun|almuerz|almorz|comida|comer\\b|mediodia|meriend|merend|cen[aeo]|manana|mañana|tarde|noche|anoche|luego|despues)")
/** Un 0 suelto nunca es una cantidad: «cola 0» es zero y «cerveza 0,0» es sin alcohol. */
fun sinCeros(t: String) = t.replace(Regex("(?<![\\d.,])0[.,]0(?!\\d|[.,]\\d|\\s*%)"), "sin alcohol").replace(Regex("(?<![\\d.,])0(?!\\d|[.,]\\d|\\s*%)"), "zero")
/** Solo se cambia de comida si la persona ha dicho algo del momento. */
fun diceMomento(t: String) = HORA.containsMatchIn(plano(t))

class Tabla(val base: List<Alimento>) {
    var propios: List<Alimento> = emptyList(); set(v) { field = v; indexar() }
    private var indice = HashMap<String, Alimento>()
    private var largo = 1
    val todos get() = propios + base
    init { indexar() }
    private fun indexar() { indice = HashMap(); largo = 1
        for (f in base + propios) for (a in f.a + f.n) { val k = clave(a); if (k.isEmpty()) continue; indice[k] = f; largo = maxOf(largo, k.count { it == ' ' } + 1) } }

    data class Hallado(val f: Alimento, val exacto: Boolean)

    /** Busca un nombre ya entendido. La primera palabra manda: «leche de coco» nunca se convierte en leche. */
    fun buscar(nombre: String): Hallado? {
        val limpio = plano(nombre).replace(Regex("\\bsin (azucar|sal|gluten|lactosa|piel|hueso)\\b"), " ").trim()
        val w = palabras(limpio); if (w.isEmpty()) return null
        val r = w.map(::raiz)
        indice[r.joinToString(" ")]?.let { return Hallado(it, true) }
        val utiles = w.indices.filter { w[it] !in SOBRA }
        if (utiles.isNotEmpty()) indice[utiles.joinToString(" ") { r[it] }]?.let { return Hallado(it, true) }
        for (n in min(largo, w.size) downTo 1) {
            val f = indice[r.take(n).joinToString(" ")] ?: continue
            val resto = w.drop(n)
            if (resto.all { it in SOBRA }) return Hallado(f, true)
            return if (resto.first() in ENLACE && resto.any { it !in SOBRA && it !in TAMANO && it !in ENLACE }) null else Hallado(f, false)
        }
        if (w.size == 1 && r[0].length >= 5) parecido(r[0])?.let { return Hallado(it, false) }
        return null
    }

    private fun cerca(a: String, b: String): Boolean { if (abs(a.length - b.length) > 1 || a[0] != b[0]) return false
        var i = 0; while (i < a.length && i < b.length && a[i] == b[i]) i++
        return a.drop(i + 1) == b.drop(i + 1) || a.drop(i) == b.drop(i + 1) || a.drop(i + 1) == b.drop(i) }
    private fun parecido(w: String) = indice.entries.firstOrNull { ' ' !in it.key && it.key.length > 4 && cerca(w, it.key) }?.value

    fun filtrar(q: String): List<Alimento> { val k = clave(q); return todos.filter { clave((it.a + it.n).joinToString(" ")).contains(k) }.sortedBy { f -> if (f.a.any { clave(it) == k }) 0 else 1 } }

    /* ---------- lectura sencilla, para cuando la IA no está descargada ---------- */
    private class Med(val g: Double?, val m: String?)
    fun leerSimple(texto: String, comida: Int): List<Item> {
        val t = TROZO.findAll(plano(texto).replace(Regex("\\b(la )?mitad de (un |una |el |la )?"), "medio ").replace(Regex("(\\d)[.,](\\d)"), "$1_$2").replace("½", " 1/2 ").replace(Regex("(\\d)([a-zñ])"), "$1 $2").replace(Regex("[\\n,;.:+()]+"), " | ")).map { it.value }.toList()
        val s = t.map(::raiz)
        val out = ArrayList<Item>(); val buf = ArrayList<String>()
        var meal = comida; var q: Double? = null; var u: Med? = null; var i = 0
        var ult = -1; var ultQ: Double? = null; var ultU: Med? = null
        fun cifra(j: Int) = t.getOrNull(j)?.firstOrNull()?.isDigit() == true
        fun num(j: Int): Double? { val x = t.getOrNull(j) ?: return null
            if ('/' in x) { val (a, b) = x.split("/"); return if (b.toDouble() != 0.0) a.toDouble() / b.toDouble() else null }
            return if (x[0].isDigit() || x[0] == '_') x.replace('_', '.').toDoubleOrNull()?.takeIf { it > 0 } else NUM[x] }
        fun numero(j0: Int): Pair<Double, Int>? { var j = j0; var n = num(j) ?: return null; j++
            while (true) {
                if (t.getOrNull(j) == "y") { val m = num(j + 1); if (m == .5 || (n >= 30 && n < 100 && n % 10 == 0.0 && m != null && m > 0 && m < 10 && !cifra(j + 1) && !cifra(j - 1))) { n += m!!; j += 2; continue } }
                val m = num(j)
                if (m != null && !cifra(j)) {
                    if (n >= 100 && n % 100 == 0.0 && m < 100 && m >= 1 && !cifra(j - 1)) { n += m; j++; continue }
                    if (n == 1.0 && t[j] in setOf("par", "docena")) { n = m; j++; continue }
                    if (n == .5 && m == 12.0) { n = 6.0; j++; continue }
                }
                break
            }
            return n to j }
        fun med(j: Int): Med? { val x = t.getOrNull(j) ?: return null; MASA[x]?.let { return Med(it, null) }; return MRAIZ[s[j]]?.let { Med(null, it) } }
        fun casa(j: Int): Pair<Alimento, Int>? { for (n in min(largo, s.size - j) downTo 1) { val p = s.subList(j, j + n); if ("|" in p) continue; indice[p.joinToString(" ")]?.let { return it to n } }; return null }
        fun gramos(f: Alimento, q: Double?, u: Med?): Double { val n = q ?: 1.0
            val x = when { u?.g != null -> n * u.g; u?.m == null && n < 1 && "entera" in f.m -> n * f.m["entera"]!!; u?.m != null -> n * (f.m[u.m] ?: MEDIDA[u.m]!!.toDouble().takeIf { it > 0 } ?: f.u); else -> n * f.u }; return (x * 10).roundToInt() / 10.0 }
        fun vaciar() { if (buf.isNotEmpty()) { val x = buf.joinToString(" ").replace(Regex("( (de|del|al|a|la))+$"), ""); out += Item(x, null, if (u?.g != null) (q ?: 1.0) * u!!.g!! else 100.0, meal); buf.clear() } }
        while (i < t.size) {
            if (t[i] in UNION && (t[i] == "|" || casa(i) == null)) { if (buf.isNotEmpty()) { vaciar(); q = null; u = null }; ult = -1; i++; continue }
            if (t[i] in TITULO && (i == 0 || t[i - 1] == "|" || t.getOrNull(i + 1) == "|" || t[i - 1] in setOf("de", "la", "el", "en", "para"))) { vaciar(); q = null; u = null; ult = -1; meal = TITULO[t[i]]!!; i++; continue }
            val m0 = casa(i)
            if (m0 == null) {
                val r = numero(i)
                // «en un vaso normal»: la medida viene detrás del alimento
                if (ult >= 0 && ultQ == null && ultU == null) { val j = if (t[i] == "en") i + 1 else i; val r2 = numero(j); val x = r2?.let { med(it.second) } ?: if (t[i] == "en") med(j) else null
                    if (x?.m != null && (r2 == null || r2.second + 1 >= t.size || t[r2.second + 1] != "de")) { ultQ = r2?.first; ultU = x; out[ult] = out[ult].copy(g = gramos(out[ult].food!!, ultQ, ultU)); i = (r2?.second ?: j) + 1; continue } }
                if (r != null) { vaciar(); q = r.first; u = null; i = r.second; ult = -1; val x = med(i); if (x != null && !(casa(i) != null && x.m != null)) { u = x; i++ }; continue }
                val x = med(i); if (x != null) { u = x; i++; continue }
            }
            val m = casa(i) ?: if (t[i] !in SOBRA && s[i].length >= 5) parecido(s[i])?.let { it to 1 } else null
            if (m != null) {
                if (buf.isNotEmpty()) { val x = buf.joinToString(" "); out += Item(x, null, 100.0, meal); buf.clear() }
                i += m.second
                if (q == null && u == null) numero(i)?.let { (n, j) -> val y = med(j)
                    if (y?.g != null && t.getOrNull(j + 1) != "de") { q = n; u = y; i = j + 1 } else if (y == null && (j >= t.size || t[j] == "|")) { q = n; i = j } }
                if (q == null && u == null && '(' in texto && t.getOrNull(i) == "|") numero(i + 1)?.let { (n, j) -> val y = med(j); if (y?.g != null && t.getOrNull(j + 1) == "|") { q = n; u = y; i = j + 2 } }
                out += Item(m.first.n, m.first, gramos(m.first, q, u), meal); ult = out.size - 1; ultQ = q; ultU = u; q = null; u = null; continue
            }
            if (ult >= 0 && Regex("(crud[oa]|sec[oa])s?").matches(t[i])) { val f = out[ult].food!!
                if (f.g.isNotEmpty()) base.firstOrNull { it.g == f.g && Regex("crud|sec").containsMatchIn(plano(it.n)) && ("integral" in it.n) == ("integral" in f.n) }?.let { out[ult] = out[ult].copy(dicho = it.n, food = it, g = gramos(it, ultQ, ultU)) }
                i++; continue }
            if (t[i] in SOBRA) { if (buf.isNotEmpty() && t[i] in setOf("de", "del", "al", "a", "la")) buf += t[i]; i++; continue }
            if (!(ult >= 0 && q == null)) buf += t[i]
            i++
        }
        vaciar()
        return out
    }

    /* ---------- respuesta de la IA → alimentos con valores oficiales ---------- */
    /** Cuántos gramos son: la cantidad dicha por lo que pesa una medida. El peso sale de la tabla; el de la IA solo se usa si la tabla no lo tiene. */
    fun gramos(l: Leido, f: Alimento?): Pair<Double, String> {
        val dicho = contar(l.dicho)
        val esMasa = MASA[plano(l.medida)]
        val cant = dicho.cant ?: l.cant
        // «tres cuartos de pizza» habla de la pizza, no de una ración
        val parte = setOf("porcion", "racion", "trozo")
        val medida = dicho.medida ?: if (cant < 1 && plano(l.medida) in parte && palabras(l.dicho).none { raiz(it) in parte }) "unidad" else l.medida
        (MASA[plano(medida)] ?: if (dicho.medida == null) esMasa else null)?.let { return redondo(cant * it) to "" }
        val w = palabras(medida).map(::raiz); val m = w.firstNotNullOfOrNull { MRAIZ[it] }
        val unidad = w.isEmpty() || m in setOf("unidad", "pieza", "racion", "porcion") || w[0] == clave(l.nombre).substringBefore(' ')
        // «media tortilla» o «un cuarto de sandía» son partes de la pieza entera, no de una ración
        val tabla = (if (unidad && cant < 1 && m != "racion" && m != "porcion") f?.m?.get("entera") else null) ?: f?.m?.get(m) ?: if (unidad) f?.u?.takeIf { l.peso !in 3.0..900.0 || (f.s != POR_PARTES && mismo(l.nombre, f)) } else MEDIDA[m]?.toDouble()?.takeIf { it > 0 && m !in VARIA }
        val todo = plano(l.dicho + " " + l.medida)
        val tam = when { Regex("\\b(grand|gigant|enorm|hond|dobl)").containsMatchIn(todo) -> 1.4; Regex("\\b(pequeñ|mini|chic)").containsMatchIn(todo) -> .7; else -> 1.0 }
        val peso = if (tabla != null) tabla * tam else l.peso.coerceIn(1.0, 1500.0)
        val nombre = if (w.isEmpty()) "unidad" else medida.trim()
        return redondo(cant * peso) to "${fraccion(cant)} × $nombre"
    }
    /** La ración de la tabla solo pesa lo mismo si es ese alimento, no uno parecido. */
    private fun mismo(nombre: String, f: Alimento): Boolean { val k = clave(nombre).replace(" ", "").take(4); return (f.a + f.n).any { a -> clave(a).split(' ').any { it.startsWith(k) } || clave(a).replace(" ", "").startsWith(k) } }
    private fun redondo(x: Double) = (x * 10).roundToInt() / 10.0
    private fun fraccion(x: Double) = when (x) { .5 -> "½"; .25 -> "¼"; .75 -> "¾"; else -> n1(x) }

    fun aItem(l: Leido, f: Alimento? = buscar(l.nombre)?.f, aviso: String? = null): Item { val (g, c) = gramos(l, f)
        return Item(l.nombre, f, g, l.meal, aviso ?: if (f == null || buscar(l.nombre)?.exacto == true) "" else "Parecido: ${f.n}", cuenta = c) }

    /** Opciones de la tabla que se parecen a un nombre que no está tal cual; la IA decide cuál es, si es alguna. */
    fun candidatos(nombre: String): List<Alimento> {
        fun trozos(s: String) = " ${clave(s).replace(" ", "")} ".windowed(3).toSet()
        val t = trozos(nombre); val w = clave(nombre).split(' ').toSet()
        return todos.map { f -> f to (f.a + f.n).maxOf { a -> val x = trozos(a); 2.0 * x.intersect(t).size / (x.size + t.size).coerceAtLeast(1) + .25 * clave(a).split(' ').count { it in w && it.length > 2 } } }
            .filter { it.second > .35 }.sortedByDescending { it.second }.take(7).map { it.first } }
    /** Un plato compuesto tiene que coincidir en lo que es y en lo que lleva: un flan de huevo no es un huevo, ni un bocadillo de lomo con queso una hamburguesa con queso. */
    fun valida(nombre: String, f: Alimento): Boolean {
        val partes = plano(nombre).split(Regex(" (con|al|a la|en|y) ")); val cabeza = partes[0].split(Regex(" del? "))
        if (partes.size == 1 && cabeza.size == 1) return true
        val k = (f.a + f.n).flatMap { clave(it).split(' ') }.toSet(); fun toca(s: String) = clave(s).split(' ').any { it in k }
        if (cabeza.size == 1 || palabras(cabeza[0]).none { raiz(it) in MRAIZ }) { if (clave(cabeza[0]).split(' ').first() !in k) return false } else if (!toca(cabeza.drop(1).joinToString(" "))) return false
        return partes.drop(1).all(::toca) }

    /** Palabras de la frase que el nombre resumido por la IA se ha dejado: «coca colas 0» no es «coca cola». */
    fun olvidado(l: Leido): Boolean { val r = contar(l.dicho).resto; if (r.isEmpty()) return false; val k = clave(l.nombre).split(' ').toSet()
        return palabras(r).any { it !in SOBRA && it !in TAMANO && it !in ENLACE && raiz(it) !in k && it !in NUM && raiz(it) !in MRAIZ } }

    /** Con los ingredientes que propone la IA, saca los valores por 100 g del plato. Exige que casi todo el peso esté en la tabla. */
    fun desdeIngredientes(plato: String, respuesta: String): Alimento? {
        var total = 0.0; var hallado = 0.0; var v = Nut()
        for (l in respuesta.lines()) { val x = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:g|gr|ml|gramos)\\s+(?:de\\s+)?(.+)").find(l) 
            val (g, f) = if (x != null) x.groupValues[1].replace(',', '.').toDouble() to buscar(x.groupValues[2])?.f else leerSimple(l, 0).singleOrNull()?.let { it.g to it.food } ?: continue
            if (g !in 1.0..1000.0) continue
            total += g; if (f != null) { hallado += g; v += f.en(g) } }
        return if (total < 30 || hallado / total < .75) null else Alimento(plato.replaceFirstChar { it.uppercase() }, listOf(plato), v.por(100 / hallado), u = total, s = POR_PARTES)
    }
}

/** [resto] es lo que queda de la frase sin la cantidad ni la medida: el alimento, con las palabras de quien lo dice. */
class Cuenta(val cant: Double?, val medida: String?, val resto: String)
/** Lee la cantidad con la que empieza un trozo de frase: «media», «5», «botella y media», «un cuarto de kilo», «un par de». [Cuenta.cant] es nulo si no dice ninguna. */
fun contar(dicho: String): Cuenta {
    val t = TROZO.findAll(plano(dicho).replace(Regex("(\\d)[.,](\\d)"), "$1_$2").replace("½", " 1/2 ").replace(Regex("(\\d)([a-zñ])"), "$1 $2")).map { it.value }.toMutableList()
    while (t.isNotEmpty() && t[0] in setOf("el", "la", "los", "las", "con", "de", "y", "unos", "unas", "como", "otro", "otra", "otros", "otras", "solo", "casi")) t.removeAt(0)
    if (t.isEmpty()) return Cuenta(null, null, "")
    fun n(x: String?): Double? = when { x == null -> null; '/' in x -> x.split("/").let { (a, b) -> b.toDouble().takeIf { it > 0 }?.let { a.toDouble() / it } }; x[0].isDigit() -> x.replace('_', '.').toDoubleOrNull(); else -> NUM[x] }
    fun med(x: String?) = x?.let { if (it in MASA) it else MRAIZ[raiz(it)] }
    var i = 0; var c: Double? = null
    if (t[0] == "mitad") { c = .5; i = 1; if (t.getOrNull(i) == "de") i++; if (n(t.getOrNull(i)) == 1.0 || t.getOrNull(i) in setOf("el", "la")) i++ }
    else n(t[0])?.let { a -> c = a; i = 1
        val s = t.getOrNull(1)
        if (s in setOf("cuarto", "cuartos") && t.getOrNull(2) == "de") { c = a / 4; i = 3 }
        else if (a == 1.0 && s in setOf("par", "docena")) { c = NUM[s]; i = 2 } else if (a == .5 && s == "docena") { c = 6.0; i = 2 }
        else if (a == 1.0 && s in setOf("medio", "media")) { c = .5; i = 2 }
        else if (!t[0][0].isDigit() && a >= 30 && s == "y" && (n(t.getOrNull(2)) ?: 0.0) in 1.0..9.0) { c = a + n(t[2])!!; i = 3 }
        else if (!t[0][0].isDigit() && a >= 100 && (n(s) ?: 0.0) in 1.0..99.0) { c = a + n(s)!!; i = 2; if (t.getOrNull(2) == "y" && n(t.getOrNull(3)) != null) { c = c!! + n(t[3])!!; i = 4 } }
        if (t.getOrNull(i) == "y" && t.getOrNull(i + 1) in setOf("medio", "media")) { c = c!! + .5; i += 2 }
        if (t.getOrNull(i) == "de" && med(t.getOrNull(i + 1)) != null) i++ }
    val m = med(t.getOrNull(i)); if (m != null) { i++; if (c == null) c = 1.0; if (t.getOrNull(i) == "y" && t.getOrNull(i + 1) in setOf("medio", "media")) c = c!! + .5 }
    // «dos botellas y media de sidra»: vale para cualquier recipiente, aunque no esté en la lista de medidas
    else if (t.getOrNull(i + 1) == "y" && t.getOrNull(i + 2) in setOf("medio", "media") && t.getOrNull(i + 3).let { it == null || it == "de" }) { c = (c ?: 1.0) + .5; i += 3 }
    while (t.getOrNull(i) in TAMANO || (t.getOrNull(i) in setOf("de", "del") && i > 0)) i++
    return Cuenta(c?.takeIf { it > 0 }, m, t.drop(i).joinToString(" "))
}

/** Si la IA ha reescrito la frase («tres naranjas» por «3 aquarius de naranja»), vuelve al trozo que dijo la persona. */
fun alinear(texto: String, ls: List<Leido>): List<Leido> {
    fun utiles(s: String) = palabras(s).filter { it.length > 2 && it !in SOBRA && it !in TAMANO && it !in ENLACE && it !in NUM && it !in MASA && raiz(it) !in MRAIZ }.map(::raiz).toSet()
    val visto = ls.flatMap { utiles(it.dicho) }.toSet()
    val trozos = texto.split(Regex("[,;\\n]|\\.\\s|\\b(?:y|con|más)\\b")).map { it.trim() }.filter { contar(it).cant != null && !contar(it).resto.startsWith("menu") && (utiles(it) - visto).isNotEmpty() }
    return ls.map { l -> val suyo = utiles(l.dicho + " " + l.nombre); trozos.filter { t -> utiles(t).any { it in suyo } && contar(t).cant == (contar(l.dicho).cant ?: l.cant) }.singleOrNull()?.let { l.copy(dicho = it) } ?: l } }

/** Lo que va en su propia línea no se cuenta otra vez dentro del plato: «tostadas con mantequilla» + «mantequilla» son tostadas y mantequilla. */
fun sinRepetir(ls: List<Leido>): List<Leido> = ls.mapNotNull { l -> val r = clave(contar(l.dicho).resto).split(' ').toSet(); val n = clave(l.nombre).split(' ').toSet()
    val dentro = ls.filter { o -> o !== l && clave(o.nombre).split(' ').let { w -> w.all { it in r } && w.none { it in n } } }
    when { ls.size > 1 && plano(contar(l.dicho).resto).startsWith("menu") && n.all { it in r } -> null // un menú es lo que lleva, que va en sus líneas
        dentro.isEmpty() -> l
        dentro.size > 1 && n.any { it in SUMA } -> null // una ensalada es la suma de lo que lleva
        else -> l.copy(dicho = contar(l.dicho).let { c -> (c.cant?.let { "${n1(it)} " } ?: "") + (c.medida?.let { "$it de " } ?: "") + l.nombre }) } }
private val SUMA = listOf("ensalada", "batido", "macedonia", "smoothie", "licuado").map(::raiz).toSet()

fun momento(s: String, comida: Int) = palabras(s).firstNotNullOfOrNull { TITULO[it] } ?: comida
fun interpretar(respuesta: String, comida: Int): List<Leido> = respuesta.lines().mapNotNull { l ->
    val p = l.trim().trimStart('-', '*', '•', ' ').split(';').map { it.trim() }
    if (p.size < 6) return@mapNotNull null
    fun num(s: String) = Regex("\\d+(?:[.,]\\d+)?").find(s)?.value?.replace(',', '.')?.toDoubleOrNull()
    val c = num(p[2]) ?: 1.0; val peso = num(p[5]) ?: 100.0; val n = p[4].trim('.', ' ')
    val sola = contar(p[0]).let { if (it.resto.isEmpty()) it.medida else null }
    if (sola == "caña" || sola == "tercio" || sola == "botellin") Leido(momento(p[1], comida), c, sola, "cerveza", peso, p[0]) // dichos sin más, son de cerveza
    else if (c !in .01..3000.0 || n.isEmpty() || n.length > 60) null else Leido(momento(p[1], comida), c, p[3], n, peso, p[0])
}.distinct().take(25)
