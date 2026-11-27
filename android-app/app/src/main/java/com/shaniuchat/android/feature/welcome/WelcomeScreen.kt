package com.shaniuchat.android.feature.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shaniuchat.android.BuildConfig
import com.shaniuchat.android.R
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * P0 占位页：验证工程骨架、主题注入与自适应图标链路。
 * P1 起由会话列表页替换。
 */
@Composable
fun WelcomeScreen() {
    val colors = LocalChatColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape),
        )

        Spacer(Modifier.height(24.dp))

        BasicText(
            text = "ShaNiuchat",
            style = TextStyle(
                color = colors.textPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )

        Spacer(Modifier.height(8.dp))

        BasicText(
            text = "DeepSeek 客户端 · 原生重写",
            style = TextStyle(
                color = colors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            ),
        )

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(colors.surface)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            BasicText(
                text = "P0 骨架就绪",
                style = TextStyle(
                    color = colors.brand,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(Modifier.height(40.dp))

        BasicText(
            text = "v${BuildConfig.VERSION_NAME}",
            style = TextStyle(
                color = colors.textTertiary,
                fontSize = 12.sp,
            ),
        )
    }
}
