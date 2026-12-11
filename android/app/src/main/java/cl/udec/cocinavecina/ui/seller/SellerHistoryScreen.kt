package cl.udec.cocinavecina.ui.seller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.udec.cocinavecina.data.network.SaleItem
import cl.udec.cocinavecina.data.network.SalesDay
import cl.udec.cocinavecina.data.network.SalesHistory
import cl.udec.cocinavecina.ui.common.Format
import cl.udec.cocinavecina.ui.theme.CocinaVecinaTheme

@Composable
fun SellerHistoryScreen(
    state: SellerHistoryUiState,
    onRetry: () -> Unit,
    onPreviousMonthClick: () -> Unit,
    onNextMonthClick: () -> Unit,
) {
    val history = state.history
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when {
            history != null -> {
                MonthSelector(state, history, onPreviousMonthClick, onNextMonthClick)
                state.loadError?.let {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(it, modifier = Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetry) { Text("Reintentar", fontWeight = FontWeight.SemiBold) }
                    }
                }
                HistoryContent(history)
            }
            state.isLoading ->
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            else ->
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        state.loadError ?: SellerHistoryViewModel.LOAD_ERROR,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onRetry) { Text("Reintentar", fontWeight = FontWeight.SemiBold) }
                }
        }
    }
}

@Composable
private fun MonthSelector(
    state: SellerHistoryUiState,
    history: SalesHistory,
    onPreviousMonthClick: () -> Unit,
    onNextMonthClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPreviousMonthClick, enabled = !state.isLoading) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Mes anterior")
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                state.month?.let(Format::monthYear) ?: history.month,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        IconButton(onClick = onNextMonthClick, enabled = state.canGoNext && !state.isLoading) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Mes siguiente")
        }
    }
}

@Composable
private fun HistoryContent(history: SalesHistory) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryTile("Ingresos", Format.pesos(history.totalIncome.toInt()), Modifier.weight(1f), highlighted = true)
                SummaryTile("Entregados", "${history.deliveredOrders}", Modifier.weight(1f))
                SummaryTile("Publicadas", "${history.offersPublished}", Modifier.weight(1f))
            }
        }
        if (history.sales.isEmpty()) {
            item {
                Text(
                    "No hay ventas entregadas en este mes.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            item { SectionTitle("Por día") }
            items(history.days, key = { "day-${it.date}" }) { day -> DayRow(day) }
            item { SectionTitle("Ventas") }
            items(history.sales, key = { "sale-${it.orderId}" }) { sale -> SaleRow(sale) }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = if (highlighted) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 8.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DayRow(day: SalesDay) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                runCatching { Format.localDate(day.date) }.getOrDefault(day.date),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (day.orders == 1) "1 pedido" else "${day.orders} pedidos",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(Format.pesos(day.income.toInt()), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun SaleRow(sale: SaleItem) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(sale.offerTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                val portions = if (sale.portions == 1) "1 porción" else "${sale.portions} porciones"
                val deliveredAt = runCatching { "${Format.date(sale.deliveredAt)} ${Format.clockTime(sale.deliveredAt)}" }.getOrNull()
                Text(
                    listOfNotNull("$portions a ${Format.pesos(sale.unitPrice)}", deliveredAt).joinToString(" · "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(Format.pesos(sale.total.toInt()), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private fun previewState() =
    SellerHistoryUiState(
        history =
            SalesHistory(
                month = "2026-11",
                offersPublished = 4,
                deliveredOrders = 2,
                totalIncome = 12_400,
                days = listOf(SalesDay("2026-11-12", 1, 6_400), SalesDay("2026-11-13", 1, 6_000)),
                sales =
                    listOf(
                        SaleItem(11, 3, "Charquicán con huevo frito", 3_200, 2, 6_400, "2026-11-12T16:30:00Z"),
                        SaleItem(14, 5, "Empanadas de pino", 3_000, 2, 6_000, "2026-11-13T17:10:00Z"),
                    ),
            ),
        canGoNext = true,
        isLoading = false,
    )

@Preview(showBackground = true, heightDp = 800, widthDp = 390)
@Composable
private fun SellerHistoryScreenPreview() {
    CocinaVecinaTheme {
        SellerHistoryScreen(previewState(), {}, {}, {})
    }
}
