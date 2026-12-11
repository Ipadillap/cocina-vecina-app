package cl.udec.cocinavecina.ui.password

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.udec.cocinavecina.data.ApiError
import cl.udec.cocinavecina.ui.signup.SignUpViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class ResetPasswordViewModel(
    private val token: String,
    private val resetPassword: suspend (token: String, password: String) -> Result<Unit>,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ResetPasswordUiState())
    val uiState: StateFlow<ResetPasswordUiState> = mutableState.asStateFlow()

    fun onPasswordChange(value: String) {
        mutableState.update { it.copy(password = value, passwordError = null, confirmPasswordError = null, formError = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        mutableState.update { it.copy(confirmPassword = value, confirmPasswordError = null, formError = null) }
    }

    fun onSaveClick() {
        val current = mutableState.value
        if (current.isLoading || current.isDone) return
        val passwordError = if (SignUpViewModel.isStrongPassword(current.password)) null else SignUpViewModel.WEAK_PASSWORD
        val confirmPasswordError = if (current.confirmPassword == current.password) null else SignUpViewModel.PASSWORDS_DIFFER
        if (passwordError != null || confirmPasswordError != null) {
            mutableState.update { it.copy(passwordError = passwordError, confirmPasswordError = confirmPasswordError, formError = null) }
            return
        }
        mutableState.update { it.copy(isLoading = true, passwordError = null, confirmPasswordError = null, formError = null) }
        viewModelScope.launch {
            val result =
                try {
                    resetPassword(token, current.password)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            mutableState.update { state ->
                result.fold(
                    // La clave se vacía: ya no hace falta y no debe quedar en el estado.
                    onSuccess = { ResetPasswordUiState(isDone = true) },
                    onFailure = { failure -> failure.toFailedState(state) },
                )
            }
        }
    }

    private fun Throwable.toFailedState(state: ResetPasswordUiState): ResetPasswordUiState {
        val error = this as? ApiError ?: return state.copy(isLoading = false, formError = SERVER_ERROR)
        return when (error.code) {
            0 -> state.copy(isLoading = false, formError = NO_CONNECTION)
            409 -> state.copy(isLoading = false, formError = LINK_EXPIRED)
            403 -> state.copy(isLoading = false, formError = ACCOUNT_INACTIVE)
            400, 422 ->
                state.copy(
                    isLoading = false,
                    passwordError = error.fieldError(PASSWORD_FIELD),
                    formError = error.otherErrors(PASSWORD_FIELD).joinToString(" ").ifBlank { null },
                )
            else -> state.copy(isLoading = false, formError = SERVER_ERROR)
        }
    }

    companion object {
        const val LINK_EXPIRED = "El enlace no es válido o ya venció. Pide uno nuevo desde \"¿Olvidaste tu clave?\"."
        const val ACCOUNT_INACTIVE = "La cuenta no está activa."
        const val NO_CONNECTION = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
        const val SERVER_ERROR = "Algo salió mal de nuestro lado. Inténtalo más tarde."
        const val DONE = "Contraseña actualizada. Ya puedes iniciar sesión con la nueva."
        private const val PASSWORD_FIELD = "password"
    }
}
