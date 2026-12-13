package cl.escuelamarcelapaz.reservas.data

import android.content.Context
import androidx.work.*
import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class SolicitudPendiente(
    val id: String,
    val usuarioId: String,
    val datos: Map<String, String>,
    val aviso: String? = null,
    val rechazada: Boolean = false
)

/** Guarda las solicitudes en el teléfono hasta que el servidor las confirme. */
object ColaSolicitudes {
    private val gson = Gson()

    // Archivo aparte: cerrar sesión borra "app_session", pero no esta cola.
    private fun prefs(context: Context) = context.getSharedPreferences("cola_offline", Context.MODE_PRIVATE)

    @Synchronized
    private fun todas(context: Context): List<SolicitudPendiente> =
        gson.fromJson(prefs(context).getString("items", "[]"), Array<SolicitudPendiente>::class.java).toList()

    private fun escribir(context: Context, items: List<SolicitudPendiente>) {
        // commit(): debe quedar en disco antes de avisar al usuario.
        prefs(context).edit().putString("items", gson.toJson(items)).commit()
    }

    fun lista(context: Context, usuarioId: String) = todas(context).filter { it.usuarioId == usuarioId }

    @Synchronized
    fun guardar(context: Context, item: SolicitudPendiente) =
        escribir(context, todas(context).filterNot { it.id == item.id && it.usuarioId == item.usuarioId } + item)

    @Synchronized
    fun quitar(context: Context, item: SolicitudPendiente) =
        escribir(context, todas(context).filterNot { it == item })

    @Synchronized
    fun marcar(context: Context, item: SolicitudPendiente, aviso: String, rechazada: Boolean) =
        escribir(context, todas(context).map { if (it == item) it.copy(aviso = aviso, rechazada = rechazada) else it })

    /** Android ejecuta el envío cuando haya internet, aunque la app esté cerrada. */
    fun programar(context: Context) {
        val trabajo = OneTimeWorkRequestBuilder<EnvioWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("envio_solicitudes", ExistingWorkPolicy.REPLACE, trabajo)
    }
}

class EnvioWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val context = applicationContext
        ReservasApi.initialize(context)
        val usuario = context.getSharedPreferences("app_session", Context.MODE_PRIVATE)
            .getString("username", "").orEmpty().lowercase()
        // El servidor asigna la reserva al dueño del token: solo se envían las del usuario actual.
        if (usuario.isBlank() || !ReservasApi.hasAuthToken()) return Result.success()

        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        try {
            for (item in ColaSolicitudes.lista(context, usuario).filterNot { it.rechazada }) {
                // Cambios de estado hechos por inspectoría
                if (item.datos["accion"] == "resolver") {
                    val ruta = "/solicitudes/" + java.net.URLEncoder.encode(item.id, "UTF-8")
                    val (codigo, actual) = ReservasApi.enviarSync("GET", ruta, null)
                    if (codigo == 401 || codigo == 403) return sesionExpirada(context, item)
                    if (codigo == 404) {
                        ColaSolicitudes.marcar(context, item, "La solicitud fue eliminada.", true)
                        continue
                    }
                    if (codigo !in 200..299) return Result.retry()
                    // Si ya quedó así (reintento), no hay nada que hacer
                    if (actual.optString("estado") == item.datos["estado"] &&
                        actual.optString("motivoRechazo") == item.datos["motivoRechazo"]) {
                        ColaSolicitudes.quitar(context, item)
                        continue
                    }
                    if (firma(actual.optString("estado"), actual.optString("fecha"), actual.optString("horaInicio"),
                            actual.optString("horaFin"), actual.optString("actividad")) != item.datos["firma"]) {
                        ColaSolicitudes.marcar(context, item, "La solicitud cambió mientras no había internet. Revísala de nuevo.", true)
                        continue
                    }
                    val cambios = mapOf(
                        "estado" to item.datos["estado"],
                        "motivoRechazo" to item.datos["motivoRechazo"],
                        "vistoPorSolicitante" to false
                    )
                    val (respuesta, _) = ReservasApi.enviarSync("PATCH", ruta, cambios)
                    if (respuesta !in 200..299) return Result.retry()
                    ColaSolicitudes.quitar(context, item)
                    continue
                }
                if (item.datos["fecha"].orEmpty() <= hoy) {
                    ColaSolicitudes.marcar(context, item, "La fecha venció antes de poder enviarla.", true)
                    continue
                }
                val (estadoPerfil, perfil) = ReservasApi.enviarSync("GET", "/usuarios/$usuario", null)
                if (estadoPerfil == 401 || estadoPerfil == 403) return sesionExpirada(context, item)
                if (estadoPerfil !in 200..299) return Result.retry()

                val datos = item.datos + mapOf(
                    "id" to item.id,
                    "solicitanteNombre" to perfil.optString("firstName", "No informado"),
                    "solicitanteApellido" to perfil.optString("lastName"),
                    "solicitanteRut" to perfil.optString("rut", "No informado"),
                    "solicitanteEmail" to perfil.optString("email", usuario)
                )
                val (estado, _) = ReservasApi.enviarSync("POST", "/solicitudes", datos)
                when (estado) {
                    in 200..299 -> ColaSolicitudes.quitar(context, item)
                    409 -> ColaSolicitudes.marcar(context, item, "No disponible: horario ocupado o sala en mantenimiento.", true)
                    400 -> ColaSolicitudes.marcar(context, item, "El servidor rechazó los datos.", true)
                    401, 403 -> return sesionExpirada(context, item)
                    else -> return Result.retry()
                }
            }
        } catch (_: Exception) {
            return Result.retry()
        }
        return Result.success()
    }

    private fun sesionExpirada(context: Context, item: SolicitudPendiente): Result {
        ColaSolicitudes.marcar(context, item, "Tu sesión expiró: cierra sesión y vuelve a entrar para enviarla.", false)
        return Result.success()
    }
}

// Sirve para saber si la solicitud cambió desde que el inspector la vio
fun firma(vararg campos: String) = campos.joinToString("|")
