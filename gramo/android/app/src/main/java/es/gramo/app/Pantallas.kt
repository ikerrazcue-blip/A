package es.gramo.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ES = Locale.forLanguageTag("es-ES")
private fun LocalDate.como(f: String) = format(DateTimeFormatter.ofPattern(f, ES)).replaceFirstChar { it.uppercase() }
class Puertas(val voz: () -> Unit, val pararVoz: () -> Unit, val elegirModelo: () -> Unit)

@Composable fun Raiz(g: Gramo, p: Puertas) = Tema {
    BackHandler(g.pantalla != Pantalla.HOY && g.perfil.listo) { g.atras() }
    Box(Modifier.fillMaxSize().background(Co.fondo)) {
        AnimatedContent(g.pantalla, transitionSpec = {
            val subir = targetState == Pantalla.ANOTAR; val bajar = initialState == Pantalla.ANOTAR; val s = spring<androidx.compose.ui.unit.IntOffset>(.9f, 420f)
            when { subir -> slideInVertically(s) { it } togetherWith fadeOut(tween(200)); bajar -> (fadeIn(tween(200)) togetherWith slideOutVertically(s) { it }).apply { targetContentZIndex = -1f }
                targetState.ordinal <= 2 && initialState.ordinal <= 2 -> { val d = if (targetState.ordinal > initialState.ordinal) 1 else -1; (slideInHorizontally(s) { it / 5 * d } + fadeIn(tween(180))) togetherWith (slideOutHorizontally(s) { -it / 5 * d } + fadeOut(tween(120))) }
                targetState.ordinal > 2 -> (slideInHorizontally(s) { it / 3 } + fadeIn()) togetherWith fadeOut(tween(120)); else -> fadeIn() togetherWith (slideOutHorizontally(s) { it / 3 } + fadeOut(tween(160))) }
        }, label = "pantalla") { when (it) { Pantalla.HOY -> Hoy(g); Pantalla.PROGRESO -> Progreso(g); Pantalla.COACH -> ChatCoach(g, p); Pantalla.ANOTAR -> Anotar(g, p); Pantalla.MENU -> Menu(g); Pantalla.AJUSTES -> Ajustes(g, p); Pantalla.DATOS -> Inicio(g, p) } }
        val teclado = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        AnimatedVisibility(g.pantalla.ordinal <= 2 && !(teclado && g.pantalla == Pantalla.COACH), Modifier.align(Alignment.BottomCenter), slideInVertically { it } + fadeIn(), slideOutVertically { it } + fadeOut()) { Navegacion(g) }
        AvisoAbajo(g, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable private fun Navegacion(g: Gramo) = Box(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp).fillMaxWidth().height(80.dp).clip(CircleShape).background(Co.sup).border(1.dp, Co.linea, CircleShape).padding(8.dp)) {
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        @Composable fun sitio(pa: Pantalla, i: Ico, t: String) { val on = g.pantalla == pa; val f by animateColorAsState(if (on) Co.elev else Color.Transparent, tween(220), label = ""); val e by animateFloatAsState(if (on) 1f else .94f, spring(.45f, 500f), label = "")
            Surface({ if (!on) { g.tacto("muesca", .6f); g.ir(pa) } }, Modifier.weight(1f).fillMaxHeight().semantics { role = Role.Tab; selected = on }, shape = CircleShape, color = f, contentColor = if (on) Co.texto else Co.t2) {
                Column(Modifier.fillMaxSize().graphicsLayerEscala(e), Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Icono(i); Text(t, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1) } } }
        sitio(Pantalla.HOY, Ico.DIARIO, "Diario"); sitio(Pantalla.PROGRESO, Ico.BARRAS, "Progreso"); sitio(Pantalla.COACH, Ico.CHARLA, "Coach")
        Spacer(Modifier.width(4.dp))
        FilledIconButton({ g.tacto("clic"); g.anotar() }, Modifier.size(64.dp).semantics { contentDescription = "Anotar comida" }, colors = IconButtonDefaults.filledIconButtonColors(Co.ama, Co.sobre)) { Icono(Ico.MAS, 28.dp, grosor = 2.5f) }
    } }
private fun Modifier.graphicsLayerEscala(e: Float) = graphicsLayer { scaleX = e; scaleY = e }

@Composable private fun AvisoAbajo(g: Gramo, m: Modifier) { var visto by remember { mutableStateOf<Aviso?>(null) }; val a = g.aviso; if (a != null) visto = a
    LaunchedEffect(a) { if (a != null) { delay(6000); g.aviso = null } }
    val sobre = if (g.pantalla == Pantalla.ANOTAR) 190.dp else if (g.pantalla == Pantalla.COACH) 190.dp else if (g.pantalla.ordinal <= 2) 108.dp else 20.dp
    AnimatedVisibility(a != null, m.navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = sobre), slideInVertically { it / 2 } + fadeIn(), slideOutVertically { it / 2 } + fadeOut()) { val v = visto ?: return@AnimatedVisibility
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Co.texto).heightIn(min = 60.dp).padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(v.texto, Modifier.weight(1f), color = Co.fondo); v.deshacer?.let { u -> Button({ u(); g.aviso = null }, colors = ButtonDefaults.buttonColors(Co.fondo, Co.texto)) { Text("Deshacer") } } } } }

@Composable private fun Lista(abajo: Dp = 120.dp, hijo: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(top = 16.dp, bottom = abajo), Arrangement.spacedBy(12.dp), content = hijo)
@Composable private fun Cabecera(t: String, cerrar: () -> Unit) = Fila { Text(t, style = Titulo, modifier = Modifier.semantics { heading() }); Redondo(Ico.CERRAR, "Cerrar", clic = cerrar) }
@OptIn(ExperimentalMaterial3Api::class) @Composable fun Hoja(cerrar: () -> Unit, hijo: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(cerrar, sheetState = rememberModalBottomSheetState(true), containerColor = Co.sup, contentColor = Co.texto) { Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(), Arrangement.spacedBy(16.dp), content = hijo) }
private fun origen(s: String) = when { s.startsWith("USDA") -> "USDA"; s.startsWith("Receta") -> "Receta USDA"; s.startsWith("Calculado") -> "Por ingredientes"; s.startsWith("Open") -> "Open Food Facts"; s.startsWith("Aprox") -> "Valor aproximado"; else -> "Tuyo" }

