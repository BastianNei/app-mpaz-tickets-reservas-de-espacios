package cl.escuelamarcelapaz.reservas.data

import android.os.Handler
import android.os.Looper
import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture

/** Cliente Android para el backend REST de reservas. */
object ReservasApi {
    private const val BASE_URL = "https://app-mpaz-tickets-reservas-de-espacios.onrender.com/api"
    private val gson = Gson()
    private val io = Executors.newCachedThreadPool()
    private val polling = Executors.newScheduledThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var bearerToken: String? = null
    @Volatile private var preferences: android.content.SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.applicationContext.getSharedPreferences("app_session", Context.MODE_PRIVATE)
        bearerToken = preferences?.getString("api_token", null)
    }

    fun hasAuthToken(): Boolean = !bearerToken.isNullOrBlank()
    fun logout() { bearerToken = null; preferences?.edit()?.remove("api_token")?.apply() }

    fun registerUser(data: Map<String, Any?>, callback: (Throwable?) -> Unit) {
        request("POST", "/usuarios/registro", data) { _, error -> callback(error) }
    }

    fun getInstance() = this
    fun collection(name: String) = CollectionReference(name)

    fun login(email: String, password: String, callback: (JSONObject?, Throwable?) -> Unit) {
        request("POST", "/usuarios/login", mapOf("email" to email, "password" to password)) { body, error ->
            if (error == null && body != null) {
                bearerToken = body.optString("token").takeIf { it.isNotBlank() }
                bearerToken?.let { preferences?.edit()?.putString("api_token", it)?.apply() }
            }
            callback(body, error)
        }
    }

    fun recoverPassword(email: String, callback: (String?, Throwable?) -> Unit) {
        request("POST", "/usuarios/recuperar", mapOf("email" to email)) { body, error ->
            callback(body?.optString("message"), error)
        }
    }

    fun uploadPdf(context: Context, uri: Uri, title: String, description: String, callback: (Throwable?) -> Unit) {
        io.execute {
            var connection: HttpURLConnection? = null
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalArgumentException("No se pudo leer el PDF seleccionado")
                val boundary = "----ReservasApi${System.currentTimeMillis()}"
                val route = "/documentos?titulo=${encode(title)}&descripcion=${encode(description)}"
                connection = (URL(BASE_URL + route).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Accept", "application/json")
                    bearerToken?.let { setRequestProperty("Authorization", "Bearer $it") }
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                }
                connection.outputStream.use { output ->
                    output.write("--$boundary\r\n".toByteArray())
                    output.write("Content-Disposition: form-data; name=\"file\"; filename=\"documento.pdf\"\r\n".toByteArray())
                    output.write("Content-Type: application/pdf\r\n\r\n".toByteArray())
                    output.write(bytes)
                    output.write("\r\n--$boundary--\r\n".toByteArray())
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.use { it.bufferedReader().readText() }.orEmpty()
                if (status !in 200..299) throw ApiException(
                    try { JSONObject(text).optString("detail", "Error al subir el documento") } catch (_: Exception) { "Error HTTP $status" },
                    status
                )
                main.post { callback(null) }
            } catch (t: Throwable) {
                main.post { callback(t) }
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun limpiarSolicitudesAntiguas(callback: (() -> Unit)? = null) {
        request("POST", "/solicitudes/limpiar-antiguas", null) { _, _ -> callback?.invoke() }
    }

    /** Petición bloqueante para el envío en segundo plano. */
    fun enviarSync(method: String, path: String, payload: Any?): Pair<Int, JSONObject> {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 60000 // el servidor puede tardar en despertar
            connection.setRequestProperty("Accept", "application/json")
            bearerToken?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (payload != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(gson.toJson(payload)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { it.bufferedReader().readText() }.orEmpty()
            val body = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            return status to body
        } finally {
            connection.disconnect()
        }
    }

    private fun request(method: String, path: String, payload: Any?, done: (JSONObject?, Throwable?) -> Unit) {
        io.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10000
                    readTimeout = 15000
                    setRequestProperty("Accept", "application/json")
                    bearerToken?.let { setRequestProperty("Authorization", "Bearer $it") }
                    if (payload != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        OutputStreamWriter(outputStream, Charsets.UTF_8).use { it.write(gson.toJson(payload)) }
                    }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.use { input -> BufferedReader(InputStreamReader(input)).readText() }.orEmpty()
                val body = if (text.isBlank()) JSONObject() else when (text.trim().firstOrNull()) {
                    '[' -> JSONObject().put("_items", JSONArray(text))
                    '{' -> JSONObject(text)
                    else -> JSONObject().put("_text", text)
                }
                val error = if (status in 200..299) null else ApiException(body.optString("detail", body.optString("message", "Error HTTP $status")), status)
                if (error == null && method == "GET" && (path == "/solicitudes" || path == "/espacios")) {
                    preferences?.edit()?.putString("cache$path", body.toString())?.apply()
                }
                main.post { done(body, error) }
            } catch (t: Throwable) {
                val guardado = if (method == "GET") solicitudGuardada(path) else null
                main.post { if (guardado != null) done(guardado, null) else done(null, t) }
            } finally {
                connection?.disconnect()
            }
        }
    }

    // Sin internet: devuelve la lista (o una solicitud) de la última vez
    private fun solicitudGuardada(path: String): JSONObject? {
        if (path == "/espacios") return preferences?.getString("cache/espacios", null)?.let { JSONObject(it) }
        val texto = preferences?.getString("cache/solicitudes", null) ?: return null
        val lista = JSONObject(texto)
        if (path == "/solicitudes") return lista
        if (!path.startsWith("/solicitudes/")) return null
        val items = lista.optJSONArray("_items") ?: return null
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            if (encode(item.optString("id")) == path.removePrefix("/solicitudes/")) return item
        }
        return null
    }

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())

    class ApiException(message: String, val status: Int) : Exception(message)

    class ApiTask<T>(private val execute: ((T) -> Unit, (Throwable) -> Unit) -> Unit) {
        private val successListeners = mutableListOf<(T) -> Unit>()
        private val failureListeners = mutableListOf<(Throwable) -> Unit>()
        private var started = false
        private var result: T? = null
        private var failure: Throwable? = null
        private var completed = false

        init { startIfNeeded() } // enviar siempre, haya o no listeners

        fun addOnSuccessListener(listener: (T) -> Unit): ApiTask<T> {
            successListeners += listener
            if (completed && failure == null) result?.let(listener)
            startIfNeeded()
            return this
        }
        fun addOnFailureListener(listener: (Throwable) -> Unit): ApiTask<T> {
            failureListeners += listener
            if (completed) failure?.let(listener)
            startIfNeeded()
            return this
        }

        private fun startIfNeeded() {
            if (started) return
            started = true
            execute({ value ->
                result = value
                completed = true
                successListeners.forEach { it(value) }
            }, { error ->
                failure = error
                completed = true
                failureListeners.forEach { it(error) }
            })
        }
    }

    class QuerySnapshot(val documents: List<DocumentSnapshot>) { fun size() = documents.size }
    fun interface ListenerRegistration { fun remove() }

    class DocumentSnapshot internal constructor(val id: String, private val values: Map<String, Any?> = emptyMap(), private val present: Boolean = true) {
        val data: Map<String, Any?>? get() = if (present) values else null
        fun exists() = present
        fun getString(key: String): String? = values[key] as? String
        fun getBoolean(key: String): Boolean? = values[key] as? Boolean
        fun <T> toObject(type: Class<T>): T? = if (present) gson.fromJson(gson.toJson(values), type) else null
    }

    class CollectionReference internal constructor(private val name: String) {
        fun document(id: String) = DocumentReference(name, id)
        fun whereEqualTo(field: String, value: Any?) = Query(name).whereEqualTo(field, value)
        fun whereLessThan(field: String, value: Any?) = Query(name).whereLessThan(field, value)
        fun add(data: Map<String, Any?>): ApiTask<DocumentReference> = ApiTask { success, failure ->
            val route = routeForCollection(name)
            request("POST", route, data) { body, error ->
                if (error != null) failure(error) else success(DocumentReference(name, body?.optString("id").orEmpty()))
            }
        }
        fun addSnapshotListener(listener: (QuerySnapshot?, Throwable?) -> Unit) = Query(name).addSnapshotListener(listener)
    }

    class Query internal constructor(private val name: String) {
        private val filters = linkedMapOf<String, Any?>()
        private val lessThan = linkedMapOf<String, Number>()
        fun whereEqualTo(field: String, value: Any?) = apply { filters[field] = value }
        fun whereLessThan(field: String, value: Any?) = apply { if (value is Number) lessThan[field] = value }
        fun get(): ApiTask<QuerySnapshot> = ApiTask { success, failure -> load(success, failure) }
        fun addSnapshotListener(listener: (QuerySnapshot?, Throwable?) -> Unit): ListenerRegistration {
            val refresh = { load({ listener(it, null) }, { listener(null, it) }) }
            refresh()
            val future = polling.scheduleWithFixedDelay(refresh, 5, 5, TimeUnit.SECONDS)
            return ListenerRegistration { future.cancel(true) }
        }
        private fun load(success: (QuerySnapshot) -> Unit, failure: (Throwable) -> Unit) {
            request("GET", routeForCollection(name), null) { body, error ->
                if (error != null) { failure(error); return@request }
                val type = object : TypeToken<List<Map<String, Any?>>>() {}.type
                val items: List<Map<String, Any?>> = try { gson.fromJson(body?.getJSONArray("_items")?.toString() ?: "[]", type) } catch (_: Exception) { emptyList() }
                val filtered = items.filter { item ->
                    filters.all { (key, value) -> item[key]?.toString() == value?.toString() } &&
                            lessThan.all { (key, value) -> (item[key] as? Number)?.toDouble()?.let { it < value.toDouble() } == true }
                }.map { item -> DocumentSnapshot(item["id"]?.toString().orEmpty(), item) }
                success(QuerySnapshot(filtered))
            }
        }
    }

    class DocumentReference internal constructor(private val collection: String, val id: String) {
        fun get(): ApiTask<DocumentSnapshot> = ApiTask { success, failure ->
            val route = if (collection == "configuracion_espacios") "/espacios" else "${routeForCollection(collection)}/${encode(id)}"
            request("GET", route, null) { body, error ->
                if (error is ApiException && error.status == 404) success(DocumentSnapshot(id, emptyMap(), false))
                else if (error != null) failure(error)
                else {
                    val type = object : TypeToken<Map<String, Any?>>() {}.type
                    val values: Map<String, Any?> = try { gson.fromJson(body.toString(), type) } catch (_: Exception) { emptyMap() }
                    val safeValues = if (collection == "configuracion_espacios") values - "id" else values
                    success(DocumentSnapshot(id, safeValues))
                }
            }
        }

        fun set(data: Map<String, Any?>): ApiTask<Unit> = ApiTask { success, failure ->
            val (method, route, payload) = when (collection) {
                "usuarios" -> Triple("POST", "/usuarios/registro", data)
                "configuracion_espacios" -> Triple("PUT", "/espacios", data)
                "solicitudes" -> Triple("POST", "/solicitudes", data + ("id" to id))
                else -> Triple("PUT", "${routeForCollection(collection)}/${encode(id)}", data)
            }
            request(method, route, payload) { _, error -> if (error != null) failure(error) else success(Unit) }
        }

        fun update(data: Map<String, Any?>): ApiTask<Unit> = mutate("PATCH", data)
        fun update(field: String, value: Any?): ApiTask<Unit> = update(mapOf(field to value))
        fun delete(): ApiTask<Unit> = mutate("DELETE", null)

        private fun mutate(method: String, data: Any?): ApiTask<Unit> = ApiTask { success, failure ->
            val route = when (collection) {
                "configuracion_espacios" -> "/espacios"
                else -> "${routeForCollection(collection)}/${encode(id)}"
            }
            request(method, route, data) { _, error -> if (error != null) failure(error) else success(Unit) }
        }

        fun addSnapshotListener(listener: (DocumentSnapshot?, Throwable?) -> Unit): ListenerRegistration {
            val refresh = {
                get().addOnSuccessListener { listener(it, null) }.addOnFailureListener { listener(null, it) }
                Unit
            }
            refresh()
            val future: ScheduledFuture<*> = polling.scheduleWithFixedDelay(refresh, 5, 5, TimeUnit.SECONDS)
            return ListenerRegistration { future.cancel(true) }
        }
    }

    private fun routeForCollection(collection: String): String = when (collection) {
        "usuarios" -> "/usuarios"
        "solicitudes" -> "/solicitudes"
        "configuracion_espacios" -> "/espacios"
        "documentos_pdf" -> "/documentos"
        "incidencias" -> "/incidencias"
        else -> throw IllegalArgumentException("Colección no soportada: $collection")
    }
}
