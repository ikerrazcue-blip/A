package es.gramo.app

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.coroutines.resume

enum class EstadoIa { MIRANDO, FALTA, BAJANDO, COMPROBANDO, LISTA }

/** Quien entiende lo que escribes. Separado del motor para poder probar la app sin descargar el modelo. */
interface Cerebro {
    val estado: EstadoIa
    val pct: Int
    val error: String?
    val pocaMemoria: Boolean
    fun descargar(); fun cancelar(); fun borrar(); fun importar(u: Uri)
    /** Deja las instrucciones cargadas para que la primera respuesta sea rápida. */
    fun preparar(coach: Boolean = false)
    fun soltar(); fun cerrar()
    suspend fun leer(texto: String, comida: Int): String?
    suspend fun dividir(plato: String): String?
    /** Número de la opción que es ese alimento, o 0 si no es ninguna. */
    suspend fun elegir(nombre: String, opciones: List<String>): Int?
    suspend fun ordenar(texto: String): String?
    /** Conversa con [datos] de la app delante. [trozo] recibe la respuesta según sale. */
    suspend fun conversar(datos: String, antes: List<Pair<String, String>>, texto: String, trozo: (String) -> Unit): String?
    fun callar()
}

/** Instrucciones y ejemplos, guardados en assets con el mismo formato que usan las pruebas del modelo. */
class Encargo(t: String) {
    val sistema: String; val turnos: List<Pair<String, String>>
    init { val (s, e) = t.split("\n==\n"); sistema = s.trim(); turnos = e.trim().split("\n--\n").map { val (u, m) = it.split("\n>>\n"); u.trim() to m.trim() } }
}

class Ia(private val c: Context) : Cerebro {
    override var estado by mutableStateOf(EstadoIa.MIRANDO); private set
    override var pct by mutableStateOf(0); private set
    override var error by mutableStateOf<String?>(null); private set
    override val pocaMemoria = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem < 5_500_000_000

    private val cola = Executors.newSingleThreadExecutor()
    private val dm = c.getSystemService(DownloadManager::class.java)
    private val nota = c.getSharedPreferences("ia", Context.MODE_PRIVATE)
    private val carpeta = c.getExternalFilesDir("ia") ?: File(c.filesDir, "ia").apply { mkdirs() }
    private val modelo = File(carpeta, "modelo.litertlm")
    private val parte = File(carpeta, "modelo.parte")
    private val encLeer = Encargo(c.assets.open("ia_leer.txt").bufferedReader().readText())
    private fun encargo(n: String) = Encargo(c.assets.open("ia_$n.txt").bufferedReader().readText())
    private val encDividir = encargo("dividir"); private val encElegir = encargo("elegir"); private val encOrdenes = encargo("ordenes"); private val encCoach = encargo("coach")
    private var motor: Engine? = null
    /** Como mucho hay dos conversaciones abiertas: una con las instrucciones listas y la del coach. */
    private var lista: Pair<Encargo, Conversation>? = null
    private var coach: Pair<String, Conversation>? = null
    @Volatile private var enUso: Conversation? = null
    @Volatile private var vivo = true

    init { tarea { if (modelo.exists()) poner(EstadoIa.LISTA) else if (nota.contains("id")) seguir(nota.getLong("id", -1)) else poner(EstadoIa.FALTA) } }

    private fun poner(e: EstadoIa, p: Int = 0, err: String? = null) { pct = p; error = err; estado = e }
    private fun tarea(f: () -> Unit) { if (vivo) cola.execute { try { f() } catch (t: Throwable) { poner(if (modelo.exists()) EstadoIa.LISTA else EstadoIa.FALTA, err = "Algo ha fallado con la IA: ${t.message}") } } }

