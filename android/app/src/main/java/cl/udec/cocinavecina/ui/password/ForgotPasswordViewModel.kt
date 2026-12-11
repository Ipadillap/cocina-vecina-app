package cl.udec.cocinavecina.ui.password

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.udec.cocinavecina.data.ApiError
import cl.udec.cocinavecina.ui.login.LoginViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class ForgotPasswordViewModel(
    private val requestReset: suspend (email: String) -> Result<Unit>,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = mutableState.asStateFlow()

    fun onEmailChange(value: String) {
        mutableState.update { it.copy(email = value, emailError = null, formError = null) }
    }

    fun onSendClick() {
        val current = mutableState.value
        if (current.isLoading) return
        val email = current.email.trim()
        if (!LoginViewModel.isValidEmail(email)) {
            mutableState.update { it.copy(emailError = LoginViewModel.INVALID_EMAIL, formError = null) }
            return
        }
        mutableState.update { it.copy(isLoading = true, emailError = null, formError = null, successMessage = null) }
        viewModelScope.launch {
            val result =
                try {
                    requestReset(email)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            mutableState.update { state ->
                result.fold(
                    onSuccess = { state.copy(isLoading = false, successMessage = LINK_SENT) },
                    onFailure = { failure -> state.copy(isLoading = false, formError = failure.toFormError()) },
                )
            }
        }
    }

    private fun Throwable.toFormError(): String =
        when ((this as? ApiError)?.code) {
            0 -> NO_CONNECTION
            400, 422 -> LoginViewModel.INVALID_EMAIL
            else -> SERVER_ERROR
        }

    companion object {
        // La API responde 202 exista o no la cuenta, así que el mensaje no revela si el correo está registrado.
        const val LINK_SENT = "Si hay una cuenta activa con ese correo, te enviamos un enlace para elegir una nueva contraseña. Vence en 1 hora."
        const val NO_CONNECTION = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
        const val SERVER_ERROR = "Algo salió mal de nuestro lado. Inténtalo más tarde."
    }
}
