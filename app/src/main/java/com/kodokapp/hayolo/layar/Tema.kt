package com.kodokapp.hayolo.layar

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kodokapp.hayolo.R

val Kapur = Color(0xFFBFE0E4)
val KapurTua = Color(0xFF9CC9D0)
val Kilat = Color(0xFF17507A)
val Merah = Color(0xFFD8392B)
val Kuning = Color(0xFFFFC933)
val Tinta = Color(0xFF14242E)
val Hijau = Color(0xFF1F7A4D)
val AbuTanda = Color(0xFF5B6F7A)
val Redup = Color(0xFF455862)
val Kayu = Color(0xFFB87B45)
val KayuTua = Color(0xFF8F5A2D)

val Sudut = RoundedCornerShape(4.dp)

val LondrinaTebal = FontFamily(Font(R.font.londrina_tebal))
val Londrina = FontFamily(Font(R.font.londrina))
val Barlow = FontFamily(Font(R.font.barlow))
val BarlowTebal = FontFamily(Font(R.font.barlow_tebal))

val GayaIsi = TextStyle(fontFamily = Barlow, fontSize = 17.sp, lineHeight = 24.sp)
val GayaTebal = TextStyle(fontFamily = BarlowTebal, fontSize = 17.sp, lineHeight = 24.sp)
val GayaTombol = TextStyle(fontFamily = BarlowTebal, fontSize = 18.sp, lineHeight = 22.sp)
val GayaSubjudul = TextStyle(fontFamily = Londrina, fontSize = 28.sp, lineHeight = 32.sp)

@Composable
fun TemaHayolo(isi: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Kilat, onPrimary = Color.White,
        background = Kapur, onBackground = Tinta,
        surface = Kapur, onSurface = Tinta, onSurfaceVariant = Tinta,
    ),
    typography = Typography(bodyLarge = GayaIsi),
    content = isi,
)
