package com.example.musicapp

import android.app.Application
import org.schabi.newpipe.extractor.NewPipe

class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(DownloaderImpl())
    }
}
