package de.revlog.app.ui.service

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.ServiceTask
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.ui.theme.RevlogTheme

/**
 * A task row as on the overview: name with a value on the right, and a caption line with the interval and when it
 * was done last. Status label and progress bar join it with reminders.
 */
@Composable
fun TaskRow(
    item: TaskItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.task.name,
                style = RevlogTheme.typography.body,
                color = RevlogTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.last != null) {
                Text(
                    text = stringResource(R.string.km_value, formatKm(item.last.km)),
                    style = RevlogTheme.typography.numberSmall,
                    color = RevlogTheme.colors.muted,
                )
            }
        }
        Text(
            text = taskCaption(item).uppercase(),
            style = RevlogTheme.typography.label,
            color = RevlogTheme.colors.muted,
        )
    }
}

/** "Every 500 km · done 9 Nov 2026" */
@Composable
private fun taskCaption(item: TaskItem): String {
    val last =
        item.last?.let { stringResource(R.string.task_done_on, formatDate(it.date)) }
            ?: stringResource(R.string.task_never_done)
    return stringResource(R.string.joined_pair, intervalText(item.task), last)
}

/** "Every 10,000 km or 12 months", "Every 24 months", "No interval". */
@Composable
fun intervalText(task: ServiceTask): String {
    val km = task.intervalKm
    val months = task.intervalMonths
    val monthsText = months?.let { pluralStringResource(R.plurals.task_every_months, it, it) }
    return when {
        km != null && months != null -> {
            stringResource(
                R.string.task_every_km_or_months,
                formatKm(km),
                pluralStringResource(R.plurals.months, months, months),
            )
        }

        km != null -> {
            stringResource(R.string.task_every_km, formatKm(km))
        }

        monthsText != null -> {
            monthsText
        }

        else -> {
            stringResource(R.string.task_no_interval)
        }
    }
}
