package es.gramo.app

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.*
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Modelo de lenguaje dentro del móvil. Un solo hilo: descarga, carga y preguntas van en orden. */
class Ia(private val c: Context, private val avisar: (String, JSONObject) -> Unit) {
    private val cola = Executors.newSingleThreadExecutor()
    private val dm = c.getSystemService(DownloadManager::class.java)
    private val nota = c.getSharedPreferences("ia", Context.MODE_PRIVATE)
    private val carpeta = c.getExternalFilesDir("ia") ?: File(c.filesDir, "ia").apply { mkdirs() }
    private val modelo = File(carpeta, "modelo.litertlm")
    private val parte = File(carpeta, "modelo.parte")
    private val ram = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem / 1_000_000
    private var motor: Engine? = null
    @Volatile private var vivo = true

    private fun estado(e: String, pct: Int = 0, error: String? = null) = avisar("ia", JSONObject().put("estado", e).put("pct", pct).put("mb", MODELO_MB).put("ram", ram).apply { if (error != null) put("error", error) })
    fun avisarEstado() = tarea { if (modelo.exists()) estado("lista") else if (nota.contains("id")) seguir(nota.getLong("id", -1)) else estado("falta") }
    private fun tarea(f: () -> Unit) { if (vivo) cola.execute { try { f() } catch (t: Throwable) { estado(if (modelo.exists()) "lista" else "falta", error = "Algo ha fallado con la IA: ${t.message}") } } }

    fun descargar() = tarea {
        if (modelo.exists() || nota.contains("id")) return@tarea
        if (carpeta.usableSpace < (MODELO_MB + 300L) * 1_000_000) return@tarea estado("falta", error = "No hay espacio: hacen falta ${MODELO_MB + 300} MB libres.")
        parte.delete()
        val id = dm.enqueue(DownloadManager.Request(Uri.parse(MODELO_URL)).setTitle("IA de Gramo")
            .setAllowedOverMetered(false).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationUri(Uri.fromFile(parte)))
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
                -1 -> { nota.edit().remove("id").apply(); parte.delete(); return estado("falta") }
                DownloadManager.STATUS_FAILED -> { dm.remove(id); nota.edit().remove("id").apply(); parte.delete(); return estado("falta", error = "La descarga ha fallado. Prueba otra vez con wifi.") }
                DownloadManager.STATUS_SUCCESSFUL -> {
                    nota.edit().remove("id").apply()
                    estado("copiando")
                    if (huella(parte) != MODELO_SHA256) { parte.delete(); return estado("falta", error = "El archivo ha llegado dañado. Vuelve a descargarlo.") }
                    check(parte.renameTo(modelo))
                    return estado("lista")
                }
                else -> estado("bajando", if (total > 0) (hecho * 100 / total).toInt() else 0)
            }
            Thread.sleep(700)
        }
    }

    /** Fuera de la cola, porque la cola está ocupada siguiendo la descarga. */
    fun cancelar() { nota.getLong("id", -1).takeIf { it >= 0 }?.let { dm.remove(it) } }

    fun importar(u: Uri) = tarea {
        estado("copiando")
        val t = File(carpeta, "importado.parte")
        c.contentResolver.openInputStream(u)!!.use { e -> t.outputStream().use { e.copyTo(it, 1 shl 20) } }
        val marca = t.inputStream().use { i -> ByteArray(8).also { i.read(it) }.decodeToString() }
        if (marca != "LITERTLM") { t.delete(); return@tarea estado(if (modelo.exists()) "lista" else "falta", error = "Ese archivo no es un modelo .litertlm.") }
        motor?.close(); motor = null; modelo.delete()
        check(t.renameTo(modelo)); estado("lista")
    }

    fun borrar() = tarea { motor?.close(); motor = null; modelo.delete(); estado("falta") }

    fun preguntar(id: String, encargo: String) {
        if (!vivo) return
        cola.execute {
            val r = JSONObject().put("id", id)
            try {
                val m = motor ?: Engine(EngineConfig(modelPath = modelo.path, backend = Backend.CPU(), cacheDir = c.cacheDir.path)).also { it.initialize(); motor = it }
                val e = JSONObject(encargo)
                val ej = e.getJSONArray("ejemplos")
                val turnos = (0 until ej.length()).flatMap { n -> ej.getJSONArray(n).let { listOf(Message.user(it.getString(0)), Message.model(it.getString(1))) } }
                val como = ConversationConfig(systemInstruction = Contents.of(e.getString("sistema")), initialMessages = turnos,
                    maxOutputToken = 90, samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1))
                m.createConversation(como).use { r.put("texto", it.sendMessage(e.getString("plato")).toString()) }
            } catch (t: Throwable) { r.put("error", t.message ?: "fallo") }
            avisar("respuesta", r)
        }
    }

    /** Libera la memoria del modelo al salir de la app; se vuelve a cargar con la siguiente pregunta. */
    fun soltar() { if (vivo) cola.execute { motor?.close(); motor = null } }

    fun cerrar() { vivo = false; cola.execute { motor?.close(); motor = null }; cola.shutdown() }

    private fun huella(f: File): String {
        val d = java.security.MessageDigest.getInstance("SHA-256"); val b = ByteArray(1 shl 20)
        f.inputStream().use { while (true) { val n = it.read(b); if (n < 0) break; d.update(b, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }
}
