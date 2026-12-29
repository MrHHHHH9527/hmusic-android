package com.jhkj.localmusic.playback

/** UI → 服务的定时关闭指令（应用内广播，只发给本应用）。 */
object SleepTimerCommands {
    const val ACTION = "com.jhkj.localmusic/SLEEP_TIMER"

    const val KEY_MINUTES = "minutes"
    const val KEY_END_OF_TRACK = "end_of_track"
    const val KEY_CANCEL = "cancel"
}
