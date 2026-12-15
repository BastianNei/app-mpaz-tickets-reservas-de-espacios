# MPAZ Reservas

App Android para reservar espacios de la Escuela Marcela Paz. Los solicitantes piden una sala y revisan cómo va su solicitud, e Inspectoría aprueba o rechaza, bloquea salas y publica documentos.

El backend está en otro repositorio: [app-mpaz-tickets-reservas-de-espacios-backend](https://github.com/BastianNei/app-mpaz-tickets-reservas-de-espacios-backend).

## Qué se puede hacer

**Solicitante**
- Registrarse e iniciar sesión.
- Pedir una reserva (desde el día siguiente, sin contar feriados).
- Ver, editar o eliminar sus solicitudes, y filtrarlas por estado.
- Recibir un aviso cuando Inspectoría cambia una solicitud.
- Leer los documentos PDF publicados.

**Inspectoría**
- Aprobar, rechazar o editar solicitudes.
- Poner salas en mantenimiento hasta una fecha y hora, o habilitarlas a mano.
- Ver reportes y descargarlos en PDF.
- Subir documentos PDF (máximo 5 MB).

## Sin conexión

- Las solicitudes nuevas se guardan en el teléfono y se envían cuando vuelve internet (WorkManager).
- Inspectoría puede aprobar o rechazar sin conexión. Se envía después, y avisa si la solicitud cambió entretanto.
- Se puede ver la última lista cargada.
- Los feriados de 2027 vienen incluidos en la app. Hay que actualizar `data/Feriados.kt` cada año.

Iniciar sesión, registrarse y subir documentos sí necesitan internet.

## Tecnologías

- Kotlin y Jetpack Compose
- WorkManager para los envíos pendientes
- Retrofit para consultar feriados (Nager.Date)
- API propia en Spring Boot con Firestore

## Cómo ejecutarla

1. Clonar el repositorio y abrirlo en Android Studio.
2. Sincronizar Gradle.
3. Ejecutar en un teléfono o emulador con Android 13 (API 33) o superior.

La app usa el backend publicado en Render. La dirección está en `BASE_URL`, dentro de `data/ReservasApi.kt`. Para usar un backend local en el emulador, cambiarla por `http://10.0.2.2:8080/api` (al ser HTTP, Android puede pedir que se permita el tráfico sin cifrar).

El plan gratis de Render se duerme si no se usa, así que la primera petición puede tardar.

## Pendientes

- La recuperación de contraseña solo abre el correo para pedirla a administración. Falta poner ese correo en `AuthScreen.kt`.
- La sesión dura 12 horas.

## Integrantes
- Bastian Echeverria
- Pedro Lizana
