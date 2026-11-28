package com.bbsh.mylgremote.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import com.bbsh.mylgremote.R
import com.bbsh.mylgremote.container
import com.bbsh.mylgremote.service.QuickCommand
import com.bbsh.mylgremote.service.run

class RemoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                Row(
                    GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(24.dp)
                        .background(GlanceTheme.colors.widgetBackground)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WidgetButton(R.drawable.ic_power, "Power", QuickCommand.POWER)
                    WidgetButton(R.drawable.ic_volume_down, "Volume -", QuickCommand.VOLUME_DOWN)
                    WidgetButton(R.drawable.ic_volume_off, "Mute", QuickCommand.MUTE)
                    WidgetButton(R.drawable.ic_volume_up, "Volume +", QuickCommand.VOLUME_UP)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun WidgetButton(icon: Int, description: String, command: QuickCommand) {
    Box(
        GlanceModifier
            .size(56.dp)
            .cornerRadius(28.dp)
            .clickable(actionRunCallback<QuickCommandAction>(actionParametersOf(CommandKey to command.name))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(icon),
            contentDescription = description,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
            modifier = GlanceModifier.size(28.dp),
        )
    }
}

private val CommandKey = ActionParameters.Key<String>("command")

class QuickCommandAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val cmd = parameters[CommandKey]?.let { runCatching { QuickCommand.valueOf(it) }.getOrNull() } ?: return
        val c = context.container
        c.repository.run(cmd, c.scope)
    }
}

class RemoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemoteWidget()
}
