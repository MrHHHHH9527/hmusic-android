package com.jhkj.localmusic.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 无封面时的占位块：暖色底 + 居中歌曲首字（默认品牌字母 H）。
 * big=true 用于播放页大图（更大字号）；animated=true 加旋转渐变与呼吸动画。
 */
@Composable
fun ArtworkPlaceholder(
    modifier: Modifier = Modifier,
    big: Boolean = false,
    animated: Boolean = false,
    label: String = "H",
) {
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF42382C) else Color(0xFFEBDFCB)
    val glyph = if (dark) Color(0xFFD8B78E) else Color(0xFFA8835B)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        if (animated) {
            val rotation = rememberInfiniteTransition(label = "sweep").animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(9000, easing = LinearEasing),
                ),
                label = "rot",
            )
            val scale = rememberInfiniteTransition(label = "breathe").animateFloat(
                initialValue = 0.96f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "scale",
            )
            Canvas(Modifier.matchParentSize()) {
                rotate(degrees = rotation.value) {
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(background, Color(0xFF6E5138), background, Color(0xFF8A6A48), background),
                        ),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp),
                color = glyph,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = glyph,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
