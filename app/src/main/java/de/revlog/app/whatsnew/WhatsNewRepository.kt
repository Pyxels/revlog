package de.revlog.app.whatsnew

import android.content.Context
import de.revlog.app.data.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** The asset the build generates from WHATS-NEW.md. */
private const val ASSET = "whats-new.md"

/** The last version without notes in the app: an update from it shows every newer version's notes. */
private val SeenBeforeNotes = Version(0, 1, 0)

/**
 * The notes bundled into the APK and which of them were seen. The last seen version lives in DataStore, apart from
 * the data: an import leaves it.
 */
class WhatsNewRepository(
    private val context: Context,
    private val preferences: AppPreferences,
    /** The app's version name. */
    val appVersion: String,
) {
    private val current = Version.parse(appVersion)

    /** Every released version in the bundled file, newest first; none when it cannot be read. */
    private val releases: List<Release> by lazy {
        val text = runCatching { context.assets.open(ASSET).use { it.readBytes().decodeToString() } }.getOrNull()
        (text?.let(::parseWhatsNew) as? WhatsNewParse.Ok)?.whatsNew?.releases.orEmpty()
    }

    /**
     * At the app's start: a fresh install counts the current version as seen; an update from a version that did
     * not store one yet starts after [SeenBeforeNotes].
     */
    suspend fun start() {
        if (current == null) return
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val fresh = info.firstInstallTime == info.lastUpdateTime
        preferences.initWhatsNewSeen(if (fresh) appVersion else SeenBeforeNotes.toString())
    }

    /** The versions with notes since the last one seen, newest first; empty once seen. */
    val unseen: Flow<List<Release>> =
        preferences.whatsNewSeen
            .map { seen ->
                if (current == null) emptyList() else unseenReleases(releases, seen?.let(Version::parse), current)
            }.flowOn(Dispatchers.IO)

    /** Every version up to this one with notes, newest first. */
    suspend fun past(): List<Release> =
        withContext(Dispatchers.IO) { if (current == null) emptyList() else pastReleases(releases, current) }

    /** OK on the overview's card: the notes up to this version are put away for good. */
    suspend fun markSeen() {
        preferences.setWhatsNewSeen(appVersion)
    }
}
