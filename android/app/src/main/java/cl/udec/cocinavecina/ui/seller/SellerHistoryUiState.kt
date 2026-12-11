package cl.udec.cocinavecina.ui.seller

import cl.udec.cocinavecina.data.network.SalesHistory
import java.time.YearMonth

data class SellerHistoryUiState(
    val history: SalesHistory? = null,
    /** Mes que se pidió al servidor; null significa el mes actual, que el servidor resuelve en America/Santiago. */
    val requestedMonth: String? = null,
    val canGoNext: Boolean = false,
    val isLoading: Boolean = true,
    val loadError: String? = null,
) {
    val month: YearMonth?
        get() = history?.month?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
}
