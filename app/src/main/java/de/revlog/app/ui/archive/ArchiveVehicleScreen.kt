package de.revlog.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.DateWell
import de.revlog.app.ui.components.FieldNote
import de.revlog.app.ui.components.FormHeader
import de.revlog.app.ui.components.FormScaffold
import de.revlog.app.ui.components.PanelButton
import de.revlog.app.ui.components.PrimaryButton
import de.revlog.app.ui.components.RevlogDatePicker
import de.revlog.app.ui.components.TextWell
import de.revlog.app.ui.components.WellInput
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import de.revlog.app.ui.vehicle.vehicleFormSubtitle

/** Archive a sold or replaced vehicle. Sale date and price are optional and start collapsed. */
@Composable
fun ArchiveVehicleScreen(
    viewModel: ArchiveVehicleViewModel,
    onClose: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(viewModel.archived) { if (viewModel.archived) currentOnDone() }
    val priceFocus = remember { FocusRequester() }
    val vehicle = viewModel.vehicle
    FormScaffold(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
        header = {
            FormHeader(
                title = stringResource(R.string.archive_title),
                subtitle = vehicle?.let { vehicleFormSubtitle(it) },
                onClose = onClose,
            )
        },
        action = {
            PrimaryButton(
                text = stringResource(R.string.archive_action),
                icon = RevlogIcons.Archive,
                onClick = { if (!viewModel.archive()) priceFocus.requestFocus() },
            )
        },
    ) {
        if (vehicle == null) return@FormScaffold
        Text(
            text = stringResource(R.string.archive_explanation),
            style = RevlogTheme.typography.bodyLong,
            color = RevlogTheme.colors.muted,
        )
        val saleDate = viewModel.saleDate
        if (saleDate != null) {
            DateWell(
                label = stringResource(R.string.archive_sale_date),
                date = saleDate,
                today = viewModel.today,
                pickerOpen = viewModel.datePickerOpen,
                onOpenPicker = { viewModel.datePickerOpen = it },
                onPick = { viewModel.saleDate = it },
                onClear = { viewModel.saleDate = null },
            )
        } else if (viewModel.datePickerOpen) {
            RevlogDatePicker(
                initial = null,
                today = viewModel.today,
                onDismiss = { viewModel.datePickerOpen = false },
                onPick = {
                    viewModel.saleDate = it
                    viewModel.datePickerOpen = false
                },
            )
        }
        if (viewModel.showPrice) {
            TextWell(
                label = stringResource(R.string.archive_sale_price),
                state = viewModel.salePrice,
                input = WellInput.Decimal,
                large = true,
                maxLength = 12,
                unit = stringResource(R.string.unit_eur),
                note =
                    if (viewModel.priceError) {
                        FieldNote.Error(
                            stringResource(R.string.archive_sale_price_error),
                        )
                    } else {
                        null
                    },
                focusRequester = priceFocus,
            )
            LaunchedEffect(Unit) { priceFocus.requestFocus() }
        }
        if (saleDate == null || !viewModel.showPrice) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (saleDate == null) {
                    PanelButton(
                        text = stringResource(R.string.archive_sale_date),
                        icon = RevlogIcons.Plus,
                        onClick = { viewModel.datePickerOpen = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!viewModel.showPrice) {
                    PanelButton(
                        text = stringResource(R.string.archive_sale_price),
                        icon = RevlogIcons.Plus,
                        onClick = { viewModel.showPrice = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
