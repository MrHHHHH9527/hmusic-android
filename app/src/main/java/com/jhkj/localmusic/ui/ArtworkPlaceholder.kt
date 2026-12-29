package com.jhkj.localmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 无封面时的占位块：暖色底 + 居中 "H"（品牌字母）。big=true 用于播放页大图。 */
@Composable
fun ArtworkPlaceholder(modifier: Modifier = Modifier, big: Boolean = false) {
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF42382C) else Color(0xFFEBDFCB)
    val glyph = if (dark) Color(0xFFD8B78E) else Color(0xFFA8835B)
    Box(modifier.background(background), contentAlignment = Alignment.Center) {
        Text(
            text = "H",
            style = if (big) {
                MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp)
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = glyph,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