/* ======================= DIARIO ======================= */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable fun Hoy(g: Gramo) { val d = g.dia; val t = d.total; val o = g.meta; var calendario by remember { mutableStateOf(false) }; var abierta by rememberSaveable { mutableIntStateOf(-1) }; var editar by remember { mutableStateOf<Entrada?>(null) }; var guardarSet by remember { mutableIntStateOf(-1) }
    Lista {
        Fila { Row(Modifier.weight(1f).clip(CircleShape).clickable(onClickLabel = "Elegir día") { calendario = true }, verticalAlignment = Alignment.CenterVertically) { Text(g.fecha.como("EEEE d"), style = Titulo); Spacer(Modifier.width(6.dp)); Icono(Ico.ABAJO, 20.dp, Co.t2) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Redondo(Ico.MENU, "Proponer menú") { if (g.menu.isEmpty()) g.nuevoMenu(); g.ir(Pantalla.MENU) }; Redondo(Ico.EDITAR, "Objetivo y ajustes") { g.ir(Pantalla.AJUSTES) } } }
        Semana(g)
        Tarjeta { Row(verticalAlignment = Alignment.Bottom) { val k by animateFloatAsState(t.k.toFloat(), tween(500), label = ""); Text(n0(k.toDouble()), style = cifra(64), modifier = Modifier.testTag("total-dia")); Text(" kcal", fontSize = 18.sp, modifier = Modifier.padding(bottom = 6.dp)) }
            ReglaZona(t.k, o.lo.toDouble(), o.hi.toDouble(), o.k * 1.25, "${n0(t.k)} kcal, zona de ${o.lo} a ${o.hi}")
            val en = o.en(t.k); Fila { Text(if (en) "En zona" else if (t.k > o.hi) "${n0(t.k - o.hi)} por encima" else "Quedan ${n0(o.k - t.k)}", color = if (en) Co.ama else Co.texto, fontWeight = if (en) FontWeight.SemiBold else null); Text("Zona ${n0(o.lo.toDouble())} a ${n0(o.hi.toDouble())}", color = Co.t2) }
            HorizontalDivider(color = Co.linea)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { for ((n, x, m, c) in listOf(Cuatro("Proteína", t.p, o.p, Co.p), Cuatro("Carbos", t.c, o.c, Co.c), Cuatro("Grasa", t.f, o.f, Co.g))) Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) { Text(n, style = Nota); Row(verticalAlignment = Alignment.Bottom) { Text(n0(x), style = cifra(20)); Text(" / ${n0(m)} g", style = Nota, maxLines = 1) }; Barra((x / m).toFloat(), c) } } }
        COMIDAS.forEachIndexed { m, n -> val a = d.items.filter { it.meal == m }; val ab = abierta == m && a.isNotEmpty()
            Tarjeta(pad = 18.dp, hueco = 0.dp, m = Modifier.animateContentSize(spring(.85f, 500f))) { val ayer = g.almacen.dia(g.fecha.minusDays(1)).items.filter { it.meal == m }
                Fila { Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(a.isNotEmpty(), onClickLabel = if (ab) "Cerrar" else "Ver") { abierta = if (ab) -1 else m }) { Text(n, style = Sub); Text(if (a.isEmpty()) "Sin anotar" else a.joinToString(", ") { it.n }, style = Nota, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { if (a.isEmpty() && ayer.isNotEmpty()) Boton("Como ayer") { g.poner(ayer, m, "$n copiada de ayer") }; if (a.isNotEmpty()) Text(n0(a.sumOf { it.nut.k }), style = cifra(24)); if (a.isEmpty() || ab) Redondo(Ico.MAS, "Añadir a $n") { g.anotar(m) } } }
                if (ab) { Spacer(Modifier.height(10.dp)); for (e in a) { HorizontalDivider(color = Co.linea); Fila(Modifier.clickable { editar = e }.padding(vertical = 12.dp)) { Column(Modifier.weight(1f)) { Text(e.n, style = Fuerte); Text("${n1(e.g)} g · ${n0(e.nut.p)} P · ${n0(e.nut.c)} C · ${n0(e.nut.f)} G", style = Nota) }; Text(n0(e.nut.k), style = cifra(22)) } }
                    if (a.size > 1) Boton("Guardar como comida habitual", Modifier.fillMaxWidth()) { guardarSet = m } } } }
        Agua(g, d); Numeros(g, d); Suplementos(g, d)
        Tarjeta { Text("Nota", style = Sub); var n by remember(g.fecha) { mutableStateOf(d.nota) }; Campo(n, "Cómo te has sentido", lineas = 2) { n = it.take(4000); g.cambiarDia { x -> x.copy(nota = n) } } }
    }
    if (calendario) { val s = rememberDatePickerState(g.fecha.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()); DatePickerDialog({ calendario = false }, { TextButton({ s.selectedDateMillis?.let { g.fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; calendario = false }) { Text("Ir") } }) { DatePicker(s) } }
    editar?.let { e -> EditarEntrada(g, e) { editar = null } }
    if (guardarSet >= 0) { val m = guardarSet; var n by remember { mutableStateOf(COMIDAS[m] + " habitual") }; Hoja({ guardarSet = -1 }) { Text("Guardar comida", style = Sub); Campo(n, "Nombre") { n = it }; Boton("Guardar", Modifier.fillMaxWidth(), true, n.isNotBlank()) { g.cambiarPerfil { p -> p.copy(sets = p.sets.filter { it.n != n } + Conjunto(n.trim(), d.items.filter { it.meal == m })) }; guardarSet = -1; g.aviso = Aviso("Comida guardada") } } }
}
private data class Cuatro(val a: String, val b: Double, val c: Double, val d: Color)

@Composable private fun Semana(g: Gramo) { val lunes = g.fecha.minusDays(g.fecha.dayOfWeek.value - 1L); val hoy = LocalDate.now()
    Row(Modifier.fillMaxWidth()) { for (i in 0L..6) { val x = lunes.plusDays(i); val sel = x == g.fecha; val k = g.almacen.dia(x).total.k; val f by animateColorAsState(if (sel) Co.texto else Color.Transparent, label = "")
        Surface({ g.tacto("muesca", .4f); g.fecha = x }, Modifier.weight(1f).height(76.dp).semantics { selected = sel; contentDescription = x.como("EEEE d 'de' MMMM") + if (k > 0 && x < hoy) if (g.meta.en(k)) ", en zona" else ", fuera de zona" else "" }, shape = CircleShape, color = f, contentColor = if (sel) Co.fondo else if (x > hoy) Co.t2 else Co.texto) {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Text("LMXJVSD"[i.toInt()].toString(), fontSize = 14.sp, color = if (sel) Co.fondo else Co.t2); Text("${x.dayOfMonth}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.size(8.dp).then(if (sel || k == 0.0 || x >= hoy) Modifier else if (g.meta.en(k)) Modifier.background(Co.ama, CircleShape) else Modifier.border(2.dp, Co.t2, CircleShape))) } } } } }

@Composable private fun EditarEntrada(g: Gramo, e: Entrada, cerrar: () -> Unit) { var gr by remember { mutableDoubleStateOf(e.g) }; val fav = g.perfil.favs.any { it.n == e.n }
    Hoja(cerrar) { Fila { Column(Modifier.weight(1f)) { Text(e.n, style = Sub); Text(e.s, style = Nota) }; Redondo(Ico.ESTRELLA, if (fav) "Quitar de favoritos" else "Añadir a favoritos", color = if (fav) Co.ama else Co.texto) { g.tacto("clic"); g.favorito(e) } }
        Gramos(g, gr) { gr = it }; Text("${n0(e.v.k * gr / 100)} kcal", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Co.t2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Borrar", Modifier.weight(1f), color = Co.error) { cerrar(); g.conDeshacer("Quitado") { d -> d.copy(items = d.items.filter { it.id != e.id }) } }; Boton("Guardar", Modifier.weight(1f), true) { g.cambiarDia { d -> d.copy(items = d.items.map { if (it.id == e.id) it.copy(g = gr) else it }) }; cerrar() } } } }

/** Gramos con la regla: de 5 en 5, hasta 1.000. */
@Composable private fun Gramos(g: Gramo, v: Double, cambia: (Double) -> Unit) = Medidor(v, "g", 0.0..1000.0, 5.0, 10, "Gramos", g::tacto, cambia = cambia)

@Composable private fun Agua(g: Gramo, d: Dia) = Tarjeta { val meta = g.perfil.agua; val n = (meta * 4).toInt().coerceIn(1, 20)
    Fila { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icono(Ico.AGUA, color = Co.agua); Text("Agua", style = Sub) }; Text("de ${n1(meta)} L", color = Co.t2) }
    Fila { Row(verticalAlignment = Alignment.Bottom) { Text(NumUna(d.agua / 1000.0), style = cifra(40)); Text(" L") }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Pulsador(Ico.MENOS, "Quitar un vaso", g::tacto, d.agua > 0) { g.cambiarDia { it.copy(agua = maxOf(0, it.agua - 250)) } }; Pulsador(Ico.MAS, "Añadir un vaso de 250 ml", g::tacto, color = Co.agua) { g.cambiarDia { it.copy(agua = it.agua + 250) } } } }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (i in 0 until n) { val c by animateColorAsState(if (i < d.agua / 250) Co.agua else Co.elev, label = ""); Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(8.dp)).background(c)) } } }
private fun NumUna(x: Double) = java.text.NumberFormat.getNumberInstance(ES).apply { maximumFractionDigits = 2 }.format(x)

@Composable private fun Numeros(g: Gramo, d: Dia) { var cual by remember { mutableIntStateOf(0) }
    Tarjeta(Modifier.clickable(onClickLabel = "Cambiar pasos") { cual = 1 }) { Fila { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icono(Ico.PASOS); Text("Pasos", style = Sub) }; Row(verticalAlignment = Alignment.Bottom) { Text(n0(d.pasos.toDouble()), style = cifra(26)); Text(" / ${n0(g.perfil.pasos.toDouble())}", color = Co.t2) } }; Barra(d.pasos / g.perfil.pasos.coerceAtLeast(1).toFloat(), Co.texto, 10.dp) }
    Tarjeta(Modifier.clickable(onClickLabel = "Cambiar ejercicio") { cual = 2 }) { Fila { Column { Text("Ejercicio", style = Sub); Text("Se anota; no cambia tu zona", style = Nota) }; Row(verticalAlignment = Alignment.Bottom) { Text(n0(d.ejer.toDouble()), style = cifra(26)); Text(" kcal", color = Co.t2) } } }
    if (cual > 0) { val pasos = cual == 1; var v by remember { mutableDoubleStateOf((if (pasos) d.pasos else d.ejer).toDouble()) }; Hoja({ cual = 0 }) { Text(if (pasos) "Pasos de hoy" else "Ejercicio de hoy", style = Sub)
        if (pasos) Medidor(v, "pasos", 0.0..40000.0, 250.0, 4, "Pasos", g::tacto) { v = it } else Medidor(v, "kcal", 0.0..2500.0, 10.0, 10, "Ejercicio", g::tacto) { v = it }
        Boton("Guardar", Modifier.fillMaxWidth(), true) { g.cambiarDia { if (pasos) it.copy(pasos = v.toInt()) else it.copy(ejer = v.toInt()) }; cual = 0 } } } }

@OptIn(ExperimentalLayoutApi::class) @Composable private fun Suplementos(g: Gramo, d: Dia) = Tarjeta { var nuevo by remember { mutableStateOf("") }; Text("Suplementos", style = Sub)
    if (g.perfil.supl.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (s in g.perfil.supl) Row(verticalAlignment = Alignment.CenterVertically) { Ficha(s, s in d.supl) { g.tacto("clic"); g.cambiarDia { it.copy(supl = if (s in it.supl) it.supl - s else it.supl + s) } }; Redondo(Ico.CERRAR, "Borrar $s", fondo = Color.Transparent, color = Co.t2) { g.cambiarPerfil { it.copy(supl = it.supl - s) } } } }
    Row(Modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Campo(nuevo, "Ej.: creatina", Modifier.weight(1f)) { nuevo = it }; Redondo(Ico.MAS, "Añadir suplemento") { val n = nuevo.trim(); if (n.isNotEmpty() && n !in g.perfil.supl) g.cambiarPerfil { it.copy(supl = it.supl + n) }; nuevo = "" } } }

/* ======================= ANOTAR ======================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Anotar(g: Gramo, p: Puertas) { var editar by remember { mutableStateOf<String?>(null) }; var buscarPara by remember { mutableStateOf<String?>(null) }; val foco = LocalFocusManager.current; val fr = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(Co.fondo).statusBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(12.dp)) {
            Cabecera("Anotar") { g.atras() }
            Comidas(g, g.comida, g::elegirComida)
            OutlinedTextField(g.texto, g::escribir, Modifier.fillMaxWidth().focusRequester(fr).testTag("texto"), placeholder = { Text("Cuéntalo como quieras: un café con leche en un vaso normal y dos tostadas con aceite", color = Co.t2, fontSize = 18.sp) }, textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, lineHeight = 25.sp), minLines = 3, shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), trailingIcon = if (g.texto.isEmpty()) null else ({ Redondo(Ico.CERRAR, "Vaciar", fondo = Color.Transparent, color = Co.t2) { val t = g.texto; g.vaciar(); g.aviso = Aviso("Borrado") { g.escribir(t) } } }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Co.texto, unfocusedBorderColor = Co.borde, cursorColor = Co.ama, focusedContainerColor = Co.sup, unfocusedContainerColor = Co.sup))
            g.ayudaVoz?.let { Text(it, style = Nota) }
            if (!g.conIa) AvisoIa(g, p)
            AnimatedVisibility(g.leyendo) { Leyendo() }
            if (!g.leyendo && g.items.isNotEmpty()) Tarjeta(Modifier.animateContentSize(), pad = 0.dp, hueco = 0.dp) { g.items.forEachIndexed { i, x -> if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = Co.linea); Renglon(g, x, { foco.clearFocus(); editar = x.id }) { foco.clearFocus(); buscarPara = x.id } } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Buscar en la tabla") { foco.clearFocus(); buscarPara = "" } }
            if (g.texto.isBlank() && g.items.isEmpty()) Rapidos(g)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp, 32.dp)).background(Co.sup).padding(20.dp).navigationBarsPadding(), Arrangement.spacedBy(16.dp)) { val kcal = g.listos.sumOf { it.food!!.en(it.g).k }; val sin = g.items.count { it.food == null }
            Fila { Text(if (g.escuchando) "Te escucho…" else if (g.leyendo) "Leyendo…" else if (g.calculando != null) "Calculando un plato…" else if (sin > 0) (if (sin == 1) "Uno sin valores: no suma" else "$sin sin valores: no suman") else if (g.items.isEmpty()) "Escribe o dicta" else "Todo listo", Modifier.weight(1f), color = Co.t2); Row(verticalAlignment = Alignment.Bottom) { Text(n0(kcal), style = cifra(40), modifier = Modifier.testTag("kcal")); Text(" kcal") } }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { val on = g.escuchando; val late by rememberInfiniteTransition(label = "").animateFloat(1f, 1.08f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "")
                FilledIconButton({ g.tacto("clic"); if (on) p.pararVoz() else { g.empiezaVoz(); foco.clearFocus(); p.voz() } }, Modifier.size(60.dp).graphicsLayerEscala(if (on) late else 1f).semantics { contentDescription = if (on) "Parar de dictar" else "Dictar" }, colors = IconButtonDefaults.filledIconButtonColors(if (on) Co.ama else Co.elev, if (on) Co.sobre else Co.texto)) { Icono(if (on) Ico.ONDA else Ico.MICRO, 26.dp) }
                val t = if (g.listos.any { it.meal != g.comida }) "Guardar todo" else "Guardar " + COMIDAS[g.comida].lowercase(); val fin = { foco.clearFocus(); g.guardar() }
                if (g.perfil.fisico) Palanca(t, g.puedeGuardar, g::tacto, Modifier.weight(1f), fin) else Boton(t, Modifier.weight(1f), true, g.puedeGuardar, 60.dp, clic = fin) } }
    }
    editar?.let { id -> g.items.find { it.id == id }?.let { EditarItem(g, it, { editar = null }) { editar = null; buscarPara = id } } }
    buscarPara?.let { id -> Buscar(g, id.ifEmpty { null }) { buscarPara = null } }
}

@Composable private fun Comidas(g: Gramo, sel: Int, elige: (Int) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { COMIDAS.forEachIndexed { i, n ->
    Surface({ g.tacto("muesca", .5f); elige(i) }, Modifier.weight(if (n.length > 7) 1.25f else 1f).height(48.dp).semantics { selected = sel == i }, shape = CircleShape, color = if (sel == i) Co.texto else Co.elev, contentColor = if (sel == i) Co.fondo else Co.texto) { Box(contentAlignment = Alignment.Center) { Text(n, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) } } } }

@Composable private fun Leyendo() { val a by rememberInfiniteTransition(label = "").animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "")
    Tarjeta { repeat(2) { f -> Canvas(Modifier.fillMaxWidth(if (f == 0) 1f else .6f).height(18.dp)) { val n = if (f == 0) 24 else 14; val paso = size.width / n; for (i in 0 until n) { val q = 1 - kotlin.math.abs(i / n.toFloat() - a) * 3; drawRoundRect(androidx.compose.ui.graphics.lerp(Co.elev, Co.ama, q.coerceIn(0f, 1f)), androidx.compose.ui.geometry.Offset(i * paso, 0f), androidx.compose.ui.geometry.Size(paso * .55f, size.height), androidx.compose.ui.geometry.CornerRadius(4f)) } } } } }

@Composable private fun Renglon(g: Gramo, x: Item, editar: () -> Unit, buscar: () -> Unit) { val f = x.food; val donde = if (x.meal != g.comida) COMIDAS[x.meal] + " · " else ""
    Column(Modifier.clickable { if (f != null) editar() else buscar() }.padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
        Fila { Column(Modifier.weight(1f)) { Text(x.dicho.replaceFirstChar { it.uppercase() }, style = Fuerte); Text(if (f != null) donde + (if (x.cuenta.isEmpty()) "" else x.cuenta + " · ") + "${n1(x.g)} g · ${x.aviso.ifEmpty { origen(f.s) }}" else if (g.calculando == x.id) "$donde${n1(x.g)} g · Calculando por ingredientes…" else "$donde${n1(x.g)} g · No tengo sus valores", style = Nota) }; Spacer(Modifier.width(12.dp)); Text(if (f != null) n0(f.en(x.g).k) else "–", style = cifra(22)) }
        if (f == null && g.calculando == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Buscar o crear", clic = buscar); Boton("Quitar", color = Co.error) { g.quitar(x.id) } } } }

@OptIn(ExperimentalLayoutApi::class) @Composable private fun EditarItem(g: Gramo, x: Item, cerrar: () -> Unit, cambiarPor: () -> Unit) { val f = x.food ?: return; val otros = if (f.g.isEmpty()) emptyList() else g.tabla.base.filter { it.g == f.g && it != f }.take(6)
    Hoja(cerrar) { Column { Text(f.n, style = Sub); Text(f.s, style = Nota) }
        Gramos(g, x.g) { v -> g.cambiar(x.id) { it.copy(g = v, manual = true, cuenta = "") } }; Text("${n0(f.en(x.g).k)} kcal", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Co.t2)
        Comidas(g, x.meal) { m -> g.cambiar(x.id) { it.copy(meal = m, manual = true) } }
        if (otros.isNotEmpty()) { Text("¿Era otro?", style = Fuerte); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (o in otros) Ficha(o.n, false, extra = n0(o.v.k)) { g.cambiar(x.id) { it.copy(dicho = it.dicho, food = o, aviso = o.n, manual = true) } } } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Quitar", Modifier.weight(1f), color = Co.error) { cerrar(); g.quitar(x.id) }; Boton("Cambiar", Modifier.weight(1f), clic = cambiarPor); Boton("Hecho", Modifier.weight(1f), true, clic = cerrar) } } }

@Composable private fun Buscar(g: Gramo, para: String?, cerrar: () -> Unit) { val it0 = g.items.find { it.id == para }; var q by remember { mutableStateOf(it0?.takeIf { it.food == null }?.dicho ?: "") }; var marcas by remember { mutableStateOf<List<Alimento>?>(null) }; var estado by remember { mutableStateOf("") }; var crear by remember { mutableStateOf<Alimento?>(null) }; val cs = rememberCoroutineScope()
    fun usar(f: Alimento) { if (para != null) g.cambiar(para) { it.copy(food = f, aviso = if (clave(f.n) == clave(it.dicho)) "" else f.n, manual = true) } else g.añadir(f); cerrar() }
    Hoja(cerrar) { crear?.let { c -> Crear(g, c, para) { cerrar() }; return@Hoja }
        Text("Buscar alimento", style = Sub); Campo(q, "Ej.: garbanzos") { q = it; marcas = null; estado = "" }
        LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { items(marcas ?: g.tabla.filtrar(q).take(40)) { f -> Surface({ if (marcas != null) g.crear(f, null); usar(f) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Co.elev, contentColor = Co.texto) { Fila(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) { Column(Modifier.weight(1f)) { Text(f.n, style = Fuerte); Text(origen(f.s), style = Nota) }; Text("${n0(f.v.k)} /100 g", style = Nota) } } } }
        if (estado.isNotEmpty()) Text(estado, style = Nota)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Productos de marca", Modifier.weight(1.4f), activo = q.length > 2 && estado != "Buscando…") { estado = "Buscando…"; cs.launch { val r = g.productos(q); marcas = r?.takeIf { it.isNotEmpty() }; estado = if (r == null) "Sin conexión con Open Food Facts." else if (r.isEmpty()) "Ningún producto con ese nombre." else "Datos de Open Food Facts" } }; Boton("Crear", Modifier.weight(1f)) { crear = Alimento(q, if (q.isBlank()) emptyList() else listOf(q), Nut()) } } } }

@Composable private fun Crear(g: Gramo, c: Alimento, para: String?, fin: () -> Unit) { var n by remember { mutableStateOf(c.n.replaceFirstChar { it.uppercase() }) }; val v = remember { mutableStateListOf("", "", "", "") }; var mal by remember { mutableStateOf(false) }
    Text("Crear alimento", style = Sub); Text("Valores por 100 g, como en la etiqueta.", style = Nota); Campo(n, "Nombre") { n = it }
    for (f in listOf(0 to 1, 2 to 3)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { for (i in f.toList()) Campo(v[i], listOf("Calorías", "Proteína (g)", "Hidratos (g)", "Grasa (g)")[i], Modifier.weight(1f), true) { x -> v[i] = x } }
    if (mal) Text("Pon un nombre y valores por 100 g: como mucho 900 kcal y 100 g de cada macro.", color = Co.error)
    Boton("Guardar", Modifier.fillMaxWidth(), true) { val x = v.map { it.replace(',', '.').toDoubleOrNull() }; val ok = clave(n).isNotEmpty() && x[0] != null && x[0]!! in 0.0..900.0 && x.drop(1).all { (it ?: 0.0) in 0.0..100.0 }
        if (!ok) mal = true else { g.crear(Alimento(n.trim(), c.a, Nut(x[0]!!, x[1] ?: 0.0, x[2] ?: 0.0, x[3] ?: 0.0)), para); fin() } } }

@OptIn(ExperimentalLayoutApi::class) @Composable private fun Rapidos(g: Gramo) { val p = g.perfil; val c = g.comida
    @Composable fun grupo(t: String, hay: Boolean, hijo: @Composable () -> Unit) { if (hay) Tarjeta { Text(t, style = Sub); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { hijo() } } }
    fun uno(e: Entrada) { g.tacto("clic"); g.poner(listOf(e), c, "${e.n} en ${COMIDAS[c].lowercase()}") }; val rec = g.recientes()
    grupo("Comidas guardadas", p.sets.isNotEmpty()) { for (s in p.sets) Row(verticalAlignment = Alignment.CenterVertically) { Ficha(s.n, false, extra = n0(s.items.sumOf { it.nut.k })) { g.tacto("clic"); g.poner(s.items, c, "${s.n} en ${COMIDAS[c].lowercase()}") }; Redondo(Ico.CERRAR, "Borrar ${s.n}", fondo = Color.Transparent, color = Co.t2) { g.cambiarPerfil { it.copy(sets = it.sets - s) } } } }
    grupo("Favoritos", p.favs.isNotEmpty()) { for (e in p.favs) Ficha("${e.n}, ${n1(e.g)} g", false, extra = n0(e.nut.k)) { uno(e) } }
    grupo("Recientes", rec.isNotEmpty()) { for (e in rec) Ficha("${e.n}, ${n1(e.g)} g", false, extra = n0(e.nut.k)) { uno(e) } } }

/* ======================= IA ======================= */
@Composable private fun AvisoIa(g: Gramo, p: Puertas) = Tarjeta { val e = g.ia.estado; if (e == EstadoIa.BAJANDO || e == EstadoIa.COMPROBANDO) { Text("La IA se está preparando", style = Fuerte); EstadoDeIa(g) } else { Text("Falta la IA", style = Fuerte); Text("Sin ella solo entiendo listas sencillas, como «2 huevos, 80 g de avena».", style = Nota); EstadoDeIa(g) } }
@Composable fun EstadoDeIa(g: Gramo, p: Puertas? = null) { val ia = g.ia; Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { when (ia.estado) {
    EstadoIa.MIRANDO -> Text("Un momento…", color = Co.t2)
    EstadoIa.LISTA -> { Text("Lista. Funciona en tu móvil, sin conexión y gratis.", color = Co.t2); if (p != null) Boton("Borrar modelo", color = Co.error) { ia.borrar() } }
    EstadoIa.BAJANDO -> { Text(if (ia.pct > 0) "Descargando: ${ia.pct} %. Puedes seguir usando el móvil." else "Esperando wifi para descargar…", color = Co.t2); Barra(ia.pct / 100f, Co.ama); Boton("Cancelar") { ia.cancelar() } }
    EstadoIa.COMPROBANDO -> { Text("Comprobando el archivo…", color = Co.t2); LinearProgressIndicator(Modifier.fillMaxWidth(), Co.ama, Co.elev) }
    EstadoIa.FALTA -> { if (ia.pocaMemoria) Text("Este móvil tiene poca memoria y puede que no la aguante. Se recomiendan 6 GB.", color = Co.error); ia.error?.let { Text(it, color = Co.error) }; Boton("Descargar IA (2,5 GB, con wifi)", Modifier.fillMaxWidth(), true) { ia.descargar() }; if (p != null) Boton("Elegir archivo", Modifier.fillMaxWidth(), clic = p.elegirModelo) } } } }

/* ======================= COACH ======================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ChatCoach(g: Gramo, p: Puertas) { val c = g.coach; val foco = LocalFocusManager.current; val lista = androidx.compose.foundation.lazy.rememberLazyListState(); val ime = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    LaunchedEffect(c.mensajes.size, c.parcial.length / 40) { lista.animateScrollToItem(0) }
    Column(Modifier.fillMaxSize().background(Co.fondo).statusBarsPadding().imePadding().padding(horizontal = 20.dp)) {
        Fila(Modifier.padding(top = 16.dp, bottom = 12.dp).heightIn(min = 48.dp)) { Text("Coach", style = Titulo, modifier = Modifier.semantics { heading() }); if (c.mensajes.isNotEmpty()) Redondo(Ico.BORRAR, "Borrar la conversación") { c.borrar() } }
        if (!g.conIa) { Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 120.dp), Arrangement.spacedBy(12.dp)) { Tarjeta { Text("El coach necesita la IA", style = Sub); Text("Habla contigo dentro del móvil, sin conexión, y ve tu diario, tu peso y tu objetivo.", color = Co.t2); EstadoDeIa(g) } }; return@Column }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), lista, reverseLayout = true, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (c.pensando) item("ahora") { if (c.parcial.isBlank()) Box(Modifier.fillMaxWidth(.5f)) { Leyendo() } else Globo(Mensaje(false, c.parcial)) {} }
            items(c.mensajes.asReversed(), { it.id }) { m -> Globo(m, { i -> g.tacto("tope"); c.usar(m, i) }) { h -> g.tacto("muelle"); c.deshacer(m, h) } }
            if (c.mensajes.isEmpty()) item("inicio") { Tarjeta { Text("Pregúntame lo que quieras de tu comida", style = Sub); Text("Veo tu diario y puedo apuntar, cambiar o quitar cosas si me lo pides.", color = Co.t2)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (t in listOf("¿Qué ceno hoy?", "¿Cómo voy esta semana?", "¿Voy bien de proteína?", "Apunta un café con leche")) Ficha(t, false) { g.tacto("clic"); c.enviar(t) } } } }
        }
        g.ayudaVoz?.let { Text(it, style = Nota) }
        Row(Modifier.padding(top = 8.dp, bottom = if (ime) 12.dp else 0.dp).then(if (ime) Modifier else Modifier.navigationBarsPadding().padding(bottom = 108.dp)), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            OutlinedTextField(c.pregunta, { c.pregunta = it }, Modifier.weight(1f).testTag("pregunta"), placeholder = { Text("Pregunta o pide algo", color = Co.t2) }, maxLines = 4, shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Send), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { foco.clearFocus(); c.enviar() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Co.texto, unfocusedBorderColor = Co.borde, cursorColor = Co.ama, focusedContainerColor = Co.sup, unfocusedContainerColor = Co.sup))
            val vacio = c.pregunta.isBlank()
            when { c.pensando -> Redondo(Ico.CERRAR, "Parar", tam = 56.dp) { c.parar() }
                g.escuchando -> Redondo(Ico.ONDA, "Parar de dictar", fondo = Co.ama, color = Co.sobre, tam = 56.dp, clic = p.pararVoz)
                vacio -> Redondo(Ico.MICRO, "Dictar", tam = 56.dp) { g.tacto("clic"); g.empiezaVoz(); foco.clearFocus(); p.voz() }
                else -> Redondo(Ico.ENVIAR, "Enviar", fondo = Co.ama, color = Co.sobre, tam = 56.dp) { g.tacto("clic"); foco.clearFocus(); c.enviar() } } } } }
@Composable private fun Globo(m: Mensaje, usar: (Idea) -> Unit = {}, deshacer: (Hecho) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), if (m.mio) Alignment.End else Alignment.Start) {
    if (m.texto.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer { Text(m.texto, Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(24.dp)).background(if (m.mio) Co.texto else Co.sup).padding(horizontal = 18.dp, vertical = 12.dp), color = if (m.mio) Co.fondo else Co.texto) }
    for (i in m.ideas) Tarjeta(pad = 18.dp, hueco = 10.dp) { Fila { Text(i.texto.replaceFirstChar { it.uppercase() }, Modifier.weight(1f)); Spacer(Modifier.width(12.dp)); Text(n0(i.nut.k), style = cifra(24)) }; Fila { Text("${n0(i.nut.p)} g de proteína", style = Nota); Boton("Añadir a ${COMIDAS[i.meal].lowercase()}") { usar(i) } } }
    for (h in m.hechos) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).border(1.dp, Co.linea, RoundedCornerShape(24.dp)).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { if (h.deshacer != null) Icono(Ico.LISTO, 20.dp, Co.ama); Text(h.texto, Modifier.weight(1f)); if (h.deshacer != null) Boton("Deshacer") { deshacer(h) } } }

/* ======================= PROGRESO ======================= */
@Composable fun Progreso(g: Gramo) { val o = g.meta; val hoy = LocalDate.now(); val lunes = g.fecha.minusDays(g.fecha.dayOfWeek.value - 1L); val s = (0L..6).map { lunes.plusDays(it).let { x -> x to g.almacen.dia(x).total } }; val pas = s.filter { it.second.k > 0 && it.first < hoy }; var pesar by remember { mutableStateOf(false) }; var zonaPeso by remember { mutableStateOf(false) }; val p = g.perfil
    Lista { Text("Progreso", style = Titulo)
        Tarjeta { Fila { Text(if (s.any { it.first == hoy }) "Esta semana" else "Semana del " + lunes.como("d 'de' MMMM"), style = Sub); if (pas.isNotEmpty()) Text("${pas.count { o.en(it.second.k) }} de ${pas.size} en zona", color = Co.ama, fontWeight = FontWeight.SemiBold) }
            val mx = maxOf(o.k * 1.25, s.maxOf { it.second.k }); val sube by animateFloatAsState(1f, tween(500), label = "")
            Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = s.joinToString { it.first.como("EEEE") + " ${n0(it.second.k)} kcal" } }) { val y = { k: Double -> (size.height * (1 - k / mx)).toFloat() }
                val hu = 10.dp.toPx(); val w = (size.width - 6 * hu) / 7
                drawRoundRect(Co.zona, androidx.compose.ui.geometry.Offset(0f, y(o.hi.toDouble())), androidx.compose.ui.geometry.Size(size.width, y(o.lo.toDouble()) - y(o.hi.toDouble())), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))
                s.forEachIndexed { i, (d, t) -> val h = maxOf(12.dp.toPx(), (size.height * t.k / mx).toFloat() * sube); drawRoundRect(if (t.k == 0.0) Co.elev else if (d == hoy) Co.texto else if (o.en(t.k)) Co.ama else Co.borde, androidx.compose.ui.geometry.Offset(i * (w + hu), size.height - h), androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())) } }
            Row { s.forEachIndexed { i, (d, _) -> Text("LMXJVSD"[i].toString(), Modifier.weight(1f), textAlign = TextAlign.Center, color = if (d == hoy) Co.texto else Co.t2, fontWeight = if (d == hoy) FontWeight.SemiBold else null) } }; Text("Zona de ${n0(o.lo.toDouble())} a ${n0(o.hi.toDouble())} kcal", style = Nota) }
        Tarjeta { val ks = p.kgs.toSortedMap().entries.reversed(); Fila { Column { Text("Peso", style = Sub); Text(if (p.meta < 0) "Perder grasa" else if (p.meta > 0) "Ganar músculo" else "Mantener", style = Nota) }; Boton("Pesarme") { pesar = true } }
            Row(verticalAlignment = Alignment.Bottom) { Text(n1(p.peso), style = cifra(64)); Text(" kg", fontSize = 18.sp, modifier = Modifier.padding(bottom = 6.dp)) }
            if (p.pmax > p.pmin && p.pmin > 0) { val an = p.pmax - p.pmin; val desde = p.pmin - an * .7; val max = an * 2.4; Canvas(Modifier.fillMaxWidth().height(52.dp).semantics { contentDescription = "${n1(p.peso)} kg, zona de ${n1(p.pmin)} a ${n1(p.pmax)}" }) { val paso = size.width / 30; val aqui = (((p.peso - desde) / max) * 30).toInt().coerceIn(0, 29); for (i in 0 until 30) { val x = desde + (i + .5) * max / 30; val z = x in p.pmin..p.pmax; val h = if (z || i == aqui) size.height else size.height * .58f; drawRoundRect(if (i == aqui) Co.texto else if (z) Co.ama else Co.elev, androidx.compose.ui.geometry.Offset(i * paso, (size.height - h) / 2), androidx.compose.ui.geometry.Size(paso * .58f, h), androidx.compose.ui.geometry.CornerRadius(paso * .29f)) } }; Text("Tu zona: de ${n1(p.pmin)} a ${n1(p.pmax)} kg", style = Nota) }
            Boton(if (p.pmax > p.pmin) "Cambiar mi zona de peso" else "Elegir mi zona de peso", Modifier.fillMaxWidth()) { zonaPeso = true }
            ks.take(10).forEachIndexed { i, (d, k) -> HorizontalDivider(color = Co.linea); Fila { Text(LocalDate.parse(d).como("d 'de' MMMM")); Row(verticalAlignment = Alignment.CenterVertically) { ks.getOrNull(i + 1)?.let { Text((if (k > it.value) "+" else "") + n1(k - it.value) + "   ", style = Nota) }; Text("${n1(k)} kg", style = Fuerte); Redondo(Ico.BORRAR, "Borrar peso", fondo = Color.Transparent, color = Co.t2) { val a = p.kgs; g.cambiarPerfil { it.copy(kgs = it.kgs - d) }; g.aviso = Aviso("Peso borrado") { g.cambiarPerfil { it.copy(kgs = a) } } } } } } }
        var d = if (g.almacen.dia(hoy).items.isEmpty()) hoy.minusDays(1) else hoy; var n = 0; while (g.almacen.dia(d).items.isNotEmpty()) { n++; d = d.minusDays(1) }
        Tarjeta { Text("Constancia", style = Sub); Row(verticalAlignment = Alignment.Bottom) { Text("$n", style = cifra(40)); Text(if (n == 1) " día seguido" else " días seguidos") }; if (pas.isNotEmpty()) Text("Proteína cumplida ${pas.count { it.second.p >= o.p * .9 }} de ${pas.size} días esta semana", style = Nota) } }
    if (pesar) { var k by remember { mutableDoubleStateOf(p.peso) }; Hoja({ pesar = false }) { Text("Pesarme", style = Sub); Medidor(k, "kg", 30.0..250.0, .1, 10, "Peso", g::tacto) { k = it }; Boton("Guardar", Modifier.fillMaxWidth(), true) { g.tacto("tope"); g.cambiarPerfil { it.copy(peso = k, kgs = it.kgs + (hoy.toString() to k)) }; pesar = false } } }
    if (zonaPeso) { var a by remember { mutableDoubleStateOf(if (p.pmin > 0) p.pmin else p.peso - 3) }; var b by remember { mutableDoubleStateOf(if (p.pmax > 0) p.pmax else p.peso) }; Hoja({ zonaPeso = false }) { Text("Mi zona de peso", style = Sub); Text("Desde", style = Nota); Medidor(a, "kg", 30.0..250.0, .5, 10, "Desde", g::tacto) { a = it }; Text("Hasta", style = Nota); Medidor(b, "kg", 30.0..250.0, .5, 10, "Hasta", g::tacto) { b = it }; Boton("Guardar", Modifier.fillMaxWidth(), true, b > a) { g.cambiarPerfil { it.copy(pmin = a, pmax = b) }; zonaPeso = false } } } }

