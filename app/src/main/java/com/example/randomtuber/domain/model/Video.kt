package com.example.randomtuber.domain.model

data class Video(
    val videoId: String,
    val channelId: String,
    val title: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val publishedAtMillis: Long
)
