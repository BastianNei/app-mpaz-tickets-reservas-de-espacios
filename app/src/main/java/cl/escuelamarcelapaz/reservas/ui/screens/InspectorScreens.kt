package cl.escuelamarcelapaz.reservas.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.escuelamarcelapaz.reservas.ui.components.*
import cl.escuelamarcelapaz.reservas.data.ReservasApi
import cl.escuelamarcelapaz.reservas.data.Feriados
import androidx.compose.foundation.clickable
import cl.escuelamarcelapaz.reservas.data.ColaSolicitudes
import cl.escuelamarcelapaz.reservas.data.SolicitudPendiente
import cl.escuelamarcelapaz.reservas.data.firma
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

//limpia o borra las solicitudes despues de 48hrs en tiempo real de la bbdd
private fun limpiarSolicitudesAntiguas() {
    ReservasApi.limpiarSolicitudesAntiguas()
}

//
@Composable
fun InspectorHomeScreen(
    username: String = "",
    onOpenDocuments: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nombreCompleto by remember { mutableStateOf("Cargando...") }
    var fechaHoraActual by remember { mutableStateOf("") }

    LaunchedEffect(username) {
        limpiarSolicitudesAntiguas()
        val db = ReservasApi.getInstance()

        db.collection("usuarios").document(username.lowercase())
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val f = doc.getString("firstName") ?: ""
                    val l = doc.getString("lastName") ?: ""
                    nombreCompleto = if (f.isNotBlank()) "$f $l" else (doc.getString("username") ?: username)
                } else {
                    nombreCompleto = username
                }
            }

        while (true) {
            val sdf = SimpleDateFormat("EEEE dd 'de' MMMM", Locale("es", "ES"))
            fechaHoraActual = sdf.format(Date()).replaceFirstChar { it.uppercase() }
            delay(1000L)
        }
    }

    ScrollablePage(modifier) {
        Encabezado("Panel de Inspectoría 👋", nombreCompleto, fechaHoraActual)

        Button(onClick = onOpenDocuments, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Informes y documentos")
        }

        InformationCard("Solicitudes", "Revisa, aprueba o rechaza desde la barra inferior. Funciona también sin internet.")
        InformationCard("Espacios", "Activa o bloquea espacios por mantenimiento (necesita internet).")
        InformationCard("Limpieza automática", "Las solicitudes resueltas con más de 2 días se eliminan solas.")
    }
}

