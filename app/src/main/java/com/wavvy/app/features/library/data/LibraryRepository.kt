package com.wavvy.app.features.library.data

// Android context
import android.content.Context
// Coroutines
import kotlinx.coroutines.flow.first
// Project resources
import com.wavvy.app.core.innertube.InnerTubeClient
import com.wavvy.app.core.innertube.currentSession
import com.wavvy.app.features.home.data.HomeItem
import com.wavvy.app.features.home.data.HomeItemKind
import com.wavvy.app.features.settings.data.SettingsStore

// What the library asks of YouTube Music, a guest has none
class LibraryRepository(context: Context) {
    private val appContext = context.applicationContext

    // The first page of a list, the artists followed on the device join the subscriptions, which a guest has none of in the account
    suspend fun load(source: LibrarySource): Result<LibraryPage> {
        val remote = InnerTubeClient.browse(currentSession(appContext), browseId = source.browseId).map(LibraryParser::parse)
        if (source != LibrarySource.Subscriptions) return remote

        val followed = SettingsStore(appContext).localArtists.first()
        if (followed.isEmpty()) return remote

        val page = remote.getOrNull() ?: LibraryPage(items = emptyList(), continuation = null)
        val known = page.items.map { it.id }.toSet()
        val onDevice = followed.filter { it.id !in known }.map { HomeItem(kind = HomeItemKind.Artist, id = it.id, title = it.name, thumbnailUrl = it.photoUrl) }
        return Result.success(page.copy(items = page.items + onDevice))
    }

    // The next page of a list
    suspend fun more(token: String): Result<LibraryPage> =
        InnerTubeClient.browse(currentSession(appContext), continuation = token).map(LibraryParser::parse)

}
