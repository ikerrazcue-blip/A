package es.gramo.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Algo que la app ha hecho porque se lo han pedido. El texto lo escribe la app, no la IA. */
class Hecho(val texto: String, val deshacer: (() -> Unit)? = null)
/** Plato propuesto por la app, ya pesado y sumado, que se añade con un toque. */
class Idea(val meal: Int, val items: List<Item>) { val texto get() = items.joinToString(", ") { "${n0(it.g)} g de ${it.food!!.n.lowercase()}" }; val nut get() = items.fold(Nut()) { t, x -> t + x.food!!.en(x.g) } }
class Mensaje(val mio: Boolean, val texto: String, val hechos: List<Hecho> = emptyList(), val ideas: List<Idea> = emptyList(), val id: String = nuevoId())

/** Chat con la IA. Un paso lee si hay órdenes, la app las comprueba y las hace, y otro paso conversa con los datos de la app delante. */
class Coach(c: Context, private val g: Gramo, private val ia: Cerebro, private val alcance: CoroutineScope) {
    private val archivo = File(c.filesDir, "coach.json")
    var mensajes by mutableStateOf<List<Mensaje>>(emptyList()); private set
    var pregunta by mutableStateOf("")
    var pensando by mutableStateOf(false); private set
    /** Lo que va diciendo mientras escribe. */
    var parcial by mutableStateOf(""); private set
    private var trabajo: Job? = null

    init { if (archivo.exists()) runCatching { val a = JSONArray(archivo.readText()); mensajes = (0 until a.length()).map { val o = a.getJSONObject(it); val h = o.getJSONArray("h"); Mensaje(o.getBoolean("m"), o.getString("t"), (0 until h.length()).map { i -> Hecho(h.getString(i)) }) } } }
    private fun guardar() { val a = JSONArray(); mensajes.takeLast(60).forEach { m -> a.put(JSONObject().put("m", m.mio).put("t", m.texto).put("h", JSONArray(m.hechos.map { it.texto }))) }; runCatching { archivo.writeText(a.toString()) } }
    private fun decir(m: Mensaje) { mensajes = mensajes + m; guardar() }

    fun borrar() { parar(); mensajes = emptyList(); archivo.delete() }
    fun parar() { trabajo?.cancel(); if (parcial.isNotBlank()) decir(Mensaje(false, parcial.trim())); parcial = ""; pensando = false }
    fun deshacer(m: Mensaje, h: Hecho) { h.deshacer?.invoke(); mensajes = mensajes.map { x -> if (x.id == m.id) Mensaje(x.mio, x.texto, x.hechos.map { if (it === h) Hecho("Deshecho: ${h.texto}") else it }, x.ideas, x.id) else x }; guardar() }

    /** Añade la idea al diario; la tarjeta se convierte en un hecho que se puede deshacer. */
    fun usar(m: Mensaje, i: Idea) { val h = apuntar(i.items.map { it.copy(meal = i.meal) }, LocalDate.now()); mensajes = mensajes.map { x -> if (x.id == m.id) Mensaje(x.mio, x.texto, x.hechos + h, x.ideas - i, x.id) else x }; guardar() }

    fun enviar(t: String = pregunta) { val q = sinCeros(t.trim()).take(700); if (q.isEmpty() || pensando || !g.conIa) return
        pregunta = ""; val antes = mensajes; decir(Mensaje(true, q)); pensando = true
        trabajo = alcance.launch {
            val propuesta = antes.lastOrNull()?.takeIf { !it.mio && it.texto.isNotEmpty() && SENALA.containsMatchIn(plano(q)) }?.let { m -> if (m.ideas.isEmpty()) m.texto.take(300) else m.ideas.mapIndexed { i, x -> "Opción ${i + 1} para ${COMIDAS[x.meal].lowercase()}: ${x.texto}" }.joinToString(". ") }
            val hechos = ia.ordenar(if (propuesta != null) "Coach: $propuesta\nPersona: $q" else q)?.let { ejecutar(it, q, propuesta) }.orEmpty()
            if (hechos.isNotEmpty() && '?' !in q && hechos.none { it.texto.startsWith("No pongo") }) decir(Mensaje(false, "", hechos))
            else { val ideas = ideas(q); val r = ia.conversar(datos(), turnos(antes), q + apoyo(q, ideas)) { p -> alcance.launch { if (pensando) parcial = limpiar(p) } }
                val s = limpiar(r.orEmpty()).trim()
                decir(Mensaje(false, s.ifEmpty { "No he podido responder. Prueba otra vez." }, hechos, ideas)) }
            pensando = false; parcial = ""
            ia.preparar(true)
        } }
    private fun limpiar(s: String) = s.replace("**", "").replace(Regex("(?m)^#+ *"), "")
    private fun turnos(a: List<Mensaje>): List<Pair<String, String>> { val out = ArrayList<Pair<String, String>>(); var q: String? = null
        for (m in a.takeLast(8)) { if (m.mio) q = m.texto else if (q != null && m.texto.isNotEmpty()) { out += q to m.texto.take(500); q = null } }; return out.takeLast(3) }

