# Proyecto MPAZ Ticket - Colegio Marcela Paz
Repositorio del proyecto semestral para el Colegio Marcela Paz. La idea es reemplazar los avisos de pasillo y reclamos de palabra por una app móvil donde se puedan reportar fallas y gestionar reservas de espacios de manera digital y ordenada.

---

# Caso de Estudio y Contexto
Este proyecto fue desarrollado en el contexto de una solución tecnológica orientada a optimizar la gestión de espacios educativos comunes y la administración de requerimientos internos en la institución educativa. Tradicionalmente, los procesos se realizaban de manera informal (hablando directamente o con avisos de pasillo), lo que provocaba desorden, superposición de horarios y falta de trazabilidad.

La app Android está construida con Jetpack Compose y se comunica con un backend REST de Spring Boot. El backend administra la lógica del sistema y usa Firestore para guardar los datos, manteniendo los dos roles principales:

Personal Solicitante (Profesores y Docentes): Permite explorar el catálogo de espacios, verificar disponibilidad, enviar reservas detalladas (curso, cantidad de alumnos, actividad), hacer seguimiento de peticiones y consultar documentos normativos en formato PDF.

## Backend Spring Boot

El backend independiente está en `reservas-api`. Android se comunica con esa API REST; Spring Boot usa Firebase Admin para acceder a Firestore y Cloud Storage.

Para ejecutarlo localmente:

1. Instala JDK 21 y Maven 3.9 o superior.
2. En Firebase Console, crea una clave de cuenta de servicio para el mismo proyecto que usa la app. No guardes el JSON dentro del repositorio.
3. Abre PowerShell y define las variables de entorno (ajusta la ruta del JSON y el secreto):

   ```powershell
   $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\ruta\segura\firebase-admin.json"
   $env:FIREBASE_PROJECT_ID = "escuelamarcelapazreservas"
   $env:FIREBASE_STORAGE_BUCKET = "escuelamarcelapazreservas.firebasestorage.app"
   $env:JWT_SECRET = "pon-aqui-un-secreto-propio-de-al-menos-32-caracteres"
   ```

4. En esa misma ventana, entra a `reservas-api` y ejecuta:

   ```powershell
   cd .\reservas-api
   mvn spring-boot:run
   ```

   Mantén esa ventana abierta mientras usas la app: ahí estará funcionando el backend.
5. La app Android usa `http://10.0.2.2:8080/api` para el emulador Android. Para un teléfono físico, reemplaza `10.0.2.2` en `ReservasApi.kt` por la IP local del computador que ejecuta el backend.

Los endpoints están bajo `/api`: autenticación y registro, solicitudes, disponibilidad de espacios y documentos PDF. Las contraseñas nuevas se guardan con BCrypt; el inicio de sesión también convierte a BCrypt las contraseñas antiguas cuando el usuario accede por primera vez. El backend entrega un JWT de 12 horas y requiere ese token para las demás operaciones. La recuperación no revela contraseñas; debe conectarse a un servicio de correo para completar un restablecimiento automático.

## API externa de feriados de Chile

El formulario de reserva consume la API pública Nager.Date mediante Retrofit. La interfaz Retrofit está definida en `app/src/main/java/cl/escuelamarcelapaz/reservas/data/NagerDateApi.kt` y consulta `https://nagerholidays.com/api/v4/Holidays/CL/{year}`. La pantalla de nueva solicitud muestra feriados próximos y evita reservar en un feriado nacional. La app consulta el año actual y el siguiente; si no hay conexión con este servicio, muestra un aviso y permite continuar con la reserva.

Inspectoría General / TI: Panel administrativo para aprobar, rechazar o editar solicitudes, bloquear recintos por mantenimiento preventivo y gestionar informes institucionales.

---

# El Problema
En el colegio todo se pide hablando directamente con el encargado de TI o con los auxiliares. Esto genera varios problemas:

No hay registro de cuándo se solicitó la mantención ni quién la pidió.

Muchas cosas se quedan sin resolver o se olvidan en el camino.

No hay forma de priorizar lo urgente de lo que puede esperar.

Los profesores y funcionarios no tienen cómo saber en qué estado va su solicitud.

Superposición de horarios y reservas de espacios sin coordinación previa con la administración.

---

# La Solución al Problema
Crear la app móvil MPAZ Ticket para que:

Los funcionarios puedan crear solicitudes e ingresar tickets reportando fallas o reservas de espacios (categoría, ubicación, descripción, curso y cantidad de asistentes) y ver en qué estado van (pendiente, aprobada, rechazada).

El encargado de TI e Inspectoría tengan un panel para revisar, gestionar el estado de las peticiones, dejar motivos de rechazo y administrar la disponibilidad de las salas.

El equipo administrativo cuente con una limpieza automática de solicitudes resueltas tras 48 horas (2 días), manteniendo intactas las pendientes para su debida atención.

Lo que llevamos hecho en la app (Kotlin / Jetpack Compose)
Actualmente tenemos armada y sincronizada la estructura completa de la interfaz, la persistencia en la nube y la navegación por roles en Android:

---

# Navegacion y Roles
Sistema de autenticación seguro con registro validado de RUT chileno, dominios institucionales (@gmail.com) y requisitos estrictos de contraseña.

Selector y persistencia local de sesión para cambiar entre el rol de Solicitante e Inspectoría.

Barras de navegación superiores e inferiores adaptadas dinámicamente según el perfil actual, incorporando contadores en tiempo real para novedades y peticiones pendientes.

---

# Pantallas y Funcionalidades Implementadas
Solicitante:

Panel principal (ApplicantHomeScreen) con indicador de nuevos documentos PDF.

Catálogo de espacios (SpacesScreen) con verificación en tiempo real de disponibilidad por mantenimiento.

Formulario de nueva reserva (NewRequestScreen) con restricciones de calendario (mínimo desde el día siguiente) y validación de capacidades máximas por recinto.

Seguimiento de peticiones (MyRequestsScreen) con tarjetas dinámicas de novedad cuando la administración modifica o evalúa una solicitud.

Historial de reservas (HistoryScreen) y visor de detalle con opción de edición y eliminación manual.

Inspectoría / TI:

Panel general (InspectorHomeScreen) con control institucional.

Bandeja de solicitudes (PendingRequestsScreen) para aprobar o rechazar con motivo obligatorio.

Evaluación y revisión de antecedentes (RequestReviewScreen) con soporte para compartir comprobantes institucionales mediante aplicaciones externas.

Control de espacios y mantenimiento (SpaceManagementScreen) con restricciones de calendario a partir del día siguiente (minDate) y reactivación automática de recintos pasada la fecha y hora programada.

Historial general y reportes institucionales (BlockScheduleScreen).

Módulo de informes y documentos PDF (PdfDocumentsScreen) con subida y lectura sincronizada en tiempo real.

Ajustes de la aplicación (SettingsScreen) para alternar entre el tema del sistema, modo claro y modo oscuro.
