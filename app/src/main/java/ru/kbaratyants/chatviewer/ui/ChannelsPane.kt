package ru.kbaratyants.chatviewer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.first
import ru.kbaratyants.chatviewer.LoadStatus
import ru.kbaratyants.chatviewer.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsPane(
    channels: ImmutableList<String>,
    status: LoadStatus,
    selected: String?,
    listState: LazyListState,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
            when {
                channels.isNotEmpty() -> ChannelList(channels, selected, listState, onSelect)
                status == LoadStatus.Loading -> CircularProgressIndicator()
                status == LoadStatus.Failed -> LoadFailed(onRetry)
                else -> Text(stringResource(R.string.no_channels))
            }
        }
    }
}

@Composable
private fun ChannelList(
    channels: ImmutableList<String>,
    selected: String?,
    listState: LazyListState,
    onSelect: (String) -> Unit,
) {
    // After a rotation the list is shorter and the open chat may be left outside of it.
    LaunchedEffect(Unit) {
        val index = channels.indexOf(selected)
        if (index < 0) return@LaunchedEffect
        val layout = snapshotFlow { listState.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
        val isVisible = layout.visibleItemsInfo.any {
            it.index == index && it.offset >= 0 && it.offset + it.size <= layout.viewportEndOffset
        }
        if (!isVisible) listState.scrollToItem(index)
    }
    LazyColumn(Modifier.fillMaxSize(), listState) {
        items(channels, key = { it }) { channel ->
            ChannelItem(channel, isSelected = channel == selected, onSelect)
        }
    }
}

@Composable
private fun ChannelItem(channel: String, isSelected: Boolean, onSelect: (String) -> Unit) {
    ListItem(
        modifier = Modifier.selectable(selected = isSelected, onClick = { onSelect(channel) }),
        colors = if (isSelected) {
            ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            ListItemDefaults.colors()
        },
    ) {
        Text(channel.removeSuffix("@channel"))
    }
}
