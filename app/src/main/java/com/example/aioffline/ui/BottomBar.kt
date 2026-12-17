package com.example.aioffline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

internal enum class Tab(val label: String, val icon: ImageVector) {
    CHAT("Chat", AppIcons.Chat),
    TERMINAL("Terminal", AppIcons.Terminal),
    CODE("Kho mã", AppIcons.Code),
    STUDIO("Xưởng", AppIcons.Studio),
    SETTINGS("Cài đặt", AppIcons.Settings)
}

/** Bottom navigation between the app's main screens (monochrome; the selected tab gets a filled pill). */
@Composable
internal fun BottomBar(selected: Tab?, onSelect: (Tab) -> Unit) {
    val c = LocalChatColors.current
    Column(Modifier.fillMaxWidth().background(c.background).navigationBarsPadding()) {
        HorizontalDivider(color = c.border)
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEach { tab ->
                val on = tab == selected
                Column(
                    Modifier.weight(1f).padding(horizontal = 2.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) c.selected else c.background).clickable { onSelect(tab) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(tab.icon, null, tint = if (on) c.text else c.textSecondary, modifier = Modifier.size(22.dp))
                    Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (on) c.text else c.textSecondary, maxLines = 1)
                }
            }
        }
    }
}
