package com.bbsh.mylgremote.ui.apps

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.bbsh.mylgremote.data.tv.ConnState
import com.bbsh.mylgremote.data.tv.TvApp
import com.bbsh.mylgremote.ui.RemoteViewModel
import com.bbsh.mylgremote.ui.theme.Accent
import com.bbsh.mylgremote.ui.theme.KeyYellow
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(vm: RemoteViewModel, modifier: Modifier = Modifier) {
    val ui by vm.appsUi.collectAsStateWithLifecycle()
    val running by vm.repo.foregroundApp.collectAsStateWithLifecycle()
    val state by vm.repo.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Apps", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { scope.launch { vm.repo.refreshApps() } }) { Icon(Icons.Rounded.Refresh, "Refresh") }
        }
        if (ui.favorites.isEmpty() && ui.others.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (state == ConnState.Connected) "Loading apps…" else "Connect to the TV to see its apps",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }
        Text(
            "Long-press to add or remove favorites",
            Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ui.favorites.isNotEmpty()) {
                header("Favorites")
                appItems(ui.favorites, ui.favoriteIds, running, vm)
                header("All apps")
            }
            appItems(ui.others, ui.favoriteIds, running, vm)
        }
    }
}

private fun LazyGridScope.header(title: String) {
    item(span = { GridItemSpan(maxLineSpan) }, key = "h_$title") {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun LazyGridScope.appItems(apps: List<TvApp>, favs: Set<String>, running: String?, vm: RemoteViewModel) {
    items(apps, key = { it.id }) { app ->
        AppTile(
            app = app,
            favorite = app.id in favs,
            running = app.id == running,
            onClick = { vm.repo.launchApp(app.id) },
            onLongClick = { vm.toggleFavorite(app.id) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(app: TvApp, favorite: Boolean, running: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val view = LocalView.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .clip(shape)
            .combinedClickable(
                onClick = { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onClick() },
                onLongClick = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onLongClick() },
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AsyncImage(
                model = app.iconUrl,
                contentDescription = app.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(if (running) Modifier.border(3.dp, Accent, shape) else Modifier)
                    .padding(10.dp),
            )
            if (favorite) {
                Icon(
                    Icons.Rounded.Star, "Favorite",
                    tint = KeyYellow,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp),
                )
            }
        }
        Text(
            app.title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
