package de.revlog.app.ui.service

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.data.ServiceTask
import de.revlog.app.format.formatDate
import de.revlog.app.format.formatKm
import de.revlog.app.reminder.Remaining
import de.revlog.app.reminder.TaskState
import de.revlog.app.reminder.TimeUnit
import de.revlog.app.reminder.remaining
import de.revlog.app.reminder.usedShare
import de.revlog.app.service.TaskItem
import de.revlog.app.ui.theme.RevlogTheme

/**
 * A task row: name with the remaining distance or time on the right, a progress bar of the interval used, and a
 * caption with the status label and the interval. [showLastDone] adds when it was done last (Service tab).
 * A task without status has no value and no bar.
 */
@Composable
fun TaskRow(
    item: TaskItem,
    modifier: Modifier = Modifier,
    showLastDone: Boolean = false,
) {
    val status = item.status
    val color = status?.let { stateColor(it.state) } ?: RevlogTheme.colors.muted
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
            val value = status?.let(::remaining)
            if (value != null) {
                Text(text = remainingText(value), style = RevlogTheme.typography.numberSmall, color = color)
            }
        }
        if (status != null) ProgressBar(usedShare(status), stateBarColor(status.state))
        Text(
            text = taskCaption(item, showLastDone).uppercase(),
            style = RevlogTheme.typography.label,
            color = color,
        )
    }
}

/** A thin bar on the line colour; decorative, the caption carries the status in text. */
@Composable
private fun ProgressBar(
    share: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RevlogTheme.shapes.bar
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .background(RevlogTheme.colors.line),
    ) {
        if (share > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(share)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(color),
            )
        }
    }
}

/** Text colour of a status: overdue, accent for due soon, muted for ok. */
@Composable
fun stateColor(state: TaskState): Color =
    when (state) {
        TaskState.Overdue -> RevlogTheme.colors.overdue
        TaskState.DueSoon -> RevlogTheme.colors.accent
        TaskState.Ok -> RevlogTheme.colors.muted
    }

@Composable
private fun stateBarColor(state: TaskState): Color =
    when (state) {
        TaskState.Overdue -> RevlogTheme.colors.overdue
        TaskState.DueSoon -> RevlogTheme.colors.accent
        TaskState.Ok -> RevlogTheme.colors.okBar
    }

/** "OK", "Due soon", "Overdue". */
@Composable
fun stateText(state: TaskState): String =
    stringResource(
        when (state) {
            TaskState.Overdue -> R.string.task_state_overdue
            TaskState.DueSoon -> R.string.task_state_due_soon
            TaskState.Ok -> R.string.task_state_ok
        },
    )

/** "682 km", "+120 km", "3 weeks", "4 days over". */
@Composable
fun remainingText(value: Remaining): String = LocalResources.current.remainingText(value)

/** [remainingText] outside composition, e.g. for a notification. */
fun Resources.remainingText(value: Remaining): String =
    when (value) {
        is Remaining.Distance -> {
            getString(if (value.over) R.string.km_over else R.string.km_value, formatKm(value.km))
        }

        is Remaining.Time -> {
            val amount = value.amount.toInt()
            val plural =
                when (value.unit) {
                    TimeUnit.Days -> if (value.over) R.plurals.days_over else R.plurals.days
                    TimeUnit.Weeks -> if (value.over) R.plurals.weeks_over else R.plurals.weeks
                    TimeUnit.Months -> if (value.over) R.plurals.months_over else R.plurals.months
                }
            getQuantityString(plural, amount, amount)
        }
    }

/** "Overdue · every 500 km", with [showLastDone] "Ok · every 500 km · done 9 Nov 2026"; no label without status. */
@Composable
private fun taskCaption(
    item: TaskItem,
    showLastDone: Boolean,
): String {
    val parts = mutableListOf<String>()
    item.status?.let { parts += stateText(it.state) }
    parts += intervalText(item.task)
    if (showLastDone) {
        parts +=
            item.last?.let { stringResource(R.string.task_done_on, formatDate(it.date)) }
                ?: stringResource(R.string.task_never_done)
    }
    return parts.joinToString(stringResource(R.string.caption_separator))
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
