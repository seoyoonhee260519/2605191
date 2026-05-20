package com.example.randomtuber.domain.model

data class Channel(
    val channelId: String,
    val channelName: String,
    val handle: String?,
    val thumbnailUrl: String,
    val uploadsPlaylistId: String,
    val videoCount: Int,
    val isEnabled: Boolean = true
)
