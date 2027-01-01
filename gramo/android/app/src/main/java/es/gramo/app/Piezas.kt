package es.gramo.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/* ---------- Gramo: colores y letra ---------- */
object Co { val fondo = Color(0xFF0B0B0A); val sup = Color(0xFF191917); val elev = Color(0xFF2A2A27); val linea = Color(0xFF3A3A36); val borde = Color(0xFF807E76)
    val t2 = Color(0xFFB5B3AB); val texto = Color(0xFFF7F6F2); val ama = Color(0xFFFFD02E); val sobre = Color(0xFF1F1700); val zona = Color(0xFF5E4B10)
    val p = Color(0xFFFF9DB5); val c = Color(0xFF6ED9B4); val g = Color(0xFF8DB9FF); val error = Color(0xFFFF8C7D); val agua = Color(0xFF7CCBF2) }
val Onest = FontFamily(Font(R.font.onest_400, FontWeight.Normal), Font(R.font.onest_500, FontWeight.Medium), Font(R.font.onest_600, FontWeight.SemiBold), Font(R.font.onest_700, FontWeight.Bold))
private val base = TextStyle(fontFamily = Onest, fontSize = 16.sp, lineHeight = 22.sp)
val Titulo = base.copy(fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.03).em)
val Sub = base.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.02).em)
val Nota = base.copy(fontSize = 14.sp, lineHeight = 19.sp, color = Co.t2)
val Fuerte = base.copy(fontWeight = FontWeight.SemiBold)
fun cifra(s: Int) = base.copy(fontSize = s.sp, lineHeight = s.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.045).em)

@Composable fun Tema(hijo: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Co.ama, onPrimary = Co.sobre, background = Co.fondo, onBackground = Co.texto, surface = Co.sup, onSurface = Co.texto, surfaceVariant = Co.elev, onSurfaceVariant = Co.t2,
        surfaceContainer = Co.sup, surfaceContainerLow = Co.sup, surfaceContainerHigh = Co.sup, surfaceContainerHighest = Co.elev, secondaryContainer = Co.texto, onSecondaryContainer = Co.fondo, outline = Co.borde, outlineVariant = Co.linea, error = Co.error),
    typography = Typography().run { copy(bodyLarge = base, bodyMedium = Nota.copy(color = Color.Unspecified), labelLarge = Fuerte.copy(color = Color.Unspecified), titleLarge = Sub.copy(color = Color.Unspecified), headlineLarge = Titulo.copy(color = Color.Unspecified)) },
) { CompositionLocalProvider(LocalContentColor provides Co.texto, LocalTextStyle provides base, content = hijo) }

private val ES = Locale.forLanguageTag("es-ES")
fun n0(x: Double): String = NumberFormat.getIntegerInstance(ES).format(x.roundToInt())
fun n1(x: Double): String = NumberFormat.getNumberInstance(ES).apply { maximumFractionDigits = 1 }.format(x)

