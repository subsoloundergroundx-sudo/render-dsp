package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkGray
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.LightGray
import com.example.ui.theme.White
import kotlin.math.*

@Composable
fun PhaseMeterCanvas(
    vectorData: FloatArray,
    trigger: Int,
    modifier: Modifier = Modifier
) {
    var correlation by remember { mutableFloatStateOf(1.0f) }
    var monoBalance by remember { mutableFloatStateOf(0.0f) }

    LaunchedEffect(trigger) {
        if (vectorData.size >= 512) {
            var sumLR = 0.0
            var sumLL = 0.0
            var sumRR = 0.0
            for (i in 0 until 256) {
                val l = vectorData[i * 2]
                val r = vectorData[i * 2 + 1]
                sumLR += l * r
                sumLL += l * l
                sumRR += r * r
            }
            val denom = sqrt(sumLL * sumRR)
            val corr = if (denom > 1e-6) (sumLR / denom).toFloat().coerceIn(-1f, 1f) else 1.0f
            // Exponential smoothing
            correlation += 0.25f * (corr - correlation)
            monoBalance = if (sumLL + sumRR > 1e-6) ((sumLL - sumRR) / (sumLL + sumRR)).toFloat().coerceIn(-1f, 1f) else 0f
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0C0E14))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Phase correlation gauge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = min(cx, cy) * 0.85f

                // Semi-circular dial
                drawArc(
                    color = Color(0xFF1E2533),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r * 0.5f),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 8f)
                )

                // Active correlation angle (180deg = -1, 270deg = 0, 360deg = +1)
                val angleDeg = 180f + ((correlation + 1f) * 0.5f) * 180f
                val rad = Math.toRadians(angleDeg.toDouble())
                val needleX = cx + (r * cos(rad)).toFloat()
                val needleY = (cy - r * 0.5f + r) + (r * sin(rad)).toFloat()

                val needleColor = when {
                    correlation >= 0.4f -> EmeraldGreen
                    correlation >= 0.0f -> Color(0xFFFFD54F)
                    else -> Color(0xFFFF5252)
                }

                drawLine(
                    color = needleColor,
                    start = Offset(cx, cy - r * 0.5f + r),
                    end = Offset(needleX, needleY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = White, radius = 5f, center = Offset(cx, cy - r * 0.5f + r))
            }
        }

        // Horizontal Phase Correlation Bar
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("-1 (Out of Phase)", color = Color(0xFFFF5252), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                Text("0", color = LightGray, fontSize = 7.5.sp)
                Text("+1 (In Phase)", color = EmeraldGreen, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF161B24))
            ) {
                // Center line
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .align(Alignment.Center)
                        .background(DarkGray)
                )
                val norm = ((correlation + 1f) * 0.5f).coerceIn(0f, 1f)
                val color = if (correlation >= 0f) EmeraldGreen else Color(0xFFFF5252)
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(norm)
                        .background(color)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CORRELATION: " + String.format(java.util.Locale.US, "%+.2f", correlation),
                    color = if (correlation >= 0f) EmeraldGreen else Color(0xFFFF5252),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (correlation >= 0.35f) "MONO COMPATIBLE" else if (correlation >= 0.0f) "ACCEPTABLE" else "PHASE CANCELLATION RISK",
                    color = if (correlation >= 0.35f) EmeraldGreen else if (correlation >= 0f) Color(0xFFFFD54F) else Color(0xFFFF5252),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
