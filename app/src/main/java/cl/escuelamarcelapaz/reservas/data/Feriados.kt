package cl.escuelamarcelapaz.reservas.data

import android.content.Context
import com.google.gson.Gson

/** Feriados disponibles sin conexión: lista incluida en la app + última respuesta de la API. */
object Feriados {
    private val gson = Gson()

    // Actualizar esta lista cada año.
    private val incluidos = mapOf(
        2026 to listOf("12-08" to "Inmaculada Concepción", "12-25" to "Navidad"),
        2027 to listOf(
            "01-01" to "Año Nuevo", "03-26" to "Viernes Santo", "03-27" to "Sábado Santo",
            "05-01" to "Día del Trabajo", "05-21" to "Glorias Navales", "06-21" to "Pueblos Indígenas",
            "06-28" to "San Pedro y San Pablo", "07-16" to "Virgen del Carmen", "08-15" to "Asunción de la Virgen",
            "09-17" to "Feriado adicional Fiestas Patrias", "09-18" to "Independencia Nacional",
            "09-19" to "Glorias del Ejército", "10-11" to "Encuentro de Dos Mundos",
            "10-31" to "Iglesias Evangélicas", "11-01" to "Todos los Santos",
            "12-08" to "Inmaculada Concepción", "12-25" to "Navidad"
        )
    )

    private fun prefs(context: Context) = context.getSharedPreferences("feriados", Context.MODE_PRIVATE)

    fun obtener(context: Context, ano: Int): List<ChileHoliday> {
        val guardados = try {
            gson.fromJson(prefs(context).getString("$ano", "[]"), Array<ChileHoliday>::class.java).toList()
        } catch (_: Exception) { emptyList() }
        val locales = incluidos[ano].orEmpty().map { ChileHoliday("$ano-${it.first}", it.second) }
        return (guardados + locales).distinctBy { it.date }.sortedBy { it.date }
    }

    fun guardar(context: Context, ano: Int, feriados: List<ChileHoliday>) {
        if (feriados.isNotEmpty()) prefs(context).edit().putString("$ano", gson.toJson(feriados)).apply()
    }
}
