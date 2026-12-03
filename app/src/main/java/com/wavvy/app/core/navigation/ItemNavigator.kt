package com.wavvy.app.core.navigation

// Android utilities
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
// Compose runtime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
// Navigation
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
// Project resources
import com.wavvy.app.features.home.data.HomeItem
import com.wavvy.app.features.home.data.HomeItemKind
import com.wavvy.app.features.home.data.HomeLink
import com.wavvy.app.features.home.data.PlaylistPagePrefix

// Route of the page of an album or of a playlist, the kind and the id are filled in when it opens, the title is the name of the shelf that led to it
const val CollectionRoute = "collection/{kind}/{id}?title={title}"
const val CollectionKindArg = "kind"
const val CollectionIdArg = "id"
const val CollectionTitleArg = "title"

// Route of the page of an artist
const val ArtistRoute = "artist/{id}"
const val ArtistIdArg = "id"

// Route of the page of a person, a channel with no music, it takes the same argument as the one of an artist and the user name the card showed
const val ChannelRoute = "channel/{id}?handle={handle}"
const val ChannelHandleArg = "handle"

// Route of the full list behind a shelf of an artist, with the name that shows on top and the name of the shelf as the filter
const val DiscographyRoute = "discography/{id}?params={params}&title={title}&filter={filter}"
const val DiscographyIdArg = "id"
const val DiscographyParamsArg = "params"
const val DiscographyTitleArg = "title"
const val DiscographyFilterArg = "filter"

// Route of a page of the Explore tab, with the parameters its button brings, the title and if the title is big
const val ExploreRoute = "explore/{id}?params={params}&title={title}&large={large}&color={color}"
const val ExploreIdArg = "id"
const val ExploreParamsArg = "params"
const val ExploreTitleArg = "title"
const val ExploreLargeArg = "large"
const val ExploreColorArg = "color"

// Pages of the Explore tab that are already built, the others do nothing yet
private val ExplorePages = setOf(
    "FEmusic_new_releases", "FEmusic_new_releases_albums", "FEmusic_new_releases_videos", "FEmusic_moods_and_genres_category",
    "FEmusic_charts", "FEmusic_moods_and_genres", "FEmusic_non_music_audio", "FEmusic_top_non_music_audio_shows",
    "FEmusic_top_non_music_audio_episodes", "FEmusic_mixed_for_you"
)

// Page of the library of YouTube Music, the shelf that points to it opens the Library tab
private const val LibraryLandingId = "FEmusic_library_landing"

// Pages of the Explore tab that start with a big title, whatever opens them
private val ExploreRoots = setOf(
    "FEmusic_new_releases", "FEmusic_charts", "FEmusic_moods_and_genres", "FEmusic_non_music_audio"
)

// Route of the page of an episode, the id is the one of its page and not the one of its video
const val EpisodeRoute = "episode/{id}"
const val EpisodeIdArg = "id"

// Route of the page of a podcast
const val PodcastRoute = "podcast/{id}"
const val ShelfRoute = "shelf"
const val PodcastIdArg = "id"

// Route of the screen of notifications
const val NotificationsRoute = "notifications"
const val SettingsRoute = "settings"
const val HistoryRoute = "history"
const val RadiosRoute = "radios"
const val RadiosPlaceRoute = "radios/place?title={title}&path={path}"
const val RadiosPlaceTitleArg = "title"
const val RadiosPlacePathArg = "path"
const val ProfileRoute = "profile"
const val RecapYearArg = "year"
const val RecapPartArg = "part"
const val RecapRoute = "recap?year={$RecapYearArg}&part={$RecapPartArg}"
const val RecapDetailsRoute = "recap/details"
const val IntegrationsRoute = "integrations"
const val DiscordRoute = "integrations/discord"
const val LastFmRoute = "integrations/lastfm"
const val ProfileListKindArg = "kind"
const val ProfileListPeriodArg = "period"
const val ProfileListChannelArg = "channel"
const val ProfileListSectionArg = "section"
const val ProfileListRoute = "profile/{$ProfileListKindArg}?period={$ProfileListPeriodArg}&channel={$ProfileListChannelArg}&section={$ProfileListSectionArg}"
const val SettingsSectionArg = "section"
const val SettingsSectionRoute = "settings/{$SettingsSectionArg}"

// Prefixes of the ids of the pages a shelf can open
private const val ArtistPrefix = "UC"
private const val PodcastPrefix = "MPSP"
private const val EpisodePagePrefix = "MPED"
private const val AlbumPrefix = "MPRE"
private const val DiscographyPrefix = "MPAD"

// Opens the page a card or a shelf leads to from any screen, the navigation of the main screen is the one that does it
object ItemNavigator {
    private var controller: NavController? = null

    // Tells the screens that cover the page, such as the open player, that a page was opened under them so they can leave
    private val mutableOpened = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val opened: SharedFlow<Unit> = mutableOpened.asSharedFlow()

    // Tells the screen of a tab that it was left for another tab, so it can go back to its start for when it is opened again
    private val mutableTabLeft = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val tabLeft: SharedFlow<String> = mutableTabLeft.asSharedFlow()

