package cl.udec.cocinavecina.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.udec.cocinavecina.location.Coordinate
import cl.udec.cocinavecina.ui.components.BackTopBar
import cl.udec.cocinavecina.ui.explore.OffersMap

private const val PICKUP_ZOOM = 17.0

/** Mapa a pantalla completa con el punto de retiro de un pedido. */
@Composable
fun PickupMapScreen(
    latitude: Double,
    longitude: Double,
    address: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var showDirections by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        BackTopBar("Punto de retiro", onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            OffersMap(
                center = Coordinate(latitude, longitude),
                zoom = PICKUP_ZOOM,
                offers = emptyList(),
                onOfferClick = {},
                modifier = Modifier.fillMaxSize(),
                interactive = true,
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 6.dp,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dirección", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(address, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Button(
                        onClick = { showDirections = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Cómo llegar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    if (showDirections) {
        DirectionsSheet(
            address = address,
            onOptionClick = { option -> openDirections(context, option, latitude, longitude, address) },
            onDismiss = { showDirections = false },
        )
    }
}
