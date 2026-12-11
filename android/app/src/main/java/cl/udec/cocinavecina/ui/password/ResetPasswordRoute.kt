package cl.udec.cocinavecina.ui.password

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.udec.cocinavecina.data.Repository
import cl.udec.cocinavecina.data.network.ResetPasswordRequest

@Composable
fun ResetPasswordRoute(
    repository: Repository,
    token: String,
    onFinished: () -> Unit,
) {
    val viewModel: ResetPasswordViewModel =
        viewModel(
            key = "reset-password-$token",
            factory =
                viewModelFactory {
                    initializer {
                        ResetPasswordViewModel(
                            token = token,
                            resetPassword = { value, password ->
                                repository.callEmpty { resetPassword(ResetPasswordRequest(value, password)) }
                            },
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = onFinished)
    ResetPasswordScreen(
        state = state,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onSaveClick = viewModel::onSaveClick,
        onFinished = onFinished,
    )
}
