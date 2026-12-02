package de.revlog.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.revlog.app.AppContainer
import de.revlog.app.RevlogApplication

/**
 * A ViewModel scoped to the current destination, built from the [AppContainer]. A [key] gives one instance per
 * key and class within the destination, e.g. per vehicle in a tab that outlives a vehicle switch.
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as RevlogApplication).container
    // The store holds one model per key, so the class is part of it: models of different classes may share a key
    return viewModel(key = key?.let { "$it:${VM::class.java.name}" }) { create(container) }
}

/** Like [appViewModel], with the destination's [SavedStateHandle], which survives process death. */
@Composable
inline fun <reified VM : ViewModel> appViewModelWithState(
    crossinline create: (AppContainer, SavedStateHandle) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as RevlogApplication).container
    return viewModel { create(container, createSavedStateHandle()) }
}
