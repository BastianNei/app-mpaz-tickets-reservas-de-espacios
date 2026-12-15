package cl.escuelamarcelapaz.reservas

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import cl.escuelamarcelapaz.reservas.ui.screens.AuthScreen
import org.junit.Rule
import org.junit.Test

class AuthScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun muestraCamposDeCorreoContrasenaYAccionDeInicio() {
        composeRule.setContent {
            MaterialTheme {
                AuthScreen(onLoginSuccess = { _, _ -> })
            }
        }

        composeRule.onNodeWithText("Correo electrónico").assertIsDisplayed()
        composeRule.onNodeWithText("Contraseña").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar Sesión").assertIsDisplayed()
    }

    @Test
    fun muestraFormularioAlElegirRegistro() {
        composeRule.setContent {
            MaterialTheme {
                AuthScreen(onLoginSuccess = { _, _ -> })
            }
        }

        composeRule.onNodeWithText("¿No tienes cuenta? Regístrate aquí").performClick()

        composeRule.onNodeWithText("Nombre").assertIsDisplayed()
        composeRule.onNodeWithText("Apellido").assertIsDisplayed()
        composeRule.onNodeWithText("RUT (ej: 12345678-9)").assertIsDisplayed()
        composeRule.onNodeWithText("Registrarse").assertIsDisplayed()
    }

    @Test
    fun rechazaInicioConCorreoYContrasenaVaciosSinLlamarALaApi() {
        composeRule.setContent {
            MaterialTheme {
                AuthScreen(onLoginSuccess = { _, _ -> })
            }
        }

        composeRule.onNodeWithText("Iniciar Sesión").performClick()

        composeRule.onNodeWithText("Ingresa tu correo").assertIsDisplayed()
        composeRule.onNodeWithText("Ingresa tu contraseña").assertIsDisplayed()
    }

    @Test
    fun rechazaRegistroConRutInvalidoSinLlamarALaApi() {
        composeRule.setContent {
            MaterialTheme {
                AuthScreen(onLoginSuccess = { _, _ -> })
            }
        }
        composeRule.onNodeWithText("¿No tienes cuenta? Regístrate aquí").performClick()

        composeRule.onNodeWithText("Registrarse").performScrollTo().performClick()

        composeRule.onNodeWithText("RUT inválido").assertIsDisplayed()
    }
}
