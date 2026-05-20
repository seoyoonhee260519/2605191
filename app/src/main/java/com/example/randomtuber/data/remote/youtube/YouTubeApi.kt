package com.example.randomtuber.data.remote.youtube

import com.example.randomtuber.data.remote.youtube.dto.ChannelResponse
import com.example.randomtuber.data.remote.youtube.dto.ChannelSearchResponse
import com.example.randomtuber.data.remote.youtube.dto.PlaylistItemsResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeApi {
    @GET("channels")
    suspend fun getChannelById(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("id") id: String,
        @Query("key") key: String
    ): ChannelResponse

    @GET("channels")
    suspend fun getChannelByHandle(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("forHandle") handle: String,
        @Query("key") key: String
    ): ChannelResponse

    @GET("channels")
    suspend fun getChannelByUsername(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("forUsername") username: String,
        @Query("key") key: String
    ): ChannelResponse

    @GET("search")
    suspend fun searchChannel(
        @Query("part") part: String = "snippet",
        @Query("q") q: String,
        @Query("type") type: String = "channel",
        @Query("maxResults") maxResults: Int = 1,
        @Query("key") key: String
    ): ChannelSearchResponse

    @GET("playlistItems")
    suspend fun getPlaylistItems(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") key: String
    ): PlaylistItemsResponse
}
