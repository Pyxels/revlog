package de.revlog.app.ui.service

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.revlog.app.R
import de.revlog.app.ui.components.FloatingAddButton
import de.revlog.app.ui.components.ListHeading
import de.revlog.app.ui.components.Placeholder
import de.revlog.app.ui.components.bottomHairline

/** The Service tab: the vehicle's tasks, most urgent first, with status, interval and when they were done last. */
@Composable
fun ServiceScreen(
    viewModel: ServiceTasksViewModel,
    onAddTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    Box(modifier.fillMaxSize()) {
        val list = tasks ?: return@Box
        if (list.isEmpty()) {
            Placeholder(
                title = stringResource(R.string.tasks_empty_title),
                body = stringResource(R.string.tasks_empty_body),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
            ) {
                item(
                    key = "heading",
                ) { ListHeading(stringResource(R.string.tasks_title), trailing = list.size.toString()) }
                items(list, key = { it.task.id }) { item ->
                    TaskRow(
                        item = item,
                        showLastDone = true,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp)
                                .clickable(role = Role.Button) { onEditTask(item.task.id) }
                                .bottomHairline(),
                    )
                }
            }
        }
        FloatingAddButton(
            text = stringResource(R.string.task_add),
            onClick = onAddTask,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}
