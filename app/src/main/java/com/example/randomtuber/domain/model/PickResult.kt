package com.example.randomtuber.domain.model

sealed class PickResult {
    data class Success(val videoId: String, val title: String, val channelId: String) : PickResult()
    object Empty : PickResult()
    object EndOfSequence : PickResult()
}
