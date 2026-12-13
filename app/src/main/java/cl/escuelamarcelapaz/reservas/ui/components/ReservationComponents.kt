package cl.escuelamarcelapaz.reservas.ui.components

import androidx.compose.foundation.background
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

//funcion para desplazar hacia arriba y abajo y q muestre la info correspondiente
@Composable
fun ScrollablePage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(400)) + slideInVertically(animationSpec = tween(400)) { it / 20 },
        exit = fadeOut(animationSpec = tween(200))
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .windowInsetsPadding(WindowInsets.ime),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

//info de titulo
@Composable
fun SectionHeading(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Surface(Modifier.width(48.dp).height(4.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {}
    }
}

// Muestra info, como en el perfil
@Composable
fun InformationCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

//muestra el resumen de una reserva
@Composable
fun ReservationCard(
    activity: String,
    space: String,
    group: String,
    schedule: String,
    status: String,
    timestamp: Long = 0L
) {
    val tiempoTranscurrido = if (timestamp > 0L) {
        val diffMs = System.currentTimeMillis() - timestamp
        val minutos = diffMs / (1000 * 60)
        val horas = minutos / 60
        when {
            horas > 0 -> "Creada hace $horas hora${if (horas > 1) "s" else ""}"
            minutos > 0 -> "Creada hace $minutos minuto${if (minutos > 1) "s" else ""}"
            else -> "Creada hace un momento"
        }
    } else ""

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(activity, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusPill(status)
            }
            Text(space, style = MaterialTheme.typography.bodyMedium)
            Text(group, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(schedule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (tiempoTranscurrido.isNotBlank()) {
                Text(tiempoTranscurrido, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}


//muestra un tipo etiqueta con color segun lo que dice.
@Composable
fun StatusPill(status: String) {
    val (container, content) = when (status) {
        "Aprobada" -> Color(0xFFE1F1E9) to Color(0xFF245B3F)
        "Rechazada" -> Color(0xFFF8E5E3) to Color(0xFF8C352D)
        else -> Color(0xFFFFF0D6) to Color(0xFF795417)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content
    ) {
        Text(
            text = status,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

// Cabecera de las pantallas de inicio (solicitante e inspector)
@Composable
fun Encabezado(saludo: String, nombre: String, detalle: String) {
    val colores = listOf(androidx.compose.ui.graphics.Color(0xFF2450A6), androidx.compose.ui.graphics.Color(0xFF3B7DD8))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.linearGradient(colores), RoundedCornerShape(28.dp))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(saludo, color = androidx.compose.ui.graphics.Color.White)
        Text(nombre, style = MaterialTheme.typography.headlineMedium, color = androidx.compose.ui.graphics.Color.White)
        Text(detalle, style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color.White)
    }
}
