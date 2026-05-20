package com.example.randomtuber.domain.model

sealed class PlayScope {
    data class SingleChannel(val channelId: String) : PlayScope()

    object AllChannels : PlayScope()
}