    /* ---------- lo que la IA ve de la app ---------- */
    private fun macros(n: Nut) = "${n0(n.k)} kcal, ${n0(n.p)} g de proteína, ${n0(n.c)} g de hidratos y ${n0(n.f)} g de grasa"
    private fun LocalDate.dice() = format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-ES")))
    fun datos(): String { val p = g.perfil; val o = g.meta; val hoy = LocalDate.now(); val d = g.almacen.dia(hoy); val t = d.total
        fun zona(k: Double) = if (o.en(k)) "en zona" else if (k > o.hi) "por encima" else "por debajo"
        val dias = (1L..7).map { hoy.minusDays(it) }.map { it to g.almacen.dia(it) }.filter { it.second.items.isNotEmpty() }
        return buildString {
            appendLine("DATOS"); appendLine("Hoy es ${hoy.dice()}. ${if (p.sexo == "f") "Mujer" else "Hombre"}, ${p.edad} años, ${p.alto} cm, ${n1(p.peso)} kg. Busca ${if (p.meta < 0) "perder grasa" else if (p.meta > 0) "ganar músculo" else "mantenerse"}." + if (p.edad < 18) " Es menor de edad: nada de dietas para adelgazar." else "")
            appendLine("Meta diaria: ${macros(Nut(o.k, o.p, o.c, o.f))}. Zona buena: de ${n0(o.lo.toDouble())} a ${n0(o.hi.toDouble())} kcal.")
            if (d.items.isEmpty()) appendLine("Hoy no ha anotado nada todavía.") else { appendLine("Hoy lleva ${macros(t)}. " + if (t.k < o.k) "Le quedan ${n0(o.k - t.k)} kcal y ${n0(maxOf(0.0, o.p - t.p))} g de proteína." else "Ha pasado su meta por ${n0(t.k - o.k)} kcal.")
                COMIDAS.forEachIndexed { m, n -> val a = d.items.filter { it.meal == m }; appendLine("$n: " + if (a.isEmpty()) "sin anotar" else a.take(8).joinToString(", ") { "${it.n} ${n0(it.g)} g (${n0(it.nut.k)} kcal)" }) } }
            appendLine("Agua: ${n1(d.agua / 1000.0)} de ${n1(p.agua)} L. Pasos: ${n0(d.pasos.toDouble())} de ${n0(p.pasos.toDouble())}. Ejercicio: ${d.ejer} kcal." + if (d.supl.isNotEmpty()) " Suplementos tomados: ${d.supl.joinToString()}." else "")
            if (d.nota.isNotBlank()) appendLine("Nota de hoy: ${d.nota.take(200)}")
            if (dias.isNotEmpty()) { appendLine("Últimos 7 días, sin contar hoy: ${dias.size} con datos, media de ${n0(dias.map { it.second.total.k }.average())} kcal y ${n0(dias.map { it.second.total.p }.average())} g de proteína; ${dias.count { o.en(it.second.total.k) }} en zona.")
                appendLine(dias.joinToString("; ") { (x, y) -> "${x.dice().substringBefore(" de")}: ${n0(y.total.k)} kcal, ${n0(y.total.p)} g de proteína, ${zona(y.total.k)}" } + ".")
                dias.firstOrNull { it.first == hoy.minusDays(1) }?.let { (_, y) -> appendLine("Ayer comió: " + y.items.take(12).joinToString(", ") { "${it.n} ${n0(it.g)} g" } + ".") } } else appendLine("No hay días anteriores anotados esta semana.")
            val ks = p.kgs.toSortedMap().entries.reversed().take(4); if (ks.isNotEmpty()) appendLine("Peso: " + ks.joinToString(", ") { "${n1(it.value)} kg el ${LocalDate.parse(it.key).dice().substringAfter(' ')}" } + ".")
            if (p.pmax > p.pmin) appendLine("Zona de peso que quiere: de ${n1(p.pmin)} a ${n1(p.pmax)} kg."); if (p.avoid.isNotBlank()) appendLine("No come: ${p.avoid}."); if (p.favs.isNotEmpty()) appendLine("Favoritos: ${p.favs.take(8).joinToString { it.n }}.")
        }.trim() }
    /** Datos de la tabla sobre lo que pregunta, e ideas ya calculadas para lo que le queda hoy. */
    private fun apoyo(q: String, ideas: List<Idea>): String { val s = StringBuilder()
        val f = g.tabla.leerSimple(q, 0).mapNotNull { it.food }.distinct().take(3)
        if (f.isNotEmpty()) s.append("\nTABLA: " + f.joinToString(" | ") { "${it.n}: una ración de ${n0(it.u)} g son ${macros(it.en(it.u))}; 100 g son ${n0(it.v.k)} kcal" })
        if (ideas.isNotEmpty()) s.append("\nIDEAS para ${COMIDAS[ideas[0].meal].lowercase()}: " + ideas.joinToString(" | ") { "${it.texto} (${n0(it.nut.k)} kcal, ${n0(it.nut.p)} g de proteína)" })
        return s.toString() }
    private fun ideas(q: String): List<Idea> { val k = plano(q); val hoy = g.almacen.dia(LocalDate.now()); if (!IDEAS.containsMatchIn(k)) return emptyList()
        val m = MOMENTO.firstOrNull { it.first.containsMatchIn(k) }?.second ?: (if (Regex("\\b(pic|snack|tentempie|entre horas)").containsMatchIn(k)) 2 else null) ?: (COMIDAS.indices.firstOrNull { it >= g.comidaAhora() && hoy.items.none { e -> e.meal == it } } ?: g.comidaAhora())
        val parte = g.meta.k * listOf(.25, .35, .15, .25)[m]; val cabe = if ("mañana" in k && m == 0) parte else minOf(parte * 1.3, maxOf(150.0, g.meta.k - hoy.total.k))
        val a = g.proponer(m, cabe); val b = g.proponer(m, cabe, a); return listOfNotNull(a, b).distinctBy { x -> x.map { it.dicho } }.map { Idea(m, it) } }

