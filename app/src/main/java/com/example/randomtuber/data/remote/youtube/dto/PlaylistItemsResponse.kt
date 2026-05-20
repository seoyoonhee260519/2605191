package com.example.randomtuber.data.remote.youtube.dto

data class PlaylistItemsResponse(
    val nextPageToken: String? = null,
    val items: List<PlaylistItem> = emptyList()
)

data class PlaylistItem(
    val snippet: PlaylistItemSnippet,
    val contentDetails: PlaylistItemContentDetails
)

data class PlaylistItemSnippet(
    val title: String,
    val publishedAt: String,
    val channelId: String,
    val thumbnails: ThumbnailSet
)

data class PlaylistItemContentDetails(
    val videoId: String,
    val videoPublishedAt: String? = null
)