/* ======================= MENÚ ======================= */
@Composable fun Menu(g: Gramo) { var no by remember { mutableStateOf(g.perfil.avoid) }
    Lista(40.dp) { Cabecera("Menú") { g.atras() }; Text("Cantidades ajustadas a tus calorías. Revisa tú los alérgenos: el filtro solo quita platos con esas palabras.", color = Co.t2)
        Campo(no, "No me pongas (ej.: atún, queso)") { no = it; g.cambiarPerfil { p -> p.copy(avoid = it) }; g.nuevoMenu() }; Boton("Proponer otro", Modifier.fillMaxWidth()) { g.tacto("clic"); g.nuevoMenu() }
        g.menu.forEachIndexed { m, a -> Tarjeta(Modifier.animateContentSize()) { Fila { Text(COMIDAS[m], style = Sub); if (a != null) Text(n0(a.sumOf { it.food!!.en(it.g).k }), style = cifra(24)) }
            if (a == null) Text("No queda ningún plato con esos filtros.", color = Co.t2) else { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { for (x in a) Fila { Text(x.food!!.n, Modifier.weight(1f)); Text("${n0(x.g)} g", color = Co.t2) } }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Añadir al diario") { g.poner(a.map { Entrada("", it.food!!.n, it.g, m, it.food.v, it.food.b, it.food.s) }, m, "Añadido a ${COMIDAS[m].lowercase()}") }; Boton("Otro") { g.nuevoMenu(m) } } } } } } }

/* ======================= AJUSTES ======================= */
@Composable fun Ajustes(g: Gramo, pu: Puertas) { val p = g.perfil; val o = g.meta; val c = LocalContext.current; var hoja by remember { mutableIntStateOf(0) }; var pegar by remember { mutableStateOf("") }; var mal by remember { mutableStateOf(false) }
    Lista(40.dp) { Cabecera("Objetivo") { g.atras() }
        Tarjeta { Row(verticalAlignment = Alignment.Bottom) { Text(n0(o.k), style = cifra(64)); Text(" kcal al día", fontSize = 18.sp, modifier = Modifier.padding(bottom = 6.dp)) }; Text("${n0(o.p)} g de proteína, ${n0(o.c)} g de carbos y ${n0(o.f)} g de grasa.", color = Co.t2); Text((if (p.kcal >= 800) "Calorías puestas a mano" else "Fórmula Mifflin-St Jeor") + if (p.edad < 18) ". Con menos de 18 años no se aplica déficit ni superávit." else ".", style = Nota)
            Boton("Cambiar mis datos", Modifier.fillMaxWidth()) { g.ir(Pantalla.DATOS) }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Calorías", Modifier.weight(1f)) { hoja = 1 }; Boton("Agua y pasos", Modifier.weight(1f)) { hoja = 2 } } }
        Tarjeta { Text("Inteligencia artificial", style = Sub); Text("Gemma 4 E2B, de Google. Lee lo que escribes; las calorías salen siempre de la tabla.", style = Nota); EstadoDeIa(g, pu) }
        Tarjeta { Text("Controles físicos", style = Sub)
            @Composable fun palanquita(t: String, s: String, on: Boolean, act: Boolean = true, f: (Boolean) -> Unit) = Fila(Modifier.clickable(act, role = Role.Switch) { f(!on) }) { Column(Modifier.weight(1f)) { Text(t, style = Fuerte); Text(s, style = Nota) }; Switch(on, null, enabled = act, colors = SwitchDefaults.colors(checkedThumbColor = Co.sobre, checkedTrackColor = Co.ama, uncheckedTrackColor = Co.elev)) }
            palanquita("Palanca y vibración", "Muescas, tope y muelle al guardar", p.fisico) { v -> g.cambiarPerfil { it.copy(fisico = v) }; g.tacto("clic") }; palanquita("Sonido", "Suena con cada muesca", p.sonido, p.fisico) { v -> g.cambiarPerfil { it.copy(sonido = v) }; g.tacto("clic") } }
        Tarjeta { Text("Mis alimentos", style = Sub); if (p.foods.isEmpty()) Text("Aún no has creado ninguno.", style = Nota); for (f in p.foods) Fila { Column(Modifier.weight(1f)) { Text(f.n, style = Fuerte); Text("${n0(f.v.k)} kcal por 100 g · ${origen(f.s)}", style = Nota) }; Redondo(Ico.BORRAR, "Borrar ${f.n}", fondo = Color.Transparent, color = Co.t2) { val a = p.foods; g.cambiarPerfil { it.copy(foods = it.foods - f) }; g.aviso = Aviso("Alimento borrado") { g.cambiarPerfil { it.copy(foods = a) } } } }; Boton("Crear alimento", Modifier.fillMaxWidth()) { hoja = 3 } }
        Tarjeta { Text("Copia de seguridad", style = Sub); Text("Tus datos están solo en este móvil.", style = Nota); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Copiar mis datos", Modifier.weight(1.3f)) { c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Gramo", g.almacen.copia())); g.aviso = Aviso("Copiado. Pégalo en una nota para guardarlo.") }; Boton("Restaurar", Modifier.weight(1f)) { hoja = 4 } } }
        Text("Datos: USDA FoodData Central (SR Legacy), a través de TempoLife (tempolife.app), CC-BY-4.0. Productos de marca: Open Food Facts, ODbL. El peso de cada ración es aproximado. Gramo orienta; no sustituye a un profesional sanitario.", style = Nota) }
    when (hoja) {
        1 -> { var k by remember { mutableDoubleStateOf(if (p.kcal >= 800) p.kcal.toDouble() else kotlin.math.round(o.k / 10) * 10) }; Hoja({ hoja = 0 }) { Text("Calorías al día", style = Sub); Medidor(k, "kcal", 800.0..5000.0, 10.0, 10, "Calorías", g::tacto) { k = it }; Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Boton("Usar la fórmula", Modifier.weight(1f)) { g.cambiarPerfil { it.copy(kcal = 0) }; hoja = 0 }; Boton("Guardar", Modifier.weight(1f), true) { g.cambiarPerfil { it.copy(kcal = k.toInt()) }; hoja = 0 } } } }
        2 -> { var a by remember { mutableDoubleStateOf(p.agua) }; var s by remember { mutableDoubleStateOf(p.pasos.toDouble()) }; Hoja({ hoja = 0 }) { Text("Agua y pasos", style = Sub); Medidor(a, "L", .5..5.0, .25, 4, "Litros", g::tacto) { a = it }; Medidor(s, "pasos", 1000.0..30000.0, 500.0, 4, "Pasos", g::tacto) { s = it }; Boton("Guardar", Modifier.fillMaxWidth(), true) { g.cambiarPerfil { it.copy(agua = a, pasos = s.toInt()) }; hoja = 0 } } }
        3 -> Hoja({ hoja = 0 }) { Crear(g, Alimento("", emptyList(), Nut()), null) { hoja = 0 } }
        4 -> Hoja({ hoja = 0 }) { Text("Restaurar copia", style = Sub); Text("Sustituye los días y el perfil que aparezcan en la copia.", color = Co.t2); Campo(pegar, "Texto de la copia", lineas = 4) { pegar = it; mal = false }; if (mal) Text("Ese texto no es una copia de Gramo.", color = Co.error); Boton("Restaurar", Modifier.fillMaxWidth(), true, pegar.isNotBlank()) { if (g.almacen.restaurar(pegar)) { g.cambiarPerfil { it.copy(listo = true) }; hoja = 0; pegar = ""; g.aviso = Aviso("Copia restaurada") } else mal = true } } } }

/* ======================= PRIMEROS DATOS ======================= */
@Composable fun Inicio(g: Gramo, pu: Puertas) { var p by remember { mutableStateOf(g.perfil) }; var paso by rememberSaveable { mutableIntStateOf(0) }; val nuevo = !g.perfil.listo; val ult = if (nuevo) 6 else 5
    BackHandler(paso > 0) { paso-- }
    Column(Modifier.fillMaxSize().background(Co.fondo).statusBarsPadding().navigationBarsPadding().padding(20.dp), Arrangement.spacedBy(20.dp)) {
        Row(Modifier.height(48.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { if (paso > 0) Redondo(Ico.ATRAS, "Atrás") { paso-- } else if (!nuevo) Redondo(Ico.CERRAR, "Cerrar") { g.atras() }; for (i in 0..ult) { val c by animateColorAsState(if (i <= paso) Co.ama else Co.elev, label = ""); Box(Modifier.weight(1f).height(if (i == paso) 24.dp else 14.dp).clip(CircleShape).background(c)) } }
        AnimatedContent(paso, Modifier.weight(1f), { val d = if (targetState > initialState) 1 else -1; (slideInHorizontally(spring(.9f, 420f)) { it * d } + fadeIn()) togetherWith (slideOutHorizontally(spring(.9f, 420f)) { -it * d } + fadeOut()) }, label = "paso") { n -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(24.dp)) {
            @Composable fun cab(t: String, s: String) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(t, style = Titulo, modifier = Modifier.semantics { heading() }); Text(s, color = Co.t2) }
            @Composable fun opcion(t: String, s: String, on: Boolean, f: () -> Unit) = Surface({ g.tacto("clic"); f() }, Modifier.fillMaxWidth().semantics { selected = on; role = Role.RadioButton }, shape = RoundedCornerShape(28.dp), color = if (on) Co.texto else Co.sup, contentColor = if (on) Co.fondo else Co.texto) { Fila(Modifier.padding(20.dp)) { Column(Modifier.weight(1f)) { Text(t, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); if (s.isNotEmpty()) Text(s, fontSize = 14.sp, color = if (on) Co.fondo else Co.t2) }; if (on) Icono(Ico.LISTO) } }
            when (n) {
                0 -> { cab(if (nuevo) "Hola. Vamos a ajustar Gramo a ti" else "Mis datos", "Con cinco datos calculo cuánto te conviene comer. Se quedan en tu móvil. El sexo solo se usa en la fórmula."); Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { opcion("Hombre", "", p.sexo == "m") { p = p.copy(sexo = "m") }; opcion("Mujer", "", p.sexo == "f") { p = p.copy(sexo = "f") } } }
                1 -> { cab("¿Cuántos años tienes?", "Desliza la regla."); Tarjeta { Medidor(p.edad.toDouble(), "años", 14.0..100.0, 1.0, 5, "Edad", g::tacto) { p = p.copy(edad = it.toInt()) } } }
                2 -> { cab("¿Cuánto mides?", "Desliza la regla."); Tarjeta { Medidor(p.alto.toDouble(), "cm", 120.0..220.0, 1.0, 5, "Altura", g::tacto) { p = p.copy(alto = it.toInt()) } } }
                3 -> { cab("¿Cuánto pesas?", "Aproximado vale; luego puedes pesarte cada semana."); Tarjeta { Medidor(p.peso, "kg", 30.0..250.0, .5, 10, "Peso", g::tacto) { p = p.copy(peso = it) } } }
                4 -> { cab("¿Cuánto te mueves?", "Cuenta una semana normal."); Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for ((v, t, s) in listOf(Triple(1.2, "Poco", "Sentado casi todo el día"), Triple(1.375, "Algo", "Ejercicio de 1 a 3 días"), Triple(1.55, "Bastante", "De 3 a 5 días"), Triple(1.725, "Mucho", "6 o 7 días"))) opcion(t, s, p.act == v) { p = p.copy(act = v) } } }
                5 -> { cab("¿Qué buscas?", "Lo puedes cambiar cuando quieras."); Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for ((v, t) in listOf(-.15 to "Perder grasa", 0.0 to "Mantenerme", .1 to "Ganar músculo")) opcion(t, "${n0(objetivo(p.copy(meta = v, kcal = 0)).k)} kcal al día", p.meta == v) { p = p.copy(meta = v) } }; if (p.edad < 18) Text("Con menos de 18 años no aplico déficit ni superávit.", style = Nota) }
                else -> { val o = objetivo(p); cab("Tu zona: de ${n0(o.lo.toDouble())} a ${n0(o.hi.toDouble())} kcal", "Ahora, la IA. Entiende lo que escribes o dictas con tus palabras, dentro del móvil y sin conexión."); Tarjeta { Text("Descargar la IA", style = Sub); EstadoDeIa(g) }; Text("Puedes empezar mientras se descarga. Hasta entonces entiendo solo listas sencillas.", style = Nota) }
            } } }
        val fin = paso == ult; if (fin && g.perfil.fisico) Palanca(if (nuevo) "Empezar" else "Guardar mis datos", true, g::tacto) { g.terminarDatos(p) } else Boton(if (fin) "Guardar" else "Seguir", Modifier.fillMaxWidth(), true, alto = 60.dp) { g.tacto("clic"); if (fin) g.terminarDatos(p) else paso++ }
    } }
