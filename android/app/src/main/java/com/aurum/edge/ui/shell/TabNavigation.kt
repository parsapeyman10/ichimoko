package com.aurum.edge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurum.edge.ui.theme.AurumColors

enum class AurumTab(val label: String, val icon: ImageVector) {
    Home("خانه", Icons.Filled.Home),
    Strategy("رادار", Icons.Filled.TrackChanges),
    Chart("چارت", Icons.Filled.ShowChart),
    Backtest("بک‌تست", Icons.Filled.Science),
    Journal("ژورنال", Icons.Filled.ReceiptLong),
    Neural("هوش عصبی", Icons.Filled.Psychology),
    Reports("گزارش‌ها", Icons.Filled.ReceiptLong),
    Settings("تنظیمات", Icons.Filled.Settings),
    Update("آپدیت", Icons.Filled.Refresh),
}

internal val primaryTabs = listOf(
    AurumTab.Home,
    AurumTab.Strategy,
    AurumTab.Chart,
    AurumTab.Backtest,
    AurumTab.Journal,
    AurumTab.Neural,
    AurumTab.Reports,
    AurumTab.Settings,
    AurumTab.Update,
)

/** Main destinations remain visible; the rest are reachable without horizontal scrolling. */
internal val quickTabs = listOf(AurumTab.Home, AurumTab.Strategy, AurumTab.Chart, AurumTab.Journal, AurumTab.Neural)
internal val moreTabs = primaryTabs.filterNot { it in quickTabs }

@Composable
internal fun AurumBottomBar(
    selected: AurumTab,
    openTradeCount: Int = 0,
    onSelect: (AurumTab) -> Unit,
) {
    var moreExpanded by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().background(AurumColors.Surface)
            .border(0.5.dp, AurumColors.Line).navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        quickTabs.forEach { entry ->
            BottomDestination(
                label = entry.label, icon = entry.icon, selected = selected == entry,
                badge = if (entry == AurumTab.Home || entry == AurumTab.Chart) openTradeCount else 0,
                modifier = Modifier.weight(1f), onClick = { onSelect(entry) },
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            BottomDestination(label = "بیشتر", icon = Icons.Filled.MoreHoriz, selected = selected in moreTabs,
                badge = 0, modifier = Modifier.fillMaxWidth(), onClick = { moreExpanded = true })
            DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                moreTabs.forEach { tab ->
                    DropdownMenuItem(
                        text = { Text(if (selected == tab) "✓ ${tab.label}" else tab.label) },
                        leadingIcon = { Icon(tab.icon, contentDescription = null) },
                        onClick = { moreExpanded = false; onSelect(tab) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDestination(
    label: String, icon: ImageVector, selected: Boolean, badge: Int,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) AurumColors.Gold.copy(alpha = 0.16f) else Color.Transparent)
            .border(if (selected) 1.dp else 0.dp, if (selected) AurumColors.Gold.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(icon, contentDescription = label, tint = if (selected) AurumColors.Gold else AurumColors.TextMuted, modifier = Modifier.size(17.dp))
            if (badge > 0) {
                Box(Modifier.padding(start = 10.dp).size(13.dp).clip(CircleShape).background(AurumColors.Green), contentAlignment = Alignment.Center) {
                    Text(badge.coerceAtMost(99).toString(), color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = if (selected) AurumColors.Gold else AurumColors.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2, softWrap = true, lineHeight = 12.sp, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}
