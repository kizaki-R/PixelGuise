package dev.pixelguise.app

import android.app.Application
import dev.pixelguise.app.service.ServiceRepo

class PixelGuiseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceRepo.init()
    }
}