@Composable
fun PendingRequestsScreen(
    onSelectRequest: (String) -> Unit,
    onOpenAllHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var solicitudes by remember { mutableStateOf<List<Solicitud>>(emptyList()) }
    var filtroEstado by remember { mutableStateOf("Todas") }

    LaunchedEffect(Unit) {
        limpiarSolicitudesAntiguas()
    }

    DisposableEffect(Unit) {
        val registration = ReservasApi.getInstance().collection("solicitudes")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    solicitudes = snapshot.documents.mapNotNull { doc ->
                        try { doc.toObject(Solicitud::class.java)?.copy(id = doc.id) }
                        catch (e: Exception) { null }
                    }.sortedByDescending { it.timestamp }
                }
            }
        onDispose { registration.remove() }
    }

    val solicitudesFiltradas = if (filtroEstado == "Todas") {
        solicitudes
    } else {
        solicitudes.filter { it.estado.equals(filtroEstado, ignoreCase = true) }
    }

    ScrollablePage(modifier) {
        SectionHeading("Panel de Solicitudes", "Bandeja de peticiones y control de reservas")
        val usuarioActual = LocalContext.current.getSharedPreferences("app_session", android.content.Context.MODE_PRIVATE)
            .getString("username", "").orEmpty().lowercase()
        // Lo que falta enviar solo se muestra en "Todas" y "Pendientes"
        if (filtroEstado == "Todas" || filtroEstado == "Pendiente") PendientesDeEnvio(usuarioActual)

        Button(
            onClick = onOpenAllHistory,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
        ) {
            Text("Ver Historial General y Reportes PDF")
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Todas" to "Todas", "Pendiente" to "Pendientes", "Aprobada" to "Aprobadas", "Rechazada" to "Rechazadas").forEach { (estado, etiqueta) ->
                FilterChip(
                    selected = filtroEstado == estado,
                    onClick = { filtroEstado = estado },
                    label = { Text(etiqueta) }
                )
            }
        }

        if (solicitudesFiltradas.isEmpty()) {
            Text("No hay solicitudes registradas con este filtro.")
        } else {
            solicitudesFiltradas.forEach { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ReservationCard(
                            activity = item.actividad,
                            space = item.espacio,
                            group = "${item.curso} (${item.cantidadAsistentes} asist.) · Prof. ${item.solicitanteNombre} ${item.solicitanteApellido}",
                            schedule = "${item.fecha} (${item.horaInicio} - ${item.horaFin})",
                            status = item.estado,
                            timestamp = item.timestamp
                        )
                        if (item.editada) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("⚠️ Esta solicitud fue editada previamente", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSelectRequest(item.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (item.estado == "Pendiente") "Revisar / Gestionar solicitud" else "Gestionar estado / Editar solicitud")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RequestReviewScreen(
    requestId: String = "",
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var solicitud by remember { mutableStateOf<Solicitud?>(null) }
    var motivoRechazo by remember { mutableStateOf("") }
    var errorMotivo by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var confirmarBorrado by remember { mutableStateOf(false) }

    // Guarda la decisión en el teléfono; se envía cuando haya internet
    fun resolver(estado: String, motivo: String) {
        val sol = solicitud ?: return
        val usuario = context.getSharedPreferences("app_session", android.content.Context.MODE_PRIVATE)
            .getString("username", "").orEmpty().lowercase()
        ColaSolicitudes.guardar(context, SolicitudPendiente(sol.id, usuario, mapOf(
            "accion" to "resolver",
            "estado" to estado,
            "motivoRechazo" to motivo,
            "firma" to firma(sol.estado, sol.fecha, sol.horaInicio, sol.horaFin, sol.actividad),
            "espacio" to sol.espacio, "fecha" to sol.fecha,
            "horaInicio" to sol.horaInicio, "horaFin" to sol.horaFin
        )))
        ColaSolicitudes.programar(context)
        android.widget.Toast.makeText(context, "Guardado. Se enviará cuando haya internet.", android.widget.Toast.LENGTH_SHORT).show()
        onBack()
    }

    var editando by remember { mutableStateOf(false) }
    var nuevoEstado by remember { mutableStateOf("Aprobada") }

    LaunchedEffect(requestId) {
        if (requestId.isNotBlank()) {
            ReservasApi.getInstance().collection("solicitudes").document(requestId)
                .get()
                .addOnSuccessListener { doc ->
                    val sol = doc.toObject(Solicitud::class.java)?.copy(id = doc.id)
                    solicitud = sol
                    if (sol != null) {
                        nuevoEstado = sol.estado
                        motivoRechazo = sol.motivoRechazo
                    }
                }
        }
    }

    fun compartirResumenSolicitud(sol: Solicitud) {
        val textoComprobante = """
              *COMPROBANTE DE RESERVA - ESCUELA MARCELA PAZ*
            --------------------------------------------------
            • *Estado:* ${sol.estado}
            • *Espacio:* ${sol.espacio}
            • *Solicitante:* ${sol.solicitanteNombre} ${sol.solicitanteApellido} (RUT: ${sol.solicitanteRut})
            • *Curso/Grupo:* ${sol.curso} (${sol.cantidadAsistentes} participantes)
            • *Fecha:* ${sol.fecha}
            • *Horario:* ${sol.horaInicio} - ${sol.horaFin}
            • *Actividad:* ${sol.actividad}
            ${if (sol.estado == "Rechazada" && sol.motivoRechazo.isNotBlank()) "• *Motivo Rechazo:* ${sol.motivoRechazo}" else ""}
            --------------------------------------------------
            -Emitido por Inspectoría General-
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, textoComprobante)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir Comprobante de Reserva"))
    }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("¿Eliminar solicitud?") },
            text = { Text("No se puede deshacer. Necesitas internet.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrado = false
                    ReservasApi.getInstance().collection("solicitudes").document(requestId)
                        .delete()
                        .addOnSuccessListener { onBack() }
                        .addOnFailureListener {
                            android.widget.Toast.makeText(context, "No se pudo eliminar", android.widget.Toast.LENGTH_SHORT).show()
                        }
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") } }
        )
    }

    ScrollablePage(modifier) {
        SectionHeading("Evaluación", "Revisión de antecedentes y disponibilidad")

        solicitud?.let { item ->
            if (item.editada) {
                Text("⚠️ Esta solicitud fue editada previamente", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            InformationCard(
                title = "Datos del Solicitante",
                description = "• Nombre: ${item.solicitanteNombre}\n• Apellido: ${item.solicitanteApellido}\n• RUT: ${item.solicitanteRut}\n• Correo: ${item.solicitanteEmail}"
            )
            InformationCard(
                title = "Detalle de la Actividad",
                description = "• Espacio: ${item.espacio}\n• Curso/Grupo: ${item.curso}\n• N° Asistentes: ${item.cantidadAsistentes} personas\n• Actividad: ${item.actividad}"
            )
            InformationCard(
                title = "Fecha y Horario",
                description = "• Fecha: ${item.fecha}\n• Horario: ${item.horaInicio} - ${item.horaFin}"
            )
            if (item.estado == "Rechazada" && !item.motivoRechazo.isNullOrBlank()) {
                InformationCard(
                    title = "Motivo de Rechazo Actual",
                    description = item.motivoRechazo
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (!editando) {
                if (item.estado != "Pendiente") {
                    Button(
                        onClick = { compartirResumenSolicitud(item) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Compartir Comprobante")
                    }

                    OutlinedButton(
                        onClick = { editando = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Editar Estado / Gestionar Solicitud")
                    }
                }
            } else {
                Text("Cambiar Estado:", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { nuevoEstado = "Aprobada" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (nuevoEstado == "Aprobada") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Aprobada")
                    }
                    Button(
                        onClick = { nuevoEstado = "Rechazada" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (nuevoEstado == "Rechazada") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Rechazada")
                    }
                }

                if (nuevoEstado == "Rechazada") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = motivoRechazo,
                        onValueChange = {
                            motivoRechazo = it
                            if (errorMotivo) errorMotivo = false
                        },
                        label = { Text("Motivo de rechazo (Mín. 5 caracteres)") },
                        isError = errorMotivo,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMotivo) {
                        Text(
                            text = "El motivo debe tener al menos 5 caracteres",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (nuevoEstado == "Rechazada" && motivoRechazo.trim().length < 5) {
                            errorMotivo = true
                            return@Button
                        }
                        resolver(nuevoEstado, if (nuevoEstado == "Rechazada") motivoRechazo.trim() else "")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Guardar Cambios")
                }
                TextButton(onClick = { editando = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar edición")
                }
            }

        } ?: Text("Cargando información de la solicitud...")

        Spacer(modifier = Modifier.height(12.dp))

        if (!editando) {
            if (solicitud?.estado == "Pendiente") {
                Button(
                    onClick = {
                        resolver("Aprobada", "")
                    },
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (cargando) "Guardando..." else "Aprobar")
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = motivoRechazo,
                    onValueChange = {
                        motivoRechazo = it
                        if (errorMotivo) errorMotivo = false
                    },
                    label = { Text("Motivo de rechazo") },
                    isError = errorMotivo,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMotivo) {
                    Text(
                        text = "El motivo debe tener al menos 5 caracteres",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))

                OutlinedButton(
                    onClick = {
                        if (motivoRechazo.trim().length < 5) {
                            errorMotivo = true
                            return@OutlinedButton
                        }
                        resolver("Rechazada", motivoRechazo.trim())
                    },
                    enabled = !cargando,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Rechazar")
                }
            }

            OutlinedButton(
                onClick = {
                    confirmarBorrado = true
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Eliminar Solicitud")
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Volver")
        }
    }
}

@Composable
fun SpaceManagementScreen(
    onManageBlocks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var espaciosInfo by remember {
        mutableStateOf(mapaDetalleEspacios.keys.associateWith { Triple(true, "", "") })
    }

    LaunchedEffect(Unit) {
        val dbRef = ReservasApi.getInstance().collection("configuracion_espacios").document("estado")
        while (true) {
            dbRef.get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val data = doc.data as? Map<String, List<Any>>
                        if (data != null) {
                            val mapaCrudo = data.mapValues { (_, value) ->
                                Triple(
                                    value.getOrNull(0) as? Boolean ?: true,
                                    value.getOrNull(1) as? String ?: "",
                                    value.getOrNull(2) as? String ?: ""
                                )
                            }

                            val ahoraMillis = System.currentTimeMillis()
                            val sdfVerificacion = SimpleDateFormat("yyyy-MM-dd 'a las' HH:mm", Locale("es", "ES"))
                            var huboCambios = false

                            val mapaActualizado = mapaCrudo.mapValues { (_, info) ->
                                val disponible = info.first
                                val fechaReactivacionStr = info.third
                                if (!disponible && fechaReactivacionStr.isNotBlank()) {
                                    try {
                                        val fechaReactivacionDate = sdfVerificacion.parse(fechaReactivacionStr)
                                        if (fechaReactivacionDate != null && ahoraMillis >= fechaReactivacionDate.time) {
                                            huboCambios = true
                                            Triple(true, "", "")
                                        } else {
                                            info
                                        }
                                    } catch (e: Exception) {
                                        info
                                    }
                                } else {
                                    info
                                }
                            }

                            val mapaCompleto = mapaDetalleEspacios.keys.associateWith { esp ->
                                mapaActualizado[esp] ?: Triple(true, "", "")
                            }

                            if (huboCambios || mapaCompleto.size != mapaActualizado.size) {
                                val mapaPlano = mapaCompleto.mapValues { (_, triple) ->
                                    listOf(triple.first, triple.second, triple.third)
                                }
                                dbRef.set(mapaPlano)
                            }

                            espaciosInfo = mapaCompleto
                        }
                    }
                }
            delay(5000L)
        }
    }

    fun guardarEstadoEnNube(nuevoMapa: Map<String, Triple<Boolean, String, String>>) {
        val mapaPlano = nuevoMapa.mapValues { (_, triple) ->
            listOf(triple.first, triple.second, triple.third)
        }
        ReservasApi.getInstance().collection("configuracion_espacios").document("estado")
            .set(mapaPlano)
            .addOnFailureListener {
                android.widget.Toast.makeText(context, "No se guardó: revisa tu internet", android.widget.Toast.LENGTH_LONG).show()
            }
    }

    fun nombreFeriado(fecha: String) =
        Feriados.obtener(context, fecha.take(4).toInt()).firstOrNull { it.date == fecha }?.name

    fun avisar(texto: String) = android.widget.Toast.makeText(context, texto, android.widget.Toast.LENGTH_LONG).show()

    var espacioSeleccionadoParaBloquear by remember { mutableStateOf<String?>(null) }
    var motivoBloqueo by remember { mutableStateOf("") }
    var fechaDisponible by remember { mutableStateOf("") }
    var horaDisponible by remember { mutableStateOf("") }

    val calendar = Calendar.getInstance()
    val mananaCalendar = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val mes = String.format("%02d", month + 1)
            val dia = String.format("%02d", dayOfMonth)
            val elegida = "$year-$mes-$dia"
            val feriado = nombreFeriado(elegida)
            if (feriado != null) avisar("$feriado es feriado: elige otra fecha") else fechaDisponible = elegida
        },
        mananaCalendar.get(Calendar.YEAR),
        mananaCalendar.get(Calendar.MONTH),
        mananaCalendar.get(Calendar.DAY_OF_MONTH)
    ).apply {
        datePicker.minDate = System.currentTimeMillis() - 1000 // permite habilitar hoy mismo
    }

    val timePickerDialog = TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            horaDisponible = String.format("%02d:%02d", hourOfDay, minute)
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        true
    )

    ScrollablePage(modifier) {
        SectionHeading("Gestion de Espacios", "Administración de disponibilidad y mantenimiento")

        espaciosInfo.forEach { (nombreEspacio, info) ->
            val detalle = mapaDetalleEspacios[nombreEspacio]
            val disponible = info.first
            val motivo = info.second
            val fechaReactivacion = info.third

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(nombreEspacio, style = MaterialTheme.typography.titleMedium)
                            detalle?.let {
                                Text("- ${it.ubicacion} · Capacidad: ${it.capacidad} pers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                if (disponible) "Habilitado para reservas" else "Bloqueado / En mantenimiento",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (disponible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                            if (!disponible) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("• Motivo: $motivo", style = MaterialTheme.typography.bodySmall)
                                Text("• Disponible desde: $fechaReactivacion", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Switch(
                            checked = disponible,
                            onCheckedChange = { newState ->
                                val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                                if (!newState && nombreFeriado(hoy) != null) {
                                    avisar("Hoy es feriado, no hay clases: no se puede poner mantenimiento")
                                } else if (!newState) {
                                    espacioSeleccionadoParaBloquear = nombreEspacio
                                    motivoBloqueo = ""
                                    fechaDisponible = ""
                                    horaDisponible = ""
                                } else {
                                    val nuevoMapa = espaciosInfo.toMutableMap().apply {
                                        this[nombreEspacio] = Triple(true, "", "")
                                    }
                                    espaciosInfo = nuevoMapa
                                    guardarEstadoEnNube(nuevoMapa)
                                }
                            }
                        )
                    }
                }
            }
        }

        espacioSeleccionadoParaBloquear?.let { espacio ->
            AlertDialog(
                onDismissRequest = { espacioSeleccionadoParaBloquear = null },
                title = { Text("Bloquear $espacio") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = motivoBloqueo,
                            onValueChange = { motivoBloqueo = it },
                            label = { Text("Motivo del mantenimiento") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { datePickerDialog.show() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (fechaDisponible.isBlank()) "Seleccionar fecha de habilitación" else "Fecha: $fechaDisponible")
                        }
                        OutlinedButton(
                            onClick = { timePickerDialog.show() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (horaDisponible.isBlank()) "Seleccionar hora de habilitación" else "Hora: $horaDisponible")
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (motivoBloqueo.isNotBlank() && fechaDisponible.isNotBlank() && horaDisponible.isNotBlank()) {
                                val fechaHoraCompleta = "$fechaDisponible a las $horaDisponible"
                                val limite = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).parse("$fechaDisponible $horaDisponible")
                                if (limite == null || limite.time <= System.currentTimeMillis()) {
                                    avisar("La hora de habilitación debe ser futura")
                                    return@Button
                                }
                                val nuevoMapa = espaciosInfo.toMutableMap().apply {
                                    this[espacio] = Triple(false, motivoBloqueo, fechaHoraCompleta)
                                }
                                espaciosInfo = nuevoMapa
                                guardarEstadoEnNube(nuevoMapa)
                                espacioSeleccionadoParaBloquear = null
                            }
                        },
                        enabled = motivoBloqueo.isNotBlank() && fechaDisponible.isNotBlank() && horaDisponible.isNotBlank()
                    ) {
                        Text("Confirmar Bloqueo")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { espacioSeleccionadoParaBloquear = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

@Composable
fun BlockScheduleScreen(
    onSelectRequest: (String) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var todas by remember { mutableStateOf<List<Solicitud>>(emptyList()) }
    var filtro by remember { mutableStateOf("Todas") }

    DisposableEffect(Unit) {
        val registro = ReservasApi.getInstance().collection("solicitudes").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                todas = snapshot.documents.mapNotNull { it.toObject(Solicitud::class.java)?.copy(id = it.id) }
                    .sortedByDescending { it.fecha }
            }
        }
        onDispose { registro.remove() }
    }

    val lista = todas.filter { filtro == "Todas" || it.estado == filtro }

    val guardarPdf = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { crearPdf(lista, filtro, it) } != null
            } catch (e: Exception) { false }
            val texto = if (ok) "PDF guardado" else "No se pudo guardar el PDF"
            android.widget.Toast.makeText(context, texto, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    ScrollablePage(modifier) {
        SectionHeading("Reportes", "Toca un número para filtrar")

        listOf(listOf("Todas", "Pendiente"), listOf("Aprobada", "Rechazada")).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { estado ->
                    val elegido = filtro == estado
                    Card(
                        onClick = { filtro = estado },
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            val total = todas.count { estado == "Todas" || it.estado == estado }
                            Text("$total", style = MaterialTheme.typography.headlineMedium)
                            Text(if (estado == "Todas") estado else "${estado}s")
                        }
                    }
                }
            }
        }

        Button(
            onClick = { guardarPdf.launch("reporte_reservas.pdf") },
            enabled = lista.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Descargar PDF (${lista.size})") }

        if (lista.isEmpty()) Text("No hay registros con este filtro.")
        lista.forEach { item ->
            ListItem(
                headlineContent = { Text("${item.espacio} · ${item.fecha}") },
                supportingContent = { Text("${item.solicitanteNombre} ${item.solicitanteApellido} · ${item.curso}") },
                trailingContent = { StatusPill(item.estado) },
                modifier = Modifier.clickable { onSelectRequest(item.id) }
            )
            HorizontalDivider()
        }
    }
}

// Arma un PDF tamaño A4, con las páginas que hagan falta
private fun crearPdf(lista: List<Solicitud>, filtro: String, salida: java.io.OutputStream) {
    val pdf = android.graphics.pdf.PdfDocument()
    val titulo = android.graphics.Paint().apply { textSize = 16f; isFakeBoldText = true; color = 0xFF2450A6.toInt() }
    val texto = android.graphics.Paint().apply { textSize = 11f }
    val fecha = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.ROOT).format(Date())

    lista.chunked(13).forEachIndexed { numero, grupo ->
        val pagina = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, numero + 1).create())
        val hoja = pagina.canvas
        hoja.drawText("Reporte de reservas - Escuela Marcela Paz", 40f, 50f, titulo)
        hoja.drawText("Filtro: $filtro · Total: ${lista.size} · Generado: $fecha · Pág. ${numero + 1}", 40f, 70f, texto)
        var y = 105f
        grupo.forEach { s ->
            hoja.drawText("${s.fecha}  ${s.horaInicio}-${s.horaFin}  |  ${s.espacio}  |  ${s.estado}", 40f, y, texto)
            hoja.drawText("${s.solicitanteNombre} ${s.solicitanteApellido} · ${s.curso} · ${s.actividad}".take(95), 40f, y + 16f, texto)
            hoja.drawLine(40f, y + 28f, 555f, y + 28f, texto)
            y += 52f
        }
        pdf.finishPage(pagina)
    }
    pdf.writeTo(salida)
    pdf.close()
}