    // The main screen hands its navigation here while it is on the screen
    fun attach(navController: NavController?) {
        controller = navController
    }

    // Opens the page of an album, of a playlist or of an artist, false for the cards that have no page yet
    // A title puts the name of the page next to the arrow, as a page that a shelf leads to has it, in place of the one under the cover
    fun open(item: HomeItem, title: String? = null): Boolean {
        val suffix = title?.let { "?title=${Uri.encode(it)}" }.orEmpty()
        val route = when (item.kind) {
            HomeItemKind.Album -> "collection/${HomeItemKind.Album.name}/${Uri.encode(item.id)}$suffix"
            HomeItemKind.Playlist -> "collection/${HomeItemKind.Playlist.name}/${Uri.encode(item.id)}$suffix"
            HomeItemKind.Artist -> if (item.isProfile) "channel/${Uri.encode(item.id)}?handle=${Uri.encode(item.countText.orEmpty())}" else "artist/${Uri.encode(item.id)}"
            HomeItemKind.Podcast -> "podcast/${Uri.encode(item.id)}"
            else -> return false
        }
        val navController = controller ?: return false

        navController.navigate(route)
        mutableOpened.tryEmit(Unit)
        return true
    }

    // Opens a page of the Explore tab, false for the ones that are not built yet, the color is the one of the mood or of the genre that leads to the page
    fun openExplore(browseId: String, params: String?, title: String, large: Boolean, color: Long? = null): Boolean {
        if (browseId !in ExplorePages) return false
        val navController = controller ?: return false

        navController.navigate("explore/${Uri.encode(browseId)}?params=${Uri.encode(params.orEmpty())}&title=${Uri.encode(title)}&large=${large || browseId in ExploreRoots}&color=${color ?: ""}")
        return true
    }

    // Opens the page of an episode by its video, the id of its page is the id of the video with a prefix
    fun openEpisode(videoId: String): Boolean {
        val navController = controller ?: return false

        navController.navigate("episode/${Uri.encode(EpisodePagePrefix + videoId)}")
        return true
    }

    // Opens the page with all the covers of the shelf that was put aside to be shown there
    fun openShelf(): Boolean {
        val navController = controller ?: return false

        navController.navigate(ShelfRoute) { launchSingleTop = true }
        return true
    }

    // Opens the page of a podcast by the id of its page
    fun openPodcast(id: String): Boolean {
        val navController = controller ?: return false

        navController.navigate("podcast/${Uri.encode(id)}")
        mutableOpened.tryEmit(Unit)
        return true
    }

    // The tab of this route was left for another one
    fun leaveTab(route: String) {
        mutableTabLeft.tryEmit(route)
    }

    // Goes to a tab of the bottom bar, the way a tap on the bar does
    fun openTab(route: String): Boolean {
        val navController = controller ?: return false

        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        return true
    }

    // Opens the settings, once
    fun openSettings(): Boolean {
        val navController = controller ?: return false
        navController.navigate(SettingsRoute) { launchSingleTop = true }
        return true
    }

    // Opens the profile of the user, once
    fun openProfile(): Boolean {
        val navController = controller ?: return false
        navController.navigate(ProfileRoute) { launchSingleTop = true }
        return true
    }

    // Opens the screen of the integrations, once
    fun openIntegrations(): Boolean {
        val navController = controller ?: return false
        navController.navigate(IntegrationsRoute) { launchSingleTop = true }
        return true
    }

    // Opens the retrospective, of the year that is going when none is asked for, once
    fun openRecap(year: Int? = null, part: String? = null): Boolean {
        val navController = controller ?: return false
        navController.navigate("recap?year=${year ?: -1}&part=${part.orEmpty()}") { launchSingleTop = true }
        mutableOpened.tryEmit(Unit)
        return true
    }

    // Opens all the numbers of the retrospective, once
    fun openRecapDetails(): Boolean {
        val navController = controller ?: return false
        navController.navigate(RecapDetailsRoute) { launchSingleTop = true }
        return true
    }

    // Opens the settings of Last.fm, once
    fun openLastFm(): Boolean {
        val navController = controller ?: return false
        navController.navigate(LastFmRoute) { launchSingleTop = true }
        return true
    }

    // Opens the settings of the Discord activity, once
    fun openDiscord(): Boolean {
        val navController = controller ?: return false
        navController.navigate(DiscordRoute) { launchSingleTop = true }
        return true
    }

    // Opens the full list behind a part of the profile, with the period it was counted in or none for everything
    // On the page of another person the list is the one of a shelf of its channel, by the place of the shelf in the page
    fun openProfileList(kind: String, period: String?, channel: String? = null, section: Int = 0): Boolean {
        val navController = controller ?: return false
        navController.navigate("profile/${Uri.encode(kind)}?period=${Uri.encode(period.orEmpty())}&channel=${Uri.encode(channel.orEmpty())}&section=$section") { launchSingleTop = true }
        return true
    }

