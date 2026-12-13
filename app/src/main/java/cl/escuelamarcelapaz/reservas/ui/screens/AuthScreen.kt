package cl.escuelamarcelapaz.reservas.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cl.escuelamarcelapaz.reservas.ui.navigation.AppRole
import cl.escuelamarcelapaz.reservas.data.ReservasApi

private fun validarRutChileno(rut: String): Boolean {
    val cleanRut = rut.replace(".", "").replace("-", "").uppercase()
    if (cleanRut.length < 8) return false
    val cuerpo = cleanRut.dropLast(1)
    val dvIngresado = cleanRut.last()
    var suma = 0
    var multiplicador = 2
    for (i in cuerpo.reversed()) {
        val digito = i.toString().toIntOrNull() ?: return false
        suma += digito * multiplicador
        multiplicador = if (multiplicador < 7) multiplicador + 1 else 2
    }
    val resto = 11 - (suma % 11)
    val dvEsperado = when (resto) {
        11 -> '0'
        10 -> 'K'
        else -> resto.toString()[0]
    }
    return dvIngresado == dvEsperado
}

private fun validarPasswordRequisitos(pass: String): String? {
    if (pass.length < 8) return "La contraseña debe tener al menos 8 caracteres"
    if (!pass.any { it.isUpperCase() }) return "Debe contener al menos una letra mayúscula"
    if (pass.count { it.isDigit() } < 2) return "Debe contener al menos 2 números"
    if (!pass.any { !it.isLetterOrDigit() }) return "Debe contener al menos 1 símbolo (ej: @, #, $, !)"
    return null
}

