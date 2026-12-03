package com.wavvy.app.features.library.ui

// Compose layouts and foundations
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
// Material 3 components
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
// Compose state and runtime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
// UI styling and utilities
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
// Coroutines
import kotlinx.coroutines.launch
// Project resources
import com.wavvy.app.R
import com.wavvy.app.core.designsystem.components.ConfirmDialog
import com.wavvy.app.core.designsystem.components.Toasts
import com.wavvy.app.core.designsystem.icons.WavvyIcons
import com.wavvy.app.core.download.DownloadItem
import com.wavvy.app.core.download.DownloadPhase
import com.wavvy.app.core.download.Downloads
import com.wavvy.app.features.collection.data.CollectionKind
import com.wavvy.app.features.collection.data.CollectionRepository
import com.wavvy.app.features.playlist.data.PlaylistActions
import com.wavvy.app.features.playlist.data.PlaylistChanges
import com.wavvy.app.features.playlist.data.PlaylistEvent
import com.wavvy.app.features.playlist.data.PlaylistRepository

// Prefix of the id of a playlist page, which the playlist goes without, and the ones of the pages that are not playlists
private const val PagePrefix = "VL"
private const val AlbumPrefix = "MPRE"
private const val PodcastPrefix = "MPSP"

// The songs a run of downloads could not bring, each one to be tried again, which shows its progress, or taken out
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FailedDownloadsDialog(ids: List<String>) {
    val context = LocalContext.current.applicationContext
    val downloads by Downloads.items.collectAsState()
    val songs = ids.mapNotNull { downloads[it] }
    val failed = songs.filter { it.phase == DownloadPhase.Failed }

    // The playlists of the songs that the user can change, as the page of each one says, the only ones a song can be taken out of
    val folders = songs.mapNotNull { it.folderId?.removePrefix(PagePrefix) }.filterNot { it.startsWith(AlbumPrefix) || it.startsWith(PodcastPrefix) }.toSet()
    val editable by produceState(emptySet<String>(), folders) {
        val pages = CollectionRepository(context)
        value = folders.filter { pages.load(CollectionKind.Playlist, it).getOrNull()?.isEditable == true }.toSet()
    }

    // A song tried again stays on the list with its progress, the box only leaves when it is closed or every song was taken out
    LaunchedEffect(songs.isEmpty()) { if (songs.isEmpty()) Downloads.clearFailedRun() }
    if (songs.isEmpty()) return

    // The playlist of a song that the user can change, none for a song of any other page
    val ownPlaylist = { item: DownloadItem -> item.folderId?.removePrefix(PagePrefix)?.takeIf { it in editable } }

    // The song leaves the playlist and then the downloads, it stays when the playlist refuses
    val takeOut = { item: DownloadItem ->
        ownPlaylist(item)?.let { playlist ->
            PlaylistActions.scope.launch {
                val result = PlaylistRepository(context).remove(playlist, listOf(item.id))
                if (result.isSuccess) {
                    PlaylistChanges.emit(PlaylistEvent.SongRemoved(playlist, item.id, null))
                    Downloads.remove(context, item.id)
                }
                Toasts.show(context.getString(if (result.isSuccess) R.string.playlist_song_removed else R.string.playlist_action_error), isError = result.isFailure)
            }
        }
        Unit
    }

    // The question asked before a song is taken out, it says when the playlist changes too
    var removing by remember { mutableStateOf<DownloadItem?>(null) }

    BasicAlertDialog(onDismissRequest = Downloads::clearFailedRun) {
        Surface(shape = RoundedCornerShape(FailedCorner), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(FailedPadding)) {
                Text(
                    text = stringResource(R.string.download_failed_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (failed.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.download_failed_text, failed.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = FailedGap)
                    )
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(FailedGap),
                    modifier = Modifier.fillMaxWidth().heightIn(max = FailedListHeight).padding(top = FailedListTop)
                ) {
                    items(songs, key = { it.id }) { item ->
                        FailedRow(item = item, canTakeOut = ownPlaylist(item) != null, onRetry = { Downloads.retry(context, listOf(item.id)) }, onTakeOut = { removing = item })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(FailedGap), modifier = Modifier.fillMaxWidth().padding(top = FailedPadding)) {
                    FilledTonalButton(onClick = Downloads::clearFailedRun, modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.cd_close), maxLines = 1)
                    }
                    Button(
                        onClick = { Downloads.retry(context, failed.map { it.id }) },
                        enabled = failed.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = stringResource(R.string.download_failed_repeat), maxLines = 1)
                    }
                }
            }
        }
    }

    removing?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.download_song_remove_title),
            text = stringResource(R.string.download_song_remove_playlist_text, item.title),
            confirmLabel = stringResource(R.string.download_remove_confirm),
            cancelLabel = stringResource(R.string.playlist_cancel),
            onConfirm = {
                removing = null
                takeOut(item)
            },
            onDismiss = { removing = null }
        )
    }
}

// One song that did not come, with its name and who sings it
@Composable
private fun FailedRow(item: DownloadItem, canTakeOut: Boolean, onRetry: () -> Unit, onTakeOut: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FailedGap), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.artist?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        FailedState(item = item, onRetry = onRetry)

        // Only a song of a playlist the user can change has it, and one that came after all has nothing left to be taken out for
        if (canTakeOut && item.phase != DownloadPhase.Completed) {
            FilledIconButton(
                onClick = onTakeOut,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.size(FailedButton)
            ) {
                Icon(imageVector = WavvyIcons.Delete, contentDescription = stringResource(R.string.playlist_remove_song), modifier = Modifier.size(FailedIcon))
            }
        }
    }
}

// Where a song is, the button to try it again while it failed, the ring of its progress while it comes and a check once here
@Composable
private fun FailedState(item: DownloadItem, onRetry: () -> Unit) {
    if (item.phase == DownloadPhase.Failed) {
        FilledTonalIconButton(onClick = onRetry, modifier = Modifier.size(FailedButton)) {
            Icon(imageVector = WavvyIcons.Refresh, contentDescription = stringResource(R.string.download_retry), modifier = Modifier.size(FailedIcon))
        }
        return
    }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(FailedButton)) {
        if (item.phase == DownloadPhase.Completed) {
            Icon(imageVector = WavvyIcons.Check, contentDescription = null, modifier = Modifier.size(FailedIcon))
            return@Box
        }

        // The ring turns by itself while the song waits for its link
        if (item.percent == 0 && item.phase != DownloadPhase.Paused) {
            CircularProgressIndicator(modifier = Modifier.size(FailedIcon), strokeWidth = FailedStroke)
        } else {
            CircularProgressIndicator(progress = { item.percent / FullPercent }, modifier = Modifier.size(FailedIcon), strokeWidth = FailedStroke)
        }
        if (item.phase == DownloadPhase.Paused) Icon(imageVector = WavvyIcons.Pause, contentDescription = null, modifier = Modifier.size(FailedPause))
    }
}

// The corners of the box, the room inside and between its parts, how tall the list grows and the buttons of each song
private val FailedCorner = 28.dp
private val FailedPadding = 24.dp
private val FailedGap = 12.dp
private val FailedListTop = 16.dp
private val FailedListHeight = 320.dp
private val FailedButton = 36.dp
private val FailedIcon = 18.dp
private val FailedStroke = 2.dp
private val FailedPause = 8.dp
private const val FullPercent = 100f
