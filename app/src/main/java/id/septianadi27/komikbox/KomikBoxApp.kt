package id.septianadi27.komikbox

import android.app.Application
import id.septianadi27.komikbox.data.ApiClient
import id.septianadi27.komikbox.data.LibraryRepository
import id.septianadi27.komikbox.data.SettingsStore

class KomikBoxApp : Application() {
    lateinit var settings: SettingsStore
    lateinit var repo: LibraryRepository
    lateinit var api: ApiClient

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        api = ApiClient()
        repo = LibraryRepository(this, settings)
    }
}

val android.content.Context.app: KomikBoxApp get() = applicationContext as KomikBoxApp
