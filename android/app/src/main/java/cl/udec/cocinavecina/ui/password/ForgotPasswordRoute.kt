package cl.udec.cocinavecina.ui.password

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.udec.cocinavecina.data.Repository
import cl.udec.cocinavecina.data.network.ForgotPasswordRequest

@Composable
fun ForgotPasswordRoute(
    repository: Repository,
    onBack: () -> Unit,
) {
    val viewModel: ForgotPasswordViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        ForgotPasswordViewModel(
                            requestReset = { email -> repository.callEmpty { forgotPassword(ForgotPasswordRequest(email)) } },
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ForgotPasswordScreen(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onSendClick = viewModel::onSendClick,
        onBack = onBack,
    )
}
