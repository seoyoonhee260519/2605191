package com.example.randomtuber.data.remote.youtube.dto

data class ChannelResponse(
    val items: List<ChannelItem> = emptyList()
)

data class ChannelItem(
    val id: String,
    val snippet: ChannelSnippet,
    val contentDetails: ChannelContentDetails,
    val statistics: ChannelStatistics?
)

data class ChannelSnippet(
    val title: String,
    val customUrl: String?,
    val thumbnails: ThumbnailSet
)

data class ChannelContentDetails(
    val relatedPlaylists: RelatedPlaylists
)

data class RelatedPlaylists(
    val uploads: String
)

data class ChannelStatistics(
    val videoCount: String? = null
)

data class ThumbnailSet(
    val default: Thumbnail? = null,
    val medium: Thumbnail? = null,
    val high: Thumbnail? = null
) {
    fun best(): String = high?.url ?: medium?.url ?: default?.url ?: ""
}

data class Thumbnail(val url: String, val width: Int = 0, val height: Int = 0)

data class ChannelSearchResponse(
    val items: List<ChannelSearchItem> = emptyList()
)

data class ChannelSearchItem(val id: ChannelSearchId, val snippet: ChannelSnippet)

data class ChannelSearchId(val channelId: String)