/* ---------- iconos de trazo del sistema ---------- */
enum class Ico(val d: String) {
    MAS("M12 5v14M5 12h14"), MENOS("M5 12h14"), CERRAR("M6 6l12 12M18 6 6 18"), EDITAR("M4 20v-4L15.5 4.5a2 2 0 0 1 3 0l1 1a2 2 0 0 1 0 3L8 20z"), MENU("M4 6h16M4 12h16M4 18h9"),
    MICRO("M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM5 11a7 7 0 0 0 14 0M12 18v3"), ONDA("M4 11v2M8 8v8M12 5v14M16 8v8M20 11v2"), BORRAR("M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"),
    AGUA("M12 3c4 5 6 8 6 11a6 6 0 0 1-12 0c0-3 2-6 6-11z"), PASOS("M3 17v-7l4 1 4-4 3 5 5 2a3 3 0 0 1 2 3zM3 20h18"), ESTRELLA("M12 4l2.4 5 5.6.7-4.1 3.8 1.1 5.5-5-2.8-5 2.8 1.1-5.5L4 9.7 9.6 9z"),
    DIARIO("M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM8 8h8M8 12h8M8 16h4"), BARRAS("M5 20v-6M12 20V4M19 20V10"), CHARLA("M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-5 4v-4H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM8 11h8"), ENVIAR("M12 19V5M6 11l6-6 6 6"), SEGUIR("M9 6l6 6-6 6"), ATRAS("M15 6l-6 6 6 6"), LISTO("M5 12l5 5 9-10"), ABAJO("M6 9l6 6 6-6");
    val path by lazy { PathParser().parsePathString(d).toPath() }
}
@Composable fun Icono(i: Ico, tam: Dp = 22.dp, color: Color = LocalContentColor.current, grosor: Float = 2f) =
    Canvas(Modifier.size(tam)) { val s = size.width / 24f; scaleTo(s) { drawPath(i.path, color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
private fun androidx.compose.ui.graphics.drawscope.DrawScope.scaleTo(s: Float, f: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) { drawContext.canvas.save(); drawContext.transform.scale(s, s, Offset.Zero); f(); drawContext.canvas.restore() }

/* ---------- bloques ---------- */
@Composable fun Tarjeta(m: Modifier = Modifier, pad: Dp = 20.dp, hueco: Dp = 14.dp, hijo: @Composable ColumnScope.() -> Unit) =
    Column(m.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Co.sup).padding(pad), Arrangement.spacedBy(hueco), content = hijo)
@Composable fun Fila(m: Modifier = Modifier, entre: Boolean = true, hijo: @Composable RowScope.() -> Unit) =
    Row(m.fillMaxWidth(), if (entre) Arrangement.SpaceBetween else Arrangement.spacedBy(12.dp), Alignment.CenterVertically, hijo)
@Composable fun Boton(t: String, m: Modifier = Modifier, fuerte: Boolean = false, activo: Boolean = true, alto: Dp = 48.dp, color: Color = Color.Unspecified, clic: () -> Unit) =
    Button(clic, m.heightIn(min = alto), activo, CircleShape, ButtonDefaults.buttonColors(if (fuerte) Co.ama else Co.elev, if (fuerte) Co.sobre else color.takeIf { it != Color.Unspecified } ?: Co.texto, Co.elev, Co.t2), contentPadding = PaddingValues(horizontal = 20.dp)) { Text(t, maxLines = 1, overflow = TextOverflow.Ellipsis) }
@Composable fun Redondo(i: Ico, dice: String, m: Modifier = Modifier, fondo: Color = Co.elev, color: Color = Co.texto, tam: Dp = 48.dp, activo: Boolean = true, clic: () -> Unit) =
    IconButton(clic, m.size(tam).semantics { contentDescription = dice }, activo, IconButtonDefaults.iconButtonColors(fondo, color, fondo, Co.borde)) { Icono(i) }
@Composable fun Ficha(t: String, on: Boolean, m: Modifier = Modifier, extra: String? = null, clic: () -> Unit) =
    Surface(clic, m.heightIn(min = 48.dp).semantics { selected = on }, shape = CircleShape, color = animateColorAsState(if (on) Co.texto else Co.elev, label = "").value, contentColor = if (on) Co.fondo else Co.texto) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.Center, Alignment.CenterVertically) { Text(t, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); if (extra != null) Text("  $extra", color = if (on) Co.fondo else Co.t2, fontSize = 15.sp) } }
@Composable private fun animateColorAsState(c: Color, label: String) = androidx.compose.animation.animateColorAsState(c, tween(160), label = label)
@Composable fun Campo(v: String, etiqueta: String, m: Modifier = Modifier, numero: Boolean = false, lineas: Int = 1, cambia: (String) -> Unit) =
    OutlinedTextField(v, cambia, m.fillMaxWidth(), label = { Text(etiqueta) }, singleLine = lineas == 1, minLines = lineas, shape = RoundedCornerShape(18.dp),
        keyboardOptions = if (numero) androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal) else androidx.compose.foundation.text.KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Co.texto, focusedLabelColor = Co.texto, cursorColor = Co.ama, unfocusedContainerColor = Co.elev, focusedContainerColor = Co.elev))
@Composable fun Barra(x: Float, color: Color, alto: Dp = 8.dp) { val a by animateFloatAsState(x.coerceIn(0f, 1f), spring(stiffness = 200f), label = "")
    Box(Modifier.fillMaxWidth().height(alto).clip(CircleShape).background(Co.elev)) { Box(Modifier.fillMaxHeight().fillMaxWidth(a).clip(CircleShape).background(color)) } }

/** La regla de rango de Gramo: 30 barras, con la zona más alta. */
@Composable fun ReglaZona(valor: Double, lo: Double, hi: Double, max: Double, dice: String) {
    val v by animateFloatAsState(valor.toFloat(), spring(stiffness = 120f), label = "")
    Canvas(Modifier.fillMaxWidth().height(52.dp).semantics { contentDescription = dice }) { val paso = size.width / 30; val w = paso * .58f; val en = valor in lo..hi
        for (i in 0 until 30) { val x = (i + .5) * max / 30; val z = x >= lo && x < hi; val lleno = x <= v; val h = if (z) size.height else size.height * .58f
            drawRoundRect(if (lleno) (if (z && en) Co.ama else Co.texto) else if (z) Co.zona else Co.elev, Offset(i * paso, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2)) } } }

/* ---------- piezas físicas ---------- */
private const val MUESCAS = 12

