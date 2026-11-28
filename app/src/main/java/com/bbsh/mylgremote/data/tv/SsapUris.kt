package com.bbsh.mylgremote.data.tv

import org.json.JSONArray
import org.json.JSONObject

object SsapUris {
    const val VOLUME_UP = "ssap://audio/volumeUp"
    const val VOLUME_DOWN = "ssap://audio/volumeDown"
    const val SET_MUTE = "ssap://audio/setMute"
    const val GET_VOLUME = "ssap://audio/getVolume"
    const val TURN_OFF = "ssap://system/turnOff"
    const val CHANNEL_UP = "ssap://tv/channelUp"
    const val CHANNEL_DOWN = "ssap://tv/channelDown"
    const val LIST_LAUNCH_POINTS = "ssap://com.webos.applicationManager/listLaunchPoints"
    const val LAUNCH = "ssap://system.launcher/launch"
    const val FOREGROUND_APP = "ssap://com.webos.applicationManager/getForegroundAppInfo"
    const val INPUT_LIST = "ssap://tv/getExternalInputList"
    const val SWITCH_INPUT = "ssap://tv/switchInput"
    const val PLAY = "ssap://media.controls/play"
    const val PAUSE = "ssap://media.controls/pause"
    const val STOP = "ssap://media.controls/stop"
    const val REWIND = "ssap://media.controls/rewind"
    const val FAST_FORWARD = "ssap://media.controls/fastForward"
    const val INSERT_TEXT = "ssap://com.webos.service.ime/insertText"
    const val DELETE_CHARS = "ssap://com.webos.service.ime/deleteCharacters"
    const val SEND_ENTER = "ssap://com.webos.service.ime/sendEnterKey"
    const val REGISTER_KEYBOARD = "ssap://com.webos.service.ime/registerRemoteKeyboard"
    const val POINTER_SOCKET = "ssap://com.webos.service.networkinput/getPointerInputSocket"
    const val CONNECTION_INFO = "ssap://com.webos.service.connectionmanager/getinfo"
    const val SYSTEM_INFO = "ssap://system/getSystemInfo"
}

/**
 * Registration payload accepted by webOS TVs.
 *
 * The manifest (permissions, signed block and signature) is the publicly known one used by
 * open-source webOS clients; it is taken from aiowebostv
 * (https://github.com/home-assistant-libs/aiowebostv, Apache License 2.0).
 */
object SsapManifest {
    private const val SIGNATURE =
        "eyJhbGdvcml0aG0iOiJSU0EtU0hBMjU2Iiwia2V5SWQiOiJ0ZXN0LXNpZ25pbm" +
            "ctY2VydCIsInNpZ25hdHVyZVZlcnNpb24iOjF9.hrVRgjCwXVvE2OOSpDZ58hR" +
            "+59aFNwYDyjQgKk3auukd7pcegmE2CzPCa0bJ0ZsRAcKkCTJrWo5iDzNhMBWRy" +
            "aMOv5zWSrthlf7G128qvIlpMT0YNY+n/FaOHE73uLrS/g7swl3/qH/BGFG2Hu4" +
            "RlL48eb3lLKqTt2xKHdCs6Cd4RMfJPYnzgvI4BNrFUKsjkcu+WD4OO2A27Pq1n" +
            "50cMchmcaXadJhGrOqH5YmHdOCj5NSHzJYrsW0HPlpuAx/ECMeIZYDh6RMqaFM" +
            "2DXzdKX9NmmyqzJ3o/0lkk/N97gfVRLW5hA29yeAwaCViZNCP8iC9aO0q9fQoj" +
            "oa7NQnAtw=="

    private val PERMISSIONS = listOf(
        "LAUNCH", "LAUNCH_WEBAPP", "APP_TO_APP", "CLOSE", "TEST_OPEN", "TEST_PROTECTED",
        "CONTROL_AUDIO", "CONTROL_DISPLAY", "CONTROL_INPUT_JOYSTICK",
        "CONTROL_INPUT_MEDIA_RECORDING", "CONTROL_INPUT_MEDIA_PLAYBACK", "CONTROL_INPUT_TV",
        "CONTROL_POWER", "CONTROL_TV_SCREEN", "READ_APP_STATUS", "READ_CURRENT_CHANNEL",
        "READ_INPUT_DEVICE_LIST", "READ_NETWORK_STATE", "READ_RUNNING_APPS",
        "READ_TV_CHANNEL_LIST", "WRITE_NOTIFICATION_TOAST", "READ_POWER_STATE",
        "READ_COUNTRY_INFO", "CONTROL_INPUT_TEXT", "CONTROL_MOUSE_AND_KEYBOARD",
        "READ_INSTALLED_APPS", "READ_SETTINGS",
    )

    private val SIGNED_PERMISSIONS = listOf(
        "TEST_SECURE", "CONTROL_INPUT_TEXT", "CONTROL_MOUSE_AND_KEYBOARD", "READ_INSTALLED_APPS",
        "READ_LGE_SDX", "READ_NOTIFICATIONS", "SEARCH", "WRITE_SETTINGS",
        "WRITE_NOTIFICATION_ALERT", "CONTROL_POWER", "READ_CURRENT_CHANNEL", "READ_RUNNING_APPS",
        "READ_UPDATE_INFO", "UPDATE_FROM_REMOTE_APP", "READ_LGE_TV_INPUT_EVENTS",
        "READ_TV_CURRENT_TIME",
    )

    /**
     * @param signed include LG's legacy test signature. Newer firmware (webOS 26 / 2026 updates)
     * rejects it with "403 Pairing rejected: blacklisted certificate detected"; then use false.
     */
    fun registerMessage(clientKey: String?, signed: Boolean = true): JSONObject {
        val signedPart = JSONObject()
            .put("appId", "com.lge.test")
            .put("created", "20140509")
            .put(
                "localizedAppNames",
                JSONObject().put("", "LG Remote App").put("ko-KR", "리모컨 앱")
                    .put("zxx-XX", "ЛГ Rэмotэ AПП"),
            )
            .put("localizedVendorNames", JSONObject().put("", "LG Electronics"))
            .put("permissions", JSONArray(SIGNED_PERMISSIONS))
            .put("serial", "2f930e2d2cfe083771f68e4fe7bb07")
            .put("vendorId", "com.lge")
        val manifest = JSONObject()
            .put("appVersion", "1.1")
            .put("manifestVersion", 1)
            .put("permissions", JSONArray(PERMISSIONS))
        if (signed) {
            manifest
                .put(
                    "signatures",
                    JSONArray().put(JSONObject().put("signature", SIGNATURE).put("signatureVersion", 1)),
                )
                .put("signed", signedPart)
        }
        val payload = JSONObject()
            .put("forcePairing", false)
            .put("pairingType", "PROMPT")
            .put("manifest", manifest)
        if (!clientKey.isNullOrBlank()) payload.put("client-key", clientKey)
        return JSONObject().put("type", "register").put("id", "register_0").put("payload", payload)
    }
}
