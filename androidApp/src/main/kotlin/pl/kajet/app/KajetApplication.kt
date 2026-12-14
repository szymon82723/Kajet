package pl.kajet.app

import android.app.Application
import pl.kajet.platform.AndroidPlatform

class KajetApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidPlatform.init(this)
    }
}
