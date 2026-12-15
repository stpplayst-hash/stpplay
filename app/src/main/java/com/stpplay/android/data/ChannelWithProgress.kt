package com.stpplay.android.data

data class ChannelWithProgress(
    val channel: Channel,
    val progress: Float, // 0.0f to 1.0f
    val remainingSeconds: Long? = null // null quando o servidor não informa a duração
)
