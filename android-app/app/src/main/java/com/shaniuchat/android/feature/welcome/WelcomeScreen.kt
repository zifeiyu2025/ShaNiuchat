package com.shaniuchat.android.feature.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsButton
import com.shaniuchat.android.design.component.DsButtonSize
import com.shaniuchat.android.design.component.SettingsIcon
import com.shaniuchat.android.design.theme.ChatDimens
import com.shaniuchat.android.design.theme.LocalChatColors

/**
 * 欢迎页。
 *
 * P2 起会被会话列表取代；此阶段的职责是：
 * 1) 未配置 Key 时把用户引导到设置页；
 * 2) 提供设置入口，便于验证主题与语言切换。
 */
@Composable
fun WelcomeScreen(
    hasApiKey: Boolean,
    onOpenSettings: () -> Unit,
) {
    val colors = LocalChatColors.current
    val strings = LocalStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // 顶部栏：右侧设置入口
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = ChatDimens.spaceSm),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenSettings,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsIcon(tint = colors.labelSecondary)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape),
                )

                Spacer(Modifier.height(ChatDimens.spaceXxl))

                BasicText(
                    text = strings.appName,
                    style = TextStyle(
                        color = colors.labelPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )

                Spacer(Modifier.height(ChatDimens.spaceSm))

                BasicText(
                    text = strings.welcomeMessageChat250808,
                    style = TextStyle(
                        color = colors.labelSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    ),
                )

                Spacer(Modifier.height(ChatDimens.spaceHuge))

                if (hasApiKey) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(colors.selector)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        BasicText(
                            text = strings.apiKeySaved,
                            style = TextStyle(
                                color = colors.brandText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                } else {
                    DsButton(
                        text = strings.apiKeyStart,
                        onClick = onOpenSettings,
                        size = DsButtonSize.Large,
                    )
                }
            }

            BasicText(
                text = strings.contentCaveat,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                style = TextStyle(
                    color = colors.labelCaption,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                ),
            )

            Spacer(Modifier.height(ChatDimens.spaceMd))

            BasicText(
                text = "v${BuildConfig.VERSION_NAME}",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = ChatDimens.spaceLg),
                style = TextStyle(
                    color = colors.labelCaption,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}