    override fun descargar() = tarea {
        if (modelo.exists() || nota.contains("id")) return@tarea
        if (carpeta.usableSpace < (MODELO_MB + 300L) * 1_000_000) return@tarea poner(EstadoIa.FALTA, err = "No hay espacio: hacen falta 2,8 GB libres.")
        parte.delete()
        val id = dm.enqueue(DownloadManager.Request(Uri.parse(MODELO_URL)).setTitle("IA de Gramo").setAllowedOverMetered(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationUri(Uri.fromFile(parte)))
        nota.edit().putLong("id", id).apply()
        seguir(id)
    }

    private fun seguir(id: Long) {
        while (vivo) {
            val (est, hecho, total) = dm.query(DownloadManager.Query().setFilterById(id)).use {
                if (!it.moveToFirst()) Triple(-1, 0L, 0L) else Triple(
                    it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                    it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)))
            }
            when (est) {
                -1 -> { olvidar(); return poner(EstadoIa.FALTA) }
                DownloadManager.STATUS_FAILED -> { dm.remove(id); olvidar(); return poner(EstadoIa.FALTA, err = "La descarga ha fallado. Prueba otra vez con wifi.") }
                DownloadManager.STATUS_SUCCESSFUL -> {
                    poner(EstadoIa.COMPROBANDO)
                    if (huella(parte) != MODELO_SHA256) { olvidar(); return poner(EstadoIa.FALTA, err = "El archivo ha llegado dañado. Vuelve a descargarlo.") }
                    check(parte.renameTo(modelo)); olvidar()
                    return poner(EstadoIa.LISTA)
                }
                else -> poner(EstadoIa.BAJANDO, if (total > 0) (hecho * 100 / total).toInt() else 0)
            }
            Thread.sleep(700)
        }
    }
    private fun olvidar() { nota.edit().remove("id").apply(); parte.delete() }

    /** Fuera de la cola, porque la cola está ocupada siguiendo la descarga. */
    override fun cancelar() { nota.getLong("id", -1).takeIf { it >= 0 }?.let { dm.remove(it) } }

    override fun importar(u: Uri) = tarea {
        poner(EstadoIa.COMPROBANDO)
        val t = File(carpeta, "importado.parte")
        try { c.contentResolver.openInputStream(u)!!.use { e -> t.outputStream().use { e.copyTo(it, 1 shl 20) } }
            if (huella(t) != MODELO_SHA256) return@tarea poner(if (modelo.exists()) EstadoIa.LISTA else EstadoIa.FALTA, err = "Ese archivo no es la IA de Gramo (gemma-4-E2B-it.litertlm).")
            apagar(); modelo.delete(); check(t.renameTo(modelo)); poner(EstadoIa.LISTA)
        } finally { t.delete() }
    }

    override fun borrar() = tarea { apagar(); modelo.delete(); poner(EstadoIa.FALTA) }

    private fun encendido() = motor ?: Engine(EngineConfig(modelPath = modelo.path, backend = Backend.CPU(), cacheDir = c.cacheDir.path)).also { it.initialize(); motor = it }
    private fun charla(e: Encargo, datos: String = "", antes: List<Pair<String, String>> = emptyList()) = encendido().createConversation(ConversationConfig(
        systemInstruction = Contents.of(e.sistema + datos), initialMessages = (e.turnos + antes).flatMap { listOf(Message.user(it.first), Message.model(it.second)) },
        prefillPrefaceOnInit = true, maxOutputToken = 420, samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1)))
    private fun apagar() { lista?.second?.close(); lista = null; coach?.second?.close(); coach = null; motor?.close(); motor = null }

    private fun lista(e: Encargo): Conversation { lista?.let { if (it.first === e) return it.second; lista = null; it.second.close() }; return charla(e).also { lista = e to it } }
    override fun preparar(coach: Boolean) { if (estado == EstadoIa.LISTA) tarea { if (!coach) { this.coach?.second?.close(); this.coach = null }; lista(if (coach) encOrdenes else encLeer) } }

    private suspend fun enCola(f: () -> String): String? = suspendCancellableCoroutine { k ->
        if (!vivo) { k.resume(null); return@suspendCancellableCoroutine }
        k.invokeOnCancellation { callar() }
        cola.execute { if (!k.isActive) return@execute
            val r = try { f() } catch (t: Throwable) { null } finally { enUso = null }
            if (k.isActive) k.resume(r) }
    }
    /** Cada pregunta empieza de cero con sus instrucciones, para que una frase no influya en la siguiente. */
    private suspend fun pedir(e: Encargo, texto: String) = enCola { val cv = lista(e); lista = null; enUso = cv; try { cv.sendMessage(texto).toString() } finally { enUso = null; cv.close() } }
    override suspend fun leer(texto: String, comida: Int) = pedir(encLeer, "[${COMIDAS[comida].lowercase()}] " + texto.trim().replace(Regex("\\s*\\n\\s*"), ", ").take(600))
    override suspend fun dividir(plato: String) = pedir(encDividir, plato.take(80))
    override suspend fun elegir(nombre: String, opciones: List<String>) = pedir(encElegir, nombre.take(80) + opciones.mapIndexed { i, o -> "\n${i + 1}. $o" }.joinToString(""))?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }
    override suspend fun ordenar(texto: String) = pedir(encOrdenes, texto.trim().take(700))
    override suspend fun conversar(datos: String, antes: List<Pair<String, String>>, texto: String, trozo: (String) -> Unit) = enCola {
        val cv = coach?.takeIf { it.first == datos && it.second.getTokenCount() < 2600 }?.second ?: run { coach?.second?.close(); coach = null; charla(encCoach, "\n\n" + datos, antes).also { coach = datos to it } }
        enUso = cv; val fin = CountDownLatch(1); val todo = StringBuilder(); var mal: Throwable? = null
        cv.sendMessageAsync(texto.take(1500), object : MessageCallback {
            override fun onMessage(message: Message) { todo.append(message.toString()); trozo(todo.toString()) }
            override fun onDone() = fin.countDown()
            override fun onError(throwable: Throwable) { mal = throwable; fin.countDown() } })
        fin.await()
        if (mal != null) { coach?.second?.close(); coach = null; if (todo.isEmpty()) throw mal!! }
        todo.toString() }
    override fun callar() { runCatching { enUso?.cancelProcess() } }

    /** Libera la memoria al salir de la app; se vuelve a cargar al entrar en Anotar. */
    override fun soltar() { if (vivo) cola.execute { runCatching { apagar() } } }
    override fun cerrar() { vivo = false; cola.execute { runCatching { apagar() } }; cola.shutdown() }

    private fun huella(f: File): String {
        val d = java.security.MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 20)
        f.inputStream().use { while (true) { val n = it.read(b); if (n < 0) break; d.update(b, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }
}
