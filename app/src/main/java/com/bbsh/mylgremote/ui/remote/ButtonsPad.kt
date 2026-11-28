package com.bbsh.mylgremote.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bbsh.mylgremote.data.tv.TvButton
import com.bbsh.mylgremote.data.tv.TvRepository
import com.bbsh.mylgremote.ui.theme.KeyBlue
import com.bbsh.mylgremote.ui.theme.KeyGreen
import com.bbsh.mylgremote.ui.theme.KeyRed
import com.bbsh.mylgremote.ui.theme.KeyYellow

@Composable
fun ButtonsPad(repo: TvRepository, onNumbers: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        DPad(repo)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteKey({ repo.rewind() }, icon = Icons.Rounded.FastRewind, contentDescription = "Rewind", size = 48.dp)
            RemoteKey({ repo.play() }, icon = Icons.Rounded.PlayArrow, contentDescription = "Play", size = 48.dp)
            RemoteKey({ repo.pause() }, icon = Icons.Rounded.Pause, contentDescription = "Pause", size = 48.dp)
            RemoteKey({ repo.stop() }, icon = Icons.Rounded.Stop, contentDescription = "Stop", size = 48.dp)
            RemoteKey({ repo.fastForward() }, icon = Icons.Rounded.FastForward, contentDescription = "Fast forward", size = 48.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ColorKey(KeyRed) { repo.button(TvButton.RED) }
            ColorKey(KeyGreen) { repo.button(TvButton.GREEN) }
            ColorKey(KeyYellow) { repo.button(TvButton.YELLOW) }
            ColorKey(KeyBlue) { repo.button(TvButton.BLUE) }
            Spacer(Modifier.size(4.dp))
            RemoteKey(onNumbers, label = "123", size = 44.dp, shape = RoundedCornerShape(12.dp))
        }
    }
}

@Composable
private fun DPad(repo: TvRepository) {
    Box(
        Modifier
            .size(240.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        val arrow = Modifier.size(72.dp)
        RemoteKey({ repo.button(TvButton.UP) }, arrow.align(Alignment.TopCenter), Icons.Rounded.KeyboardArrowUp, container = Color.Transparent, contentDescription = "Up")
        RemoteKey({ repo.button(TvButton.DOWN) }, arrow.align(Alignment.BottomCenter), Icons.Rounded.KeyboardArrowDown, container = Color.Transparent, contentDescription = "Down")
        RemoteKey({ repo.button(TvButton.LEFT) }, arrow.align(Alignment.CenterStart), Icons.AutoMirrored.Rounded.KeyboardArrowLeft, container = Color.Transparent, contentDescription = "Left")
        RemoteKey({ repo.button(TvButton.RIGHT) }, arrow.align(Alignment.CenterEnd), Icons.AutoMirrored.Rounded.KeyboardArrowRight, container = Color.Transparent, contentDescription = "Right")
        RemoteKey(
            { repo.button(TvButton.ENTER) },
            Modifier.align(Alignment.Center),
            label = "OK",
            size = 92.dp,
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun ColorKey(color: Color, onClick: () -> Unit) =
    RemoteKey(onClick, size = 36.dp, shape = RoundedCornerShape(10.dp), container = color, contentDescription = null)
