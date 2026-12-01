package de.revlog.app

import android.content.Context

/**
 * App-wide dependencies, wired by hand (no DI framework). Created once in [RevlogApplication];
 * repositories and the database are added here as they arrive.
 */
class AppContainer(
    val appContext: Context,
)
