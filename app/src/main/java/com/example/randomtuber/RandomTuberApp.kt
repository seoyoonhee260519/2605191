package com.example.randomtuber

import android.app.Application

class RandomTuberApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 차후 Phase에서 DB/Repository 싱글톤 초기화
    }
}
