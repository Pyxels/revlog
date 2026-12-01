package de.revlog.app.ui.serviceentry

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.revlog.app.R
import de.revlog.app.data.ServiceEntry
import de.revlog.app.data.ServiceEntryDetails

/** The tasks an entry performed, "Chain lube, Oil and filter"; "Service" when it has none. */
@Composable
fun entryTitle(details: ServiceEntryDetails): String =
    details.tasks.joinToString(", ") { it.name }.ifEmpty { stringResource(R.string.entry_kind_service) }

/** "DIY", the workshop's name, or "Workshop" when none was given. */
@Composable
fun doneByText(entry: ServiceEntry): String =
    when {
        entry.diy -> stringResource(R.string.entry_diy)
        entry.workshop != null -> entry.workshop
        else -> stringResource(R.string.entry_workshop)
    }
