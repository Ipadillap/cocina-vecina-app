package cl.udec.cocinavecina.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.udec.cocinavecina.R

private val LogoGreen = Color(0xFF1E4034)
private val LogoCream = Color(0xFFF0F2EC)
private val LogoOrange = Color(0xFFF2711C)
private val LogoInk = Color(0xFF13241E)

/** Solo el símbolo (plato con vapor). Úsalo en íconos, avatares o donde no quepa el texto. */
@Composable
fun CocinaVecinaMark(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    Image(
        painter = painterResource(id = R.drawable.ic_launcher),
        contentDescription = "Logo CocinaVecina",
        modifier = modifier.size(size)
    )
}

/** Logo completo: símbolo + nombre. */
@Composable
fun CocinaVecinaLogo(
    modifier: Modifier = Modifier,
    markSize: Dp = 34.dp,
    textColor: Color = LogoInk,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CocinaVecinaMark(size = markSize)
        Text(
            text = "CocinaVecina",
            color = textColor,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.21).sp,
        )
    }
}
