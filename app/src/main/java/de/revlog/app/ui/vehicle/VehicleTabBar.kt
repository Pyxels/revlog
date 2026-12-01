package de.revlog.app.ui.vehicle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.revlog.app.ui.theme.RevlogTheme

private val IndicatorHeight = 2.dp

/** The 68 dp bottom bar: a hairline on top, the selected tab marked by an accent line below it and colour. */
@Composable
fun VehicleTabBar(
    selected: VehicleTab,
    onSelect: (VehicleTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(line, size = Size(size.width, hairline.toPx()))
                }.navigationBarsPadding()
                .height(68.dp)
                .padding(top = hairline)
                .selectableGroup(),
    ) {
        VehicleTab.entries.forEach { tab ->
            TabItem(
                tab = tab,
                selected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TabItem(
    tab: VehicleTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = if (selected) RevlogTheme.colors.accent else RevlogTheme.colors.muted
    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .drawBehind {
                    if (selected) drawRect(color, Offset.Zero, Size(size.width, IndicatorHeight.toPx()))
                },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(tab.label).uppercase(),
            style = RevlogTheme.typography.label,
            color = color,
        )
    }
}
