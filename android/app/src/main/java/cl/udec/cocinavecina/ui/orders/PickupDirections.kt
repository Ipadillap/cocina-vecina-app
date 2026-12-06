package cl.udec.cocinavecina.ui.orders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Formas de llegar al punto de retiro que se ofrecen en "Cómo llegar". */
enum class DirectionsOption(val label: String, val icon: ImageVector) {
    GOOGLE_MAPS("Google Maps", Icons.Filled.Place),
    WAZE("Waze", Icons.AutoMirrored.Filled.Send),
    OTHER_APP("Otra app de mapas", Icons.Filled.Share),
    COPY_ADDRESS("Copiar dirección", Icons.AutoMirrored.Filled.List),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectionsSheet(
    address: String,
    onOptionClick: (DirectionsOption) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "Cómo llegar",
                modifier = Modifier.padding(horizontal = 24.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                address,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 8.dp),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DirectionsOption.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onOptionClick(option)
                            onDismiss()
                        }
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(option.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(option.label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/**
 * Abre la opción elegida. Google Maps y Waze usan enlaces https, así que funcionan aunque la app no esté
 * instalada (se abren en el navegador).
 */
fun openDirections(
    context: Context,
    option: DirectionsOption,
    latitude: Double,
    longitude: Double,
    address: String,
) {
    val target =
        when (option) {
            DirectionsOption.GOOGLE_MAPS ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"))
            DirectionsOption.WAZE ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul?ll=$latitude,$longitude&navigate=yes"))
            DirectionsOption.OTHER_APP -> {
                val label = Uri.encode(address)
                val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($label)"))
                Intent.createChooser(geo, "Abrir con")
            }
            DirectionsOption.COPY_ADDRESS -> {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Dirección de retiro", address))
                Toast.makeText(context, "Dirección copiada", Toast.LENGTH_SHORT).show()
                return
            }
        }
    runCatching { context.startActivity(target) }
        .onFailure { Toast.makeText(context, "No encontramos una app para abrir el mapa", Toast.LENGTH_SHORT).show() }
}