@Composable
fun AuthScreen(
    onLoginSuccess: (String, AppRole) -> Unit,
    modifier: Modifier = Modifier
) {
    var verClave by remember { mutableStateOf(false) }
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var isRegister by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var rut by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var forgotEmail by remember { mutableStateOf("") }
    var forgotMsg by remember { mutableStateOf("") }

    var firstNameError by remember { mutableStateOf("") }
    var lastNameError by remember { mutableStateOf("") }
    var rutError by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf("") }
    var confirmPasswordError by remember { mutableStateOf("") }

    var generalError by remember { mutableStateOf("") }
    var successMsg by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    fun limpiarErrores() {
        firstNameError = ""
        lastNameError = ""
        rutError = ""
        emailError = ""
        passwordError = ""
        confirmPasswordError = ""
        generalError = ""
        successMsg = ""
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = MaterialTheme.colorScheme.primary) {
                Text("🏫", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(20.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("Escuela Marcela Paz", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (isRegister) "Crea tu cuenta para reservar" else "Ingresa para reservar espacios",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))

            ElevatedCard(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isRegister, onClick = { isRegister = false; limpiarErrores() }, label = { Text("Iniciar sesión") })
                        FilterChip(selected = isRegister, onClick = { isRegister = true; limpiarErrores() }, label = { Text("Registrarme") })
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    if (isRegister) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { if (it.all { char -> char.isLetter() || char.isWhitespace() }) firstName = it },
                            label = { Text("Nombre") },
                            isError = firstNameError.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (firstNameError.isNotBlank()) Text(firstNameError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { if (it.all { char -> char.isLetter() || char.isWhitespace() }) lastName = it },
                            label = { Text("Apellido") },
                            isError = lastNameError.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (lastNameError.isNotBlank()) Text(lastNameError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = rut,
                            onValueChange = { rut = it },
                            label = { Text("RUT (ej: 12345678-9)") },
                            isError = rutError.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (rutError.isNotBlank()) Text(rutError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.trim() },
                        label = { Text("Correo electrónico") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = emailError.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (emailError.isNotBlank()) Text(emailError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Contraseña") },
                        visualTransformation = if (verClave) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { TextButton(onClick = { verClave = !verClave }) { Text(if (verClave) "Ocultar" else "Ver") } },
                        isError = passwordError.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (passwordError.isNotBlank()) Text(passwordError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (isRegister) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirmar contraseña") },
                            visualTransformation = if (verClave) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = { TextButton(onClick = { verClave = !verClave }) { Text(if (verClave) "Ocultar" else "Ver") } },
                            isError = confirmPasswordError.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (confirmPasswordError.isNotBlank()) Text(confirmPasswordError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (generalError.isNotBlank()) {
                        Text(generalError, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (successMsg.isNotBlank()) {
                        Text(successMsg, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(
                        onClick = {
                            limpiarErrores()
                            var tieneError = false
                            if (isRegister) {
                                if (firstName.trim().length < 3) { firstNameError = "Mínimo 3 letras"; tieneError = true }
                                if (lastName.trim().length < 3) { lastNameError = "Mínimo 3 letras"; tieneError = true }
                                if (!validarRutChileno(rut)) { rutError = "RUT inválido"; tieneError = true }
                                if (!email.lowercase().endsWith("@gmail.com")) { emailError = "Debe ser @gmail.com"; tieneError = true }
                                val errPass = validarPasswordRequisitos(password)
                                if (errPass != null) { passwordError = errPass; tieneError = true }
                                else if (password != confirmPassword) { confirmPasswordError = "No coinciden"; tieneError = true }

                                if (tieneError) return@Button
                                isLoading = true
                                val userMap = hashMapOf(
                                    "username" to email.lowercase(),
                                    "firstName" to firstName.trim(),
                                    "lastName" to lastName.trim(),
                                    "rut" to rut.trim(),
                                    "email" to email.lowercase(),
                                    "password" to password
                                )
                                ReservasApi.registerUser(userMap) { error ->
                                    isLoading = false
                                    if (error != null) {
                                        if (error is ReservasApi.ApiException && error.status == 409) emailError = "El correo ya está registrado"
                                        else generalError = error.message ?: "Error al registrar"
                                    } else {
                                        successMsg = "Cuenta creada. Inicia sesión."
                                        isRegister = false
                                        password = ""
                                        confirmPassword = ""
                                    }
                                }
                            } else {
                                if (email.isBlank()) { emailError = "Ingresa tu correo"; tieneError = true }
                                if (password.isBlank()) { passwordError = "Ingresa tu contraseña"; tieneError = true }
                                if (tieneError) return@Button

                                isLoading = true
                                ReservasApi.login(email.lowercase(), password) { user, error ->
                                    isLoading = false
                                    if (error != null || user == null) {
                                        generalError = error?.message ?: "Correo o contraseña incorrectos"
                                    } else {
                                        val roleName = user.optString("role", AppRole.SOLICITANTE.name)
                                        val role = if (roleName == AppRole.INSPECTORIA.name) AppRole.INSPECTORIA else AppRole.SOLICITANTE
                                        onLoginSuccess(email.lowercase(), role)
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isLoading) "Cargando..." else if (isRegister) "Registrarse" else "Iniciar Sesión")
                    }

                    if (!isRegister) {
                        TextButton(onClick = { showForgotDialog = true }) {
                            Text("¿Olvidaste tu contraseña?")
                        }
                    }

                    TextButton(onClick = { isRegister = !isRegister; limpiarErrores() }) {
                        Text(if (isRegister) "¿Ya tienes cuenta? Inicia sesión" else "¿No tienes cuenta? Regístrate aquí")
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false; forgotMsg = "" },
            title = { Text("Recuperar Contraseña") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Escribe tu correo y envía la petición a administración para que restablezcan tu clave.")
                    OutlinedTextField(
                        value = forgotEmail,
                        onValueChange = { forgotEmail = it },
                        label = { Text("Correo electrónico") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (forgotMsg.isNotBlank()) Text(forgotMsg, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!forgotEmail.contains("@")) {
                        forgotMsg = "Ingresa un correo válido"
                        return@Button
                    }
                    val correoAdmin = "" // poner aquí el correo de administración
                    val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$correoAdmin"))
                        .putExtra(android.content.Intent.EXTRA_SUBJECT, "Restablecer contraseña")
                        .putExtra(android.content.Intent.EXTRA_TEXT, "Hola, necesito restablecer la clave de mi cuenta: ${forgotEmail.trim()}")
                    try {
                        contexto.startActivity(intent)
                    } catch (e: android.content.ActivityNotFoundException) {
                        forgotMsg = "No hay una app de correo instalada"
                    }
                }) {
                    Text("Enviar correo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false; forgotMsg = "" }) {
                    Text("Cerrar")
                }
            }
        )
    }
}
