package com.bbsh.mylgremote.service

import com.bbsh.mylgremote.data.tv.TvRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Commands available from the notification and the home screen widget. */
enum class QuickCommand { POWER, VOLUME_UP, VOLUME_DOWN, MUTE }

suspend fun TvRepository.run(command: QuickCommand, scope: CoroutineScope) {
    if (command == QuickCommand.POWER && !isConnected) {
        // TV is off (or unreachable): wake it, keep trying to connect for a while.
        acquire()
        powerOn()
        scope.launch { delay(30_000); release() }
        return
    }
    withConnection {
        when (command) {
            QuickCommand.POWER -> togglePower()
            QuickCommand.VOLUME_UP -> volumeUp()
            QuickCommand.VOLUME_DOWN -> volumeDown()
            QuickCommand.MUTE -> toggleMute()
        }
    }
}
