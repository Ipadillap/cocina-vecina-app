package cl.udec.cocinavecina.ui.seller

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.udec.cocinavecina.data.Repository

@Composable
fun SellerHistoryRoute(repository: Repository) {
    val viewModel: SellerHistoryViewModel =
        viewModel(
            factory =
                viewModelFactory {
                    initializer {
                        SellerHistoryViewModel(
                            loadHistory = { month -> repository.call { sellerHistory(month) } },
                        )
                    }
                },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SellerHistoryScreen(
        state = state,
        onRetry = viewModel::onRetry,
        onPreviousMonthClick = viewModel::onPreviousMonthClick,
        onNextMonthClick = viewModel::onNextMonthClick,
    )
}
