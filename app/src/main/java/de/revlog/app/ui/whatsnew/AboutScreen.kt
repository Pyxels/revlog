package de.revlog.app.ui.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.ui.components.FactPanel
import de.revlog.app.ui.components.FactRow
import de.revlog.app.ui.components.Panel
import de.revlog.app.ui.components.ScreenHeader
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme

/** Settings, About: the app's version, then every version's notes, newest first. */
@Composable
fun AboutScreen(
    viewModel: AboutViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(RevlogTheme.colors.ground)
                .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.about_title),
            navigationIcon = RevlogIcons.Back,
            navigationLabel = stringResource(R.string.navigate_back),
            onNavigate = onBack,
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FactPanel {
                FactRow(stringResource(R.string.about_version), viewModel.appVersion.ifBlank { null }, numeric = true)
            }
            val list = viewModel.releases
            if (list != null) {
                Text(
                    text = stringResource(R.string.whats_new_title).uppercase(),
                    style = RevlogTheme.typography.section,
                    color = RevlogTheme.colors.muted,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
                if (list.isEmpty()) {
                    Text(
                        stringResource(R.string.about_no_notes),
                        style = RevlogTheme.typography.bodySmall,
                        color = RevlogTheme.colors.muted,
                    )
                }
                list.forEach { release ->
                    Panel { ReleaseNotes(release, Modifier.padding(16.dp)) }
                }
            }
        }
    }
}
