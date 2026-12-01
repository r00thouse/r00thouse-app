package bo.org.hacklab.r00thouse

import androidx.appcompat.app.AppCompatDelegate
import androidx.multidex.MultiDexApplication
import bo.org.hacklab.r00thouse.core.LocaleHelper
import bo.org.hacklab.r00thouse.core.Store

class App : MultiDexApplication() {
    override fun onCreate() {
        super.onCreate()
        val store = Store(this)
        AppCompatDelegate.setDefaultNightMode(LocaleHelper.nightMode(store.theme))
    }
}
