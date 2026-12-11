package cl.udec.cocinavecina.ui.seller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.udec.cocinavecina.data.ApiError
import cl.udec.cocinavecina.data.network.SalesHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException

class SellerHistoryViewModel(
    private val loadHistory: suspend (month: String?) -> Result<SalesHistory>,
    private val currentMonth: () -> YearMonth = { YearMonth.now(SANTIAGO) },
) : ViewModel() {
    private val mutableState = MutableStateFlow(SellerHistoryUiState())
    val uiState: StateFlow<SellerHistoryUiState> = mutableState.asStateFlow()

    init {
        load(month = null)
    }

    fun onRetry() = load(mutableState.value.requestedMonth)

    fun onPreviousMonthClick() {
        val month = mutableState.value.month ?: return
        if (mutableState.value.isLoading) return
        load(month.minusMonths(1).toString())
    }

    fun onNextMonthClick() {
        val current = mutableState.value
        val month = current.month ?: return
        if (current.isLoading || !current.canGoNext) return
        load(month.plusMonths(1).toString())
    }

    private fun load(month: String?) {
        mutableState.update { it.copy(requestedMonth = month, isLoading = true, loadError = null) }
        viewModelScope.launch {
            val result =
                try {
                    loadHistory(month)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            mutableState.update { state ->
                result.fold(
                    onSuccess = { history ->
                        val loaded = runCatching { YearMonth.parse(history.month) }.getOrNull()
                        state.copy(
                            history = history,
                            canGoNext = loaded != null && loaded.isBefore(currentMonth()),
                            isLoading = false,
                            loadError = null,
                        )
                    },
                    onFailure = { failure -> state.copy(isLoading = false, loadError = failure.toLoadMessage()) },
                )
            }
        }
    }

    private fun Throwable.toLoadMessage(): String =
        when ((this as? ApiError)?.code) {
            0 -> NO_CONNECTION
            403 -> NOT_A_SELLER
            else -> LOAD_ERROR
        }

    companion object {
        const val NO_CONNECTION = "Sin conexión. Revisa tu internet e inténtalo de nuevo."
        const val NOT_A_SELLER = "Solo las cuentas vendedoras tienen historial de ventas."
        const val LOAD_ERROR = "No pudimos cargar tu historial. Inténtalo de nuevo."
        private val SANTIAGO = ZoneId.of("America/Santiago")
    }
}
