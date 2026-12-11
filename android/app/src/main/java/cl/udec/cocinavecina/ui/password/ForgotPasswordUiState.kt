package cl.udec.cocinavecina.ui.password

data class ForgotPasswordUiState(
    val email: String = "",
    val isLoading: Boolean = false,
    val emailError: String? = null,
    val formError: String? = null,
    val successMessage: String? = null,
)