/** Palanca: se arrastra por la regla hasta el tope. Si se suelta antes, el muelle la devuelve. */
@Composable fun Palanca(texto: String, activa: Boolean, tacto: (String, Float) -> Unit, m: Modifier = Modifier, hecho: () -> Unit) {
    val cs = rememberCoroutineScope(); val den = LocalDensity.current; val tirador = 52.dp; val x = remember { Animatable(0f) }; val hundir = remember { Animatable(0f) }
    var ancho by remember { mutableIntStateOf(0) }; val recorrido = (ancho - with(den) { (tirador + 8.dp).toPx() }).coerceAtLeast(1f)
    var crudo by remember { mutableFloatStateOf(0f) }; var ultima by remember { mutableIntStateOf(0) }; var fin by remember { mutableStateOf(false) }
    val accion by rememberUpdatedState(hecho); val puede by rememberUpdatedState(activa)
    // cada muesca retiene un poco el tirador antes de soltarlo
    fun conMuescas(u: Float): Float { val w = u * MUESCAS; return ((w - sin(w * 2 * PI).toFloat() * .13f) / MUESCAS).coerceIn(0f, 1f) }
    val arrastre = rememberDraggableState { d ->
        if (fin || !puede) return@rememberDraggableState
        crudo = (crudo + d).coerceIn(0f, recorrido); val u = crudo / recorrido; cs.launch { x.snapTo(conMuescas(u)) }
        val n = floor(u * MUESCAS + .001f).toInt(); if (n != ultima && n < MUESCAS) tacto("muesca", .35f + .65f * n / MUESCAS); ultima = n
        if (u >= .985f) { fin = true; tacto("tope", 1f); cs.launch { x.snapTo(1f); hundir.animateTo(1f, tween(50)); hundir.animateTo(0f, spring(.4f, 900f)); accion(); x.animateTo(0f, tween(200)); crudo = 0f; ultima = 0; fin = false } } }
    Box(m.fillMaxWidth().height(60.dp).offset { IntOffset(0, (hundir.value * 3 * den.density).roundToInt()) }.clip(CircleShape).background(Co.elev)
        .drawBehind { drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(.55f), Color.Transparent), 0f, 14.dp.toPx()), cornerRadius = CornerRadius(size.height / 2)) }
        .onSizeChanged { ancho = it.width }.testTag("palanca")
        .semantics { role = Role.Button; contentDescription = texto; if (!activa) disabled(); onClick("Guardar") { if (puede && !fin) { accion(); true } else false } }
        .draggable(arrastre, Orientation.Horizontal, activa, onDragStarted = { crudo = x.value * recorrido; tacto("muesca", .5f) }, onDragStopped = { if (!fin) { val n = ultima.coerceAtMost(4); ultima = 0; crudo = 0f
            cs.launch { repeat(n) { delay(36); tacto("muelle", .4f) } }; x.animateTo(0f, spring(.55f, 700f)) } })
        .clickable(remember { MutableInteractionSource() }, null, activa) { if (!fin && x.value < .01f) cs.launch { tacto("muesca", .5f); x.animateTo(.09f, tween(120)); x.animateTo(0f, spring(.35f, 600f)) } }) {
        Canvas(Modifier.fillMaxSize()) { val a = 34.dp.toPx(); val paso = (size.width - 2 * a) / (MUESCAS - 1)
            for (i in 0 until MUESCAS) drawRoundRect(if (i < (x.value * MUESCAS).roundToInt()) Co.ama else Co.linea, Offset(a + i * paso - 2.dp.toPx(), size.height - 15.dp.toPx()), Size(4.dp.toPx(), 8.dp.toPx()), CornerRadius(2.dp.toPx())) }
        Text(texto, Modifier.align(Alignment.Center).padding(start = 60.dp, end = 16.dp, bottom = 8.dp).alpha((1 - x.value * 1.6f).coerceIn(0f, 1f)).clearAndSetSemantics {}, color = if (activa) Co.texto else Co.t2, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.offset { IntOffset((4.dp.toPx() + x.value * recorrido).roundToInt(), 4.dp.roundToPx()) }.size(tirador).shadow(6.dp, CircleShape).clip(CircleShape)
            .background(if (activa) Brush.verticalGradient(listOf(Color(0xFFFFE07A), Co.ama, Color(0xFFE0B010))) else SolidColor(Co.borde)), Alignment.Center) { Icono(Ico.SEGUIR, 24.dp, Co.sobre, 2.5f) }
    }
}

