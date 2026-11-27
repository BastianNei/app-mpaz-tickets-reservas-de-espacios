## Ejecución de la aplicación

Antes de iniciar la aplicación en el emulador, debes ejecutar la API de Spring Boot incluida en la carpeta `reservas-api`. La app necesita que la API esté encendida para iniciar sesión y realizar operaciones como crear, consultar o eliminar solicitudes.

1. Inicia la API siguiendo las instrucciones de configuración de Firebase indicadas en la sección **Backend Spring Boot**.
2. Comprueba en la consola que Spring Boot inició correctamente y está escuchando en el puerto `8080`.
3. Mantén la API ejecutándose mientras usas la aplicación.
4. Luego, inicia la aplicación Android desde Android Studio.

En el emulador, la app se conecta a la API mediante `http://10.0.2.2:8080/api`. Si la API está apagada, la aplicación no podrá conectarse y las operaciones que dependen de ella pueden fallar.

# MPAZ Ticket: reservas de espacios

Aplicación Android para gestionar solicitudes y reservas de espacios del Colegio Marcela Paz. Permite a los usuarios solicitar recintos y hacer seguimiento de sus solicitudes, mientras Inspectoría administra las reservas, los espacios y los documentos institucionales.

## Tecnologías

- Kotlin y Jetpack Compose para la aplicación Android.
- Spring Boot para la API REST del proyecto.
- Firebase Admin SDK y Cloud Firestore para almacenar los datos desde el backend.
- Retrofit para consultar la API externa de feriados de Chile.

## Arquitectura

La aplicación se comunica con una API propia desarrollada con Spring Boot. Esa API se conecta a Firebase Firestore y Cloud Storage usando Firebase Admin SDK.

La consulta de feriados de Chile se realiza desde la aplicación Android mediante Retrofit, usando el servicio externo Nager.Date.

<img width="499" height="23" alt="image" src="https://github.com/user-attachments/assets/c2555cda-abdc-4131-a61b-0d6a7e588ef3" />
<img width="500" height="68" alt="image" src="https://github.com/user-attachments/assets/eb5c9d33-6eaa-4d1d-87a7-1265468c92e5" />


### Ejecutar en Windows con PowerShell esto en el api de release configurar esto:

Abre PowerShell en la carpeta principal del proyecto y configura las variables. Reemplaza las rutas y valores de ejemplo por los de tu proyecto Firebase:

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "C:\ruta-segura\firebase-admin.json"
$env:FIREBASE_PROJECT_ID = "ID_DE_TU_PROYECTO_FIREBASE"
$env:FIREBASE_STORAGE_BUCKET = "NOMBRE_DE_TU_BUCKET"
$env:JWT_SECRET = "escribe-un-secreto-propio-de-al-menos-32-caracteres"

