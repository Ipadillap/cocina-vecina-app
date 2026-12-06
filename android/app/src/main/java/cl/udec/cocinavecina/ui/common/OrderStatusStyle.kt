package cl.udec.cocinavecina.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colores de fondo y de texto para un estado de pedido. */
data class StatusColors(val container: Color, val content: Color)

private val ReadyContainer = Color(0xFFFFE9A8)
private val ReadyContent = Color(0xFF6B4E00)
private val NotPickedUpContainer = Color(0xFFFADBD8)
private val DeliveredContainer = Color(0xFFDCEFE3)
private val DeliveredContent = Color(0xFF2F8F5B)

/**
 * Semáforo de estados del pedido: listo para retiro = amarillo, no retirado = rojo, entregado = verde.
 * Aceptado usa el naranjo de la marca (en curso) y cancelado queda en gris.
 */
@Composable
fun orderStatusColors(status: String): StatusColors =
    when (status) {
        "READY_FOR_PICKUP" -> StatusColors(ReadyContainer, ReadyContent)
        "NOT_PICKED_UP" -> StatusColors(NotPickedUpContainer, MaterialTheme.colorScheme.error)
        "DELIVERED" -> StatusColors(DeliveredContainer, DeliveredContent)
        "ACCEPTED" -> StatusColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        else -> StatusColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

@Composable
fun OrderStatusChip(
    status: String,
    modifier: Modifier = Modifier,
) {
    val colors = orderStatusColors(status)
    Text(
        Format.orderStatus(status),
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(colors.container)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = colors.content,
    )
}
