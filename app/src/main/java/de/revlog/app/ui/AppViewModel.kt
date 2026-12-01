package de.revlog.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import de.revlog.app.AppContainer
import de.revlog.app.RevlogApplication

/** A ViewModel scoped to the current destination, built from the [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as RevlogApplication).container
    return viewModel { create(container) }
}
