package dev.platter.vinyl.ui.crates

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.platter.vinyl.ui.theme.PixelCornerShape
import dev.platter.vinyl.ui.theme.pixelBevelBorder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PermissionCrateHero(
    onGrantPermission: () -> Unit,
    onLoadDemoCrates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pixelBevelBorder(
                borderColor = colorScheme.outlineVariant.copy(alpha = 0.72f),
                cornerSize = 12.dp,
                stepSize = 2.dp,
                borderWidth = 1.5.dp
            ),
        shape = PixelCornerShape(cornerSize = 12.dp, stepSize = 2.dp),
        color = colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primaryContainer.copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(300f, 80f),
                        radius = 640f
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VinylCrateIllustration(
                    primary = colorScheme.primary,
                    secondary = colorScheme.secondary,
                    tertiary = colorScheme.tertiary,
                    surfaceHigh = colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(width = 188.dp, height = 112.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = CircleShape,
                    color = colorScheme.secondaryContainer.copy(alpha = 0.85f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "100% LOCAL AUDIO · PRIVATE BY DESIGN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Open your local record crates",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Platter plays only audio files stored on this device — FLAC, WAV, ALAC, and MP3 — with no accounts, no streaming, and internet used only for missing covers & lyrics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onGrantPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Grant Local Audio Access",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FilledTonalButton(
                    onClick = onLoadDemoCrates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Spin Demo Crates",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MiniTrustChip(icon = Icons.Rounded.Album, label = "FLAC · 24-bit")
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(colorScheme.outlineVariant)
                    )
                    MiniTrustChip(icon = Icons.Rounded.Lock, label = "On-Device Only")
                }
            }
        }
    }
}

@Composable
private fun MiniTrustChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun VinylCrateIllustration(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    surfaceHigh: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        val discCenter = Offset(w * 0.64f, h * 0.5f)
        val discRadius = h * 0.43f

        // Peeking translucent vinyl disc
        drawCircle(
            color = Color(0xFF141416),
            radius = discRadius,
            center = discCenter
        )
        drawCircle(
            color = primary.copy(alpha = 0.25f),
            radius = discRadius,
            center = discCenter
        )
        val grooveRadii = listOf(0.88f, 0.77f, 0.66f, 0.55f)
        grooveRadii.forEach { factor ->
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = discRadius * factor,
                center = discCenter,
                style = Stroke(width = 1.2f)
            )
        }
        drawCircle(
            color = tertiary.copy(alpha = 0.85f),
            radius = discRadius * 0.34f,
            center = discCenter
        )
        drawCircle(
            color = surfaceHigh,
            radius = discRadius * 0.08f,
            center = discCenter
        )

        // Back sleeve tilted subtly
        drawRoundRect(
            color = secondary.copy(alpha = 0.42f),
            topLeft = Offset(w * 0.14f, h * 0.06f),
            size = Size(h * 0.82f, h * 0.84f),
            cornerRadius = CornerRadius(18f, 18f)
        )

        // Front main cardboard album jacket
        val sleeveLeft = w * 0.21f
        val sleeveTop = h * 0.1f
        val sleeveSize = h * 0.8f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    primary.copy(alpha = 0.92f),
                    primary.copy(alpha = 0.68f),
                    tertiary.copy(alpha = 0.78f)
                ),
                start = Offset(sleeveLeft, sleeveTop),
                end = Offset(sleeveLeft + sleeveSize, sleeveTop + sleeveSize)
            ),
            topLeft = Offset(sleeveLeft, sleeveTop),
            size = Size(sleeveSize, sleeveSize),
            cornerRadius = CornerRadius(18f, 18f)
        )

        // Subtle cardboard spine crease
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(sleeveLeft + 10f, sleeveTop + 10f),
            end = Offset(sleeveLeft + 10f, sleeveTop + sleeveSize - 10f),
            strokeWidth = 2f
        )

        // Minimalist geometric artwork circle
        drawCircle(
            color = Color.Black.copy(alpha = 0.18f),
            radius = sleeveSize * 0.27f,
            center = Offset(sleeveLeft + sleeveSize * 0.54f, sleeveTop + sleeveSize * 0.46f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.82f),
            radius = sleeveSize * 0.16f,
            center = Offset(sleeveLeft + sleeveSize * 0.54f, sleeveTop + sleeveSize * 0.46f),
            style = Stroke(
                width = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
            )
        )

        // Fine bottom catalog bar
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(sleeveLeft + 18f, sleeveTop + sleeveSize - 22f),
            size = Size(sleeveSize * 0.42f, 5f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}
