package com.telefam.company.app.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.telefam.company.app.R
import com.telefam.company.app.ui.theme.TelefamCrimsonBright
import com.telefam.company.app.ui.theme.TelefamCrimsonDeep
import com.telefam.company.app.ui.theme.TelefamEmeraldBright
import com.telefam.company.app.ui.theme.TelefamEmeraldDark
import com.telefam.company.app.ui.theme.TelefamEmeraldGlow
import com.telefam.company.app.ui.theme.TelefamEmeraldMid
import com.telefam.company.app.ui.theme.TelefamWaveRedBottom
import com.telefam.company.app.ui.theme.TelefamWaveRedTop
import com.telefam.company.app.ui.theme.TelefamWhite

@Composable
fun TelefamWaveBackground(modifier: Modifier = Modifier) {
    val bgColor = MaterialTheme.colorScheme.background
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(color = bgColor)

        // Top crimson wave matching reference image silhouette
        val topWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.068f)
            cubicTo(
                w * 0.72f, h * 0.072f,
                w * 0.56f, h * 0.022f,
                w * 0.34f, h * 0.024f
            )
            cubicTo(
                w * 0.16f, h * 0.026f,
                w * 0.06f, h * 0.056f,
                0f, h * 0.062f
            )
            close()
        }
        drawPath(
            path = topWave,
            brush = Brush.verticalGradient(
                colors = listOf(TelefamCrimsonDeep, TelefamWaveRedTop),
                startY = 0f,
                endY = h * 0.08f
            )
        )

        // Bottom crimson wave matching reference image double crest
        val bottomWave = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.815f)
            cubicTo(
                w * 0.18f, h * 0.79f,
                w * 0.34f, h * 0.875f,
                w * 0.54f, h * 0.845f
            )
            cubicTo(
                w * 0.74f, h * 0.815f,
                w * 0.88f, h * 0.835f,
                w, h * 0.862f
            )
            lineTo(w, h)
            close()
        }
        drawPath(
            path = bottomWave,
            brush = Brush.verticalGradient(
                colors = listOf(TelefamWaveRedTop, TelefamWaveRedBottom),
                startY = h * 0.78f,
                endY = h
            )
        )
    }
}

@Composable
fun TelefamLogoCircle(
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val desc = stringResource(R.string.cd_telefam_logo)
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation = 10.dp, shape = CircleShape, ambientColor = TelefamCrimsonDeep)
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFF2424), TelefamCrimsonBright, TelefamCrimsonDeep),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            // Crisp tilted paper plane pointing upper-right matching reference logo
            val upperWing = Path().apply {
                moveTo(w * 0.06f, h * 0.48f)
                lineTo(w * 0.94f, h * 0.08f)
                lineTo(w * 0.34f, h * 0.58f)
                close()
            }
            val lowerWing = Path().apply {
                moveTo(w * 0.94f, h * 0.08f)
                lineTo(w * 0.66f, h * 0.90f)
                lineTo(w * 0.42f, h * 0.64f)
                close()
            }
            val innerFold = Path().apply {
                moveTo(w * 0.34f, h * 0.58f)
                lineTo(w * 0.94f, h * 0.08f)
                lineTo(w * 0.42f, h * 0.64f)
                lineTo(w * 0.36f, h * 0.80f)
                close()
            }
            drawPath(upperWing, color = TelefamWhite)
            drawPath(lowerWing, color = TelefamWhite)
            drawPath(innerFold, color = Color(0xFFFFD8D8))
        }
    }
}

@Composable
fun TelefamGlowingShieldCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shieldDesc = stringResource(R.string.cd_security_shield)

    Box(
        modifier = modifier.padding(top = 24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        // Outer ambient emerald glow + metallic bevel frame + crisp white inner card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = TelefamEmeraldGlow,
                    spotColor = TelefamEmeraldBright
                )
                .clip(RoundedCornerShape(24.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            TelefamEmeraldBright,
                            TelefamEmeraldDark,
                            TelefamEmeraldMid,
                            TelefamEmeraldDark,
                            TelefamEmeraldBright
                        )
                    )
                )
                .padding(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 20.dp, end = 20.dp, top = 34.dp, bottom = 20.dp),
                content = content
            )
        }

        // Overlapping green metallic shield badge centered at top border
        Box(
            modifier = Modifier
                .offset(y = (-24).dp)
                .size(width = 48.dp, height = 52.dp)
                .semantics { contentDescription = shieldDesc },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val shieldPath = Path().apply {
                    moveTo(w * 0.50f, h * 0.04f)
                    lineTo(w * 0.92f, h * 0.19f)
                    cubicTo(w * 0.92f, h * 0.56f, w * 0.76f, h * 0.80f, w * 0.50f, h * 0.96f)
                    cubicTo(w * 0.24f, h * 0.80f, w * 0.08f, h * 0.56f, w * 0.08f, h * 0.19f)
                    close()
                }
                // Soft green glow behind shield
                drawPath(
                    path = shieldPath,
                    color = TelefamEmeraldGlow.copy(alpha = 0.28f),
                    style = Stroke(width = 8.dp.toPx(), join = StrokeJoin.Round)
                )
                drawPath(
                    path = shieldPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF14E030), TelefamEmeraldMid, TelefamEmeraldDark)
                    )
                )
                drawPath(
                    path = shieldPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF9BFF7A), Color(0xFF28D63E))
                    ),
                    style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round)
                )
            }
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = TelefamWhite,
                modifier = Modifier
                    .size(26.dp)
                    .offset(y = (-1).dp)
            )
        }
    }
}

@Composable
fun TelefamPrimaryButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .shadow(
                elevation = if (enabled) 6.dp else 1.dp,
                shape = shape,
                ambientColor = TelefamCrimsonDeep
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = if (enabled) {
                        listOf(Color(0xFFFF2424), TelefamCrimsonBright, TelefamCrimsonDeep)
                    } else {
                        listOf(Color(0xFFE58C8C), Color(0xFFCC7777))
                    }
                )
            )
            .clickable(
                enabled = enabled && !isLoading,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = TelefamWhite),
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = TelefamWhite,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = TelefamWhite
                )
                Spacer(modifier = Modifier.width(8.dp))
                Canvas(modifier = Modifier.size(16.dp)) {
                    val w = size.width
                    val h = size.height
                    val p = Path().apply {
                        moveTo(0f, h * 0.45f)
                        lineTo(w, h * 0.05f)
                        lineTo(w * 0.65f, h * 0.95f)
                        lineTo(w * 0.44f, h * 0.62f)
                        close()
                    }
                    drawPath(p, color = TelefamWhite)
                }
            }
        }
    }
}

@Composable
fun GoogleGLogoCanvas(modifier: Modifier = Modifier) {
    val desc = stringResource(R.string.cd_google_logo)
    Canvas(
        modifier = modifier
            .size(20.dp)
            .semantics { contentDescription = desc }
    ) {
        val strokeWidth = size.width * 0.21f
        val inset = strokeWidth / 2f
        val arcRect = Rect(inset, inset, size.width - inset, size.height - inset)

        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(arcRect.width, arcRect.height),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(arcRect.width, arcRect.height),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 108f,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(arcRect.width, arcRect.height),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 45f,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(arcRect.width, arcRect.height),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar
        drawRoundRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(size.width * 0.50f, size.height * 0.42f),
            size = Size(size.width * 0.46f, strokeWidth * 0.92f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }
}