    /* ---------- lo que puede hacer ---------- */
    /** Cada orden tiene que apoyarse en algo que la persona ha dicho; lo que la IA añade por su cuenta se descarta. */
    private suspend fun ejecutar(r: String, q: String, propuesta: String?): List<Hecho> { val t = plano(q); val numeros = Regex("\\d+(?:[.,]\\d+)?").findAll(q.replace(Regex("(\\d)[.](\\d{3})\\b"), "$1$2")).map { it.value.replace(',', '.').toDouble() }.toList()
        val ayer = Regex("\\bayer\\b").containsMatchIn(t); val out = ArrayList<Hecho>()
        fun fecha(s: String) = if (ayer && ("ayer" in plano(s) || "hoy" !in t)) LocalDate.now().minusDays(1) else LocalDate.now()
        fun dicho(s: String) = Regex("\\d+(?:[.,]\\d+)?").find(s.replace(Regex("(\\d)[.](\\d{3})\\b"), "$1$2"))?.value?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in numeros }
        for (l in r.lines().take(8)) { val p = l.trim().trimStart('-', '@', ' ').split(';', limit = 3).map { it.trim() }; val a = p.getOrNull(1).orEmpty(); if (a.isEmpty()) continue
            when (plano(p[0])) {
                "anotar" -> anotar(soloLoDicho(p.getOrNull(2) ?: a, "$q ${propuesta.orEmpty()}").ifEmpty { q }, if (p.size > 2) a else "", t + " " + plano(propuesta.orEmpty()), fecha(a))?.let(out::addAll)
                "agua" -> if ("agua" !in t) anotar(q, "", t, fecha(""))?.let(out::addAll) else { val ml = contar(a).let { c -> c.cant?.let { n -> when (c.medida) { null -> if (n >= 50) n else n * 250; "vaso" -> n * 250; else -> g.tabla.gramos(Leido(0, n, c.medida, "agua", 250.0), null).first } } } ?: Regex("\\d+").find(a)?.value?.toDouble() ?: 250.0
                    if (ml in 10.0..4000.0) { val f = fecha(""); g.almacen.cambiarDia(f) { it.copy(agua = it.agua + ml.toInt()) }; out += Hecho("Agua: +${n0(ml)} ml") { g.almacen.cambiarDia(f) { it.copy(agua = maxOf(0, it.agua - ml.toInt())) } } } }
                "quitar" -> { val f = fecha(""); val e = buscar(a, f); if (e == null) out += Hecho("No encuentro «$a» en el diario.") else { g.almacen.cambiarDia(f) { it.copy(items = it.items - e) }; out += Hecho("Quitado: ${e.n}, ${n0(e.g)} g") { g.almacen.cambiarDia(f) { it.copy(items = it.items + e) } } } }
                "cambiar" -> { val f = fecha(""); val e = buscar(a, f); val c = p.getOrNull(2)?.let(::contar)?.takeIf { it.cant != null }
                    if (e == null) out += Hecho("No encuentro «$a» en el diario.") else if (c != null) { val x = g.tabla.gramos(Leido(e.meal, c.cant!!, c.medida ?: if (c.cant >= 20) "g" else "unidad", e.n, e.g), g.tabla.todos.find { it.n == e.n }).first
                        if (x in 1.0..3000.0) { val pon = { v: Double -> g.almacen.cambiarDia(f) { d -> d.copy(items = d.items.map { if (it.id == e.id) it.copy(g = v) else it }) } }; pon(x); out += Hecho("${e.n}: de ${n0(e.g)} a ${n0(x)} g") { pon(e.g) } } } }
                "peso" -> dicho(a)?.takeIf { it in 30.0..250.0 }?.let { k -> val v = g.perfil; val h = LocalDate.now().toString(); g.cambiarPerfil { it.copy(peso = k, kgs = it.kgs + (h to k)) }; out += Hecho("Peso de hoy: ${n1(k)} kg") { g.cambiarPerfil { it.copy(peso = v.peso, kgs = v.kgs[h]?.let { o -> it.kgs + (h to o) } ?: (it.kgs - h)) } } }
                "pasos" -> dicho(a)?.takeIf { it in 1.0..100_000.0 }?.let { n -> val f = fecha(""); val v = g.almacen.dia(f).pasos; g.almacen.cambiarDia(f) { it.copy(pasos = n.toInt()) }; out += Hecho("Pasos: ${n0(n)}") { g.almacen.cambiarDia(f) { it.copy(pasos = v) } } }
                "ejercicio" -> dicho(a)?.takeIf { it in 1.0..5000.0 }?.let { n -> val f = fecha(""); val v = g.almacen.dia(f).ejer; g.almacen.cambiarDia(f) { it.copy(ejer = n.toInt()) }; out += Hecho("Ejercicio: ${n0(n)} kcal") { g.almacen.cambiarDia(f) { it.copy(ejer = v) } } }
                "suplemento", "nota" -> { val f = fecha(""); val v = g.almacen.dia(f); val s = g.perfil.supl.find { clave(it) in clave(q) } ?: a.takeIf { plano(p[0]) == "suplemento" && clave(a).split(' ').all { w -> w in clave(q) } }?.replaceFirstChar { it.uppercase() }
                    if (s != null) { if (s !in g.perfil.supl) g.cambiarPerfil { it.copy(supl = it.supl + s) }; if (s !in v.supl) g.almacen.cambiarDia(f) { it.copy(supl = it.supl + s) }; out += Hecho("Suplemento tomado: $s") { g.almacen.cambiarDia(f) { it.copy(supl = it.supl - s) } } }
                    else if (Regex("nota|apunt|recuerd").containsMatchIn(t)) { g.almacen.cambiarDia(f) { it.copy(nota = (it.nota + "\n" + a).trim().take(4000)) }; out += Hecho("Nota: $a") { g.almacen.cambiarDia(f) { it.copy(nota = v.nota) } } } }
                "objetivo" -> dicho(a)?.takeIf { it in 300.0..6000.0 }?.let { k -> val v = g.perfil.kcal; val suelo = objetivo(g.perfil.copy(act = 0.0, kcal = 0)).k
                    if (k < suelo) out += Hecho("No pongo ${n0(k)} kcal: tu cuerpo gasta unas ${n0(suelo)} en reposo.") else { g.cambiarPerfil { it.copy(kcal = k.toInt()) }; out += Hecho("Objetivo: ${n0(k)} kcal al día") { g.cambiarPerfil { it.copy(kcal = v) } } } }
                "meta" -> if (Regex("\\b(cambi|pon|objetivo|meta|modo|ajust)").containsMatchIn(t)) Regex("perder|mantener|ganar").find(plano(a))?.value?.takeIf { m -> g.perfil.kcal > 0 || g.perfil.meta != METAS[m] }?.let { m -> val v = g.perfil; g.cambiarPerfil { it.copy(meta = METAS[m]!!, kcal = 0) }
                    out += Hecho("Meta: ${mapOf("perder" to "perder grasa", "mantener" to "mantenerte", "ganar" to "ganar músculo")[m]}, ${n0(g.meta.k)} kcal al día") { g.cambiarPerfil { it.copy(meta = v.meta, kcal = v.kcal) } } }
                "abrir" -> if (Regex("\\b(abr|ve\\b|ir\\b|llev|enseñ|muestr|ver\\b|pon)").containsMatchIn(t)) mapOf("diario" to Pantalla.HOY, "anotar" to Pantalla.ANOTAR, "progreso" to Pantalla.PROGRESO, "menu" to Pantalla.MENU, "ajustes" to Pantalla.AJUSTES).entries.find { it.key in plano(a) }?.let { (n, x) -> if (x == Pantalla.MENU && g.menu.isEmpty()) g.nuevoMenu(); g.ir(x); out += Hecho("Abierto: $n") }
            } }
        return out }

    private suspend fun anotar(texto: String, cuando: String, dicho: String, f: LocalDate): List<Hecho>? {
        // el momento solo vale si se ha dicho; si no, el de ahora
        val m = if (diceMomento(dicho)) momento(cuando, g.comidaAhora()) else g.comidaAhora()
        val items = g.entender(texto, m) ?: return null; val ok = items.filter { it.food != null && it.g > 0 }; val out = ArrayList<Hecho>()
        if (ok.isNotEmpty()) out += apuntar(ok, f)
        items.filter { it.food == null }.takeIf { it.isNotEmpty() }?.let { x -> out += Hecho("No tengo valores de ${x.joinToString { it.dicho }}: no lo he sumado.") }
        return out }
    private fun apuntar(ok: List<Item>, f: LocalDate): Hecho { val es = ok.map { Entrada(nuevoId(), it.food!!.n, it.g, it.meal, it.food.v, it.food.b, it.food.s) }; val ids = es.map { it.id }.toSet(); g.almacen.cambiarDia(f) { it.copy(items = it.items + es) }
        val donde = (if (f != LocalDate.now()) "ayer, " else "") + es.map { COMIDAS[it.meal].lowercase() }.distinct().joinToString(" y ")
        return Hecho(donde.replaceFirstChar { it.uppercase() } + ": " + ok.joinToString(", ") { "${it.food!!.n} ${n0(it.g)} g" + if (it.cuenta.isEmpty()) "" else " (${it.cuenta})" } + ". ${n0(es.sumOf { it.nut.k })} kcal") { g.almacen.cambiarDia(f) { d -> d.copy(items = d.items.filter { it.id !in ids }) } } }
    /** Quita de la orden lo que nadie ha nombrado. */
    private fun soloLoDicho(orden: String, dicho: String): String { val k = clave(dicho).split(' ').toSet()
        return orden.split(Regex(",| y ")).filter { x -> clave(x).split(' ').filter { it.length > 3 }.all { it in k } && x.isNotBlank() }.joinToString(", ") { it.trim() } }
    private fun buscar(nombre: String, f: LocalDate): Entrada? { val a = g.almacen.dia(f).items.reversed(); val k = clave(nombre); val t = g.tabla.buscar(nombre)?.f?.n
        return a.find { clave(it.n) == k } ?: a.find { it.n == t } ?: a.find { val n = clave(it.n); n.split(' ').first() == k.split(' ').first() } ?: a.find { k in clave(it.n) } }

    private companion object {
        val METAS = mapOf("perder" to -.15, "mantener" to 0.0, "ganar" to .1)
        val SENALA = Regex("\\b(eso|esto|esa|ese|esos|propuest|has dicho|has puesto|primer|segund)|\\b(apunt|anot|pon|añad|guard|met|sum)\\w*(lo|la|los|las)\\b")
        val IDEAS = Regex("\\b(que|algo|idea|propon|suger|recomiend|receta|menu)\\b.*\\b(ceno|cenar|cena|como|comer|comida|desayun\\w*|meriend\\w*|merend\\w*|picar|tomar|tomo)\\b|\\b(ideas?|receta|propon\\w*|hambre)\\b")
        val MOMENTO = listOf(Regex("desayun") to 0, Regex("\\b(comida|almuerz\\w*|almorz\\w*|para comer|mediodia)\\b") to 1, Regex("meriend|merend") to 2, Regex("\\b(cen[aeoé]\\w*)\\b") to 3)
    }
}
