package com.kizakiworks.pixelguise

import android.app.Application
import com.kizakiworks.pixelguise.service.ServiceRepo

class PixelGuiseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceRepo.init()
    }
}
