package com.nisredvoznje.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nisredvoznje.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The QR modules for [text]: high error correction, so the logo in the middle doesn't stop it from scanning. */
private fun qrMatrix(text: String): BitMatrix = QRCodeWriter().encode(
    text, BarcodeFormat.QR_CODE, 0, 0,
    mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H, EncodeHintType.MARGIN to 0),
)

/** Material 3 Expressive "cookie": a circle with [bumps] soft scallops. */
private fun cookiePath(size: Size, bumps: Int = 9, depth: Float = 0.032f): Path {
    val cx = size.width / 2
    val cy = size.height / 2
    val r = size.minDimension / 2 * (1f - depth)
    return Path().apply {
        for (i in 0..360) {
            val t = i * PI.toFloat() / 180f
            val rr = r + size.minDimension / 2 * depth * cos(bumps * t)
            val x = cx + rr * cos(t)
            val y = cy + rr * sin(t)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/**
 * The QR code the expressive way: round dots, rounded corner squares and a logo in a scalloped shape,
 * in the theme's colors (always dark dots on a light shape, so every camera can read it).
 */
@Composable
fun ExpressiveQr(text: String, size: Dp, modifier: Modifier = Modifier) {
    val matrix = remember(text) { qrMatrix(text) }
    val cs = MaterialTheme.colorScheme
    val darkTheme = cs.surface.luminance() < 0.5f
    val back = if (darkTheme) cs.primary else cs.primaryContainer
    val dots = if (darkTheme) cs.onPrimary else cs.onPrimaryContainer
    val label = stringResource(R.string.pitch_qr_title)
    Box(modifier.size(size).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawPath(cookiePath(this.size), back)
            val n = matrix.width
            // The code sits inside the shape with room around it (the quiet zone)
            val codeSide = this.size.minDimension * 0.62f
            val m = codeSide / n
            val o = Offset((this.size.width - codeSide) / 2, (this.size.height - codeSide) / 2)
            fun finder(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
            val c0 = n / 2 - 3
            val c1 = n / 2 + 3
            for (y in 0 until n) for (x in 0 until n) {
                if (!matrix[x, y] || finder(x, y) || (x in c0..c1 && y in c0..c1)) continue
                drawCircle(dots, radius = m * 0.43f, center = Offset(o.x + (x + 0.5f) * m, o.y + (y + 0.5f) * m))
            }
            listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (fx, fy) ->
                val p = Offset(o.x + fx * m, o.y + fy * m)
                drawRoundRect(dots, p, Size(7 * m, 7 * m), CornerRadius(2.3f * m))
                drawRoundRect(back, p + Offset(m, m), Size(5 * m, 5 * m), CornerRadius(1.6f * m))
                drawRoundRect(dots, p + Offset(2 * m, 2 * m), Size(3 * m, 3 * m), CornerRadius(1.1f * m))
            }
        }
        // The app's mark in the middle
        Box(
            Modifier.size(size * 0.17f).background(dots, RoundedCornerShape(size * 0.05f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("NR", color = back, fontWeight = FontWeight.Black, fontSize = (size.value * 0.06f).sp, textAlign = TextAlign.Center)
        }
    }
}

/** Bottom sheet: the big QR to show a friend, with a line under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareQrSheet(link: String, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExpressiveQr(link, 260.dp)
            Text(stringResource(R.string.pitch_qr_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.pitch_qr_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
