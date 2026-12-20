package com.qingshu.securitycenter.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 圆角小标签（令牌卡片上的标签 / 类型角标）。设计稿规格：高 20、横 8、字号 11、圆角 7。 */
@Composable
fun Chip(text: String, containerColor: Color, contentColor: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
