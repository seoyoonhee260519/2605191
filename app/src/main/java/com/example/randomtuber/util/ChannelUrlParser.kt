package com.example.randomtuber.util

sealed class ChannelIdentifier {
    data class Id(val channelId: String) : ChannelIdentifier()
    data class Handle(val handle: String) : ChannelIdentifier()
    data class CustomName(val name: String) : ChannelIdentifier()
    data class Username(val username: String) : ChannelIdentifier()
}

object ChannelUrlParser {
    private val CHANNEL_ID_REGEX = Regex("youtube\\.com/channel/(UC[A-Za-z0-9_-]{22})")
    private val HANDLE_REGEX = Regex("youtube\\.com/(@[A-Za-z0-9_.\\-]+)")
    private val CUSTOM_REGEX = Regex("youtube\\.com/c/([A-Za-z0-9_.\\-]+)")
    private val USER_REGEX = Regex("youtube\\.com/user/([A-Za-z0-9_.\\-]+)")

    fun parse(url: String): ChannelIdentifier? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        CHANNEL_ID_REGEX.find(trimmed)?.let { return ChannelIdentifier.Id(it.groupValues[1]) }
        HANDLE_REGEX.find(trimmed)?.let { return ChannelIdentifier.Handle(it.groupValues[1]) }
        CUSTOM_REGEX.find(trimmed)?.let { return ChannelIdentifier.CustomName(it.groupValues[1]) }
        USER_REGEX.find(trimmed)?.let { return ChannelIdentifier.Username(it.groupValues[1]) }
        if (trimmed.startsWith("@")) return ChannelIdentifier.Handle(trimmed)
        if (trimmed.matches(Regex("UC[A-Za-z0-9_-]{22}"))) return ChannelIdentifier.Id(trimmed)
        return null
    }
}
