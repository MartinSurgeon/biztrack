package com.example.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreference

/** Light, dark or the phone's own setting. Applies at once; there is nothing to save. */
@Composable
fun AppearanceCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    ThemePreference.init(context)
    AppCard(modifier.testTag("appearance_card")) {
        ListRow(
            "Appearance",
            subtitle = "Changes right away, on this phone only",
            icon = if (AppTheme.status.isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode
        )
        Spacer(Modifier.height(6.dp))
        SegmentedControl(ThemeMode.entries, ThemePreference.mode, { ThemePreference.set(context, it) }, label = { it.label })
    }
}