/** Regla que se desliza bajo una aguja fija. Cada división se nota; las grandes, más. */
@Composable fun Rueda(valor: Double, rango: ClosedFloatingPointRange<Double>, paso: Double, gorda: Int, nombre: String, tacto: (String, Float) -> Unit, m: Modifier = Modifier, fondo: Color = Co.sup, cambia: (Double) -> Unit) {
    val cs = rememberCoroutineScope(); val den = LocalDensity.current; val hueco = with(den) { 11.dp.toPx() }; val total = ((rango.endInclusive - rango.start) / paso).roundToInt()
    fun ind(v: Double) = ((v - rango.start) / paso).toFloat().coerceIn(0f, total.toFloat())
    val pos = remember { Animatable(ind(valor)) }; var n by remember { mutableIntStateOf(ind(valor).roundToInt()) }; var moviendo by remember { mutableStateOf(false) }; val avisa by rememberUpdatedState(cambia)
    fun de(i: Int) = ((rango.start + i * paso) * 100).roundToInt() / 100.0
    LaunchedEffect(valor) { if (!moviendo && ind(valor).roundToInt() != n) { n = ind(valor).roundToInt(); pos.snapTo(ind(valor)) } }
    fun mirar() { val k = pos.value.roundToInt().coerceIn(0, total); if (k != n) { tacto("muesca", if (k % gorda == 0) 1f else .45f); n = k; avisa(de(k)) } }
    Canvas(m.fillMaxWidth().height(76.dp).testTag("rueda-$nombre").semantics { contentDescription = nombre; progressBarRangeInfo = ProgressBarRangeInfo(n.toFloat(), 0f..total.toFloat(), 0)
            stateDescription = n1(de(n)); setProgress { v -> val k = v.roundToInt().coerceIn(0, total); n = k; avisa(de(k)); cs.launch { pos.snapTo(k.toFloat()) }; true } }
        .draggable(rememberDraggableState { d -> cs.launch { pos.snapTo((pos.value - d / hueco).coerceIn(0f, total.toFloat())); mirar() } }, Orientation.Horizontal, startDragImmediately = true,
            onDragStarted = { moviendo = true }, onDragStopped = { vel ->
                val lejos = (pos.value - vel / hueco * .18f).coerceIn(0f, total.toFloat()).roundToInt().toFloat()
                try { pos.animateTo(lejos, spring(.9f, if (abs(lejos - pos.value) > 12) 90f else 500f), -vel / hueco) { mirar() }; mirar() } finally { moviendo = false } })) {
        val cx = size.width / 2; val cab = (cx / hueco).toInt() + 1; val p = pos.value
        for (i in (p.toInt() - cab).coerceAtLeast(0)..(p.toInt() + cab + 1).coerceAtMost(total)) { val x = cx + (i - p) * hueco; val g = i % gorda == 0; val h = (if (g) 40.dp else 22.dp).toPx()
            drawRoundRect((if (g) Co.texto else Co.borde).copy(alpha = (1.15f - abs(x - cx) / cx).coerceIn(0f, 1f)), Offset(x - 2.dp.toPx(), (size.height - h) / 2), Size(4.dp.toPx(), h), CornerRadius(2.dp.toPx())) }
        drawRoundRect(fondo, Offset(cx - 7.dp.toPx(), 0f), Size(14.dp.toPx(), size.height)); drawRoundRect(Co.ama, Offset(cx - 3.dp.toPx(), 4.dp.toPx()), Size(6.dp.toPx(), size.height - 8.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
}

/** Cifra grande con su regla debajo. */
@Composable fun Medidor(valor: Double, unidad: String, rango: ClosedFloatingPointRange<Double>, paso: Double, gorda: Int, nombre: String, tacto: (String, Float) -> Unit, fondo: Color = Co.sup, cambia: (Double) -> Unit) =
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { Row(verticalAlignment = Alignment.Bottom) { Text(n1(valor), style = cifra(56)); Text(" $unidad", fontSize = 18.sp, modifier = Modifier.padding(bottom = 4.dp)) }; Rueda(valor, rango, paso, gorda, nombre, tacto, fondo = fondo, cambia = cambia) }

/** Botón que se hunde al apretarlo. */
@Composable fun Pulsador(i: Ico, dice: String, tacto: (String, Float) -> Unit, activo: Boolean = true, color: Color = Co.texto, clic: () -> Unit) { val it = remember { MutableInteractionSource() }; val ap by it.collectIsPressedAsState(); val h by animateFloatAsState(if (ap) 1f else 0f, spring(.5f, 1200f), label = "")
    Box(Modifier.size(56.dp).clickable(it, null, activo, role = Role.Button) { tacto("clic", 1f); clic() }.semantics { contentDescription = dice }, Alignment.Center) {
        Box(Modifier.size(52.dp).offset(y = 3.dp).clip(CircleShape).background(Color.Black))
        Box(Modifier.size(52.dp).offset(y = (h * 3).dp).scale(1 - h * .02f).clip(CircleShape).background(Brush.verticalGradient(listOf(Co.linea, Co.elev))), Alignment.Center) { Icono(i, color = if (activo) color else Co.borde, grosor = 2.4f) } } }