    // Opens the page of the radios, once
    fun openRadios(): Boolean {
        val navController = controller ?: return false
        navController.navigate(RadiosRoute) { launchSingleTop = true }
        return true
    }

    // Opens a place of the radios, a country, a state or a city, by the address the site gives it
    // A repeated tap on the same place does not stack it again, another place is a new page over the one that opened it, which is where back goes
    fun openRadiosPlace(title: String, path: String): Boolean {
        val navController = controller ?: return false
        if (isOnTop(navController, RadiosPlaceRoute, RadiosPlacePathArg, path)) return true

        navController.navigate("radios/place?title=${Uri.encode(title)}&path=${Uri.encode(path)}")
        return true
    }

    // Opens the history of what was listened to, once
    fun openHistory(): Boolean {
        val navController = controller ?: return false
        navController.navigate(HistoryRoute) { launchSingleTop = true }
        return true
    }

    // Opens a section of the settings by its name, with the settings under it when the way in was not through them
    fun openSettingsSection(section: String, withSettingsBelow: Boolean = false): Boolean {
        val navController = controller ?: return false
        if (withSettingsBelow && runCatching { navController.getBackStackEntry(SettingsRoute) }.isFailure) {
            navController.navigate(SettingsRoute) { launchSingleTop = true }
        }

        // A second tap on the same section does nothing, a section opened from another one is a new screen above it
        val current = navController.currentBackStackEntry
        val isSame = current?.destination?.route == SettingsSectionRoute && current.arguments?.getString(SettingsSectionArg) == section
        if (!isSame) navController.navigate("settings/$section")
        return true
    }

    // Opens the screen of notifications, once
    fun openNotifications(): Boolean {
        val navController = controller ?: return false
        navController.navigate(NotificationsRoute) { launchSingleTop = true }
        return true
    }

    // Opens the page of a playlist by its id
    fun openPlaylist(id: String): Boolean {
        val navController = controller ?: return false
        if (isOnTop(navController, CollectionRoute, CollectionIdArg, id)) {
            mutableOpened.tryEmit(Unit)
            return true
        }

        navController.navigate("collection/${HomeItemKind.Playlist.name}/${Uri.encode(id)}")
        mutableOpened.tryEmit(Unit)
        return true
    }

    // Opens the page of an artist or of an album by its id, false when the navigation is not on the screen
    fun openArtist(id: String): Boolean {
        val navController = controller ?: return false
        // The page that is already open is only uncovered, so the open player leaves as it does for a new one
        if (isOnTop(navController, ArtistRoute, ArtistIdArg, id)) {
            mutableOpened.tryEmit(Unit)
            return true
        }

        navController.navigate("artist/${Uri.encode(id)}")
        mutableOpened.tryEmit(Unit)
        return true
    }

    fun openAlbum(id: String): Boolean {
        val navController = controller ?: return false
        if (isOnTop(navController, CollectionRoute, CollectionIdArg, id)) {
            mutableOpened.tryEmit(Unit)
            return true
        }

        navController.navigate("collection/${HomeItemKind.Album.name}/${Uri.encode(id)}")
        mutableOpened.tryEmit(Unit)
        return true
    }

    // True when the page on the screen is this very one, so a repeated tap does not stack it again, another id of the same kind of page still opens
    private fun isOnTop(navController: NavController, route: String, argument: String, id: String): Boolean {
        val entry = navController.currentBackStackEntry ?: return false
        return entry.destination.route == route && entry.arguments?.getString(argument) == id
    }

    // Opens the page a shelf points to, a playlist, an album, an artist or the full list of an artist, false for the ones that have no page yet
    fun openLink(link: HomeLink, filter: String, title: String = filter): Boolean {
        val id = link.browseId
        val route = when {
            id.startsWith(PlaylistPagePrefix) -> "collection/${HomeItemKind.Playlist.name}/${Uri.encode(id.removePrefix(PlaylistPagePrefix))}?title=${Uri.encode(filter)}"
            id.startsWith(AlbumPrefix) -> "collection/${HomeItemKind.Album.name}/${Uri.encode(id)}"
            id.startsWith(ArtistPrefix) -> "artist/${Uri.encode(id)}"
            id.startsWith(PodcastPrefix) -> "podcast/${Uri.encode(id)}"
            id in ExplorePages -> return openExplore(id, link.params, title, large = false)
            id == LibraryLandingId -> return openTab(MainTab.LIBRARY.route)
            id.startsWith(DiscographyPrefix) -> "discography/${Uri.encode(id)}?params=${Uri.encode(link.params.orEmpty())}&title=${Uri.encode(title)}&filter=${Uri.encode(filter)}"
            else -> return false
        }
        val navController = controller ?: return false

        navController.navigate(route)
        return true
    }
}

// Runs the action when the tab of this route is left for another one, so its list can go back to the top for when it is opened again
@Composable
fun OnTabLeft(route: String, action: suspend () -> Unit) {
    val current by rememberUpdatedState(action)

    LaunchedEffect(route) {
        ItemNavigator.tabLeft.filter { it == route }.collect { current() }
    }
}
